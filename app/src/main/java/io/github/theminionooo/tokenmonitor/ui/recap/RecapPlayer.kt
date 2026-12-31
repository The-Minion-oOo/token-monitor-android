package io.github.theminionooo.tokenmonitor.ui.recap

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.theminionooo.tokenmonitor.domain.RecapChapter
import io.github.theminionooo.tokenmonitor.domain.RecapData
import kotlin.math.floor
import kotlin.math.max

internal enum class Buzz { Tick, Right, Wrong, Big }

/** Which chapter is on, how far into it, and what it tells the stage to do. Time comes from the caller, so tests can step it. */
/** [film] plays every chapter by itself for a video: nothing is asked, and the part before the last words of a chapter goes by faster. */
internal class RecapPlayer(val data: RecapData, val stage: RecapStage, val still: Boolean, private val autoplay: Boolean, val film: Boolean = false, val buzz: (Buzz) -> Unit = {}) {
    var index by mutableIntStateOf(0); private set
    /** Seconds since the chapter, or its answer, began. */
    var time by mutableFloatStateOf(0f); private set
    var beat by mutableIntStateOf(0); private set
    var toolGuess by mutableStateOf<Int?>(if (film) -1 else null); private set
    var dayGuess by mutableStateOf<Int?>(if (film) -1 else null); private set
    var visited by mutableStateOf<Int?>(null); private set
    /** The step the city ride or the model vase is passing. */
    var passing by mutableIntStateOf(0); private set
    var atPeak by mutableStateOf(false); private set
    var held = false
        set(value) { field = value; stage.held = value }
    private var directed = -1

    val chapter get() = data.chapters[index]
    val asking get() = (chapter == RecapChapter.Tools && toolGuess == null) || (chapter == RecapChapter.Week && dayGuess == null)
    val climb = if (data.range.month != null) 3.4f else 6.4f
    val ride get() = stage.scenes.rideSeconds
    val beats: FloatArray get() = when (chapter) {
        RecapChapter.Period -> floatArrayOf(0f, climb + .3f)
        RecapChapter.City -> floatArrayOf(0f, ride + 1)
        RecapChapter.Race -> floatArrayOf(0f, 7f)
        RecapChapter.Models -> floatArrayOf(0f, 8f)
        RecapChapter.Peak -> floatArrayOf(0f, 2.9f, 5.4f)
        RecapChapter.Streak -> floatArrayOf(0f, 3.7f)
        RecapChapter.Time -> floatArrayOf(0f, 1.7f, 7.4f)
        RecapChapter.Value -> floatArrayOf(0f, 3.6f)
        RecapChapter.Type -> floatArrayOf(0f, 2.3f)
        else -> floatArrayOf(0f)
    }
    val beatStart get() = beats.getOrElse(beat) { 0f }
    /** Zero for chapters that wait for a tap. */
    val length: Float get() = if (film) beats.last() + filmHold else when (chapter) {
        RecapChapter.Open, RecapChapter.Period, RecapChapter.Share -> 0f
        RecapChapter.City -> ride + 8
        RecapChapter.Tools -> 8f
        RecapChapter.Week -> 9f
        RecapChapter.Type, RecapChapter.Streak -> 11f
        RecapChapter.Race, RecapChapter.Peak, RecapChapter.Value -> 12f
        RecapChapter.Models, RecapChapter.Time -> 13f
    }

    /** How long the last words of a chapter stay in a video. */
    private val filmHold get() = when (chapter) {
        RecapChapter.City, RecapChapter.Models, RecapChapter.Peak, RecapChapter.Period -> 3.2f
        RecapChapter.Open, RecapChapter.Tools, RecapChapter.Week, RecapChapter.Type -> 3.8f
        RecapChapter.Share -> 4f
        else -> 2.8f
    }
    /** How much faster than on the screen the video runs right now. */
    val filmRate get() = if (time >= beats.last()) 1f else when (chapter) {
        RecapChapter.Period, RecapChapter.City, RecapChapter.Race, RecapChapter.Models, RecapChapter.Time -> 2f
        RecapChapter.Type -> 1f
        else -> 1.4f
    }
    val filmDone get() = index == data.chapters.lastIndex && time >= length

    init { enter() }

    fun restore(chapter: Int, tool: Int?, day: Int?) {
        toolGuess = tool; dayGuess = day
        show(chapter.coerceIn(0, data.chapters.lastIndex))
    }

    private fun enter() {
        time = if (still) 99f else 0f
        directed = -1
        beat = if (still) beats.lastIndex else 0
        visited = null
        passing = 0
        atPeak = false
        stage.litDay = -1f
        stage.band = floatArrayOf(0f, .1f, 0f)
        stage.brightness = 1f
        stage.city = chapter == RecapChapter.City
        stage.rideTime = time
        stage.glow = glows.getValue(chapter)
        stage.settle()
        direct()
    }

    fun show(next: Int) { index = next; enter(); buzz(Buzz.Tick) }

    fun go(by: Int) {
        // Going on without an answer just shows it.
        if (by > 0 && asking) return if (chapter == RecapChapter.Tools) guessTool(-1) else guessDay(-1)
        val next = index + by
        if (next in data.chapters.indices) show(next)
    }

    fun guessTool(tool: Int) { toolGuess = tool; answered(tool == 0) }
    fun guessDay(day: Int) { dayGuess = day; answered(day == data.busiestWeekday) }
    private fun answered(right: Boolean) {
        enter()
        if (right) stage.jolt(0f, .5f)
        buzz(if (right) Buzz.Right else Buzz.Wrong)
    }

    fun drive(by: Float) { time = (time + by).coerceIn(0f, length - .1f); follow(); stage.redraw() }

    fun visit(day: Int) {
        if (day == visited) return
        visited = day
        stage.litDay = day / data.days.size.toFloat()
        stage.redraw()
        buzz(Buzz.Tick)
    }

    fun tick(dt: Float) {
        if (still) return
        if (!held || length == 0f) time += dt
        follow()
        if ((autoplay || film) && length > 0 && !held && !asking && time >= length) go(1)
    }

    private fun follow() {
        val at = beats.indexOfLast { time >= it }.coerceAtLeast(0)
        if (at != beat) beat = at
        direct()
        val before = passing
        val wasPeak = atPeak
        when (chapter) {
            RecapChapter.City -> {
                stage.rideTime = time
                val r = stage.scenes.ride(time)
                val z = 2.5f - r.travel - 2.2f
                passing = stage.scenes.signs.indexOfLast { it > z }.coerceAtLeast(0)
                atPeak = r.peak > .35f && r.lift == 0f
            }
            RecapChapter.Models -> {
                val n = data.steps.size
                passing = floor((time - 1.7f) / 6.2f * n).toInt().coerceIn(0, n - 1)
                stage.band = floatArrayOf(1.25f - 2.5f * (passing + .5f) / n, 1.7f / n, if (beat == 0) 1f else 0f)
            }
            RecapChapter.Period -> if (time < climb) {
                val k = (time / climb * data.days.size).toInt().coerceIn(0, data.days.lastIndex)
                stage.look(Look(4.3f, .42f, stage.scenes.dayY(k) + .1f, null, .8f))
            }
            else -> Unit
        }
        if (before != passing || wasPeak != atPeak) buzz(if (atPeak && !wasPeak) Buzz.Big else Buzz.Tick)
    }

    private fun direct() {
        for (b in max(0, directed + 1)..beat) direct(b)
        directed = max(directed, beat)
    }

    private fun direct(at: Int) = with(stage) {
        when (chapter) {
            RecapChapter.Open -> { form(Shape.Word, Move(2.2f, .9f)); look(Look(7.1f, .04f, spin = 0f, sway = .28f, lift = -.02f)) }
            RecapChapter.Period -> if (at == 0) { form(Shape.Tower, Move(.9f, climb - .9f, byDay = true, waiting = .16f, light = .36f)); look(Look(4.3f, .42f, -1.2f, null, .8f)) }
                else look(Look(7.6f, .24f, yaw = null, spin = .22f, lift = .01f))
            RecapChapter.City -> if (at == 0) form(Shape.City, Move(1.5f, if (scenes.month) 2f else 4.5f, byDay = true, light = .36f, waiting = .3f)) else Unit
            RecapChapter.Tools -> if (toolGuess == null) { form(Shape.GalaxyAsk, Move(1.8f, .7f)); look(Look(5.9f, .85f, yaw = null, spin = .55f, lift = .03f)) }
                else { form(Shape.Galaxy, Move(1.1f, .35f)); look(Look(6f, .72f, yaw = null, spin = .3f, lift = .06f)) }
            RecapChapter.Race -> if (at == 0) { form(Shape.Galaxy, Move(1f)); look(Look(4.4f, 1.25f, yaw = null, spin = .9f)); brightness = .15f } else Unit
            RecapChapter.Models -> if (at == 0) { form(Shape.Vase, Move(1f, 1.5f, byHeight = true, reverse = true)); look(Look(6.4f, .22f, yaw = null, spin = .5f, lift = -.03f)) }
                else look(Look(7.6f, .26f, yaw = null, spin = .3f, lift = .06f))
            RecapChapter.Week -> if (dayGuess == null) { form(Shape.PetalsAsk, Move(1.6f)); look(Look(5.5f, .12f, spin = 0f, sway = .22f, lift = -.03f)) }
                else { form(Shape.Petals, Move(1.2f, .4f)); look(Look(6.2f, .2f, spin = 0f, sway = .32f, lift = .05f)) }
            RecapChapter.Peak -> when (at) {
                0 -> { form(Shape.Calm, Move()); look(Look(4.6f, .1f, yaw = null, spin = .35f, lift = 0f)) }
                1 -> { form(Shape.Nova, Move(.75f, .12f)); look(Look(6.8f, .1f, spin = 0f, sway = .22f, lift = .03f)); jolt(1f, .7f); buzz(Buzz.Big) }
                else -> Unit
            }
            RecapChapter.Streak -> if (at == 0) { form(Shape.Flame, Move(.8f, 2.6f, byHeight = true)); look(Look(5f, .35f, -.2f, null, .7f, lift = 0f)) }
                else look(Look(7f, .2f, yaw = null, spin = .35f, lift = .01f))
            RecapChapter.Time -> when (at) {
                0 -> { form(Shape.SandTop, Move(1.3f)); look(Look(6f, .1f, yaw = null, spin = .25f, lift = .01f)) }
                1 -> form(Shape.SandBottom, Move(1.15f, 4.2f, byHeight = true, throughMiddle = .94f))
                else -> look(Look(6.8f, .16f, yaw = null, spin = .3f, lift = .04f))
            }
            RecapChapter.Value -> if (at == 0) { form(Shape.Coins, Move(.7f, 2.4f, byHeight = true)); look(Look(5.8f, .38f, spin = 0f, sway = .4f, lift = .02f)) }
                else look(Look(7.3f, .32f, spin = 0f, sway = .4f, lift = .01f))
            RecapChapter.Type -> if (at == 0) { form(Shape.Storm, Move(1.2f)); look(Look(4.8f, .1f, yaw = null, spin = 3.2f)) }
                else { form(Shape.Knot, Move(1f, .2f)); look(Look(6f, .15f, yaw = null, spin = .45f, lift = .05f)); jolt(.5f, .5f); buzz(Buzz.Big) }
            RecapChapter.Share -> { form(Shape.Tower, Move(1.4f, .5f)); look(Look(6f, .28f, yaw = null, spin = .35f)); brightness = .1f }
        }
    }
}

private fun rgb(value: Int) = floatArrayOf((value shr 16 and 255) / 255f, (value shr 8 and 255) / 255f, (value and 255) / 255f)
/** The light behind each chapter's scene, and the color it fades to. */
private val glows = mapOf(
    RecapChapter.Open to arrayOf(rgb(0x1d4a44), rgb(0x0e1517)), RecapChapter.Period to arrayOf(rgb(0x1b4d49), rgb(0x0b1416)),
    RecapChapter.City to arrayOf(rgb(0x643a78), rgb(0x090b1b)), RecapChapter.Tools to arrayOf(rgb(0x27336b), rgb(0x0d1022)),
    RecapChapter.Race to arrayOf(rgb(0x1c2a55), rgb(0x0c0f1f)), RecapChapter.Models to arrayOf(rgb(0x3a2a63), rgb(0x110d20)),
    RecapChapter.Week to arrayOf(rgb(0x4a2a6b), rgb(0x140d20)), RecapChapter.Peak to arrayOf(rgb(0x6e1f4f), rgb(0x170a14)),
    RecapChapter.Streak to arrayOf(rgb(0x6d3310), rgb(0x170d06)), RecapChapter.Time to arrayOf(rgb(0x124a6b), rgb(0x08121b)),
    RecapChapter.Value to arrayOf(rgb(0x5a470f), rgb(0x141005)), RecapChapter.Type to arrayOf(rgb(0x2f3795), rgb(0x0c0d20)),
    RecapChapter.Share to arrayOf(rgb(0x1f5a50), rgb(0x0b1416)),
)
