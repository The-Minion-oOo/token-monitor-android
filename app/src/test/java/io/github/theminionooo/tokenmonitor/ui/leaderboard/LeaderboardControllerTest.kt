package io.github.theminionooo.tokenmonitor.ui.leaderboard

import io.github.theminionooo.tokenmonitor.data.network.LeaderboardClient
import io.github.theminionooo.tokenmonitor.domain.LeaderboardParser
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderboardControllerTest {
    private val requests = CopyOnWriteArrayList<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var answer: (String) -> Pair<Int, String> = { 200 to page(1..50) }

    private class Memory(var state: LeaderboardState = LeaderboardState()) : LeaderboardMemory {
        override fun load() = state
        override fun save(state: LeaderboardState) { this.state = state }
    }

    private inner class Connection(private val address: String) : HttpURLConnection(URL(address)) {
        private val reply by lazy { requests += address.substringAfter("/v1/"); answer(address.substringAfter("/v1/")) }
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = reply.first
        override fun getInputStream() = ByteArrayInputStream(reply.second.toByteArray())
    }

    private fun page(ranks: IntRange, version: Int = 1, people: Int = 120) =
        """{"builtAt":1,"version":$version,"people":$people,"rows":[${ranks.joinToString(",") { """{"id":$it,"login":"person-$it","name":"","rank":$it,"tokens":${1000 - it},"cost":1.5,"tools":[{"name":"codex","tokens":5}]}""" }}]}"""

    private fun controller(memory: Memory = Memory(LeaderboardState(allowed = true))) = LeaderboardController(scope, memory, LeaderboardClient { Connection(it) })
    private fun LeaderboardController.until(done: (LeaderboardState) -> Boolean) = runBlocking { withTimeout(5_000) { while (!done(state.value)) delay(5) } }

    @After fun stop() = scope.cancel()

    @Test fun `nothing is requested before the page is allowed`() {
        val memory = Memory()
        val board = controller(memory)
        board.setVisible(true)
        board.reload()
        board.choose(period = LeaderboardPeriod.Day)
        board.search("someone")
        board.openProfile(LeaderboardPerson(4, "person-4", ""))
        board.loadMore()
        board.setMe(LeaderboardPerson(4, "person-4", ""))
        runBlocking { delay(600) }
        assertEquals(emptyList<String>(), requests)
        board.allow()
        board.until { it.loaded }
        assertTrue(memory.state.allowed)
        assertTrue(requests.all { it.startsWith("board?period=day") || it.startsWith("people?ids=4&") })
    }

    @Test fun `hiding the page stops requests and asks again next time`() {
        val memory = Memory(LeaderboardState(allowed = true, following = setOf(7)))
        val board = controller(memory)
        board.setVisible(true)
        board.until { it.loaded }
        board.forbid()
        val before = requests.size
        board.reload()
        board.setVisible(false)
        board.setVisible(true)
        runBlocking { delay(100) }
        assertEquals(before, requests.size)
        assertFalse(memory.state.allowed)
        assertEquals("The follow list survives", setOf(7L), memory.state.following)
    }

    @Test fun `a hidden page requests nothing`() {
        val board = controller()
        board.reload()
        board.search("someone")
        runBlocking { delay(500) }
        assertEquals(emptyList<String>(), requests)
    }

    @Test fun `pages join, and a new ranking in between is read again from the top`() {
        answer = { path -> 200 to if ("offset=50" in path) page(51..100) else page(1..50) }
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        board.loadMore()
        board.until { it.rows.size == 100 }
        assertEquals((1..100).toList(), board.state.value.rows.map { it.rank })
        // The third page belongs to version 2, so every page is read again without the cache.
        answer = { path -> 200 to when { "offset=100" in path -> page(101..120, 2); "offset=50" in path -> page(51..100, 2); else -> page(1..50, 2) } }
        requests.clear()
        board.loadMore()
        board.until { it.rows.size == 120 && !it.loading }
        assertFalse(board.state.value.more)
        assertEquals(3, requests.count { "refresh=1" in it })
    }

    @Test fun `a refresh asks for two pages at once and an older service still fills the list`() {
        fun reply(pairs: Boolean): (String) -> Pair<Int, String> = { path ->
            val from = Regex("offset=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 0
            val size = if (pairs && "limit=100" in path) 100 else 50
            200 to page(from + 1..from + size, people = 400).replace("\"people\":400", "\"people\":400,\"limit\":$size")
        }
        answer = reply(pairs = true)
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        assertFalse("One page needs no larger one", requests.any { "limit=" in it })
        for (size in listOf(100, 150)) { board.loadMore(); board.until { it.rows.size == size && !it.loading } }
        requests.clear()
        board.reload()
        board.until { !it.loading }
        assertEquals(2, requests.size)
        assertEquals((1..150).toList(), board.state.value.rows.map { it.rank })
        answer = reply(pairs = false)
        requests.clear()
        board.reload()
        board.until { !it.loading }
        assertEquals(3, requests.size)
        assertEquals((1..150).toList(), board.state.value.rows.map { it.rank })
    }

    @Test fun `rank trends ask once per sorting, only for a ranking that has them`() {
        answer = { path -> 200 to if ("replay=1" in path) """{"rows":[{"id":1,"login":"ann","history":[["2026-12-01",1,1,1]]}]}""" else page(1..50) }
        val board = controller(Memory(LeaderboardState(allowed = true)))
        board.setVisible(true)
        board.choose(period = LeaderboardPeriod.Week)
        board.until { it.loaded }
        board.openReplay()
        assertNull("The week has no daily ranks", board.state.value.replay)
        board.choose(period = LeaderboardPeriod.All)
        board.until { it.loaded }
        requests.clear()
        board.openReplay()
        board.until { it.replay?.tracks?.size == 1 }
        board.chooseReplaySort(LeaderboardSort.Cost)
        board.until { it.replay?.tracks?.size == 2 }
        board.chooseReplaySort(LeaderboardSort.Tokens)
        board.closeReplay()
        assertEquals(2, requests.size)
        assertTrue(requests.all { it.startsWith("people?replay=1&ids=1,2,3,") && "period=all" in it })
        assertEquals("The list keeps its own sorting", LeaderboardSort.Tokens, board.state.value.sort)
        answer = { 503 to "{}" }
        board.openReplay()
        board.until { it.replay?.problem == LeaderboardProblem.Busy }
    }

    @Test fun `not being ranked near you is an answer and a busy service a problem`() {
        answer = { path -> if ("near=" in path) 404 to "{}" else 200 to page(1..50) }
        val board = controller(Memory(LeaderboardState(allowed = true, me = LeaderboardPerson(900, "me", ""))))
        board.setVisible(true)
        board.until { it.loaded }
        board.choose(scope = LeaderboardScope.Near)
        board.until { it.loaded }
        assertNull(board.state.value.problem)
        assertEquals(0, board.state.value.rows.size)
        answer = { 503 to "{}" }
        board.choose(sort = LeaderboardSort.Cost, scope = LeaderboardScope.Everyone)
        board.until { it.problem != null }
        assertEquals(LeaderboardProblem.Busy, board.state.value.problem)
        answer = { 302 to "" }
        board.reload()
        board.until { it.problem == LeaderboardProblem.Offline }
    }

    @Test fun `other people's names can't garble a row and broken rows are left out`() {
        val rows = LeaderboardParser.page("""{"people":3,"rows":[
            {"id":1,"login":"good-one","name":"Ana\u202Egnp\u0000 \n","rank":1,"tokens":5,"cost":2},
            {"id":2,"login":"bad login","name":"x","rank":2,"tokens":5},{"id":-3,"login":"c","rank":3,"tokens":5},
            {"id":4,"login":"no-rank","tokens":5},{"id":5,"login":"minus","rank":5,"tokens":-1},{"id":1,"login":"twice","rank":6,"tokens":1},"text"]}""").rows
        assertEquals(listOf("Anagnp"), rows.map { it.person.name })
        assertEquals("good-one", rows.single().person.login)
    }

    @Test fun `a profile keeps each ranking apart`() {
        val profile = LeaderboardParser.profile("""{"id":9,"login":"nine","name":"Nine","today":"2026-12-27",
            "periods":{"tokens":{"month":{"rank":4,"tokens":50,"cost":1.5,"people":10}},"cost":{"month":{"rank":7,"tokens":50,"cost":1.5,"people":10}}},
            "tools":[{"name":"claude","tokens":90}],"mixes":{"month":{"tools":[{"name":"codex","tokens":50}]}},"activeDays":3,"streak":{"current":2,"longest":3},
            "days":[["2026-12-26",30,1,1,[],[],[]],["bad",1],["2026-12-27",20]],"trend":{"tokens":{"month":[["2026-12-25",9],["2026-12-26",4]]}}}""")!!
        assertEquals(4, profile.standings.getValue(LeaderboardSort.Tokens).getValue(LeaderboardPeriod.Month).rank)
        assertEquals(7, profile.standings.getValue(LeaderboardSort.Cost).getValue(LeaderboardPeriod.Month).rank)
        assertEquals("codex", profile.tools.getValue(LeaderboardPeriod.Month).single().name)
        assertEquals("claude", profile.tools.getValue(LeaderboardPeriod.All).single().name)
        assertEquals(listOf(9, 4), profile.trend.getValue(LeaderboardSort.Tokens).getValue(LeaderboardPeriod.Month))
        assertEquals(2, profile.days.size)
        val levels = activityLevels(profile.days, profile.today!!, weeks = 2)
        // 27 December 2026 is a Sunday, the last cell of the last week.
        assertEquals(listOf(0, 0, 0, 0, 0, 3, 1), levels.last())
        assertNull(LeaderboardParser.profile("""{"id":0,"login":"nobody"}"""))
    }

    private val fourth = LeaderboardPerson(4, "person-4", "")
    private fun profile(vararg periods: String) =
        """{"id":4,"login":"person-4","name":"","periods":{"tokens":{${periods.joinToString(",") { """"$it":{"rank":4,"tokens":50,"cost":1.5,"people":10}""" }}}}}"""

    @Test fun `a profile changes its period without touching the list`() {
        answer = { path -> 200 to if (path.startsWith("board")) page(1..50) else profile("day", "week", "all") }
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        board.choose(period = LeaderboardPeriod.Week)
        board.until { it.loaded }
        board.openProfile(fourth)
        board.until { it.profile?.profile != null && LeaderboardPeriod.Week in it.profile.neighbours }
        assertEquals("It opens on the list's period", LeaderboardPeriod.Week, board.state.value.profile?.period)
        val rows = board.state.value.rows
        requests.clear()
        board.chooseProfilePeriod(LeaderboardPeriod.All)
        board.until { LeaderboardPeriod.All in it.profile!!.neighbours }
        assertEquals("Only the places around it are asked for", 1, requests.size)
        assertTrue(requests.single(), requests.single().startsWith("board?period=all") && "near=4" in requests.single())
        board.chooseProfilePeriod(LeaderboardPeriod.Month)
        board.chooseProfilePeriod(LeaderboardPeriod.Week)
        runBlocking { delay(100) }
        assertEquals("A period without a rank, or seen before, asks for nothing", 1, requests.size)
        board.closeProfile()
        assertEquals(LeaderboardPeriod.Week, board.state.value.period)
        assertEquals(rows, board.state.value.rows)
        board.openProfile(LeaderboardPerson(5, "person-5", ""))
        assertEquals("The next profile starts from the list again", LeaderboardPeriod.Week, board.state.value.profile?.period)
    }

    @Test fun `trying a profile again keeps its period, and a missing neighbour is asked for later`() {
        answer = { path -> if (path.startsWith("board?period=month")) 200 to page(1..50) else 503 to "" }
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        board.openProfile(fourth)
        board.until { it.profile?.problem != null }
        board.chooseProfilePeriod(LeaderboardPeriod.Day)
        board.until { it.profile?.period == LeaderboardPeriod.Day }
        runBlocking { delay(100) }
        answer = { path -> 200 to if (path.startsWith("board")) page(1..50) else profile("day", "all") }
        board.openProfile(fourth)
        board.until { it.profile?.profile != null && LeaderboardPeriod.Day in it.profile.neighbours }
        assertEquals(LeaderboardPeriod.Day, board.state.value.profile?.period)
        assertNull(board.state.value.profile?.problem)
    }

    @Test fun `a stopped request that fails late does not cover the newer ranking`() {
        val release = CountDownLatch(1)
        answer = { path -> if ("period=month" in path) { while (true) try { release.await(); break } catch (_: InterruptedException) { }; throw IOException("late") } else 200 to page(1..50) }
        val board = controller()
        board.setVisible(true)
        runBlocking { withTimeout(5_000) { while (requests.isEmpty()) delay(5) } }
        board.choose(period = LeaderboardPeriod.Week)
        board.until { it.loaded }
        release.countDown()
        runBlocking { delay(200) }
        assertNull(board.state.value.problem)
        assertFalse(board.state.value.loading)
    }

    @Test fun `places left out of a page don't make it load again`() {
        answer = { path -> 200 to if ("offset=50" in path) page(51..58, people = 60) else page(1..49, people = 60) }
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        assertTrue(board.state.value.more)
        board.loadMore()
        board.until { it.rows.size == 57 }
        assertFalse(board.state.value.more)
        assertTrue(requests.last().contains("offset=50"))
    }

    @Test fun `my place comes with the first page, and a refresh keeps every page read`() {
        val around = ""","around":{"id":80,"version":1,"rows":[{"id":80,"login":"person-80","name":"","rank":80,"tokens":9,"cost":1,"tools":[]}]}}"""
        answer = { path -> 200 to if ("offset=50" in path) page(51..100) else page(1..50).dropLast(1) + (if ("around=80" in path) around else "}") }
        val board = controller(Memory(LeaderboardState(allowed = true, me = LeaderboardPerson(80, "person-80", ""))))
        board.setVisible(true)
        board.until { it.loaded }
        assertEquals(80, board.state.value.mine?.rank)
        assertEquals("One request, not two", 1, requests.size)
        board.loadMore()
        board.until { it.rows.size == 100 }
        requests.clear()
        board.reload()
        board.until { !it.loading }
        assertEquals(100, board.state.value.rows.size)
        assertEquals(2, requests.size)
        assertTrue("There is still more to read", board.state.value.more)
        board.choose(period = LeaderboardPeriod.Day)
        board.until { it.loaded }
        assertEquals("Another ranking starts from the top", 50, board.state.value.rows.size)
    }

    @Test fun `the ranking still loads when my place can't come with it`() {
        var version = 1
        answer = { path -> if ("around=" in path) 500 to "" else 200 to if ("offset=50" in path) page(51..100, version) else page(1..50, if ("refresh=1" in path) version else 1) }
        val board = controller(Memory(LeaderboardState(allowed = true, me = LeaderboardPerson(4, "person-4", ""))))
        board.setVisible(true)
        board.until { it.loaded }
        assertEquals(50, board.state.value.rows.size)
        assertEquals(1, board.state.value.mine?.rank)
        assertTrue(requests.last().startsWith("people?ids=4&"))
        board.loadMore()
        board.until { it.rows.size == 100 }
        // A new ranking between two pages reads them all again, still without the extra place.
        version = 2
        board.reload()
        board.until { !it.loading }
        assertNull(board.state.value.problem)
        assertEquals(100, board.state.value.rows.size)
    }

    @Test fun `a failed page or search leaves the ranking alone`() {
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        answer = { 503 to "{}" }
        board.loadMore()
        board.until { it.moreProblem == LeaderboardProblem.Busy }
        assertNull(board.state.value.problem)
        assertEquals(50, board.state.value.rows.size)
        board.search("someone")
        board.until { it.searchProblem == LeaderboardProblem.Busy }
        board.search(null)
        assertNull(board.state.value.searchProblem)
        assertNull(board.state.value.problem)
    }

    @Test fun `returning to the page finishes the search and the next page`() {
        answer = { path -> 200 to if ("search" in path) """{"people":[]}""" else if ("offset=50" in path) page(51..100) else page(1..50) }
        val board = controller()
        board.setVisible(true)
        board.until { it.loaded }
        board.search("someone")
        board.setVisible(false)
        board.loadMore()
        assertEquals(1, requests.size)
        board.setVisible(true)
        board.until { it.found != null && it.rows.size == 100 }
    }
}
