package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepository
import io.github.theminionooo.tokenmonitor.data.network.HomeNetworkApproval
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshInterval
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshSettings
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import io.github.theminionooo.tokenmonitor.ui.HubMove
import io.github.theminionooo.tokenmonitor.ui.HubMoveActions
import io.github.theminionooo.tokenmonitor.ui.HubMovedNotice
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalHubMove
import io.github.theminionooo.tokenmonitor.ui.LocalHubMoveActions
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HubMoveTest {
    @get:Rule val compose = createComposeRule()

    private fun withRepository(saved: (String, String) -> HubConnection, test: suspend (HubRepository, SecureConnectionStore, Context, String) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        check(target.packageName.endsWith(".preview"))
        grantFixtureNetworkAccess()
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = File(target.cacheDir, "move-test").apply { mkdirs() }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = target.getSharedPreferences("move-test-$name", mode)
        }
        val address = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }
        // A neighbour nobody has: the phone's own subnet, so the approval of this network covers it.
        val old = "http://${address.hostAddress!!.substringBeforeLast('.')}.253:17321"
        val network = checkNotNull(HomeNetworkApproval(context).candidate(old)) { "The emulator has no home network" }.fingerprint
        val store = SecureConnectionStore(context)
        store.save(saved(old, network), addedName = "Studio")
        val repository = runBlocking(Dispatchers.Main) { HubRepository(context) }
        try {
            runBlocking { test(repository, store, context, old) }
        } finally {
            runBlocking(Dispatchers.Main) { repository.close() }
            store.clear()
        }
    }

    private fun address() = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }

    @Test fun aMovedHubStaysTheSameSavedHub() = withRepository({ old, network ->
        HubConnection("http://100.100.100.100:17321", HubFailoverDeadlineTest.SECRET, false, old, approvedHomeNetworks = mapOf(old to network))
    }) { repository, store, context, old ->
        val before = store.profiles()
        val id = checkNotNull(before.activeId)
        val widget = WidgetRefreshSettings(WidgetRefreshInterval.Thirty, wifiOnly = false)
        WidgetRefreshPreferences(context, id).save(widget)
        assertEquals(listOf(old), withContext(Dispatchers.Main) { repository.approvedHomeAddresses() })
        HubFailoverDeadlineTest.FixtureHub(address()).use { hub ->
            assertNull(withContext(Dispatchers.Main) { repository.useMovedHub(hub.url) })
            val saved = store.profiles()
            assertEquals(id, saved.activeId)
            assertEquals("Studio", saved.active?.name)
            assertEquals("The address for being away stays", before.active?.connection?.baseUrl, saved.active?.connection?.baseUrl)
            assertEquals(hub.url, saved.active?.connection?.fallbackUrl)
            assertEquals("The approval moves along", setOf(hub.url), saved.active?.connection?.approvedHomeNetworks?.keys)
            assertEquals(widget, WidgetRefreshPreferences(context, id).settings)
            assertTrue(hub.authCorrect)
            assertEquals("It stays the same phone for the desktop", before.active?.phoneLabel, saved.active?.phoneLabel)
            val (health, reads) = hub.phones.partition { it.first.startsWith("/api/health") }
            assertEquals("The public check carries no label", setOf<String?>(null), health.map { it.second }.toSet())
            assertEquals("Every read carries the saved one", setOf(saved.active?.phoneLabel), reads.map { it.second }.toSet())
        }
        WidgetRefreshPreferences(context, id).clear()
    }

    @Test fun aMainHomeAddressIsReplacedAndAWrongHubChangesNothing() = withRepository({ old, network ->
        HubConnection(old, HubFailoverDeadlineTest.SECRET, true, approvedHomeNetworks = mapOf(old to network))
    }) { repository, store, _, old ->
        val before = store.profiles()
        HubFailoverDeadlineTest.FixtureHub(address(), secret = "another-secret", refuse = true).use { wrong ->
            val problem = checkNotNull(withContext(Dispatchers.Main) { repository.useMovedHub(wrong.url) })
            assertEquals("That Hub didn't accept your secret.", problem.message)
            assertFalse("Asking the same Hub again is pointless", problem.retry)
            assertEquals(before, store.profiles())
        }
        HubFailoverDeadlineTest.FixtureHub(address()).use { hub ->
            assertNull(withContext(Dispatchers.Main) { repository.useMovedHub(hub.url) })
            assertEquals(hub.url, store.read()?.baseUrl)
            assertNull(store.read()?.fallbackUrl)
            assertEquals(1, store.profiles().entries.size)
        }
        assertFalse(old == store.read()?.baseUrl)
    }

    @Test fun anotherNetworkIsNeitherSearchedNorUsed() = withRepository({ old, _ ->
        HubConnection(old, HubFailoverDeadlineTest.SECRET, true, approvedHomeNetworks = mapOf(old to "another network"))
    }) { repository, store, _, _ ->
        val before = store.profiles()
        HubFailoverDeadlineTest.FixtureHub(address()).use { hub ->
            assertTrue(withContext(Dispatchers.Main) { repository.approvedHomeAddresses() }.isEmpty())
            assertTrue(checkNotNull(withContext(Dispatchers.Main) { repository.useMovedHub(hub.url) }).retry)
            assertTrue("Nothing may reach it", hub.paths.isEmpty())
        }
        assertEquals(before, store.profiles())
    }

    @Test fun theNoticeAsksOnceAndListsTwoHubs() {
        var move by mutableStateOf(HubMove(found = listOf("http://192.168.1.23:17321")))
        val used = mutableListOf<String>()
        var dismissed = 0
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent {
            MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
                CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalHubMove provides move,
                    LocalHubMoveActions provides HubMoveActions(use = { used += it }, dismiss = { dismissed++ })) { HubMovedNotice() }
            }
        }
        compose.onNodeWithText("Your Hub may have moved to 192.168.1.23").assertIsDisplayed()
        compose.onNodeWithText("Use it").performClick()
        move = HubMove(found = move.found, checking = move.found.single())
        compose.onNodeWithText("Checking 192.168.1.23…").assertIsDisplayed()
        compose.onAllNodesWithText("Use it").assertCountEquals(0)
        move = HubMove(problem = "That Hub didn't accept your secret.")
        compose.onNodeWithText("That Hub didn't accept your secret. Nothing was changed.").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        move = HubMove(moved = "http://192.168.1.23:17321")
        compose.onNodeWithText("Your Hub moved to 192.168.1.23. The address was updated.").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
        move = HubMove(found = listOf("http://192.168.1.23:17321"), otherPort = true)
        compose.onNodeWithText("A Hub answers at 192.168.1.23:17321, but on a different port than yours. It may be another Hub.").assertIsDisplayed()
        compose.onNodeWithText("Use it").assertIsDisplayed()
        compose.onNodeWithText("Not now").assertIsDisplayed()
        move = HubMove(found = listOf("http://192.168.1.23:17321", "http://192.168.1.40:18000"))
        compose.onNodeWithText("Which one is yours?", substring = true).assertIsDisplayed()
        compose.onNodeWithText("192.168.1.40:18000").assertIsDisplayed()
        compose.onAllNodesWithText("Use it").assertCountEquals(2).onLast().performClick()
        compose.onNodeWithText("Not now").performClick()
        compose.runOnIdle {
            assertEquals(listOf("http://192.168.1.23:17321", "http://192.168.1.40:18000"), used)
            assertEquals(2, dismissed)
        }
    }
}
