package io.github.theminionooo.tokenmonitor.ui.recap

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.RecapRange
import io.github.theminionooo.tokenmonitor.domain.buildRecap
import io.github.theminionooo.tokenmonitor.domain.recapSources
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecapScenesTest {
    private fun scenes(count: Int, year: Boolean): RecapScenes {
        val end = LocalDate.of(2026, 12, 31)
        val rows = List(count) {
            val tokens = 1_000L + it * 37L % 900 + if (it == count / 2) 90_000 else 0
            HistoryPoint(end.minusDays(it.toLong()).toString(), tokens, 1.0, activeTimeMs = 60_000,
                perClient = mapOf("claude" to HistoryAttribution(tokens / 2), "codex" to HistoryAttribution(tokens - tokens / 2)), perModel = mapOf("m" to HistoryAttribution(tokens)))
        }
        val data = buildRecap(recapSources(rows, emptyList(), emptyList()), RecapRange(if (year) null else java.time.YearMonth.of(2026, 12), 2026, end))!!
        val colors = List(5) { floatArrayOf(.5f, .6f, .7f) }
        return RecapScenes(data, colors, colors, shortArrayOf(10, 10, 200, 300))
    }

    @Test fun everyShapeHasARealPlaceForEverySpark() {
        for ((count, year) in listOf(365 to true, 31 to false, 3 to false, 1 to true)) {
            val scenes = scenes(count, year)
            for (shape in Shape.entries) {
                scenes.form(shape, byDay = true, byHeight = false)
                scenes.form(shape, byDay = false, byHeight = true)
                assertTrue("$shape of $count days", scenes.pos.all { it.isFinite() } && scenes.col.all { it.isFinite() } && scenes.seed.all { it.isFinite() })
            }
            assertTrue(scenes.boxes().all { it.isFinite() })
        }
    }

    @Test fun theRideMovesForwardAndStopsBeforeTheStreetEnds() {
        for ((count, year) in listOf(365 to true, 31 to false, 3 to false)) {
            val scenes = scenes(count, year)
            var last = -1f
            for (i in 0..200) {
                val ride = scenes.ride(scenes.rideSeconds * i / 200)
                assertTrue(ride.travel >= last && ride.y.isFinite() && ride.z.isFinite() && ride.yaw.isFinite())
                last = ride.travel
            }
            assertTrue(last <= maxOf(1f, scenes.streetEnd - 1.5f) + .01f)
            assertEquals(1f, scenes.ride(scenes.rideSeconds + 8).lift, .001f)
        }
    }

    /** The backing has to hold even when a chapter flashes pure white behind it. */
    @Test fun wordsStayReadableOverTheBrightestScene() {
        val ground = RecapGround.compositeOver(Color.White).luminance()
        for (words in listOf(RecapInk, RecapMuted, RecapMint)) assertTrue((words.luminance() + .05f) / (ground + .05f) >= 7f)
        val button = Color(0xFF17201C).luminance()
        assertTrue((RecapMint.luminance() + .05f) / (button + .05f) >= 7f)
    }
}
