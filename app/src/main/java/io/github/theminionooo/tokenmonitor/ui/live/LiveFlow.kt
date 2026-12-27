package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.ui.SessionActivityState
import io.github.theminionooo.tokenmonitor.ui.SessionRow
import io.github.theminionooo.tokenmonitor.ui.sessionRowActivity

/** What each tier shows at most, so a phone-width row keeps readable cards. */
internal const val FlowTierSize = 3

internal data class FlowDevice(val device: DeviceUsage, val live: Boolean)

/** [name] is blank for sessions without a project. */
internal data class FlowProject(val key: String, val name: String, val tokens: Long, val liveTool: String?)

/** [devices] are the ids of the devices it runs on, when the Hub says so. */
internal data class FlowSession(val row: SessionRow, val state: SessionActivityState, val project: String, val devices: Set<String>) {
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

/** [rows] are Home's grouped sessions, newest first. Running work comes first in every tier. */
internal fun liveFlow(rows: List<SessionRow>, devices: List<DeviceUsage>, now: Long): LiveFlow {
    val todayKeys = devices.flatMapTo(HashSet()) { device -> device.periods["today"]?.sessions.orEmpty().map { it.key() } }
    val current = rows.map { it to sessionRowActivity(it, now) }.filter { (row, state) ->
        state == SessionActivityState.Running || state == SessionActivityState.Waiting || row.sessions.any { it.key() in todayKeys }
    }.sortedBy { (_, state) -> when (state) { SessionActivityState.Running -> 0; SessionActivityState.Waiting -> 1; else -> 2 } }
    val owners = sessionOwners(devices)
    val sessions = current.take(FlowTierSize).map { (row, state) ->
        FlowSession(row, state, row.display.projectLabel.projectKey(), row.sessions.mapNotNull { owners[it.key()] }.toSet())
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

    val liveDevices = sessions.filter { it.live }.flatMapTo(HashSet()) { it.devices }
    val shownDevices = devices.sortedWith(compareBy<DeviceUsage>({ it.id !in liveDevices }, { it.stale }).thenByDescending { it.periods["today"]?.totalTokens ?: 0 })
        .take(FlowTierSize).map { FlowDevice(it, it.id in liveDevices) }

    val links = buildList {
        for (device in shownDevices) for (project in projects) {
            val mine = sessions.filter { it.project == project.key && device.device.id in it.devices }
            val running = mine.firstOrNull { it.live }
            if (mine.isNotEmpty() || used[device.device.id]?.containsKey(project.key) == true) {
                add(FlowLink("device:${device.device.id}", "project:${project.key}", (running ?: mine.firstOrNull())?.row?.display?.client, running != null))
            }
        }
        sessions.forEach { add(FlowLink("project:${it.project}", "session:${it.row.key}", it.row.display.client, it.live)) }
    }
    return LiveFlow(shownDevices, projects, sessions, links, devices.size, current.count { it.second == SessionActivityState.Running }, current.size)
}
