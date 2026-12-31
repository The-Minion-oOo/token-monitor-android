package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubMoveProblem
import io.github.theminionooo.tokenmonitor.data.network.HubDiscovery
import java.net.URI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the page says about a Hub that stopped answering at its saved home address. */
internal data class HubMove(
    /** Hubs that answered elsewhere on the approved home network. None of them has been sent anything. */
    val found: List<String> = emptyList(),
    val checking: String? = null,
    val problem: String? = null,
    /** The new address of a Hub that proved itself and was switched to without a question. */
    val moved: String? = null,
) {
    val shown: Boolean get() = found.isNotEmpty() || checking != null || problem != null || moved != null
}

internal class HubMoveActions(val use: (String) -> Unit = {}, val dismiss: () -> Unit = {})

internal val LocalHubMove = compositionLocalOf { HubMove() }
internal val LocalHubMoveActions = compositionLocalOf { HubMoveActions() }

/**
 * Looks for a Hub that got another home address. A Hub that proves it knows the secret is used right away; with any
 * other one a person decides, because the secret must not go to a computer that only says it is a Hub. It searches only while the dashboard is
 * open, no saved address answers and the phone is on the home network those addresses were approved for.
 */
internal class HubMoveController(
    private val scope: CoroutineScope,
    /** The saved home addresses that were approved for the network the phone is on now. */
    private val home: suspend () -> List<String>,
    /** Hubs on this network, without sending the secret. */
    private val search: suspend (List<String>) -> List<String>,
    /** The Hub that proved it knows the secret, still without sending it. */
    private val prove: suspend (List<String>) -> String?,
    /** Sends the secret to one address and saves it when that works. Returns what went wrong. */
    private val move: suspend (String) -> HubMoveProblem?,
    private val afterCheck: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(HubMove())
    val state: StateFlow<HubMove> = _state.asStateFlow()
    private var hub: String? = null
    private var visible = false
    private var searchedAt: Long? = null
    private val declined = mutableSetOf<String>()
    private var searching: Job? = null
    private var checking: Job? = null

    /** [lost] while no saved address answers, [live] once one does again. */
    fun update(source: String?, visible: Boolean, lost: Boolean, live: Boolean) {
        if (source != hub) {
            hub = source
            checking?.cancel()
            reset()
        }
        // Coming back to the app may offer an address again that was declined before.
        if (visible && !this.visible) declined.clear()
        this.visible = visible
        if (live && checking?.isActive != true) _state.value.moved.let { moved -> reset(); _state.value = HubMove(moved = moved) }
        if (visible && lost && checking?.isActive != true) look() else stopLooking()
    }

    fun use(address: String) {
        if (address !in _state.value.found || checking?.isActive == true) return
        stopLooking()
        check(address, _state.value.found, asked = true)
    }

    private fun check(address: String, found: List<String>, asked: Boolean) {
        _state.value = HubMove(found = found, checking = address)
        checking = scope.launch {
            val problem = move(address)
            if (problem == null) {
                reset()
                if (!asked) _state.value = HubMove(moved = address)
            } else {
                if (!problem.retry) declined += address
                // Nobody chose this address, so there is no failed choice to report. The question is still open.
                _state.value = HubMove(found = if (problem.retry) found else found - address, problem = problem.message.takeIf { asked })
            }
            checking = null
            afterCheck()
        }
    }

    fun dismiss() {
        if (checking?.isActive == true) return
        declined += _state.value.found
        _state.value = HubMove()
    }

    private fun reset() {
        stopLooking()
        declined.clear()
        searchedAt = null
        _state.value = HubMove()
    }

    private fun stopLooking() {
        searching?.cancel()
        searching = null
    }

    private fun look() {
        if (searching?.isActive == true) return
        searching = scope.launch {
            while (isActive) {
                val wait = searchedAt?.let { it + SEARCH_EVERY_MS - clock() } ?: 0L
                // A clock that was set back must not hold the next search for hours.
                if (wait > 0) { delay(wait.coerceAtMost(SEARCH_EVERY_MS)); continue }
                val here = home()
                if (here.isEmpty()) { delay(NETWORK_CHECK_MS); continue }
                val found = search(here) - declined
                // Only a finished search counts, so turning the phone doesn't put the next one off.
                searchedAt = clock()
                if (found.isEmpty()) continue
                val proven = prove(found)
                if (proven == null) _state.value = HubMove(found = found) else {
                    check(proven, found, asked = false)
                    return@launch
                }
            }
        }
    }

    companion object {
        const val SEARCH_EVERY_MS = 10 * 60_000L
        /** How soon arriving at home is noticed. */
        const val NETWORK_CHECK_MS = 15_000L
    }
}

/** The address as the desktop shows it, without what is the same for every Hub. */
internal fun shortHubAddress(url: String): String = runCatching {
    val uri = URI(url)
    if (uri.port == -1 || uri.port == HubDiscovery.defaultPort) uri.host else "${uri.host}:${uri.port}"
}.getOrNull() ?: url

/** Above the saved data: where the Hub may be now, and the button that tries it. */
@Composable
internal fun HubMovedNotice(modifier: Modifier = Modifier) {
    val move = LocalHubMove.current
    val actions = LocalHubMoveActions.current
    if (!move.shown) return
    Surface(color = Overlay, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, StrongLine), modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        val close = move.found.isEmpty() && move.checking == null
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = if (close) 2.dp else 10.dp, bottom = if (move.checking != null) 10.dp else 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (move.checking != null) CircularProgressIndicator(Modifier.size(16.dp), color = Accent, strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.settings_connection), contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        move.checking != null -> appText(R.string.hub_moved_checking, "Checking %1\$s…", shortHubAddress(move.checking))
                        move.problem != null -> "${move.problem} ${appText(R.string.hub_moved_unchanged, "Nothing was changed.")}"
                        move.moved != null -> appText(R.string.hub_moved_done, "Your Hub moved to %1\$s. The address was updated.", shortHubAddress(move.moved))
                        move.found.size == 1 -> appText(R.string.hub_moved_to, "Your Hub may have moved to %1\$s", shortHubAddress(move.found.single()))
                        else -> appText(R.string.hub_moved_several, "More than one Hub answers on this network. Which one is yours?")
                    },
                    color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                if (close) TextButton(onClick = actions.dismiss) { Text(appText(R.string.ui_close_bbfa7, "Close"), color = Muted) }
            }
            if (move.checking == null && !close) {
                val use = appText(R.string.hub_moved_use, "Use it")
                // The addresses stay next to their own button when there is a choice to make.
                if (move.found.size > 1 || move.problem != null) move.found.forEach { address ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(shortHubAddress(address), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { actions.use(address) }) { Text(use, color = Accent) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = actions.dismiss) {
                        Text(appText(R.string.board_not_now, "Not now"), color = Muted)
                    }
                    if (move.found.size == 1 && move.problem == null) TextButton(onClick = { actions.use(move.found.single()) }) { Text(use, color = Accent) }
                }
            }
        }
    }
}
