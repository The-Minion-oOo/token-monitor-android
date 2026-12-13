package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.max

/*
 * Small building blocks: status lines, muted copy, usage bars, the trend line, and the empty state.
 */
@Composable
internal fun StatusLine(label: String, value: String, color: Color = Ink) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.45f), maxLines = 1)
        Text(value, color = color, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.55f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun StatusMessage(message: String, stale: Boolean) {
    Text(message, color = if (stale) OrangeText else Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
internal fun MutedCopy(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = modifier, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun UsageBar(ratio: Float, color: Color, track: Color? = null) {
    val motionEnabled = LocalInteractionMotion.current
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(if (motionEnabled) 360 else 0, easing = DesktopEaseOut),
        label = "usage bar",
    )
    val palette = LocalPalette.current
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(track ?: palette.sunken.copy(alpha = 0.55f), cornerRadius = radius)
        drawRoundRect(color, size = Size(size.width * animatedRatio.coerceIn(0.02f, 1f), size.height), cornerRadius = radius)
    }
}

@Composable
internal fun TrendChart(values: List<Long>, height: androidx.compose.ui.unit.Dp) {
    val reveal = rememberChartReveal(values.size)
    val palette = LocalPalette.current
    // A deeper blue holds up on light themes; a custom chart colour always wins.
    val lineColor = if (palette.chart != palette.blue) palette.chart else if (palette.isLight) Color(0xFF2E7BD6) else palette.blue
    Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
        if (values.isEmpty()) return@Canvas
        val maximum = max(values.maxOrNull()?.toFloat() ?: 1f, 1f) / reveal.coerceAtLeast(0.001f)
        val step = if (values.size == 1) 0f else size.width / (values.size - 1)
        val baseline = size.height - 1.dp.toPx()
        val points = values.mapIndexed { index, value ->
            Offset(index * step, size.height - ((value.toFloat() / maximum) * (size.height - 12.dp.toPx())) - 6.dp.toPx())
        }
        val path = smoothPath(points)
        // Soft fill under the curve, like the desktop's trend: strongest at the line, gone at the baseline.
        val fill = Path().apply {
            addPath(path)
            lineTo(points.last().x, baseline)
            lineTo(points.first().x, baseline)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0f)), startY = points.minOf { it.y }, endY = baseline))
        drawLine(palette.line, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 1.dp.toPx())
        drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (reveal >= 0.999f && values.size > 1) {
            val peak = points[values.indices.maxBy { values[it] }]
            drawCircle(palette.shell, radius = 4.5.dp.toPx(), center = peak)
            drawCircle(lineColor, radius = 3.dp.toPx(), center = peak)
        }
    }
}

/** Monotone cubic through [points]: smooth, and never overshoots above a peak or below a dip. */
internal fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path
    val n = points.size
    val slopes = (0 until n - 1).map { i -> (points[i + 1].y - points[i].y) / (points[i + 1].x - points[i].x).coerceAtLeast(0.0001f) }
    val tangents = FloatArray(n) { i ->
        when (i) {
            0 -> slopes[0]
            n - 1 -> slopes[n - 2]
            else -> if (slopes[i - 1] * slopes[i] <= 0f) 0f else {
                // Fritsch–Carlson limit: a tangent steeper than three times either neighbouring slope would overshoot.
                val limit = 3f * minOf(kotlin.math.abs(slopes[i - 1]), kotlin.math.abs(slopes[i]))
                ((slopes[i - 1] + slopes[i]) / 2f).coerceIn(-limit, limit)
            }
        }
    }
    for (i in 0 until n - 1) {
        val a = points[i]
        val b = points[i + 1]
        val dx = (b.x - a.x) / 3f
        path.cubicTo(a.x + dx, a.y + tangents[i] * dx, b.x - dx, b.y - tangents[i + 1] * dx, b.x, b.y)
    }
    return path
}

@Composable
internal fun EmptyDashboard(modifier: Modifier, message: String?, onOpenSettings: () -> Unit, hasConnection: Boolean = false) {
    Column(modifier = modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
        Text("Token Monitor", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(if (hasConnection) appText(R.string.ui_waiting_for_activity_from_your_saved_hub_e67ff, "Waiting for activity from your saved Hub.") else appText(R.string.ui_connect_a_hub_to_see_desktop_activity_here_tailscale_9635e, "Connect a Hub to see desktop activity here. Tailscale is recommended."), color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 7.dp))
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenSettings) { Text(appText(R.string.ui_open_connection_settings_9249f, "OPEN CONNECTION SETTINGS")) }
        message?.let { StatusMessage(it, stale = true) }
    }
}

/** Space between a row's title and the line under it, so descenders never touch the subtitle. */
internal val TitleSubtitleGap = 3.dp

/**
 * A meter split into coloured parts. The parts share the filled length [ratio] in proportion to
 * their weights, with a 1 dp gap between them, over the same track as [UsageBar].
 */
@Composable
internal fun StackedUsageBar(ratio: Float, parts: List<Pair<Color, Float>>, height: androidx.compose.ui.unit.Dp = 6.dp) {
    val motionEnabled = LocalInteractionMotion.current
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(if (motionEnabled) 360 else 0, easing = DesktopEaseOut),
        label = "stacked usage bar",
    )
    val palette = LocalPalette.current
    val visible = parts.filter { it.second > 0f }
    Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(palette.sunken.copy(alpha = 0.55f), cornerRadius = radius)
        val total = visible.sumOf { it.second.toDouble() }.toFloat().takeIf { it > 0f } ?: return@Canvas
        val gap = 1.dp.toPx()
        val filled = size.width * animatedRatio.coerceIn(0.02f, 1f) - gap * (visible.size - 1).coerceAtLeast(0)
        var x = 0f
        visible.forEach { (color, weight) ->
            val w = (filled * weight / total).coerceAtLeast(1f)
            drawRoundRect(color, topLeft = Offset(x, 0f), size = Size(w, size.height), cornerRadius = radius)
            x += w + gap
        }
    }
}
