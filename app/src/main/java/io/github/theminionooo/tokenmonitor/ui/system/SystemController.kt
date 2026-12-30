package io.github.theminionooo.tokenmonitor.ui.system

import io.github.theminionooo.tokenmonitor.domain.SystemAnswer
import io.github.theminionooo.tokenmonitor.domain.SystemHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What stops the page from showing readings. */
internal enum class SystemProblem { Unsupported, NeedsSecret, Unreachable }

internal data class SystemState(
    /** False until the Hub has answered once. */
    val loaded: Boolean = false,
    val problem: SystemProblem? = null,
    /** The computers in the Hub's last answer. One that stopped sharing leaves it after 45 seconds. */
    val sharing: Set<String> = emptySet(),
    val history: SystemHistory = SystemHistory(),
    /** Set while paused: the moment the page stands still at. */
    val pausedAt: Long? = null,
)

internal class SystemActions(val pause: (Boolean) -> Unit = {}, val refresh: () -> Unit = {})

/** Asks the Hub while a page shows the answer, and never otherwise. */
internal class SystemController(
    private val scope: CoroutineScope,
    private val read: suspend () -> SystemAnswer,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(SystemState())
    val state: StateFlow<SystemState> = _state.asStateFlow()
    private var visible = false
    private var hub: String? = null
    private var job: Job? = null

    /** [source] names the Hub, so another one starts with an empty page. */
    fun setVisible(next: Boolean, source: String?) {
        if (source != hub) {
            stop()
            hub = source
            _state.value = SystemState()
        }
        visible = next
        // Leaving the page ends a pause, or it would come back with an old picture.
        if (!next) _state.value = _state.value.copy(pausedAt = null)
        run()
    }

    fun setPaused(paused: Boolean) {
        _state.value = _state.value.copy(pausedAt = if (paused) clock() else null)
        run()
    }

    fun refresh() {
        if (_state.value.pausedAt != null) return
        stop()
        run()
    }

    private fun stop() {
        job?.cancel()
        job = null
    }

    private fun run() {
        if (!visible || _state.value.pausedAt != null) return stop()
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                val answer = read()
                apply(answer)
                delay(when (answer) {
                    is SystemAnswer.Readings -> ASK_MS
                    SystemAnswer.Unreachable -> ASK_MS
                    // Neither changes by itself while the page is open.
                    SystemAnswer.Unsupported, SystemAnswer.NeedsSecret -> RARELY_MS
                })
            }
        }
    }

    private fun apply(answer: SystemAnswer) {
        val now = _state.value
        _state.value = when (answer) {
            is SystemAnswer.Readings -> now.copy(loaded = true, problem = null, sharing = answer.rows.mapTo(LinkedHashSet()) { it.deviceId }, history = now.history.plus(answer.rows))
            SystemAnswer.Unsupported -> SystemState(loaded = true, problem = SystemProblem.Unsupported)
            SystemAnswer.NeedsSecret -> SystemState(loaded = true, problem = SystemProblem.NeedsSecret)
            // The last readings stay, and their age says how old they are.
            SystemAnswer.Unreachable -> now.copy(problem = SystemProblem.Unreachable)
        }
    }

    companion object {
        const val ASK_MS = 5_000L
        const val RARELY_MS = 60_000L
    }
}
