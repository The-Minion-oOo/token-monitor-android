package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.StorageReading
import io.github.theminionooo.tokenmonitor.domain.SystemHistory
import io.github.theminionooo.tokenmonitor.domain.SystemReading
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LimitAccountRow
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.system.HomeSystem
import io.github.theminionooo.tokenmonitor.ui.system.LocalSystem
import io.github.theminionooo.tokenmonitor.ui.system.SystemPanel
import io.github.theminionooo.tokenmonitor.ui.system.SystemState
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DesktopV118InteractionTest {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val palette = Palette.from(InterfaceTheme.Light)
        MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalNow provides System.currentTimeMillis()) {
                Column(Modifier.verticalScroll(rememberScrollState())) { content() }
            }
        }
    }

    @Test fun drivesShowWhatIsUsedAndAvailable() {
        val at = Instant.now()
        val devices = listOf("desk" to "Workstation", "older" to "Travel laptop").joinToString(",") { (id, name) -> """{"deviceId":"$id","hostname":"$name","updatedAt":"$at","periods":{"today":{"totalTokens":1}}}""" }
        val snapshot = HubProtocolParser.decodeSnapshot("""{"ok":true,"role":"hub"}""", """{"updatedAt":"$at","periods":{"today":{"totalTokens":2}},"devices":[$devices]}""", null, null, null, at.toEpochMilli())
        fun reading(id: String, storage: StorageReading?) = listOf(SystemReading(id, at.toEpochMilli(), 20.0, 30.0, 8e9, 16e9, storage = storage))
        val state = SystemState(loaded = true, sharing = setOf("desk", "older"), history = SystemHistory(mapOf("desk" to reading("desk", StorageReading(1e12, 380.2e9)), "older" to reading("older", null))))
        show {
            CompositionLocalProvider(LocalSystem provides state) {
                HomeSystem(snapshot)
                SystemPanel(snapshot, active = true, source = "test")
            }
        }
        // Home, then the card. The older desktop has no row at all.
        compose.onNodeWithText("380.2 GB available", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("62%", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Used 619.8 GB", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Available 380.2 GB", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Storage", useUnmergedTree = true).assertCountEquals(2)
        fun top(name: String) = compose.onAllNodesWithText(name, useUnmergedTree = true).let { all -> all[all.fetchSemanticsNodes().lastIndex].fetchSemanticsNode().positionInRoot.y }
        assertTrue("By name at first", top("Travel laptop") < top("Workstation"))
        compose.onNodeWithText("Sort: Name").performScrollTo().performClick()
        compose.onAllNodesWithText("Storage", useUnmergedTree = true).let { rows -> rows[rows.fetchSemanticsNodes().lastIndex].performClick() }
        compose.waitForIdle()
        assertTrue("The fullest computer comes first", top("Workstation") < top("Travel laptop"))
    }

    @Test fun vercelShowsItsMoneyBesideItsLimits() {
        val account = HubProtocolParser.decodeStats("""{"limits":{"providers":[{"provider":"vercel","status":"ok","source":"api","windows":[
            {"kind":"session","label":"5-hour","used":0.21,"limit":1,"remaining":0.79,"usedPercent":21,"remainingPercent":79,"currency":"USD","showMeter":true},
            {"kind":"billing","metric":"credits","label":"Token Pass","used":1.4,"limit":5,"remaining":3.6,"usedPercent":28,"remainingPercent":72,"currency":"USD","showMeter":true},
            {"kind":"billing","metric":"credits","label":"Gateway Credits","remaining":7.25,"currency":"USD","showMeter":false}]},
            {"provider":"vercel","status":"unauthorized","source":"api","windows":[]}]}}""").limits.providers
        show { account.forEach { LimitAccountRow(it, DisplayOptions()) } }
        compose.onAllNodesWithText("Vercel").assertCountEquals(2)
        listOf("79% left", "72% left", "$3.60 / $5.00", "Gateway Credits", "$7.25", "Update API key").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }
}
