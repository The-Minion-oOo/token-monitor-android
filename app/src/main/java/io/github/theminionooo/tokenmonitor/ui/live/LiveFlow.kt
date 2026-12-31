package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.ui.SessionActivityState
import io.github.theminionooo.tokenmonitor.ui.SessionGroupKind
import io.github.theminionooo.tokenmonitor.ui.SessionRow
import io.github.theminionooo.tokenmonitor.ui.conversationIdentity
import io.github.theminionooo.tokenmonitor.ui.sessionActivityState
import io.github.theminionooo.tokenmonitor.ui.sessionRowActivity
import java.time.Instant

/** What each tier shows at most, so a phone-width row keeps readable cards. */
internal const val FlowTierSize = 3

/** The most running subagents named under one session. */
internal const val FlowHelperLimit = 5

internal data class FlowDevice(val device: DeviceUsage, val live: Boolean)

/** [name] is blank for sessions without a project. */
internal data class FlowProject(val key: String, val name: String, val tokens: Long, val liveTool: String?)

/** One subagent, however many records it has. [device] is where it ran, when the Hub says so. */
internal data class FlowHelper(val key: String, val session: SessionUsage, val tokens: Long, val state: SessionActivityState, val device: String?) {
    val live: Boolean get() = state == SessionActivityState.Running
}

/**
 * [devices] are the ids of the devices its own conversation runs on, when the Hub says so. It is running right now on
 * [running], and [busy] adds the devices of its running subagents. [hidden] subagents are only counted.
 */
internal data class FlowSession(
    val row: SessionRow, val state: SessionActivityState, val project: String, val devices: Set<String>,
    val running: Set<String> = emptySet(), val busy: List<String> = emptyList(), val helpers: List<FlowHelper> = emptyList(), val hidden: Int = 0,
) {
    val live: Boolean get() = state == SessionActivityState.Running
}

/** A line between two cards, drawn in [tool]'s colour. */
internal data class FlowLink(val from: String, val to: String, val tool: String?, val live: Boolean)

internal data class LiveFlow(
    val devices: List<FlowDevice>,
    val projects: List<FlowProject>,
    val sessions: List<FlowSession>,
    val links: List<FlowLink>,
    val deviceCount: Int,
    val runningCount: Int,
    val sessionCount: Int,
    val deviceNames: Map<String, String> = emptyMap(),
    /** Finished conversations in the order they are shown, to pass to the next [liveFlow]. */
    val ended: List<String> = emptyList(),
)

private fun SessionUsage.key() = "$client:$id"
private fun String.projectKey() = trim().lowercase()

/**
 * The Hub's sessions don't name their device, but every device lists its own, so a session belongs to the one
 * device that has it. Two devices that report the same session leave it without an owner, as on the desktop.
 */
internal fun sessionOwners(devices: List<DeviceUsage>): Map<String, String> {
    val owners = HashMap<String, String?>()
    for (device in devices) for (period in listOf("today", "month")) for (session in device.periods[period]?.sessions.orEmpty()) {
        val key = session.key()
        if (key in owners && owners[key] != device.id) owners[key] = null else owners[key] = device.id
    }
    return owners.mapNotNull { (key, id) -> id?.let { key to it } }.toMap()
}

/** The records of the conversation itself. A summary row has no main one, so all of its records count. */
private fun SessionRow.own(): List<SessionUsage> = members.filter { it.main }.map { it.session }.ifEmpty { sessions }

/** The earliest known start, which later usage can't move. Zero when none is known. */
private fun started(records: List<SessionUsage>): Long =
    records.mapNotNull { runCatching { Instant.parse(it.startedAt).toEpochMilli() }.getOrNull() }.minOrNull() ?: 0L

/** The subagents of a conversation: running ones, then those waiting for an answer, then the rest. */
private fun flowHelpers(row: SessionRow, owners: Map<String, String>, now: Long): List<FlowHelper> =
    row.members.takeIf { row.kind == SessionGroupKind.Conversation }.orEmpty().filterNot { it.main }.map { it.session }
        .groupBy { it.conversationIdentity() }.map { (key, records) ->
            val states = records.map { sessionActivityState(it, now) }
            val state = listOf(SessionActivityState.Running, SessionActivityState.Waiting).firstOrNull { it in states } ?: states.first()
            started(records) to FlowHelper(key, records.first(), records.sumOf { it.totalTokens }, state, owners[records.first().key()])
        }.sortedWith(compareBy<Pair<Long, FlowHelper>> { (_, helper) -> helper.rank() }.thenByDescending { it.first }.thenBy { it.second.key }).map { it.second }

private fun FlowHelper.rank() = when (state) { SessionActivityState.Running -> 0; SessionActivityState.Waiting -> 1; else -> 2 }

/** Every running or waiting subagent up to [FlowHelperLimit], then finished ones in the few rows left over. Hiding a single one would save nothing. */
private fun shownHelpers(all: List<FlowHelper>): Pair<List<FlowHelper>, Int> {
    val open = all.count { it.rank() < 2 }
    val shown = if (open >= FlowTierSize) minOf(open, FlowHelperLimit) else minOf(all.size, FlowTierSize)
    return if (all.size - shown <= 1) all to 0 else all.take(shown) to all.size - shown
}

/** The same before and after a subagent turns the row into a group. */
private fun SessionRow.flowKey(): String = if (kind == null || kind == SessionGroupKind.Conversation) display.conversationIdentity() else key

/**
 * Late usage makes a finished session newer than another one. Those that were [before] finished already keep their
 * order in the places they hold, and newly finished ones come in by time.
 */
private fun keepOrder(ended: List<SessionRow>, before: List<String>): List<SessionRow> {
    val places = before.withIndex().associate { (index, key) -> key to index }
    val known = ended.filter { it.flowKey() in places }.sortedBy { places.getValue(it.flowKey()) }.iterator()
    return ended.map { if (it.flowKey() in places) known.next() else it }
}

/** [rows] are Home's grouped sessions, newest first. Running work comes first in every tier. [endedBefore] is the last flow's order. */
internal fun liveFlow(rows: List<SessionRow>, devices: List<DeviceUsage>, now: Long, endedBefore: List<String> = emptyList()): LiveFlow {
    val todayKeys = devices.flatMapTo(HashSet()) { device -> device.periods["today"]?.sessions.orEmpty().map { it.key() } }
    val sorted = rows.map { it to sessionRowActivity(it, now) }.filter { (row, state) ->
        state == SessionActivityState.Running || state == SessionActivityState.Waiting || row.sessions.any { it.key() in todayKeys }
    }.sortedWith(compareBy<Pair<SessionRow, SessionActivityState>> { (_, state) -> when (state) { SessionActivityState.Running -> 0; SessionActivityState.Waiting -> 1; else -> 2 } }
        // Usage arrives all the time, so running work is ordered by its start and keeps its place while it runs.
        .thenByDescending { (row, state) -> if (state == SessionActivityState.Running) started(row.own()) else 0L }
        .thenBy { (row, state) -> if (state == SessionActivityState.Running) row.key else "" })
    val (open, over) = sorted.partition { (_, state) -> state == SessionActivityState.Running || state == SessionActivityState.Waiting }
    val states = over.associate { (row, state) -> row.key to state }
    val ended = keepOrder(over.map { it.first }, endedBefore)
    val current = open + ended.map { it to states.getValue(it.key) }
    val owners = sessionOwners(devices)
    val sessions = current.take(FlowTierSize).map { (row, state) ->
        fun runningOn(records: List<SessionUsage>) = records.filter { sessionActivityState(it, now) == SessionActivityState.Running }.mapNotNull { owners[it.key()] }.distinct()
        val own = row.own()
        val (helpers, hidden) = if (state == SessionActivityState.Idle) emptyList<FlowHelper>() to 0 else shownHelpers(flowHelpers(row, owners, now))
        FlowSession(row, state, row.display.projectLabel.projectKey(), own.mapNotNull { owners[it.key()] }.toSet(),
            runningOn(own).toSet(), (runningOn(own) + runningOn(row.sessions)).distinct(), helpers, hidden)
    }

    val used = devices.associate { device -> device.id to device.periods["today"]?.projects.orEmpty().groupBy { it.label.projectKey() } }
    val totals = HashMap<String, Long>()
    val names = HashMap<String, String>()
    used.values.forEach { projects -> projects.forEach { (key, list) ->
        totals.merge(key, list.sumOf { it.totalTokens }, Long::plus)
        names.putIfAbsent(key, list.first().label.trim())
    } }
    sessions.forEach { names.putIfAbsent(it.project, it.row.display.projectLabel.trim()) }
    val shownProjects = (sessions.map { it.project } + totals.entries.sortedByDescending { it.value }.map { it.key }.filter(String::isNotEmpty))
        .distinct().take(FlowTierSize)
    val projects = shownProjects.map { key ->
        val mine = sessions.filter { it.project == key }
        FlowProject(key, names[key].orEmpty(), totals[key]?.takeIf { it > 0 } ?: mine.sumOf { it.row.totalTokens }, mine.firstOrNull { it.live }?.row?.display?.client)
    }

    // In the order of the sessions they lead to, so a device moves only when a session does.
    val liveDevices = sessions.flatMap { it.busy }
    // Those that only did a part of the work shown come next, ahead of ones that have nothing to do with it.
    val involved = (liveDevices + sessions.flatMap { it.devices } + sessions.flatMap { session -> session.helpers.mapNotNull { it.device } }).distinct()
    val shownDevices = devices.sortedWith(compareBy<DeviceUsage>({ device -> involved.indexOf(device.id).let { if (it < 0) Int.MAX_VALUE else it } }, { it.stale }).thenByDescending { it.periods["today"]?.totalTokens ?: 0 })
        .take(FlowTierSize).map { FlowDevice(it, it.id in liveDevices) }

    val links = buildList {
        for (device in shownDevices) for (project in projects) {
            val mine = sessions.filter { it.project == project.key && device.device.id in it.devices }
            // Only its own work lights the line; a session kept busy by another computer doesn't run here.
            val running = mine.firstOrNull { device.device.id in it.running }
            if (mine.isNotEmpty() || used[device.device.id]?.containsKey(project.key) == true) {
                add(FlowLink("device:${device.device.id}", "project:${project.key}", (running ?: mine.firstOrNull())?.row?.display?.client, running != null))
            }
        }
        sessions.forEach { add(FlowLink("project:${it.project}", "session:${it.row.key}", it.row.display.client, it.live)) }
        sessions.filter { it.helpers.isNotEmpty() }.forEach { session ->
            add(FlowLink("session:${session.row.key}", "helpers:${session.row.key}", session.row.display.client, session.helpers.any { it.live }))
        }
    }
    return LiveFlow(shownDevices, projects, sessions, links, devices.size, current.count { it.second == SessionActivityState.Running }, current.size,
        devices.associate { it.id to it.hostname.ifBlank { it.id } }, ended.map { it.flowKey() })
}
