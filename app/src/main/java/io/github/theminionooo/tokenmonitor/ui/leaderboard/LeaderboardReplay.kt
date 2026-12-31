package io.github.theminionooo.tokenmonitor.ui.leaderboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.ui.*
import kotlin.math.floor
import kotlin.math.roundToInt

/** From the first day to the last. */
private const val ReplayMs = 5_200f

/** Values change this often between two days, which reads as counting without redrawing every name each frame. */
private const val ValueSteps = 8

/** How the people of the list moved past each other, day by day. */
@Composable
internal fun LeaderboardReplay(state: LeaderboardReplayState, me: Long?, actions: LeaderboardActions, modifier: Modifier, bottom: Dp) {
    val tracks = state.tracks[state.sort]
    val replay = remember(tracks, state.people) { tracks?.let { RankReplay.of(it, state.people) } }
    Column(modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions.closeReplay, modifier = Modifier.size(44.dp)) {
                Icon(painterResource(R.drawable.action_arrow_left), contentDescription = appText(R.string.board_back, "Back to the leaderboard"), tint = Ink, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(R.string.replay_title, "Rank trends"), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                Text("${boardPeriodLabel(state.period)} · ${appText(R.string.replay_days, "Daily ranks, in UTC")}", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        ChoiceGroup(
            options = listOf(displayLabel("Tokens") to LeaderboardSort.Tokens.name, displayLabel("Cost") to LeaderboardSort.Cost.name),
            selected = state.sort.name,
            onSelect = { actions.sortReplay(LeaderboardSort.valueOf(it)) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        when {
            state.problem != null -> BoardProblem(state.problem) { actions.sortReplay(state.sort) }
            replay == null -> MutedCopy(appText(R.string.board_loading, "Loading the ranking…"), modifier = Modifier.padding(vertical = 14.dp))
            replay.days.size < 2 -> MutedCopy(appText(R.string.replay_empty, "Not enough daily rankings yet."), modifier = Modifier.padding(vertical = 14.dp))
            else -> ReplayStage(replay, state.sort, me, bottom)
        }
    }
}

@Composable
private fun ReplayStage(replay: RankReplay, sort: LeaderboardSort, me: Long?, bottom: Dp) {
    val motion = LocalInteractionMotion.current
    val last = replay.last
    // Read while drawing, so a frame moves the lines and rows without composing them again.
    var time by remember(replay) { mutableFloatStateOf(if (motion) 0f else last.toFloat()) }
    var playing by remember(replay) { mutableStateOf(motion) }
    /** The recorded day it was last stopped at. The lines always bend there. */
    var anchor by remember(replay) { mutableIntStateOf(0) }
    var focus by remember(replay) { mutableStateOf<Long?>(null) }
    fun stopAt(day: Int) { playing = false; anchor = day.coerceIn(0, last); time = anchor.toFloat() }
    LaunchedEffect(replay, playing) {
        if (!playing) return@LaunchedEffect
        var before = withFrameNanos { it }
        var position = time
        while (position < last) {
            val now = withFrameNanos { it }
            // A pause in the app's drawing, such as leaving it, holds the replay instead of skipping days.
            position = minOf(last.toFloat(), position + ((now - before) / 1e6f).coerceAtMost(250f) * last / ReplayMs)
            before = now
            time = if (motion) position else floor(position)
        }
        stopAt(last)
    }
    val day by remember(replay) { derivedStateOf { time.toInt().coerceIn(0, last) } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        IconButton(onClick = { if (playing) stopAt(day) else { if (day >= last) { time = 0f; anchor = 0 }; playing = true } }) {
            Icon(painterResource(if (playing) R.drawable.action_pause else R.drawable.action_play),
                contentDescription = if (playing) appText(R.string.system_pause, "Pause") else appText(R.string.replay_play, "Play"), tint = Accent, modifier = Modifier.size(22.dp))
        }
        val title = appText(R.string.replay_title, "Rank trends")
        val accent = Accent
        val date = shortDate(replay.days[day].toString())
        val line = StrongLine
        Box(
            Modifier.weight(1f).height(48.dp).semantics {
                contentDescription = title
                stateDescription = date
                progressBarRangeInfo = ProgressBarRangeInfo(day.toFloat(), 0f..last.toFloat())
                setProgress { stopAt(it.roundToInt()); true }
            }.seeking(replay) { stopAt((it * last).roundToInt()) }.drawBehind {
                val dot = 8.dp.toPx()
                val y = size.height / 2
                val room = size.width - dot * 2
                val x = dot + room * time / last
                drawLine(line, Offset(dot, y), Offset(dot + room, y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(dot, y), Offset(x, y), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(accent, dot, Offset(x, y))
            },
        )
        Text(date, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 62.dp).padding(start = 10.dp))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val pitch = (46 * density.fontScale.coerceIn(1f, 1.6f)).dp
        val chartWidth = (maxWidth * 0.34f).coerceIn(84.dp, 420.dp)
        val scroll = rememberScrollState()
        val stops = remember(replay, chartWidth, anchor) { replayStops(replay, chartWidth.value, anchor) }
        val moment = remember(replay, stops) { derivedStateOf { ReplayMoment(replay, stops, time) } }
        val values = remember(replay, stops) { derivedStateOf { (time * ValueSteps).toInt() } }
        Row(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = bottom)) {
            Lines(replay, stops, { moment.value }, me, focus, pitch, Modifier.width(chartWidth).height(pitch * replay.people.size)
                .seeking(replay) { stopAt((it * last).roundToInt()) })
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(pitch * replay.people.size).clipToBounds()) {
                val pitchPx = with(density) { pitch.toPx() }
                val viewport = with(density) { this@BoxWithConstraints.maxHeight.toPx() }
                replay.people.forEachIndexed { who, person ->
                    key(person.id) {
                        ReplayRow(replay, who, sort, moment, you = person.id == me, dimmed = focus != null && focus != person.id && person.id != me, pitch,
                            // Rows out of view keep still, whatever the replay does.
                            inView = { slot -> slot * pitchPx in scroll.value - pitchPx * 2..scroll.value + viewport + pitchPx },
                            valuesAt = { if (time >= last) moment.value else ReplayMoment(replay, stops, values.value / ValueSteps.toFloat()) },
                        ) { focus = person.id.takeIf { it != focus } }
                    }
                }
            }
        }
    }
}

/** One person's place, moving on its own. Only a changed figure composes it again, and only it. */
@Composable
private fun ReplayRow(
    replay: RankReplay, who: Int, sort: LeaderboardSort, moment: State<ReplayMoment>, you: Boolean, dimmed: Boolean, pitch: Dp,
    inView: (Float) -> Boolean, valuesAt: () -> ReplayMoment, onClick: () -> Unit,
) {
    val visible by rememberUpdatedState(inView)
    val values by rememberUpdatedState(valuesAt)
    val shown by remember(replay, who, sort, moment) {
        derivedStateOf {
            moment.value.slot(who)?.takeIf { visible(it) }?.let {
                val at = values()
                val amount = if (sort == LeaderboardSort.Tokens) at.tokens(who)?.let(::formatCompactTokens) else at.cost(who)?.let(::Cost)
                (at.rank(who) ?: moment.value.rank(who)) to amount
            }
        }
    }
    val person = replay.people[who]
    val figures = shown
    if (figures != null) Row(
        Modifier.fillMaxWidth().height(pitch).graphicsLayer {
            translationY = (moment.value.slot(who) ?: 0f) * size.height
            alpha = moment.value.opacity(who) * if (dimmed) 0.45f else 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(figures.first?.let { formatTokens(it.toLong()) }.orEmpty(), color = if (you) Accent else Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 22.dp))
        Spacer(Modifier.width(7.dp))
        Picture(person, 26.dp)
        Spacer(Modifier.width(7.dp))
        Text(person.name.ifBlank { person.login }, color = if (you) Accent else Ink, style = MaterialTheme.typography.bodySmall, fontWeight = if (you) FontWeight.SemiBold else null, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(7.dp))
        val amount = when (val value = figures.second) { null -> "—"; is Cost -> displayShortCost(value.usd); else -> value.toString() }
        Text(amount, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

/** Tells how far across the finger is, from 0 to 1. Dragging up and down still scrolls. */
private fun Modifier.seeking(key: Any, onSeek: (Float) -> Unit): Modifier = pointerInput(key) { detectHorizontalDragGestures { change, _ -> change.consume(); onSeek((change.position.x / size.width).coerceIn(0f, 1f)) } }
    .pointerInput(key) { detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) } }

/** Formatted where it is shown, in the currency chosen there. */
@JvmInline
private value class Cost(val usd: Double)

@Composable
private fun Lines(replay: RankReplay, stops: List<Int>, moment: () -> ReplayMoment, me: Long?, focus: Long?, pitch: Dp, modifier: Modifier) {
    val palette = LocalPalette.current
    val colors = remember(palette, replay, me) {
        val choices = listOf(palette.blue, palette.orange, palette.purple, palette.yellow, palette.danger)
        replay.people.mapIndexed { index, person -> if (person.id == me) palette.accent else choices[index % choices.size] }
    }
    // The person's own line is drawn last, so it stays visible where lines cross.
    val order = remember(replay, me) { replay.people.indices.sortedBy { replay.people[it].id == me } }
    val now = Muted.copy(alpha = 0.5f)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clearAndSetSemantics { }) {
        val step = with(density) { (maxWidth - EndRoom).toPx() } / replay.last
        val row = with(density) { pitch.toPx() }
        val paths = remember(replay, stops, step, row) {
            replay.places.map { places -> Path().apply {
                stops.forEachIndexed { k, i ->
                    val point = places[i] ?: return@forEachIndexed
                    val x = i * step
                    val y = (point.slot + .5f) * row
                    val from = stops.getOrNull(k - 1)
                    val before = from?.let { places[it] }
                    if (before != null && (from + 1..i).all(replay::follows)) {
                        // These handles follow the same easing as the rows beside it.
                        val dx = (i - from) * step
                        cubicTo(from * step + dx * .3642f, (before.slot + .5f) * row, x - dx * .3642f, y, x, y)
                    } else moveTo(x, y)
                }
            } }
        }
        Canvas(Modifier.fillMaxSize()) {
            val shown = moment()
            val x = shown.time * step
            val end = size.width - 4.dp.toPx()
            val thin = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val thick = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (shown.time < replay.last) drawLine(now, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            for (who in order) {
                val id = replay.people[who].id
                val hot = id == focus || id == me
                val color = colors[who]
                val slot = shown.slot(who)
                val rest = if (hot) 1f else if (focus != null) .18f else .3f
                val strength = if (hot || focus != null || slot == null) rest else if (slot < 3.5f) .85f else .55f
                clipRect(right = x + .5f) { drawPath(paths[who], color.copy(alpha = strength), style = if (hot) thick else thin) }
                if (slot == null) continue
                val y = (slot + .5f) * row
                val presence = shown.presence(who)
                if (end > x) drawLine(color.copy(alpha = strength * presence), Offset(x, y), Offset(end, y), if (hot) 3.dp.toPx() else 1.8.dp.toPx())
                drawCircle(color.copy(alpha = (if (hot || focus == null) 1f else .4f) * presence), 3.dp.toPx(), Offset(end, y))
            }
        }
    }
}

/** Between the last day and the names, so the newest place is easy to read. */
private val EndRoom = 14.dp
