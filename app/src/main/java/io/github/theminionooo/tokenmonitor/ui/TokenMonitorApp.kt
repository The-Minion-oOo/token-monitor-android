package io.github.theminionooo.tokenmonitor.ui

// Source origin: tm-android-1fe514ceeabd3cccd77ffd1f

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.slideInHorizontally
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateMapOf
import android.app.Activity
import android.provider.Settings
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardActions
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardScreen
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardState
import io.github.theminionooo.tokenmonitor.ui.live.LocalSpeedHistory
import io.github.theminionooo.tokenmonitor.ui.live.RecordSpeed
import io.github.theminionooo.tokenmonitor.ui.system.LocalSystem
import io.github.theminionooo.tokenmonitor.ui.system.LocalSystemActions
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.theminionooo.tokenmonitor.ui.recap.RecapHost
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.network.HubAddressValidator
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions

internal fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal val LocalDisplayOptions = compositionLocalOf { DisplayOptions() }
internal val LocalDisplayChange = compositionLocalOf<(DisplayOptions) -> Unit> { {} }

@Composable
internal fun TokenMonitorApp(viewModel: DashboardViewModel) {
    val repositoryState by viewModel.hubState.collectAsState()
    val destination by viewModel.destination.collectAsState()
    val form by viewModel.connectionForm.collectAsState()
    val displayOptions by viewModel.displayOptions.collectAsState()
    val serviceStatus by viewModel.serviceStatus.collectAsState()
    val leaderboard by viewModel.leaderboardState.collectAsState()
    val system by viewModel.systemState.collectAsState()
    val discovery by viewModel.discovery.collectAsState()
    val hubMove by viewModel.hubMove.collectAsState()
    val homeNetworks by viewModel.homeNetworkConfirmation.collectAsState()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val withLocalNetworkAccess = rememberLocalNetworkAction(onDenied = viewModel::localNetworkPermissionDenied)
    // A code with a Tailscale address still pairs when Android keeps the home network off limits.
    val withOptionalLocalNetworkAccess = rememberLocalNetworkAction(runWhenDenied = true) {}
    val systemAnimationsEnabled = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f

    BackHandler(enabled = repositoryState.hasConnection && destination != DashboardDestination.Home) {
        viewModel.navigateBack()
    }

    val typography = remember(displayOptions.textScale, displayOptions.appFont) { tokenMonitorTypography(displayOptions.textScale.step, displayOptions.appFont) }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val palette = remember(displayOptions.themeCode, displayOptions.followSystemTheme, systemDark) {
        Palette.from(resolveInterfaceTheme(displayOptions.themeCode, displayOptions.followSystemTheme, systemDark))
    }
    var recapRange by rememberSaveable { mutableStateOf<String?>(null) }
    val recapSnapshot = if (recapRange == null) null else repositoryState.snapshot
    // System bars and the window ground follow the theme, so a light theme gets dark status icons and no dark flash on rotation.
    val view = LocalView.current
    SideEffect {
        view.context.findActivity()?.window?.let { window ->
            window.decorView.setBackgroundColor(palette.shell.toArgb())
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = palette.isLight && recapSnapshot == null
                isAppearanceLightNavigationBars = palette.isLight && recapSnapshot == null
            }
        }
    }
    RecordSpeed(repositoryState.snapshot, repositoryState.streamActive, repositoryState.connectionUrl, viewModel.speedHistory)
    CurrencyRateEffect(displayOptions, viewModel::setDisplayOptions) { refreshRates, rateStatus ->
    MaterialTheme(colorScheme = remember(palette) { tokenMonitorColors(palette) }, typography = typography) {
        CompositionLocalProvider(
            LocalDisplayOptions provides displayOptions,
            LocalDisplayChange provides viewModel::setDisplayOptions,
            LocalUsageCurrency provides io.github.theminionooo.tokenmonitor.data.storage.usageCurrency(displayOptions),
            LocalRefreshRates provides refreshRates,
            LocalRateStatus provides rateStatus,
            LocalPalette provides palette,
            LocalColorfulToolMarks provides displayOptions.toolMarksInColor,
            LocalToolIcons provides displayOptions.showToolIcons,
            LocalInteractionMotion provides interactionMotionEnabled(displayOptions.reduceMotion, systemAnimationsEnabled),
            LocalTokenNumberAnimation provides displayOptions.tokenNumberAnimation,
            LocalNow provides rememberNow(),
            LocalSessionTitles provides displayOptions.showSessionTitles,
            LocalSystem provides system,
            LocalSpeedHistory provides viewModel.speedHistory,
            LocalHubMove provides hubMove,
            LocalHubMoveActions provides viewModel.hubMoveActions,
            LocalSystemActions provides viewModel.systemActions,
        ) {
            if (homeNetworks.isNotEmpty()) {
                ConfirmSheet(
                    title = appText(R.string.home_network_confirm, "Confirm home network"),
                    detail = appText(R.string.home_network_confirm_detail,
                        "Remember this Wi-Fi or Ethernet network for these Hub addresses? A matching network can refresh your widgets after restart. Use this only on a network you trust.\n\n%1\$s",
                        homeNetworks.joinToString("\n")),
                    confirm = appText(R.string.home_network_confirm, "Confirm home network"),
                    onConfirm = { viewModel.answerHomeNetworkConfirmation(true) },
                    onDismiss = { viewModel.answerHomeNetworkConfirmation(false) },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pageBackground(palette),
            ) {
                // Recap covers the app, so readers should not find the page behind it.
                Box(if (recapSnapshot != null) Modifier.clearAndSetSemantics { } else Modifier) { DashboardScaffold(
                    state = repositoryState,
                    destination = destination,
                    form = form,
                    displayOptions = displayOptions,
                    serviceStatus = serviceStatus,
                    onChoose = viewModel::choose,
                    onRefresh = viewModel::refresh,
                    onSaveConnection = { url, fallback, secret, allowLocal, allowInternet ->
                        withLocalNetworkAccess(HubAddressValidator.isLocalAddress(url) || HubAddressValidator.isLocalAddress(fallback)) {
                            viewModel.saveConnection(url, fallback, secret, allowLocal, allowInternet)
                        }
                    },
                    displayActions = remember(viewModel) {
                        DisplaySettingsActions(
                            onColorfulToolMarksChange = viewModel::setColorfulToolMarks,
                            onCompactTokenTotalChange = viewModel::setCompactTokenTotal,
                            onReduceMotionChange = viewModel::setReduceMotion,
                            onTextScaleChange = viewModel::setTextScale,
                            onAppFontChange = viewModel::setAppFont,
                            onThemeCodeChange = viewModel::setThemeCode,
                            onFollowSystemThemeChange = viewModel::setFollowSystemTheme,
                            onShowLiveIndicatorChange = viewModel::setShowLiveIndicator,
                            onShowToolIconsChange = viewModel::setShowToolIcons,
                            onRankingMetricChange = viewModel::setRankingMetric,
                            onShowLimitSourceChange = viewModel::setShowLimitSource,
                            onShowAccountEmailsChange = viewModel::setShowAccountEmails,
                            onShowSessionTitlesChange = viewModel::setShowSessionTitles,
                            onLimitBarMetricChange = viewModel::setLimitBarMetric,
                            onDefaultPeriodChange = viewModel::setDefaultPeriod,
                            onViewVisibleChange = viewModel::setViewVisible,
                            onHomeModuleVisibleChange = viewModel::setHomeModuleVisible,
                            onMoveView = viewModel::moveView,
                            onMoveHomeModule = viewModel::moveHomeModule,
                            onTokenNumberAnimationChange = viewModel::setTokenNumberAnimation,
                            onHomeListCountChange = viewModel::setHomeListCount,
                        )
                    },
                    onDisconnect = viewModel::disconnect,
                    onOpenServicePage = { url -> runCatching { uriHandler.openUri(url) } },
                    onOpenReleasePage = { runCatching { uriHandler.openUri(androidReleasesUrl) } },
                    discovery = discovery,
                    onFindHomeHub = { withLocalNetworkAccess(true, viewModel::findHomeHub) },
                    onRepairHomeAddress = { address -> withLocalNetworkAccess(true) { viewModel.repairHomeAddress(address) } },
                    onAllowLocalNetwork = { withLocalNetworkAccess(true, viewModel::onResume) },
                    onConfirmHomeNetwork = { withLocalNetworkAccess(true, viewModel::confirmSavedHomeNetwork) },
                    readFixedRanges = viewModel::readFixedRanges,
                    readAllTimeProjects = viewModel::readAllTimeProjects,
                    onOpenRecap = { recapRange = it },
                    leaderboard = leaderboard,
                    leaderboardActions = viewModel.leaderboardActions,
                    onDisablePublicHttps = viewModel::disablePublicHttps,
                    profileActions = HubProfileActions(
                        add = { url, fallback, secret, local, internet, name ->
                            withLocalNetworkAccess(HubAddressValidator.isLocalAddress(url) || HubAddressValidator.isLocalAddress(fallback)) {
                                viewModel.saveConnection(url, fallback, secret, local, internet, addedName = name)
                            }
                        },
                        pairQr = { connection, name ->
                            val access = if (connection.fallbackUrl != null) withOptionalLocalNetworkAccess else withLocalNetworkAccess
                            access(connection.allowLocalNetwork || connection.fallbackUrl != null) {
                                viewModel.pairFromQr(connection, name)
                            }
                        },
                        select = viewModel::switchHubProfile,
                        rename = viewModel::renameHubProfile,
                        remove = viewModel::removeHubProfile,
                        resetEditor = viewModel::resetConnectionEditor,
                        retryRead = viewModel::retrySavedHubs,
                        resetUnreadable = viewModel::resetSavedHubs,
                    ),
                ) }
                recapSnapshot?.let { snapshot ->
                    RecapHost(snapshot, { resolvedModelNames(it, repositoryState.modelAliases) }, recapRange.orEmpty()) { recapRange = null }
                }
            }
        }
    }
    }
}

/** The view a swipe leads to. Swiping on from the last one goes round to Home; swiping back stops at the first. */
internal fun swipeTarget(views: List<DashboardDestination>, index: Int, forward: Boolean): DashboardDestination? = when {
    index !in views.indices -> null
    !forward -> views.getOrNull(index - 1)
    index < views.lastIndex -> views[index + 1]
    else -> (if (DashboardDestination.Home in views) DashboardDestination.Home else views.first()).takeIf { it != views[index] }
}

@Composable
internal fun DashboardScaffold(
    state: HubRepositoryState,
    destination: DashboardDestination,
    form: ConnectionFormState,
    displayOptions: DisplayOptions,
    serviceStatus: ServiceStatusState,
    onChoose: (DashboardDestination) -> Unit,
    onRefresh: () -> Unit,
    onSaveConnection: (String, String, String, Boolean, Boolean) -> Unit,
    displayActions: DisplaySettingsActions,
    onDisconnect: () -> Unit,
    onOpenServicePage: (String) -> Unit,
    onOpenReleasePage: () -> Unit,
    discovery: HubDiscoveryState,
    onFindHomeHub: () -> Unit,
    onRepairHomeAddress: (String) -> Unit = {},
    onAllowLocalNetwork: () -> Unit = {},
    onConfirmHomeNetwork: () -> Unit = {},
    onDisablePublicHttps: () -> Unit = {},
    profileActions: HubProfileActions? = null,
    readFixedRanges: suspend (List<FixedRangePublication>) -> Map<FixedRangePublication, List<FixedRangeTotals>> = { emptyMap() },
    readAllTimeProjects: suspend (List<io.github.theminionooo.tokenmonitor.domain.ProjectPublication>) -> Map<String, List<io.github.theminionooo.tokenmonitor.domain.ProjectUsage>> = { emptyMap() },
    onOpenRecap: ((String) -> Unit)? = null,
    leaderboard: LeaderboardState = LeaderboardState(),
    leaderboardActions: LeaderboardActions = LeaderboardActions(),
) {
    var periodName by rememberSaveable { mutableStateOf(displayOptions.defaultPeriod) }
    // The default steers the period only when the setting changes; a rotation or theme switch must keep the period picked in the header.
    var appliedDefaultPeriod by rememberSaveable { mutableStateOf(displayOptions.defaultPeriod) }
    var homeReturnVisible by rememberSaveable { mutableStateOf(false) }
    // Destinations have separate compositions during AnimatedContent transitions.
    var modelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // The form also keeps results of unrelated Settings changes; only an attempt made here explains the notice.
    var homeNetworkAsked by remember(state.activeProfileId, state.homeNetworkApprovalRequired) { mutableStateOf(false) }
    val headerTotals = remember { mutableStateMapOf<DashboardDestination, HeaderTotal>() }
    val motionEnabled = LocalInteractionMotion.current
    val period = DashboardPeriod.entries.firstOrNull { it.name == periodName } ?: DashboardPeriod.Today
    val settingsOpen = destination == DashboardDestination.Settings
    val fixedRanges = rememberFixedRanges(state, active = period.statsKey == null && !settingsOpen && state.streamActive, readFixedRanges)
    val allTimeProjects = rememberAllTimeProjects(state, active = destination == DashboardDestination.Projects && period == DashboardPeriod.AllTime, readAllTimeProjects)
    LaunchedEffect(displayOptions.defaultPeriod) {
        if (displayOptions.defaultPeriod != appliedDefaultPeriod) {
            appliedDefaultPeriod = displayOptions.defaultPeriod
            periodName = displayOptions.defaultPeriod
        }
    }
    var swipeDirection by remember { mutableIntStateOf(0) }
    val chooseDestination: (DashboardDestination) -> Unit = { next ->
        swipeDirection = 0
        modelFilter = null
        homeReturnVisible = destination == DashboardDestination.Home && next != DashboardDestination.Home
        if (next == DashboardDestination.Home || next == DashboardDestination.Settings) homeReturnVisible = false
        onChoose(next)
    }
    // Swiping moves through the views in the dropdown's order; the dropdown stays the way to jump.
    val swipeViews = displayOptions.visibleViews.mapNotNull { title -> DashboardDestination.entries.firstOrNull { it.title == title } }
    val swipeIndex = swipeViews.indexOf(destination)
    val swipeEnabled = !settingsOpen && state.snapshot != null && swipeIndex >= 0 && swipeViews.size > 1
    var dragX by remember { mutableFloatStateOf(0f) }
    val dragTarget = when {
        !swipeEnabled -> null
        dragX < 0f -> swipeTarget(swipeViews, swipeIndex, forward = true)
        dragX > 0f -> swipeTarget(swipeViews, swipeIndex, forward = false)
        else -> null
    }
    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            // The first-run welcome page owns the whole screen; there is no Home to go back to yet.
            if (!(settingsOpen && !state.hasConnection)) {
                DesktopHeader(
                    state = state,
                    settingsOpen = settingsOpen,
                    showLiveIndicator = displayOptions.showLiveIndicator,
                    period = period,
                    onPeriodChange = { periodName = it.name },
                    onGoHome = { chooseDestination(DashboardDestination.Home) },
                    total = headerTotals[destination],
                    showPeriod = destination.usesPeriod,
                )
            }
        },
    ) { padding ->
        // The footer floats over the list: content runs to the bottom edge, fades out under the controls,
        // and every list adds [FooterClearance] so its last row can scroll clear of them.
        Box(Modifier.fillMaxSize()) {
        val contentPadding = PaddingValues(top = padding.calculateTopPadding())
        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                val enter = if (swipeDirection != 0) slideInHorizontally(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)) { it / 10 * swipeDirection }
                    else slideInVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)) { it / 28 }
                (fadeIn(tween(if (motionEnabled) 200 else 0, easing = DesktopEaseOut)) + enter) togetherWith fadeOut(tween(if (motionEnabled) 110 else 0))
            },
            label = "dashboard view",
            modifier = Modifier
                .graphicsLayer { translationX = (dragTarget?.let { dragX * 0.25f } ?: 0f) }
                .pointerInput(swipeEnabled, swipeIndex, swipeViews) {
                    if (!swipeEnabled) return@pointerInput
                    // Rows that scroll sideways themselves (heatmap, charts) consume their drags first and keep them.
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onDragCancel = { dragX = 0f },
                        onDragEnd = {
                            val target = when {
                                dragX <= -swipeThreshold -> swipeTarget(swipeViews, swipeIndex, forward = true)?.let { it to 1 }
                                dragX >= swipeThreshold -> swipeTarget(swipeViews, swipeIndex, forward = false)?.let { it to -1 }
                                else -> null
                            }
                            dragX = 0f
                            target?.let { (next, direction) -> chooseDestination(next); swipeDirection = direction }
                        },
                    ) { change, amount -> change.consume(); dragX += amount }
                },
        ) { visibleDestination ->
        if (visibleDestination == DashboardDestination.Settings) {
            ConnectionScreen(
                modifier = Modifier.padding(if (visibleDestination == DashboardDestination.Settings) padding else contentPadding),
                state = state,
                form = form,
                displayOptions = displayOptions,
                onSaveConnection = onSaveConnection,
                onDisablePublicHttps = onDisablePublicHttps,
                profileActions = profileActions,
                displayActions = displayActions,
                onDisconnect = onDisconnect,
                onOpenReleasePage = onOpenReleasePage,
                discovery = discovery,
                onFindHomeHub = onFindHomeHub,
                onRepairHomeAddress = onRepairHomeAddress,
                onAllowLocalNetwork = onAllowLocalNetwork,
                onConfirmHomeNetwork = onConfirmHomeNetwork,
            )
        } else if (visibleDestination == DashboardDestination.Leaderboard) {
            LeaderboardScreen(leaderboard, leaderboardActions, Modifier.padding(contentPadding))
        } else {
            // A period switch replaces every reading at once, so rolling totals sweep instead of ticking.
            CompositionLocalProvider(LocalTokenRollPeriod provides period,
                LocalModelNames provides rememberModelNames(state.snapshot, state.modelAliases)) {
                DashboardContent(
                    modifier = Modifier.padding(if (visibleDestination == DashboardDestination.Settings) padding else contentPadding),
                    state = state,
                    destination = visibleDestination,
                    period = period,
                    fixedRanges = fixedRanges,
                    allTimeProjects = allTimeProjects,
                    onChoose = chooseDestination,
                    onRefresh = onRefresh,
                    homeReturnVisible = homeReturnVisible,
                    modelFilter = modelFilter.takeIf { visibleDestination == DashboardDestination.Models },
                    onClearModelFilter = { modelFilter = null },
                    onOpenToolModels = { tool ->
                        chooseDestination(DashboardDestination.Models)
                        modelFilter = tool
                    },
                    serviceStatus = serviceStatus,
                    displayOptions = displayOptions,
                    onOpenServicePage = onOpenServicePage,
                    onHeaderTotal = { shownFor, total -> if (total == null) headerTotals.remove(shownFor) else headerTotals[shownFor] = total },
                    onShowPeriod = { periodName = it.name },
                    onOpenRecap = onOpenRecap,
                    homeNetwork = if (state.homeNetworkApprovalRequired) HomeNetworkRequest(
                        problem = form.result.takeIf { homeNetworkAsked && !form.successful },
                        busy = form.saving,
                        confirm = { homeNetworkAsked = true; onConfirmHomeNetwork() },
                    ) else null,
                )
            }
        }
        }
        // While dragging, the view the swipe leads to fades in at that edge.
        dragTarget?.let { target ->
            val progress = (kotlin.math.abs(dragX) / swipeThreshold).coerceIn(0f, 1f)
            SwipeHint(target.displayTitle, toNext = dragX < 0f, modifier = Modifier.align(if (dragX < 0f) Alignment.CenterEnd else Alignment.CenterStart).graphicsLayer { alpha = progress })
        }
        if (!settingsOpen) {
            FloatingFooter(modifier = Modifier.align(Alignment.BottomCenter)) {
                if (swipeEnabled) PageDots(count = swipeViews.size, selected = swipeIndex, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-14).dp))
                DesktopFooter(
                    destination = destination,
                    state = state,
                    displayOptions = displayOptions,
                    onChoose = chooseDestination,
                    onRefresh = onRefresh,
                )
            }
        }
        }
    }
}

internal const val androidReleasesUrl = "https://github.com/The-Minion-oOo/token-monitor-android/releases"
