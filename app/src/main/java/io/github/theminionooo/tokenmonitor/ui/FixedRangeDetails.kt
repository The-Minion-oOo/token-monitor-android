package io.github.theminionooo.tokenmonitor.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.HubStats
import io.github.theminionooo.tokenmonitor.domain.fixedRangePublications

/** Completed days rarely change, so a long-open range only has to pick up a revised one now and then. */
private const val FIXED_RANGE_REFRESH_MS = 5 * 60_000L

/**
 * Every upload withdraws a device's published index until the desktop sends its replacement. The last
 * verified index stays in use across that gap; [DashboardPeriod.withFixedRangeAttribution] brings its
 * unfinished day up to date from the live stats.
 */
@Composable
internal fun rememberFixedRanges(
    state: HubRepositoryState,
    active: Boolean,
    read: suspend (List<FixedRangePublication>) -> Map<FixedRangePublication, List<FixedRangeTotals>>,
): Map<FixedRangePublication, List<FixedRangeTotals>> {
    var held by remember(state.activeProfileId, state.activeUrl) {
        mutableStateOf(emptyMap<FixedRangePublication, List<FixedRangeTotals>>())
    }
    val latest = remember { mutableStateOf<HubStats?>(null, referentialEqualityPolicy()) }
    latest.value = state.snapshot?.stats
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(state.activeProfileId, state.activeUrl, active) {
        if (!active) return@LaunchedEffect
        val readAt = mutableMapOf<String, Long>()
        // A new upload waits for the current read instead of cancelling it.
        snapshotFlow { latest.value?.fixedRangePublications().orEmpty() }.collect { publications ->
            val devices = latest.value?.devices.orEmpty().associateBy { it.id }
            val now = SystemClock.elapsedRealtime()
            val needed = publications.filter { publication ->
                val device = devices[publication.deviceId] ?: return@filter false
                val expired = readAt[publication.deviceId]?.let { now - it >= FIXED_RANGE_REFRESH_MS } ?: true
                held.needsFixedRange(device, publication, expired)
            }
            if (needed.isEmpty()) return@collect
            val fresh = currentRead(needed)
            if (fresh.isEmpty()) return@collect
            val replaced = fresh.keys.map { it.deviceId }.toSet()
            replaced.forEach { readAt[it] = now }
            held = held.filterKeys { it.deviceId in devices && it.deviceId !in replaced } + fresh
        }
    }
    return held
}
