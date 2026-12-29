package io.github.theminionooo.tokenmonitor.ui.leaderboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.network.LeaderboardClient
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardProfile
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.ui.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
internal fun LeaderboardProfileView(state: LeaderboardState, shown: LeaderboardProfileState, actions: LeaderboardActions, modifier: Modifier, bottom: Dp) {
    val person = shown.person
    val you = person.id == state.me?.id
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.close, modifier = Modifier.size(44.dp)) {
                    Icon(painterResource(R.drawable.action_arrow_left), contentDescription = appText(R.string.board_back, "Back to the leaderboard"), tint = Ink, modifier = Modifier.size(20.dp))
                }
                Picture(person, 44.dp)
                Spacer(Modifier.width(11.dp))
                PersonNames(person, you, Modifier.weight(1f).semantics { heading() })
            }
        }
        item { PeriodChoice(shown.period, actions.choosePeriod) }
        if (shown.problem != null) item { BoardProblem(shown.problem) { actions.open(person) } }
        val profile = shown.profile
        if (profile == null) { if (shown.problem == null) item { MutedCopy(appText(R.string.board_loading_profile, "Loading the profile…")) } }
        else {
            item { Standing(state, shown, profile) }
            item { Totals(state.sort, shown.period, profile) }
            val tools = profile.tools[shown.period].orEmpty()
            if (tools.isNotEmpty()) item { ProfileTools(tools) }
            if (profile.days.isNotEmpty()) item { ProfileActivity(profile) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val follows = person.id in state.following
                if (!you) OutlinedButton(onClick = { actions.follow(person.id, !follows) }, enabled = follows || state.following.size < LeaderboardClient.MAX_IDS, modifier = Modifier.weight(1f)) {
                    Text(if (follows) appText(R.string.board_unfollow, "Unfollow") else appText(R.string.board_follow, "Follow"), textAlign = TextAlign.Center)
                }
                OutlinedButton(onClick = { actions.pick(if (you) null else person) }, modifier = Modifier.weight(1f)) {
                    Text(if (you) appText(R.string.board_not_me, "This isn't me") else appText(R.string.board_me, "This is me"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun Standing(state: LeaderboardState, shown: LeaderboardProfileState, profile: LeaderboardProfile) {
    val standing = profile.standings[state.sort]?.get(shown.period)
    if (standing == null) { MutedCopy(appText(R.string.board_not_ranked, "Not ranked in this period."), modifier = Modifier.fillMaxWidth().layerCard().cardInset(vertical = 14.dp)); return }
    // The service keeps a daily rank for the month and all-time rankings only.
    val trend = profile.trend[state.sort]?.get(shown.period).orEmpty()
    @Composable fun gap(value: Double) = if (state.sort == LeaderboardSort.Tokens) formatCompactTokens(value.toLong()) else displayShortCost(value)
    Column(Modifier.fillMaxWidth().layerCard().cardInset(vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("#${formatTokens(standing.rank.toLong())}", color = Ink, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                val best = trend.minOrNull()
                Text(listOfNotNull(boardPeriodLabel(shown.period), appText(R.string.board_of_people, "of %1\$s people", formatTokens(standing.people.toLong())).takeIf { standing.people > 0 },
                    best?.takeIf { it < standing.rank }?.let { appText(R.string.board_best, "best #%1\$s", formatTokens(it.toLong())) }).joinToString(" · "), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.width(10.dp))
            val neighbours = shown.neighbours[shown.period].orEmpty()
            val own = neighbours.firstOrNull { it.person.id == shown.person.id }
            if (own != null) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                neighbours.firstOrNull { it.rank == own.rank - 1 }?.let {
                    Text(appText(R.string.board_gap, "%1\$s to #%2\$s", gap(it.value(state.sort) - own.value(state.sort)), formatTokens(it.rank.toLong())), color = Accent, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
                }
                neighbours.firstOrNull { it.rank == own.rank + 1 }?.let {
                    Text(appText(R.string.board_lead, "%1\$s ahead of #%2\$s", gap(own.value(state.sort) - it.value(state.sort)), formatTokens(it.rank.toLong())), color = Muted, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
                }
            }
        }
        if (trend.distinct().size > 1) RankLine(trend)
    }
}

/** Rank over time, with the best place at the top. */
@Composable
private fun RankLine(ranks: List<Int>) {
    val color = Accent
    val label = appText(R.string.board_rank_line, "Rank over time, from #%1\$s to #%2\$s", ranks.first(), ranks.last())
    Canvas(Modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = label }) {
        val best = ranks.min()
        val span = (ranks.max() - best).coerceAtLeast(1)
        val inset = 3.dp.toPx()
        fun point(index: Int) = Offset(size.width * index / (ranks.size - 1), inset + (size.height - inset * 2) * (ranks[index] - best) / span)
        val line = Path().apply { ranks.indices.forEach { index -> point(index).let { if (index == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, color.copy(alpha = 0.1f))
        drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Totals(sort: LeaderboardSort, period: LeaderboardPeriod, profile: LeaderboardProfile) {
    val depth = LocalPalette.current.depth
    val standing = profile.standings[sort]?.get(period)
    // A cost such as $4,800.00 is the longest of the three, so its tile is the widest.
    val tiles = listOfNotNull(
        standing?.let { Triple(formatCompactTokens(it.tokens), displayLabel("Tokens"), 1f) },
        standing?.let { Triple(displayShortCost(it.costUsd), displayLabel("Cost"), 1.3f) },
        Triple(formatTokens(profile.currentStreak.toLong()), appText(R.string.board_streak, "Day streak"), 1.1f),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { (value, label, share) ->
            Surface(color = if (depth == null) Overlay else Color.Transparent, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(share).then(if (depth == null) Modifier else Modifier.depthCard(depth, RoundedCornerShape(14.dp), 5.dp))) {
                Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                    Text(value, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun ProfileTools(tools: List<io.github.theminionooo.tokenmonitor.domain.LeaderboardShare>) {
    val total = tools.sumOf { it.tokens }.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().layerCard().cardInset(vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(appText(R.string.ui_tools_9d0e5, "TOOLS"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        tools.sortedByDescending { it.tokens }.take(6).forEach { tool ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UpstreamToolMark(tool.name, accentFor(tool.name), size = 13.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(if (tool.name == "other") appText(R.string.ui_other_tools_e9c83, "Other tools") else tool.name.displayName(), color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${formatCompactTokens(tool.tokens)}  ${formatShare(tool.tokens.toDouble() / total)}", color = Ink, style = MaterialTheme.typography.bodySmall)
                }
                UsageBar(tool.tokens.toFloat() / total, accentFor(tool.name))
            }
        }
    }
}

private const val ActivityWeeks = 20

/** Whole weeks ending with the current one, oldest first, as 0..4 steps. Days after [today] are null. */
internal fun activityLevels(days: Map<LocalDate, Long>, today: LocalDate, weeks: Int = ActivityWeeks): List<List<Int?>> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
    // Quarters of the used days, so one record day doesn't turn every other day pale.
    val used = (0 until weeks * 7).mapNotNull { days[monday.plusDays(it.toLong())]?.takeIf { tokens -> tokens > 0 } }.sorted()
    return List(weeks) { week ->
        List(7) { day ->
            val date = monday.plusDays(week * 7L + day)
            val tokens = days[date] ?: 0
            when {
                date > today -> null
                tokens <= 0 -> 0
                else -> 1 + (used.count { it < tokens } * 4 / used.size).coerceAtMost(3)
            }
        }
    }
}

@Composable
private fun ProfileActivity(profile: LeaderboardProfile) {
    val today = profile.today ?: profile.days.keys.max()
    val levels = androidx.compose.runtime.remember(profile) { activityLevels(profile.days, today) }
    val heat = LocalPalette.current.heat
    val active = appText(R.string.board_active_days, "Active days: %1\$s", formatTokens(profile.activeDays.toLong()))
    Column(Modifier.fillMaxWidth().layerCard().cardInset(vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(displayLabel("Activity").uppercase(AppLanguage.locale()), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(active, color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(ActivityWeeks / 7f).semantics { contentDescription = active }) {
            val gap = 3.dp.toPx()
            val cell = (size.width - gap * (levels.size - 1)) / levels.size
            levels.forEachIndexed { week, column -> column.forEachIndexed { day, level ->
                if (level != null) drawRoundRect(heat[level], Offset(week * (cell + gap), day * (cell + gap)), Size(cell, cell), CornerRadius(cell * 0.2f))
            } }
        }
        if (profile.joined.isNotEmpty()) Text(appText(R.string.board_joined, "On the leaderboard since %1\$s", monthLabel(profile.joined)), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
