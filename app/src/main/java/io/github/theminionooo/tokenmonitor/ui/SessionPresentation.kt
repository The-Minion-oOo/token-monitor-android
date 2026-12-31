package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.domain.ModelNames

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import java.time.Instant
import kotlin.math.roundToInt
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalSessionTitles = staticCompositionLocalOf { true }

/** Waiting means the session needs a reply or approval (desktop v0.69). */
internal enum class SessionActivityState { Running, Waiting, Finished, Idle }

internal data class SessionContext(
    val percentUsed: Int,
    val percentLeft: Int,
)

internal data class SessionRowLabels(val title: String, val meta: String, val modelMetadata: String? = null)

internal fun sessionModelMetadata(session: SessionUsage, names: ModelNames = ModelNames()): String {
    val latest = session.latestModel?.let(names::name)
    val model = if (latest == null) {
        session.modelNames.firstOrNull()?.let(names::name)
    } else {
        val others = session.modelTokens.keys.map(names::name).distinct().count { it != latest }
        if (others == 0) latest else "$latest +$others"
    }
    return listOfNotNull(model, session.reasoningEffort).joinToString(" · ")
}

private val ompTitleCode = Regex("^[A-Z0-9]{1,6}: \\S")

/** OMP title cards may start with a private-use font icon; keep the code, title and stored record. */
internal fun sessionTitleForDisplay(session: SessionUsage): String {
    val title = session.title.trim()
    if (session.client != "omp" || title.isEmpty()) return title
    val icon = title.codePointAt(0)
    if (icon !in 0xE000..0xF8FF && icon !in 0xF0000..0xFFFFD && icon !in 0x100000..0x10FFFD) return title
    val end = Character.charCount(icon)
    if (title.getOrNull(end) != ' ') return title
    val rest = title.substring(end + 1)
    return if (ompTitleCode.containsMatchIn(rest)) rest else title
}

internal fun sessionRowLabels(
    session: SessionUsage,
    showTitles: Boolean = true,
    names: ModelNames = ModelNames(),
    useProjectFallback: Boolean = false,
): SessionRowLabels {
    val client = session.client.displayName()
    val reportedTitle = if (showTitles) sessionTitleForDisplay(session) else ""
    val project = session.projectLabel.trim()
    val projectTitle = useProjectFallback && showTitles && reportedTitle.isBlank() && project.isNotBlank()
    val model = sessionModelMetadata(session, names)
    val modelMetadata = model.takeIf {
        projectTitle || (reportedTitle.isNotBlank() && (session.latestModel != null || session.reasoningEffort != null))
    }
    val title = reportedTitle.ifBlank {
        if (projectTitle) project else listOf(client, model).filter { it.isNotBlank() }.joinToString(" · ")
    }.ifBlank { appText(R.string.ui_session_f7f19, "Session") }
    val meta = listOf(
        client.takeIf { projectTitle || reportedTitle.isNotBlank() }.orEmpty(),
        modelMetadata.orEmpty(),
        session.lastUsedAt.shortClockTime(),
        project.takeUnless { projectTitle }.orEmpty(),
        session.messageCount.takeIf { it > 0 }?.let { appText(R.string.ui_1_s_messages_d4b92, "%1\$s messages", it) }.orEmpty(),
    ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { session.id }
    return SessionRowLabels(title, meta, modelMetadata)
}

/** Session-average output speed; absence of timed output is not zero speed. */
internal fun sessionTokenRate(session: SessionUsage): Double? {
    val output = minOf(session.outputTokens, session.timedOutputTokens).coerceAtLeast(0)
    return if (output > 0 && session.timedDurationMs > 0)
        output.toDouble() * 1000 / session.timedDurationMs else null
}

internal fun sessionCacheHitPercent(session: SessionUsage): Double? {
    val reads = session.cacheReadTokens.coerceAtLeast(0).toDouble()
    val writes = session.cacheWriteTokens.coerceAtLeast(0).toDouble()
    if (reads == 0.0 && writes == 0.0) return null
    return reads * 100 / (session.inputTokens.coerceAtLeast(0).toDouble() + reads + writes)
}

internal fun sessionPromptCacheMinutes(session: SessionUsage, now: Long): Int? {
    // Older Hubs and saved snapshots can still contain Codex's unsupported expiry estimate.
    if (session.archived || session.client != "claude") return null
    val cache = session.promptCache ?: return null
    if (cache.ttlSeconds !in setOf(300L, 1800L, 3600L)) return null
    val observed = runCatching { Instant.parse(cache.observedAt).toEpochMilli() }.getOrNull() ?: return null
    // Subtract timestamps instead of adding TTL, avoiding overflow on extreme dates.
    if (observed > now) return null
    val elapsed = runCatching { Math.subtractExact(now, observed) }.getOrNull() ?: return null
    val remaining = cache.ttlSeconds * 1000 - elapsed
    return if (remaining > 0) ((remaining + 59_999) / 60_000).toInt() else null
}

internal fun sessionMetricLabels(session: SessionUsage, now: Long): String = buildList {
    if (session.dotsObservedOnly) add(appText(R.string.ui_dots_observed_only_92493, "Dots · observed only"))
    sessionCounterLabels(sessionCacheHitPercent(session), sessionTokenRate(session)).takeIf { it.isNotBlank() }?.let { add(it) }
    sessionPromptCacheMinutes(session, now)?.let { add(appText(R.string.ui_cache_estimate_1_s_min_left_42d48, "Cache estimate ~%1\$s min left", it)) }
}.joinToString(" · ")

internal fun sessionCounterLabels(cacheHitPercent: Double?, tokenRate: Double?): String = buildList {
    cacheHitPercent?.let { percent ->
        val value = if (percent > 0 && percent < 1) "<1" else percent.roundToInt().toString()
        add(appText(R.string.ui_cache_hit_1_s_b1e5e, "Cache hit %1\$s%%", value))
    }
    tokenRate?.roundToInt()?.takeIf { it > 0 }?.let { add(appText(R.string.ui_1_s_tok_s_59360, "%1\$s tok/s", it)) }
}.joinToString(" · ")

private const val SESSION_RUNNING_WINDOW_MS = 10 * 60_000L
private const val LIVE_ACTIVITY_TTL_MS = 30_000L
/** The dashboard clock ([LocalNow]) ticks every 30 seconds; a fresh observation may be that far ahead of it. */
private const val LIVE_ACTIVITY_CLOCK_SLACK_MS = 30_000L
private val liveActivityClients = setOf("claude", "codex", "antigravity")

/**
 * An archived session is idle. A fresh observation from Claude Code, Codex, or Antigravity
 * takes priority. Otherwise the last activity and reported turn state determine the label.
 */
internal fun sessionActivityState(session: SessionUsage, now: Long, observationGraceMs: Long = 0): SessionActivityState {
    if (session.archived) return SessionActivityState.Idle
    // Quiet right after a finished turn is that turn's end, so it stays marked as finished.
    liveActivityState(session, now, observationGraceMs)
        ?.takeUnless { it == SessionActivityState.Idle && session.turnEnded == true }?.let { return it }
    val lastUsed = runCatching { Instant.parse(session.lastUsedAt).toEpochMilli() }.getOrNull()
        ?: return SessionActivityState.Idle
    val recent = now - lastUsed <= SESSION_RUNNING_WINDOW_MS
    return when {
        session.turnEnded == true -> if (recent) SessionActivityState.Finished else SessionActivityState.Idle
        isGrokBotSession(session) && session.turnEnded != false -> SessionActivityState.Idle
        recent && session.client == "codex" && session.waitingForInput == true -> SessionActivityState.Waiting
        recent -> SessionActivityState.Running
        else -> SessionActivityState.Idle
    }
}

private fun liveActivityState(session: SessionUsage, now: Long, observationGraceMs: Long): SessionActivityState? {
    if (session.client !in liveActivityClients) return null
    val reading = session.liveActivity ?: return null
    val observedAt = runCatching { Instant.parse(reading.observedAt).toEpochMilli() }.getOrNull() ?: return null
    if (observedAt > now + LIVE_ACTIVITY_CLOCK_SLACK_MS || now - observedAt >= LIVE_ACTIVITY_TTL_MS + observationGraceMs) return null
    return when (reading.state) {
        "running" -> SessionActivityState.Running
        "waiting" -> SessionActivityState.Waiting
        "idle" -> SessionActivityState.Idle
        else -> null
    }
}

/** The state's words in a row; idle says nothing. */
internal fun sessionActivityLabel(state: SessionActivityState): String = when (state) {
    SessionActivityState.Running -> appText(R.string.ui_running_73989, "Running")
    SessionActivityState.Waiting -> appText(R.string.ui_waiting_for_you_e235e, "Waiting for you")
    SessionActivityState.Finished -> appText(R.string.ui_finished_355bc, "Finished")
    SessionActivityState.Idle -> ""
}

internal fun sessionContextForRow(session: SessionUsage, now: Long): SessionContext? {
    if (sessionActivityState(session, now) == SessionActivityState.Idle) return null
    if (session.contextTokens <= 0 || session.contextWindow <= 0) return null
    val left = (((session.contextWindow - session.contextTokens).coerceAtLeast(0).toDouble() / session.contextWindow) * 100)
        .roundToInt()
        .coerceIn(0, 100)
    return SessionContext(percentUsed = 100 - left, percentLeft = left)
}
