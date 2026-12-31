package io.github.theminionooo.tokenmonitor.data

// Source origin: tm-android-1fe514ceeabd3cccd77ffd1f

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.ui.appText
import android.content.Context
import android.os.SystemClock
import io.github.theminionooo.tokenmonitor.data.network.BackoffPolicy
import io.github.theminionooo.tokenmonitor.data.network.EndpointFailover
import io.github.theminionooo.tokenmonitor.data.network.HubAddressValidation
import io.github.theminionooo.tokenmonitor.data.network.HubAddressValidator
import io.github.theminionooo.tokenmonitor.data.network.HubApiClient
import io.github.theminionooo.tokenmonitor.data.network.HubTimingRecorder
import io.github.theminionooo.tokenmonitor.data.network.HubTimingStage
import io.github.theminionooo.tokenmonitor.data.network.HubTimingReason
import io.github.theminionooo.tokenmonitor.data.network.HubTimingOutcome
import io.github.theminionooo.tokenmonitor.data.network.HubTimingRoute
import io.github.theminionooo.tokenmonitor.data.network.HubStartupTimeouts
import io.github.theminionooo.tokenmonitor.data.network.HubNetworkChange
import io.github.theminionooo.tokenmonitor.data.network.HubTimings
import io.github.theminionooo.tokenmonitor.data.network.HubApiException
import io.github.theminionooo.tokenmonitor.data.network.hubTlsMessage
import io.github.theminionooo.tokenmonitor.data.network.HubRouteGuard
import io.github.theminionooo.tokenmonitor.data.network.HomeLan
import io.github.theminionooo.tokenmonitor.data.network.HomeNetworkApproval
import io.github.theminionooo.tokenmonitor.data.network.HomeNetworkApprovalRequired
import io.github.theminionooo.tokenmonitor.data.network.HubNetworkChanged
import io.github.theminionooo.tokenmonitor.data.network.approvesHomeNetwork
import io.github.theminionooo.tokenmonitor.data.network.HubStreamEvent
import io.github.theminionooo.tokenmonitor.data.network.PhoneNetworks
import io.github.theminionooo.tokenmonitor.data.network.StreamConnectionHealth
import io.github.theminionooo.tokenmonitor.data.network.LocalNetworkAccess
import io.github.theminionooo.tokenmonitor.data.network.prepareHomeAddressRepair
import io.github.theminionooo.tokenmonitor.data.network.WireHubSnapshot
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.protocol.decodeLimitAccountPresentation
import io.github.theminionooo.tokenmonitor.data.protocol.decodeModelAliases
import io.github.theminionooo.tokenmonitor.data.protocol.HubStreamProtocol
import io.github.theminionooo.tokenmonitor.data.protocol.encodeStreamStats
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.HubProfileSummary
import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfile
import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfiles
import io.github.theminionooo.tokenmonitor.data.storage.UnreadableSavedHubs
import io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfilesChanged
import io.github.theminionooo.tokenmonitor.data.storage.LEGACY_HUB_PROFILE
import io.github.theminionooo.tokenmonitor.data.storage.SerialDiskQueue
import io.github.theminionooo.tokenmonitor.data.storage.SnapshotCache
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.ProjectPublication
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SystemAnswer
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.fixedRangePublications
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HubSubscriptions
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.LimitAccountPresentation
import io.github.theminionooo.tokenmonitor.domain.ModelAliasSettings
import io.github.theminionooo.tokenmonitor.domain.HubStats
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.retainDeviceHistories
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext
import io.github.theminionooo.tokenmonitor.data.network.HubNetworkObserver
import io.github.theminionooo.tokenmonitor.widget.WidgetUpdateCoordinator
import io.github.theminionooo.tokenmonitor.widget.WidgetRefreshScheduler
import io.github.theminionooo.tokenmonitor.widget.WidgetRefreshDecision
import io.github.theminionooo.tokenmonitor.widget.WidgetRefreshRun
import io.github.theminionooo.tokenmonitor.widget.widgetRefreshDecision
import io.github.theminionooo.tokenmonitor.widget.WidgetRuntime
import io.github.theminionooo.tokenmonitor.widget.WidgetLiveService
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshSettings
import io.github.theminionooo.tokenmonitor.data.network.widgetRefreshWifiAvailable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.serialization.json.JsonObject

/** Why an address was not saved. It is worth another try unless the Hub there turned the secret down. */
internal class HubMoveProblem(val message: String, val retry: Boolean)

internal data class HubRepositoryState(
    val hasConnection: Boolean = false,
    /** The saved Hub base address, for display only. The secret never enters UI state. */
    val connectionUrl: String? = null,
    /** The optional home Wi-Fi address tried when [connectionUrl] does not answer. */
    val fallbackUrl: String? = null,
    /** Whichever saved address answered most recently. */
    val activeUrl: String? = null,
    val allowLocalNetwork: Boolean = false,
    val allowPublicHttps: Boolean = false,
    val localNetworkPermissionRequired: Boolean = false,
    val homeNetworkApprovalRequired: Boolean = false,
    /** No saved address answered, more than once in a row. */
    val hubLost: Boolean = false,
    val snapshot: HubSnapshot? = null,
    val refreshing: Boolean = false,
    val streamActive: Boolean = false,
    val widgetLiveActive: Boolean = false,
    val message: String? = null,
    val modelAliases: ModelAliasSettings? = null,
    val limitAccountPresentation: LimitAccountPresentation? = null,
    /** The Hub answered 401; retrying cannot help until the pairing changes. */
    val secretRejected: Boolean = false,
    val activeProfileId: String? = null,
    val profiles: List<HubProfileSummary> = emptyList(),
    val savedHubsUnreadable: Boolean = false,
    val savedHubsResetAvailable: Boolean = false,
)

internal fun retainDeviceHistory(streamed: HubStats, previous: List<DeviceUsage>): HubStats = streamed.copy(
    devices = retainDeviceHistories(streamed.devices, previous),
)

/**
 * The /history and /subscriptions bodies only change on a full reload, but every stream event and widget
 * poll rebuilds the snapshot. Keep their decoded form while the raw text is the same object.
 */
internal class DecodedBodies {
    private var historyRaw: String? = null
    private var history: HubHistory? = null
    private var subscriptionsRaw: String? = null
    private var subscriptions: HubSubscriptions? = null

    @Synchronized fun history(raw: String?): HubHistory? {
        if (raw == null) return null
        if (raw !== historyRaw) { history = HubProtocolParser.decodeHistory(raw); historyRaw = raw }
        return history
    }

    @Synchronized fun clear() {
        historyRaw = null; history = null; subscriptionsRaw = null; subscriptions = null
    }

    @Synchronized fun subscriptions(raw: String?): HubSubscriptions? {
        if (raw == null) return null
        if (raw !== subscriptionsRaw) { subscriptions = HubProtocolParser.decodeSubscriptions(raw); subscriptionsRaw = raw }
        return subscriptions
    }
}

/** Stream/poll updates reuse the latest device history rather than decoding the older /devices response. */
internal fun decodeStatsUpdate(
    wire: WireHubSnapshot,
    previousDevices: List<DeviceUsage>,
    bodies: DecodedBodies = DecodedBodies(),
    previousSnapshot: HubSnapshot? = null,
    decodedStats: HubStats? = null,
): HubSnapshot {
    val decoded = HubProtocolParser.decodeSnapshot(
        wire.health, wire.resolvedStats, null, wire.history, wire.subscriptions, wire.capturedAt,
        decodedHistory = bodies.history(wire.history), decodedSubscriptions = bodies.subscriptions(wire.subscriptions),
        decodedStats = decodedStats,
    )
    if (!decoded.health.ok || decoded.health.role != "hub") throw HubApiException(200, appText(R.string.ui_r2_not_a_hub, "The address is not a Token Monitor Hub."))
    val updated = decoded.copy(stats = retainDeviceHistory(decoded.stats, previousDevices))
    return previousSnapshot?.let { reuseSnapshotData(it, updated) } ?: updated
}

internal enum class HubWorkMode { Idle, WidgetPolling, DashboardStreaming }

internal const val WIDGET_POLL_INTERVAL_MS = 30_000L

internal fun selectHubWorkMode(
    dashboardVisible: Boolean,
    widgetActive: Boolean,
    widgetDeadline: Long? = null,
    elapsedRealtime: Long = 0,
): HubWorkMode = when {
    dashboardVisible -> HubWorkMode.DashboardStreaming
    widgetActive && (widgetDeadline == null || elapsedRealtime < widgetDeadline) -> HubWorkMode.WidgetPolling
    else -> HubWorkMode.Idle
}

/** Owns state on the main dispatcher; socket and disk work run on IO dispatchers. */
internal class HubRepository(
    context: Context,
    private val timing: HubTimingRecorder = HubTimings.recorder,
    private val saveCache: (SnapshotCache, WireHubSnapshot) -> Unit = { cache, wire -> cache.save(wire) },
    private val connectionStore: SecureConnectionStore = SecureConnectionStore(context.applicationContext),
    private val loadCache: (SnapshotCache) -> WireHubSnapshot? = { it.read() },
) {
    private val appContext = context.applicationContext
    private val homeNetwork = HomeNetworkApproval(appContext)
    private var savedHubsFailure: UnreadableSavedHubs? = null
    private val savedHubsUnreadable get() = savedHubsFailure != null
    private var savedProfiles = try {
        connectionStore.checkedProfiles()
    } catch (error: UnreadableSavedHubs) {
        savedHubsFailure = error
        SavedHubProfiles()
    }
    private var cache = SnapshotCache(appContext, savedProfiles.activeId ?: LEGACY_HUB_PROFILE)
    private var widgetRefresh = WidgetRefreshPreferences(appContext, savedProfiles.activeId ?: LEGACY_HUB_PROFILE)
    private val decodedBodies = DecodedBodies()
    private val backoff = BackoffPolicy()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val diskQueue = SerialDiskQueue(diskScope)
    private val network = HubNetworkObserver(appContext) { change -> scope.launch { networkChanged(change) } }
    private var connection: HubConnection? = savedProfiles.active?.connection
    private var activeUrl: String? = connection?.baseUrl
    private var lastWireSnapshot: WireHubSnapshot? = null
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<HubRepositoryState> = _state.asStateFlow()
    private var pendingCacheWrite: WireHubSnapshot? = null
    private var lastCacheWriteAt = 0L
    private var foregroundJob: Job? = null
    private var activeWorkMode = HubWorkMode.Idle
    private var activeTimingRun = 0
    private var subscriptionJob: Job? = null
    private val reconnectDelay = ReconnectDelay()
    private var reconnectNoticeJob: Job? = null
    private var reconnectCause: String? = null
    private var reconnectNoticeShown = false
    private var aliasJob: Job? = null
    private var aliasRecord: ModelAliasSettings? = null
    private val aliasReads = AliasReadGate()
    private val quotaNotifications = QuotaNotifications(appContext)
    private var limitPresentationJob: Job? = null
    private val limitPresentationReads = AliasReadGate()
    private val streamUpdates = StreamUpdateCoalescer()
    private val streamApplyLock = Mutex()
    private val fixedRangeReadLock = Mutex()
    private var streamFlushJob: Job? = null
    private var activeApi: HubApiClient? = null
    private val dashboardOwners = mutableSetOf<Any>()
    @Volatile private var dashboardVisible = false
    @Volatile private var widgetActive = false
    @Volatile private var widgetDeadline: Long? = null
    private val desiredWorkMode get() = if (savedHubsUnreadable) HubWorkMode.Idle
        else selectHubWorkMode(dashboardVisible, widgetActive, widgetDeadline, SystemClock.elapsedRealtime())
    private val workAllowed get() = desiredWorkMode != HubWorkMode.Idle
    @Volatile private var generation = 0L
    private var lastSubscriptionAttemptAt = 0L
    private var attemptedSubscriptionVersion = ""
    private var backgroundApi: HubApiClient? = null
    internal val backgroundRefreshBusy: Boolean get() = dashboardVisible || widgetActive || activeApi != null || backgroundApi != null

    fun cancelWidgetBackgroundRefresh() {
        backgroundApi?.close()
    }

    /** Main-thread admission and generation checks prevent a scheduled read competing with visible work. */
    suspend fun refreshWidgetInBackground() {
        val refreshPreferences = widgetRefresh
        val settings = refreshPreferences.settings
        val decision = widgetRefreshDecision(settings.interval, WidgetUpdateCoordinator.hasWidgets(appContext),
            connection != null && !savedHubsUnreadable, refreshPreferences.record.secretRejected, dashboardVisible,
            WidgetRuntime.session.enabled || WidgetRuntime.session.refreshing || widgetActive,
            activeApi != null || backgroundApi != null)
        if (decision == WidgetRefreshDecision.Cancel) { WidgetRefreshScheduler.reconcileAsync(appContext); return }
        if (decision == WidgetRefreshDecision.Skip || (settings.wifiOnly && !widgetRefreshWifiAvailable(appContext))) return
        val saved = connection ?: return
        val token = generation
        val deadline = SystemClock.elapsedRealtime() + 45_000L
        val run = WidgetRefreshRun(deadline)
        val api = HubApiClient(timing, homeNetworkForRequest = ::requireHomeNetwork) {
            if (token != generation || dashboardVisible || widgetActive ||
                refreshPreferences.settings != settings || refreshPreferences.record.secretRejected || !WidgetUpdateCoordinator.hasWidgets(appContext)) {
                throw CancellationException("Scheduled widget refresh ended")
            }
            run.beforeRequest(SystemClock.elapsedRealtime(), !settings.wifiOnly || widgetRefreshWifiAvailable(appContext))
            requireRouteAllowed(it)
        }
        backgroundApi = api
        val manager = appContext.getSystemService(android.net.ConnectivityManager::class.java)
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) {
                if (settings.wifiOnly && !widgetRefreshWifiAvailable(appContext)) api.close()
            }
            override fun onLost(network: android.net.Network) {
                if (settings.wifiOnly) api.close()
            }
        }
        var observing = false
        try {
            manager.registerDefaultNetworkCallback(callback)
            observing = true
            coroutineScope {
                // Socket IO is blocking: close it independently at the deadline, including a stuck read.
                val timeout = launch { delay(45_000); api.close() }
                try {
                    withTimeout(45_000) {
                        cacheLoadJob?.join()
                        val (url, wire) = withContext(Dispatchers.IO) {
                            EndpointFailover.run(permittedRoutes(saved, activeUrl)) {
                                api.loadWidgetSnapshot(saved.copy(baseUrl = it), lastWireSnapshot)
                            }
                        }
                        val snapshot = withContext(Dispatchers.IO) { parse(wire) }
                        ensureActive()
                        if (token == generation && connection === saved && !dashboardVisible && !widgetActive) {
                            activeUrl = url
                            applySuccess(wire, snapshot, evaluateQuotaAlerts = true)
                            // The disk queue drains when the last owner closes. Network success no longer waits for it.
                            run.applied()
                        }
                    }
                } finally { timeout.cancel() }
            }
        } catch (_: TimeoutCancellationException) {
            if (!run.completed && token == generation) widgetBackgroundFailure(false)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            if (!run.completed && token == generation) {
                widgetBackgroundFailure(error is HubApiException && error.statusCode == 401, error is HomeNetworkApprovalRequired)
            }
        } finally {
            api.close()
            if (observing) manager.unregisterNetworkCallback(callback)
            if (!savedHubsUnreadable && refreshPreferences === widgetRefresh) refreshPreferences.traffic(api.receivedBytes, run.completed)
            if (backgroundApi === api) backgroundApi = null
        }
    }

    private fun widgetBackgroundFailure(rejected: Boolean, approvalRequired: Boolean = false) {
        widgetRefresh.failure(System.currentTimeMillis(), rejected, approvalRequired)
        if (rejected) _state.update { it.copy(secretRejected = true) }
        WidgetRefreshScheduler.reconcileAsync(appContext)
        diskQueue.enqueue { WidgetUpdateCoordinator.refreshSaved(appContext) }
    }

    internal var cacheLoadJob: Job? = hydrateCache()
        private set

    private var aliasLoadJob: Job? = hydrateAliases()

    private fun hydrateCache(): Job? = connection?.let { saved ->
        val selectedCache = cache
        scope.launch {
            val cached = withContext(Dispatchers.IO) {
                runCatching {
                    timing.measure(HubTimingStage.CACHE_DECODE) { loadCache(selectedCache)?.let { it to parse(it, cached = true) } }
                }.getOrNull()
            } ?: return@launch
            // A network response or a pairing change always wins over a delayed disk read.
            if (connection === saved && lastWireSnapshot == null && _state.value.snapshot == null) {
                lastWireSnapshot = cached.first
                _state.update { it.copy(snapshot = cached.second) }
            }
        }
    }

    private fun hydrateAliases(): Job? = connection?.let { saved ->
        val id = savedProfiles.activeId
        scope.launch {
            val stored = withContext(Dispatchers.IO) {
                try {
                    connectionStore.readModelAliases(id)?.let(::decodeModelAliases)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
            if (connection === saved && aliasRecord == null) {
                aliasRecord = stored
                _state.update { it.copy(modelAliases = stored) }
            }
        }
    }

    fun setDashboardVisible(owner: Any, visible: Boolean) {
        updateDashboardOwner(owner, visible)
        val reason = if (visible) HubTimingReason.OWNER_VISIBLE else HubTimingReason.OWNER_HIDDEN
        timing.mark(HubTimingStage.DASHBOARD_OWNER, activeTimingRun, reason)
        reconcileWork(reason = reason)
    }

    /** Reassert this screen's lifecycle state and restart once, even if its lease was lost. */
    fun refreshDashboard(owner: Any) {
        updateDashboardOwner(owner, true)
        reconcileWork(forceRefresh = true, reason = HubTimingReason.MANUAL_REFRESH)
    }

    private fun updateDashboardOwner(owner: Any, visible: Boolean) {
        if (visible) dashboardOwners.add(owner) else dashboardOwners.remove(owner)
        dashboardVisible = dashboardOwners.isNotEmpty()
    }

    fun setWidgetActive(active: Boolean, deadlineElapsedRealtime: Long? = null) {
        widgetActive = active
        widgetDeadline = if (active) deadlineElapsedRealtime else null
        reconcileWork()
    }

    private fun reconcileWork(forceRefresh: Boolean = false, reason: HubTimingReason = HubTimingReason.MODE_CHANGE) {
        _state.update { it.copy(localNetworkPermissionRequired = needsLocalPermission()) }
        val desired = desiredWorkMode
        if (desired == HubWorkMode.Idle) {
            network.stop()
            if (activeWorkMode != HubWorkMode.Idle) stopForegroundWork(reason)
            return
        }
        network.start()
        if (forceRefresh || foregroundJob?.isActive != true || activeWorkMode != desired) {
            stopForegroundWork(reason)
            startForegroundWork(desired, reason)
        }
    }

    fun refreshNow() {
        if (connection == null || !workAllowed) return
        reconcileWork(forceRefresh = true, reason = HubTimingReason.MANUAL_REFRESH)
    }

    /** Same main-thread path used by the Android callback and deterministic restart fixtures. */
    internal fun networkChanged(change: HubNetworkChange) {
        val reason = if (change == HubNetworkChange.AVAILABLE) HubTimingReason.NETWORK_AVAILABLE else HubTimingReason.NETWORK_LOST
        timing.mark(HubTimingStage.NETWORK_CHANGE, activeTimingRun, reason)
        if (connection != null && workAllowed) reconcileWork(forceRefresh = true, reason = reason)
    }

    suspend fun validateAndSave(
        rawUrl: String, rawFallbackUrl: String, secret: String,
        allowLocalNetwork: Boolean, allowPublicHttps: Boolean = false,
        addedName: String? = null,
        confirmHomeNetworks: suspend (List<String>) -> Boolean = { false },
    ): String? {
        val primary = when (val result = HubAddressValidator.validate(rawUrl, secret, allowLocalNetwork, allowPublicHttps)) {
            is HubAddressValidation.Allowed -> result.connection
            is HubAddressValidation.Rejected -> return result.reason
        }
        val fallback = if (rawFallbackUrl.isBlank()) null else {
            when (val result = HubAddressValidator.validate(rawFallbackUrl, secret, true)) {
                is HubAddressValidation.Allowed -> result.connection.baseUrl
                is HubAddressValidation.Rejected -> return appText(R.string.ui_r2_home_wifi_address_reason, "Home Wi-Fi address: %1\$s", result.reason)
            }
        }
        val candidate = primary.copy(fallbackUrl = fallback?.takeIf { it != primary.baseUrl })
        val inherited = connection?.takeIf { addedName == null && it.baseUrl == candidate.baseUrl && it.secret == candidate.secret }
            ?.approvedHomeNetworks.orEmpty().filterKeys { it in EndpointFailover.candidates(candidate, null) }
        return confirmAndVerify(candidate.copy(approvedHomeNetworks = inherited), addedName = addedName,
            confirmHomeNetworks = confirmHomeNetworks)
    }

    suspend fun pairFromQr(connection: HubConnection, name: String, confirmHomeNetworks: suspend (List<String>) -> Boolean = { false }): String? {
        val scanned = when (val validation = HubAddressValidator.validate(
            connection.baseUrl, connection.secret, connection.allowLocalNetwork, connection.allowPublicHttps,
        )) {
            is HubAddressValidation.Allowed -> validation.connection
            is HubAddressValidation.Rejected -> return validation.reason
        }
        val directMatches = savedProfiles.entries.filter {
            canonicalPairingAddress(it.connection.baseUrl, it.connection.secret) == scanned.baseUrl
        }
        val direct = directMatches.firstOrNull { it.id == savedProfiles.activeId } ?: directMatches.firstOrNull()
        if (direct != null) {
            val candidate = direct.connection.copy(
                baseUrl = scanned.baseUrl,
                secret = scanned.secret,
                allowLocalNetwork = direct.connection.allowLocalNetwork || scanned.allowLocalNetwork,
                allowPublicHttps = direct.connection.allowPublicHttps || scanned.allowPublicHttps,
                // As everywhere else, a new secret is only sent on a home network after that was approved again.
                approvedHomeNetworks = if (direct.connection.secret == scanned.secret) direct.connection.approvedHomeNetworks else emptyMap(),
            )
            return confirmAndVerify(candidate, testAddress = scanned.baseUrl, updateProfile = direct, confirmHomeNetworks = confirmHomeNetworks)
        }

        // A configured fallback is a known alternate address only if its credential also matches.
        val fallback = savedProfiles.entries.singleOrNull { profile ->
            val saved = profile.connection
            saved.secret == scanned.secret && saved.fallbackUrl?.let {
                canonicalPairingAddress(it, saved.secret)
            } == scanned.baseUrl
        }
        if (fallback != null) {
            return confirmAndVerify(
                fallback.connection.copy(fallbackUrl = scanned.baseUrl),
                testAddress = scanned.baseUrl,
                updateProfile = fallback,
                confirmHomeNetworks = confirmHomeNetworks,
            )
        }
        return confirmAndVerify(scanned, addedName = name, confirmHomeNetworks = confirmHomeNetworks)
    }

    private fun canonicalPairingAddress(url: String, secret: String): String? =
        (HubAddressValidator.validate(url, secret, true, true) as? HubAddressValidation.Allowed)?.connection?.baseUrl

    suspend fun repairHomeAddress(rawAddress: String, confirmHomeNetworks: suspend (List<String>) -> Boolean = { false }): String? {
        val candidate = when (val result = prepareHomeAddressRepair(connection, rawAddress)) {
            is HubAddressValidation.Allowed -> result.connection
            is HubAddressValidation.Rejected -> return result.reason
        }
        val address = candidate.fallbackUrl ?: candidate.baseUrl
        val approvals = candidate.approvedHomeNetworks.filterKeys { it in EndpointFailover.candidates(candidate, null) }
        // A reachable primary must never conceal a bad repair.
        return confirmAndVerify(candidate.copy(approvedHomeNetworks = approvals), testAddress = address,
            confirmHomeNetworks = confirmHomeNetworks)
    }

    /** The saved home addresses, but only on the network they were approved for. */
    suspend fun approvedHomeAddresses(): List<String> {
        val saved = connection ?: return emptyList()
        if (!LocalNetworkAccess.granted(appContext)) return emptyList()
        return withContext(Dispatchers.IO) {
            EndpointFailover.candidates(saved, null).filter { url ->
                HubAddressValidator.isLocalAddress(url) && homeNetwork.candidate(url)?.let { saved.approvesHomeNetwork(url, it.fingerprint) } == true
            }
        }
    }

    /** The first of [addresses] whose Hub proves that it knows this phone's secret. The secret itself isn't sent. */
    suspend fun provenHub(addresses: List<String>): String? {
        val secret = connection?.secret ?: return null
        return withContext(Dispatchers.IO) {
            HubApiClient().use { client -> addresses.firstOrNull { client.hubKnowsSecret(it, secret, timeoutMs = 1_500) } }
        }
    }

    /**
     * Tries the saved Hub at [rawAddress], which the person picked or which proved itself, and saves it there once it
     * accepted the secret. It stays the same saved Hub, with its name, readings and widget settings. The approval of
     * the home network moves along, because only the address on that same network changed.
     */
    suspend fun useMovedHub(rawAddress: String): HubMoveProblem? {
        fun again(message: String) = HubMoveProblem(message, retry = true)
        val saved = connection ?: return again(savedHubsReadMessage())
        val profile = savedProfiles.active ?: return again(savedHubsReadMessage())
        val old = approvedHomeAddresses().firstOrNull() ?: return again(HubNetworkChanged().presentation)
        val address = when (val result = HubAddressValidator.validate(rawAddress, saved.secret, true)) {
            is HubAddressValidation.Allowed -> result.connection.baseUrl.takeIf(HubAddressValidator::isLocalAddress) ?: return again(HubNetworkChanged().presentation)
            is HubAddressValidation.Rejected -> return again(result.reason)
        }
        val moved = if (old == saved.baseUrl) saved.copy(baseUrl = address, fallbackUrl = saved.fallbackUrl?.takeIf { it != address })
            else saved.copy(fallbackUrl = address.takeIf { it != saved.baseUrl })
        val approvals = saved.approvedHomeNetworks - old + (address to saved.approvedHomeNetworks.getValue(old))
        val problem = confirmAndVerify(moved.copy(approvedHomeNetworks = approvals), testAddress = address, updateProfile = profile) { false }
        return when (problem) {
            null -> null
            appText(R.string.ui_r2_secret_rejected, "The Hub rejected the secret. Check the connection settings.") ->
                HubMoveProblem(appText(R.string.hub_moved_refused, "That Hub didn't accept your secret."), retry = false)
            else -> again(problem)
        }
    }

    suspend fun confirmSavedHomeNetworks(confirmHomeNetworks: suspend (List<String>) -> Boolean): String? {
        val saved = connection ?: return savedHubsReadMessage()
        return confirmAndVerify(saved, confirmHomeNetworks = confirmHomeNetworks, confirmExisting = true)
    }

    private suspend fun confirmAndVerify(
        candidate: HubConnection,
        testAddress: String? = null,
        addedName: String? = null,
        confirmExisting: Boolean = false,
        updateProfile: SavedHubProfile? = null,
        confirmHomeNetworks: suspend (List<String>) -> Boolean,
    ): String? {
        if (savedHubsUnreadable) return savedHubsReadMessage()
        val before = savedProfiles
        val addresses = (testAddress?.let(::listOf) ?: EndpointFailover.candidates(candidate, null))
            .filter(HubAddressValidator::isLocalAddress)
        val confirmed = withContext(Dispatchers.IO) {
            if (!LocalNetworkAccess.granted(appContext)) emptyMap() else addresses.mapNotNull { url ->
                homeNetwork.candidate(url)?.takeIf {
                    confirmExisting || !candidate.approvesHomeNetwork(url, it.fingerprint)
                }?.let { url to it }
            }.toMap()
        }
        if (confirmed.isEmpty() && confirmExisting) {
            return if (!LocalNetworkAccess.granted(appContext)) LocalNetworkAccess.deniedMessage
                else appText(R.string.home_network_unavailable, "Connect to your home network and try again.")
        }
        if (confirmed.isNotEmpty()) {
            if (!confirmHomeNetworks(confirmed.keys.toList())) {
                return appText(R.string.home_network_not_confirmed, "Home network approval was cancelled.")
            }
            val sameNetwork = withContext(Dispatchers.IO) {
                confirmed.all { (url, lan) -> homeNetwork.candidate(url) == lan }
            }
            if (!sameNetwork) return HubNetworkChanged().presentation
        }
        if (before != savedProfiles) return HubNetworkChanged().presentation
        val updated = candidate.copy(approvedHomeNetworks = candidate.approvedHomeNetworks + confirmed.mapValues { it.value.fingerprint })
        return verifyAndSave(updated, testAddress ?: confirmed.keys.firstOrNull().takeIf { confirmExisting },
            addedName, confirmed, updateProfile)
    }

    private suspend fun verifyAndSave(
        candidate: HubConnection,
        testAddress: String?,
        addedName: String?,
        confirmed: Map<String, HomeLan>,
        updateProfile: SavedHubProfile? = null,
    ): String? = coroutineScope {
        if (savedHubsUnreadable) return@coroutineScope savedHubsReadMessage()
        stopForegroundWork(HubTimingReason.VERIFY)
        val token = generation
        val api = HubApiClient(timing, timing.nextRun(),
            homeNetworkForRequest = { route -> requireHomeNetwork(route, confirmed[route.baseUrl]) }) { route ->
            if (generation != token) throw CancellationException("Connection check cancelled")
            requireRouteAllowed(route)
        }.also { activeApi = it }
        val closeOnCancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally { api.close() }
        }
        try {
            val (url, wire) = withContext(Dispatchers.IO) {
                val routes = testAddress?.let(::listOf) ?: permittedRoutes(candidate, null)
                EndpointFailover.run(routes) { api.loadSnapshot(candidate.copy(baseUrl = it)) }
            }
            coroutineContext.ensureActive()
            if (generation != token) return@coroutineScope appText(R.string.ui_r2_connection_check_cancelled, "Connection check cancelled. Try again.")
            val snapshot = withContext(Dispatchers.IO) { parse(wire) }
            if (generation != token) return@coroutineScope appText(R.string.ui_r2_connection_check_cancelled, "Connection check cancelled. Try again.")
            val previousConnection = connection
            val changedHub = previousConnection?.let { it.baseUrl != candidate.baseUrl || it.secret != candidate.secret } != false
            val retainedWidgetSettings = if (addedName == null && updateProfile == null && previousConnection != null &&
                previousConnection.secret != candidate.secret && previousConnection.copy(secret = candidate.secret, approvedHomeNetworks = candidate.approvedHomeNetworks) == candidate) {
                widgetRefresh.settings
            } else null
            val saved = try {
                if (updateProfile != null) connectionStore.updateVerifiedProfile(updateProfile.id, candidate, savedProfiles)
                else connectionStore.save(candidate, resetAliases = changedHub, addedName = addedName,
                    newCacheIdentity = changedHub, expectedProfiles = savedProfiles)
            } catch (error: UnreadableSavedHubs) {
                throw error
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error is SavedHubProfilesChanged) retrySavedHubs()
                return@coroutineScope appText(R.string.hub_profile_error, "Could not update saved Hubs. Try again.")
            }
            val credentialChanged = updateProfile != null && updateProfile.connection.secret != candidate.secret
            if (saved.activeId != savedProfiles.activeId || credentialChanged) {
                // Selecting another saved Hub leaves the current one and its data in place.
                val replaced = updateProfile == null && addedName == null && savedProfiles.activeId != null
                adoptProfile(saved, deletePreviousCache = replaced, hydrate = false, retainedWidgetSettings = retainedWidgetSettings)
            } else {
                savedProfiles = saved
                connection = candidate
            }
            activeUrl = url
            applySuccess(wire, snapshot)
            null
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: HubApiException) { error.presentation }
        catch (error: UnreadableSavedHubs) { markSavedHubsUnreadable(error); savedHubsReadMessage() }
        catch (error: Exception) { hubTlsMessage(error) ?: appText(R.string.ui_r2_hub_not_verified, "The Hub could not be verified. Check the address and try again.") }
        finally {
            closeOnCancellation.cancel()
            api.close()
            if (activeApi === api) activeApi = null
        }
    }

    /** Revoking internet consent takes effect without a request or re-entering the secret. */
    fun disablePublicHttps() {
        val saved = connection?.takeIf { it.allowPublicHttps } ?: return
        val privateOnly = saved.copy(allowPublicHttps = false)
        savedProfiles = connectionStore.save(privateOnly, resetAliases = false, expectedProfiles = savedProfiles)
        stopForegroundWork()
        connection = privateOnly
        _state.update { it.copy(allowPublicHttps = false, message = io.github.theminionooo.tokenmonitor.ui.appText(io.github.theminionooo.tokenmonitor.R.string.ui_internet_access_off,
            "Internet Hub access is off. Use Tailscale or update the connection settings.")) }
        reconcileWork()
    }

    fun switchHubProfile(id: String): Boolean {
        if (id == savedProfiles.activeId) return true
        val selected = connectionStore.activate(id) ?: return false
        stopForegroundWork()
        adoptProfile(selected, hydrate = true)
        reconcileWork()
        return true
    }

    fun renameHubProfile(id: String, name: String) {
        savedProfiles = connectionStore.rename(id, name)
        _state.update { it.copy(profiles = savedProfiles.summaries()) }
    }

    fun removeHubProfile(id: String) {
        if (id == savedProfiles.activeId) {
            disconnect()
            return
        }
        if (savedProfiles.entries.none { it.id == id }) return
        savedProfiles = connectionStore.remove(id)
        quotaNotifications.forgetProfile(id)
        WidgetRefreshPreferences(appContext, id).clear()
        val removedCache = SnapshotCache(appContext, id)
        diskQueue.enqueue { removedCache.clear() }
        _state.update { it.copy(profiles = savedProfiles.summaries()) }
    }

    fun disconnect() {
        val id = savedProfiles.activeId ?: return
        val remaining = connectionStore.remove(id)
        stopForegroundWork(HubTimingReason.DISCONNECT)
        adoptProfile(remaining, deletePreviousCache = true, hydrate = false)
        reconcileWork()
    }

    fun retrySavedHubs(): Boolean {
        val readable = try { connectionStore.checkedProfiles() } catch (error: UnreadableSavedHubs) {
            markSavedHubsUnreadable(error)
            return false
        }
        restoreSavedHubs(readable)
        return true
    }

    suspend fun resetUnreadableSavedHubs() {
        if (savedHubsFailure?.canReset != true) return
        val result = CompletableDeferred<Result<SavedHubProfiles?>>()
        // Clear after any queued write for the old pairing. Recovery rechecks the registry before touching local data.
        diskQueue.enqueue {
            result.complete(runCatching {
                connectionStore.resetUnreadableProfiles {
                    SnapshotCache.clearSavedHubs(appContext)
                    WidgetRefreshPreferences.clearSavedHubs(appContext)
                    quotaNotifications.forgetSavedHubs()
                }
            })
        }
        // Confirmation applies even if the screen closes while the queued reset runs.
        withContext(NonCancellable) {
            val readable = try { result.await().getOrThrow() } catch (error: UnreadableSavedHubs) {
                if (scope.isActive) markSavedHubsUnreadable(error)
                throw error
            }
            if (readable == null) quotaNotifications.resetForHubChange()
            if (scope.isActive) restoreSavedHubs(readable ?: SavedHubProfiles())
            else if (readable == null) {
                WidgetRefreshScheduler.reconcileAsync(appContext)
                withContext(Dispatchers.IO) { WidgetUpdateCoordinator.refresh(appContext) }
            }
        }
    }

    private fun savedHubsReadMessage() =
        appText(R.string.hub_profiles_unreadable, "Android couldn't read your saved Hubs.")

    private fun markSavedHubsUnreadable(error: UnreadableSavedHubs) {
        val alreadyUnreadable = savedHubsUnreadable
        savedHubsFailure = error
        _state.update { it.copy(hasConnection = false, savedHubsUnreadable = true, savedHubsResetAvailable = error.canReset) }
        if (alreadyUnreadable) return
        network.stop()
        stopForegroundWork(HubTimingReason.DISCONNECT)
        WidgetLiveService.stop(appContext)
        WidgetRefreshScheduler.reconcileAsync(appContext)
    }

    private fun restoreSavedHubs(readable: SavedHubProfiles) {
        savedHubsFailure = null
        if (readable != savedProfiles) adoptProfile(readable, hydrate = true)
        else {
            _state.update { it.copy(hasConnection = connection != null, savedHubsUnreadable = false, savedHubsResetAvailable = false) }
            WidgetRefreshScheduler.reconcileAsync(appContext)
            diskQueue.enqueue { WidgetUpdateCoordinator.refresh(appContext) }
        }
        reconcileWork()
    }

    private fun adoptProfile(
        next: SavedHubProfiles,
        deletePreviousCache: Boolean = false,
        hydrate: Boolean,
        retainedWidgetSettings: WidgetRefreshSettings? = null,
    ) {
        val previousCache = cache
        val previousWidgetRefresh = widgetRefresh
        val previousProfileId = savedProfiles.activeId
        cacheLoadJob?.cancel()
        aliasLoadJob?.cancel()
        savedProfiles = next
        connection = next.active?.connection
        activeUrl = connection?.baseUrl
        cache = SnapshotCache(appContext, next.activeId ?: LEGACY_HUB_PROFILE)
        widgetRefresh = WidgetRefreshPreferences(appContext, next.activeId ?: LEGACY_HUB_PROFILE)
        retainedWidgetSettings?.let(widgetRefresh::save)
        lastWireSnapshot = null
        pendingCacheWrite = null
        lastCacheWriteAt = 0L
        lastSubscriptionAttemptAt = 0L
        attemptedSubscriptionVersion = ""
        decodedBodies.clear()
        aliasRecord = null
        aliasReads.reset()
        limitPresentationReads.reset()
        quotaNotifications.resetForHubChange()
        if (deletePreviousCache) previousProfileId?.let(quotaNotifications::forgetProfile)
        if (deletePreviousCache) previousWidgetRefresh.clear()
        widgetActive = false
        widgetDeadline = null
        _state.value = initialState()
        WidgetLiveService.stop(appContext)
        WidgetRefreshScheduler.reconcileAsync(appContext)
        diskQueue.enqueue {
            if (deletePreviousCache) previousCache.clear()
            WidgetUpdateCoordinator.refresh(appContext)
        }
        cacheLoadJob = if (hydrate) hydrateCache() else null
        aliasLoadJob = if (hydrate) hydrateAliases() else null
    }

    fun close() {
        network.stop()
        stopForegroundWork(HubTimingReason.CLOSE)
        scope.cancel()
        diskQueue.closeWhenIdle()
    }

    private fun initialState(): HubRepositoryState = HubRepositoryState(
        hasConnection = connection != null && !savedHubsUnreadable,
        connectionUrl = connection?.baseUrl,
        fallbackUrl = connection?.fallbackUrl,
        activeUrl = activeUrl,
        allowLocalNetwork = connection?.allowLocalNetwork ?: false,
        allowPublicHttps = connection?.allowPublicHttps ?: false,
        localNetworkPermissionRequired = needsLocalPermission(),
        homeNetworkApprovalRequired = widgetRefresh.record.homeNetworkApprovalRequired,
        activeProfileId = savedProfiles.activeId,
        profiles = savedProfiles.summaries(),
        savedHubsUnreadable = savedHubsUnreadable,
        savedHubsResetAvailable = savedHubsFailure?.canReset == true,
    )

    private fun startForegroundWork(mode: HubWorkMode = desiredWorkMode, reason: HubTimingReason = HubTimingReason.MODE_CHANGE) {
        val saved = connection ?: return
        if (mode == HubWorkMode.Idle || mode != desiredWorkMode || foregroundJob?.isActive == true) return
        val token = generation
        val run = timing.nextRun()
        val api = HubApiClient(timing, run, homeNetworkForRequest = ::requireHomeNetwork) { route ->
            if (generation != token || desiredWorkMode != mode) throw CancellationException("Hub work ended")
            requireRouteAllowed(route)
        }.also { activeApi = it }
        activeWorkMode = mode
        activeTimingRun = run
        timing.mark(HubTimingStage.WORK_START, run, reason)
        foregroundJob = scope.launch {
            var attempt = 0
            var initialSnapshot = true
            try {
                while (desiredWorkMode == mode && generation == token) {
                    var connected = false
                    var streamHealth: StreamConnectionHealth? = null
                    try {
                        _state.update { it.copy(refreshing = true, secretRejected = false, homeNetworkApprovalRequired = false) }
                        val firstDashboardAttempt = mode == HubWorkMode.DashboardStreaming && initialSnapshot
                        initialSnapshot = false
                        val (url, wire) = withContext(Dispatchers.IO) {
                            timing.measureSuspending(HubTimingStage.SNAPSHOT, run = run) {
                                val routes = timing.measure(HubTimingStage.CANDIDATES, run = run) { availableRoutes(saved, activeUrl) }
                                EndpointFailover.run(routes.urls) {
                                    timing.mark(HubTimingStage.ROUTE_SELECTED, run, route = { HubTimingRoute.fromUrl(it) }, attempt = attempt)
                                    val budget = HubStartupTimeouts.healthBudget(it, routes.urls, routes.networks,
                                        firstDashboardAttempt = firstDashboardAttempt)
                                    timing.healthBudget(run, attempt, it, routes.urls, routes.networks, firstDashboardAttempt, budget)
                                    api.loadSnapshot(saved.copy(baseUrl = it), budget)
                                }
                            }
                        }
                        ensureActive()
                        if (generation != token) break
                        val snapshot = withContext(Dispatchers.IO) { timing.measure(HubTimingStage.DECODE, run = run) { parse(wire) } }
                        if (generation != token) break
                        activeUrl = url
                        timing.measure(HubTimingStage.PUBLISH, run = run) { applySuccess(wire, snapshot, evaluateQuotaAlerts = true) }
                        if (mode == HubWorkMode.DashboardStreaming) {
                            refreshModelAliases(saved, api, token)
                            refreshLimitAccountPresentation(saved, api, token)
                        }
                        connected = true
                        when (mode) {
                            HubWorkMode.DashboardStreaming -> try {
                                withContext(Dispatchers.IO) {
                                    api.streamStats(saved.copy(baseUrl = url),
                                        onOpen = { withContext(Dispatchers.Main.immediate) {
                                            streamHealth = StreamConnectionHealth(SystemClock.elapsedRealtime())
                                            if (generation == token) _state.update { it.copy(streamActive = true, widgetLiveActive = false) }
                                        } },
                                        onEvent = { event -> withContext(Dispatchers.Main.immediate) {
                                            if (generation == token) {
                                                streamHealth?.observe(event.sourceType)
                                                val ready = streamUpdates.offer(event, SystemClock.elapsedRealtime())
                                                applyStreamEvents(ready, token)
                                                scheduleStreamFlush(saved, api, token)
                                                refreshSubscriptions(saved, api, token)
                                                refreshModelAliases(saved, api, token)
                                                refreshLimitAccountPresentation(saved, api, token)
                                            }
                                        } },
                                    )
                                }
                            } finally {
                                if (streamHealth?.healthy(SystemClock.elapsedRealtime()) == true) attempt = 0
                                // A reconnect starts with a complete snapshot. Older streams can finish closing
                                // after a Hub switch, when the flush already belongs to the new stream.
                                if (generation == token) cancelStreamFlush()
                            }
                            HubWorkMode.WidgetPolling -> {
                                _state.update { it.copy(streamActive = false, widgetLiveActive = true) }
                                while (desiredWorkMode == mode && generation == token) {
                                    delay(WIDGET_POLL_INTERVAL_MS)
                                    if (generation != token || desiredWorkMode != mode) break
                                    val raw = withContext(Dispatchers.IO) {
                                        api.getStats(saved.copy(baseUrl = url))
                                    }
                                    ensureActive()
                                    if (generation != token || desiredWorkMode != mode) break
                                    if (applyStatsUpdate(raw, token)) attempt = 0
                                    refreshSubscriptions(saved, api, token)
                                }
                            }
                            HubWorkMode.Idle -> Unit
                        }
                        if (generation == token) {
                            _state.update { it.copy(streamActive = false, widgetLiveActive = false) }
                            scheduleReconnectNotice(token)
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (error: Exception) {
                        if (generation != token) break
                        if (error is HomeNetworkApprovalRequired) {
                            clearReconnectNotice()
                            if (mode == HubWorkMode.WidgetPolling) widgetBackgroundFailure(false, approvalRequired = true)
                            _state.update { it.copy(refreshing = false, streamActive = false, widgetLiveActive = false,
                                homeNetworkApprovalRequired = true, message = appText(R.string.home_network_approval_settings, "Confirm this home network in Settings.")) }
                            break
                        }
                        timing.failure(error, run, attempt)
                        val rejected = error is HubApiException && error.statusCode == 401
                        if (rejected) {
                            widgetRefresh.failure(System.currentTimeMillis(), true)
                            WidgetRefreshScheduler.reconcileAsync(appContext)
                        }
                        _state.update { it.copy(refreshing = false, streamActive = false, widgetLiveActive = false, secretRejected = rejected,
                            hubLost = !rejected && !connected && attempt > 0) }
                        if (rejected) {
                            clearReconnectNotice()
                            _state.update { it.copy(message = error.presentation) }
                            break
                        }
                        // Without a saved snapshot the generic notice cannot be true, so a temporary HTTP error is named too.
                        scheduleReconnectNotice(token, (error as? HubNetworkChanged)?.presentation ?: reconnectNoticeCause(error)
                            ?: (error as? HubApiException)?.presentation?.takeIf { _state.value.snapshot == null })
                        // A dropped stream on a route that just answered is retried there first; only a failed
                        // connection moves the other saved address to the front.
                        if (!connected) activeUrl = EndpointFailover.candidates(saved, activeUrl).getOrNull(1) ?: activeUrl
                    }
                    val retryAttempt = attempt++
                    val wait = backoff.delayForAttempt(retryAttempt)
                    timing.mark(HubTimingStage.RETRY_SCHEDULED, run, attempt = retryAttempt, plannedMs = wait)
                    timing.measureSuspending(HubTimingStage.RETRY_WAIT, run, retryAttempt, wait) { delay(wait) }
                }
            } finally {
                api.close()
                timing.mark(HubTimingStage.WORK_END, run,
                    outcome = if (coroutineContext[Job]?.isCancelled == true) HubTimingOutcome.CANCELLED else HubTimingOutcome.OK)
                if (generation == token) {
                    activeWorkMode = HubWorkMode.Idle
                    activeTimingRun = 0
                    _state.update { it.copy(refreshing = false, streamActive = false, widgetLiveActive = false) }
                }
            }
        }
    }

    private fun stopForegroundWork(reason: HubTimingReason = HubTimingReason.MODE_CHANGE) {
        if (activeApi != null || foregroundJob != null) timing.mark(HubTimingStage.WORK_STOP, activeTimingRun, reason)
        cancelWidgetBackgroundRefresh()
        generation++
        clearReconnectNotice()
        activeApi?.close()
        activeApi = null
        foregroundJob?.cancel()
        foregroundJob = null
        activeWorkMode = HubWorkMode.Idle
        activeTimingRun = 0
        subscriptionJob?.cancel()
        subscriptionJob = null
        // A read cancelled with its run never answered, so the next visible run may ask again.
        if (aliasJob?.isActive == true) aliasReads.reset()
        aliasJob?.cancel()
        aliasJob = null
        if (limitPresentationJob?.isActive == true) limitPresentationReads.reset()
        limitPresentationJob?.cancel()
        limitPresentationJob = null
        cancelStreamFlush()
        _state.update { it.copy(refreshing = false, streamActive = false, widgetLiveActive = false, hubLost = false) }
        pendingCacheWrite?.let { persist(it, force = true) }
    }

    private fun persist(wire: WireHubSnapshot, force: Boolean) {
        val now = System.currentTimeMillis()
        if (force || now - lastCacheWriteAt >= 60_000L) {
            pendingCacheWrite = null
            lastCacheWriteAt = now
            val selectedCache = cache
            diskQueue.enqueue {
                saveCache(selectedCache, wire)
                WidgetUpdateCoordinator.refreshSaved(appContext)
            }
        } else pendingCacheWrite = wire
    }

    private fun parse(wire: WireHubSnapshot, cached: Boolean = false): HubSnapshot = HubProtocolParser.decodeSnapshot(
        wire.health, wire.resolvedStats, wire.devices, wire.history, wire.subscriptions, wire.capturedAt, cached,
    ).also { if (!it.health.ok || it.health.role != "hub") throw HubApiException(200, appText(R.string.ui_r2_not_a_hub, "The address is not a Token Monitor Hub.")) }

    private fun needsLocalPermission(): Boolean = connection?.let {
        LocalNetworkAccess.needed(it) && !LocalNetworkAccess.granted(appContext)
    } ?: false

    /** Runs before every request, including the unauthenticated identity check, on an IO thread. */
    private fun requireRouteAllowed(route: HubConnection) {
        if (!HubAddressValidator.isLocalAddress(route.baseUrl)) {
            HubRouteGuard.require(route.baseUrl, PhoneNetworks.read(appContext), route.allowPublicHttps)
        } else if (!LocalNetworkAccess.granted(appContext)) {
            throw HubApiException(0, LocalNetworkAccess.deniedMessage)
        }
    }

    private fun requireHomeNetwork(route: HubConnection): android.net.Network = requireHomeNetwork(route, null)

    private fun requireHomeNetwork(route: HubConnection, confirmed: HomeLan?): android.net.Network {
        val selected = homeNetwork.requireNetwork(route, confirmed)
        // Private names are checked using the same Android network that opens the socket.
        HubRouteGuard.require(route.baseUrl, PhoneNetworks(lan = true, tailscaleVpn = false), route.allowPublicHttps) {
            selected.getAllByName(it).toList()
        }
        return selected
    }

    private data class AvailableRoutes(val urls: List<String>, val networks: PhoneNetworks)

    private fun permittedRoutes(saved: HubConnection, preferred: String?): List<String> = availableRoutes(saved, preferred).urls

    private fun availableRoutes(saved: HubConnection, preferred: String?): AvailableRoutes {
        val allowed = LocalNetworkAccess.allowedRoutes(saved, preferred, LocalNetworkAccess.granted(appContext)).ifEmpty {
            throw HubApiException(0, LocalNetworkAccess.deniedMessage)
        }
        val networks = PhoneNetworks.read(appContext)
        val urls = allowed.filter { HubRouteGuard.usable(it, networks) }.ifEmpty {
            throw HubApiException(0, HubRouteGuard.unavailableMessage(allowed, networks))
        }
        return AvailableRoutes(urls, networks)
    }

    private fun applySuccess(wire: WireHubSnapshot, snapshot: HubSnapshot, evaluateQuotaAlerts: Boolean = false) {
        clearReconnectNotice()
        widgetRefresh.success(wire.capturedAt)
        WidgetRefreshScheduler.reconcileAsync(appContext)
        lastWireSnapshot = wire
        persist(wire, true)
        _state.value = initialState().copy(
            snapshot = snapshot,
            modelAliases = aliasRecord?.takeIf { it.revision == snapshot.stats.modelAliasRevision },
            limitAccountPresentation = _state.value.limitAccountPresentation
                ?.takeIf { it.revision == snapshot.stats.limitAccountPresentationRevision },
        )
        if (evaluateQuotaAlerts) observeQuotaAlerts(snapshot)
    }

    private fun observeQuotaAlerts(snapshot: HubSnapshot) {
        savedProfiles.activeId?.let { quotaNotifications.observe(it, snapshot.stats.limits) }
    }

    /** The held update and a newly arrived one never decode at the same time. */
    private suspend fun applyStreamEvents(events: List<HubStreamEvent>, token: Long): Boolean = streamApplyLock.withLock {
        var applied = false
        events.forEach { event ->
            if (applyStatsUpdate(event.data, token, event.type, event.completeStats)) applied = true
        }
        applied
    }

    private fun scheduleStreamFlush(saved: HubConnection, api: HubApiClient, token: Long) {
        if (streamFlushJob?.isActive == true) return
        val wait = streamUpdates.flushDelay(SystemClock.elapsedRealtime()) ?: return
        streamFlushJob = scope.launch {
            delay(wait)
            if (generation != token) return@launch
            try {
                applyStreamEvents(streamUpdates.drain(SystemClock.elapsedRealtime()), token)
                refreshSubscriptions(saved, api, token)
                refreshModelAliases(saved, api, token)
                refreshLimitAccountPresentation(saved, api, token)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The foreground loop establishes a new baseline after this connection closes.
                if (generation == token && activeApi === api) {
                    streamUpdates.clear()
                    api.closeLiveStream()
                }
                return@launch
            } finally {
                if (streamFlushJob === coroutineContext[Job]) streamFlushJob = null
            }
            // An update may have arrived while this one was decoding.
            if (generation == token && activeApi === api) scheduleStreamFlush(saved, api, token)
        }
    }

    private fun cancelStreamFlush() {
        streamFlushJob?.cancel()
        streamFlushJob = null
        streamUpdates.clear()
    }

    private suspend fun applyStatsUpdate(
        raw: String,
        token: Long,
        streamEventType: String? = null,
        completeStats: JsonObject? = null,
    ): Boolean {
        val previous = _state.value.snapshot ?: return false
        val wire = lastWireSnapshot ?: return false
        val parsed = withContext(Dispatchers.IO) {
            // Keep the wire text for the cache and let stream encoding failures reach reconnect.
            val statsText = completeStats?.let(::encodeStreamStats) ?: raw
            if (streamEventType != null && streamEventType !in setOf("message", "snapshot", "stats", "freshness")) {
                return@withContext null
            }
            runCatching {
                val capturedAt = System.currentTimeMillis()
                if (streamEventType == "freshness") {
                    val patch = HubStreamProtocol.decodeFreshness(statsText)
                    val reduced = HubStreamProtocol.applyFreshness(previous, patch, capturedAt)
                    if (reduced != null) {
                        val accumulated = HubStreamProtocol.mergeFreshness(wire.freshness ?: JsonObject(emptyMap()), patch)
                        return@runCatching wire.copy(capturedAt = capturedAt, freshness = accumulated) to reduced
                    }
                }
                val stats = if (streamEventType == "freshness") HubStreamProtocol.mergeFreshness(wire.resolvedStats, statsText) else statsText
                val updatedWire = wire.copy(stats = stats, capturedAt = capturedAt, freshness = null)
                updatedWire to decodeStatsUpdate(
                    updatedWire, previous.stats.devices, decodedBodies, previous,
                    decodedStats = completeStats?.let(HubProtocolParser::decodeStats),
                )
            }.getOrNull()
        } ?: return false
        if (generation != token) return false
        // A subscription request may complete while this event is being parsed.
        val updatedWire = parsed.first.copy(subscriptions = lastWireSnapshot?.subscriptions)
        val next = parsed.second.copy(subscriptions = _state.value.snapshot?.subscriptions ?: parsed.second.subscriptions)
        lastWireSnapshot = updatedWire
        clearReconnectNotice()
        _state.update { it.copy(snapshot = next, message = null,
            modelAliases = aliasRecord?.takeIf { record -> record.revision == next.stats.modelAliasRevision }) }
        persist(updatedWire, false)
        if (streamEventType != "freshness") observeQuotaAlerts(next)
        return true
    }

    suspend fun readFixedRanges(publications: List<FixedRangePublication>): Map<FixedRangePublication, List<FixedRangeTotals>> =
        fixedRangeReadLock.withLock {
            val saved = connection ?: return@withLock emptyMap()
            val api = activeApi ?: return@withLock emptyMap()
            val route = saved.copy(baseUrl = activeUrl ?: return@withLock emptyMap())
            val token = generation
            if (!_state.value.streamActive || desiredWorkMode != HubWorkMode.DashboardStreaming ||
                _state.value.snapshot?.stats?.fixedRangePublications()?.containsAll(publications) != true) return@withLock emptyMap()
            val ranges = withContext(Dispatchers.IO) {
                buildMap {
                    for (publication in publications) {
                        ensureActive()
                        try {
                            val raw = api.getFixedRangeIndex(route, publication.deviceId) ?: continue
                            val verified = HubProtocolParser.decodeFixedRangeIndex(raw, publication)
                            if (verified.isNotEmpty()) put(publication, verified)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // History still supplies this range if the optional index is unavailable.
                        }
                    }
                }
            }
            // Each index matched its own revision and observation, so an upload during the read leaves it valid.
            if (token == generation && _state.value.streamActive && activeUrl == route.baseUrl) ranges else emptyMap()
        }

    /** All-time projects by device. A device whose pages changed or failed midway is left out. */
    suspend fun readAllTimeProjects(publications: List<ProjectPublication>): Map<String, List<ProjectUsage>> =
        fixedRangeReadLock.withLock {
            val saved = connection ?: return@withLock emptyMap()
            val api = activeApi ?: return@withLock emptyMap()
            val route = saved.copy(baseUrl = activeUrl ?: return@withLock emptyMap())
            val token = generation
            if (!_state.value.streamActive || desiredWorkMode != HubWorkMode.DashboardStreaming) return@withLock emptyMap()
            val projects = withContext(Dispatchers.IO) {
                buildMap {
                    for ((deviceId, revision) in publications) try {
                        val count = api.getProjectPageIndex(route, deviceId)?.let { HubProtocolParser.decodeProjectPageCount(it, revision) } ?: continue
                        val rows = mutableListOf<ProjectUsage>()
                        for (page in 0 until count) {
                            ensureActive()
                            rows += HubProtocolParser.decodeProjectPage(api.getProjectPage(route, deviceId, revision, page) ?: error("Project page missing"))
                        }
                        put(deviceId, rows)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The Hub's shorter list and its notice stay.
                    }
                }
            }
            if (token == generation && _state.value.streamActive && activeUrl == route.baseUrl) projects else emptyMap()
        }

    /** Desktop v0.117.0. The Hub keeps only the latest readings, so nothing here is stored. */
    suspend fun readSystem(): SystemAnswer {
        val saved = connection ?: return SystemAnswer.Unreachable
        val api = activeApi ?: return SystemAnswer.Unreachable
        val route = saved.copy(baseUrl = activeUrl ?: return SystemAnswer.Unreachable)
        val token = generation
        if (!_state.value.streamActive) return SystemAnswer.Unreachable
        return withContext(Dispatchers.IO) {
            try {
                val raw = api.getSystemReadings(route)
                if (token != generation) SystemAnswer.Unreachable
                else SystemAnswer.Readings(HubProtocolParser.decodeSystemReadings(raw, System.currentTimeMillis()))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: HubApiException) {
                when (error.statusCode) { 404 -> SystemAnswer.Unsupported; 403 -> SystemAnswer.NeedsSecret; else -> SystemAnswer.Unreachable }
            } catch (_: Exception) {
                SystemAnswer.Unreachable
            }
        }
    }

    private fun refreshSubscriptions(saved: HubConnection, api: HubApiClient, token: Long) {
        val snapshot = _state.value.snapshot ?: return
        val version = snapshot.stats.subscriptionsUpdatedAt
        if (version.isBlank() || version == snapshot.subscriptions.updatedAt || subscriptionJob?.isActive == true) return
        val now = System.currentTimeMillis()
        if (version == attemptedSubscriptionVersion && now - lastSubscriptionAttemptAt < 60_000L) return
        attemptedSubscriptionVersion = version
        lastSubscriptionAttemptAt = now
        val route = activeUrl ?: saved.baseUrl
        subscriptionJob = scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) { api.getSubscriptions(saved.copy(baseUrl = route)) }
                ensureActive()
                if (generation != token) return@launch
                val current = _state.value.snapshot ?: return@launch
                val subscriptions = HubProtocolParser.decodeSubscriptions(raw)
                _state.update { it.copy(snapshot = current.copy(subscriptions = subscriptions)) }
                lastWireSnapshot?.copy(subscriptions = raw)?.let { lastWireSnapshot = it; persist(it, true) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Keep the last good list; retry the same version after a minute. */ }
        }
    }

    /**
     * Every failure joins the current outage. After the three-second delay the notice names the latest cause
     * that retrying alone cannot fix, or stays generic. Transient retries never replace a known cause, so the
     * text changes only when a different lasting cause is reported.
     */
    private fun scheduleReconnectNotice(token: Long, cause: String? = null) {
        reconnectDelay.failed(SystemClock.elapsedRealtime())
        if (cause != null) reconnectCause = cause
        if (reconnectNoticeShown) {
            val notice = reconnectNotice()
            if (_state.value.message != notice) _state.update { it.copy(message = notice) }
            return
        }
        if (_state.value.message != null || reconnectNoticeJob?.isActive == true) return
        reconnectNoticeJob = scope.launch {
            delay(reconnectDelay.remainingMillis(SystemClock.elapsedRealtime()) ?: return@launch)
            if (generation == token) {
                reconnectNoticeShown = true
                _state.update { it.copy(message = reconnectNotice()) }
            }
        }
    }

    private fun reconnectNotice(): String = reconnectCause ?: io.github.theminionooo.tokenmonitor.ui.hubReconnectingNotice()

    private fun clearReconnectNotice() {
        reconnectNoticeJob?.cancel()
        reconnectNoticeJob = null
        reconnectCause = null
        reconnectNoticeShown = false
        reconnectDelay.recovered()
    }

    private fun refreshLimitAccountPresentation(saved: HubConnection, api: HubApiClient, token: Long) {
        if (desiredWorkMode != HubWorkMode.DashboardStreaming || generation != token) return
        val revision = _state.value.snapshot?.stats?.limitAccountPresentationRevision
        if (revision == null || revision == 0L) {
            limitPresentationReads.reset()
            if (_state.value.limitAccountPresentation != null) {
                _state.update { it.copy(limitAccountPresentation = null) }
            }
            return
        }
        if (limitPresentationJob?.isActive == true ||
            _state.value.limitAccountPresentation?.revision == revision ||
            !limitPresentationReads.shouldRead(revision, SystemClock.elapsedRealtime())) return
        limitPresentationReads.started(revision)
        val route = activeUrl ?: saved.baseUrl
        limitPresentationJob = scope.launch {
            try {
                val presentation = withContext(Dispatchers.IO) {
                    api.getLimitAccountPresentation(saved.copy(baseUrl = route))?.let(::decodeLimitAccountPresentation)
                }
                ensureActive()
                if (generation != token || desiredWorkMode != HubWorkMode.DashboardStreaming) return@launch
                if (presentation != null && presentation.revision == revision &&
                    _state.value.snapshot?.stats?.limitAccountPresentationRevision == revision) {
                    _state.update { it.copy(limitAccountPresentation = presentation) }
                } else if (presentation != null && presentation.revision != revision) {
                    limitPresentationReads.failed(SystemClock.elapsedRealtime())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation != token) return@launch
                if (error is HubApiException && error.statusCode == 401) {
                    rejectSettingsSecret(error)
                } else if (error !is HubApiException || error.statusCode >= 500) {
                    limitPresentationReads.failed(SystemClock.elapsedRealtime())
                }
            } finally {
                if (generation == token) {
                    limitPresentationJob = null
                    refreshLimitAccountPresentation(saved, api, token)
                }
            }
        }
    }

    private fun rejectSettingsSecret(error: HubApiException) {
        stopForegroundWork()
        widgetRefresh.failure(System.currentTimeMillis(), true)
        WidgetRefreshScheduler.reconcileAsync(appContext)
        _state.update { it.copy(secretRejected = true, message = error.presentation) }
    }

    /** Optional dashboard metadata. Widget modes never enter this request path. */
    private fun refreshModelAliases(saved: HubConnection, api: HubApiClient, token: Long) {
        if (desiredWorkMode != HubWorkMode.DashboardStreaming || generation != token) return
        val revision = _state.value.snapshot?.stats?.modelAliasRevision
        if (revision == null || revision == 0L) {
            aliasReads.reset()
            if (aliasRecord != null) {
                aliasRecord = null
                connectionStore.saveModelAliases(null)
                _state.update { it.copy(modelAliases = null) }
            }
            return
        }
        if (aliasRecord?.revision == revision || aliasJob?.isActive == true ||
            !aliasReads.shouldRead(revision, SystemClock.elapsedRealtime())) return
        aliasReads.started(revision)
        val route = activeUrl ?: saved.baseUrl
        aliasJob = scope.launch {
            try {
                aliasLoadJob?.join()
                if (aliasRecord?.revision == revision) {
                    _state.update { it.copy(modelAliases = aliasRecord) }
                    return@launch
                }
                val result = withContext(Dispatchers.IO) {
                    val raw = api.getModelAliases(saved.copy(baseUrl = route)) ?: return@withContext null
                    decodeModelAliases(raw)?.let { raw to it }
                }
                ensureActive()
                if (generation != token || desiredWorkMode != HubWorkMode.DashboardStreaming) return@launch
                if (result != null && result.second.revision == revision &&
                    _state.value.snapshot?.stats?.modelAliasRevision == revision) {
                    aliasRecord = result.second
                    connectionStore.saveModelAliases(result.first)
                    _state.update { it.copy(modelAliases = result.second) }
                    diskQueue.enqueue { WidgetUpdateCoordinator.refreshSaved(appContext) }
                } else if (result != null && result.second.revision != revision) {
                    // The settings answered for another revision; ask again later rather than keep raw names.
                    aliasReads.failed(SystemClock.elapsedRealtime())
                }
                // A missing route or unsupported settings settle this revision with raw model names.
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (generation == token && error is HubApiException && error.statusCode == 401) {
                    rejectSettingsSecret(error)
                } else {
                    // Raw model names stay visible, and a later stats update may retry after the throttle.
                    aliasReads.failed(SystemClock.elapsedRealtime())
                }
            }
            finally {
                if (generation == token) {
                    aliasJob = null
                    refreshModelAliases(saved, api, token)
                }
            }
        }
    }

}
