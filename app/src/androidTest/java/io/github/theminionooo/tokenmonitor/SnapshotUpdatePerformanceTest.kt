package io.github.theminionooo.tokenmonitor

import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.DecodedBodies
import io.github.theminionooo.tokenmonitor.data.decodeStatsUpdate
import io.github.theminionooo.tokenmonitor.data.network.HubStreamEvent
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.protocol.StatsStreamReceiver
import io.github.theminionooo.tokenmonitor.data.protocol.encodeStreamStats
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Generated payloads only; allocation and timing observations have no device-dependent thresholds. */
class SnapshotUpdatePerformanceTest {
    @Test fun completeUpdatesRetainDataWithoutTheJsonRoundTrip() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.filesDir, "performance").apply { mkdirs() }
        File(directory, "snapshot-updates.json").writeText(measureStreamStatsDecoding().toString())
    }

    private fun measureStreamStatsDecoding(): JsonArray = buildJsonArray {
        for (size in listOf(260_000, 1024 * 1024)) {
            val wire = SyntheticPerformanceSnapshot.create(size).wire
            val tree = requireNotNull(StatsStreamReceiver().receive(HubStreamEvent("snapshot", wire.stats))?.completeStats)
            val bodies = DecodedBodies()
            val previous = decodeStatsUpdate(wire, emptyList(), bodies)
            val expected = previous.copy(capturedAt = wire.capturedAt + 1000)
            for (direct in listOf(false, true, true, false, false, true)) {
                fun decode(): HubSnapshot = decodeStatsUpdate(
                    wire.copy(stats = encodeStreamStats(tree), capturedAt = expected.capturedAt),
                    previous.stats.devices, bodies, previous,
                    decodedStats = if (direct) HubProtocolParser.decodeStats(tree) else null,
                )
                repeat(5) { decode() }
                System.gc()
                SystemClock.sleep(100)
                val allocatedBefore = Debug.getRuntimeStat("art.gc.bytes-allocated")!!.toLong()
                val start = SystemClock.elapsedRealtimeNanos()
                val repeats = 12
                var updated = previous
                repeat(repeats) { updated = decode() }
                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1e6 / repeats
                val allocated = (Debug.getRuntimeStat("art.gc.bytes-allocated")!!.toLong() - allocatedBefore) / repeats
                assertEquals(expected, updated)
                assertSame(previous.stats.periods, updated.stats.periods)
                assertSame(previous.today.sessions, updated.today.sessions)
                add(buildJsonObject {
                    put("statsBytes", wire.stats.toByteArray().size)
                    put("path", if (direct) "tree" else "text")
                    put("meanMs", elapsed)
                    put("allocatedBytesPerUpdate", allocated)
                })
            }
        }
    }
}
