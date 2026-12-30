package io.github.theminionooo.tokenmonitor.ui.recap

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.SurfaceHolder
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.shareUsageReport
import io.github.theminionooo.tokenmonitor.domain.RecapChapter
import io.github.theminionooo.tokenmonitor.domain.RecapData
import io.github.theminionooo.tokenmonitor.domain.RecapRange
import io.github.theminionooo.tokenmonitor.domain.RecapShare
import io.github.theminionooo.tokenmonitor.domain.RecapSource
import io.github.theminionooo.tokenmonitor.domain.Subscription
import io.github.theminionooo.tokenmonitor.domain.buildRecap
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.MutedCopy
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.appText
import io.github.theminionooo.tokenmonitor.ui.toolColor
import io.github.theminionooo.tokenmonitor.ui.vendorOf
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything Recap reads, prepared once per history. */
internal class RecapLibrary(val days: List<RecapSource>, val ranges: List<RecapRange>, val offer: RecapRange?, val subscriptions: List<Subscription>)

internal class Show(val data: RecapData, val scenes: RecapScenes, val ink: List<TowerInk>, val toolColors: List<Color>, val modelColors: List<Color>, val glyph: ShortArray) {
    /** The same story for a video, with its own sparks to move, and without costs or names when those stay private. */
    fun forFilm(cost: Boolean, names: Boolean): Show {
        fun List<RecapShare>.hidden(text: (Int) -> String) = if (names) this else mapIndexed { i, share -> if (share.name == null) share else share.copy(name = text(i + 1)) }
        val copy = RecapData(data.range, data.days, data.tools.hidden { appText(R.string.recap_hidden_tool, "Tool %1\$s", it) }, data.models.hidden { appText(R.string.recap_hidden_model, "Model %1\$s", it) },
            data.steps, data.value.takeIf { cost }, data.priced && cost, data.toolCount)
        return Show(copy, RecapScenes(copy, toolColors.floats(), modelColors.floats(), glyph), ink, toolColors, modelColors, glyph)
    }
}

private val slotColors = listOf(Color(0xFF5FC0CE), Color(0xFFE0906F), Color(0xFF5B98FF), Color(0xFFB7EAD4), Color(0xFFC79BFF))
private val otherColor = Color(0xFFB8C0CA)

/** The app's own tool colors, lightened until they glow on a dark scene and replaced when two would look the same. */
internal fun recapToolColors(palette: Palette, names: List<String?>): List<Color> {
    val used = mutableListOf<Color>()
    fun apart(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) > .45f
    for (name in names) {
        var color = name?.let(palette::toolColor) ?: otherColor
        val light = max(color.red, max(color.green, color.blue)) * .5f + (color.red * .3f + color.green * .59f + color.blue * .11f) * .5f
        if (light < .62f) { val k = (.62f - light) / (1 - light); color = Color(color.red + (1 - color.red) * k, color.green + (1 - color.green) * k, color.blue + (1 - color.blue) * k) }
        if (name != null && used.any { !apart(it, color) }) color = slotColors.firstOrNull { c -> used.all { apart(it, c) } } ?: color
        used += color
    }
    return used
}
internal fun recapModelColors(names: List<String?>): List<Color> = names.mapIndexed { i, name -> if (name == null) otherColor else slotColors[i % slotColors.size] }
private fun List<Color>.floats() = map { floatArrayOf(it.red, it.green, it.blue) }

/** The period's name drawn large, as the points sparks may sit on. */
private fun glyphPoints(lines: List<String>): ShortArray {
    val bitmap = createBitmap(300, 400)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER; color = -1; isFakeBoldText = true }
    lines.forEachIndexed { i, line ->
        paint.textSize = 226f
        paint.textSize = min(226f, 226f * 285 / paint.measureText(line).coerceAtLeast(1f))
        canvas.drawText(line, 150f, 104f + i * 196 - (paint.ascent() + paint.descent()) / 2, paint)
    }
    val pixels = IntArray(300 * 400)
    bitmap.getPixels(pixels, 0, 300, 0, 0, 300, 400)
    bitmap.recycle()
    val on = pixels.indices.filter { pixels[it] ushr 24 > 120 }
    return ShortArray(on.size * 2) { val p = on[it / 2]; (if (it % 2 == 0) p % 300 else p / 300).toShort() }
}

@Composable
internal fun RecapScreen(library: RecapLibrary, first: RecapRange, onClose: () -> Unit) {
    var rangeId by rememberSaveable { mutableStateOf(first.id) }
    val range = library.ranges.firstOrNull { it.id == rangeId } ?: first
    val palette = LocalPalette.current
    // The story is about the moment it was opened; live updates would restart it.
    val opened = remember { library }
    val show by produceState<Show?>(null, range.id) {
        value = null
        value = withContext(Dispatchers.Default) {
            buildRecap(opened.days, range, opened.subscriptions) { vendorOf(it) }?.let { data ->
                val tools = recapToolColors(palette, data.tools.map { it.name })
                val models = recapModelColors(data.models.map { it.name })
                val year = range.year.toString()
                val word = range.month?.let { listOf(data.range.title().let { full -> if (full.length <= 4) full else it.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, io.github.theminionooo.tokenmonitor.ui.AppLanguage.locale()) }.uppercase(), year.drop(2)) }
                    ?: listOf(year.take(2), year.drop(2))
                val glyph = glyphPoints(word)
                fun scenes() = RecapScenes(data, tools.floats(), models.floats(), glyph)
                Show(data, scenes(), towerInk(scenes()), tools, models, glyph)
            }
        }
    }
    BackHandler(onBack = onClose)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, 1.3f))) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0E1517)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } }.testTag("recap")) {
            show?.takeIf { it.data.range.id == range.id }?.let { key(range.id) { Playing(it, opened.ranges, { next -> rangeId = next.id }, onClose) } }
        }
    }
}

@Composable
private fun Playing(show: Show, ranges: List<RecapRange>, onRange: (RecapRange) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val still = !LocalInteractionMotion.current
    val exploring = remember { (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager).isTouchExplorationEnabled }
    val drawable = remember { canDrawScenes() }
    val stage = remember { RecapStage(show.scenes, still) }
    var chapter by rememberSaveable { mutableIntStateOf(0) }
    var tool by rememberSaveable { mutableStateOf<Int?>(null) }
    var weekday by rememberSaveable { mutableStateOf<Int?>(null) }
    val player = remember { RecapPlayer(show.data, stage, still, autoplay = !exploring, buzz = view::buzz).also { if (chapter > 0) it.restore(chapter, tool, weekday) } }
    LaunchedEffect(player.index, player.toolGuess, player.dayGuess) { chapter = player.index; tool = player.toolGuess; weekday = player.dayGuess }
    if (!still) LaunchedEffect(player) {
        var last = 0L
        while (true) withInfiniteAnimationFrameNanos { now -> if (last != 0L) player.tick(min(.05f, (now - last) / 1e9f)); last = now }
    }
    // Only while it moves on by itself, so a phone put down on a waiting page can sleep.
    val running = !still && !exploring && player.length > 0 && !player.asking
    DisposableEffect(view, running) { view.keepScreenOn = running; onDispose { view.keepScreenOn = false } }

    var foot by remember { mutableIntStateOf(0) }
    var filming by rememberSaveable { mutableStateOf(false) }
    val onFilm = { filming = true }.takeIf { drawable && !stage.failed }
    // Over the words too: buttons take their own presses, everything else reaches the scene.
    BoxWithConstraints(Modifier.fillMaxSize().touching(player, stage) { foot }) {
        val wide = maxWidth > maxHeight
        stage.side = if (wide) .24f else 0f
        // The video has scenes of its own, and one phone draws only one of them well.
        if (drawable && !filming) Scene(stage, still) else Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(stage.glow.map { Color(it[0], it[1], it[2]) })) })
        val next = appText(R.string.recap_next, "Next")
        val back = appText(R.string.recap_back, "Back")
        val title = player.chapter.title(show.data.range.month != null)
        // While the video page covers the story, a screen reader must not find it.
        val reachable = if (filming) Modifier.clearAndSetSemantics { } else Modifier
        Box(Modifier.fillMaxSize().testTag("recap scene").semantics {
            contentDescription = title
            customActions = listOf(CustomAccessibilityAction(next) { player.go(1); true }, CustomAccessibilityAction(back) { player.go(-1); true })
        }.then(reachable))
        val column = if (wide) Modifier.fillMaxHeight().fillMaxWidth(.48f) else Modifier.fillMaxSize()
        // Words always sit on their own dark backing, never straight on the scene.
        if (wide) Box(Modifier.fillMaxHeight().fillMaxWidth(.62f).background(Brush.horizontalGradient(0f to RecapGround, .78f to RecapGround, 1f to Color.Transparent)))
        Labels(player, stage, show)
        if (wide && player.chapter == RecapChapter.Race) Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.5f).insetsTop().insetsBottom()) { Race(player, show) }
        if (wide && player.chapter == RecapChapter.Share) ShareChapter(show, true, onFilm, reachable.fillMaxSize().insetsTop().insetsBottom())
        var head by remember { mutableIntStateOf(0) }
        val whole = constraints.maxHeight.toFloat()
        val top = if (wide) 0f else head / whole + .02f
        val bottom = if (wide || !player.hasFoot()) .96f else .98f - foot / whole
        SideEffect {
            stage.open = floatArrayOf((bottom - top).coerceAtLeast(.1f), (bottom + top) / 2)
            stage.redraw()
        }
        Column(reachable.then(column)) {
            Column(Modifier.fillMaxWidth().onSizeChanged { head = it.height }.then(if (wide) Modifier else Modifier.backing(top = true)).insetsTop().padding(start = 22.dp, end = 10.dp)) {
                Progress(player)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = recapStyle(14, FontWeight.Medium))
                    if (still || exploring) { TopButton("‹", back) { player.go(-1) }; TopButton("›", next) { player.go(1) } }
                    TopButton("×", appText(R.string.ui_close_bbfa7, "Close"), onClose)
                }
                if (player.chapter != RecapChapter.Share) Box(Modifier.padding(end = 12.dp, top = 4.dp)) { key(player.index, player.asking) { ChapterHead(player) } }
            }
            if (player.chapter == RecapChapter.Share) { if (!wide) ShareChapter(show, false, onFilm, Modifier.weight(1f).insetsBottom()) }
            else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { if (!wide && player.chapter == RecapChapter.Race) Race(player, show) }
                if (player.hasFoot()) Box(
                    Modifier.fillMaxWidth().heightIn(max = this@BoxWithConstraints.maxHeight * .56f).onSizeChanged { foot = it.height }.then(if (wide) Modifier else Modifier.backing(top = false)).insetsBottom()
                        .verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 20.dp),
                ) {
                    key(player.index, player.asking) {
                        ChapterFoot(player, show.toolColors, show.modelColors) {
                            Column(Modifier.arriving(player, .4f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!drawable || stage.failed) MutedCopy(appText(R.string.recap_no_scenes, "This phone can't draw the 3D scenes, so only the figures are shown."))
                                RangeChoice(show.data.range, ranges, onRange)
                                RecapButton(appText(R.string.recap_begin, "Begin"), Modifier.fillMaxWidth(), filled = true) { player.go(1) }
                            }
                        }
                    }
                }
            }
        }
        if (filming) FilmMaker(show) { filming = false }
    }
}

@Composable internal fun Modifier.insetsTop() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
@Composable internal fun Modifier.insetsBottom() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))

/** Solid behind the words, then fading out over the scene past their edge. */
internal fun Modifier.backing(top: Boolean): Modifier = drawBehind {
    val fade = 44.dp.toPx()
    drawRect(RecapGround)
    if (top) drawRect(Brush.verticalGradient(listOf(RecapGround, Color.Transparent), size.height, size.height + fade), Offset(0f, size.height), Size(size.width, fade))
    else drawRect(Brush.verticalGradient(listOf(Color.Transparent, RecapGround), -fade, 0f), Offset(0f, -fade), Size(size.width, fade))
}

@Composable
internal fun TopButton(sign: String, label: String, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Text(sign, style = recapStyle(24)) }

@Composable
private fun Progress(player: RecapPlayer) = Canvas(Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp).height(3.dp)) {
    val n = player.data.chapters.size
    val gap = 4.dp.toPx()
    val w = (size.width - gap * (n - 1)) / n
    for (i in 0 until n) {
        val part = when { i < player.index -> 1f; i > player.index -> 0f; player.length == 0f || player.asking || player.still -> 1f; else -> (player.time / player.length).unit() }
        val round = CornerRadius(size.height / 2)
        drawRoundRect(Color(0x59FFFFFF), Offset(i * (w + gap), 0f), Size(w, size.height), round)
        if (part > 0) drawRoundRect(Color.White, Offset(i * (w + gap), 0f), Size(w * part, size.height), round)
    }
}

@Composable
private fun RangeChoice(current: RecapRange, ranges: List<RecapRange>, onRange: (RecapRange) -> Unit) {
    if (ranges.size < 2) return
    var open by remember { mutableStateOf(false) }
    if (!open) RecapButton(appText(R.string.recap_choose, "Choose a year or month"), Modifier.fillMaxWidth()) { open = true }
    else Column(Modifier.fillMaxWidth().heightIn(max = 230.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ranges.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { range -> RecapButton(range.longTitle(), Modifier.weight(1f), chosen = range.id == current.id) { open = false; if (range.id != current.id) onRange(range) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Scene(stage: RecapStage, still: Boolean) {
    val owner = LocalLifecycleOwner.current
    var surface by remember { mutableStateOf<GLSurfaceView?>(null) }
    DisposableEffect(owner, surface) {
        val target = surface
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) target?.onResume() else if (event == Lifecycle.Event.ON_PAUSE) target?.onPause()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    AndroidView(
        factory = { context ->
            object : GLSurfaceView(context) {
                // Very dense screens gain nothing from more pixels here, only heat.
                override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
                    super.onSizeChanged(w, h, oldw, oldh)
                    val short = min(w, h)
                    if (short > 1080) holder.setFixedSize(w * 1080 / short, h * 1080 / short) else holder.setSizeFromLayout()
                }

                // A scene that stands still draws once, which can land before a returning surface has its final size.
                override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
                    super.surfaceChanged(holder, format, w, h)
                    if (still) for (wait in longArrayOf(50, 300, 1000)) postDelayed(::requestRender, wait)
                }
            }.apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setEGLContextClientVersion(3)
                setEGLConfigChooser(8, 8, 8, 0, 16, 0)
                setRenderer(stage)
                if (still) {
                    renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    stage.redraw = ::requestRender
                }
                surface = this
            }
        },
        onRelease = { stage.redraw = {}; it.onPause() },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun View.buzz(kind: Buzz) {
    val newer = Build.VERSION.SDK_INT >= 30
    performHapticFeedback(when (kind) {
        Buzz.Tick -> HapticFeedbackConstants.CLOCK_TICK
        Buzz.Right -> if (newer) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP
        Buzz.Wrong -> if (newer) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.KEYBOARD_TAP
        Buzz.Big -> HapticFeedbackConstants.LONG_PRESS
    })
}

/** Drag to turn, slide to visit a day or drive, hold to pause, tap the sides to move on or back. */
private fun Modifier.touching(player: RecapPlayer, stage: RecapStage, foot: () -> Int): Modifier = pointerInput(player) {
    val at = FloatArray(3)
    awaitEachGesture {
        val down = awaitFirstDown()
        val began = down.uptimeMillis
        var far = 0f
        fun light(p: Offset, on: Float) { stage.touch = floatArrayOf(p.x / size.width * 2 - 1, 1 - p.y / size.height * 2, on) }
        light(down.position, 1f)
        player.held = true
        var released = began
        var completed = false
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                released = change.uptimeMillis
                if (!change.pressed) { completed = !change.isConsumed; break }
                // The words are being scrolled.
                if (change.isConsumed) break
                val moved = change.positionChange()
                far = max(far, hypot(change.position.x - down.position.x, change.position.y - down.position.y))
                light(change.position, 1f)
                if (far < 9.dp.toPx()) continue
                change.consume()
                val upright = player.chapter == RecapChapter.Period || player.chapter == RecapChapter.City
                stage.turn(moved.x / density, moved.y / density, upright)
                if (player.chapter == RecapChapter.City) player.drive(-moved.y / density * .022f)
                else if (player.chapter == RecapChapter.Period && player.beat > 0 && abs(change.position.y - down.position.y) > 14.dp.toPx()) stage.view?.let { v ->
                    val scale = size.height / v.height
                    val top = v.project(0f, 1.3f, 0f, at)[1] * scale
                    val bottom = v.project(0f, -1.3f, 0f, at)[1] * scale
                    player.visit(((bottom - change.position.y) / (bottom - top) * player.data.days.size).toInt().coerceIn(0, player.data.days.lastIndex))
                }
            }
        } finally {
            player.held = false
            light(down.position, 0f)
            stage.release()
        }
        if (!completed || far >= 9.dp.toPx() || released - began > 330) return@awaitEachGesture
        // A near miss between the answers is not a wish to skip the question.
        if (player.asking && player.hasFoot() && down.position.y > size.height - foot()) return@awaitEachGesture
        if (player.chapter == RecapChapter.Week && player.asking) stage.view?.let { v ->
            v.project(0f, 0f, 0f, at)
            val x = down.position.x - at[0] * size.width / v.width
            val y = down.position.y - at[1] * size.height / v.height
            val reach = hypot(x, y) / min(size.width.toFloat(), size.height * .6f)
            if (reach in .06f..<.52f) { player.guessDay(((atan2(x, -y) + TAU / 14 + TAU) % TAU / TAU * 7).toInt().coerceIn(0, 6)); return@awaitEachGesture }
        }
        if (player.chapter != RecapChapter.Open && player.chapter != RecapChapter.Share) player.go(if (down.position.x < size.width * .33f) -1 else 1)
    }
}

// ---- words that live in the scene
private class Tag(val measurer: TextMeasurer, val plain: TextStyle, val strong: TextStyle)

/** Each label carries its own dark plate, so it reads over windows and sparks alike. */
private fun DrawScope.tag(tags: Tag, text: String, x: Float, y: Float, alpha: Float, strong: Boolean = false, zoom: Float = 1f) {
    if (alpha < .03f || !x.isFinite() || !y.isFinite()) return
    val words = tags.measurer.measure(text, if (strong) tags.strong else tags.plain, maxLines = 1, softWrap = false)
    val padX = 7.dp.toPx()
    val padY = 2.dp.toPx()
    val w = words.size.width + padX * 2
    val h = words.size.height + padY * 2
    val cx = x.coerceIn(w * zoom / 2 + 4.dp.toPx(), max(w * zoom / 2 + 4.dp.toPx(), size.width - w * zoom / 2 - 4.dp.toPx()))
    scale(zoom, zoom, Offset(cx, y)) {
        drawRoundRect(RecapGround.copy(alpha = RecapGround.alpha * alpha), Offset(cx - w / 2, y - h / 2), Size(w, h), CornerRadius(7.dp.toPx()))
        drawText(words, Color.White, Offset(cx - words.size.width / 2f, y - words.size.height / 2f), alpha)
    }
}

/** How many labels to skip so that neighbors this far apart do not touch. */
private fun DrawScope.everyNth(gap: Float) = if (gap <= 0) 1 else ceil(19.sp.toPx() / gap).toInt().coerceAtLeast(1)

@Composable
internal fun Labels(player: RecapPlayer, stage: RecapStage, show: Show) {
    val measurer = rememberTextMeasurer(64)
    val tags = remember(measurer) { Tag(measurer, recapStyle(13, FontWeight.Medium, 1.2f), recapStyle(13, FontWeight.Bold, 1.2f)) }
    val d = show.data
    val steps = remember(d) { d.steps.map { d.stepName(it) } }
    val brief = remember(d) { d.steps.map { d.stepName(it, short = true) } }
    val days = remember { List(7) { weekday(it, short = true) } }
    val peak = remember(d) { "${d.days[d.peak].date.brief()} · ${compact(d.days[d.peak].tokens.toDouble())}" }
    val usual = appText(R.string.recap_usual_day, "A usual day")
    val paid = appText(R.string.recap_paid, "Paid")
    val used = appText(R.string.recap_used, "Used")
    val at = remember { FloatArray(3) }
    Canvas(Modifier.fillMaxSize()) {
        val time = player.time
        val v = stage.view ?: return@Canvas
        val scaleX = size.width / v.width
        val scaleY = size.height / v.height
        fun spot(x: Float, y: Float, z: Float): FloatArray { v.project(x, y, z, at); at[0] *= scaleX; at[1] *= scaleY; return at }
        fun since(second: Float) = if (player.still) 1f else ((time - second) / .5f).unit()
        val scenes = stage.scenes
        val n = d.steps.size
        when (player.chapter) {
            RecapChapter.Period -> if (player.beat > 0) {
                val visited = player.visited
                val on = visited?.let { day -> d.steps.indexOfLast { it.firstDay <= day } }
                val from = player.beatStart + .3f
                val every = everyNth(abs(spot(0f, 1.3f, 0f)[1] - spot(0f, -1.3f, 0f)[1]) / n)
                d.steps.forEachIndexed { i, step ->
                    if (i % every != 0 && i != on) return@forEachIndexed
                    val next = d.steps.getOrNull(i + 1)?.firstDay ?: d.days.size
                    val y = spot(0f, (scenes.dayY(step.firstDay) + scenes.dayY(next - 1)) / 2, 0f)[1]
                    tag(tags, brief[i], if (stage.side > 0) size.width * .54f else 0f, y, since(from) * (if (on == null || on == i) 1f else .8f), on == i)
                }
                if (visited == null) {
                    val a = scenes.dayAngle(d.peak)
                    val out = .4f + scenes.reach(d.peak) * .55f
                    val p = spot(cos(a) * out, scenes.dayY(d.peak), sin(a) * out)
                    tag(tags, peak, p[0], p[1], since(from + .4f) * ((p[0] / size.width - .5f) * 20).unit(), true)
                }
            }
            RecapChapter.City -> {
                val ride = scenes.ride(time)
                if (ride.lift < .05f && ride.peak < .3f) for (i in n - 1 downTo 0) {
                    val p = spot(0f, 1.62f, scenes.signs[i])
                    val w = p[2]
                    if (w > 1.3f && w < 11) tag(tags, steps[i], p[0], p[1], ((11 - w) / 3).unit() * ((w - 1.3f) * 2).unit() * since(.6f), true, (9 / w).coerceIn(1f, 2.6f))
                }
                if (ride.lift < .05f) {
                    var count = 0
                    val taken = FloatArray(8)
                    for (b in scenes.buildings) {
                        if (count > 3) break
                        if (b.far || b.height < 2.1f || b === scenes.tallest) continue
                        val p = spot(b.x - b.side * b.width / 2, 1.05f, b.z + b.depth / 2)
                        val w = p[2]
                        if (w > 2.3f && w < 6.5f && p[0] > size.width * .07f && p[0] < size.width * .93f &&
                            (0 until count).none { abs(taken[it * 2] - p[0]) < 62.dp.toPx() && abs(taken[it * 2 + 1] - p[1]) < 26.dp.toPx() }) {
                            taken[count * 2] = p[0]; taken[count * 2 + 1] = p[1]; count++
                            tag(tags, compact(d.days[b.day].tokens.toDouble()), p[0], p[1], ((6.5f - w) * 2).unit() * ((w - 2.3f) * 3).unit())
                        }
                    }
                }
                if (ride.lift > .8f) { val b = scenes.tallest; val p = spot(b.x, b.height + .7f, b.z); if (p[2] > 1 && p[1] > size.height * .3f) tag(tags, peak, p[0], p[1], (ride.lift - .8f) * 5, true) }
            }
            RecapChapter.Tools -> if (!player.asking) d.tools.take(4).forEachIndexed { i, tool ->
                val a = i / d.tools.size.toFloat() * TAU + .86f * 4.1f
                val p = spot(cos(a) * 1.02f, .1f, sin(a) * 1.02f)
                tag(tags, tool.toolName(), p[0], p[1], since(.9f), true)
            }
            RecapChapter.Models -> if (player.beat == 0) for (i in 0 until n) {
                if (i % everyNth(abs(spot(0f, 1.25f, 0f)[1] - spot(0f, -1.25f, 0f)[1]) / n) != 0 && i != player.passing) continue
                val y = 1.25f - 2.5f * (i + .5f) / n
                val p = spot(0f, y, 0f)
                val cx = p[0]; val cy = p[1]
                val e = spot(scenes.stepRadius(i) * cos(v.yaw), y, scenes.stepRadius(i) * -sin(v.yaw))
                tag(tags, brief[i], cx + abs(e[0] - cx) + 26.dp.toPx(), cy, since(1.2f) * if (player.passing == i) 1f else .8f, player.passing == i)
            }
            RecapChapter.Week -> for (w in 0..6) {
                val a = TAU / 4 - w / 7f * TAU
                val out = if (player.asking) .84f else max(.55f, .5f + .5f * (d.weekdays[w] / d.weekdays[d.busiestWeekday]).toFloat())
                val p = spot(cos(a) * out, sin(a) * out, 0f)
                tag(tags, days[w], p[0], p[1], since(.6f), !player.asking && w == d.busiestWeekday)
            }
            RecapChapter.Peak -> if (player.beat > 0) {
                var p = spot(-.96f + scenes.usualBall * 2 + .3f, -1.32f + scenes.usualBall, .5f)
                if (player.beat == 1) tag(tags, usual, p[0], p[1], since(3.6f))
                p = spot(0f, .94f - scenes.peakBall * 2 - .12f, 0f)
                if (player.beat == 1) tag(tags, peak, p[0], p[1], since(3.6f), true)
            }
            RecapChapter.Value -> {
                var p = spot(-.47f, -1.12f + 6 * scenes.coinStep + .16f, 0f)
                tag(tags, paid, p[0], p[1], since(1.2f), true)
                p = spot(.44f, -1.12f + 6 * scenes.coin * scenes.coinStep + .16f, 0f)
                tag(tags, used, p[0], p[1], since(3f), true)
            }
            else -> Unit
        }
    }
}

/** Every tool's running total from the first step to the last. */
@Composable
internal fun Race(player: RecapPlayer, show: Show) {
    val d = show.data
    val measurer = rememberTextMeasurer(64)
    val racers = d.tools.indices.filter { d.tools[it].name != null }
    val places = remember(d) { FloatArray(d.tools.size) { it.toFloat() } }
    val names = remember(d) { d.tools.map { it.toolName() } }
    val steps = remember(d) { d.steps.map { d.stepName(it) } }
    Canvas(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 22.dp).height((48 * racers.size + 34).dp + with(LocalDensity.current) { (17 * racers.size + 22).sp.toDp() })) {
        val n = d.steps.size
        val q = if (player.still) n.toFloat() else ((player.time - .7f) / 6).unit() * n
        val sums = DoubleArray(d.tools.size)
        d.steps.forEachIndexed { i, step -> val part = (q - i).unit(); if (part > 0) for (t in racers) sums[t] += step.tools[t] * part }
        val top = racers.maxOf { sums[it] }.coerceAtLeast(1.0)
        drawRoundRect(RecapGround, size = size, cornerRadius = CornerRadius(16.dp.toPx()))
        val pad = 12.dp.toPx()
        val room = size.width - pad * 2
        val label = measurer.measure(steps[min(n - 1, q.toInt())], recapStyle(20, FontWeight.Black, 1.1f), maxLines = 1)
        drawText(label, Color.White, Offset(size.width - pad - label.size.width, 9.dp.toPx()))
        val row = (size.height - 22.dp.toPx() - label.size.height) / racers.size
        racers.sortedByDescending { sums[it] }.forEachIndexed { place, t ->
            places[t] += (place - places[t]) * if (player.still) 1f else .16f
            val y = 16.dp.toPx() + label.size.height + places[t] * row
            val amount = measurer.measure(compact(sums[t]), recapStyle(14, FontWeight.Bold, 1.15f), maxLines = 1)
            val name = measurer.measure(names[t], recapStyle(14, FontWeight.Medium, 1.15f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = (room - amount.size.width - pad).toInt().coerceAtLeast(1)))
            drawText(name, Color.White, Offset(pad, y))
            drawText(amount, Color.White, Offset(size.width - pad - amount.size.width, y))
            drawRoundRect(show.toolColors[t], Offset(pad, y + amount.size.height + 4.dp.toPx()), Size(max(6.dp.toPx(), room * (sums[t] / top).toFloat()), (row - amount.size.height - 14.dp.toPx()).coerceIn(4.dp.toPx(), 26.dp.toPx())), CornerRadius(7.dp.toPx()))
        }
    }
}

/** Laid out at one size and scaled to the space, so the picture looks the same from every phone. */
@Composable
internal fun FittedCard(show: Show, cost: Boolean, names: Boolean, square: Boolean, modifier: Modifier, drawing: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val shape = if (square) 1f else .64f
        val width = minOf(maxWidth, maxHeight * shape)
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * (width / 330.dp), 1f)) {
            RecapCard(show.data, show.ink, cost, names, square, Modifier.size(330.dp, 330.dp / shape).then(drawing))
        }
    }
}

@Composable
private fun ShareChapter(show: Show, wide: Boolean, onFilm: (() -> Unit)?, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var cost by rememberSaveable { mutableStateOf(false) }
    var names by rememberSaveable { mutableStateOf(true) }
    var square by rememberSaveable { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val title = appText(R.string.recap_card_title, "My %1\$s with AI", show.data.range.longTitle())
    val card = @Composable { room: Modifier ->
        FittedCard(show, cost, names, square, room, Modifier.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        })
    }
    val controls = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (show.data.priced) RecapButton(appText(R.string.recap_show_cost, "Cost"), Modifier.weight(1f), chosen = cost) { cost = !cost }
                RecapButton(appText(R.string.recap_show_names, "Names"), Modifier.weight(1f), chosen = names) { names = !names }
                RecapButton(appText(R.string.recap_square, "Square"), Modifier.weight(1f), chosen = square) { square = !square }
            }
            if (failed) Text(appText(R.string.recap_share_failed, "The picture could not be shared. Try again."),
                Modifier.background(RecapGround, RoundedCornerShape(8.dp)).padding(8.dp), style = recapStyle(14))
            RecapButton(appText(R.string.ui_share_09ca5, "Share"), Modifier.fillMaxWidth(), filled = true) {
                if (sharing) return@RecapButton
                sharing = true
                failed = false
                scope.launch {
                    try {
                        shareUsageReport(context, layer.toImageBitmap().asAndroidBitmap(), show.data.range.end, title)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        sharing = false
                    }
                }
            }
            if (onFilm != null) RecapButton(appText(R.string.recap_make_video, "Make a video"), Modifier.fillMaxWidth(), onClick = onFilm)
        }
    }
    if (wide) Row(modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.weight(.46f)) { controls() }
        card(Modifier.weight(.54f).fillMaxHeight().padding(top = 12.dp))
    } else Column(modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        card(Modifier.weight(1f).fillMaxWidth())
        controls()
    }
}
