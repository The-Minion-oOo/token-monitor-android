package io.github.theminionooo.tokenmonitor.ui.recap

import io.github.theminionooo.tokenmonitor.domain.RecapData
import io.github.theminionooo.tokenmonitor.domain.RecapType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal const val TAU = (PI * 2).toFloat()
internal const val SPARKS = 36_000
internal fun Float.unit() = coerceIn(0f, 1f)
internal fun smooth(x: Float): Float = x.unit().let { it * it * (3 - 2 * it) }

/** What the sparks can form. */
internal enum class Shape { Word, Tower, City, Galaxy, GalaxyAsk, Vase, Petals, PetalsAsk, Calm, Nova, Flame, SandTop, SandBottom, Coins, Storm, Knot }

/** One day's building. The street runs along -z with the camera at x = 0. */
internal class Building(val day: Int, val side: Int, val far: Boolean, val x: Float, val z: Float, val width: Float, val depth: Float, val height: Float)

/** Where the camera is along the street: [travel] in scene units, [peak] near the tallest building, [lift] while it rises at the end. */
internal class Ride(val travel: Float, val peak: Float, val lift: Float, val front: Float, val x: Float, val y: Float, val z: Float, val pitch: Float, val yaw: Float)

/**
 * The geometry of every chapter, worked out from real days. A spark stands for a fixed number of tokens
 * and keeps its own day, tool and model from chapter to chapter. No Android or GL calls live here.
 */
internal class RecapScenes(val data: RecapData, val toolColors: List<FloatArray>, val modelColors: List<FloatArray>, private val glyph: ShortArray) {
    val month = data.range.month != null
    private val count = data.days.size
    private val usual = data.usual.toFloat()
    private val r = FloatArray(SPARKS * 4)
    private val day = ShortArray(SPARKS)
    private val tool = ByteArray(SPARKS)
    private val model = ByteArray(SPARKS)
    val pos = FloatArray(SPARKS * 3)
    val col = FloatArray(SPARKS * 4)
    val seed = FloatArray(SPARKS * 4)

    val turns = if (month) 2 else 6
    fun dayY(k: Int) = -1.3f + 2.6f * (k + .5f) / count
    fun reach(k: Int) = min(1.25f, data.days[k].tokens / (usual * 3))
    fun dayAngle(k: Int) = (k + .5f) / count * turns * TAU
    private val stepOfDay = IntArray(count).also { out -> data.steps.forEachIndexed { i, s -> for (k in s.firstDay until count) out[k] = i } }
    val stepSlots = data.steps.size
    private val largestStep = data.steps.maxOf { it.tokens }.coerceAtLeast(1)
    fun stepRadius(i: Int) = .2f + .66f * data.steps[i].tokens / largestStep

    /** Radii of the biggest day and a usual one; equal volume per token, shrunk together to fit the screen. */
    val peakBall: Float
    val usualBall: Float
    val coin = data.value?.multiple?.toFloat() ?: 1f
    val coinStep = min(.092f, 2.15f / (6 * coin))

    val buildings: List<Building>
    val streetEnd: Float
    private val drive: Float
    val signs: FloatArray
    val tallest: Building
    private val tallestAt: Float
    private val path = FloatArray(601)
    val rideSeconds = if (month) 9f else 13f

    init {
        var state = 77L
        for (i in r.indices) { state = state * 16807 % 2147483647; r[i] = state / 2147483647f }
        var k = 0
        var upTo = data.days[0].tokens.toDouble()
        for (i in 0 until SPARKS) {
            val at = (i + .5) / SPARKS * data.tokens
            while (upTo < at && k < count - 1) upTo += data.days[++k].tokens
            day[i] = k.toShort()
            tool[i] = pick(data.days[k].tools, r[i * 4 + 3]).toByte()
            model[i] = pick(data.days[k].models, r[i * 4 + 3] * 7.31f % 1f).toByte()
        }
        val a = .78f
        val b = a * cbrt(usual / data.days[data.peak].tokens)
        val fit = min(1f, 1.12f / (a + b))
        peakBall = a * fit
        usualBall = b * fit

        val rows = if (month) 2 else 4
        val pitch = if (month) 1.25f else .82f
        buildings = data.days.mapIndexed { i, d ->
            val q = i % rows
            val side = if (q % 2 == 1) 1 else -1
            val far = q > 1
            val v = i * .618034f % 1f
            val w = if (far) .8f else .5f + v * .16f
            Building(i, side, far, side * (.82f + if (far) .86f + w / 2 else w / 2), -(i / rows + .5f + if (far) .5f else 0f) * pitch, w, pitch * (.68f + v * .14f),
                if (d.tokens > 0) .22f + min(d.tokens / usual * 1.15f, 26f) else 0f)
        }
        streetEnd = ceil(count / rows.toFloat()) * pitch
        signs = FloatArray(stepSlots) { buildings[data.steps[it].firstDay].z + .3f }
        tallest = buildings[data.peak]
        tallestAt = 2.5f - tallest.z - 4.4f
        // Stop while there is still street ahead, then rise over it.
        drive = max(1f, streetEnd - 1.5f)
        for (i in 1..600) {
            val q = (i - .5f) / 600 * drive
            path[i] = path[i - 1] + 1 / ((1 - .88f * exp(-((q - tallestAt) / 2).pow(2))) * (.3f + .7f * min(1f, q / 4)))
        }
        val whole = path.last()
        for (i in path.indices) path[i] /= whole
    }

    private fun pick(parts: DoubleArray, at: Float): Int {
        if (parts.isEmpty()) return 0
        var u = at * parts.sum()
        for (j in parts.indices) { u -= parts[j]; if (u <= 0) return j }
        return parts.lastIndex
    }

    fun ride(seconds: Float): Ride {
        val u = (seconds / rideSeconds).unit()
        var a = 0
        var b = 600
        while (b - a > 1) { val m = (a + b) / 2; if (path[m] <= u) a = m else b = m }
        val s = (a + ((u - path[a]) / (path[b] - path[a]).coerceAtLeast(1e-6f)).unit()) / 600 * drive
        val g = exp(-((s - tallestAt) / 1.7f).pow(2))
        val lift = smooth((seconds - rideSeconds + .3f) / 3)
        val enter = 1 - smooth(seconds / 1.7f)
        val tall = (tallest.height / 9).unit()
        return Ride(s, g, lift, s + 15 + lift * 60, .16f * sin(s * .22f) * (1 - lift), .72f + enter * 4.2f + lift * (if (month) 6.2f else 10.5f),
            (2.5f - s) * (1 - lift) - (streetEnd + if (month) 3.5f else 5.5f) * lift, -.1f + enter * .75f - (.1f + .36f * tall) * g + lift * (if (month) .62f else .5f),
            .17f * tallest.side * g + smooth((lift - .12f) / .6f) * (PI.toFloat() - .07f))
    }

    // ---- shapes
    private var cr = 1f; private var cg = 1f; private var cb = 1f
    private fun tint(x: Float, y: Float, z: Float) { cr = x; cg = y; cb = z }
    private fun tint(c: FloatArray, white: Float = 0f) = tint(c[0] + (1 - c[0]) * white, c[1] + (1 - c[1]) * white, c[2] + (1 - c[2]) * white)
    private fun toward(x: Float, y: Float, z: Float, k: Float) { cr += (x - cr) * k; cg += (y - cg) * k; cb += (z - cb) * k }
    private fun put(i: Int, x: Float, y: Float, z: Float, light: Float, size: Float) {
        pos[i * 3] = x; pos[i * 3 + 1] = y; pos[i * 3 + 2] = z
        col[i * 4] = cr * light; col[i * 4 + 1] = cg * light; col[i * 4 + 2] = cb * light; col[i * 4 + 3] = size
    }
    private fun rnd(i: Int, n: Int) = r[i * 4 + n]
    private fun bell(i: Int) = (rnd(i, 0) + rnd(i, 1) + rnd(i, 2) - 1.5f) * 1.15f
    private fun toolColor(i: Int) = toolColors.getOrElse(i) { white }
    private fun modelColor(i: Int) = modelColors.getOrElse(i) { white }

    private fun sky(i: Int) {
        val a = rnd(i, 0) * TAU
        val d = 2.1f + rnd(i, 2) * 3
        tint(.75f, .85f, 1f)
        put(i, cos(a) * d, (rnd(i, 1) - .5f) * 7, sin(a) * d, .32f + rnd(i, 3) * .4f, .9f)
    }

    private inline fun ball(i: Int, a: Int, b: Int, use: (Float, Float, Float) -> Unit) {
        val y = 1 - 2 * rnd(i, a)
        val t = rnd(i, b) * TAU
        val d = sqrt(max(0f, 1 - y * y))
        use(cos(t) * d, y, sin(t) * d)
    }

    fun glass(y: Float) = .05f + .62f * sin((abs(y) / 1.2f).unit() * PI.toFloat() * .82f).coerceAtLeast(0f).pow(.75f)

    /** Fills [pos], [col] and [seed] for [shape]. [byDay] and [byHeight] set the order in which sparks set off. */
    fun form(shape: Shape, byDay: Boolean, byHeight: Boolean) {
        for (i in 0 until SPARKS) {
            if (i % 14 == 0 && shape != Shape.City) sky(i) else place(shape, i)
            seed[i * 4] = rnd(i, 0); seed[i * 4 + 1] = rnd(i, 1); seed[i * 4 + 3] = rnd(i, 3)
            seed[i * 4 + 2] = when {
                byDay -> day[i] / count.toFloat()
                byHeight -> ((pos[i * 3 + 1] + 1.3f) / 2.6f).unit()
                else -> i * .618034f % 1f
            }
        }
    }

    private fun place(shape: Shape, i: Int) {
        val d = day[i].toInt()
        val t = tool[i].toInt()
        when (shape) {
            Shape.Word -> {
                val points = glyph.size / 2
                val g = min(points - 1, (rnd(i, 0) * points).toInt()).coerceAtLeast(0)
                val x = if (points == 0) 0f else (glyph[g * 2] + rnd(i, 1) - 150) / 300 * 2.05f
                val y = if (points == 0) 0f else (200 - glyph[g * 2 + 1] - rnd(i, 2)) / 400 * 2.75f
                tint(.72f, .92f, .83f); toward(.37f, .75f, .81f, ((x + 1) / 1.4f).unit()); toward(1f, .62f, .45f, ((-y + .2f) / 1.6f).unit() * .85f)
                put(i, x, y, (rnd(i, 3) - .5f) * .22f, .62f + rnd(i, 3) * .5f, 1.25f)
            }
            Shape.Tower -> {
                val q = rnd(i, 3)
                val a = (d + .5f + (rnd(i, 1) - .5f) * (if (month) .24f else .5f)) / count * turns * TAU
                val far = .28f + q * (.05f + reach(d) * .55f)
                val tip = q > .9f
                tint(toolColor(t), if (tip) .4f else 0f)
                put(i, cos(a) * far, dayY(d) + (rnd(i, 2) - .5f) * (if (month) .15f else .07f), sin(a) * far, if (tip) 1.4f else .75f, if (tip) 1.5f else 1.1f)
            }
            Shape.City -> city(i, d, t)
            Shape.Galaxy, Shape.GalaxyAsk -> {
                val ask = shape == Shape.GalaxyAsk
                val arms = data.tools.size.coerceAtLeast(1)
                val q = rnd(i, 0).pow(.62f)
                val share = data.tools.getOrNull(t)?.share?.toFloat() ?: 1f
                val a = t / arms.toFloat() * TAU + q * 4.1f + bell(i) * (.22f + share * .75f) * (1.2f - q * .5f)
                val far = .05f + q * .98f
                if (ask) tint(.62f, .68f, 1f) else tint(toolColor(t), if (q < .16f) .65f else 0f)
                put(i, cos(a) * far, bell(if (i + 1 < SPARKS) i + 1 else 0) * .09f * (1.25f - q), sin(a) * far, if (ask) .5f else .55f + rnd(i, 1) * .6f, 1.15f)
            }
            Shape.Vase -> {
                val s = stepOfDay[d]
                val first = data.steps[s].firstDay
                val length = ((data.steps.getOrNull(s + 1)?.firstDay ?: count) - first).coerceAtLeast(1)
                val y = 1.25f - 2.5f * (s + ((d - first + rnd(i, 1)) / length).unit() * .8f + .1f) / stepSlots
                val own = model[i].toInt() == data.steps[s].leadModel
                val a = rnd(i, 0) * TAU
                val far = stepRadius(s) + if (own) 0f else (rnd(i, 2) - .2f) * .3f
                tint(modelColor(model[i].toInt()))
                put(i, cos(a) * far, y, sin(a) * far, if (own) .8f else .36f, if (own) 1.2f else .9f)
            }
            Shape.Petals, Shape.PetalsAsk -> {
                val ask = shape == Shape.PetalsAsk
                val w = data.days[d].date.dayOfWeek.ordinal
                val f = if (ask) .7f else (data.weekdays[w] / data.weekdays[data.busiestWeekday]).toFloat()
                val q = rnd(i, 0)
                val wide = rnd(i, 1) * 2 - 1
                val far = .17f + q * (.14f + .5f * f)
                val h = sin(PI.toFloat() * (q * .92f + .05f).unit()).coerceAtLeast(0f).pow(.7f) * .165f * wide
                val a = TAU / 4 - w / 7f * TAU
                val best = !ask && w == data.busiestWeekday
                if (best) tint(1f, .93f, .72f) else tint(.78f, .58f, 1f)
                put(i, cos(a) * far - sin(a) * h, sin(a) * far + cos(a) * h, .22f * sin(q * 2.6f) - .1f + (rnd(i, 2) - .5f) * .05f,
                    (if (ask || best) .75f else .42f) * (if (abs(wide) > .86f) 1.7f else 1f), 1.15f)
            }
            Shape.Calm -> if (i % 5 > 2) sky(i) else {
                val y = 1 - 2 * (i + .5f) / SPARKS
                val a = i * 2.399963f
                val far = sqrt(1 - y * y)
                val s = .34f * (.93f + rnd(i, 0) * .07f)
                tint(1f, .72f, .86f)
                put(i, cos(a) * far * s, y * s, sin(a) * far * s, .65f, 1.1f)
            }
            Shape.Nova -> nova(i)
            Shape.Flame -> flame(i, d)
            Shape.SandTop, Shape.SandBottom -> sand(i, shape == Shape.SandBottom)
            Shape.Coins -> {
                val paid = rnd(i, 0) < 1 / (1 + min(4f, coin))
                val n = if (paid) 6 else max(1, (6 * coin).roundToInt())
                val c = min(n - 1, floor(rnd(i, 1) * n).toInt())
                val a = rnd(i, 2) * TAU
                val rim = rnd(i, 3) < .66f
                val far = .36f * if (rim) 1f else sqrt((rnd(i, 3) - .66f) / .34f)
                val shift = ((c * 37) % 7 - 3) * .008f
                if (paid) tint(1f, .52f, .2f) else { tint(1f, .74f, .2f); toward(1f, .93f, .62f, if (rim) .2f else .7f) }
                put(i, (if (paid) -.47f else .44f) + shift + cos(a) * far, -1.12f + c * coinStep + if (rim) rnd(i, 0) * 97 % 1f * coinStep * .72f else coinStep * .72f,
                    shift + sin(a) * far, if (rim) .7f else .38f, 1.1f)
            }
            Shape.Storm -> {
                val y = (rnd(i, 2) - .5f) * 2.6f
                val a = rnd(i, 0) * TAU + rnd(i, 1) * 5 + y * 2.2f
                val far = (.15f + rnd(i, 1) * .95f) * (.45f + abs(y) * .5f)
                tint(.6f, .64f, 1f)
                put(i, cos(a) * far, y, sin(a) * far, .5f, 1.05f)
            }
            Shape.Knot -> {
                val u = i * .618034f % 1f * TAU
                val (p, q) = when (data.type) {
                    RecapType.Sprinter -> 1 to 5
                    RecapType.Marathoner -> 2 to 3
                    RecapType.Weekender -> 2 to 5
                    RecapType.Explorer -> 3 to 4
                    RecapType.Specialist -> 3 to 2
                }
                val far = .56f + .25f * cos(q * u)
                val b = rnd(i, 0) * TAU
                val thick = .085f * (.75f + reach((u / TAU * count).toInt().coerceIn(0, count - 1)) * .55f) * if (rnd(i, 1) > .9f) 1 + rnd(i, 2) * 1.5f else 1f
                tint(.72f, .92f, .83f); toward(.56f, .6f, 1f, (sin(u) + 1) / 2); toward(1f, .7f, .55f, (cos(u * 2) + 1) * .3f)
                put(i, far * cos(p * u) * 1.12f + cos(b) * thick, far * sin(p * u) * 1.12f + sin(b) * thick, .3f * sin(q * u) + sin(b * 2 + 1) * thick, .72f, 1.2f)
            }
        }
    }

    /** Sparks draw the edges of the buildings, and every ninth one is a star over the street. */
    private fun city(i: Int, d: Int, t: Int) {
        if (i % 9 == 0) {
            val a = rnd(i, 0) * TAU
            tint(.8f, .86f, 1f)
            put(i, cos(a) * (7 + rnd(i, 1) * 26), 5 + rnd(i, 2) * 15, -rnd(i, 3) * (streetEnd + 16) + 4 + sin(a) * 4, .75f, 1.5f)
            return
        }
        val b = buildings[d]
        val edge = floor(rnd(i, 0) * 7).toInt()
        val u = rnd(i, 1)
        val sx = if (edge and 1 != 0) 1 else -1
        val sz = if (edge and 2 != 0) 1 else -1
        val out = .012f
        var x = sx * (b.width / 2 + out)
        var y = u * b.height
        var z = sz * (b.depth / 2 + out)
        val roof = edge > 3
        if (roof) {
            y = b.height + out
            when (edge) {
                4 -> x = (u * 2 - 1) * b.width / 2
                5 -> z = (u * 2 - 1) * b.depth / 2
                else -> { z = -z; x = (u * 2 - 1) * b.width / 2 }
            }
        }
        tint(toolColor(t), if (roof) .45f else .15f)
        put(i, b.x + x, y, b.z + z, if (roof) .95f else .5f, .42f)
    }

    private fun nova(i: Int) {
        val kind = i % 10
        val top = .94f - peakBall
        when {
            kind == 9 -> ball(i, 0, 1) { x, y, z -> tint(1f, 1f, 1f); put(i, -.96f + usualBall * (1 + x), -1.32f + usualBall * (1 + y), .5f + z * usualBall, .8f, 1f) }
            kind > 6 -> ball(i, 0, 1) { x, y, z -> val s = .95f + rnd(i, 2).pow(3) * 1.7f; tint(1f, .5f, .72f); put(i, x * s, y * s + top, z * s, .5f, 1.1f) }
            else -> {
                // Bands from pole to pole, one per tool, as wide as the tool's part of that day.
                val v = (i + .5f) / SPARKS
                val y = 1 - 2 * v
                val a = i * 2.399963f
                val far = sqrt(max(0f, 1 - y * y)) * peakBall
                tint(toolColor(pick(data.days[data.peak].tools, v)), .18f)
                put(i, cos(a) * far, y * peakBall + top, sin(a) * far, .95f, 1.5f)
            }
        }
    }

    private fun flame(i: Int, d: Int) {
        val on = d in data.streak
        if (!on && i % 3 != 0) return sky(i)
        val n = data.streak.last - data.streak.first + 1
        val k = if (on) d - data.streak.first else min(n - 1, floor(rnd(i, 3) * n).toInt())
        val u = (k + .5f) / n
        val a = u * TAU * 2.6f
        val far = .66f - .18f * u
        val s = (.045f + reach(data.streak.first + k) * .06f) * if (month || n < 20) 1.5f else 1f
        val tail = if (rnd(i, 2) > .8f) 1 + rnd(i, 3) * 2.4f else 1f
        ball(i, 0, 1) { x, y, z ->
            tint(1f, .36f, .08f); toward(1f, .88f, .45f, u)
            put(i, cos(a) * far + x * s * tail, -1.25f + 2.45f * u + y * s * tail, sin(a) * far + z * s * tail, if (tail > 1) .35f else .85f, 1.15f)
        }
    }

    private fun sand(i: Int, fallen: Boolean) {
        if (i % 9 == 1) {
            val y = (rnd(i, 0) * 2 - 1) * 1.22f
            val a = (rnd(i, 1) * 26).roundToInt() / 26f * TAU + if (rnd(i, 2) > .5f) rnd(i, 3) * TAU else 0f
            tint(.7f, .88f, 1f)
            put(i, cos(a) * (glass(y) + .03f), y, sin(a) * (glass(y) + .03f), .4f, 1f)
            return
        }
        val v = i * .618034f % 1f
        val y = if (fallen) -1.2f + v.pow(1.25f) * .98f else .1f + (1 - v).pow(.8f) * .86f
        val limit = if (fallen) min(glass(y), 1.02f * (1 - v) + .03f) else glass(y) * .94f
        val a = rnd(i, 0) * TAU
        val far = sqrt(rnd(i, 1)) * limit
        tint(.36f, .72f, .95f); toward(.8f, .95f, 1f, rnd(i, 2))
        put(i, cos(a) * far, y, sin(a) * far, .55f, 1.05f)
    }

    /** Twelve floats per standing building: x, z, height; width, depth, day, tallest; and where each tool's floors end. */
    fun boxes(): FloatArray {
        val standing = buildings.filter { it.height > 0 }
        val out = FloatArray(standing.size * 12)
        standing.forEachIndexed { n, b ->
            val at = n * 12
            out[at] = b.x; out[at + 2] = b.z; out[at + 3] = b.height
            out[at + 4] = b.width; out[at + 5] = b.depth; out[at + 6] = b.day.toFloat(); out[at + 7] = if (b === tallest) 1f else 0f
            val parts = data.days[b.day].tools
            val sum = parts.sum().coerceAtLeast(1.0)
            var upTo = 0.0
            for (j in 0 until 4) { upTo += parts.getOrElse(j) { 0.0 } / sum; out[at + 8 + j] = if (j >= parts.lastIndex) 1f else upTo.toFloat() }
        }
        return out
    }

    private companion object { val white = floatArrayOf(1f, 1f, 1f) }
}
