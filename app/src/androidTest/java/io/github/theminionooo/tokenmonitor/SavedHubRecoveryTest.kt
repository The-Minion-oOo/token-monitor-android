package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepository
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.UnreadableSavedHubs
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshInterval
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshSettings
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.KeyStore
import java.security.ProviderException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

class SavedHubRecoveryTest {
    @Test fun aMissingKeyCanBeResetAndPairedAgain() = verifyRecovery { keys, alias, _ ->
        keys.deleteEntry(alias)
    }

    @Test fun aDamagedRegistryCanBeResetAndPairedAgain() = verifyRecovery { keys, alias, preferences ->
        val key = keys.getKey(alias, null) as SecretKey
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val malformedRegistry = """profiles-v1:{"entries":[null]}"""
        val flags = Base64.NO_WRAP or Base64.URL_SAFE
        assertTrue(preferences.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, flags))
            .putString("ciphertext", Base64.encodeToString(cipher.doFinal(malformedRegistry.toByteArray()), flags))
            .commit())
    }

    @Test fun aFailedResetCommitKeepsRecoveryAvailable() = verifyRecovery(failFirstClear = true) { keys, alias, _ ->
        keys.deleteEntry(alias)
    }

    @Test fun resetRetiresTheOldAliasEvenWhenAndroidCannotDeleteIt() = verifyRecovery(failKeyDeletion = true) { _, _, prefs ->
        assertTrue(prefs.edit().putString("ciphertext", "damaged").commit())
    }

    private fun verifyRecovery(
        failFirstClear: Boolean = false,
        failKeyDeletion: Boolean = false,
        damage: (KeyStore, String, SharedPreferences) -> Unit,
    ) = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        check(target.packageName.endsWith(".preview"))
        if (Build.VERSION.SDK_INT >= 37) {
            instrumentation.uiAutomation.grantRuntimePermission(target.packageName, "android.permission.ACCESS_LOCAL_NETWORK")
        }
        val testId = "saved-hub-recovery-${UUID.randomUUID()}"
        val directory = File(target.cacheDir, testId).apply { mkdirs() }
        val preferencesDirectory = directory.resolve("shared_prefs").apply { mkdirs() }
        val preferencesNames = mutableSetOf<String>()
        val failClear = AtomicBoolean(failFirstClear)
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
            override fun getDataDir(): File = directory
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val namespaced = "$testId-$name"
                synchronized(preferencesNames) { preferencesNames.add(namespaced) }
                val preferences = target.getSharedPreferences(namespaced, mode)
                return if (name == "secure_connection" && failFirstClear) preferencesWithFailingClear(preferences, failClear) else preferences
            }
        }
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val keyUnavailable = AtomicBoolean(false)
        val store = SecureConnectionStore(context, keyAlias = testId, readKey = { alias ->
            if (keyUnavailable.get()) throw ProviderException("Fixture Keystore unavailable")
            keys.getKey(alias, null)
        }, deleteKey = { alias ->
            if (failKeyDeletion) throw ProviderException("Fixture cannot delete retired alias")
            keys.deleteEntry(alias)
        })
        val preferences = context.getSharedPreferences("secure_connection", Context.MODE_PRIVATE)
        val quotaPreferences = context.getSharedPreferences("quota_alerts", Context.MODE_PRIVATE)
        val address = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }
        val secret = "synthetic-recovery-secret"
        var repository: HubRepository? = null
        try {
            val connection = HubConnection("http://100.88.1.2:17321", secret, false)
            store.save(connection)
            store.saveModelAliases("{}")
            val otherProfile = store.save(connection, addedName = "Second Hub").activeId!!
            val orphanId = "0".repeat(32)
            for (id in listOf(otherProfile, orphanId)) {
                directory.resolve("hub-$id.bin.bak").writeText("Old snapshot")
                preferencesDirectory.resolve("widget_refresh_$id.xml").createNewFile()
                WidgetRefreshPreferences(context, id).save(WidgetRefreshSettings(WidgetRefreshInterval.Thirty))
            }
            directory.resolve("unrelated.bin").writeText("Keep this")
            assertTrue(quotaPreferences.edit().putBoolean("low", true).putString("baseline_$orphanId", "{}").commit())
            HubFailoverDeadlineTest.FixtureHub(address, secret = secret).use { hub ->
                withContext(Dispatchers.Main) {
                    val validRegistry = preferences.all
                    keyUnavailable.set(true)
                    val opened = HubRepository(context, connectionStore = store, saveCache = { _, _ -> })
                    repository = opened
                    assertTrue(opened.state.value.savedHubsUnreadable)
                    assertFalse(opened.state.value.savedHubsResetAvailable)
                    assertFalse(opened.retrySavedHubs())
                    opened.resetUnreadableSavedHubs()
                    assertEquals(validRegistry, preferences.all)
                    keyUnavailable.set(false)
                    assertTrue(opened.retrySavedHubs())
                    assertEquals(otherProfile, opened.state.value.activeProfileId)

                    damage(keys, testId, preferences)
                    val before = preferences.all
                    assertFalse(opened.retrySavedHubs())
                    assertTrue(opened.state.value.savedHubsResetAvailable)
                    assertNotNull(opened.validateAndSave(hub.url, "", secret, allowLocalNetwork = true))
                    assertTrue(hub.paths.isEmpty())
                    assertEquals(before, preferences.all)
                    if (failFirstClear) {
                        assertTrue(runCatching { opened.resetUnreadableSavedHubs() }.exceptionOrNull() is IOException)
                        assertEquals(before, preferences.all)
                        assertTrue(directory.resolve("hub-$orphanId.bin.bak").exists())
                        assertNull(store.profilesOrNull())
                        opened.retrySavedHubs()
                        assertTrue(opened.state.value.savedHubsUnreadable)
                    }
                    if (failKeyDeletion) {
                        assertThrows(IOException::class.java) {
                            store.resetUnreadableProfiles { throw IOException("Interrupted fixture cleanup") }
                        }
                        val reopened = SecureConnectionStore(context, keyAlias = testId)
                        assertNull(reopened.localActiveId())
                        assertTrue(assertThrows(UnreadableSavedHubs::class.java) { reopened.checkedProfiles() }.canReset)
                    }
                    opened.resetUnreadableSavedHubs()
                    assertFalse(opened.state.value.savedHubsUnreadable)
                    assertEquals(setOf("pairing_key_generation"), preferences.all.keys)
                    assertTrue(store.profiles().entries.isEmpty())
                    assertEquals(failKeyDeletion, keys.containsAlias(testId))
                    keyUnavailable.set(true)
                    assertEquals("Could not update saved Hubs. Try again.",
                        opened.validateAndSave(hub.url, "", secret, allowLocalNetwork = true) { it == listOf(hub.url) })
                    assertTrue(store.profiles().entries.isEmpty())
                    keyUnavailable.set(false)
                    assertNull(opened.validateAndSave(hub.url, "", secret, allowLocalNetwork = true) { it == listOf(hub.url) })
                    assertEquals(hub.url, store.read()?.baseUrl)
                    assertTrue(keys.containsAlias("${testId}_${preferences.getString("pairing_key_generation", null)}"))
                    assertEquals(1234L, opened.state.value.snapshot?.today?.totalTokens)
                }
                assertTrue(hub.authCorrect)
            }
            for (id in listOf(otherProfile, orphanId)) {
                assertFalse(directory.resolve("hub-$id.bin.bak").exists())
                assertEquals(WidgetRefreshInterval.Off, WidgetRefreshPreferences(context, id).settings.interval)
            }
            assertTrue(quotaPreferences.getBoolean("low", false))
            assertFalse(quotaPreferences.contains("baseline_$orphanId"))
            assertEquals("Keep this", directory.resolve("unrelated.bin").readText())
        } finally {
            withContext(Dispatchers.Main) { repository?.close() }
            keys.aliases().toList().filter { it == testId || it.startsWith("${testId}_") }.forEach(keys::deleteEntry)
            synchronized(preferencesNames) { preferencesNames.toList() }.forEach(target::deleteSharedPreferences)
            directory.deleteRecursively()
        }
        Unit
    }

    private fun preferencesWithFailingClear(preferences: SharedPreferences, failClear: AtomicBoolean): SharedPreferences =
        object : SharedPreferences by preferences {
            override fun edit(): SharedPreferences.Editor {
                val editor = preferences.edit()
                return object : SharedPreferences.Editor by editor {
                    private var clearing = false
                    override fun clear(): SharedPreferences.Editor = apply { editor.clear(); clearing = true }
                    override fun commit(): Boolean {
                        if (!clearing || !failClear.compareAndSet(true, false)) return editor.commit()
                        editor.apply()
                        return false
                    }
                }
            }
        }
}
