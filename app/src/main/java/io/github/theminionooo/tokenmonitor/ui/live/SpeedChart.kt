package io.github.theminionooo.tokenmonitor.ui.live

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.ui.*
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

internal data class SpeedPoint(val at: Long, val perSecond: Double, val perMinute: Double)

/** The Hub's speed over the last five minutes. Only the time the app was open is known, so it starts empty. */
internal class SpeedHistory {
    private var tracker = LiveThroughputTracker()
    private var source: String? = null
    private val points = ArrayDeque<SpeedPoint>()
    var revision by mutableIntStateOf(0)
        private set

    fun offer(period: UsagePeriod, source: String?, now: Long) {
        if (source != this.source) {
            this.source = source
            tracker = LiveThroughputTracker()
            points.clear()
            revision++
        }
        val reading = tracker.offer(period, now) ?: return
        // Between updates the tracker repeats its last reading until it expires. Only new usage is a point.
        if (reading.models.none { it.observedAt == now }) return
        while (points.isNotEmpty() && now - points.first().at > SPAN) points.removeFirst()
        points.addLast(SpeedPoint(now, reading.outputPerSecond, reading.tokensPerMinute))
        revision++
    }

    fun recent(now: Long): List<SpeedPoint> = points.filter { now - it.at in 0..SPAN }

    companion object {
        const val SPAN = 5 * 60_000L
        private const val PAUSE = 30_000L

        /** A line joins points of steady work. A pause leaves a gap, because nothing was measured in it. */
        fun runs(points: List<SpeedPoint>): List<List<SpeedPoint>> = buildList<MutableList<SpeedPoint>> {
            points.forEach { point -> if (isEmpty() || point.at - last().last().at > PAUSE) add(mutableListOf(point)) else last().add(point) }
        }
    }
}

internal val LocalSpeedHistory = compositionLocalOf { SpeedHistory() }

/** Notes the speed on every view, so Live Flow has the last minutes when it opens. Settings pauses live updates, which leaves a gap. */
@Composable
internal fun RecordSpeed(snapshot: HubSnapshot?, active: Boolean, source: String?, history: SpeedHistory) {
    LaunchedEffect(snapshot?.capturedAt, active, source) {
        if (snapshot != null && active && !snapshot.fromCache) history.offer(snapshot.today, source, SystemClock.elapsedRealtime())
    }
}

internal fun flowSpeed(value: Double): String = if (value >= 100) formatTokens(value.roundToLong()) else formatLiveRate(value)

@Composable
internal fun SpeedChart(history: SpeedHistory, burn: Boolean, running: Boolean) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val revision = history.revision
    LaunchedEffect(history, revision) {
        do {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        } while (history.recent(now).isNotEmpty())
    }
    val points = remember(history, revision, now) { history.recent(now) }
    if (points.isEmpty() && !running) return
    fun value(point: SpeedPoint) = if (burn) point.perMinute else point.perSecond
    val highest = points.maxOfOrNull(::value) ?: 0.0
    val title = appText(R.string.flow_last_minutes, "LAST 5 MINUTES")
    val top = appText(R.string.flow_highest, "Highest: %1\$s", flowSpeed(highest))
    val waiting = appText(R.string.flow_speed_waiting, "Waiting for new usage…")
    Column(
        Modifier.fillMaxWidth().layerCard().cardInset().clearAndSetSemantics { contentDescription = "$title. ${if (points.isEmpty()) waiting else top}" },
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (points.isNotEmpty()) Text(top, color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        val color = Accent
        val line = Line
        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
            if (points.isEmpty()) Text(waiting, color = Muted, style = MaterialTheme.typography.labelSmall)
            Canvas(Modifier.fillMaxSize()) {
                val inset = 5.dp.toPx()
                val base = size.height - 1.dp.toPx()
                drawLine(line, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
                fun place(point: SpeedPoint) = Offset(
                    ((size.width - inset) * (1 - (now - point.at).toFloat() / SpeedHistory.SPAN)),
                    base - ((base - inset) * (value(point) / highest.coerceAtLeast(1.0))).toFloat(),
                )
                SpeedHistory.runs(points).forEach { run ->
                    val spots = run.map(::place)
                    if (spots.size == 1) drawCircle(color, 1.5.dp.toPx(), spots.single())
                    else {
                        val path = Path().apply { spots.forEachIndexed { index, spot -> if (index == 0) moveTo(spot.x, spot.y) else lineTo(spot.x, spot.y) } }
                        val area = Path().apply { addPath(path); lineTo(spots.last().x, base); lineTo(spots.first().x, base); close() }
                        drawPath(area, color.copy(alpha = 0.13f))
                        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                points.lastOrNull()?.let { drawCircle(color, 4.dp.toPx(), place(it)) }
            }
        }
        Row {
            Text(appText(R.string.flow_minutes_ago, "5 min ago"), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(appText(R.string.flow_now, "now"), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
