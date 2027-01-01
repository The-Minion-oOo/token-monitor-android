package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.network.serviceStatusProviders
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopVersionTest {
    @Test fun `a version reads as the release it belongs to`() {
        assertEquals("v0.118.0", desktopVersionLabel("0.118.0"))
        assertEquals("v0.118.0", desktopVersionLabel("v0.118.0"))
        assertEquals("Rust Preview 7", desktopVersionLabel("0.1.0-preview.7"))
        assertEquals("v0.1.0-preview.x", desktopVersionLabel("0.1.0-preview.x"))
        assertEquals("", desktopVersionLabel(""))
    }

    @Test fun `each computer keeps the version it reports`() {
        val stats = HubProtocolParser.decodeStats("""{"devices":[{"deviceId":"a","agentVersion":"0.118.0","agentRuntime":"electron-widget"},{"deviceId":"b","agentVersion":"0.1.0-preview.7"},{"deviceId":"c"}]}""")
        assertEquals(listOf("0.118.0", "0.1.0-preview.7", ""), stats.devices.map { it.appVersion })
    }

    @Test fun `every service on the Status page has an icon`() {
        assertEquals(emptyList<String>(), serviceStatusProviders.map { it.id }.filter { upstreamToolAsset(it) == null })
    }

    @Test fun `home lists as many accounts as chosen and all of them when asked`() {
        val rows = (1..6).joinToString(",") { """{"provider":"codex","accountId":"$it","accountName":"Account $it","status":"ok","windows":[{"kind":"weekly","remainingPercent":${it * 10},"usedPercent":${100 - it * 10}}]}""" }
        val accounts = HubProtocolParser.decodeStats("""{"limits":{"providers":[$rows]}}""").limits.providers
        assertEquals(3, homeLimitAccounts(accounts, DisplayOptions()).size)
        assertEquals(5, homeLimitAccounts(accounts, DisplayOptions(homeLimitAccounts = 5)).size)
        assertEquals(6, homeLimitAccounts(accounts, DisplayOptions(homeLimitAccounts = 1, showEveryHomeLimit = true)).size)
    }
}
