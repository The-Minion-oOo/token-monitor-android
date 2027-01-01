package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.ServiceHealth
import io.github.theminionooo.tokenmonitor.domain.ServiceProviderStatus
import io.github.theminionooo.tokenmonitor.domain.ServiceStatusSnapshot
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.ui.DashboardPeriod
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalDisplayChange
import io.github.theminionooo.tokenmonitor.ui.LocalDisplayOptions
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.ServiceStatusState
import io.github.theminionooo.tokenmonitor.ui.deviceItems
import io.github.theminionooo.tokenmonitor.ui.live.SpeedChart
import io.github.theminionooo.tokenmonitor.ui.live.SpeedHistory
import io.github.theminionooo.tokenmonitor.ui.statusItems
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeStatusSpeedTest {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val palette = Palette.from(InterfaceTheme.Light)
        MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalNow provides System.currentTimeMillis(), content = content)
        }
    }

    @Test fun aHiddenServiceLeavesTheListAndTheCounts() {
        fun service(id: String, label: String, health: ServiceHealth) = ServiceProviderStatus(id, label, "https://example.com/$id", health, "All Systems Operational", 0, 0, 0, System.currentTimeMillis())
        val services = listOf(service("claude", "Claude", ServiceHealth.Ok), service("zed", "Zed", ServiceHealth.Degraded), service("kimi", "Kimi", ServiceHealth.Ok))
        var options by mutableStateOf(DisplayOptions())
        show {
            CompositionLocalProvider(LocalDisplayOptions provides options, LocalDisplayChange provides { options = it }) {
                LazyColumn { statusItems(HubSnapshot(), HubRepositoryState(), ServiceStatusState(snapshot = ServiceStatusSnapshot(services, System.currentTimeMillis())), options.hiddenServices) {} }
            }
        }
        compose.onNodeWithText("Degraded 1", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Choose services", useUnmergedTree = true).performClick()
        compose.onNode(hasText("Zed") and isToggleable()).performClick()
        assertEquals(setOf("zed"), options.hiddenServices)
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Zed", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("Degraded 1", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("1 hidden", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Choose services", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Show all").performClick()
        assertTrue(options.hiddenServices.isEmpty())
    }

    @Test fun eachComputerNamesItsVersion() {
        val at = Instant.now()
        fun device(id: String, name: String, extra: String) = """{"deviceId":"$id","hostname":"$name","osName":"Windows","osVersion":"11 24H2","updatedAt":"$at","periods":{"today":{"totalTokens":1}}$extra}"""
        val stats = HubProtocolParser.decodeStats("""{"devices":[${device("a", "Studio", ""","agentVersion":"0.118.0"""")},${device("b", "Laptop", ""","agentVersion":"0.1.0-preview.7"""")},${device("c", "Older", "")}]}""")
        show { LazyColumn { deviceItems(stats.devices, DashboardPeriod.Today) } }
        compose.onNodeWithText("Windows 11 24H2 · v0.118.0", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Windows 11 24H2 · Rust Preview 7", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Windows 11 24H2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun theNewChoicesAreKept() {
        val real = ApplicationProvider.getApplicationContext<Context>()
        val isolated = object : android.content.ContextWrapper(real) {
            override fun getSharedPreferences(name: String, mode: Int) = real.getSharedPreferences("home-status-speed-test-$name", mode)
        }
        isolated.getSharedPreferences("display_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        try {
            val first = DisplayPreferences(isolated).options.value
            assertEquals(Triple(3, false, emptySet<String>()), Triple(first.homeLimitAccounts, first.homeActivityTokens, first.hiddenServices))
            DisplayPreferences(isolated).setOptions(first.copy(homeLimitAccounts = 7, homeActivityTokens = true, hiddenServices = setOf("zed", "minimax-intl")))
            val next = DisplayPreferences(isolated).options.value
            assertEquals(Triple(7, true, setOf("zed", "minimax-intl")), Triple(next.homeLimitAccounts, next.homeActivityTokens, next.hiddenServices))
        } finally {
            isolated.getSharedPreferences("display_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun theSpeedChartWaitsThenTellsTheHighest() {
        val history = SpeedHistory()
        fun offer(output: Long, duration: Long) = history.offer(UsagePeriod(throughputAvailable = true, timedTokens = output, timedOutputTokens = output, timedDurationMs = duration), "test", SystemClock.elapsedRealtime())
        show { Column { SpeedChart(history, burn = false, running = true) } }
        compose.onNodeWithContentDescription("LAST 5 MINUTES. Waiting for new usage…").assertIsDisplayed()
        compose.runOnIdle { offer(100, 1_000); SystemClock.sleep(5); offer(242, 2_000); SystemClock.sleep(5); offer(300, 3_000) }
        compose.onNodeWithContentDescription("LAST 5 MINUTES. Highest: 142").assertIsDisplayed()
    }
}
