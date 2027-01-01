package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import org.junit.Assert.*
import org.junit.Test

class InternetPairingStorageTest {
    @Test fun consentRoundTripsEncryptedAndLegacyRecordsStayOff() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        check(target.packageName.endsWith(".preview"))
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): java.io.File = java.io.File(target.cacheDir, "internet-pairing-test").apply { mkdirs() }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                target.getSharedPreferences("internet-pairing-test-$name", mode)
        }
        val store = SecureConnectionStore(context)
        val saved = HubConnection("https://hub.example.com", "synthetic-storage-secret", false, allowPublicHttps = true)
        try {
            store.save(saved)
            assertEquals(saved, store.read())
            assertFalse(context.getSharedPreferences("secure_connection", 0).all.values.any { it.toString().contains(saved.secret) })
            val old = HubConnection("http://100.88.1.2:17321", "synthetic-storage-secret", false, "http://192.168.1.2:17321")
            val parts = store.encode(old).split('.')
            assertFalse(store.decode(parts.take(3).joinToString("."))!!.allowPublicHttps)
            assertEquals(old, store.decode(parts.take(4).joinToString(".")))
            assertFalse(store.decode(parts.take(4).joinToString("."))!!.allowPublicHttps)
            assertNull(store.decode(parts.take(4).joinToString(".") + ".invalid"))
            store.save(saved.copy(allowPublicHttps = false))
            assertFalse(store.read()!!.allowPublicHttps)
            store.save(saved)
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val repository = io.github.theminionooo.tokenmonitor.data.HubRepository(context) { null }
                try {
                    repository.disablePublicHttps()
                    assertFalse(repository.state.value.allowPublicHttps)
                    assertFalse(store.read()!!.allowPublicHttps)
                    assertThrows(io.github.theminionooo.tokenmonitor.data.network.HubApiException::class.java) {
                        io.github.theminionooo.tokenmonitor.data.network.HubAddressValidator.requireAllowed(store.read()!!)
                    }
                } finally { repository.close() }
            }
        } finally { store.clear() }
    }
    @Test fun everySavedHubKeepsItsOwnPhoneLabel() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        check(target.packageName.endsWith(".preview"))
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                target.getSharedPreferences("phone-label-test-$name", mode)
        }
        val prefs = context.getSharedPreferences("secure_connection", 0)
        val store = SecureConnectionStore(context)
        fun label(id: String?) = store.profiles().entries.single { it.id == id }.phoneLabel
        try {
            val first = HubConnection("http://100.88.1.2:17321", "synthetic-one", false)
            val firstId = store.save(first).activeId
            val kept = checkNotNull(label(firstId))
            assertTrue(kept.matches(Regex("[a-f0-9]{32}")))
            val checked = "0123456789abcdef0123456789abcdef"
            val secondId = store.save(first.copy(baseUrl = "http://100.88.1.3:17321"), addedName = "Second", phoneLabel = checked).activeId
            assertEquals("The label used for the check is the one that stays", checked, label(secondId))
            store.activate(firstId!!)
            store.rename(firstId, "Renamed")
            store.save(first.copy(fallbackUrl = "http://192.168.1.2:17321"), resetAliases = false)
            store.updateVerifiedProfile(firstId, first.copy(secret = "synthetic-new"), store.profiles())
            assertEquals(kept, label(firstId))
            val other = store.save(first.copy(baseUrl = "http://100.88.1.4:17321"), newCacheIdentity = true).active
            assertNotEquals("Another Hub gets another label", kept, other?.phoneLabel)

            // What an older version saved: the same record without labels.
            val key = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey("token_monitor_hub_connection_v1", null)
            val flags = android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, android.util.Base64.decode(prefs.getString("iv", null), flags)))
            val record = cipher.doFinal(android.util.Base64.decode(prefs.getString("ciphertext", null), flags)).toString(Charsets.UTF_8)
            val older = record.replace(Regex(",\"phone\":\"[a-f0-9]{32}\""), "")
            assertNotEquals(record, older)
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val text = android.util.Base64.encodeToString(cipher.doFinal(older.toByteArray()), flags)
            assertTrue(prefs.edit().putString("iv", android.util.Base64.encodeToString(cipher.iv, flags)).putString("ciphertext", text).commit())
            val before = store.profiles()
            assertTrue(before.entries.all { it.phoneLabel == null })
            val labeled = store.labeledProfiles()
            assertEquals("Nothing else changes", before, labeled.copy(entries = labeled.entries.map { it.copy(phoneLabel = null) }))
            assertEquals(2, labeled.entries.mapNotNull { it.phoneLabel }.toSet().size)
            assertEquals("They are made once", labeled, store.labeledProfiles())
            assertEquals(labeled, store.profiles())
        } finally { store.clear() }
    }

    @Test fun unreadableSavedHubsRejectEditsWithoutOverwritingEitherProfile() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        check(target.packageName.endsWith(".preview"))
        val context = object : ContextWrapper(target) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                target.getSharedPreferences("unreadable-hubs-test-$name", mode)
        }
        val prefs = context.getSharedPreferences("secure_connection", 0)
        val store = SecureConnectionStore(context)
        try {
            val first = HubConnection("http://100.88.1.2:17321", "synthetic-one", false)
            val second = first.copy(baseUrl = "http://100.88.1.3:17321", secret = "synthetic-two")
            val firstId = store.save(first).activeId!!
            val registry = store.save(second, addedName = "Second Hub")
            val ciphertext = prefs.getString("ciphertext", null)!!
            for (damaged in listOf("unreadable payload", null)) {
                assertTrue(prefs.edit().putString("ciphertext", damaged).commit())
                val before = prefs.all
                val unreadable = store.profiles()
                assertTrue(unreadable.entries.isEmpty())
                assertThrows(Exception::class.java) { store.save(first) }
                assertThrows(Exception::class.java) { store.rename(firstId, "Renamed") }
                assertThrows(Exception::class.java) { store.remove(firstId) }
                assertThrows(Exception::class.java) { store.activate(firstId) }
                assertEquals(before, prefs.all)
                assertTrue(prefs.edit().putString("ciphertext", ciphertext).commit())
                val restored = prefs.all
                assertThrows(IllegalStateException::class.java) { store.save(first, expectedProfiles = unreadable) }
                assertEquals(registry, store.resetUnreadableProfiles { fail("A readable registry must be preserved") })
                assertEquals(restored, prefs.all)
                assertEquals(registry, store.profiles())
            }
            assertTrue(prefs.edit().clear().putInt("active_profile_id", 1).commit())
            assertNull(store.localActiveId())
            assertNull(store.profilesOrNull())
        } finally {
            store.clear()
        }
    }

}
