package io.github.theminionooo.tokenmonitor.ui.recap

import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/** Whether this phone can open the kind of picture the scenes need. GLSurfaceView would crash the app when it cannot. */
internal fun canDrawScenes(): Boolean = runCatching {
    val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    val version = IntArray(2)
    if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)) return false
    val wanted = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 0, EGL14.EGL_DEPTH_SIZE, 16,
        EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_NONE)
    val count = IntArray(1)
    val found = arrayOfNulls<android.opengl.EGLConfig>(256)
    if (!EGL14.eglChooseConfig(display, wanted, 0, found, 0, found.size, count, 0)) return false
    // The sizes asked for are minimums, but the view insists on exactly these colors.
    val size = IntArray(1)
    found.take(count[0]).any { config ->
        listOf(EGL14.EGL_RED_SIZE to 8, EGL14.EGL_GREEN_SIZE to 8, EGL14.EGL_BLUE_SIZE to 8, EGL14.EGL_ALPHA_SIZE to 0).all { (part, bits) ->
            EGL14.eglGetConfigAttrib(display, config, part, size, 0) && size[0] == bits
        }
    }
}.getOrDefault(false)

/** Where the camera should drift to. A null [yaw] keeps turning at [spin]. */
internal class Look(val dist: Float = 6.1f, val pitch: Float = .18f, val y: Float = 0f, val yaw: Float? = 0f, val spin: Float = .12f, val sway: Float = 0f, val lift: Float = .02f)

/** How the sparks travel: [spread] seconds between the first and last to leave, optionally in the order of the days or by height. */
internal class Move(val seconds: Float = 1.5f, val spread: Float = .55f, val byDay: Boolean = false, val byHeight: Boolean = false, val reverse: Boolean = false,
    val throughMiddle: Float = 0f, val light: Float = .42f, val waiting: Float = 1f)

/** The camera of the last drawn frame, so words can be placed over the picture. */
internal class View3(private val m: FloatArray, val width: Float, val height: Float, val yaw: Float) {
    fun matches(matrix: FloatArray, wide: Int) = wide.toFloat() == width && m.contentEquals(matrix)
    /** Screen x and y in pixels and the distance in front of the camera. */
    fun project(x: Float, y: Float, z: Float, out: FloatArray): FloatArray {
        val w = m[3] * x + m[7] * y + m[11] * z + m[15]
        out[0] = ((m[0] * x + m[4] * y + m[8] * z + m[12]) / w * .5f + .5f) * width
        out[1] = (.5f - (m[1] * x + m[5] * y + m[9] * z + m[13]) / w * .5f) * height
        out[2] = w
        return out
    }
}

/**
 * Draws the sparks and the city. The screen only leaves instructions; all motion runs here on the drawing
 * thread, and everything it needs to draw again survives a lost GL context.
 */
internal class RecapStage(val scenes: RecapScenes, private val still: Boolean) : GLSurfaceView.Renderer {
    /** Compose reads this, so labels move with the picture they belong to. */
    var view by mutableStateOf<View3?>(null); private set
    @Volatile var failed = false; private set
    @Volatile var city = false
    /** Seconds into the city chapter; the ride follows it, so sliding a finger can drive. */
    @Volatile var rideTime = 0f
    @Volatile var glow = arrayOf(floatArrayOf(.11f, .29f, .27f), floatArrayOf(.05f, .08f, .09f))
    @Volatile var brightness = 1f
    /** Height of the lit band, half its size, and whether it is on. */
    @Volatile var band = floatArrayOf(0f, .1f, 0f)
    /** The one day to light up, or -1. */
    @Volatile var litDay = -1f
    @Volatile var touch = floatArrayOf(9f, 9f, 0f)
    @Volatile var held = false
    /** Moves the scene toward the right on wide screens, clear of the words. */
    @Volatile var side = 0f
    /** The part of the height that words leave free, and its middle, both from 0 to 1. */
    @Volatile var open = floatArrayOf(1f, .5f)
    /** Asks for one more picture. Only needed when the scenes stand still. */
    @Volatile var redraw: () -> Unit = {}
    /** Seconds between two frames of a video. A screen takes them from the clock instead. */
    @Volatile var frameSeconds: Float? = null
    private val jobs = ConcurrentLinkedQueue<() -> Unit>()
    private fun later(job: () -> Unit) { jobs += job; redraw() }

    private val from = FloatArray(SPARKS * 3)
    private val fromColor = FloatArray(SPARKS * 4)
    private var move = Move()
    private var moved = 99f
    private var look = Look()
    private var yaw = 0f; private var free = 0f; private var pitch = .2f; private var dist = 6f; private var camY = 0f; private var lift = .02f
    private var camX = 0f; private var camZ = 0f; private var fov = .34f
    private var speed = 0f; private var drag = 0f; private var tilt = 0f
    private var shake = 0f; private var flash = 0f; private var dim = 1f; private var lit = 0f; private var push = 0f
    private var bandAt = 0f
    private var fit = 1f; private var rise = 0f
    private var cityIn = 0f; private var cityShift = 0f; private var cityYaw = 0f
    private var ride = scenes.ride(0f)
    private val shown = arrayOf(glow[0].copyOf(), glow[1].copyOf())
    private val matrix = FloatArray(16)
    private var width = 1; private var height = 1
    private var last = 0L
    private var clock = 0f
    private var stale = true

    fun form(shape: Shape, next: Move) = later { start(shape, next) }
    fun look(next: Look) = later { look = next }
    fun jolt(shakeBy: Float, flashBy: Float) { if (!still) later { shake = shakeBy; flash = flashBy } }
    fun settle() = later { drag = 0f }
    /** Finger movement in density-independent pixels. */
    fun turn(dx: Float, dy: Float, upright: Boolean) = later {
        if (look.yaw == null && !city) { free -= dx * .011f; speed = -dx * .45f } else drag = (drag - dx * .009f).coerceIn(-1.1f, 1.1f)
        if (!upright) tilt = (tilt + dy * .006f).coerceIn(-.5f, .8f)
    }
    fun release() = later { tilt *= .4f }

    private fun start(shape: Shape, next: Move) {
        // Freeze every spark where it is now, so a new shape can start in the middle of the last one.
        for (i in 0 until SPARKS) {
            val order = if (move.byDay || move.byHeight) scenes.seed[i * 4 + 2].let { if (move.reverse) 1 - it else it } else scenes.seed[i * 4 + 3]
            val k = ((moved - order * move.spread) / move.seconds).unit()
            val e = 1 - (1 - k) * (1 - k) * (1 - k)
            for (j in 0..2) from[i * 3 + j] += (scenes.pos[i * 3 + j] - from[i * 3 + j]) * e
            for (j in 0..3) fromColor[i * 4 + j] += (scenes.col[i * 4 + j] - fromColor[i * 4 + j]) * e
        }
        if (shape == Shape.City) { cityShift = 0f; cityYaw = (yaw / TAU).roundToInt() * TAU }
        else if (camZ != 0f) {
            // Leaving the street: bring the world back under the camera, so nothing jumps.
            for (i in 0 until SPARKS) from[i * 3 + 2] -= camZ
            cityShift -= camZ
            camZ = 0f
        }
        scenes.form(shape, next.byDay, next.byHeight)
        move = next
        moved = if (still) 99f else 0f
        stale = true
    }

    // ---- GL
    private var sky = Program(); private var spark = Program(); private var road = Program(); private var box = Program()
    private val buffers = IntArray(6)
    private val arrays = IntArray(3)
    private var standing = 0

    private class Program(val id: Int = 0) {
        private val places = HashMap<String, Int>()
        fun at(name: String) = places.getOrPut(name) { glGetUniformLocation(id, name) }
        operator fun set(name: String, v: Float) = glUniform1f(at(name), v)
        fun set(name: String, a: Float, b: Float) = glUniform2f(at(name), a, b)
        fun set(name: String, a: Float, b: Float, c: Float, d: Float) = glUniform4f(at(name), a, b, c, d)
        fun three(name: String, v: FloatArray) = glUniform3fv(at(name), v.size / 3, v, 0)
    }

    private fun program(vertex: String, fragment: String): Program {
        fun shader(type: Int, source: String): Int {
            val id = glCreateShader(type)
            glShaderSource(id, "#version 300 es\nprecision highp float;\n$source")
            glCompileShader(id)
            val ok = IntArray(1)
            glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "Recap shader: ${glGetShaderInfoLog(id)}" }
            return id
        }
        val id = glCreateProgram()
        val parts = listOf(shader(GL_VERTEX_SHADER, vertex), shader(GL_FRAGMENT_SHADER, fragment))
        parts.forEach { glAttachShader(id, it) }
        glLinkProgram(id)
        parts.forEach { glDeleteShader(it) }
        val ok = IntArray(1)
        glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "Recap program: ${glGetProgramInfoLog(id)}" }
        return Program(id)
    }

    private val carrier = ByteBuffer.allocateDirect(SPARKS * 16).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private fun upload(buffer: Int, values: FloatArray, usage: Int) {
        val data = if (values.size <= carrier.capacity()) carrier else ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        data.clear(); data.put(values); data.flip()
        glBindBuffer(GL_ARRAY_BUFFER, buffer)
        glBufferData(GL_ARRAY_BUFFER, values.size * 4, data, usage)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        runCatching {
            sky = program(SKY_V, SKY_F); spark = program(SPARK_V, SPARK_F); road = program(ROAD_V, NOISE + ROAD_F); box = program(BOX_V, NOISE + BOX_F)
        }.onFailure { failed = true; return }
        failed = false
        glGenBuffers(6, buffers, 0)
        glGenVertexArrays(3, arrays, 0)
        glBindVertexArray(arrays[0])
        intArrayOf(3, 4, 3, 4, 4).forEachIndexed { i, size ->
            glBindBuffer(GL_ARRAY_BUFFER, buffers[i])
            glBufferData(GL_ARRAY_BUFFER, SPARKS * size * 4, null, GL_DYNAMIC_DRAW)
            glEnableVertexAttribArray(i)
            glVertexAttribPointer(i, size, GL_FLOAT, false, 0, 0)
        }
        val boxes = scenes.boxes()
        standing = boxes.size / 12
        glBindVertexArray(arrays[1])
        upload(buffers[5], boxes, GL_STATIC_DRAW)
        for (i in 0..2) {
            glEnableVertexAttribArray(i)
            glVertexAttribPointer(i, 4, GL_FLOAT, false, 48, i * 16)
            glVertexAttribDivisor(i, 1)
        }
        glBindVertexArray(0)
        glDisable(GL_CULL_FACE)
        stale = true
        last = 0
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { width = max(1, w); height = max(1, h); glViewport(0, 0, w, h) }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = frameSeconds ?: if (last == 0L) 0f else min(.05f, (now - last) / 1e9f)
        last = now
        clock = (clock + dt) % 600
        while (true) (jobs.poll() ?: break)()
        if (failed) { glClearColor(shown[1][0], shown[1][1], shown[1][2], 1f); glClear(GL_COLOR_BUFFER_BIT); return }
        moved += dt
        advance(dt)
        aim()
        val time = if (still) 0f else clock
        glViewport(0, 0, width, height)
        glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST)
        glUseProgram(sky.id)
        glBindVertexArray(arrays[2])
        sky.three("a", shown[0]); sky.three("b", shown[1]); sky["t"] = time; sky["k"] = flash
        glDrawArrays(GL_TRIANGLES, 0, 3)
        if (cityIn > .01f) drawCity(time)
        drawSparks(time)
        if (view?.matches(matrix, width) != true) view = View3(matrix.copyOf(), width.toFloat(), height.toFloat(), yaw)
    }

    private fun near(now: Float, goal: Float, k: Float) = now + (goal - now) * if (still) 1f else k

    private fun advance(dt: Float) {
        val e = 1 - exp(-dt * 2.6f)
        val inCity = city
        val goal = look
        free += ((if (held) 0f else goal.spin) + speed) * dt * if (still) 0f else 1f
        speed *= exp(-dt * 2.4f)
        if (inCity) {
            val r = scenes.ride(rideTime)
            ride = r
            val k = 1 - exp(-dt * 5.5f)
            camX = near(camX, r.x, k); camZ = near(camZ, r.z, k); camY = near(camY, r.y, k); fov = near(fov, .64f, k)
            pitch = near(pitch, r.pitch + tilt, k); dist = near(dist, 0f, k); lift = near(lift, 0f, k)
            if (!held) { drag *= exp(-dt * 1.6f); tilt *= exp(-dt * 1.6f) }
            yaw = near(yaw, cityYaw + r.yaw + drag, e * 1.6f); free = yaw
        } else {
            camX = near(camX, 0f, e); camZ = near(camZ, 0f, e); camY = near(camY, goal.y, e); fov = near(fov, .34f, e)
            pitch = near(pitch, goal.pitch + tilt, e); dist = near(dist, goal.dist, e); lift = near(lift, goal.lift, e)
            if (goal.yaw == null) yaw = free
            else { yaw = near(yaw, (yaw / TAU).roundToInt() * TAU + goal.yaw + (if (still) 0f else sin(clock * .6f) * goal.sway) + drag, e * 1.6f); free = yaw }
        }
        cityIn = near(cityIn, if (inCity) 1f else 0f, 1 - exp(-dt * if (inCity) 3f else 9f))
        shake *= exp(-dt * 5); flash *= exp(-dt * 4.2f)
        dim = near(dim, brightness, e * 1.5f)
        val lightBand = band
        lit = near(lit, lightBand[2], e * 2)
        bandAt = near(bandAt, lightBand[0], 1 - exp(-dt * 18))
        push = near(push, touch[2], 1 - exp(-dt * 7))
        // Scenes were composed for a tall screen; when words take more room, shrink them into what is left. The street always fills the screen.
        val space = open
        val roomy = if (inCity) 1f else (space[0] / .54f).coerceIn(.3f, 1f)
        fit = near(fit, roomy, e * 1.6f)
        val half = .27f * roomy
        val top = space[1] - space[0] / 2 + half
        val bottom = space[1] + space[0] / 2 - half
        rise = near(rise, if (inCity) 0f else 1 - 2 * (if (top > bottom) space[1] else .5f.coerceIn(top, bottom)), e * 1.6f)
        val want = glow
        for (i in 0..1) for (j in 0..2) shown[i][j] = near(shown[i][j], want[i][j], e * 1.2f)
    }

    private fun aim() {
        val aspect = width / height.toFloat()
        val f = 1 / tan(fov)
        val near = .08f
        val far = 130f
        val cy = cos(yaw); val sy = sin(yaw); val cx = cos(pitch); val sx = sin(pitch)
        val d = dist * max(1f, .5f / aspect)
        val row = arrayOf(floatArrayOf(cy, 0f, sy, shake * (Random.nextFloat() - .5f) * .14f), floatArrayOf(sx * sy, cx, -sx * cy, shake * (Random.nextFloat() - .5f) * .14f), floatArrayOf(-cx * sy, sx, cx * cy, -d))
        for (r in row) r[3] -= r[0] * camX + r[1] * camY + r[2] * camZ
        for (c in 0..3) {
            val w = -row[2][c]
            matrix[c * 4] = f * fit / aspect * row[0][c] + side * 2 * w
            matrix[c * 4 + 1] = f * fit * row[1][c] + (lift * 2 * ((fit - .5f) * 2).unit() + rise) * w
            matrix[c * 4 + 2] = (far + near) / (near - far) * row[2][c] + if (c == 3) 2 * far * near / (near - far) else 0f
            matrix[c * 4 + 3] = w
        }
    }

    private fun drawSparks(time: Float) {
        glBindVertexArray(arrays[0])
        if (stale) {
            stale = false
            upload(buffers[0], from, GL_DYNAMIC_DRAW); upload(buffers[1], fromColor, GL_DYNAMIC_DRAW)
            upload(buffers[2], scenes.pos, GL_DYNAMIC_DRAW); upload(buffers[3], scenes.col, GL_DYNAMIC_DRAW); upload(buffers[4], scenes.seed, GL_DYNAMIC_DRAW)
        }
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE)
        glDepthMask(false)
        val p = spark
        glUseProgram(p.id)
        glUniformMatrix4fv(p.at("m"), 1, false, matrix, 0)
        p["t"] = moved; p["dur"] = move.seconds; p["stag"] = move.spread; p["clock"] = time
        p["px"] = min(height.toFloat(), width * 2.2f) * .0185f * tan(.34f) / tan(fov) * max(.5f, fit)
        p["dim"] = dim * move.light; p["asp"] = width / height.toFloat(); p["sway"] = move.throughMiddle
        val at = touch
        glUniform3f(p.at("touch"), at[0], at[1], push)
        p.set("band", bandAt, band[1], lit, 0f)
        p.set("ord", if (move.byDay || move.byHeight) 1f else 0f, if (move.reverse) -1f else 1f)
        p["lit"] = litDay; p["dayw"] = .5f / scenes.data.days.size; p["wait"] = move.waiting
        glDrawArrays(GL_POINTS, 0, SPARKS)
        glDepthMask(true)
        glDisable(GL_DEPTH_TEST)
        glBindVertexArray(0)
    }

    private fun drawCity(time: Float) {
        val haze = FloatArray(3) { shown[1][it] + (shown[0][it] - shown[1][it]) * .42f }
        val fog = .045f + ((if (scenes.month) .022f else .0135f) - .045f) * ride.lift
        glEnable(GL_DEPTH_TEST)
        glClear(GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        glBindVertexArray(arrays[2])
        glUseProgram(road.id)
        glUniformMatrix4fv(road.at("m"), 1, false, matrix, 0)
        val crossings = FloatArray(12) { scenes.signs.getOrNull(it)?.plus(.12f) ?: 99f }
        glUniform1fv(road.at("crossing"), 12, crossings, 0)
        road["zo"] = cityShift; road["len"] = scenes.streetEnd; road["fog"] = fog; road["clock"] = time; road["k"] = smooth(cityIn)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisable(GL_BLEND)
        glBindVertexArray(arrays[1])
        glUseProgram(box.id)
        glUniformMatrix4fv(box.at("m"), 1, false, matrix, 0)
        box["zo"] = cityShift; box["front"] = ride.front; box["k"] = smooth(cityIn); box["fog"] = fog; box["clock"] = time
        box.three("haze", haze)
        box.three("tool", FloatArray(15) { scenes.toolColors.getOrNull(it / 3)?.get(it % 3) ?: 1f })
        glDrawArraysInstanced(GL_TRIANGLES, 0, 30, standing)
    }

    /** For tests: how far the camera has moved away from the street's start. */
    internal fun streetPosition() = hypot(camX, camZ)

    private companion object {
        const val SKY_V = "out vec2 v;void main(){v=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(v*2.-1.,0,1);}"
        const val SKY_F = """in vec2 v;uniform vec3 a,b;uniform float t,k;out vec4 o;
float h(vec2 p){p=fract(p*vec2(.1031,.1030));p+=dot(p,p.yx+33.33);return fract((p.x+p.y)*p.x*43.7);}
void main(){vec2 p=v-vec2(.5+.16*sin(t*.23),.52+.07*cos(t*.31));p.x*=.62;vec2 q=v-vec2(.5-.35*cos(t*.17),.12+.1*sin(t*.2));
float g=exp(-dot(p,p)*7.)+.35*exp(-dot(q,q)*9.);vec3 c=mix(b,a,clamp(g,0.,1.))+k*vec3(1.);o=vec4(c+(h(gl_FragCoord.xy)-.5)/160.,1);}"""
        const val SPARK_V = """layout(location=0)in vec3 a;layout(location=1)in vec4 ca;layout(location=2)in vec3 b;layout(location=3)in vec4 cb;layout(location=4)in vec4 s;
uniform mat4 m;uniform float t,dur,stag,clock,px,dim,asp,sway,lit,dayw,wait;uniform vec3 touch;uniform vec4 band;uniform vec2 ord;out vec3 c;
void main(){float o=mix(s.w,ord.y>0.?s.z:1.-s.z,ord.x);float k=clamp((t-o*stag)/dur,0.,1.);float e=1.-pow(1.-k,3.);vec3 p=mix(a,b,e);float h=e*(1.-e)*4.;
p=mix(p,(s.xyz-.5)*.07,h*sway);p+=(s.xyz-.5)*h*(1.-sway)*.85;p+=vec3(sin(clock*.9+s.w*611.),cos(clock*.8+s.w*977.),sin(clock*.7+s.w*1399.))*.0075;
vec4 q=m*vec4(p,1);vec2 d=q.xy/q.w-touch.xy;d.x*=asp;float f=exp(-dot(d,d)*22.)*touch.z;q.xy+=normalize(d+1e-4)*f*.2*q.w*vec2(1./asp,1.);
gl_Position=q;vec4 cc=mix(ca,cb,e);float bd=band.z>0.?mix(1.,mix(.2,2.1,smoothstep(band.y,band.y*.35,abs(p.y-band.x))),band.z):1.;
if(lit>=0.)bd=abs(s.z-lit)<dayw?3.2:.34;float dp=clamp(1.75-q.w*.115,.32,1.5);
c=cc.rgb*dim*bd*dp*(1.+h*.35)*mix(1.,wait,(1.-smoothstep(0.,.25,k))*min(1.,t*1.2));gl_PointSize=max(1.,cc.a*px/q.w*(1.+f));}"""
        const val SPARK_F = "in vec3 c;out vec4 o;void main(){vec2 d=gl_PointCoord-.5;float r=dot(d,d)*4.;if(r>1.)discard;float a=1.-r;o=vec4(c*a*a,1);}"
        const val NOISE = "float h(vec2 p){p=fract(p*vec2(.1031,.1030));p+=dot(p,p.yx+33.33);return fract((p.x+p.y)*p.x*43.7);}\n"
        const val ROAD_V = """uniform mat4 m;uniform float zo,len;out vec2 p;out float w;
void main(){vec2 e=vec2(gl_VertexID&1,gl_VertexID>>1);p=vec2((e.x-.5)*400.,mix(160.,-len-160.,e.y));gl_Position=m*vec4(p.x,0,p.y+zo,1);w=gl_Position.w;}"""
        const val ROAD_F = """in vec2 p;in float w;uniform float fog,clock,k,crossing[12];out vec4 o;
float car(float z,float s,float d){return exp(-fract(z/d)*s);}
void main(){float ax=abs(p.x),aw=fwidth(p.x)+.004;vec3 c=vec3(.028,.03,.05);c+=vec3(.05,.05,.075)*smoothstep(.62-aw,.62+aw,ax);c+=vec3(1.,.62,.32)*.13*exp(-pow(abs(ax-.8)*3.2,2.));
c+=vec3(.75,.8,.9)*.45*(1.-smoothstep(.008,.008+aw,ax))*step(.5,fract(p.y*1.4));float cw=0.;for(int i=0;i<12;i++)cw+=1.-smoothstep(.12,.16,abs(p.y-crossing[i]));
c+=vec3(.8,.85,.95)*.3*min(cw,1.)*step(.45,fract(p.x*6.))*step(ax,.6);
float r=exp(-pow(abs(p.x-.31)/.035,2.))+exp(-pow(abs(p.x-.39)/.035,2.)),l=exp(-pow(abs(p.x+.31)/.035,2.))+exp(-pow(abs(p.x+.39)/.035,2.));
c+=vec3(1.,.16,.12)*r*(car(-p.y-clock*3.4,7.,4.7)*1.1);c+=vec3(1.,.93,.78)*l*(car(p.y-clock*4.6,6.,5.9)*1.2);
float d=1.-exp(-pow(w*fog,2.));o=vec4(c,k*(1.-d));}"""
        const val BOX_V = """layout(location=0)in vec4 a;layout(location=1)in vec4 b;layout(location=2)in vec4 q;uniform mat4 m;uniform float front,k,zo;
out vec2 u;out vec4 cf;out vec3 n;flat out vec4 info;out float w;
void main(){int i=gl_VertexID%6,f=gl_VertexID/6;int c=i==0?0:i==1||i==4?1:i==2||i==3?2:3;vec2 e=vec2(c&1,c>>1),s=e-.5;vec3 p;float fw;
if(f<2){float d=f==0?.5:-.5;p=vec3(d,e.y,s.x);n=vec3(d*2.,0,0);fw=b.y;}else if(f<4){float d=f==2?.5:-.5;p=vec3(s.x,e.y,d);n=vec3(0,0,d*2.);fw=b.x;}else{p=vec3(s.x,1.,s.y);n=vec3(0,1,0);fw=b.x;}
float g=smoothstep(0.,1.,(front+a.z)/7.)*k,h=a.w*g;u=n.y>.5?e:vec2(e.x*fw,e.y*h);cf=q;info=vec4(b.z,fw,a.w,b.w);gl_Position=m*vec4(p*vec3(b.x,h,b.y)+vec3(a.x,0,a.z+zo),1);w=gl_Position.w;}"""
        const val BOX_F = """in vec2 u;in vec4 cf;in vec3 n;flat in vec4 info;in float w;uniform vec3 tool[5],haze;uniform float fog,clock;out vec4 o;
void main(){vec3 c;if(n.y>.5){vec2 e=min(u,1.-u);float r=1.-smoothstep(.0,.07,min(e.x,e.y));c=vec3(.03,.035,.06)+r*mix(vec3(.35,.4,.6),vec3(1.,.8,.35),info.w);}
else{float y=u.y/info.z;int t=y<cf.x?0:y<cf.y?1:y<cf.z?2:y<cf.w?3:4;vec3 tc=tool[t];float cols=max(3.,floor(info.y/.088));vec2 g=vec2(u.x/info.y*cols,u.y/.125),id=floor(g),f=fract(g);
float blur=clamp(max(fwidth(g.x),fwidth(g.y))*1.3-.25,0.,1.);vec2 k=id+vec2(info.x*7.+n.x*31.+n.z*17.,info.x*3.);float on=step(.36,h(k)),lum=.45+.75*h(k+9.);lum*=h(k+3.)>.97?.6+.4*sin(clock*3.+id.x):1.;
float win=smoothstep(.12,.2,f.x)*(1.-smoothstep(.8,.88,f.x))*smoothstep(.18,.28,f.y)*(1.-smoothstep(.78,.86,f.y));float l=mix(win*on*lum,.29,blur);
vec3 lamp=mix(tc,vec3(1.,.93,.8),.3*h(k+5.));c=vec3(.022,.026,.05)*(abs(n.x)>.5?1.35:.8)+tc*.035+lamp*l*1.05;c+=vec3(1.,.62,.32)*.2*exp(-u.y*4.5);float top=info.z-u.y;c+=mix(tc,vec3(1.,.82,.4),info.w)*.7*exp(-top*26.);c*=1.+info.w*.35;}
float d=1.-exp(-pow(w*fog,2.));o=vec4(mix(c,haze,d),1);}"""
    }
}
