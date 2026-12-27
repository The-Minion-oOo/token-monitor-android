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

/** A device publishes new pages with every upload, and all-time totals barely move in that time. */
private const val PROJECT_PAGES_REFRESH_MS = 5 * 60_000L

/** All-time projects by device, read only while [active]: they are the largest answer the Hub has. */
@Composable
internal fun rememberAllTimeProjects(
    state: HubRepositoryState,
    active: Boolean,
    read: suspend (List<ProjectPublication>) -> Map<String, List<ProjectUsage>>,
): Map<String, List<ProjectUsage>> {
    var held by remember(state.activeProfileId, state.activeUrl) { mutableStateOf(emptyMap<String, List<ProjectUsage>>()) }
    val readAt = remember(state.activeProfileId, state.activeUrl) { mutableMapOf<String, Long>() }
    val latest = remember { mutableStateOf<HubStats?>(null) }
    latest.value = state.snapshot?.stats
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(state.activeProfileId, state.activeUrl, state.streamActive, active) {
        if (!active || !state.streamActive) return@LaunchedEffect
        // A new upload waits for the current read instead of cancelling it.
        snapshotFlow { latest.value?.projectPublications().orEmpty() }.collect { publications ->
            val now = SystemClock.elapsedRealtime()
            val needed = publications.filter { publication -> readAt[publication.deviceId]?.let { now - it >= PROJECT_PAGES_REFRESH_MS } ?: true }
            if (needed.isEmpty()) return@collect
            val fresh = currentRead(needed)
            fresh.keys.forEach { readAt[it] = now }
            held = held + fresh
        }
    }
    return held
}
