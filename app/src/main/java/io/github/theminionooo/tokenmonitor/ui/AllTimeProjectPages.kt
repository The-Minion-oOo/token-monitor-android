package io.github.theminionooo.tokenmonitor.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.domain.HubStats
import io.github.theminionooo.tokenmonitor.domain.ProjectPublication
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.projectPublications
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A device publishes new pages with every upload, and all-time totals barely move in that time. */
private const val PROJECT_PAGES_REFRESH_MS = 5 * 60_000L

/** Says when a device's pages are worth reading again: after a change, not too often, and later after each failure. */
internal class ProjectPageSchedule {
    private class Entry(var revision: String = "", var nextAt: Long = 0, var failures: Int = 0)
    private val entries = mutableMapOf<String, Entry>()

    fun due(publications: List<ProjectPublication>, now: Long): List<ProjectPublication> = publications.filter { (wait(it, now) ?: return@filter false) <= 0 }

    /** How long until the next read is due, or null while nothing changed. */
    fun next(publications: List<ProjectPublication>, now: Long): Long? = publications.mapNotNull { wait(it, now) }.minOrNull()

    fun record(asked: List<ProjectPublication>, read: Set<String>, now: Long) = asked.forEach { publication ->
        val entry = entries.getOrPut(publication.deviceId, ::Entry)
        if (publication.deviceId in read) {
            entry.revision = publication.revision
            entry.failures = 0
            entry.nextAt = now + PROJECT_PAGES_REFRESH_MS
        } else {
            entry.nextAt = now + retryAfter[entry.failures.coerceAtMost(retryAfter.lastIndex)]
            entry.failures++
        }
    }

    private fun wait(publication: ProjectPublication, now: Long): Long? {
        val entry = entries[publication.deviceId] ?: return 0
        return if (entry.revision == publication.revision) null else entry.nextAt - now
    }

    private companion object { val retryAfter = listOf(2_000L, 10_000L, 30_000L, 60_000L, PROJECT_PAGES_REFRESH_MS) }
}

/** All-time projects by device, read only while [active]: they are the largest answer the Hub has. */
@Composable
internal fun rememberAllTimeProjects(
    state: HubRepositoryState,
    active: Boolean,
    read: suspend (List<ProjectPublication>) -> Map<String, List<ProjectUsage>>,
): Map<String, List<ProjectUsage>> {
    var held by remember(state.activeProfileId, state.activeUrl) { mutableStateOf(emptyMap<String, List<ProjectUsage>>()) }
    val schedule = remember(state.activeProfileId, state.activeUrl) { ProjectPageSchedule() }
    val latest = remember { mutableStateOf<HubStats?>(null) }
    latest.value = state.snapshot?.stats
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(state.activeProfileId, state.activeUrl, state.streamActive, active) {
        if (!active || !state.streamActive) return@LaunchedEffect
        while (true) {
            val publications = latest.value?.projectPublications().orEmpty()
            val due = schedule.due(publications, SystemClock.elapsedRealtime())
            if (due.isNotEmpty()) {
                val fresh = currentRead(due)
                schedule.record(due, fresh.keys, SystemClock.elapsedRealtime())
                held = held + fresh
            }
            // Sleeps until something is due or a device publishes; a device in its waiting time keeps waiting.
            val changed = snapshotFlow { latest.value?.projectPublications().orEmpty() }
            val wait = schedule.next(publications, SystemClock.elapsedRealtime())
            if (wait == null) changed.first { it != publications }
            else withTimeoutOrNull(wait.coerceAtLeast(500)) { changed.first { now -> schedule.due(now, SystemClock.elapsedRealtime()).isNotEmpty() } }
        }
    }
    return held
}
