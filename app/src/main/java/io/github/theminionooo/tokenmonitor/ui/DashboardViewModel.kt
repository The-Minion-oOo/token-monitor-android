package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardActions
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardController
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardStore
import io.github.theminionooo.tokenmonitor.R
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.theminionooo.tokenmonitor.data.HubRepositoryPool
import io.github.theminionooo.tokenmonitor.widget.WidgetLiveService
import io.github.theminionooo.tokenmonitor.widget.WidgetUpdateCoordinator
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.network.HubDiscovery
import io.github.theminionooo.tokenmonitor.data.network.LocalNetworkAccess
import io.github.theminionooo.tokenmonitor.data.network.PhoneNetworks
import io.github.theminionooo.tokenmonitor.data.network.ServiceStatusClient
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.data.storage.LimitBarMetric
import io.github.theminionooo.tokenmonitor.data.storage.RankingMetric
import io.github.theminionooo.tokenmonitor.data.storage.ReduceMotionMode
import io.github.theminionooo.tokenmonitor.data.storage.TextScale
import io.github.theminionooo.tokenmonitor.data.storage.TokenNumberAnimation
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.ServiceStatusSnapshot
import io.github.theminionooo.tokenmonitor.ui.system.SystemActions
import io.github.theminionooo.tokenmonitor.ui.system.SystemController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal enum class DashboardDestination(val title: String) {
    Home("Home"),
    Tools("Tools"),
    Status("Status"),
    Devices("Devices"),
    Models("Models"),
    Projects("Projects"),
    Sessions("Sessions"),
    Limits("Limits"),
    Trends("Trends"),
    LiveFlow("Live Flow"),
    Leaderboard("Leaderboard"),
    System(DisplayOptions.SYSTEM),
    Settings("Settings");

    /** Live Flow and System status show now and the leaderboard has its own periods, so the header's picker would do nothing there. */
    val usesPeriod: Boolean get() = showsTotal && this != Leaderboard

    val showsTotal: Boolean get() = this != LiveFlow && this != System

    val displayTitle: String get() = displayLabel(title)
}

internal data class ConnectionFormState(
    val saving: Boolean = false,
    val result: String? = null,
    val successful: Boolean = false,
    val profileUpdateFailed: Boolean = false,
)

internal data class ServiceStatusState(
    val loading: Boolean = false,
    val snapshot: ServiceStatusSnapshot? = null,
    /** The last check finished without any status to show. */
    val failed: Boolean = false,
)

internal data class HubDiscoveryState(
    val searching: Boolean = false,
    val found: String? = null,
    val message: String? = null,
)

internal class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HubRepositoryPool.acquire(application)
    suspend fun readFixedRanges(publications: List<FixedRangePublication>) =
        repository.readFixedRanges(publications)
    internal suspend fun readAllTimeProjects(publications: List<io.github.theminionooo.tokenmonitor.domain.ProjectPublication>) =
        repository.readAllTimeProjects(publications)
    /** Here, so turning the phone keeps the last minutes. */
    val speedHistory = io.github.theminionooo.tokenmonitor.ui.live.SpeedHistory()
    private val dashboardOwner = Any()
    private val displayPreferences = DisplayPreferences(application)
    private val serviceStatusClient = ServiceStatusClient()
    private val leaderboard = LeaderboardController(viewModelScope, LeaderboardStore(application))
    val leaderboardState = leaderboard.state
    val leaderboardActions = LeaderboardActions(
        allow = leaderboard::allow,
        decline = { choose(DashboardDestination.Home) },
        choose = leaderboard::choose,
        refresh = leaderboard::reload,
        more = leaderboard::loadMore,
        search = leaderboard::search,
        open = leaderboard::openProfile,
        close = leaderboard::closeProfile,
        choosePeriod = leaderboard::chooseProfilePeriod,
        pick = leaderboard::setMe,
        follow = leaderboard::follow,
        openReplay = leaderboard::openReplay,
        sortReplay = leaderboard::chooseReplaySort,
        closeReplay = leaderboard::closeReplay,
    )

    val hubState: StateFlow<HubRepositoryState> = repository.state
    private val system = SystemController(viewModelScope, repository::readSystem)
    val systemState = system.state
    val systemActions = SystemActions(pause = system::setPaused, refresh = system::refresh)
    private val _destination = MutableStateFlow(
        if (repository.state.value.hasConnection) DashboardDestination.Home else DashboardDestination.Settings,
    )
    val destination: StateFlow<DashboardDestination> = _destination.asStateFlow()
    private val _connectionForm = MutableStateFlow(ConnectionFormState())
    val connectionForm: StateFlow<ConnectionFormState> = _connectionForm.asStateFlow()
    val displayOptions = displayPreferences.options
    private val _serviceStatus = MutableStateFlow(ServiceStatusState())
    val serviceStatus: StateFlow<ServiceStatusState> = _serviceStatus.asStateFlow()
    private val hubDiscovery = HubDiscovery(addresses = { PhoneNetworks.lanAddresses(getApplication()) })
    private val _discovery = MutableStateFlow(HubDiscoveryState())
    val discovery: StateFlow<HubDiscoveryState> = _discovery.asStateFlow()
    private var discoveryJob: Job? = null

    private val hubMoves = HubMoveController(viewModelScope, home = repository::approvedHomeAddresses, search = { saved ->
        val ports = saved.mapNotNull { runCatching { java.net.URI(it).port }.getOrNull()?.takeIf { port -> port > 0 } } + HubDiscovery.defaultPort
        ports.distinct().firstNotNullOfOrNull { port ->
            val found = hubDiscovery.findAll(port)
            // A Hub that still answers at its old address has another problem than a new one.
            if (saved.any { it in found }) return@HubMoveController emptyList()
            found.takeIf { it.isNotEmpty() }
        }.orEmpty()
    }, prove = repository::provenHub, move = { address ->
        WidgetLiveService.stop(getApplication())
        repository.setWidgetActive(false)
        repository.useMovedHub(address)
    }, afterCheck = { updateForegroundWork() })
    val hubMove: StateFlow<HubMove> = hubMoves.state
    val hubMoveActions = HubMoveActions(use = hubMoves::use, dismiss = hubMoves::dismiss)

    init {
        viewModelScope.launch {
            hubState.map { listOf(it.activeProfileId, it.hubLost, it.streamActive) }.distinctUntilChanged().collect { updateHubMove() }
        }
    }

    private var resumed = false
    private var pausedDashboardRelease: Job? = null
    private var connectionCheck: Job? = null
    private var serviceStatusJob: Job? = null
    private var settingsReturnTo = DashboardDestination.Home

    fun onResume() {
        pausedDashboardRelease?.cancel()
        pausedDashboardRelease = null
        resumed = true
        if (LocalNetworkAccess.granted(getApplication())) {
            if (_connectionForm.value.result == LocalNetworkAccess.deniedMessage) {
                _connectionForm.value = _connectionForm.value.copy(result = null)
            }
            if (_discovery.value.message == LocalNetworkAccess.deniedMessage) {
                _discovery.value = _discovery.value.copy(message = null)
            }
        }
        updateForegroundWork()
    }

    fun onPause() {
        val hadDashboard = dashboardVisible
        val check = connectionCheck
        resumed = false
        updateServiceStatus()
        updateLeaderboard()
        updateSystem()
        updateHubMove()
        if (hadDashboard || check?.isActive == true) {
            // The ViewModel survives rotation, folding and night-mode recreation.
            pausedDashboardRelease = viewModelScope.launch {
                delay(750L)
                pausedDashboardRelease = null
                check?.cancel()
                if (hadDashboard) repository.setDashboardVisible(dashboardOwner, false)
            }
        }
    }

    fun choose(destination: DashboardDestination) {
        val current = _destination.value
        if (destination == DashboardDestination.Settings && current != DashboardDestination.Settings) settingsReturnTo = current
        _destination.value = destination
        _connectionForm.value = _connectionForm.value.copy(result = null)
        updateForegroundWork()
    }

    /**
     * System Back mirrors the desktop window: Settings returns to the view that
     * opened it, any other view returns Home, and Home lets Android leave the app.
     * Returns false when the app should not intercept the gesture.
     */
    fun navigateBack(): Boolean {
        val current = _destination.value
        return when {
            !hubState.value.hasConnection -> false
            current == DashboardDestination.Settings -> {
                // The view may have been hidden in Settings just now.
                val hidden = settingsReturnTo.title in DisplayOptions.defaultViews && settingsReturnTo.title !in displayOptions.value.visibleViews
                choose(if (hidden) DashboardDestination.Home else settingsReturnTo)
                true
            }
            current != DashboardDestination.Home -> {
                choose(DashboardDestination.Home)
                true
            }
            else -> false
        }
    }

    fun refresh() {
        if (dashboardVisible) repository.refreshDashboard(dashboardOwner)
        if (_destination.value == DashboardDestination.Status) refreshServiceStatus(force = true)
        if (_destination.value == DashboardDestination.Leaderboard) leaderboard.reload()
        if (_destination.value == DashboardDestination.System) system.refresh()
    }

    fun setColorfulToolMarks(enabled: Boolean) = displayPreferences.setColorfulToolMarks(enabled)
    fun setDisplayOptions(options: io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions) {
        displayPreferences.setOptions(options)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { WidgetUpdateCoordinator.refresh(getApplication()) }
    }
    fun setCompactTokenTotal(enabled: Boolean) = displayPreferences.setCompactTokenTotal(enabled)
    fun setReduceMotion(mode: ReduceMotionMode) = displayPreferences.setReduceMotion(mode)
    fun setTokenNumberAnimation(animation: TokenNumberAnimation) = displayPreferences.setTokenNumberAnimation(animation)
    fun setTextScale(scale: TextScale) = displayPreferences.setTextScale(scale)
    fun setAppFont(font: io.github.theminionooo.tokenmonitor.data.storage.AppFont) = displayPreferences.setAppFont(font)
    fun setFollowSystemTheme(enabled: Boolean) {
        displayPreferences.setFollowSystemTheme(enabled)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            WidgetUpdateCoordinator.refresh(getApplication())
        }
    }
    fun setThemeCode(code: String?) {
        displayPreferences.setThemeCode(code)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            WidgetUpdateCoordinator.refresh(getApplication())
        }
    }
    fun setShowLiveIndicator(enabled: Boolean) = displayPreferences.setShowLiveIndicator(enabled)
    fun setShowToolIcons(enabled: Boolean) = displayPreferences.setShowToolIcons(enabled)
    fun setRankingMetric(metric: RankingMetric) = displayPreferences.setRankingMetric(metric)
    fun setShowLimitSource(enabled: Boolean) = displayPreferences.setShowLimitSource(enabled)
    fun setShowAccountEmails(enabled: Boolean) = displayPreferences.setShowAccountEmails(enabled)
    fun setShowSessionTitles(enabled: Boolean) = displayPreferences.setShowSessionTitles(enabled)
    fun setLimitBarMetric(metric: LimitBarMetric) = displayPreferences.setLimitBarMetric(metric)
    fun setDefaultPeriod(period: String) = displayPreferences.setDefaultPeriod(period)
    fun setViewVisible(view: String, visible: Boolean) {
        displayPreferences.setViewVisible(view, visible)
        if (view == DashboardDestination.Leaderboard.title && !visible) leaderboard.forbid()
    }
    fun setHomeModuleVisible(module: String, visible: Boolean) { displayPreferences.setHomeModuleVisible(module, visible); updateSystem() }
    fun moveView(view: String, offset: Int) = displayPreferences.moveView(view, offset)
    fun moveHomeModule(module: String, offset: Int) = displayPreferences.moveHomeModule(module, offset)
    fun setHomeListCount(module: String, count: Int) = displayPreferences.setHomeListCount(module, count)

    private val _homeNetworkConfirmation = MutableStateFlow<List<String>>(emptyList())
    val homeNetworkConfirmation = _homeNetworkConfirmation.asStateFlow()
    private var homeNetworkDecision: CompletableDeferred<Boolean>? = null

    private suspend fun requestHomeNetworkConfirmation(addresses: List<String>): Boolean {
        val decision = CompletableDeferred<Boolean>()
        homeNetworkDecision = decision
        _homeNetworkConfirmation.value = addresses
        return try {
            decision.await()
        } finally {
            homeNetworkDecision = null
            _homeNetworkConfirmation.value = emptyList()
        }
    }

    fun answerHomeNetworkConfirmation(confirmed: Boolean) {
        homeNetworkDecision?.complete(confirmed)
    }

    fun confirmSavedHomeNetwork() {
        checkConnection(returnHome = false) { repository.confirmSavedHomeNetworks(::requestHomeNetworkConfirmation) }
    }

    fun saveConnection(url: String, fallbackUrl: String, secret: String, allowLocalNetwork: Boolean, allowPublicHttps: Boolean = false, addedName: String? = null) {
        checkConnection(returnHome = true) { repository.validateAndSave(url, fallbackUrl, secret, allowLocalNetwork, allowPublicHttps, addedName,
            confirmHomeNetworks = ::requestHomeNetworkConfirmation) }
    }

    fun pairFromQr(connection: HubConnection, name: String) {
        checkConnection(returnHome = true) { repository.pairFromQr(connection, name, confirmHomeNetworks = ::requestHomeNetworkConfirmation) }
    }

    fun switchHubProfile(id: String) = changeProfile {
        if (repository.switchHubProfile(id)) {
            resetConnectionEditor()
            choose(DashboardDestination.Home)
        } else error("Hub profile is no longer available")
    }

    fun renameHubProfile(id: String, name: String) = changeProfile { repository.renameHubProfile(id, name) }

    fun removeHubProfile(id: String) = changeProfile {
        repository.removeHubProfile(id)
        if (!hubState.value.hasConnection) {
            resetConnectionEditor()
            choose(DashboardDestination.Settings)
        }
    }

    fun resetConnectionEditor() {
        discoveryJob?.cancel()
        _connectionForm.value = ConnectionFormState()
        _discovery.value = HubDiscoveryState()
    }

    private fun changeProfile(operation: () -> Unit) {
        if (_connectionForm.value.saving) return
        _connectionForm.value = ConnectionFormState()
        runCatching(operation).onFailure {
            if (it is io.github.theminionooo.tokenmonitor.data.storage.UnreadableSavedHubs) repository.retrySavedHubs()
            _connectionForm.value = ConnectionFormState(profileUpdateFailed = true)
        }
    }

    fun retrySavedHubs() = changeProfile {
        if (!repository.retrySavedHubs()) {
            _connectionForm.value = ConnectionFormState(
                result = appText(R.string.hub_profiles_retry_failed, "Android still couldn't read your saved Hubs. Try again after restarting the app."),
                profileUpdateFailed = true,
            )
        }
    }

    fun resetSavedHubs() {
        if (_connectionForm.value.saving) return
        viewModelScope.launch {
            _connectionForm.value = ConnectionFormState(saving = true)
            try {
                repository.resetUnreadableSavedHubs()
                resetConnectionEditor()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _connectionForm.value = ConnectionFormState(
                    result = appText(R.string.hub_profiles_reset_failed, "Saved Hubs couldn't be reset. Try again."),
                    profileUpdateFailed = true,
                )
            } finally {
                _connectionForm.value = _connectionForm.value.copy(saving = false)
            }
        }
    }

    fun disablePublicHttps() = changeProfile {
        WidgetLiveService.stop(getApplication())
        repository.setWidgetActive(false)
        repository.disablePublicHttps()
    }

    fun repairHomeAddress(address: String) {
        checkConnection(returnHome = false) { repository.repairHomeAddress(address, ::requestHomeNetworkConfirmation) }
    }

    fun localNetworkPermissionDenied() {
        _connectionForm.value = ConnectionFormState(result = LocalNetworkAccess.deniedMessage)
        _discovery.value = HubDiscoveryState(message = LocalNetworkAccess.deniedMessage)
    }

    private fun checkConnection(returnHome: Boolean, operation: suspend () -> String?) {
        if (_connectionForm.value.saving) return
        connectionCheck = viewModelScope.launch {
            _connectionForm.value = ConnectionFormState(saving = true)
            try {
                WidgetLiveService.stop(getApplication())
                repository.setWidgetActive(false)
                val error = operation()
                _connectionForm.value = ConnectionFormState(result = error ?: appText(R.string.ui_connected_the_home_address_is_verified_and_saved_ec8b8, "Connected. The home address is verified and saved."), successful = error == null)
                if (error == null) {
                    _discovery.value = HubDiscoveryState()
                    if (returnHome) choose(DashboardDestination.Home)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                _connectionForm.value = ConnectionFormState(result = appText(R.string.ui_connection_check_paused_try_again_4d00c, "Connection check paused. Try again."))
                throw cancelled
            } finally {
                _connectionForm.value = _connectionForm.value.copy(saving = false)
            }
        }
    }

    /** Looks for a Hub on the current Wi-Fi and reports the address so the form can fill it in. */
    fun findHomeHub() {
        if (!LocalNetworkAccess.granted(getApplication())) {
            localNetworkPermissionDenied()
            return
        }
        if (discoveryJob?.isActive == true) return
        _discovery.value = HubDiscoveryState(searching = true)
        discoveryJob = viewModelScope.launch {
            val found = try {
                hubDiscovery.findOnLocalNetwork()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            _discovery.value = HubDiscoveryState(
                found = found,
                message = if (found != null) appText(R.string.ui_found_a_hub_test_and_save_this_address_to_use_it_7681b, "Found a Hub. Test and save this address to use it.")
                else appText(R.string.ui_no_hub_answered_on_this_wi_fi_check_that_the_desktop_00505, "No Hub answered on this Wi-Fi. Check that the desktop app is running with Host Hub on, then try again."),
            )
        }
    }

    fun disconnect() {
        changeProfile {
            repository.disconnect()
            resetConnectionEditor()
            choose(DashboardDestination.Settings)
            _connectionForm.value = ConnectionFormState(result = appText(R.string.ui_the_saved_hub_connection_was_removed_from_this_phone_9bbae, "The saved Hub connection was removed from this phone."), successful = true)
        }
    }

    override fun onCleared() {
        discoveryJob?.cancel()
        serviceStatusJob?.cancel()
        repository.setDashboardVisible(dashboardOwner, false)
        HubRepositoryPool.release(repository)
    }

    private fun updateHubMove() = hubState.value.run { hubMoves.update(activeProfileId, dashboardVisible, hubLost, streamActive) }

    private fun updateForegroundWork() {
        repository.setDashboardVisible(dashboardOwner, dashboardVisible)
        updateServiceStatus()
        updateLeaderboard()
        updateSystem()
        updateHubMove()
    }

    /** The computers report more often while someone asks, so only a page that shows their status does. */
    private fun updateSystem() = system.setVisible(resumed && when (_destination.value) {
        DashboardDestination.System -> true
        DashboardDestination.Home -> DisplayOptions.SYSTEM in displayOptions.value.visibleHomeModules
        else -> false
    }, hubState.value.run { "$activeProfileId $connectionUrl" })

    private fun updateLeaderboard() = leaderboard.setVisible(resumed && _destination.value == DashboardDestination.Leaderboard)

    private fun updateServiceStatus() {
        if (resumed && _destination.value == DashboardDestination.Status) {
            refreshServiceStatus()
        } else {
            serviceStatusJob?.cancel()
            serviceStatusJob = null
            _serviceStatus.value = _serviceStatus.value.copy(loading = false)
        }
    }

    private val dashboardVisible get() = resumed && _destination.value != DashboardDestination.Settings

    private fun refreshServiceStatus(force: Boolean = false) {
        if (!resumed || _destination.value != DashboardDestination.Status || serviceStatusJob?.isActive == true) return
        val current = _serviceStatus.value.snapshot
        if (!force && current != null && System.currentTimeMillis() - current.checkedAt < serviceStatusCacheMs) return
        _serviceStatus.value = _serviceStatus.value.copy(loading = true)
        serviceStatusJob = viewModelScope.launch {
            val snapshot = runCatching { serviceStatusClient.load() }.getOrNull()
            ensureActive()
            if (resumed && _destination.value == DashboardDestination.Status) {
                _serviceStatus.value = ServiceStatusState(loading = false, snapshot = snapshot ?: current, failed = snapshot == null && current == null)
            }
        }
    }

    private companion object {
        const val serviceStatusCacheMs = 60_000L
    }
}
