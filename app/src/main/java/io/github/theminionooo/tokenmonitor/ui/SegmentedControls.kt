package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

@Composable
internal fun ChoiceGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TactileSegmentedControl(options = options, selected = selected, modifier = modifier, onSelect = onSelect)
}

private val SegmentGap = 2.dp
private val SegmentTrackInset = 3.dp
private val SegmentLabelInset = 4.dp

/** What the labels need at the current text size: a width for each segment and one height for all of them. */
private class SegmentSizes(val widths: List<Dp>, val labelHeight: Dp) {
    /** The narrowest track that shows every label whole. */
    val trackWidth: Dp get() = widths.fold(0.dp) { sum, width -> sum + width } + SegmentGap * (widths.size - 1) + SegmentTrackInset * 2
}

@Composable
private fun rememberSegmentSizes(labels: List<String>): SegmentSizes {
    // Measured as the chosen label is drawn, so choosing one never changes what fits.
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(labels, style, density, measurer) {
        val measured = labels.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size }
        with(density) { SegmentSizes(measured.map { (it.width + 1).toDp() + SegmentLabelInset * 2 }, measured.maxOf { it.height }.toDp()) }
    }
}

/**
 * Equal segments while every label fits one. Otherwise each follows its label and shares what room is left; when
 * there is none, the result is wider than [available] and the control scrolls.
 */
internal fun segmentWidths(needed: List<Dp>, available: Dp): List<Dp> {
    val equal = available / needed.size
    if (needed.all { it <= equal }) return needed.map { equal }
    val spare = (available - needed.fold(0.dp) { sum, width -> sum + width }).coerceAtLeast(0.dp) / needed.size
    return needed.map { it + spare }
}

/** A width for a control that sits beside other content: [preferred], or more when its labels need it, up to [max]. */
@Composable
internal fun segmentedWidth(labels: List<String>, preferred: Dp, max: Dp = 240.dp): Dp =
    rememberSegmentSizes(labels).trackWidth.coerceIn(preferred, max)

/** Two controls side by side, or one above the other when either would have to scroll in its half. */
@Composable
internal fun ChoiceGroupPair(
    firstLabels: List<String>,
    secondLabels: List<String>,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    val needed = maxOf(rememberSegmentSizes(firstLabels).trackWidth, rememberSegmentSizes(secondLabels).trackWidth)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (needed <= (maxWidth - 8.dp) / 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Desktop-style segmented control with a sliding indicator and light touch feedback. Labels are never cut:
 * the control grows with the text size, and scrolls sideways when its labels need more than the full width.
 */
@Composable
internal fun <T> TactileSegmentedControl(
    options: List<Pair<String, T>>,
    selected: T,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    val motionEnabled = LocalInteractionMotion.current
    val haptic = LocalHapticFeedback.current
    // A choice split over several rows is chosen in only one of them, and a custom theme in none.
    val chosen = options.any { it.second == selected }
    val selectedIndex = options.indexOfFirst { it.second == selected }.coerceAtLeast(0)
    val indicatorPosition by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(if (motionEnabled) 220 else 0, easing = DesktopEaseOut),
        label = "segmented indicator",
    )
    val sizes = rememberSegmentSizes(options.map { it.first })
    val light = LocalPalette.current.isLight
    val depth = LocalPalette.current.depth
    // Desktop tints the track and indicator from the theme's overlay colour, which turns dark on light themes.
    Surface(
        color = if (depth != null) depth.track else if (light) Color(0xFF0F1218).copy(alpha = 0.045f) else Color.White.copy(alpha = 0.026f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Ink.copy(alpha = if (light) 0.15f else 0.09f)),
        modifier = modifier.height(maxOf(36.dp, sizes.labelHeight + 14.dp)),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(SegmentTrackInset)) {
            val widths = segmentWidths(sizes.widths, maxWidth - SegmentGap * (options.size - 1))
            val starts = widths.runningFold(0.dp) { start, width -> start + width + SegmentGap }
            val scrolls = sizes.trackWidth > maxWidth + SegmentTrackInset * 2
            val scroll = rememberScrollState()
            if (scrolls) {
                // The chosen option is brought into view, centred where there is room on both sides.
                val target = with(LocalDensity.current) { (starts[selectedIndex] + widths[selectedIndex] / 2 - maxWidth / 2).roundToPx() }
                LaunchedEffect(target, scroll.maxValue) {
                    if (scroll.maxValue in 1 until Int.MAX_VALUE) {
                        val position = target.coerceIn(0, scroll.maxValue)
                        if (motionEnabled) scroll.animateScrollTo(position) else scroll.scrollTo(position)
                    }
                }
            }
            Box(if (scrolls) Modifier.fillMaxHeight().horizontalScroll(scroll) else Modifier.fillMaxSize()) {
                val from = indicatorPosition.toInt().coerceIn(widths.indices)
                val to = (from + 1).coerceAtMost(widths.lastIndex)
                val between = (indicatorPosition - from).coerceIn(0f, 1f)
                val thumb = Modifier.offset(x = lerp(starts[from], starts[to], between)).width(lerp(widths[from], widths[to], between)).fillMaxHeight()
                if (chosen && depth != null) Box(thumb.shadow(3.dp, RoundedCornerShape(8.dp), ambientColor = depth.shadow, spotColor = depth.shadow)
                    .background(Brush.verticalGradient(listOf(depth.thumbTop, depth.thumbBottom)), RoundedCornerShape(8.dp)))
                else if (chosen) Surface(
                    color = if (light) Color.White else Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, Ink.copy(alpha = if (light) 0.16f else 0.13f)),
                    shadowElevation = if (light) 1.dp else 0.dp,
                    modifier = thumb,
                ) {}
                Row(horizontalArrangement = Arrangement.spacedBy(SegmentGap), modifier = Modifier.fillMaxHeight().selectableGroup()) {
                    options.forEachIndexed { index, (label, value) ->
                        val active = value == selected
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(widths[index])
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .selectable(selected = active, role = Role.Tab, interactionSource = interactionSource, indication = null) {
                                    if (!active) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onSelect(value)
                                }
                                .alpha(if (pressed && !active) 0.6f else 1f),
                        ) {
                            Text(
                                label,
                                color = if (active) depth?.onThumb ?: Accent else Muted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
