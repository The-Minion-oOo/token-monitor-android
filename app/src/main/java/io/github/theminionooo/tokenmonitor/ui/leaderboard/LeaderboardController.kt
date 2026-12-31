package io.github.theminionooo.tokenmonitor.ui.leaderboard

import android.content.Context
import androidx.core.content.edit
import io.github.theminionooo.tokenmonitor.data.network.LeaderboardClient
import io.github.theminionooo.tokenmonitor.data.network.LeaderboardException
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPage
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardProfile
import io.github.theminionooo.tokenmonitor.domain.LeaderboardRow
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.domain.ReplayTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class LeaderboardScope { Everyone, Near, Following }
internal enum class LeaderboardProblem { Offline, Busy, Gone }

internal data class LeaderboardProfileState(
    val person: LeaderboardPerson,
    /** The profile's own choice. It starts as the list's and leaves that one alone. */
    val period: LeaderboardPeriod = LeaderboardPeriod.Month,
    val profile: LeaderboardProfile? = null,
    /** The places right above and below in each period looked at so far, for the distance to each. */
    val neighbours: Map<LeaderboardPeriod, List<LeaderboardRow>> = emptyMap(),
    val problem: LeaderboardProblem? = null,
)

/** Rank trends of the people the list showed when it was opened. */
internal data class LeaderboardReplayState(
    val period: LeaderboardPeriod,
    val sort: LeaderboardSort,
    val people: List<Long>,
    /** What each sorting has answered so far, so switching back asks for nothing. */
    val tracks: Map<LeaderboardSort, List<ReplayTrack>> = emptyMap(),
    val problem: LeaderboardProblem? = null,
)

internal data class LeaderboardState(
    /** Nothing is requested until this is on. */
    val allowed: Boolean = false,
    /** The profile this phone's user picked as their own. Kept on the phone only. */
    val me: LeaderboardPerson? = null,
    val following: Set<Long> = emptySet(),
    val scope: LeaderboardScope = LeaderboardScope.Everyone,
    val period: LeaderboardPeriod = LeaderboardPeriod.Month,
    val sort: LeaderboardSort = LeaderboardSort.Tokens,
    val loading: Boolean = false,
    val rows: List<LeaderboardRow> = emptyList(),
    val mine: LeaderboardRow? = null,
    val people: Int = 0,
    val builtAt: Long = 0,
    /** False until an answer for the current choices has arrived. */
    val loaded: Boolean = false,
    val more: Boolean = false,
    /** Set while the next page loads, rather than the ranking itself. */
    val paging: Boolean = false,
    val problem: LeaderboardProblem? = null,
    val moreProblem: LeaderboardProblem? = null,
    val query: String? = null,
    val searchProblem: LeaderboardProblem? = null,
    val found: List<LeaderboardPerson>? = null,
    val profile: LeaderboardProfileState? = null,
    val replay: LeaderboardReplayState? = null,
)

/** What the leaderboard remembers on this phone: the permission, the picked profile and the follow list. */
internal interface LeaderboardMemory {
    fun load(): LeaderboardState
    fun save(state: LeaderboardState)
}

internal class LeaderboardStore(context: Context) : LeaderboardMemory {
    private val saved = context.getSharedPreferences("leaderboard", Context.MODE_PRIVATE)

    override fun load() = LeaderboardState(
        allowed = saved.getBoolean("allowed", false),
        me = saved.getLong("me", 0).takeIf { it > 0 }?.let { LeaderboardPerson(it, saved.getString("me_login", "").orEmpty(), saved.getString("me_name", "").orEmpty()) },
        following = saved.getString("following", "").orEmpty().split(',').mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0 } }.take(LeaderboardClient.MAX_IDS).toSet(),
    )

    override fun save(state: LeaderboardState) = saved.edit {
        putBoolean("allowed", state.allowed)
        putLong("me", state.me?.id ?: 0)
        putString("me_login", state.me?.login)
        putString("me_name", state.me?.name)
        putString("following", state.following.joinToString(","))
    }
}

/** Loads the ranking while its page is open. Every request starts here, so [LeaderboardState.allowed] is checked in one place. */
internal class LeaderboardController(
    private val scope: CoroutineScope,
    private val store: LeaderboardMemory,
    private val client: LeaderboardClient = LeaderboardClient(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(store.load())
    val state: StateFlow<LeaderboardState> = _state.asStateFlow()
    private var visible = false
    private var loadedAt = 0L
    private var version = 0L
    /** Where the next page starts. The service leaves some places out of a page, so counting rows would ask for the same page again. */
    private var nextOffset = 0
    /** The list asked for its next page while the app was in the background. */
    private var wantsMore = false
    private var boardJob: Job? = null
    private var profileJob: Job? = null
    private var neighboursJob: Job? = null
    private var searchJob: Job? = null
    private var replayJob: Job? = null

    fun setVisible(value: Boolean) {
        if (visible == value) return
        visible = value
        if (value) {
            if (!_state.value.loaded || now() - loadedAt > FRESH_MS) reload() else if (wantsMore) loadMore()
            // Leaving the page stopped a profile or search that was still loading.
            val left = _state.value
            left.profile?.let { if (it.profile == null) openProfile(it.person) else loadNeighbours() }
            if (!left.query.isNullOrBlank() && left.found == null && left.searchProblem == null) search(left.query)
            loadReplay()
        }
        else listOf(boardJob, profileJob, neighboursJob, searchJob, replayJob).forEach { it?.cancel() }.also { _state.update { it.copy(loading = false, paging = false) } }
    }

    fun allow() {
        change { copy(allowed = true) }
        reload()
    }

    /** Hiding the page takes the permission back, so showing it again asks again. */
    fun forbid() {
        listOf(boardJob, profileJob, neighboursJob, searchJob, replayJob).forEach { it?.cancel() }
        change { LeaderboardState(allowed = false, me = me, following = following) }
    }

    fun choose(scope: LeaderboardScope = _state.value.scope, period: LeaderboardPeriod = _state.value.period, sort: LeaderboardSort = _state.value.sort) {
        val current = _state.value
        if (scope == current.scope && period == current.period && sort == current.sort) return
        _state.update { it.copy(scope = scope, period = period, sort = sort, rows = emptyList(), mine = null, loaded = false, more = false, moreProblem = null) }
        reload()
    }

    fun reload() {
        val asked = _state.value
        if (!asked.allowed || !visible) return
        boardJob?.cancel()
        wantsMore = false
        _state.update { it.copy(loading = true, paging = false, problem = null, moreProblem = null) }
        boardJob = launchLoad(onProblem = { problem -> _state.update { it.copy(loading = false, problem = problem) } }) {
            coroutineScope {
                val me = asked.me?.id
                // A refresh keeps the pages already read, so the list stays where it was scrolled to.
                val until = if (asked.loaded && asked.scope == LeaderboardScope.Everyone) nextOffset.coerceIn(PAGE, REFRESH_PAGES * PAGE) else PAGE
                val page = when (asked.scope) {
                    LeaderboardScope.Everyone -> ranking(asked.period, asked.sort, me, until)
                    LeaderboardScope.Near -> if (me == null) null else try {
                        client.board(asked.period, asked.sort, near = me)
                    } catch (error: LeaderboardException) {
                        // Not ranked in this period is an answer, not a failure.
                        if (error.status == 404) null else throw error
                    }
                    LeaderboardScope.Following -> if (asked.following.isEmpty()) null else client.people(asked.following, asked.period, asked.sort)
                }
                val own = if (me == null || asked.scope != LeaderboardScope.Everyone) null
                    else if (page?.around != null) page.around.firstOrNull { it.person.id == me }
                    else attempt { client.people(listOf(me), asked.period, asked.sort).rows.firstOrNull() }
                loadedAt = now()
                version = page?.version ?: 0
                nextOffset = until
                _state.update {
                    it.copy(
                        loading = false, loaded = true, rows = page?.rows.orEmpty(), mine = own, people = page?.people ?: it.people, builtAt = page?.builtAt ?: it.builtAt,
                        more = asked.scope == LeaderboardScope.Everyone && page != null && until < minOf(page.people, MAX_PAGES * PAGE),
                    )
                }
            }
        }
    }

    /** The ranking down to [until], from one publication. The first page brings the picked person's own place along. */
    private suspend fun ranking(period: LeaderboardPeriod, sort: LeaderboardSort, me: Long?, until: Int, fresh: Boolean = false): LeaderboardPage {
        suspend fun read(fresh: Boolean) = buildList {
            var offset = 0
            while (offset < until) {
                val limit = if (until - offset >= 2 * PAGE) 2 * PAGE else null
                val around = me.takeIf { offset == 0 }
                val page = try {
                    client.board(period, sort, offset, fresh = fresh, around = around, limit = limit)
                } catch (error: LeaderboardException) {
                    // The extra place must not take the ranking down with it.
                    if (around == null || error.status != 500) throw error
                    client.board(period, sort, offset, fresh = fresh, limit = limit)
                }
                add(page)
                // An older service sends one page whatever it is asked for.
                offset += if (limit != null && page.limit == limit) limit else PAGE
            }
        }
        val pages = if (fresh) read(true) else read(false).let { pages -> if (pages.all { it.version == pages.first().version }) pages else read(true) }
        return pages.last().copy(rows = pages.flatMap { it.rows }.distinctBy { it.person.id }, around = pages.first().around)
    }

    fun loadMore() {
        val asked = _state.value
        if (!asked.allowed || !asked.more || asked.loading) return
        wantsMore = !visible
        if (!visible) return
        _state.update { it.copy(loading = true, paging = true, moreProblem = null) }
        boardJob = launchLoad(onProblem = { problem -> _state.update { it.copy(loading = false, paging = false, moreProblem = problem) } }) {
            val page = client.board(asked.period, asked.sort, offset = nextOffset)
            // A new ranking comes out every minute, and its pages don't fit the ones already shown. Read them all again.
            val again = page.version != version
            val last = if (again) ranking(asked.period, asked.sort, null, nextOffset + PAGE, fresh = true) else page
            version = last.version
            nextOffset += PAGE
            _state.update { current ->
                val rows = ((if (again) emptyList() else current.rows) + last.rows).distinctBy { it.person.id }
                current.copy(loading = false, paging = false, rows = rows, people = last.people, builtAt = last.builtAt, more = nextOffset < minOf(last.people, MAX_PAGES * PAGE))
            }
        }
    }

    fun search(query: String?) {
        searchJob?.cancel()
        _state.update { it.copy(query = query?.take(40), found = null, searchProblem = null) }
        val text = query?.trim().orEmpty()
        if (text.isEmpty() || !_state.value.allowed || !visible) return
        searchJob = launchLoad(onProblem = { problem -> _state.update { it.copy(searchProblem = problem) } }) {
            delay(SEARCH_PAUSE_MS)
            val found = client.search(text)
            _state.update { it.copy(found = found) }
        }
    }

    fun openProfile(person: LeaderboardPerson) {
        val asked = _state.value
        if (!asked.allowed || !visible) return
        profileJob?.cancel()
        // Trying the same person again keeps the period picked there.
        val period = asked.profile?.takeIf { it.person.id == person.id }?.period ?: asked.period
        _state.update { it.copy(profile = LeaderboardProfileState(person, period)) }
        loadNeighbours()
        profileJob = launchLoad(onProblem = { problem -> changeProfile(person) { copy(problem = problem) } }) {
            val profile = client.profile(person.id)
            changeProfile(person) { copy(person = profile.person, profile = profile) }
        }
    }

    /** The profile already holds every period's standing, so only the places around it are asked for. */
    fun chooseProfilePeriod(period: LeaderboardPeriod) {
        val shown = _state.value.profile ?: return
        if (shown.period == period) return
        changeProfile(shown.person) { copy(period = period) }
        loadNeighbours()
    }

    private fun loadNeighbours() {
        neighboursJob?.cancel()
        val asked = _state.value
        val shown = asked.profile ?: return
        val unranked = shown.profile != null && shown.profile.standings[asked.sort]?.get(shown.period) == null
        if (!asked.allowed || !visible || unranked || shown.period in shown.neighbours) return
        neighboursJob = scope.launch {
            val rows = attempt { client.board(shown.period, asked.sort, near = shown.person.id).rows } ?: return@launch
            changeProfile(shown.person) { copy(neighbours = neighbours + (shown.period to rows)) }
        }
    }

    /** Nothing happens once another profile is open. */
    private fun changeProfile(person: LeaderboardPerson, change: LeaderboardProfileState.() -> LeaderboardProfileState) =
        _state.update { if (it.profile?.person?.id == person.id) it.copy(profile = it.profile.change()) else it }

    fun closeProfile() {
        profileJob?.cancel()
        neighboursJob?.cancel()
        _state.update { it.copy(profile = null) }
    }

    fun openReplay() {
        val asked = _state.value
        if (!asked.allowed || !asked.period.hasTrend || asked.rows.isEmpty()) return
        _state.update { it.copy(replay = LeaderboardReplayState(asked.period, asked.sort, asked.rows.take(LeaderboardClient.MAX_REPLAY).map { row -> row.person.id })) }
        loadReplay()
    }

    /** The replay's own choice, which leaves the list's alone. Choosing the same one again retries it. */
    fun chooseReplaySort(sort: LeaderboardSort) {
        _state.update { it.copy(replay = it.replay?.copy(sort = sort, problem = null)) }
        loadReplay()
    }

    fun closeReplay() {
        replayJob?.cancel()
        _state.update { it.copy(replay = null) }
    }

    private fun loadReplay() {
        replayJob?.cancel()
        val asked = _state.value
        val replay = asked.replay ?: return
        if (!asked.allowed || !visible || replay.sort in replay.tracks) return
        replayJob = launchLoad(onProblem = { problem -> _state.update { it.copy(replay = it.replay?.copy(problem = problem)) } }) {
            val tracks = client.replay(replay.people, replay.period, replay.sort)
            _state.update { it.copy(replay = it.replay?.let { open -> open.copy(tracks = open.tracks + (replay.sort to tracks), problem = null) }) }
        }
    }

    fun setMe(person: LeaderboardPerson?) {
        change { copy(me = person, mine = null) }
        reload()
    }

    fun follow(id: Long, following: Boolean) {
        change { copy(following = if (following) (this.following + id).take(LeaderboardClient.MAX_IDS).toSet() else this.following - id) }
        if (_state.value.scope == LeaderboardScope.Following) reload()
    }

    private fun change(block: LeaderboardState.() -> LeaderboardState) {
        _state.update(block)
        store.save(_state.value)
    }

    private fun launchLoad(onProblem: (LeaderboardProblem) -> Unit, block: suspend () -> Unit): Job = scope.launch {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: LeaderboardException) {
            // A stopped request can still end in its own error, which must not cover a newer answer.
            currentCoroutineContext().ensureActive()
            onProblem(when (error.status) { 404 -> LeaderboardProblem.Gone; 429, 503 -> LeaderboardProblem.Busy; else -> LeaderboardProblem.Offline })
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            onProblem(LeaderboardProblem.Offline)
        }
    }

    /** For the extras around a page, which must not take the page down with them. */
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        null
    }

    private companion object {
        /** The service rebuilds its lists every minute. */
        const val FRESH_MS = 60_000L
        const val SEARCH_PAUSE_MS = 350L
        /** How many rows the service sends at a time. */
        const val PAGE = 50
        /** The first thousand places; further down, search and Near you find a person. */
        const val MAX_PAGES = 20
        /** A refresh reads at most this many pages again. */
        const val REFRESH_PAGES = 5
    }
}
