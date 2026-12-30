package com.vexelflow.player.ui.player

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.vexelflow.player.model.CcParams
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private const val VERTEX_SHADER = """
attribute vec4 aPosition;
attribute vec4 aTexCoord;
uniform mat4 uTexMatrix;
uniform vec2 uScale;
varying vec2 vTexCoord;
varying float vScreenX;
void main() {
    vec2 scaled = aPosition.xy * uScale;
    gl_Position = vec4(scaled, 0.0, 1.0);
    vTexCoord = (uTexMatrix * aTexCoord).xy;
    vScreenX = scaled.x * 0.5 + 0.5;
}
"""

private const val FRAGMENT_SHADER = """
#extension GL_OES_EGL_image_external : require
precision mediump float;
varying vec2 vTexCoord;
varying float vScreenX;
uniform samplerExternalOES sTexture;
uniform float uBrightness;
uniform float uContrast;
uniform float uSaturation;
uniform float uTemperature;
uniform float uSharpness;
uniform vec2 uTexelSize;
uniform float uSplitEnabled;
uniform float uSplitPos;
void main() {
    vec3 orig = texture2D(sTexture, vTexCoord).rgb;
    if (uSplitEnabled > 0.5) {
        if (abs(vScreenX - uSplitPos) < 0.004) {
            gl_FragColor = vec4(1.0, 1.0, 1.0, 1.0);
            return;
        }
        if (vScreenX < uSplitPos) {
            gl_FragColor = vec4(orig, 1.0);
            return;
        }
    }
    vec3 color = orig;
    if (uSharpness > 0.001) {
        vec3 n = texture2D(sTexture, vTexCoord + vec2(0.0, uTexelSize.y)).rgb;
        vec3 s = texture2D(sTexture, vTexCoord - vec2(0.0, uTexelSize.y)).rgb;
        vec3 e = texture2D(sTexture, vTexCoord + vec2(uTexelSize.x, 0.0)).rgb;
        vec3 w = texture2D(sTexture, vTexCoord - vec2(uTexelSize.x, 0.0)).rgb;
        vec3 blur = (n + s + e + w) * 0.25;
        color = color + (color - blur) * (uSharpness * 1.6);
    }
    color.r += uTemperature * 0.30;
    color.b -= uTemperature * 0.30;
    color += uBrightness;
    color = (color - 0.5) * uContrast + 0.5;
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, uSaturation);
    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
"""

private class CcGlRenderer(
    private val glView: GLSurfaceView,
    private val onSurfaceReady: (Surface) -> Unit,
    private val onSurfaceDestroyed: (Surface) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var ccParams: CcParams = CcParams()
    @Volatile var resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
    @Volatile var rendererAttached: Boolean = false
    @Volatile private var released: Boolean = false
    @Volatile private var videoW: Int = 1280
    @Volatile private var videoH: Int = 720
    @Volatile private var viewW: Int = 1
    @Volatile private var viewH: Int = 1
    @Volatile private var frameAvailable: Boolean = false

    private val frameSync = Any()
    private val texMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var program = 0
    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var outputSurface: Surface? = null

    private var aPosLoc = 0; private var aTexLoc = 0; private var uTexMatLoc = 0; private var uScaleLoc = 0
    private var uBrightLoc = 0; private var uContrastLoc = 0; private var uSatLoc = 0; private var uTempLoc = 0
    private var uSharpLoc = 0; private var uTexelLoc = 0; private var uSplitOnLoc = 0; private var uSplitPosLoc = 0

    private val posBuffer: FloatBuffer = floatBufferOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    private val texBuffer: FloatBuffer = floatBufferOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

    fun safeRequestRender() {
        if (rendererAttached && !released) runCatching { glView.requestRender() }
    }

    fun setVideoSize(w: Int, h: Int, pixelRatio: Float) {
        if (w > 0 && h > 0) {
            videoW = (w * pixelRatio).toInt().coerceAtLeast(1)
            videoH = h
            safeRequestRender()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vs)
            GLES20.glAttachShader(p, fs)
            GLES20.glLinkProgram(p)
        }
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(program)
            program = 0
            return
        }
        aPosLoc = GLES20.glGetAttribLocation(program, "aPosition")
        aTexLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
        uTexMatLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")
        uScaleLoc = GLES20.glGetUniformLocation(program, "uScale")
        uBrightLoc = GLES20.glGetUniformLocation(program, "uBrightness")
        uContrastLoc = GLES20.glGetUniformLocation(program, "uContrast")
        uSatLoc = GLES20.glGetUniformLocation(program, "uSaturation")
        uTempLoc = GLES20.glGetUniformLocation(program, "uTemperature")
        uSharpLoc = GLES20.glGetUniformLocation(program, "uSharpness")
        uTexelLoc = GLES20.glGetUniformLocation(program, "uTexelSize")
        uSplitOnLoc = GLES20.glGetUniformLocation(program, "uSplitEnabled")
        uSplitPosLoc = GLES20.glGetUniformLocation(program, "uSplitPos")

        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        textureId = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(textureId)
        st.setOnFrameAvailableListener {
            synchronized(frameSync) { frameAvailable = true }
            safeRequestRender()
        }
        val surf = Surface(st)
        surfaceTexture = st
        outputSurface = surf
        glView.post { if (!released) runCatching { onSurfaceReady(surf) } }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewW, viewH)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (released) return
        synchronized(frameSync) {
            if (frameAvailable) {
                runCatching {
                    surfaceTexture?.updateTexImage()
                    surfaceTexture?.getTransformMatrix(texMatrix)
                }
                frameAvailable = false
            }
        }
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (program == 0) return

        val p = ccParams
        val videoAspect = videoW.toFloat() / videoH.toFloat()
        val viewAspect = viewW.toFloat() / viewH.toFloat()
        var sx = 1f; var sy = 1f
        when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> if (videoAspect > viewAspect) sy = viewAspect / videoAspect else sx = videoAspect / viewAspect
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> if (videoAspect > viewAspect) sx = videoAspect / viewAspect else sy = viewAspect / videoAspect
        }

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniformMatrix4fv(uTexMatLoc, 1, false, texMatrix, 0)
        GLES20.glUniform2f(uScaleLoc, sx, sy)
        GLES20.glUniform1f(uBrightLoc, p.effBrightness())
        GLES20.glUniform1f(uContrastLoc, p.effContrast())
        GLES20.glUniform1f(uSatLoc, p.effSaturation())
        GLES20.glUniform1f(uTempLoc, p.effTemperature())
        GLES20.glUniform1f(uSharpLoc, p.effSharpness())
        GLES20.glUniform2f(uTexelLoc, 1f / videoW.toFloat(), 1f / videoH.toFloat())
        GLES20.glUniform1f(uSplitOnLoc, if (p.splitEnabled) 1f else 0f)
        GLES20.glUniform1f(uSplitPosLoc, p.splitPos.coerceIn(0.05f, 0.95f))

        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 0, posBuffer)
        GLES20.glEnableVertexAttribArray(aTexLoc)
        GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 0, texBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aTexLoc)
    }

    fun release() {
        released = true
        val surf = outputSurface; outputSurface = null
        val st = surfaceTexture; surfaceTexture = null
        if (surf != null) {
            glView.post {
                runCatching { onSurfaceDestroyed(surf) }
                runCatching { surf.release() }
                runCatching { st?.release() }
            }
        } else {
            runCatching { st?.release() }
        }
    }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }

    private fun floatBufferOf(vararg data: Float): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data); position(0) }
}

@Composable
fun CcVideoSurface(exoPlayer: ExoPlayer, ccParams: CcParams, resizeMode: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val glView = remember { GLSurfaceView(context) }
    val renderer = remember {
        CcGlRenderer(
            glView = glView,
            onSurfaceReady = { exoPlayer.setVideoSurface(it) },
            onSurfaceDestroyed = { exoPlayer.clearVideoSurface(it) }
        )
    }
    remember {
        glView.setEGLContextClientVersion(2)
        glView.keepScreenOn = true
        glView.setRenderer(renderer)
        glView.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        renderer.rendererAttached = true
        true
    }
    DisposableEffect(exoPlayer) {
        runCatching { glView.onResume() }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                renderer.setVideoSize(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)
            }
        }
        exoPlayer.addListener(listener)
        val initial = exoPlayer.videoSize
        if (initial.width > 0 && initial.height > 0) renderer.setVideoSize(initial.width, initial.height, initial.pixelWidthHeightRatio)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { glView.onPause() }
            renderer.release()
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { glView },
        update = {
            renderer.ccParams = ccParams
            renderer.resizeMode = resizeMode
            renderer.safeRequestRender()
        }
    )
}
