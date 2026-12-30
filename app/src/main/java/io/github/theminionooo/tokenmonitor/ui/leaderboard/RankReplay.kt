package io.github.theminionooo.tokenmonitor.ui.leaderboard

import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.ReplayTrack
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos

/** [slot] is the place among the people shown, counted from the top; [rank] is the place in the whole ranking. */
internal data class ReplayPlace(val rank: Int, val slot: Int, val tokens: Long?, val costUsd: Double?)

/** Every recorded day with everyone's place on it. A person without a rank that day has none. */
internal class RankReplay(val people: List<LeaderboardPerson>, val days: List<LocalDate>, val places: List<List<ReplayPlace?>>) {
    val last: Int get() = days.lastIndex

    /** Whether day [i] directly follows the one before it. A missing day breaks the lines. */
    fun follows(i: Int): Boolean = i > 0 && ChronoUnit.DAYS.between(days[i - 1], days[i]) == 1L

    companion object {
        /** [order] is the list's order, so the replay ends the way the list looks. */
        fun of(tracks: List<ReplayTrack>, order: List<Long>): RankReplay {
            val shown = tracks.sortedBy { track -> order.indexOf(track.person.id).let { if (it < 0) Int.MAX_VALUE else it } }
            val days = shown.flatMapTo(sortedSetOf()) { track -> track.days.map { it.day } }.toList()
            val byDay = shown.map { track -> track.days.associateBy { it.day } }
            val slots = days.map { day -> shown.indices.filter { byDay[it][day] != null }.sortedBy { byDay[it].getValue(day).rank }.withIndex().associate { (slot, who) -> who to slot } }
            return RankReplay(shown.map { it.person }, days, shown.indices.map { who ->
                days.mapIndexed { i, day -> byDay[who][day]?.let { ReplayPlace(it.rank, slots[i].getValue(who), it.tokens, it.costUsd) } }
            })
        }
    }
}

internal fun ease(u: Float): Float = (.5 - .5 * cos(PI * u)).toFloat()

/**
 * The days the lines bend at. A narrow chart leaves some out, always keeping both sides of a break, the first day,
 * the newest and [anchor], so a day the reader stops at is exact.
 */
internal fun replayStops(replay: RankReplay, widthDp: Float, anchor: Int): List<Int> {
    val last = replay.last
    val stride = maxOf(1, ceil(last * (if (widthDp < 200) 30 else 44) / maxOf(widthDp, 1f)).toInt())
    val stops = sortedSetOf(0, anchor.coerceIn(0, last))
    for (i in last downTo 1) {
        if ((last - i) % stride == 0) stops += i
        val broken = !replay.follows(i) || replay.places.any { (it[i] == null) != (it[i - 1] == null) }
        if (broken) { stops += i - 1; stops += i }
    }
    return stops.toList()
}

/** Where everyone is at one moment between two stops. */
internal class ReplayMoment(private val replay: RankReplay, stops: List<Int>, val time: Float) {
    private val next = stops.indexOfFirst { it > time }
    val from = if (next < 0) replay.last else stops[next - 1]
    val to = if (next < 0) replay.last else stops[next]
    private val joined = to != from && (from + 1..to).all(replay::follows)
    val progress = if (joined) (time - from) / (to - from) else 0f
    // Those who leave and those who arrive take half of the way each.
    private val leaving = ease((1 - progress * 2).coerceIn(0f, 1f))
    private val arriving = ease((progress * 2 - 1).coerceIn(0f, 1f))

    /** The place in rows from the top, or null while the person isn't in the ranking. */
    fun slot(who: Int): Float? {
        val a = replay.places[who][from]
        val b = replay.places[who][to]
        return when {
            a != null && b != null -> a.slot + (b.slot - a.slot) * ease(progress)
            a != null -> a.slot.toFloat()
            b != null && arriving > 0 -> b.slot.toFloat()
            else -> null
        }
    }

    fun presence(who: Int): Float {
        val a = replay.places[who][from]
        val b = replay.places[who][to]
        return when { a != null && b != null -> 1f; a != null -> if (from == to) 1f else leaving; b != null -> arriving; else -> 0f }
    }

    private fun shift(who: Int): Int {
        val a = replay.places[who][from] ?: return 0
        val b = replay.places[who][to] ?: return 0
        return b.slot - a.slot
    }

    fun rank(who: Int): Int? = blend(who, { it.rank.toDouble() })?.toInt()
    fun tokens(who: Int): Long? = blend(who, { it.tokens?.toDouble() })?.toLong()
    fun cost(who: Int): Double? = blend(who, { it.costUsd })

    /** Moves only between two known values; next to a gap the last known one stands. */
    private fun blend(who: Int, read: (ReplayPlace) -> Double?): Double? {
        val a = replay.places[who][from]
        val b = replay.places[who][to]
        val start = read(a ?: b ?: return null) ?: return null
        val end = if (a == null || b == null) null else read(b)
        return if (end == null) start else start + (end - start) * progress
    }

    /** Two rows that pass each other don't write their names on top of one another: the rising one stays in front. */
    fun opacity(who: Int): Float {
        val mine = slot(who) ?: return 0f
        var opacity = presence(who)
        if (progress == 0f) return opacity
        val full = opacity >= 1f
        for (other in replay.people.indices) {
            if (other == who || presence(other) < 1f) continue
            if (full && shift(other) >= shift(who)) continue
            val theirs = slot(other) ?: continue
            opacity = minOf(opacity, ((abs(theirs - mine) - .32f) * 1.8f).coerceAtLeast(0f))
        }
        return opacity
    }
}
