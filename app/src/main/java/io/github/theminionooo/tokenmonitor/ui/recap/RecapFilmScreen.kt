package io.github.theminionooo.tokenmonitor.ui.recap

import android.graphics.SurfaceTexture
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.newReportFile
import io.github.theminionooo.tokenmonitor.data.shareReportFile
import io.github.theminionooo.tokenmonitor.domain.RecapChapter
import io.github.theminionooo.tokenmonitor.ui.appText
import io.github.theminionooo.tokenmonitor.ui.formatPercent
import java.io.File
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Everything one video is made of. */
private class Filming(val show: Show, val shape: FilmShape, val file: File) {
    val stage = RecapStage(show.scenes, still = false)
    val player = RecapPlayer(show.data, stage, still = false, autoplay = false, film = true)
    val film = RecapFilm(stage, shape, file)
}

/** Lets the reader choose a shape and what to leave out, makes the video while showing it, and hands it over. */
@Composable
internal fun FilmMaker(show: Show, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var shape by rememberSaveable { mutableStateOf(FilmShape.Portrait) }
    var cost by rememberSaveable { mutableStateOf(false) }
    var names by rememberSaveable { mutableStateOf(true) }
    var making by remember { mutableStateOf(false) }
    var filming by remember { mutableStateOf<Filming?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var failed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var ready by rememberSaveable { mutableStateOf<String?>(null) }
    val done = ready?.let(::File)?.takeIf { it.isFile }
    val words = rememberGraphicsLayer()
    val title = appText(R.string.recap_card_title, "My %1\$s with AI", show.data.range.longTitle())
    BackHandler { if (making) making = false else onClose() }
    DisposableEffect(view, making) { view.keepScreenOn = making; onDispose { view.keepScreenOn = false } }

    if (making) LaunchedEffect(Unit) {
        progress = 0f; failed = false; saved = false
        var file: File? = null
        var set: Filming? = null
        try {
            set = withContext(Dispatchers.Default) {
                val target = newReportFile(context, "token-monitor-${show.data.range.id}-", ".mp4").also { file = it }
                Filming(show.forFilm(cost, names), shape, target)
            }
            set.film.open()
            filming = set
            record(set, words) { progress = it }
            ready = set.file.path
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            withContext(NonCancellable) { set?.film?.close() }
            filming = null
            if (ready != file?.path) file?.delete()
        }
        // A cancelled one never gets here, so it can't stop the next.
        making = false
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { to ->
        val from = done
        if (to != null && from != null) scope.launch {
            try {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(to)!!.use { out -> from.inputStream().use { it.copyTo(out) } } }
                saved = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
        }
    }

    // Everything behind stays out of reach.
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0E1517)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.testTag("recap film")) {
        filming?.let { set -> key(set) { Words(set, words) } }
        val wide = maxWidth > maxHeight
        val picture = @Composable { room: Modifier ->
            Box(room, contentAlignment = Alignment.Center) {
                val frame = Modifier.aspectRatio(shape.width / shape.height.toFloat(), matchHeightConstraintsFirst = shape != FilmShape.Wide).clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp))
                val set = filming
                when {
                    set != null -> Preview(set.film, frame)
                    done != null && !making -> Playback(done, frame)
                    else -> Box(frame.background(Brush.verticalGradient(listOf(Color(0xFF1D4A44), Color(0xFF0E1517)))), contentAlignment = Alignment.Center) {
                        Text(show.data.range.longTitle(), Modifier.padding(16.dp).clearAndSetSemantics { }, style = recapStyle(28, FontWeight.Black, 1.1f), textAlign = TextAlign.Center)
                    }
                }
            }
        }
        val controls = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    making -> {
                        Text(appText(R.string.recap_making, "Making your video: %1\$s", formatPercent(floor(progress * 100.0))), style = recapStyle(16, FontWeight.Bold))
                        Box(Modifier.fillMaxWidth().height(4.dp).drawBehind {
                            val round = CornerRadius(size.height / 2)
                            drawRoundRect(Color(0x59FFFFFF), cornerRadius = round)
                            drawRoundRect(RecapMint, size = Size(size.width * progress, size.height), cornerRadius = round)
                        })
                        Text(appText(R.string.recap_making_note, "Keep this page open until it is done."), style = recapStyle(14).copy(color = RecapMuted))
                        RecapButton(appText(R.string.ui_cancel_77dfd, "Cancel"), Modifier.fillMaxWidth()) { making = false }
                    }
                    done != null -> {
                        if (saved) Text(appText(R.string.recap_video_saved, "Saved to your files."), style = recapStyle(14).copy(color = RecapMuted))
                        RecapButton(appText(R.string.ui_share_09ca5, "Share"), Modifier.fillMaxWidth(), filled = true) { shareReportFile(context, done, "video/mp4", title) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecapButton(appText(R.string.hub_profile_save, "Save"), Modifier.weight(1f)) { saver.launch("token-monitor-${show.data.range.id}.mp4") }
                            RecapButton(appText(R.string.recap_video_again, "Make another"), Modifier.weight(1f)) { ready = null; saved = false }
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((choice, label) in listOf(FilmShape.Portrait to appText(R.string.recap_portrait, "Portrait"), FilmShape.Square to appText(R.string.recap_square, "Square"), FilmShape.Wide to appText(R.string.recap_wide, "Wide")))
                                RecapButton(label, Modifier.weight(1f), chosen = shape == choice) { shape = choice }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (show.data.priced) RecapButton(appText(R.string.recap_show_cost, "Cost"), Modifier.weight(1f), chosen = cost) { cost = !cost }
                            RecapButton(appText(R.string.recap_show_names, "Names"), Modifier.weight(1f), chosen = names) { names = !names }
                        }
                        Text(if (failed) appText(R.string.recap_video_failed, "The video could not be made. Try again.")
                            else appText(R.string.recap_video_note, "About a minute long and without sound. It is made on this phone and goes nowhere until you share it."), style = recapStyle(14).copy(color = RecapMuted))
                        RecapButton(appText(R.string.recap_make_video, "Make a video"), Modifier.fillMaxWidth(), filled = true) { making = true }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize().insetsTop().insetsBottom().padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(appText(R.string.recap_video_title, "Recap video"), Modifier.weight(1f).semantics { heading() }, style = recapStyle(20, FontWeight.Bold))
                TopButton("×", appText(R.string.ui_close_bbfa7, "Close")) { making = false; onClose() }
            }
            if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.weight(.5f).fillMaxHeight())
                Box(Modifier.weight(.5f).verticalScroll(rememberScrollState())) { controls() }
            } else {
                picture(Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp))
                controls()
            }
        }
    }
}

/** Steps through the story. Each picture waits for its words, so a slow phone takes longer but skips nothing. */
private suspend fun record(set: Filming, words: GraphicsLayer, onProgress: (Float) -> Unit) {
    val player = set.player
    var step = 0f
    // The words are measured first, because the scenes make room for them.
    set.film.scene(0f)
    repeat(2) { drawn() }
    while (!player.filmDone) {
        set.film.scene(step)
        drawn()
        set.film.frame(words)
        step = player.filmRate / FILM_FPS
        player.tick(step)
        onProgress((player.index + (player.time / player.length).unit()) / player.data.chapters.size)
    }
    set.film.finish()
}

/** Returns once the screen has composed and drawn everything that changed so far. */
private suspend fun drawn() {
    Snapshot.sendApplyNotifications()
    withFrameNanos { }
    // Drawing comes last in a frame, so whatever is posted now runs right after it.
    suspendCancellableCoroutine { next -> Handler(Looper.getMainLooper()).post { next.resumeWith(Result.success(Unit)) } }
}

/** The words of the video at its own size. They only go to [layer], never to the screen. */
@Composable
private fun Words(set: Filming, layer: GraphicsLayer) {
    val player = set.player
    val stage = set.stage
    val show = set.show
    val size = set.film.size
    val wide = set.shape == FilmShape.Wide
    val month = show.data.range.month != null
    CompositionLocalProvider(LocalDensity provides set.film.density) {
        Box(
            Modifier.layout { measurable, _ ->
                val page = measurable.measure(Constraints.fixed(size.width, size.height))
                layout(0, 0) { page.place(0, 0) }
            }.clearAndSetSemantics { }.drawWithContent { layer.record(size = size) { this@drawWithContent.drawContent() } },
        ) {
            if (player.chapter == RecapChapter.Share) FittedCard(show, show.data.priced, true, set.shape != FilmShape.Portrait, Modifier.fillMaxSize().padding(24.dp))
            else {
                stage.side = if (wide) .24f else 0f
                if (wide) Box(Modifier.fillMaxHeight().fillMaxWidth(.62f).background(Brush.horizontalGradient(0f to RecapGround, .78f to RecapGround, 1f to Color.Transparent)))
                Labels(player, stage, show)
                if (wide && player.chapter == RecapChapter.Race) Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.5f)) { Race(player, show) }
                var head by remember { mutableIntStateOf(0) }
                var foot by remember { mutableIntStateOf(0) }
                val top = if (wide) 0f else head / size.height.toFloat() + .02f
                val bottom = if (wide || !player.hasFoot()) .96f else .98f - foot / size.height.toFloat()
                SideEffect { stage.open = floatArrayOf((bottom - top).coerceAtLeast(.1f), (bottom + top) / 2) }
                Column(if (wide) Modifier.fillMaxHeight().fillMaxWidth(.48f) else Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxWidth().onSizeChanged { head = it.height }.then(if (wide) Modifier else Modifier.backing(top = true)).padding(start = 22.dp, end = 22.dp, top = 20.dp)) {
                        Row(Modifier.padding(bottom = 6.dp)) {
                            Text(player.chapter.title(month), Modifier.weight(1f), style = recapStyle(14, FontWeight.Medium))
                            if (player.chapter != RecapChapter.Open) Text("Token Monitor", style = recapStyle(14, FontWeight.Medium).copy(color = RecapMint))
                        }
                        key(player.index) { ChapterHead(player) }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { if (!wide && player.chapter == RecapChapter.Race) Race(player, show) }
                    if (player.hasFoot()) Box(Modifier.fillMaxWidth().onSizeChanged { foot = it.height }.then(if (wide) Modifier else Modifier.backing(top = false)).padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 20.dp)) {
                        key(player.index) { ChapterFoot(player, show.toolColors, show.modelColors) { } }
                    }
                }
            }
        }
    }
}

/** The video as it is being made. */
@Composable
private fun Preview(film: RecapFilm, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    AndroidView(
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) { scope.launch { film.show(surface, IntSize(width, height)) } }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) { scope.launch { film.show(surface, IntSize(width, height)) } }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        // The film may be drawing on it right now, so it goes once that is over.
                        film.leave { surface.release() }
                        return false
                    }
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun Playback(file: File, modifier: Modifier) = AndroidView(
    factory = { context ->
        VideoView(context).apply {
            // Without sound there is no reason to stop someone's music.
            setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
            setOnPreparedListener { it.isLooping = true; it.start() }
            setOnErrorListener { _, _, _ -> true }
            setVideoURI(Uri.fromFile(file))
        }
    },
    onRelease = { it.stopPlayback() },
    modifier = modifier,
)
