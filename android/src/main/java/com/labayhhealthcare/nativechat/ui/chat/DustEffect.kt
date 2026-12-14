package com.labayhhealthcare.nativechat.ui.chat

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.util.Log
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/*
 * The delete effect, ported from the iOS app's DustEffect.metal: the bubble's snapshot breaks
 * into grains, a front sweeping them loose from the bottom to the top, each flying off on its
 * own and fading near the end of its own lifetime.
 *
 * As on iOS every grain is a point sprite whose motion the vertex shader works out from its
 * index, so the CPU sends one time value a frame however many grains there are. The GL view
 * sits over the whole window, beside the ComposeView, so it never takes a touch.
 */

/** A bubble that can turn to dust: it records itself into a layer as it draws. */
@Stable
internal class DustSource internal constructor(internal val layer: GraphicsLayer) {
    internal var topLeft = Offset.Zero
}

@Composable
internal fun rememberDustSource(): DustSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { DustSource(layer) }
}

internal fun Modifier.dustSource(source: DustSource): Modifier = this
    // positionInRoot, not boundsInRoot: the snapshot is the whole bubble even when it is part
    // scrolled away, so its corner is all the effect needs.
    .onGloballyPositioned { source.topLeft = it.positionInRoot() }
    .drawWithContent {
        source.layer.record { this@drawWithContent.drawContent() }
        drawLayer(source.layer)
    }

@Stable
internal class DustState {
    internal var view: DustView? = null

    /** The `slowMotion` prop: how many times slower than normal the dust plays, 1...20. */
    var slowMotion = 1f

    /**
     * Starts the dust over [source] and returns once its first, still intact frame is on
     * screen, so the caller can take the bubble away underneath it without a blank frame.
     */
    suspend fun start(source: DustSource) {
        val view = view ?: return
        val snapshot = source.layer.toImageBitmap().asAndroidBitmap()
        // GL uploads software ARGB_8888 only; a layer's snapshot is often a hardware bitmap.
        val bitmap = if (snapshot.config == Bitmap.Config.ARGB_8888) snapshot else snapshot.copy(Bitmap.Config.ARGB_8888, false)
        if (bitmap.width == 0 || bitmap.height == 0) return
        val shown = CompletableDeferred<Unit>()
        view.add(bitmap, source.topLeft, slowMotion, shown)
        withTimeoutOrNull(250) { shown.await() }
    }
}

/** Puts the dust's GL view over the window while this is composed. */
@Composable
internal fun DustOverlay(state: DustState) {
    val host = LocalView.current
    DisposableEffect(host) {
        val gles3 = (host.context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
            .deviceConfigurationInfo.reqGlEsVersion >= 0x30000
        // Without GLES 3 there is no dust: the bubble leaves with the list's own animation.
        val content = host.rootView.findViewById<ViewGroup>(android.R.id.content)
        val view = if (gles3 && content != null) DustView(host.context) else null
        view?.let {
            content.addView(it, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            state.view = it
        }
        onDispose {
            state.view = null
            view?.let { content.removeView(it) }
        }
    }
}

/**
 * How one bubble is cut into grains, in its snapshot's pixels. Finer and denser than
 * iOS's 0.67 pt: grains of 0.45 dp, grown only past 500 000 of them, and a front that takes longer on taller bubbles.
 */
internal class DustGrid(width: Int, height: Int, density: Float) {
    val cell = max(0.45f * density, sqrt(width.toFloat() * height / MAX_GRAINS))
    val columns = ceil(width / cell).toInt()
    val count = columns * ceil(height / cell).toInt()
    val sweep = min(0.32f, max(0.15f, height / density / 1200f))
    /** Seconds until the last grain is gone: the sweep, its jitter and the longest lifetime. */
    val duration = sweep + 0.08f + 1.6f

    private companion object {
        const val MAX_GRAINS = 500_000
    }
}

internal class DustView(context: Context) : GLSurfaceView(context) {
    private val renderer = DustRenderer(resources.displayMetrics.density) { renderMode = RENDERMODE_WHEN_DIRTY }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderOnTop(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun add(bitmap: Bitmap, topLeft: Offset, slowMotion: Float, shown: CompletableDeferred<Unit>) {
        queueEvent { renderer.add(bitmap, topLeft, slowMotion, shown) }
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

private class DustRenderer(private val density: Float, private val onIdle: () -> Unit) : GLSurfaceView.Renderer {
    private class Cloud(val grid: DustGrid, val texture: Int, val x: Float, val y: Float, val w: Int, val h: Int, val slowMotion: Float, val shown: CompletableDeferred<Unit>) {
        var start = -1L

        /** Seconds into the effect, on its own clock: `slowMotion` times slower than the wall's. */
        fun time(now: Long) = (now - start) / 1e9f / slowMotion
    }

    private val clouds = mutableListOf<Cloud>()
    private var program = 0
    private var width = 1f
    private var height = 1f
    private val u = IntArray(9)

    // Runs on the GL thread, from queueEvent.
    fun add(bitmap: Bitmap, topLeft: Offset, slowMotion: Float, shown: CompletableDeferred<Unit>) {
        if (program == 0) {
            shown.complete(Unit)
            return
        }
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        // A Bitmap's pixels are premultiplied, which is what the blending below expects.
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        clouds += Cloud(DustGrid(bitmap.width, bitmap.height, density), id[0], topLeft.x, topLeft.y, bitmap.width, bitmap.height, slowMotion.coerceIn(1f, 20f), shown)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // A new surface is a new context: whatever was in the air is gone with the old one.
        clouds.forEach { it.shown.complete(Unit) }
        clouds.clear()
        program = link(VERTEX, FRAGMENT)
        if (program == 0) return
        listOf("uView", "uOrigin", "uSize", "uCell", "uColumns", "uTime", "uSweep", "uDensity", "uTex")
            .forEachIndexed { i, name -> u[i] = GLES30.glGetUniformLocation(program, name) }
        // ES 3 draws attribute-less points from the default vertex array, but some drivers
        // want one bound all the same.
        val vao = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glBindVertexArray(vao[0])
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES30.glViewport(0, 0, w, h)
        width = w.toFloat()
        height = h.toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        val now = System.nanoTime()
        clouds.removeAll { cloud ->
            val done = cloud.start >= 0 && cloud.time(now) >= cloud.grid.duration
            if (done) GLES30.glDeleteTextures(1, intArrayOf(cloud.texture), 0)
            done
        }
        if (clouds.isEmpty()) {
            onIdle()
            return
        }

        GLES30.glUseProgram(program)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUniform2f(u[0], width, height)
        GLES30.glUniform1f(u[7], density)
        GLES30.glUniform1i(u[8], 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        for (cloud in clouds) {
            if (cloud.start < 0) cloud.start = now
            GLES30.glUniform2f(u[1], cloud.x, cloud.y)
            GLES30.glUniform2f(u[2], cloud.w.toFloat(), cloud.h.toFloat())
            GLES30.glUniform1f(u[3], cloud.grid.cell)
            GLES30.glUniform1i(u[4], cloud.grid.columns)
            GLES30.glUniform1f(u[5], cloud.time(now))
            GLES30.glUniform1f(u[6], cloud.grid.sweep)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, cloud.texture)
            GLES30.glDrawArrays(GLES30.GL_POINTS, 0, cloud.grid.count)
            cloud.shown.complete(Unit)
        }
    }

    private fun link(vertex: String, fragment: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, source)
            GLES30.glCompileShader(shader)
            val ok = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) Log.e("Dust", GLES30.glGetShaderInfoLog(shader))
            return shader
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, compile(GLES30.GL_VERTEX_SHADER, vertex))
        GLES30.glAttachShader(p, compile(GLES30.GL_FRAGMENT_SHADER, fragment))
        GLES30.glLinkProgram(p)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0)
        if (ok[0] != 0) return p
        Log.e("Dust", GLES30.glGetProgramInfoLog(p))
        return 0
    }
}

// DustEffect.metal's dustVertex, in pixels: speeds and the upward drift are iOS points scaled
// by uDensity, and a grain's size is the cell's, since there is no separate pixel scale.
private const val VERTEX = """#version 300 es
precision highp float;
precision highp int;
uniform vec2 uView;
uniform vec2 uOrigin;
uniform vec2 uSize;
uniform float uCell;
uniform int uColumns;
uniform float uTime;
uniform float uSweep;
uniform float uDensity;
out vec2 vUvOrigin;
out vec2 vUvSize;
out float vAlpha;

float dustHash(uint n) {
    n = (n << 13u) ^ n;
    n = n * (n * n * 15731u + 789221u) + 1376312589u;
    return float(n & 0x7fffffffu) / float(0x7fffffff);
}

void main() {
    uint id = uint(gl_VertexID);
    uint columns = uint(uColumns);
    vec2 cellOrigin = vec2(float(id % columns), float(id / columns)) * uCell;
    vec2 center = cellOrigin + uCell * 0.5;
    vec2 normalized = center / uSize;

    float r1 = dustHash(id * 4u + 1u);
    float r2 = dustHash(id * 4u + 2u);
    float r3 = dustHash(id * 4u + 3u);
    float r4 = dustHash(id * 4u + 4u);

    // The front sweeps bottom to top, jittered so its edge is grainy instead of a line.
    float delay = (1.0 - normalized.y) * uSweep + r1 * 0.08;
    float lifetime = 0.75 + r2 * 0.85;
    float t = max(uTime - delay, 0.0);

    // Each grain flies its own way, with no shared wind, and drifts up a little.
    float angle = r3 * 6.2831853;
    float speed = (20.0 + r4 * 45.0) * uDensity;
    vec2 velocity = vec2(cos(angle), sin(angle)) * speed + vec2(0.0, -8.0 * uDensity);

    // Speed ramps up over the first `ramp` seconds, so neighbours part gradually.
    const float ramp = 0.12;
    float travel = t < ramp ? t * t / (2.0 * ramp) : t - ramp * 0.5;
    vec2 p = uOrigin + center + velocity * travel;
    vec2 ndc = vec2(p.x / uView.x * 2.0 - 1.0, 1.0 - p.y / uView.y * 2.0);

    // Opaque until the last moments of its own lifetime, which is what makes it sparkle.
    float remaining = lifetime - t;
    float alpha = clamp(remaining / 0.4, 0.0, 1.0);
    // Intact grains are a touch oversized so no seams show between them.
    float extra = t > 0.0 ? 0.0 : 0.5;

    gl_Position = remaining <= 0.0 ? vec4(2.0, 2.0, 0.0, 1.0) : vec4(ndc, 0.0, 1.0);
    gl_PointSize = max(1.0, uCell * mix(0.6, 1.0, alpha) + extra);
    vUvOrigin = cellOrigin / uSize;
    vUvSize = vec2(uCell) / uSize;
    vAlpha = alpha;
}
"""

private const val FRAGMENT = """#version 300 es
precision mediump float;
uniform sampler2D uTex;
in vec2 vUvOrigin;
in vec2 vUvSize;
in float vAlpha;
out vec4 color;

void main() {
    // Premultiplied, so scaling by alpha fades the whole colour.
    color = texture(uTex, vUvOrigin + gl_PointCoord * vUvSize) * vAlpha;
}
"""
