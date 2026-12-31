package io.github.theminionooo.tokenmonitor.widget

import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class WidgetDeckDataTest {
    @Test fun `a failed background run uses the existing stale label and preserves figures`() {
        val before = prepareWidgetDeck(snapshot, WidgetSession(), capturedAt, ZoneOffset.UTC, Locale.US)
        val failed = prepareWidgetDeck(snapshot.copy(stale = true), WidgetSession(), capturedAt, ZoneOffset.UTC, Locale.US)
        assertEquals("STALE", failed.status)
        assertEquals(before.tools, failed.tools)
        assertEquals(before.week, failed.week)
        assertEquals(snapshot.capturedAt, failed.snapshot?.capturedAt)
        assertFalse(failed.liveEnabled)
    }
    private val capturedAt = Instant.parse("2026-09-04T15:35:10Z").toEpochMilli()
    private val snapshot = HubProtocolParser.decodeSnapshot(
        healthRaw = resource("v0.54.0", "health.json"),
        statsRaw = resource("v0.54.0", "stats.json"),
        devicesRaw = resource("v0.54.0", "devices.json"),
        historyRaw = resource("v0.54.0", "history.json"),
        subscriptionsRaw = resource("v0.54.0", "subscriptions.json"),
        capturedAt = capturedAt,
    )

    @Test fun `deck has four stable manually ordered pages`() {
        assertEquals(
            listOf(WidgetDeckPage.Overview, WidgetDeckPage.Limits, WidgetDeckPage.Breakdown, WidgetDeckPage.Activity),
            WidgetDeckPage.entries,
        )
    }

    @Test fun `one snapshot prepares every page without inventing data`() {
        val data = prepareWidgetDeck(snapshot, WidgetSession(), capturedAt + 60_000, ZoneOffset.UTC, Locale.US)

        assertTrue(data.hasData)
        assertEquals(2, data.tools.size)
        assertEquals("codex", data.tools.first().name)
        assertEquals(2, data.models.size)
        assertEquals(1, data.limitGroups.single().windows.size)
        assertEquals(3, data.week.size)
        assertEquals(3, data.activeDays)
        assertFalse(data.liveEnabled)
        assertEquals("SAVED", data.status)
    }

    @Test fun `live stale offline and empty states stay distinct`() {
        val live = prepareWidgetDeck(
            snapshot,
            WidgetSession(enabled = true, connected = true, expiresAt = capturedAt + 3_600_000),
            capturedAt + 60_000,
            ZoneOffset.UTC,
            Locale.US,
        )
        assertEquals("LIVE", live.status)
        assertEquals("15:35", live.readingTime)
        assertTrue(live.liveEnabled)

        val stale = prepareWidgetDeck(snapshot, WidgetSession(), capturedAt + 600_000, ZoneOffset.UTC, Locale.US)
        assertEquals("STALE", stale.status)

        val offline = prepareWidgetDeck(snapshot, WidgetSession(note = "Hub offline · retrying", connectionFailed = true), capturedAt + 60_000, ZoneOffset.UTC, Locale.US)
        assertEquals("OFFLINE", offline.status)
        assertTrue(offline.statusDescription.contains("Hub offline"))

        val approval = prepareWidgetDeck(snapshot, WidgetSession(homeNetworkApprovalRequired = true), capturedAt + 60_000, ZoneOffset.UTC, Locale.US)
        assertEquals("OPEN APP", approval.status)
        // The date stays with a saved time, so a frame left up overnight can't pass for today's.
        assertTrue(checkNotNull(approval.readingTime).matches(Regex("""\d+/\d+ 15:35""")))

        val empty = prepareWidgetDeck(null, WidgetSession(refreshing = true), capturedAt, ZoneOffset.UTC, Locale.US)
        assertFalse(empty.hasData)
        assertEquals("UPDATING", empty.status)
        assertTrue(empty.emptyMessage.startsWith("Refreshing"))
    }

    @Test fun `normal live expiry keeps saved status and its explanatory note`() {
        val expires = WidgetSession(snapshot = snapshot, note = "Live session ended")
        val data = prepareWidgetDeck(snapshot, expires, capturedAt + 1_000, ZoneOffset.UTC, Locale.US)
        assertEquals("SAVED", data.status)
        assertTrue(checkNotNull(data.readingTime).endsWith(" 15:35"))
        assertTrue(data.statusDescription.contains("Live session ended"))
        assertFalse(data.liveEnabled)
    }

    private fun resource(version: String, name: String): String = checkNotNull(
        javaClass.classLoader?.getResourceAsStream("protocol/$version/$name"),
    ).bufferedReader().use { it.readText() }
}
