package io.github.theminionooo.tokenmonitor.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle

/*
 * The tappable activity heatmap shared by Home and Trends.
 */
/**
 * The desktop contribution grid. Where the desktop shows a day on hover, a tap here
 * outlines the cell and prints its date, tokens, and cost beneath the grid; tapping
 * it again clears it. Horizontal scrolling of the grid is untouched.
 */
@Composable
internal fun ActivityHeatmapGrid(
    activity: ActivityHeatmap,
    history: List<HistoryPoint>,
    selection: HeatmapDaySelection = rememberHeatmapDaySelection(),
    /** Off on Home, where the Trend's date row shows the selected day instead of a row of its own. */
    showDayBar: Boolean = true,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val palette = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val byDate = remember(history) { history.associateBy { it.label.take(10) } }
    val today = currentPresentationDate()
    val selectable = activity.cells.filter { !it.date.isAfter(today) }
    var selectedDate by selection::selectedDate
    var detailDate by selection::detailDate
    val (selected, previousDay, nextDay) = resolveHeatmapDay(activity, selectedDate, today)
    val monthPaint = remember(density, palette) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.muted.copy(alpha = 0.5f).toArgb()
            textSize = with(density) { 9.dp.toPx() }
            typeface = Typeface.MONOSPACE
        }
    }
    LaunchedEffect(activity.weeks) { scroll.scrollTo(scroll.maxValue) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Canvas(
                modifier = Modifier
                    // 2 dp past the last column so the selected day's outline is never clipped by the scroll edge.
                    .width(((activity.weeks * 12 - 3).coerceAtLeast(1) + 2).dp)
                    .height(97.dp)
                    .semantics {
                        contentDescription = appText(R.string.ui_activity_heatmap_open_daily_details_or_use_the_day_n_71d5e, "Activity heatmap. Open daily details or use the day navigation below.")
                        onClick(appText(R.string.ui_open_latest_recorded_day_63a32, "Open latest recorded day")) {
                            detailDate = history.filter { it.label.take(10) <= today.toString() }.maxByOrNull { it.label }?.label?.take(10)
                            detailDate != null
                        }
                    }
                    .pointerInput(activity, today, selectedDate) {
                        detectTapGestures { offset ->
                            val pitch = 12.dp.toPx()
                            val column = (offset.x / pitch).toInt()
                            val row = (offset.y / pitch).toInt()
                            val hit = selectable.firstOrNull { it.column == column && it.row == row }
                            if (hit != null && hit != selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            if (hit != null) selectedDate = hit.date.toString()
                        }
                    },
            ) {
                val cell = 9.dp.toPx()
                val gap = 3.dp.toPx()
                val pitch = cell + gap
                val gridHeight = 7 * pitch - gap
                activity.cells.forEach { heatCell ->
                    drawRoundRect(
                        color = palette.heat[heatCell.intensity.coerceIn(0, 4)],
                        topLeft = Offset(heatCell.column * pitch, heatCell.row * pitch),
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
                selected?.let { picked ->
                    val inset = 1.dp.toPx()
                    drawRoundRect(
                        color = palette.ink,
                        topLeft = Offset(picked.column * pitch - inset, picked.row * pitch - inset),
                        size = Size(cell + 2 * inset, cell + 2 * inset),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
                drawIntoCanvas { canvas ->
                    // Localized month names can run longer than English; a label that would overlap the previous one is skipped.
                    var lastRight = Float.NEGATIVE_INFINITY
                    activity.monthLabels.forEach { label ->
                        val month = label.date.month.getDisplayName(DateTextStyle.SHORT, AppLanguage.locale())
                        val x = label.column * pitch
                        if (x >= lastRight + gap) {
                            canvas.nativeCanvas.drawText(month, x, gridHeight + 12.dp.toPx(), monthPaint)
                            lastRight = x + monthPaint.measureText(month)
                        }
                    }
                }
            }
        }
        // One day bar replaces the date lines and the PREVIOUS / DETAILS / NEXT DAY row: chevrons step through days,
        // the middle opens the day's details.
        if (showDayBar) HeatmapDayBar(
            date = selected?.date,
            point = selected?.let { byDate[it.date.toString()] },
            isToday = selected?.date == today,
            onPrevious = previousDay?.let { { selectedDate = it.date.toString() } },
            onNext = nextDay?.let { { selectedDate = it.date.toString() } },
            onDetails = { detailDate = selected?.date?.toString() },
        )
        detailDate?.let { DayUsageDialog(it, history) { detailDate = null } }

    }
}

/** The heatmap's selected day, shared so Home can show it in the Trend's date row. */
@androidx.compose.runtime.Stable
internal class HeatmapDaySelection(selected: String? = null, detail: String? = null) {
    var selectedDate by mutableStateOf(selected)
    var detailDate by mutableStateOf(detail)
}

@Composable
internal fun rememberHeatmapDaySelection(): HeatmapDaySelection = rememberSaveable(
    saver = androidx.compose.runtime.saveable.listSaver(
        save = { listOf(it.selectedDate, it.detailDate) },
        restore = { HeatmapDaySelection(it[0], it[1]) },
    ),
) { HeatmapDaySelection() }

internal data class HeatmapDay(val selected: ActivityHeatmapCell?, val previous: ActivityHeatmapCell?, val next: ActivityHeatmapCell?)

/** The chosen day (latest recorded day by default) and its neighbours, never past today. */
internal fun resolveHeatmapDay(activity: ActivityHeatmap, selectedDate: String?, today: LocalDate): HeatmapDay {
    val selectable = activity.cells.filter { !it.date.isAfter(today) }
    val selected = selectable.firstOrNull { it.date.toString() == selectedDate } ?: selectable.lastOrNull()
    return HeatmapDay(
        selected,
        selectable.lastOrNull { selected != null && it.date < selected.date },
        selectable.firstOrNull { selected != null && it.date > selected.date },
    )
}

@Composable
private fun HeatmapDayBar(
    date: LocalDate?,
    point: HistoryPoint?,
    isToday: Boolean,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onDetails: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Surface(color = Overlay, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, StrongLine), modifier = Modifier.fillMaxWidth().height(40.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onPrevious?.invoke() }, enabled = onPrevious != null, modifier = Modifier.width(44.dp).fillMaxHeight()) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = appText(R.string.ui_previous_049a5, "PREVIOUS"), tint = if (onPrevious != null) Ink else Muted.copy(alpha = 0.38f), modifier = Modifier.size(20.dp))
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Line))
            Row(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .clickable(enabled = date != null, onClickLabel = appText(R.string.ui_details_91204, "DETAILS"), onClick = onDetails)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(date?.format(dayFormat).orEmpty(), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (isToday) {
                    Spacer(Modifier.width(6.dp))
                    Text(appText(R.string.label_today, "Today"), color = Accent, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        modifier = Modifier.border(1.dp, Accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                }
                Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
                val summary = point?.let { "${formatCompactTokens(it.tokens)} · ${displayUsageCost(it.costUsd, it.unpricedTokens, compact = true)}" } ?: appText(R.string.ui_no_recorded_usage_59dec, "No recorded usage")
                Text(summary, color = if (point != null) Ink else Muted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Line))
            IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onNext?.invoke() }, enabled = onNext != null, modifier = Modifier.width(44.dp).fillMaxHeight()) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = appText(R.string.ui_next_day_788b4, "NEXT DAY"), tint = if (onNext != null) Ink else Muted.copy(alpha = 0.38f), modifier = Modifier.size(20.dp))
            }
        }
    }
}
