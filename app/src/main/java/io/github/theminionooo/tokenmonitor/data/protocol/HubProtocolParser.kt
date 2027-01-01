package io.github.theminionooo.tokenmonitor.data.protocol

// Source origin: tm-android-1fe514ceeabd3cccd77ffd1f

import io.github.theminionooo.tokenmonitor.domain.LimitCredit
import io.github.theminionooo.tokenmonitor.domain.CreditGrant
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.retainDeviceHistories
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.HubHealth
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HubLimits
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.HubStats
import io.github.theminionooo.tokenmonitor.domain.HubSubscriptions
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.LimitWindow
import io.github.theminionooo.tokenmonitor.domain.LiveActivity
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.PromptCache
import java.time.Instant
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.domain.Subscription
import io.github.theminionooo.tokenmonitor.domain.StorageReading
import io.github.theminionooo.tokenmonitor.domain.SystemReading
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.domain.ToolHealth
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Compatibility parser for the external Hub contract. It reads only fields the
 * Android client renders and intentionally ignores unknown fields.
 */
object HubProtocolParser {
    private val projectRevision = Regex("[a-f0-9]{64}")
    private const val MAX_PROJECT_PAGES = 32
    private val limitProductId = Regex("[a-z][a-z0-9-]{0,63}")
    private val deviceKinds = setOf("computer", "desktop", "laptop", "mini", "workstation", "server", "cloud", "linux")
    private val CLAUDE_PLAN_LABELS = setOf("Free", "Pro", "Max", "Ultra", "Team", "Enterprise", "Max 5x", "Max 20x")

    private val LIVE_ACTIVITY_STATES = setOf("running", "waiting", "idle", "unknown")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    fun decodeHealth(raw: String): HubHealth = decodeHealthDto(parseObject(raw)).toDomain()

    // Early releases cached the SSE envelope instead of its stats object. Accept both
    // here so an installed app can recover that cache without losing its pairing.
    fun decodeStats(raw: String): HubStats = statsObject(raw).toStatsDto().toDomain()

    internal fun decodeStats(stats: JsonObject): HubStats = stats.toStatsDto().toDomain()

    fun normalizeStatsJson(raw: String): String = json.encodeToString(JsonObject.serializer(), statsObject(raw))

    private fun statsObject(raw: String): JsonObject = parseObject(raw).let { it.objectField("stats") ?: it }

    fun decodeDevices(raw: String): List<DeviceUsage> {
        val root = parseObject(raw)
        return root.array("devices").mapNotNull { it.objectOrNull()?.toDeviceDto()?.toDomain() }
    }

    internal fun decodeFixedRangeIndex(raw: String, publication: FixedRangePublication): List<FixedRangeTotals> {
        val root = parseObject(raw)
        if (root.string("revision") != publication.revision || root.string("observedAt") != publication.observedAt) {
            return emptyList()
        }
        return root.objectField("ranges").orEmpty().entries.take(31).mapNotNull { (key, row) ->
            val range = row.objectOrNull() ?: return@mapNotNull null
            val start = runCatching { java.time.LocalDate.parse(range.string("start")) }.getOrNull()
                ?: return@mapNotNull null
            val end = runCatching { java.time.LocalDate.parse(range.string("end")) }.getOrNull()
                ?: return@mapNotNull null
            if (end < start || java.time.temporal.ChronoUnit.DAYS.between(start, end) > 29) return@mapNotNull null
            val totals = range.objectField("totals") ?: return@mapNotNull null
            if ((totals.long("totalTokens") ?: -1) < 0) return@mapNotNull null
            FixedRangeTotals(key, start, end, JsonObject(totals - setOf("sessions", "projects")).toPeriodDto().toDomain())
        }
    }

    /** How many pages a device's all-time projects take, or null when they belong to another revision. */
    internal fun decodeProjectPageCount(raw: String, revision: String): Int? = parseObject(raw)
        .takeIf { it.string("revision") == revision }?.long("pageCount")?.takeIf { it in 1..MAX_PROJECT_PAGES }?.toInt()

    internal fun decodeProjectPage(raw: String): List<ProjectUsage> = parseObject(raw).array("rows").mapNotNull { row ->
        val pair = (row as? JsonArray)?.takeIf { it.size == 2 } ?: return@mapNotNull null
        pair[1].objectOrNull()?.toProjectDto(pair[0].stringOrNull() ?: return@mapNotNull null)?.toDomain()
    }

    /** Desktop v0.117.0: what each sharing computer reported last. [now] is when the answer arrived. */
    internal fun decodeSystemReadings(raw: String, now: Long): List<SystemReading> = parseObject(raw).array("devices").mapNotNull { element ->
        val row = element.objectOrNull() ?: return@mapNotNull null
        fun number(name: String, max: Double = Double.MAX_VALUE) = (row[name] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() && it in 0.0..max }
        val id = row.string("deviceId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val total = number("total")?.takeIf { it > 0 } ?: return@mapNotNull null
        val ram = number("ram", total) ?: return@mapNotNull null
        SystemReading(id, now - (number("ageMs") ?: 0.0).toLong(), number("cpu", 100.0), number("gpu", 100.0), ram, total,
            number("rx"), number("tx"), number("read"), number("write"), row["storage"].objectOrNull()?.toStorageReading())
    }.distinctBy { it.deviceId }

    private fun JsonObject.toStorageReading(): StorageReading? {
        fun bytes(name: String) = this[name].numberOrNull()?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
        val total = bytes("total")?.takeIf { it > 0 } ?: return null
        return StorageReading(total, bytes("free")?.takeIf { it in 0.0..total } ?: return null)
    }

    fun decodeHistory(raw: String): HubHistory = parseObject(raw).toHistoryDto().toDomain()

    fun decodeSubscriptions(raw: String): HubSubscriptions = parseObject(raw).toSubscriptionsDto().toDomain()

    fun decodeSnapshot(
        healthRaw: String,
        statsRaw: String,
        devicesRaw: String?,
        historyRaw: String?,
        subscriptionsRaw: String?,
        capturedAt: Long,
        fromCache: Boolean = false,
        decodedHistory: HubHistory? = null,
        decodedSubscriptions: HubSubscriptions? = null,
        decodedStats: HubStats? = null,
    ): HubSnapshot {
        val parsedStats = decodedStats ?: decodeStats(statsRaw)
        val devices = devicesRaw?.let(::decodeDevices).orEmpty()
        // The stats record advances with SSE. /devices is retained only for its
        // detailed history, never to overwrite newer device counters or removals.
        val stats = parsedStats.copy(devices = retainDeviceHistories(parsedStats.devices, devices))
        val savedHistory = decodedHistory ?: historyRaw?.let(::decodeHistory) ?: HubHistory()
        val history = HubHistory(
            daily = mergeHistory(savedHistory.daily, stats.historyPreview.daily),
            monthly = mergeHistory(savedHistory.monthly, stats.historyPreview.monthly),
            lifetimeActiveDays = stats.historyPreview.lifetimeActiveDays,
            dailyTotals = savedHistory.dailyTotals,
        )
        return HubSnapshot(
            health = decodeHealth(healthRaw),
            stats = stats,
            history = history,
            subscriptions = decodedSubscriptions ?: subscriptionsRaw?.let(::decodeSubscriptions) ?: HubSubscriptions(),
            capturedAt = capturedAt,
            fromCache = fromCache,
            stale = fromCache,
        )
    }

    fun mergeHistory(saved: List<HistoryPoint>, incoming: List<HistoryPoint>): List<HistoryPoint> =
        io.github.theminionooo.tokenmonitor.domain.mergeUsageHistory(saved, incoming)

    /** Returns null for comments, malformed events, and future SSE event types. */
    fun decodeStatsStreamEvent(data: String): HubStats? = runCatching {
        val root = parseObject(data)
        val stats = root.objectField("stats") ?: return null
        stats.toStatsDto().toDomain()
    }.getOrNull()

    private fun parseObject(raw: String): JsonObject {
        requireHubJsonDepth(raw)
        return json.parseToJsonElement(raw).objectOrNull()
            ?: throw HubProtocolException("The Hub returned a JSON value where an object was expected.")
    }

    private fun decodeHealthDto(root: JsonObject) = HubHealthDto(
        ok = root.boolean("ok") ?: false,
        role = root.string("role"),
        runtime = root.string("runtime"),
        hubBuild = root.objectField("hubBuild")?.string("runtimeBuildId")
            ?: root.string("hubBuild"),
        deviceCount = root.long("deviceCount").toIntSafely(),
        secretRequired = root.boolean("secretRequired") ?: false,
        now = root.string("now"),
        deployment = root.string("deployment"),
    )

    private fun JsonObject.toStatsDto(): HubStatsDto {
        val limitsObject = objectField("limits")
        return HubStatsDto(
            updatedAt = string("updatedAt"),
            periods = objectField("periods")?.mapValues { (_, value) ->
                value.objectOrNull()?.toPeriodDto() ?: HubPeriodDto()
            }.orEmpty(),
            devices = array("devices").mapNotNull { it.objectOrNull()?.toDeviceDto() },
            limitsUpdatedAt = limitsObject?.string("updatedAt").orEmpty(),
            limits = limitsObject?.array("providers")
                ?.mapNotNull { it.objectOrNull()?.toLimitAccountDto() }
                .orEmpty(),
            historyPreview = objectField("historyPreview")?.toHistoryDto() ?: HubHistoryDto(),
            subscriptionsUpdatedAt = string("subscriptionsUpdatedAt"),
            fixedRangeRevisions = objectField("fixedRangeRevisions").orEmpty().mapNotNull { (deviceId, value) ->
                (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                    ?.let { deviceId to it }
            }.toMap(),
            modelAliasRevision = settingsRevision(objectField("syncSettingsRevisions")?.get("modelAliases")),
            limitAccountPresentationRevision = settingsRevision(objectField("syncSettingsRevisions")?.get("limitAccountPresentation")),
            staleAfterMs = long("staleAfterMs"),
            projectsIncomplete = boolean("projectsIncomplete") == true,
            allTimeProjectRevisions = objectField("allTimeProjectRevisions").orEmpty().mapNotNull { (deviceId, value) ->
                (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(projectRevision::matches)?.let { deviceId to it }
            }.toMap(),
        )
    }

    private fun JsonObject.toPeriodDto(): HubPeriodDto {
        val sessions = objectField("sessions")?.mapNotNull { (key, value) ->
            value.objectOrNull()?.toSessionDto(key)
        }.orEmpty()
        val projects = objectField("projects")?.mapNotNull { (key, value) ->
            value.objectOrNull()?.toProjectDto(key)
        }.orEmpty().map { project ->
            if (project.sessionCount > 0) project else project.copy(
                sessionCount = sessions.count { session ->
                    session.projectLabel.equals(project.label, ignoreCase = true)
                },
            )
        }
        val throughputCapability = objectField("capabilities")?.boolean("throughput")
        val hasThroughputShape = listOf(
            "timedTokens" to "timed_tokens",
            "timedOutputTokens" to "timed_output_tokens",
            "timedDurationMs" to "timed_duration_ms",
        ).all { (camel, snake) -> long(camel) != null || long(snake) != null }
        return HubPeriodDto(
            throughputAvailable = throughputCapability ?: hasThroughputShape,
            codexOllamaTokens = long("codexOllamaTokens") ?: 0,
            codexOllamaModels = longMap("codexOllamaModels"),
            modelThroughput = objectField("modelThroughput")?.mapNotNull { (model, value) ->
                val counters = value.objectOrNull() ?: return@mapNotNull null
                val tokens = counters.long("timedTokens")?.takeIf { it >= 0 } ?: return@mapNotNull null
                val output = counters.long("timedOutputTokens")?.takeIf { it >= 0 } ?: return@mapNotNull null
                val duration = counters.long("timedDurationMs")?.takeIf { it >= 0 } ?: return@mapNotNull null
                model to HubThroughputDto(tokens, output, duration)
            }?.toMap().orEmpty(),
            timedTokens = (long("timedTokens") ?: long("timed_tokens") ?: 0).coerceAtLeast(0),
            timedOutputTokens = (long("timedOutputTokens") ?: long("timed_output_tokens") ?: 0).coerceAtLeast(0),
            timedDurationMs = (long("timedDurationMs") ?: long("timed_duration_ms") ?: 0).coerceAtLeast(0),
            totalTokens = long("totalTokens") ?: long("total_tokens") ?: 0,
            costUsd = double("costUsd") ?: double("cost_usd") ?: double("cost") ?: 0.0,
            clients = longMap("clients"),
            clientCosts = doubleMap("clientCosts"),
            models = longMap("models"),
            modelCosts = doubleMap("modelCosts"),
            clientModels = objectField("clientModels")?.mapValues { (_, value) -> JsonObject(mapOf("values" to value)).longMap("values") }.orEmpty(),
            clientModelCosts = objectField("clientModelCosts")?.mapValues { (_, value) -> JsonObject(mapOf("values" to value)).doubleMap("values") }.orEmpty(),
            clientCacheReads = longMap("clientCacheReads"),
            clientCacheWrites = longMap("clientCacheWrites"),
            clientOutputs = longMap("clientOutputs"),
            clientUnclassifiedTokens = longMap("clientUnclassifiedTokens"),
            modelCacheReads = longMap("modelCacheReads"),
            modelCacheWrites = longMap("modelCacheWrites"),
            modelOutputs = longMap("modelOutputs"),
            modelUnclassifiedTokens = longMap("modelUnclassifiedTokens"),
            projects = projects,
            sessions = sessions,
            unpricedTokens = long("unpricedTokens") ?: 0,
            clientUnpricedTokens = longMap("clientUnpricedTokens"),
            modelUnpricedTokens = longMap("modelUnpricedTokens"),
            clientModelUnpricedTokens = objectField("clientModelUnpricedTokens")?.mapValues { (_, value) ->
                JsonObject(mapOf("values" to value)).longMap("values")
            }.orEmpty(),
        )
    }

    private fun JsonObject.toProjectDto(key: String) = HubProjectDto(
        id = string("projectId").ifBlank { string("id").ifBlank { key } },
        label = string("projectLabel").ifBlank { string("label") },
        totalTokens = long("totalTokens") ?: long("tokens") ?: 0,
        costUsd = double("costUsd") ?: 0.0,
        sessionCount = (long("sessionCount") ?: 0).toIntSafely(),
        clients = longMap("clients"),
        unpricedTokens = long("unpricedTokens") ?: 0,
        models = longMap("models"),
    )

    private fun JsonObject.toSessionDto(key: String) = HubSessionDto(
        id = string("sessionId").ifBlank { string("id").ifBlank { key } },
        title = string("title").trim().take(96),
        client = string("client"),
        projectLabel = string("projectLabel"),
        totalTokens = long("totalTokens") ?: 0,
        costUsd = double("costUsd") ?: 0.0,
        modelNames = objectField("models")?.keys?.toList().orEmpty(),
        messageCount = (long("messageCount") ?: 0).toIntSafely(),
        startedAt = string("startedAt"),
        lastUsedAt = string("lastUsedAt"),
        sessionKind = string("sessionKind"),
        unpricedTokens = long("unpricedTokens") ?: 0,
        usageSource = string("usageSource"),
        usageCoverage = string("usageCoverage"),
        modelTokens = positiveLongMap("models"),
        nativeSessionId = string("nativeSessionId").trim(),
        t3ThreadId = string("t3ThreadId").trim(),
        // The two come as one fact: without its own thread, the delegating one says nothing.
        t3ParentThreadId = string("t3ParentThreadId").trim().takeIf { string("t3ThreadId").isNotBlank() && it != string("t3ThreadId").trim() }.orEmpty(),
        parentSessionId = string("parentSessionId").trim(),
        parentClient = string("parentClient").trim(),
        liveActivity = objectField("liveActivity")?.let { activity ->
            val state = activity.text("state")
            val observedAt = activity.text("observedAt")
            if (state in LIVE_ACTIVITY_STATES && observedAt.isNotBlank()) HubLiveActivityDto(state, observedAt) else null
        },
        waitingForInput = strictBoolean("waitingForInput"),
        grokBotSession = strictBoolean("grokBotSession"),
        latestModel = text("latestModel").takeIf { it.length in 1..256 && it.none(Char::isISOControl) },
        reasoningEffort = text("reasoningEffort").trim().takeIf {
            string("client") in setOf("codex", "claude") && it.matches(Regex("[a-zA-Z][a-zA-Z0-9_-]{0,31}")) && !it.equals("unknown", true)
        },
        contextTokens = long("contextTokens") ?: 0,
        contextWindow = long("contextWindow") ?: 0,
        turnEnded = boolean("turnEnded"),
        archived = boolean("archived") == true || boolean("deleted") == true || boolean("sourceDeleted") == true,
        inputTokens = long("inputTokens") ?: 0,
        outputTokens = long("outputTokens") ?: 0,
        cacheReadTokens = long("cacheReadTokens") ?: 0,
        cacheWriteTokens = long("cacheWriteTokens") ?: 0,
        timedOutputTokens = long("timedOutputTokens") ?: 0,
        timedDurationMs = long("timedDurationMs") ?: 0,
        promptCache = objectField("promptCache")?.let { cache ->
            val observedAt = cache.string("observedAt")
            val ttl = cache.long("ttlSeconds")
            if (ttl in setOf(300L, 1800L, 3600L) && runCatching { Instant.parse(observedAt) }.isSuccess)
                HubPromptCacheDto(observedAt, requireNotNull(ttl)) else null
        },
    )

    private fun JsonObject.toDeviceDto() = HubDeviceDto(
        id = string("deviceId").ifBlank { string("id") },
        hostname = string("hostname"),
        deviceKind = string("deviceKind").takeIf { it in deviceKinds } ?: "computer",
        platform = string("platform"),
        osName = string("osName"),
        osVersion = string("osVersion"),
        updatedAt = string("updatedAt"),
        receivedAt = string("receivedAt"),
        ageMs = long("ageMs"),
        stale = boolean("stale") ?: false,
        syncUploadIntervalMs = long("syncUploadIntervalMs"),
        historyAvailable = boolean("historyAvailable"),
        history = objectField("history")?.toHistoryDto() ?: HubHistoryDto(),
        trackedClients = array("trackedClients").mapNotNull { it.stringOrNull() },
        periods = objectField("periods")?.mapValues { (_, value) ->
            value.objectOrNull()?.toPeriodDto() ?: HubPeriodDto()
        }.orEmpty(),
        toolHealth = objectField("clientHealth")?.objectField("clients").orEmpty().entries.take(200).mapNotNull { (client, value) ->
            value.objectOrNull()?.let { client to it.toToolHealth() }
        }.toMap(),
        allTimeProjectsOmitted = boolean("allTimeProjectsOmitted") == true,
        allTimeProjectsIncomplete = boolean("allTimeProjectsIncomplete") == true,
        projectsEnabled = boolean("projectsEnabled") != false,
        appVersion = string("agentVersion").trim().take(40),
    )

    private fun JsonObject.toToolHealth() = ToolHealth(
        state = when (string("overall")) {
            "healthy" -> ToolHealth.State.Healthy
            "waiting" -> ToolHealth.State.Waiting
            "attention" -> ToolHealth.State.Attention
            "unavailable" -> ToolHealth.State.Unavailable
            else -> ToolHealth.State.Unknown
        },
        code = array("diagnostics").firstNotNullOfOrNull { it.objectOrNull()?.string("code")?.takeIf(String::isNotBlank) }.orEmpty(),
        lastSuccessAt = objectField("collection")?.string("lastSuccessAt").orEmpty(),
    )

    private fun JsonObject.toLimitAccountDto() = HubLimitAccountDto(
        provider = string("provider"),
        source = string("source"),
        accountName = string("accountName").ifBlank { if (string("provider") == "volcengine") string("accountLabel") else "" },
        accountEmail = string("accountEmail").ifBlank { string("email") },
        plan = string("plan").ifBlank { string("planLabel") }.ifBlank {
            // These providers keep the legacy billing/plan label here, including Ollama's API-key lane.
            when (string("provider")) {
                // Older labels can identify an account; only recognized Claude plan names belong here.
                "claude" -> string("accountLabel").takeIf { it in CLAUDE_PLAN_LABELS }.orEmpty()
                "minimax" -> string("accountLabel").takeUnless { it == "MiniMax Code" }.orEmpty()
                "typesafe", "stepfun", "ollama", "codex", "antigravity" -> string("accountLabel")
                else -> ""
            }
        },
        status = string("status"),
        sourceDeviceId = string("sourceDeviceId"),
        updatedAt = string("updatedAt"),
        windows = array("windows").mapNotNull { it.objectOrNull()?.toLimitWindowDto() },
        accountKey = string("accountKey"),
        region = string("region"),
        stale = boolean("stale") == true,
        productLabel = if (string("provider") == "mimo") string("accountLabel").takeIf {
            it in setOf("Console", "Desktop Membership", "Membership")
        }.orEmpty() else "",
        spend = toLimitSpendDto(),
        credit = toLimitCredit(),
        resetCredits = objectField("resetCredits")?.let { credits ->
            HubResetCreditsDto(
                credits.long("availableCount")?.takeIf { it >= 0 }, credits.string("nextExpiresAt"),
                credits.array("expirations").mapNotNull { it.stringOrNull() }.distinct(),
                credits.array("grants").mapNotNull { value -> value.objectOrNull()?.let { grant ->
                    HubResetGrantDto(grant.string("id"), grant.string("label"), grant.long("resetsLeft")?.takeIf { it >= 0 },
                        grant.long("resetsTotal")?.takeIf { it >= 0 }, grant.string("startsAt"), grant.string("endsAt"),
                        grant.boolean("usableNow"), grant.boolean("useRequiresLimit"), grant.array("clears").mapNotNull { it.stringOrNull() })
                } },
            )
        },
        usageSummary = objectField("usageSummary")?.let { usage ->
            fun count(key: String) = usage.long(key)?.takeIf { it >= 0 }
            HubLimitUsageSummaryDto(usage.string("period"), count("totalTokens"), count("todayTokens"), count("weekTokens"),
                count("inputTokens"), count("outputTokens"), count("requests"), usage.double("standardCost")?.takeIf { it >= 0 })
        },
    )

    /** The parts of a prepaid balance that a quota window has no room for. */
    private fun JsonObject.toLimitCredit(): LimitCredit? {
        val provider = string("provider")
        if (provider !in setOf("claude", "typesafe", "mimo")) return null
        val balance = objectField("balance") ?: return null
        val currency = balance.string("currency").uppercase(java.util.Locale.US)
        if (!currency.matches(Regex("[A-Z]{3}"))) return null
        fun amount(source: JsonObject, key: String) = source.double(key)?.takeIf { it.isFinite() && it >= 0 }
        val grants = if (provider == "mimo") emptyList() else balance.array("tranches").take(50).mapNotNull { value ->
            val grant = value.objectOrNull() ?: return@mapNotNull null
            CreditGrant(amount(grant, "amount") ?: return@mapNotNull null, grant.string("currency").uppercase(java.util.Locale.US).ifBlank { currency }, grant.string("expiresAt"))
        }
        val shown = array("windows").any { it.objectOrNull()?.let { window -> window.double("remaining") != null || window.string("metric") == "credits" } == true }
        return LimitCredit(
            currency = currency,
            amount = if (provider == "claude" && !shown) amount(balance, "amount") else null,
            gift = if (provider == "mimo") amount(balance, "giftBalance") else null,
            cash = if (provider == "mimo") amount(balance, "cashBalance") else null,
            grants = grants,
        ).takeIf { it.amount != null || it.gift != null || it.cash != null || it.grants.isNotEmpty() }
    }

    private fun JsonObject.toLimitSpendDto(): HubLimitSpendDto? {
        val provider = string("provider")
        val balance = objectField("balance") ?: return null
        val currency = balance.string("currency").uppercase(java.util.Locale.US)
        if (!currency.matches(Regex("[A-Z]{3}"))) return null
        fun amount(key: String) = balance.double(key)?.takeIf { it >= 0 }
        if (provider == "deepseek") {
            val search = amount("searchSpend")
            val fetch = amount("fetchSpend")
            if (search == null && fetch == null) return null
            return HubLimitSpendDto(currency, locallyTracked = false, searchSpend = search, fetchSpend = fetch)
        }
        if (provider != "mimo" && (provider != "minimax" || string("source") != "api") &&
            (provider != "thirdparty" || string("adapterId") != "newapi-account")) return null
        return HubLimitSpendDto(
            currency = currency,
            today = amount("todaySpend"),
            week = amount("weekSpend"),
            month = amount("monthSpend"),
            allTime = amount("allTimeSpend"),
            trackingSince = balance.string("trackingSince"),
            locallyTracked = provider == "mimo",
        )
    }

    private fun JsonObject.toLimitWindowDto() = HubLimitWindowDto(
        productId = (this["productId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?.trim()?.lowercase()?.takeIf(limitProductId::matches).orEmpty(),
        used = double("used")?.takeIf { it.isFinite() && it >= 0 },
        limit = double("limit")?.takeIf { it.isFinite() && it > 0 },
        kind = string("kind"),
        label = string("label"),
        usedPercent = double("usedPercent"),
        remainingPercent = double("remainingPercent"),
        remaining = double("remaining"),
        resetsAt = string("resetsAt"),
        metric = string("metric"),
        currency = string("currency"),
        detail = string("detail"),
        showMeter = boolean("showMeter"),
        boundaryKind = string("boundaryKind"),
        resetDescription = string("resetDescription"),
    )

    private fun JsonObject.toHistoryDto() = HubHistoryDto(
        daily = array("daily").mapNotNull { it.objectOrNull()?.toHistoryPointDto("date") },
        monthly = array("monthly").mapNotNull { it.objectOrNull()?.toHistoryPointDto("month") },
        lifetimeActiveDays = objectField("summary")?.let { summary ->
            // A rolling or malformed summary cannot establish a lifetime count.
            summary["activeDays"].numberOrNull()?.takeUnless { it.isString }?.longOrNull
                ?.takeIf { it in 0..Int.MAX_VALUE.toLong() && summary.strictBoolean("activeDaysComplete") == true }
                ?.toInt()
        },
        dailyTotals = array("dailyTotals").mapNotNull { it.objectOrNull()?.toHistoryPointDto("date") },
    )

    private fun JsonObject.toHistoryPointDto(labelField: String) = HubHistoryPointDto(
        label = string(labelField),
        tokens = long("tokens") ?: 0,
        costUsd = double("cost") ?: double("costUsd") ?: 0.0,
        messages = long("messages") ?: 0,
        activeTimeMs = long("activeTimeMs") ?: 0,
        cacheReadTokens = long("cacheReadTokens") ?: 0,
        cacheWriteTokens = long("cacheWriteTokens") ?: 0,
        outputTokens = long("outputTokens") ?: 0,
        unclassifiedTokens = long("unclassifiedTokens") ?: 0,
        tokenComponentsAvailable = boolean("tokenComponentsAvailable") ?: false,
        perClient = attributionMap("perClient"),
        perModel = attributionMap("perModel"),
        unpricedTokens = long("unpricedTokens") ?: 0,
    )

    private fun JsonObject.attributionMap(name: String): Map<String, HubHistoryAttributionDto> =
        objectField(name)?.mapNotNull { (key, value) ->
            value.objectOrNull()?.let { entry ->
                key to HubHistoryAttributionDto(
                    tokens = entry.long("tokens") ?: 0,
                    costUsd = entry.double("cost") ?: entry.double("costUsd") ?: 0.0,
                    unpricedTokens = entry.long("unpricedTokens") ?: 0,
                    cacheReadTokens = entry.long("cacheReadTokens") ?: 0,
                    cacheWriteTokens = entry.long("cacheWriteTokens") ?: 0,
                    outputTokens = entry.long("outputTokens") ?: 0,
                    unclassifiedTokens = entry.long("unclassifiedTokens")
                        ?: if (entry.boolean("tokenComponentsAvailable") == true) 0 else entry.long("tokens") ?: 0,
                )
            }
        }?.toMap().orEmpty()

    private fun JsonObject.toSubscriptionsDto() = HubSubscriptionsDto(
        updatedAt = string("updatedAt"),
        entries = array("subscriptions").mapNotNull { it.objectOrNull()?.toSubscriptionDto() },
    )

    private fun JsonObject.toSubscriptionDto() = HubSubscriptionDto(
        id = string("id"),
        provider = string("provider"),
        planName = string("planName"),
        amountMinor = long("amountMinor") ?: 0,
        currency = string("currency").ifBlank { "USD" },
        startDate = string("startDate"),
        interval = string("interval").ifBlank { "month" },
        autoRenew = boolean("autoRenew") ?: true,
        kind = string("kind").ifBlank { "subscription" },
        intervalCount = (long("intervalCount") ?: 1).coerceIn(1, 120).toInt(),
        profileName = subscriptionBinding()?.string("profileName").orEmpty(),
        accountKey = subscriptionBinding()?.string("accountKey").orEmpty(),
        accountEmail = subscriptionBinding()?.string("accountEmail").orEmpty(),
        topUps = array("topUps").mapNotNull { value ->
            val entry = value.objectOrNull() ?: return@mapNotNull null
            val date = entry.string("date")
            val amount = entry.long("amountMinor")?.takeIf { it >= 0 } ?: return@mapNotNull null
            if (runCatching { java.time.LocalDate.parse(date) }.isFailure) null
            else HubTopUpDto(
                entry.string("id"), date, amount,
                entry.long("creditAmountMinor")?.takeIf { it > 0 }, entry.string("creditCurrency"),
            )
        }.sortedByDescending { it.date },
        nextRenewalOverride = string("nextRenewalOverride"),
        endDate = string("endDate"),
        note = string("note"),
        amountReported = long("amountMinor")?.let { it >= 0 } == true,
        customName = string("customName").trim().takeIf { string("provider") == "custom" }.orEmpty(),
        customAccountName = string("customAccountName").trim().takeIf { string("bindingMode") == "none" }.orEmpty(),
        periods = array("periods").mapNotNull { value ->
            val period = value.objectOrNull() ?: return@mapNotNull null
            val start = period.string("startDate")
            if (runCatching { java.time.LocalDate.parse(start) }.isFailure) return@mapNotNull null
            val end = period.string("endDate").takeIf { it >= start && runCatching { java.time.LocalDate.parse(it) }.isSuccess }.orEmpty()
            HubSubscriptionPeriod(
                period.string("planName"), start, end,
                period.long("amountMinor")?.takeIf { it >= 0 }, period.string("currency"),
                interval = period.string("interval"), intervalCount = (period.long("intervalCount") ?: 0).toIntSafely(),
                autoRenew = period.boolean("autoRenew") ?: true, nextRenewalOverride = period.string("nextRenewalOverride"),
            )
        }.sortedByDescending { it.startDate },
    )

    private fun JsonObject.subscriptionBinding(): JsonObject? =
        objectField("binding").takeUnless { string("bindingMode") == "none" }

    private fun HubHealthDto.toDomain() = HubHealth(
        ok = ok,
        role = role,
        runtime = runtime,
        hubBuild = hubBuild,
        deviceCount = deviceCount,
        secretRequired = secretRequired,
        now = now,
        deployment = deployment,
    )

    private fun HubStatsDto.toDomain() = HubStats(
        updatedAt = updatedAt,
        periods = periods.mapValues { it.value.toDomain() },
        devices = devices.map { it.toDomain() },
        limits = HubLimits(limitsUpdatedAt, limits.map { it.toDomain() }),
        historyPreview = historyPreview.toDomain(),
        subscriptionsUpdatedAt = subscriptionsUpdatedAt,
        fixedRangeRevisions = fixedRangeRevisions,
        modelAliasRevision = modelAliasRevision,
        limitAccountPresentationRevision = limitAccountPresentationRevision,
        staleAfterMs = staleAfterMs,
        projectsIncomplete = projectsIncomplete,
        allTimeProjectRevisions = allTimeProjectRevisions,
    )

    private fun HubPeriodDto.toDomain(): UsagePeriod {
        val missing = unpricedTokens.coerceIn(0, totalTokens.coerceAtLeast(0))
        val byClient = boundedTokenMap(clientUnpricedTokens, clients, missing)
        val ollama = codexOllamaTokens.coerceIn(0, minOf(totalTokens, clients["codex"] ?: 0).coerceAtLeast(0))
        return UsagePeriod(
            throughputAvailable = throughputAvailable,
            codexOllamaTokens = ollama,
            codexOllamaModels = boundedTokenMap(codexOllamaModels - "unknown", clientModels["codex"].orEmpty(), ollama),
            modelThroughput = modelThroughput.mapValues { (_, value) -> io.github.theminionooo.tokenmonitor.domain.ThroughputCounters(value.timedTokens, value.timedOutputTokens, value.timedDurationMs) },
            timedTokens = timedTokens,
            timedOutputTokens = timedOutputTokens,
            timedDurationMs = timedDurationMs,
            totalTokens = totalTokens.coerceAtLeast(0),
            costUsd = costUsd.coerceAtLeast(0.0),
            clients = clients,
            clientCosts = clientCosts,
            models = models,
            modelCosts = modelCosts,
            clientModels = clientModels,
            clientModelCosts = clientModelCosts,
            clientCacheReads = clientCacheReads,
            clientCacheWrites = clientCacheWrites,
            clientOutputs = clientOutputs,
            clientUnclassifiedTokens = clientUnclassifiedTokens,
            modelCacheReads = modelCacheReads,
            modelCacheWrites = modelCacheWrites,
            modelOutputs = modelOutputs,
            modelUnclassifiedTokens = modelUnclassifiedTokens,
            projects = projects.map { it.toDomain() },
            sessions = sessions.map { it.toDomain() },
            unpricedTokens = missing,
            clientUnpricedTokens = byClient,
            modelUnpricedTokens = boundedTokenMap(modelUnpricedTokens, models, missing),
            clientModelUnpricedTokens = clientModelUnpricedTokens.mapValues { (client, counts) ->
                boundedTokenMap(counts, clientModels[client].orEmpty(),
                    byClient[client] ?: 0)
            },
        )
    }

    private fun HubProjectDto.toDomain() = ProjectUsage(
        id = id,
        label = label,
        totalTokens = totalTokens.coerceAtLeast(0),
        costUsd = costUsd.coerceAtLeast(0.0),
        sessionCount = sessionCount.coerceAtLeast(0),
        clients = clients,
        unpricedTokens = unpricedTokens.coerceIn(0, totalTokens.coerceAtLeast(0)),
        models = models,
    )

    private fun HubSessionDto.toDomain() = SessionUsage(
        id = id,
        title = title,
        client = client,
        projectLabel = projectLabel,
        totalTokens = totalTokens.coerceAtLeast(0),
        costUsd = costUsd.coerceAtLeast(0.0),
        modelNames = modelNames,
        messageCount = messageCount.coerceAtLeast(0),
        startedAt = startedAt,
        lastUsedAt = lastUsedAt,
        sessionKind = sessionKind,
        contextTokens = contextTokens.coerceAtLeast(0),
        contextWindow = contextWindow.coerceAtLeast(0),
        turnEnded = turnEnded,
        archived = archived,
        inputTokens = inputTokens.coerceAtLeast(0),
        outputTokens = outputTokens.coerceAtLeast(0),
        cacheReadTokens = cacheReadTokens.coerceAtLeast(0),
        cacheWriteTokens = cacheWriteTokens.coerceAtLeast(0),
        timedOutputTokens = if (timedDurationMs > 0) timedOutputTokens.coerceIn(0, outputTokens.coerceAtLeast(0)) else 0,
        timedDurationMs = timedDurationMs.coerceAtLeast(0),
        promptCache = promptCache?.let { PromptCache(it.observedAt, it.ttlSeconds) },
        unpricedTokens = unpricedTokens.coerceIn(0, totalTokens.coerceAtLeast(0)),
        dotsObservedOnly = client == "codex" && usageSource == "codex-dots-local" && usageCoverage == "observed-only",
        modelTokens = modelTokens,
        nativeSessionId = nativeSessionId,
        t3ThreadId = t3ThreadId,
        t3ParentThreadId = t3ParentThreadId,
        parentSessionId = parentSessionId,
        parentClient = parentClient,
        liveActivity = liveActivity?.let { LiveActivity(it.state, it.observedAt) },
        reasoningEffort = reasoningEffort,
        latestModel = latestModel,
        waitingForInput = waitingForInput,
        grokBotSession = grokBotSession,
    )

    private fun HubDeviceDto.toDomain() = DeviceUsage(
        id = id,
        hostname = hostname,
        deviceKind = deviceKind,
        platform = platform,
        osName = osName,
        osVersion = osVersion,
        updatedAt = updatedAt,
        receivedAt = receivedAt,
        ageMs = ageMs,
        stale = stale,
        syncUploadIntervalMs = syncUploadIntervalMs,
        historyAvailable = historyAvailable,
        history = history.toDomain(),
        trackedClients = trackedClients,
        periods = periods.mapValues { it.value.toDomain() },
        toolHealth = toolHealth,
        allTimeProjectsOmitted = allTimeProjectsOmitted,
        allTimeProjectsIncomplete = allTimeProjectsIncomplete,
        projectsEnabled = projectsEnabled,
        appVersion = appVersion,
    )

    private fun HubLimitAccountDto.toDomain() = LimitAccount(
        provider = provider,
        source = source,
        accountName = accountName,
        accountEmail = accountEmail,
        plan = plan,
        status = status,
        sourceDeviceId = sourceDeviceId,
        updatedAt = updatedAt,
        windows = windows.map { it.toDomain() },
        accountKey = accountKey,
        productLabel = productLabel,
        region = region,
        stale = stale,
        credit = credit,
        spend = spend?.let {
            io.github.theminionooo.tokenmonitor.domain.LimitSpend(
                it.currency, it.today, it.week, it.month, it.allTime, it.trackingSince, it.locallyTracked,
                searchSpend = it.searchSpend, fetchSpend = it.fetchSpend,
            )
        },
        resetCredits = resetCredits?.let { credits -> io.github.theminionooo.tokenmonitor.domain.ResetCredits(
            credits.availableCount, credits.nextExpiresAt, credits.expirations, credits.grants.map { grant ->
                io.github.theminionooo.tokenmonitor.domain.ResetGrant(grant.id, grant.label, grant.resetsLeft, grant.resetsTotal,
                    grant.startsAt, grant.endsAt, grant.usableNow, grant.useRequiresLimit, grant.clears)
            }) },
        usageSummary = usageSummary?.let { io.github.theminionooo.tokenmonitor.domain.LimitUsageSummary(it.period, it.totalTokens,
            it.todayTokens, it.weekTokens, it.inputTokens, it.outputTokens, it.requests, it.standardCost) },
    )

    private fun HubLimitWindowDto.toDomain() = LimitWindow(
        productId = productId,
        used = used,
        limit = limit,
        resetDescription = resetDescription,
        kind = kind,
        label = label,
        usedPercent = usedPercent,
        remainingPercent = remainingPercent,
        remaining = remaining,
        resetsAt = resetsAt,
        metric = metric,
        currency = currency,
        detail = detail,
        showMeter = showMeter,
        boundaryKind = boundaryKind,
    )

    private fun HubHistoryDto.toDomain() = HubHistory(
        daily = daily.map { it.toDomain() },
        monthly = monthly.map { it.toDomain() },
        lifetimeActiveDays = lifetimeActiveDays,
        dailyTotals = dailyTotals.map { it.toDomain() },
    )

    private fun HubHistoryPointDto.toDomain() = HistoryPoint(
        label = label,
        tokens = tokens.coerceAtLeast(0),
        costUsd = costUsd.coerceAtLeast(0.0),
        messages = messages.coerceAtLeast(0),
        activeTimeMs = activeTimeMs.coerceAtLeast(0),
        cacheReadTokens = cacheReadTokens.coerceAtLeast(0),
        cacheWriteTokens = cacheWriteTokens.coerceAtLeast(0),
        outputTokens = outputTokens.coerceAtLeast(0),
        unclassifiedTokens = unclassifiedTokens.coerceAtLeast(0),
        tokenComponentsAvailable = tokenComponentsAvailable,
        perClient = perClient.mapValues { it.value.toDomain() },
        perModel = perModel.mapValues { it.value.toDomain() },
        unpricedTokens = unpricedTokens.coerceIn(0, tokens.coerceAtLeast(0)),
    )

    private fun HubHistoryAttributionDto.toDomain() = HistoryAttribution(
        tokens = tokens.coerceAtLeast(0),
        costUsd = costUsd.coerceAtLeast(0.0),
        cacheReadTokens = cacheReadTokens.coerceAtLeast(0),
        cacheWriteTokens = cacheWriteTokens.coerceAtLeast(0),
        outputTokens = outputTokens.coerceAtLeast(0),
        unclassifiedTokens = unclassifiedTokens.coerceAtLeast(0),
        unpricedTokens = unpricedTokens.coerceIn(0, tokens.coerceAtLeast(0)),
    )

    private fun HubSubscriptionsDto.toDomain() = HubSubscriptions(
        updatedAt = updatedAt,
        entries = entries.map { it.toDomain() },
    )

    private fun HubSubscriptionDto.toDomain() = Subscription(
        id = id,
        provider = provider,
        planName = planName,
        amountMinor = amountMinor.coerceAtLeast(0),
        currency = currency,
        startDate = startDate,
        interval = interval,
        autoRenew = autoRenew,
        kind = kind,
        intervalCount = intervalCount,
        binding = io.github.theminionooo.tokenmonitor.domain.SubscriptionBinding(profileName, accountKey, accountEmail),
        topUps = topUps.map {
            io.github.theminionooo.tokenmonitor.domain.SubscriptionTopUp(it.id, it.date, it.amountMinor, it.creditAmountMinor, it.creditCurrency)
        },
        customName = customName,
        customAccountName = customAccountName,
        periods = periods.map {
            io.github.theminionooo.tokenmonitor.domain.SubscriptionPeriod(it.planName, it.startDate, it.endDate, it.amountMinor, it.currency,
                it.interval, it.intervalCount, it.autoRenew, it.nextRenewalOverride)
        },
        nextRenewalOverride = nextRenewalOverride,
        endDate = endDate,
        note = note,
        amountReported = amountReported,
    )

    private fun boundedTokenMap(counts: Map<String, Long>, tokens: Map<String, Long>, total: Long): Map<String, Long> {
        var remaining = total
        return counts.mapNotNull { (key, count) ->
            val bounded = count.coerceIn(0, (tokens[key] ?: 0).coerceAtLeast(0)).coerceAtMost(remaining)
            remaining -= bounded
            if (bounded > 0) key to bounded else null
        }.toMap()
    }

    private fun JsonObject.objectField(name: String): JsonObject? = this[name].objectOrNull()

    private fun JsonObject.array(name: String): JsonArray = this[name] as? JsonArray ?: JsonArray(emptyList())

    private fun JsonObject.string(name: String): String = this[name].stringOrNull().orEmpty()

    private fun JsonObject.long(name: String): Long? = this[name].numberOrNull()?.longOrNull

    // "NaN" and "Infinity" parse as doubles; a buggy Hub must not push them into costs and sums.
    private fun JsonObject.double(name: String): Double? = this[name].numberOrNull()?.doubleOrNull?.takeIf { it.isFinite() }

    private fun JsonObject.boolean(name: String): Boolean? = this[name].numberOrNull()?.booleanOrNull

    // A JSON boolean only: the lenient helper above would also accept the string "true".
    private fun JsonObject.strictBoolean(name: String): Boolean? =
        this[name].numberOrNull()?.takeIf { !it.isString }?.booleanOrNull

    // A JSON string only, trimmed; numbers and null read as blank.
    private fun JsonObject.text(name: String): String =
        this[name].numberOrNull()?.takeIf { it.isString }?.content?.trim().orEmpty()

    // Finite, positive token counts; zero, negative and non-numeric entries are dropped.
    private fun JsonObject.positiveLongMap(name: String): Map<String, Long> = objectField(name)?.mapNotNull { (key, value) ->
        val primitive = value.numberOrNull()?.takeIf { !it.isString }
        val tokens = primitive?.longOrNull ?: primitive?.doubleOrNull?.takeIf { it.isFinite() }?.toLong()
        tokens?.takeIf { it > 0 }?.let { key to it }
    }?.toMap().orEmpty()

    private fun JsonObject.longMap(name: String): Map<String, Long> = objectField(name)?.mapNotNull { (key, value) ->
        value.numberOrNull()?.longOrNull?.let { key to it.coerceAtLeast(0) }
    }?.toMap().orEmpty()

    private fun JsonObject.doubleMap(name: String): Map<String, Double> = objectField(name)?.mapNotNull { (key, value) ->
        value.numberOrNull()?.doubleOrNull?.takeIf { it.isFinite() }?.let { key to it.coerceAtLeast(0.0) }
    }?.toMap().orEmpty()

    private fun JsonElement?.objectOrNull(): JsonObject? = this as? JsonObject

    private fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.numberOrNull(): JsonPrimitive? = this as? JsonPrimitive

    private fun Long?.toIntSafely(): Int = when {
        this == null -> 0
        this > Int.MAX_VALUE -> Int.MAX_VALUE
        this < Int.MIN_VALUE -> Int.MIN_VALUE
        else -> toInt()
    }
}

class HubProtocolException(message: String) : IllegalArgumentException(message)
