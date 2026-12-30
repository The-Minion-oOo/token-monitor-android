package io.github.theminionooo.tokenmonitor.ui.leaderboard

import io.github.theminionooo.tokenmonitor.domain.LeaderboardParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankReplayTest {
    private val replay = RankReplay.of(LeaderboardParser.replay("""{"rows":[
        {"id":3,"login":"late","name":"Late","history":[["2026-12-04",7,900,null],["2026-12-02",9,100,4.0]]},
        {"id":1,"login":"ann","name":"Ann","history":[["2026-12-01",2,100,1.0],["2026-12-02",12,300,3.0],["2026-12-04",5,null,5.0]]},
        {"id":2,"login":"ben","name":"","history":[["2026-12-01",4,50,1.0],["2026-12-02",3,500,1.0],["not a day",1,1,1],["2026-12-04",0,1,1]]},
        {"id":4,"login":"empty","history":[]}]}"""), order = listOf(1, 2, 3))

    @Test fun `places count within the selection and ranks in the whole ranking`() {
        assertEquals(listOf("ann", "ben", "late"), replay.people.map { it.login })
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-04"), replay.days.map { it.toString() })
        assertEquals(listOf(0, 1, null), replay.places.map { it[0]?.slot })
        assertEquals(listOf(2, 0, 1), replay.places.map { it[1]?.slot })
        assertEquals(12, replay.places[0][1]?.rank)
        assertNull("A rank of zero is no rank", replay.places[1][2])
    }

    @Test fun `rows glide between two days in a row and amounts stay with known values`() {
        val stops = listOf(0, 1, 2)
        val half = ReplayMoment(replay, stops, .5f)
        assertEquals(1f, half.slot(0)!!, .001f)
        assertEquals(7, half.rank(0))
        assertEquals(200L, half.tokens(0))
        assertNull("Someone new only appears in the second half", half.slot(2))
        assertEquals(1f, ReplayMoment(replay, stops, .9f).slot(2)!!, .001f)
        assertTrue(ReplayMoment(replay, stops, .9f).presence(2) in .5f..<1f)
        // December 3 is missing, so nothing moves across it.
        val gap = ReplayMoment(replay, stops, 1.5f)
        assertEquals(2f, gap.slot(0)!!, 0f)
        assertEquals(300L, gap.tokens(0))
        val last = ReplayMoment(replay, stops, 2f)
        assertEquals(listOf(0f, null, 1f), listOf(0, 1, 2).map(last::slot))
        assertNull(last.tokens(0))
        assertEquals(5.0, last.cost(0)!!, 0.0)
    }

    @Test fun `a narrow chart skips days but keeps every break, both ends and the chosen day`() {
        val rows = (1..14).joinToString(",") { """["2026-12-%02d",1,1,1]""".format(it) }
        val steady = RankReplay.of(LeaderboardParser.replay("""{"rows":[{"id":1,"login":"ann","history":[$rows]}]}"""), listOf(1))
        assertEquals((0..13).toList(), replayStops(steady, 700f, 13))
        assertEquals(listOf(0, 1, 4, 5, 7, 10, 13), replayStops(steady, 150f, 5))
        assertEquals(listOf(0, 1, 2), replayStops(replay, 20f, 0))
    }
}
