package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.graphics.lerp
import io.github.theminionooo.tokenmonitor.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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

/** The generic notice while the Hub reconnects; the header shows it as a short label instead. */
internal fun hubReconnectingNotice(): String = appText(R.string.ui_hub_reconnecting, "Hub reconnecting. Showing the last successful snapshot.")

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
    val depth = palette.depth
    Canvas(modifier = Modifier.fillMaxWidth().height(if (depth == null) 6.dp else 8.dp)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(if (depth != null) palette.sunken.copy(alpha = 0.5f) else track ?: palette.sunken.copy(alpha = 0.55f), cornerRadius = radius)
        val filled = Size(size.width * animatedRatio.coerceIn(0.02f, 1f), size.height)
        if (depth == null) drawRoundRect(color, size = filled, cornerRadius = radius)
        else drawRoundRect(Brush.horizontalGradient(listOf(lerp(color, depth.cardBottom, 0.32f), color), endX = filled.width), size = filled, cornerRadius = radius)
    }
}

@Composable
internal fun TrendChart(values: List<Long>, height: androidx.compose.ui.unit.Dp, markerIndex: Int? = null) {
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
        // The day picked in the heatmap above: a dotted guide and a dot on the curve.
        markerIndex?.takeIf { reveal >= 0.999f && it in points.indices }?.let { index ->
            val point = points[index]
            drawLine(palette.muted.copy(alpha = 0.7f), Offset(point.x, 0f), Offset(point.x, baseline), strokeWidth = 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
            drawCircle(palette.shell, radius = 4.5.dp.toPx(), center = point)
            drawCircle(palette.accent, radius = 3.dp.toPx(), center = point)
        }
        if (reveal >= 0.999f && values.size > 1) {
            val peak = points[values.indices.maxBy { values[it] }]
            drawCircle(palette.shell, radius = 4.5.dp.toPx(), center = peak)
            drawCircle(lineColor, radius = 3.dp.toPx(), center = peak)
        }
    }
}

/** What the line under the total covers. */
@Composable
internal fun periodLineLabel(period: DashboardPeriod, line: PeriodLine): String = when {
    line.byMonth -> appText(R.string.home_line_by_month, "By month")
    period == DashboardPeriod.AllTime -> appText(R.string.home_line_by_day, "By day")
    period == DashboardPeriod.Yesterday -> appText(R.string.ui_7_days_0a8dd, "7 days")
    line.marksLast -> displayLabel("Last 7 days")
    else -> periodRangeLabel(period)
}

/** One soft line without an axis: its range is written below, and Activity and Trends have the figures. */
@Composable
internal fun PeriodLineChart(line: PeriodLine, label: String) {
    val color = LocalPalette.current.chart
    val card = LocalPalette.current.depth?.cardBottom ?: LocalPalette.current.shell
    Canvas(Modifier.padding(top = 8.dp).fillMaxWidth().height(44.dp)) {
        val top = line.values.max().coerceAtLeast(1L).toFloat()
        val inset = 5.dp.toPx()
        val points = line.values.mapIndexed { index, value ->
            Offset(inset + (size.width - inset * 2) * index / (line.values.size - 1), size.height - inset - (size.height - inset * 2) * value / top)
        }
        val path = smoothPath(points)
        val area = Path().apply { addPath(path); lineTo(points.last().x, size.height); lineTo(points.first().x, size.height); close() }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.34f), color.copy(alpha = 0f))))
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (line.marksLast) {
            drawCircle(card, 5.dp.toPx(), points.last())
            drawCircle(color, 3.5.dp.toPx(), points.last())
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(if (line.byMonth) "${monthLabel(line.start.toString())} – ${monthLabel(line.end.toString())}" else "${shortDate(line.start.toString())} – ${shortDate(line.end.toString())}",
            color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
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
internal fun EmptyDashboard(
    modifier: Modifier,
    message: String?,
    onOpenSettings: () -> Unit,
    hasConnection: Boolean = false,
    secretRejected: Boolean = false,
    onRetry: () -> Unit = {},
    homeNetwork: HomeNetworkRequest? = null,
) {
    when {
        !hasConnection -> Column(modifier = modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
            Text("Token Monitor", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(appText(R.string.ui_connect_a_hub_to_see_desktop_activity_here_tailscale_9635e, "Connect a Hub to see desktop activity here. Tailscale is recommended."), color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 7.dp))
            Spacer(Modifier.height(16.dp))
            Button(onClick = onOpenSettings) { Text(appText(R.string.ui_open_connection_settings_9249f, "OPEN CONNECTION SETTINGS")) }
            message?.let { StatusMessage(it, stale = true) }
        }
        secretRejected -> HubProblemCard(
            modifier = modifier,
            icon = Icons.Outlined.Lock,
            tone = DangerText,
            title = appText(R.string.ui_polish_pairing_rejected, "Pairing was rejected"),
            body = appText(R.string.ui_polish_pairing_rejected_body, "The Hub no longer accepts this phone's secret. Pair again from the desktop: Settings → Multi-device Sync."),
            primary = appText(R.string.ui_polish_pair_again, "Pair again") to onOpenSettings,
            secondary = null,
        )
        homeNetwork != null -> HubProblemCard(
            modifier = modifier,
            icon = Icons.Outlined.Lock,
            tone = Accent,
            title = appText(R.string.home_network_question, "Is this your home network?"),
            body = listOfNotNull(homeNetworkDetail(), homeNetwork.problem).joinToString("\n\n"),
            primary = appText(R.string.home_network_confirm, "Confirm home network") to homeNetwork.confirm,
            secondary = appText(R.string.ui_polish_connection_settings, "Connection settings") to onOpenSettings,
        )
        LocalHubMove.current.shown -> Box(modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { HubMovedNotice() }
        message != null -> HubProblemCard(
            modifier = modifier,
            icon = Icons.Outlined.Warning,
            tone = OrangeText,
            title = appText(R.string.ui_polish_cant_reach_hub, "Can't reach your Hub"),
            body = message,
            primary = appText(R.string.ui_polish_try_again, "Try again") to onRetry,
            secondary = appText(R.string.ui_polish_connection_settings, "Connection settings") to onOpenSettings,
        )
        else -> LoadingSkeleton(modifier)
    }
}

/** A plain card for a saved Hub that can't deliver data: what happened, one sentence, and the button that fixes it. */
@Composable
private fun HubProblemCard(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: Color,
    title: String,
    body: String,
    primary: Pair<String, () -> Unit>,
    secondary: Pair<String, () -> Unit>?,
) {
    Box(modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Surface(color = Overlay, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, StrongLine), modifier = Modifier.fillMaxWidth().layerCard()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(body, color = Muted, style = MaterialTheme.typography.bodySmall)
                FitOrStack(gap = 8.dp, modifier = Modifier.padding(top = 2.dp)) {
                    Button(onClick = primary.second) { Text(primary.first, maxLines = 1) }
                    secondary?.let { (label, action) -> OutlinedButton(onClick = action) { Text(label, maxLines = 1) } }
                }
            }
        }
    }
}

/** Buttons side by side when their labels fit on one line each, otherwise under each other at full width. */
@Composable
internal fun FitOrStack(gap: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier.fillMaxWidth()) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val natural = measurables.sumOf { it.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) } + gapPx * (measurables.size - 1).coerceAtLeast(0)
        val width = constraints.maxWidth
        if (natural <= width) {
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, height) {
                var x = 0
                placeables.forEach { it.placeRelative(x, (height - it.height) / 2); x += it.width + gapPx }
            }
        } else {
            val placeables = measurables.map { it.measure(androidx.compose.ui.unit.Constraints.fixedWidth(width)) }
            val height = placeables.sumOf { it.height } + gapPx * (placeables.size - 1).coerceAtLeast(0)
            layout(width, height) {
                var y = 0
                placeables.forEach { it.placeRelative(0, y); y += it.height + gapPx }
            }
        }
    }
}

/** While the first snapshot loads, show the shape of Home so the screen doesn't look broken or empty. */
@Composable
private fun LoadingSkeleton(modifier: Modifier) {
    val motionEnabled = LocalInteractionMotion.current
    val pulse = if (motionEnabled) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
        transition.animateFloat(0.05f, 0.10f, androidx.compose.animation.core.infiniteRepeatable(tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "skeleton pulse").value
    } else 0.07f
    val block = Ink.copy(alpha = pulse)
    @Composable fun Bar(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp = 10.dp) =
        Box(Modifier.width(width).height(height).background(block, RoundedCornerShape(4.dp)))
    @Composable fun Rows(count: Int) = repeat(count) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.size(8.dp).background(block, CircleShape))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap + 2.dp)) { Bar(110.dp); Bar(48.dp, 8.dp) }
            Bar(44.dp)
            Spacer(Modifier.width(12.dp))
            Bar(28.dp)
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MutedCopy(appText(R.string.ui_connecting_to_your_hub_588c6, "Connecting to your Hub…"))
        Text(appText(R.string.ui_total_tokens_7ea54, "TOTAL TOKENS"), color = Muted, style = MaterialTheme.typography.labelMedium)
        Bar(210.dp, 40.dp)
        Bar(48.dp)
        listOf(appText(R.string.ui_limits_83fa9, "LIMITS") to 2, appText(R.string.ui_tools_9d0e5, "TOOLS") to 3, appText(R.string.ui_models_441ba, "MODELS") to 3).forEach { (title, rows) ->
            Text(title, color = Muted, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Rows(rows)
        }
    }
}

/** Space between a row's title and the line under it, so descenders never touch the subtitle. */
internal val TitleSubtitleGap = 3.dp

/**
 * A meter split into coloured parts. The parts share the filled length [ratio] in proportion to
 * their weights, with a 1 dp gap between them, over the same track as [UsageBar].
 */
@Composable
internal fun StackedUsageBar(ratio: Float, parts: List<Pair<Color, Float>>, height: androidx.compose.ui.unit.Dp = if (LocalPalette.current.depth == null) 6.dp else 8.dp) {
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

/** The Hub waits for approval of this network. [problem] is what stopped the last attempt to give it. */
internal class HomeNetworkRequest(val problem: String?, val busy: Boolean, val confirm: () -> Unit)

internal fun homeNetworkDetail(): String = appText(R.string.home_network_question_detail,
    "Over home Wi-Fi, your Hub secret is only sent on a network you've approved. Confirm this one if it's yours.")

/** Above saved data while the Hub waits for approval: what happened and the button that settles it. */
@Composable
internal fun HomeNetworkNotice(request: HomeNetworkRequest) {
    Surface(color = Overlay, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, StrongLine), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(request.problem ?: appText(R.string.home_network_notice, "New home network. Showing saved data."), color = Ink,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            TextButton(onClick = request.confirm, enabled = !request.busy) { Text(appText(R.string.home_network_confirm_short, "Confirm"), color = Accent) }
        }
    }
}
