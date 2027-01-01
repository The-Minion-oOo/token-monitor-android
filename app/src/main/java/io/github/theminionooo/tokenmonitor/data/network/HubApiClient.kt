package io.github.theminionooo.tokenmonitor.data.network

import android.net.Network
import java.util.concurrent.ConcurrentHashMap

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.ui.appText
import io.github.theminionooo.tokenmonitor.BuildConfig
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import io.github.theminionooo.tokenmonitor.data.protocol.HubStreamProtocol
import io.github.theminionooo.tokenmonitor.data.protocol.StatsStreamReceiver

internal data class WireHubSnapshot(
    val health: String,
    val stats: String,
    val devices: String?,
    val history: String?,
    val subscriptions: String?,
    val capturedAt: Long,
    val freshness: JsonObject? = null,
) {
    /** Materialized only for persistence or the compatibility decoder, always on an IO thread. */
    val resolvedStats: String by lazy {
        freshness?.let { HubStreamProtocol.mergeFreshness(stats, it) } ?: stats
    }
}

internal data class HubStreamEvent(
    val type: String,
    val data: String,
    val completeStats: JsonObject? = null,
    val sourceType: String = type,
)

internal open class HubApiException(
    val statusCode: Int,
    val presentation: String,
) : Exception(presentation)

/** A GET body over the phone's size cap; optional endpoints treat it like an omitted one. */
internal class HubResponseTooLargeException : HubApiException(200, appText(R.string.ui_r2_response_too_large, "The Hub response is too large for this phone dashboard."))

internal const val PHONE_LABEL_HEADER = "x-token-monitor-phone"

/** A deliberately small GET-only client for the Token Monitor Hub. */
internal class HubApiClient(
    private val timing: HubTimingRecorder = HubTimings.recorder,
    private val timingRun: Int = 0,
    private val homeNetworkForRequest: ((HubConnection) -> Network)? = null,
    /** Goes only where the secret goes. See [io.github.theminionooo.tokenmonitor.data.storage.SavedHubProfile]. */
    private val phoneLabel: String? = null,
    private val beforeRequest: (HubConnection) -> Unit = {},
) : Closeable {
    private val requests = mutableSetOf<HttpURLConnection>()
    private val verifiedHomeNetworks = ConcurrentHashMap<String, Network>()
    private var closed = false
    private val received = AtomicLong()
    private val liveStream = AtomicReference<SseSession?>()
    val receivedBytes: Long get() = received.get()

    override fun close() {
        val pending = synchronized(requests) {
            closed = true
            requests.toList().also { requests.clear() }
        }
        pending.forEach { it.disconnect() }
    }

    private fun track(http: HttpURLConnection) = synchronized(requests) {
        if (closed) {
            http.disconnect()
            throw CancellationException("Hub request cancelled")
        }
        requests.add(http)
    }

    private fun release(http: HttpURLConnection, group: RequestGroup? = null) {
        group?.remove(http)
        synchronized(requests) { requests.remove(http) }
        http.disconnect()
    }
    suspend fun loadSnapshot(connection: HubConnection, healthBudget: HubHealthConnectBudget = HubHealthConnectBudget.Normal): WireHubSnapshot {
        val health = verifyHealth(connection, healthBudget.timeoutMs)
        // Identity must be verified first. The four independent reads then share
        // a two-request budget and are all complete before publishing a snapshot.
        val bodies = coroutineScope {
            val permits = Semaphore(2)
            val group = RequestGroup()
            // Only the devices' history is used, so v0.115 Hubs can leave their sessions out. Older Hubs ignore the option.
            val paths = listOf("/api/stats", "/api/devices?sessions=0", "/api/history", "/api/subscriptions")
            try {
                paths.mapIndexed { index, path ->
                    async(Dispatchers.IO) {
                        permits.withPermit {
                            if (index == 0) get(connection, path, group = group)
                            else getOptional(connection, path, group)
                        }
                    }
                }.awaitAll()
            } finally {
                // Coroutine cancellation alone cannot interrupt a blocking socket.
                // Close this batch before coroutineScope waits for its children.
                group.close()
            }
        }
        return WireHubSnapshot(
            health = health,
            stats = requireNotNull(bodies[0]),
            devices = bodies[1],
            history = bodies[2],
            subscriptions = bodies[3],
            capturedAt = System.currentTimeMillis(),
        )
    }

    /** Widgets use aggregate limits and history, not device details or subscriptions. */
    fun loadWidgetSnapshot(connection: HubConnection, previous: WireHubSnapshot?): WireHubSnapshot {
        val health = verifyHealth(connection, HubHealthConnectBudget.Normal.timeoutMs)
        return WireHubSnapshot(health, get(connection, "/api/stats"), previous?.devices,
            getOptional(connection, "/api/history"), previous?.subscriptions, System.currentTimeMillis())
    }

    private fun verifyHealth(connection: HubConnection, timeoutMs: Int): String {
        verifiedHomeNetworks.remove(connection.baseUrl)
        var boundNetwork: Network? = null
        val health = get(connection, "/api/health", authenticated = false, connectTimeoutMs = timeoutMs,
            onNetwork = { boundNetwork = it })
        val identity = runCatching { HubProtocolParser.decodeHealth(health) }.getOrNull()
        if (identity?.ok != true || identity.role != "hub") {
            throw HubApiException(200, appText(R.string.ui_r2_not_a_hub, "The address is not a Token Monitor Hub."))
        }
        boundNetwork?.let { verifiedHomeNetworks[connection.baseUrl] = it }
        return health
    }

    fun getSubscriptions(connection: HubConnection): String = get(connection, "/api/subscriptions")
    fun getModelAliases(connection: HubConnection): String? = getOptional(connection, "/api/sync/settings/modelAliases")
    fun getLimitAccountPresentation(connection: HubConnection): String? =
        getOptional(connection, "/api/sync/settings/limitAccountPresentation")

    fun getFixedRangeIndex(connection: HubConnection, deviceId: String): String? =
        getOptional(connection, "/api/fixed-ranges?daily=1&deviceId=${java.net.URLEncoder.encode(deviceId, "UTF-8")}")

    fun getProjectPageIndex(connection: HubConnection, deviceId: String): String? =
        getOptional(connection, "/api/all-time-projects?deviceId=${java.net.URLEncoder.encode(deviceId, "UTF-8")}")

    fun getProjectPage(connection: HubConnection, deviceId: String, revision: String, page: Int): String? =
        getOptional(connection, "/api/all-time-projects?deviceId=${java.net.URLEncoder.encode(deviceId, "UTF-8")}&revision=$revision&page=$page")

    /** How the sharing computers are doing right now. Asking makes them report more often, so only a visible page asks. */
    fun getSystemReadings(connection: HubConnection): String = get(connection, "/api/system")

    /** Reads the changing aggregate only; detailed history remains in the initial snapshot. */
    fun getStats(connection: HubConnection): String = get(connection, "/api/stats")

    /** A quick unauthenticated identity check used while looking for a Hub on the home network. */
    fun probeHub(baseUrl: String, timeoutMs: Int): Boolean = runCatching {
        readPublicHealth("$baseUrl/api/health", timeoutMs)?.let { HubProtocolParser.decodeHealth(it).run { ok && role == "hub" } } == true
    }.getOrDefault(false)

    /** Whether the Hub at [baseUrl] knows [secret], without telling it. False for every Hub that can't show it. */
    fun hubKnowsSecret(baseUrl: String, secret: String, timeoutMs: Int): Boolean = runCatching {
        val challenge = HubIdentityProof.challenge()
        val answer = readPublicHealth("$baseUrl/api/health?challenge=$challenge", timeoutMs)?.let { Json.parseToJsonElement(it) as? JsonObject }?.get("identity") as? JsonObject
        HubIdentityProof.matches((answer?.get("proof") as? JsonPrimitive)?.contentOrNull, secret, challenge, baseUrl)
    }.getOrDefault(false)

    /** The public identity a Hub shows to everyone, or null for any other answer. */
    private fun readPublicHealth(url: String, timeoutMs: Int): String? {
        val http = openHubConnection(URL(url)).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs * 2
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Token-Monitor-Android/${BuildConfig.VERSION_NAME}")
        }
        track(http)
        return try {
            finiteRead(http, timeoutMs * 3L) { deadline ->
                if (http.responseCode in 200..299) readBounded(http.inputStream, deadline = deadline, limit = maxProbeBytes) else null
            }
        } finally {
            release(http)
        }
    }

    /** Lets the foreground loop reconnect with the same client and request ownership. */
    fun closeLiveStream() { liveStream.get()?.close() }

    /** Blocks until the server closes the stream or [SseSession.close] is called. */
    suspend fun streamStats(
        connection: HubConnection,
        onOpen: suspend (SseSession) -> Unit,
        onEvent: suspend (HubStreamEvent) -> Unit,
    ) {
        val request = timing.nextRequest()
        val http = timing.measure(HubTimingStage.STREAM_OPEN, HubTimingEndpoint.STREAM, request, run = timingRun) {
            val opened = open(
                connection = connection,
                path = "/api/stats/stream",
                authenticated = true,
                accept = "text/event-stream",
                headers = mapOf("x-token-monitor-stream" to "4"),
                request = request,
            )
            var accepted = false
            try {
                var status = 0
                timing.measure(HubTimingStage.HEADERS, HubTimingEndpoint.STREAM, request, status = { status }, run = timingRun) { status = opened.responseCode }
                if (status !in 200..299) throw responseException(opened)
                accepted = true
                opened
            } finally {
                if (!accepted) release(opened)
            }
        }
        val session = SseSession(http)
        liveStream.set(session)
        try {
            onOpen(session)
            if (session.closed.get()) return
            http.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                readEvents(reader, session, onEvent)
            }
        } finally {
            liveStream.compareAndSet(session, null)
            release(http)
        }
    }

    private fun get(connection: HubConnection, path: String, authenticated: Boolean = true, group: RequestGroup? = null,
                    connectTimeoutMs: Int = HubHealthConnectBudget.Normal.timeoutMs, onNetwork: ((Network?) -> Unit)? = null): String {
        val endpoint = HubTimingEndpoint.fromPath(path)
        val request = timing.nextRequest()
        val bodyBytes = BodyBytes()
        var status = 0
        return timing.measure(HubTimingStage.REQUEST, endpoint, request, { status }, { bodyBytes.value }, run = timingRun) {
            val http = open(connection, path, authenticated, request = request, group = group, connectTimeoutMs = connectTimeoutMs, onNetwork = onNetwork)
            try {
                finiteRead(http, responseDeadlineMs) { deadline ->
                    timing.measure(HubTimingStage.HEADERS, endpoint, request, status = { status }, run = timingRun) { status = http.responseCode }
                    if (status !in 200..299) throw responseException(http)
                    // Refuse an announced oversized body before downloading it.
                    if (http.contentLengthLong > maxResponseBytes) throw HubResponseTooLargeException()
                    timing.measure(HubTimingStage.BODY, endpoint, request, { status }, { bodyBytes.value }, run = timingRun) {
                        readBounded(http.inputStream, bodyBytes, deadline)
                    }
                }
            } finally {
                release(http, group)
            }
        }
    }

    private fun getOptional(connection: HubConnection, path: String, group: RequestGroup? = null): String? = try {
        get(connection, path, group = group)
    } catch (error: HubApiException) {
        // Optional details beyond the size cap must not stop the dashboard from connecting.
        if (error.statusCode == 404 || error is HubResponseTooLargeException) null else throw error
    }

    private fun open(
        connection: HubConnection,
        path: String,
        authenticated: Boolean,
        accept: String = "application/json",
        headers: Map<String, String> = emptyMap(),
        request: Int = 0,
        group: RequestGroup? = null,
        connectTimeoutMs: Int = HubHealthConnectBudget.Normal.timeoutMs,
        onNetwork: ((Network?) -> Unit)? = null,
    ): HttpURLConnection {
        val network = timing.measure(HubTimingStage.ROUTE, HubTimingEndpoint.fromPath(path), request, run = timingRun) {
            HubAddressValidator.requireAllowed(connection)
            beforeRequest(connection)
            val selected = homeNetworkForRequest?.takeIf { HubAddressValidator.isLocalAddress(connection.baseUrl) }
                ?.invoke(connection)
            if (authenticated && selected != null && verifiedHomeNetworks[connection.baseUrl] != selected) {
                throw HubNetworkChanged()
            }
            selected
        }
        onNetwork?.invoke(network)
        val http = openHubConnection(URL(connection.baseUrl + path), network).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = 35_000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "Token-Monitor-Android/${BuildConfig.VERSION_NAME}")
            headers.forEach(::setRequestProperty)
            if (authenticated) {
                setRequestProperty("Authorization", "Bearer ${connection.secret}")
                phoneLabel?.let { setRequestProperty(PHONE_LABEL_HEADER, it) }
            }
        }
        track(http)
        try {
            group?.add(http)
        } catch (cancelled: CancellationException) {
            release(http)
            throw cancelled
        }
        return http
    }

    private fun responseException(http: HttpURLConnection): HubApiException = when (http.responseCode) {
        401 -> HubApiException(401, appText(R.string.ui_r2_secret_rejected, "The Hub rejected the secret. Check the connection settings."))
        404 -> HubApiException(404, appText(R.string.ui_r2_endpoint_unavailable, "This Hub endpoint is not available. Update the desktop Token Monitor Hub."))
        else -> HubApiException(http.responseCode, appText(R.string.ui_r2_hub_returned_http, "The Hub returned HTTP %1\$s. Try again when it is online.", http.responseCode))
    }

    private suspend fun readEvents(reader: BufferedReader, session: SseSession, onEvent: suspend (HubStreamEvent) -> Unit) {
        val receiver = StatsStreamReceiver()
        val data = StringBuilder()
        var eventType = "message"
        while (!session.closed.get()) {
            val line = readSseLine(reader) ?: break
            if (line.isEmpty()) {
                if (data.isNotEmpty()) {
                    receiver.receive(HubStreamEvent(eventType, data.toString()))?.let { onEvent(it) }
                    data.clear()
                }
                eventType = "message"
            } else if (line.startsWith("event:")) {
                eventType = line.removePrefix("event:").trim().ifBlank { "message" }
            } else if (line.startsWith("data:")) {
                val payload = line.removePrefix("data:").trimStart()
                if (data.length + payload.length + (if (data.isEmpty()) 0 else 1) > maxSseEventChars) {
                    throw HubApiException(200, appText(R.string.ui_r2_stream_event_too_large, "The Hub stream event is too large for this phone dashboard."))
                }
                if (data.isNotEmpty()) data.append('\n')
                data.append(payload)
            }
        }
    }

    private fun readSseLine(reader: BufferedReader): String? {
        val line = StringBuilder()
        while (true) {
            when (val character = reader.read()) {
                -1 -> return if (line.isEmpty()) null else line.toString()
                '\n'.code -> return line.toString()
                '\r'.code -> Unit
                else -> {
                    if (line.length >= maxSseLineChars) {
                        throw HubApiException(200, appText(R.string.ui_r2_stream_line_too_large, "The Hub stream line is too large for this phone dashboard."))
                    }
                    line.append(character.toChar())
                }
            }
        }
    }

    /** Applies to finite reads only. A healthy open event stream may run much longer. */
    private fun <T> finiteRead(http: HttpURLConnection, timeoutMs: Long, read: (Long) -> T): T {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        val timer = deadlines.schedule({ http.disconnect() }, timeoutMs, TimeUnit.MILLISECONDS)
        try {
            return read(deadline).also { checkDeadline(deadline) }
        } finally {
            timer.cancel(false)
        }
    }

    private fun checkDeadline(deadline: Long) {
        if (System.nanoTime() - deadline >= 0L) throw SocketTimeoutException("Hub response deadline reached")
    }

    private fun readBounded(stream: InputStream, bodyBytes: BodyBytes? = null, deadline: Long, limit: Int = maxResponseBytes): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalBytes = 0
        while (true) {
            checkDeadline(deadline)
            val read = stream.read(buffer)
            if (read == -1) break
            received.addAndGet(read.toLong())
            bodyBytes?.let { it.value += read }
            totalBytes += read
            if (totalBytes > limit) {
                throw HubResponseTooLargeException()
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray().toString(StandardCharsets.UTF_8)
    }

    internal class SseSession(private val connection: HttpURLConnection) : Closeable {
        internal val closed = AtomicBoolean(false)

        override fun close() {
            if (closed.compareAndSet(false, true)) connection.disconnect()
        }
    }

    private class BodyBytes(var value: Long = 0)

    /** Owns only this snapshot's reads, so a failed batch cannot close another request. */
    private class RequestGroup : Closeable {
        private val active = mutableSetOf<HttpURLConnection>()
        private var closed = false

        fun add(http: HttpURLConnection) = synchronized(active) {
            if (closed) throw CancellationException("Hub snapshot ended")
            active.add(http)
        }

        fun remove(http: HttpURLConnection) = synchronized(active) { active.remove(http) }

        override fun close() {
            val pending = synchronized(active) {
                closed = true
                active.toList().also { active.clear() }
            }
            pending.forEach { it.disconnect() }
        }
    }

    private companion object {
        const val maxResponseBytes = 2 * 1024 * 1024
        const val maxProbeBytes = 32 * 1024
        const val responseDeadlineMs = 45_000L
        val deadlines = ScheduledThreadPoolExecutor(2) { task ->
            Thread(task, "hub-read-deadline").apply { isDaemon = true }
        }.apply {
            removeOnCancelPolicy = true
            setKeepAliveTime(5, TimeUnit.SECONDS)
            allowCoreThreadTimeOut(true)
        }
        // A stats response accepted by GET must also fit inside the stream's JSON envelope.
        const val maxSseEventChars = io.github.theminionooo.tokenmonitor.data.protocol.MAX_STREAM_EVENT_CHARS
        const val maxSseLineChars = maxSseEventChars + 6
    }
}

/** Cleartext private routes must never disclose their bearer secret to the system HTTP proxy. */
internal fun openHubConnection(url: URL, network: Network? = null): HttpURLConnection {
    val cleartext = url.protocol.equals("http", ignoreCase = true)
    return when {
        network != null && cleartext -> network.openConnection(url, Proxy.NO_PROXY)
        network != null -> network.openConnection(url)
        cleartext -> url.openConnection(Proxy.NO_PROXY)
        else -> url.openConnection()
    } as HttpURLConnection
}
