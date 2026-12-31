package io.github.theminionooo.tokenmonitor.ui.recap

import android.graphics.PorterDuff
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

internal const val FILM_FPS = 30
private const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC

/** The shapes a video can have, and how many of a phone's points its short side stands for. */
internal enum class FilmShape(val width: Int, val height: Int, val short: Int) { Portrait(1080, 1920, 360), Square(1080, 1080, 480), Wide(1920, 1080, 450) }

private fun format(size: IntSize) = MediaFormat.createVideoFormat(MIME, size.width, size.height).apply {
    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
    setInteger(MediaFormat.KEY_BIT_RATE, size.width * size.height * 5 / 2)
    setInteger(MediaFormat.KEY_FRAME_RATE, FILM_FPS)
    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
}

/** The encoder this phone has for [shape], at two thirds of the size when it can't do the whole one. */
private fun encoderFor(shape: FilmShape): Pair<String, IntSize> {
    val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS)
    for (size in listOf(IntSize(shape.width, shape.height), IntSize(shape.width * 2 / 3, shape.height * 2 / 3))) {
        // The frame rate only confuses this lookup on older phones.
        codecs.findEncoderForFormat(MediaFormat.createVideoFormat(MIME, size.width, size.height))?.let { return it to size }
    }
    throw IOException("No video encoder")
}

/**
 * Turns the scenes of [stage] and the words over them into a silent MP4, one frame at a time. The scenes are drawn
 * here on a thread of their own, the words by Compose, and both meet in the encoder's own surface, so no picture is
 * ever copied through memory.
 */
internal class RecapFilm(private val stage: RecapStage, shape: FilmShape, private val file: File) {
    private val encoder = encoderFor(shape)
    val size = encoder.second
    val density = Density(minOf(size.width, size.height) / shape.short.toFloat(), 1f)
    private val thread = HandlerThread("recap film").apply { start() }
    private val drawing = Handler(thread.looper).asCoroutineDispatcher()

    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var track = -1
    private val info = MediaCodec.BufferInfo()
    private var frames = 0L

    private var display = EGL14.EGL_NO_DISPLAY
    private var context = EGL14.EGL_NO_CONTEXT
    private var config: android.opengl.EGLConfig? = null
    private var target = EGL14.EGL_NO_SURFACE
    private var input: Surface? = null
    private var preview = EGL14.EGL_NO_SURFACE
    private var previewSize = IntSize.Zero

    private val names = IntArray(4)
    private var scenePass = 0
    private var wordPass = 0
    private var wordTexture: SurfaceTexture? = null
    private var wordSurface: Surface? = null
    @Volatile private var arrived = CompletableDeferred<Unit>()
    private val turn = FloatArray(16)
    private val corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)); position(0) }

    suspend fun open() = withContext(drawing) {
        val codec = MediaCodec.createByCodecName(encoder.first).also { codec = it }
        codec.configure(format(size), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface().also { input = it }
        codec.start()
        muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "No display" }
        val found = arrayOfNulls<android.opengl.EGLConfig>(1)
        val wanted = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGLExt.EGL_RECORDABLE_ANDROID, 1, EGL14.EGL_NONE)
        check(EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, version, 0) && found[0] != null) { "No configuration" }
        config = found[0]
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        target = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, target, target, context)) { "No surface" }

        scenePass = pass("", "sampler2D")
        wordPass = pass("#extension GL_OES_EGL_image_external : require\n", "samplerExternalOES")
        glGenTextures(2, names, 0)
        glBindTexture(GL_TEXTURE_2D, names[0])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size.width, size.height, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        for (part in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, part, GL_LINEAR)
        for (part in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) glTexParameteri(GL_TEXTURE_2D, part, GL_CLAMP_TO_EDGE)
        glGenRenderbuffers(1, names, 2)
        glBindRenderbuffer(GL_RENDERBUFFER, names[2])
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, size.width, size.height)
        glGenFramebuffers(1, names, 3)
        glBindFramebuffer(GL_FRAMEBUFFER, names[3])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, names[0], 0)
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, names[2])
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "No picture to draw on" }

        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, names[1])
        for (part in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, part, GL_LINEAR)
        val texture = SurfaceTexture(names[1]).also { wordTexture = it }
        texture.setDefaultBufferSize(size.width, size.height)
        texture.setOnFrameAvailableListener({ arrived.complete(Unit) }, Handler(Looper.getMainLooper()))
        wordSurface = Surface(texture)

        stage.frameSeconds = 0f
        stage.onSurfaceCreated(null, null)
        stage.onSurfaceChanged(null, size.width, size.height)
        checkGl()
    }

    /** Draws the scene [seconds] later. Afterwards the stage's camera is known, for the words that follow it. */
    suspend fun scene(seconds: Float) = withContext(drawing) {
        glBindFramebuffer(GL_FRAMEBUFFER, names[3])
        stage.frameSeconds = seconds
        stage.onDrawFrame(null)
        if (stage.failed) throw IOException("The scenes can't be drawn")
    }

    /** Puts [words] over the last scene and hands the picture to the encoder. Call it on the main thread. */
    suspend fun frame(words: GraphicsLayer) {
        val surface = wordSurface ?: throw IOException("Closed")
        arrived = CompletableDeferred()
        val canvas = surface.lockHardwareCanvas()
        try {
            canvas.drawColor(0, PorterDuff.Mode.CLEAR)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(canvas), Size(size.width.toFloat(), size.height.toFloat())) { drawLayer(words) }
        } finally {
            surface.unlockCanvasAndPost(canvas)
        }
        withTimeout(5_000) { arrived.await() }
        withContext(drawing) {
            wordTexture!!.run { updateTexImage(); getTransformMatrix(turn) }
            join(size)
            EGLExt.eglPresentationTimeANDROID(display, target, frames * 1_000_000_000L / FILM_FPS)
            if (!EGL14.eglSwapBuffers(display, target)) throw IOException("The encoder stopped")
            frames++
            drain(false)
            if (preview != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(display, preview, preview, context)) {
                join(previewSize)
                EGL14.eglSwapBuffers(display, preview)
                EGL14.eglMakeCurrent(display, target, target, context)
            }
        }
    }

    /** Shows every frame on [surface] as well. */
    suspend fun show(surface: SurfaceTexture, size: IntSize) = withContext(drawing) {
        if (display == EGL14.EGL_NO_DISPLAY) return@withContext
        if (preview != EGL14.EGL_NO_SURFACE) { EGL14.eglDestroySurface(display, preview); preview = EGL14.EGL_NO_SURFACE }
        previewSize = size
        // A preview that can't be shown is no reason to give up the video.
        preview = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0) ?: EGL14.EGL_NO_SURFACE
        if (preview != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(display, preview, preview, context)) {
            // The screen must not slow the encoder down.
            EGL14.eglSwapInterval(display, 0)
            EGL14.eglMakeCurrent(display, target, target, context)
        }
    }

    /** Stops drawing on the preview, then runs [after]. Runs it right away once the film is closed. */
    fun leave(after: () -> Unit) {
        val posted = Handler(thread.looper ?: return after()).post {
            if (preview != EGL14.EGL_NO_SURFACE) { EGL14.eglDestroySurface(display, preview); preview = EGL14.EGL_NO_SURFACE }
            after()
        }
        if (!posted) after()
    }

    /** Writes the end of the file. */
    suspend fun finish() = withContext(drawing) {
        codec!!.signalEndOfInputStream()
        drain(true)
        val ready = muxer!!
        muxer = null
        ready.stop()
        ready.release()
    }

    /** Lets go of everything, whatever state it is in. The file is left alone. */
    suspend fun close() = withContext(NonCancellable) {
        withContext(drawing) {
            runCatching { muxer?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            wordSurface?.release()
            wordTexture?.release()
            wordSurface = null
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                for (surface in listOf(target, preview)) if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                preview = EGL14.EGL_NO_SURFACE
                display = EGL14.EGL_NO_DISPLAY
            }
            input?.release()
        }
        thread.quitSafely()
    }

    private fun drain(end: Boolean) {
        val codec = codec!!
        val muxer = muxer!!
        var waits = 0
        while (true) {
            val index = codec.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return else if (++waits > 1_000) throw IOException("The encoder never finished")
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start() }
                index >= 0 -> {
                    // The format already carries what a configuration buffer says.
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) muxer.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    // ---- drawing a picture over the whole frame
    private fun join(size: IntSize) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, size.width, size.height)
        glDisable(GL_DEPTH_TEST)
        glDisable(GL_BLEND)
        cover(scenePass, GL_TEXTURE_2D, names[0], IDENTITY)
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        cover(wordPass, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, names[1], turn)
        glDisable(GL_BLEND)
    }

    private fun cover(pass: Int, kind: Int, texture: Int, matrix: FloatArray) {
        glUseProgram(pass)
        glBindVertexArray(0)
        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(kind, texture)
        glUniformMatrix4fv(glGetUniformLocation(pass, "m"), 1, false, matrix, 0)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, corners)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisableVertexAttribArray(0)
    }

    private fun pass(extension: String, sampler: String): Int {
        fun shader(type: Int, source: String) = glCreateShader(type).also { id ->
            glShaderSource(id, source)
            glCompileShader(id)
            val ok = IntArray(1)
            glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "Film shader: ${glGetShaderInfoLog(id)}" }
        }
        return glCreateProgram().also { id ->
            glAttachShader(id, shader(GL_VERTEX_SHADER, "attribute vec2 p;uniform mat4 m;varying vec2 v;void main(){v=(m*vec4(p,0.,1.)).xy;gl_Position=vec4(p*2.-1.,0.,1.);}"))
            glAttachShader(id, shader(GL_FRAGMENT_SHADER, "${extension}precision highp float;uniform $sampler s;varying vec2 v;void main(){gl_FragColor=texture2D(s,v);}"))
            glBindAttribLocation(id, 0, "p")
            glLinkProgram(id)
        }
    }

    private fun checkGl() = glGetError().let { if (it != GL_NO_ERROR) throw IOException("Drawing failed: $it") }

    private companion object {
        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
    }
}
