package io.github.theminionooo.tokenmonitor.ui.leaderboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.network.LeaderboardClient
import io.github.theminionooo.tokenmonitor.data.network.LeaderboardPictures
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardRow
import io.github.theminionooo.tokenmonitor.domain.LeaderboardShare
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.ui.*

internal class LeaderboardActions(
    val allow: () -> Unit = {},
    val decline: () -> Unit = {},
    val choose: (LeaderboardScope, LeaderboardPeriod, LeaderboardSort) -> Unit = { _, _, _ -> },
    val refresh: () -> Unit = {},
    val more: () -> Unit = {},
    val search: (String?) -> Unit = {},
    val open: (LeaderboardPerson) -> Unit = {},
    val close: () -> Unit = {},
    /** For the open profile only. */
    val choosePeriod: (LeaderboardPeriod) -> Unit = {},
    val pick: (LeaderboardPerson?) -> Unit = {},
    val follow: (Long, Boolean) -> Unit = { _, _ -> },
    val openReplay: () -> Unit = {},
    val sortReplay: (LeaderboardSort) -> Unit = {},
    val closeReplay: () -> Unit = {},
)

/** Loads a person's picture. Tests and previews replace it, so they never reach the network. */
internal val LocalLeaderboardPictures = androidx.compose.runtime.staticCompositionLocalOf { true }

@Composable
internal fun LeaderboardScreen(state: LeaderboardState, actions: LeaderboardActions, modifier: Modifier = Modifier) {
    val bottom = FooterClearance + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Kept here, so closing a profile returns to the same place in the list.
    val list = rememberLazyListState()
    when {
        !state.allowed -> LeaderboardWelcome(actions, modifier, bottom)
        state.profile != null -> {
            BackHandler { actions.close() }
            LeaderboardProfileView(state, state.profile, actions, modifier, bottom)
        }
        state.replay != null -> {
            BackHandler { actions.closeReplay() }
            LeaderboardReplay(state.replay, state.me?.id, actions, modifier, bottom)
        }
        else -> {
            BackHandler(state.query != null) { actions.search(null) }
            LeaderboardList(state, actions, list, modifier, bottom)
        }
    }
}

/** Says what the page contacts before it contacts anything. */
@Composable
private fun LeaderboardWelcome(actions: LeaderboardActions, modifier: Modifier, bottom: Dp) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            Row(Modifier.fillMaxWidth().height(130.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
                Podium("2", 88.dp, LocalPalette.current.blue)
                Podium("1", 126.dp, LocalPalette.current.accent)
                Podium("3", 64.dp, LocalPalette.current.orange)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(appText(R.string.board_welcome_title, "Community leaderboard"), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                Text(appText(R.string.board_welcome_detail, "A public ranking of AI token use, run by the maker of desktop Token Monitor."), color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Point(appText(R.string.board_private_title, "Your usage stays private"), appText(R.string.board_private_detail, "No sign-in, and none of your usage is sent."), R.drawable.settings_compatibility)
                Point(appText(R.string.board_internet_title, "It uses the internet"), appText(R.string.board_internet_detail, "The app reads the ranking from %1\$s and pictures from GitHub. Searches, follows and the profile you pick are looked up there.", LeaderboardClient.HOST), R.drawable.settings_connection)
                Point(appText(R.string.board_join_title, "Join on the desktop"), appText(R.string.board_join_detail, "Joining makes your daily usage public. The desktop app handles that."), R.drawable.view_device)
            }
        }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Button(onClick = actions.allow, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(appText(R.string.board_show, "Show the leaderboard")) }
                TextButton(onClick = actions.decline, modifier = Modifier.heightIn(min = 48.dp)) { Text(appText(R.string.board_not_now, "Not now"), color = Accent) }
                Text(appText(R.string.board_hide_hint, "You can hide it any time in Settings, under Main dashboard."), color = Muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Podium(place: String, height: Dp, color: Color) {
    Box(Modifier.width(70.dp).height(height).background(color, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        Text(place, color = if (color.red * .299f + color.green * .587f + color.blue * .114f > .5f) Color(0xFF10151B) else Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Point(title: String, detail: String, icon: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(38.dp).background(Overlay, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = Accent, modifier = Modifier.size(19.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LeaderboardList(state: LeaderboardState, actions: LeaderboardActions, list: LazyListState, modifier: Modifier, bottom: Dp) {
    val nearEnd by remember(list) { derivedStateOf { list.layoutInfo.let { info -> (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6 } } }
    // Search shows a short list, whose end says nothing about the ranking.
    val wantsMore = nearEnd && state.query == null && state.more && !state.loading && state.problem == null && state.moreProblem == null
    LaunchedEffect(wantsMore, state.rows.size) { if (wantsMore) actions.more() }
    // The person's own row waits above the footer until the list itself reaches it.
    val me = state.me?.id
    val ownRowInView by remember(list, me) { derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.key == me } } }
    val pinned = state.mine?.takeIf { state.query == null && state.scope == LeaderboardScope.Everyone && !ownRowInView }
    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = state.loading && !state.paging && state.rows.isNotEmpty(), onRefresh = actions.refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottom + if (state.mine != null) PinnedHeight else 0.dp)) {
                item { LeaderboardHeading(state, actions) }
                if (state.query != null) searchItems(state, actions) else {
                    item { LeaderboardChoices(state, actions) }
                    rankingItems(state, actions)
                }
            }
        }
        if (pinned != null) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Surface(color = LocalPalette.current.recessed) {
                Column {
                    HorizontalDivider(color = StrongLine)
                    Box(Modifier.padding(horizontal = 14.dp)) { PersonRow(pinned, state, divider = false) { actions.open(pinned.person) } }
                    HorizontalDivider(color = StrongLine)
                }
            }
            // Covers the list down to the footer, so no half row shows between the two.
            Spacer(Modifier.fillMaxWidth().height(bottom + 12.dp).background(LocalPalette.current.gradientBottom))
        }
    }
}

@Composable
private fun LeaderboardHeading(state: LeaderboardState, actions: LeaderboardActions) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayLabel("Leaderboard"), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            if (state.builtAt > 0) Text(appText(R.string.board_summary, "People: %1\$s · Updated %2\$s", formatTokens(state.people.toLong()), formatRelativeAge(state.builtAt, LocalNow.current)), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (state.query == null) IconButton(onClick = { actions.search("") }) { Icon(Icons.Outlined.Search, contentDescription = appText(R.string.board_search, "Find a person"), tint = Ink) }
        else TextButton(onClick = { actions.search(null) }) { Text(appText(R.string.ui_cancel_77dfd, "Cancel"), color = Accent) }
    }
}

@Composable
private fun LeaderboardChoices(state: LeaderboardState, actions: LeaderboardActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
        PeriodChoice(state.period) { actions.choose(state.scope, it, state.sort) }
        ChoiceGroup(
            options = listOf(
                appText(R.string.board_everyone, "Everyone") to LeaderboardScope.Everyone.name,
                appText(R.string.board_near, "Near you") to LeaderboardScope.Near.name,
                appText(R.string.board_following, "Following") to LeaderboardScope.Following.name,
            ),
            selected = state.scope.name,
            onSelect = { actions.choose(LeaderboardScope.valueOf(it), state.period, state.sort) },
            modifier = Modifier.fillMaxWidth(),
        )
        ChoiceGroup(
            options = listOf(displayLabel("Tokens") to LeaderboardSort.Tokens.name, displayLabel("Cost") to LeaderboardSort.Cost.name),
            selected = state.sort.name,
            onSelect = { actions.choose(state.scope, state.period, LeaderboardSort.valueOf(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.period.hasTrend && state.rows.isNotEmpty()) OutlinedButton(onClick = actions.openReplay, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.view_trends), contentDescription = null, tint = Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(9.dp))
            Text(appText(R.string.replay_title, "Rank trends"), color = Ink)
        }
    }
}

@Composable
internal fun PeriodChoice(selected: LeaderboardPeriod, onSelect: (LeaderboardPeriod) -> Unit) = ChoiceGroup(
    options = LeaderboardPeriod.entries.map { boardPeriodLabel(it) to it.name },
    selected = selected.name,
    onSelect = { onSelect(LeaderboardPeriod.valueOf(it)) },
    modifier = Modifier.fillMaxWidth(),
)

@Composable
internal fun boardPeriodLabel(period: LeaderboardPeriod): String = when (period) {
    LeaderboardPeriod.Day -> displayLabel("DAY")
    LeaderboardPeriod.Week -> displayLabel("WEEK")
    LeaderboardPeriod.Month -> displayLabel("MONTH")
    LeaderboardPeriod.All -> appText(R.string.ui_all_6b428, "ALL")
}

private fun LazyListScope.rankingItems(state: LeaderboardState, actions: LeaderboardActions) {
    if (state.problem != null) item { BoardProblem(state.problem, actions.refresh) }
    val empty = when {
        state.rows.isNotEmpty() || state.problem != null -> null
        !state.loaded -> R.string.board_loading to "Loading the ranking…"
        state.scope == LeaderboardScope.Near && state.me == null -> R.string.board_near_pick to "Find yourself with search, open your profile and choose “This is me”."
        state.scope == LeaderboardScope.Near -> R.string.board_near_none to "You aren't ranked in this period."
        state.scope == LeaderboardScope.Following && state.following.isEmpty() -> R.string.board_following_none to "People you follow appear here. Open a profile to follow it."
        else -> R.string.board_nobody to "Nobody is ranked here yet."
    }
    if (empty != null) item { MutedCopy(appText(empty.first, empty.second), modifier = Modifier.padding(vertical = 14.dp)) }
    items(state.rows, key = { it.person.id }) { row -> PersonRow(row, state) { actions.open(row.person) } }
    if (state.moreProblem != null) item { BoardProblem(state.moreProblem, actions.more) }
    else if (state.more && state.problem == null) item { MutedCopy(appText(R.string.board_loading_more, "Loading more…"), modifier = Modifier.padding(vertical = 14.dp)) }
}

private fun LazyListScope.searchItems(state: LeaderboardState, actions: LeaderboardActions) {
    item { CompactSearchField(state.query.orEmpty(), { actions.search(it) }, appText(R.string.board_search_hint, "GitHub username or name")) }
    val found = state.found
    if (state.searchProblem != null) item { BoardProblem(state.searchProblem) { actions.search(state.query) } }
    else if (found != null && found.isEmpty()) item { MutedCopy(appText(R.string.board_search_none, "Nobody on the leaderboard matches."), modifier = Modifier.padding(vertical = 14.dp)) }
    items(found.orEmpty(), key = { it.id }) { person ->
        Column(Modifier.listCard().clickable { actions.open(person) }.cardInset(vertical = 2.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Picture(person, 34.dp)
                Spacer(Modifier.width(11.dp))
                PersonNames(person, you = person.id == state.me?.id)
            }
            RowDivider()
        }
    }
}

@Composable
internal fun BoardProblem(problem: LeaderboardProblem, onRetry: () -> Unit) {
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MutedCopy(when (problem) {
            LeaderboardProblem.Offline -> appText(R.string.board_offline, "The leaderboard can't be reached right now.")
            LeaderboardProblem.Busy -> appText(R.string.board_busy, "The leaderboard is busy. Try again in a minute.")
            LeaderboardProblem.Gone -> appText(R.string.board_gone, "This person isn't on the leaderboard anymore.")
        })
        if (problem != LeaderboardProblem.Gone) OutlinedButton(onClick = onRetry) { Text(appText(R.string.board_retry, "Try again")) }
    }
}

/** The pinned row and the footer's fade below it. */
private val PinnedHeight = 88.dp

@Composable
private fun PersonRow(row: LeaderboardRow, state: LeaderboardState, divider: Boolean = true, onOpen: () -> Unit) {
    val you = row.person.id == state.me?.id
    // The pinned row sits on a panel of its own, so only the list's rows are cards.
    Column(if (divider) Modifier.listCard().clickable(onClick = onOpen).cardInset(vertical = 2.dp) else Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatTokens(row.rank.toLong()), color = if (you || row.rank <= 3) Ink else Muted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 28.dp))
            Spacer(Modifier.width(10.dp))
            Picture(row.person, 34.dp)
            Spacer(Modifier.width(11.dp))
            PersonNames(row.person, you, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.widthIn(min = 82.dp).width(IntrinsicSize.Max), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val tokens = formatCompactTokens(row.tokens)
                val cost = displayShortCost(row.costUsd)
                Text(if (state.sort == LeaderboardSort.Tokens) tokens else cost, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                Text(if (state.sort == LeaderboardSort.Tokens) cost else tokens, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                ToolMix(row.tools, Modifier.fillMaxWidth())
            }
        }
        if (divider) RowDivider()
    }
}

@Composable
internal fun PersonNames(person: LeaderboardPerson, you: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(person.name.ifBlank { person.login }, color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (you) { Spacer(Modifier.width(6.dp)); YouTag() }
        }
        Text("@${person.login}", color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun YouTag() {
    Surface(color = Accent, shape = RoundedCornerShape(4.dp)) {
        Text(appText(R.string.board_you, "YOU"), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
    }
}

/** The person's GitHub picture, or their initial on a colour of their own until it has loaded. */
@Composable
internal fun Picture(person: LeaderboardPerson, size: Dp) {
    val allowed = LocalLeaderboardPictures.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val picture by produceState(if (allowed) LeaderboardPictures.cached(person.id) else null, person.id, allowed, lifecycle) {
        // Pictures still waiting for their turn stop when the app leaves the screen.
        if (allowed && value == null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { if (value == null) value = LeaderboardPictures.load(person.id) }
    }
    val palette = LocalPalette.current
    val color = listOf(palette.blue, palette.yellow, palette.orange, palette.purple, palette.danger)[(person.id % 5).toInt()]
    Box(Modifier.size(size).clip(CircleShape).background(color).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        val loaded = picture
        if (loaded != null) Image(remember(loaded) { loaded.asImageBitmap() }, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(person.name.ifBlank { person.login }.let { String(Character.toChars(it.codePointAt(0))) }.uppercase(), color = Color(0xFF10151B), fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold)
    }
}

/** What the usage was made of, largest first. */
@Composable
internal fun ToolMix(tools: List<LeaderboardShare>, modifier: Modifier = Modifier) {
    val total = tools.sumOf { it.tokens }
    if (total <= 0) return
    Row(modifier.height(5.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
        tools.filter { it.tokens.toDouble() / total >= 0.02 }.forEach { tool -> Box(Modifier.weight(tool.tokens.toFloat() / total).fillMaxHeight().background(accentFor(tool.name))) }
    }
}
