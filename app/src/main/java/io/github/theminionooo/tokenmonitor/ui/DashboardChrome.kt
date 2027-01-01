package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import android.provider.Settings
import io.github.theminionooo.tokenmonitor.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.network.HubAddressValidator
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions

/*
 * The desktop-style header, period tabs, footer, and view switcher around the dashboard.
 */
/** The period total the header shows once the list's big total has scrolled off. */
internal data class HeaderTotal(val tokens: Long, val cost: String)

@Composable
internal fun DesktopHeader(
    state: HubRepositoryState,
    settingsOpen: Boolean,
    showLiveIndicator: Boolean,
    period: DashboardPeriod,
    onPeriodChange: (DashboardPeriod) -> Unit,
    onGoHome: () -> Unit,
    total: HeaderTotal? = null,
    showPeriod: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().sideInsets().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Σ", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (!settingsOpen && showLiveIndicator) {
                    Spacer(Modifier.width(6.dp))
                    StatusDot(if (state.streamActive) Success else if (state.snapshot?.stale == true) Orange else Muted, size = 5.dp)
                }
                // The scrolled-off total, full when it fits and short ("3.47M") when it doesn't.
                var lastTotal by remember { mutableStateOf(total) }
                if (total != null) lastTotal = total
                AnimatedVisibility(
                    visible = !settingsOpen && total != null,
                    enter = fadeIn(tween(if (LocalInteractionMotion.current) 160 else 0)),
                    exit = fadeOut(tween(if (LocalInteractionMotion.current) 120 else 0)),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    lastTotal?.let { shown ->
                        var short by remember(shown.tokens) { mutableStateOf(false) }
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = Ink, fontWeight = FontWeight.SemiBold)) { append(if (short) formatCompactTokens(shown.tokens) else formatTokens(shown.tokens)) }
                                withStyle(SpanStyle(color = Muted, fontSize = MaterialTheme.typography.labelSmall.fontSize)) { append(" ${shown.cost}") }
                            },
                            style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 10.dp),
                            onTextLayout = { if (!short && it.hasVisualOverflow) short = true },
                        )
                    }
                }
            }
            state.profiles.firstOrNull { it.id == state.activeProfileId && it.name.isNotEmpty() }?.let {
                Text(it.name, color = Ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val status = when {
                settingsOpen -> displayLabel(HubAddressValidator.routeLabel(state.activeUrl ?: state.connectionUrl, state.fallbackUrl))
                state.homeNetworkApprovalRequired -> appText(R.string.home_network_confirm, "Confirm home network")
                state.snapshot?.stale == true -> appText(R.string.ui_saved_1_s_432ed, "Saved · %1\$s", formatSavedMoment(state.snapshot.capturedAt, LocalNow.current, android.text.format.DateFormat.is24HourFormat(LocalContext.current)))
                // Name the route that is answering, so Tailscale gets a label the way home Wi-Fi does.
                state.streamActive -> displayLabel(HubAddressValidator.routeLabel(state.activeUrl ?: state.connectionUrl, state.fallbackUrl))
                // The generic reconnect notice gets a short label that fits; the body no longer repeats it.
                state.message != null && state.snapshot != null && state.message == hubReconnectingNotice() -> appText(R.string.ui_reconnecting_saved_data, "Reconnecting · saved data")
                state.secretRejected -> appText(R.string.ui_polish_pairing_rejected, "Pairing was rejected")
                // The page explains the reason in full, so the header only names the state.
                state.message != null -> appText(R.string.ui_not_connected, "Not connected")
                state.refreshing -> appText(R.string.ui_refreshing_505dd, "Refreshing")
                else -> null
            }
            val warn = !settingsOpen && (state.snapshot?.stale == true || state.homeNetworkApprovalRequired || (state.message != null && !state.streamActive))
            if (status != null) Text(status, color = if (warn) OrangeText else Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (settingsOpen) {
            IconButton(onClick = onGoHome, modifier = Modifier.size(30.dp)) {
                Icon(painterResource(R.drawable.action_arrow_left), contentDescription = appText(R.string.ui_back_to_home_ce747, "Back to Home"), tint = Muted, modifier = Modifier.size(18.dp))
            }
        } else if (state.snapshot != null && showPeriod) {
            // Nothing to filter until the first snapshot arrives.
            DesktopPeriodTabs(period = period, onPeriodChange = onPeriodChange)
        }
    }
}

@Composable
internal fun DesktopPeriodTabs(period: DashboardPeriod, onPeriodChange: (DashboardPeriod) -> Unit) {
    var rangesOpen by remember { mutableStateOf(false) }
    val middle = if (period in DashboardPeriod.rangeChoices) period else DashboardPeriod.Month
    val options = listOf(
        DashboardPeriod.Today.label to DashboardPeriod.Today,
        middle.label to middle,
        DashboardPeriod.AllTime.label to DashboardPeriod.AllTime,
    )
    Box {
        TactileSegmentedControl(
            options = options,
            selected = period,
            modifier = Modifier.width(segmentedWidth(options.map { it.first }, preferred = 190.dp)),
            onSelect = { option ->
                if (option == middle) rangesOpen = true else onPeriodChange(option)
            },
        )
        AnchoredMenu(expanded = rangesOpen, onDismissRequest = { rangesOpen = false }, above = false, alignEnd = true) {
            DashboardPeriod.rangeChoices.forEach { option ->
                MenuRow(label = periodRangeLabel(option), selected = option == period) {
                    rangesOpen = false
                    onPeriodChange(option)
                }
            }
        }
    }
}

/** In landscape the navigation buttons and the camera sit at the sides, and nothing may hide under them. */
@Composable
internal fun Modifier.sideInsets(): Modifier =
    windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))

@Composable
internal fun DesktopFooter(
    destination: DashboardDestination,
    state: HubRepositoryState,
    displayOptions: DisplayOptions,
    onChoose: (DashboardDestination) -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().sideInsets().padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DesktopViewSwitcher(destination = destination, displayOptions = displayOptions, onChoose = onChoose)
        Spacer(Modifier.weight(1f))
        if (!state.streamActive || state.refreshing) {
            IconButton(onClick = onRefresh, enabled = !state.refreshing, modifier = Modifier.size(FooterControlHeight)) {
                Icon(Icons.Outlined.Refresh, contentDescription = appText(R.string.ui_refresh_56e3b, "Refresh"), tint = if (state.refreshing) Muted.copy(alpha = 0.5f) else Muted, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(6.dp))
        }
        Surface(
            color = footerControlColor(Overlay),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, Line),
            shadowElevation = if (LocalPalette.current.depth == null) 0.dp else 5.dp,
            modifier = Modifier.size(FooterControlHeight),
        ) {
            IconButton(onClick = { onChoose(DashboardDestination.Settings) }) {
                Icon(painterResource(R.drawable.action_settings), contentDescription = displayLabel("Settings"), tint = Ink, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun DesktopViewSwitcher(
    destination: DashboardDestination,
    displayOptions: DisplayOptions,
    onChoose: (DashboardDestination) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box {
        Surface(
            color = footerControlColor(if (expanded) Accent.copy(alpha = 0.08f) else Overlay),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, if (expanded) Accent.copy(alpha = 0.24f) else StrongLine),
            shadowElevation = if (LocalPalette.current.depth == null) 0.dp else 5.dp,
            modifier = Modifier.height(FooterControlHeight).width(190.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.small).clickable { expanded = !expanded }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(destination.iconRes()), contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(destination.displayTitle, color = if (expanded) Ink else Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(1.dp).fillMaxHeight().background(if (expanded) Accent.copy(alpha = 0.24f) else StrongLine))
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(FooterControlHeight)) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = appText(R.string.ui_choose_view_0035d, "Choose view"), tint = Muted, modifier = Modifier.size(20.dp))
                }
            }
        }
        AnchoredMenu(expanded = expanded, onDismissRequest = { expanded = false }, above = true) {
            displayOptions.visibleViews.mapNotNull { title -> DashboardDestination.entries.firstOrNull { it.title == title } }.forEach { option ->
                MenuRow(label = option.displayTitle, selected = option == destination, iconRes = option.iconRes()) {
                    expanded = false
                    if (option != destination) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onChoose(option)
                }
            }
        }
    }
}

/** The usual translucent [tint] made solid over the footer's own colour, so no list text reads through a control. */
@Composable
private fun footerControlColor(tint: Color): Color = tint.compositeOver(LocalPalette.current.let { it.depth?.cardBottom ?: it.gradientBottom })

/** Footer controls are thumb-sized, like the widgets' 48 dp targets. */
internal val FooterControlHeight = 44.dp

/** List bottom padding that lets the last row scroll above the floating footer. */
internal val FooterClearance = FooterControlHeight + 18.dp + 16.dp

/** One dot per view in swipe order, the current one larger and in the accent. */
@Composable
internal fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    // A small pill of the footer's own colour keeps the dots clean over whatever list text fades out behind them.
    Row(
        modifier.clearAndSetSemantics { }.background(LocalPalette.current.gradientBottom.copy(alpha = 0.94f), RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            Box(Modifier.size(if (index == selected) 6.dp else 4.dp).background(if (index == selected) Accent else Muted.copy(alpha = 0.45f), CircleShape))
        }
    }
}

/** The name of the view a swipe leads to, at the edge it comes from. */
@Composable
internal fun SwipeHint(label: String, toNext: Boolean, modifier: Modifier = Modifier) {
    Surface(color = LocalPalette.current.recessed, border = BorderStroke(1.dp, Accent.copy(alpha = 0.5f)), shape = RoundedCornerShape(8.dp), modifier = modifier.padding(horizontal = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            if (!toNext) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
            Text(label, color = Ink, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            if (toNext) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
        }
    }
}

/** Height of the fade above the footer controls. */
private val FooterFade = 28.dp

/** Fades the list out completely above the footer controls, in the page's own colour, so no bar shows behind them. */
@Composable
internal fun FloatingFooter(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val solid = LocalPalette.current.gradientBottom
    val fade = with(LocalDensity.current) { FooterFade.toPx() }
    Box(
        modifier = modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(solid.copy(alpha = 0f), solid), startY = 0f, endY = fade))
            .padding(top = FooterFade),
    ) { content() }
}
