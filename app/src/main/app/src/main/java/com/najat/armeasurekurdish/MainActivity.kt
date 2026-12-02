package com.najat.armeasurekurdish

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sqrt

class MainActivity : AppCompatActivity(), GLSurfaceView.Renderer {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var tvResult: TextView
    private lateinit var btnClear: Button

    private var session: Session? = null
    private var anchor1: Anchor? = null
    private var anchor2: Anchor? = null
    private var distanceMeters: Float? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = android.widget.FrameLayout(this)
        glSurfaceView = GLSurfaceView(this).apply {
            preserveEGLContextOnPause = true
            setEGLContextClientVersion(2)
            setRenderer(this@MainActivity)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        tvResult = TextView(this).apply {
            text = "دوو خاڵ لەسەر ڕووی زەوی یان دیوار دابنێ"
            textSize = 18f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#AA000000"))
            setPadding(24, 16, 24, 16)
        }

        btnClear = Button(this).apply {
            text = "سڕینەوە"
            setOnClickListener {
                anchor1?.detach()
                anchor2?.detach()
                anchor1 = null
                anchor2 = null
                distanceMeters = null
                runOnUiThread {
                    tvResult.text = "دوو خاڵ لەسەر ڕووی زەوی یان دیوار دابنێ"
                }
            }
        }

        val topParams = android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 48 }

        val btnParams = android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
            bottomMargin = 64
        }

        rootLayout.addView(glSurfaceView)
        rootLayout.addView(tvResult, topParams)
        rootLayout.addView(btnClear, btnParams)
        setContentView(rootLayout)

        glSurfaceView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                glSurfaceView.queueEvent { handleTap(event) }
            }
            true
        }

        checkCameraPermission()
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 101)
        }
    }

    private fun handleTap(event: MotionEvent) {
        val currentSession = session ?: return
        val frame: Frame = try {
            currentSession.update()
        } catch (_: Exception) {
            return
        }

        if (frame.camera.trackingState != TrackingState.TRACKING) return

        val hits: List<HitResult> = frame.hitTest(event.x, event.y)
        val validHit = hits.firstOrNull { hit ->
            val trackable = hit.trackable
            trackable is Plane && trackable.isPoseInPolygon(hit.hitPose)
        } ?: return

        if (anchor1 == null || (anchor1 != null && anchor2 != null)) {
            anchor1?.detach()
            anchor2?.detach()
            anchor1 = validHit.createAnchor()
            anchor2 = null
            distanceMeters = null
            runOnUiThread {
                tvResult.text = "خاڵی یەکەم دانرا — خاڵی دووەم دابنێ"
            }
        } else {
            anchor2 = validHit.createAnchor()
            val p1 = anchor1!!.pose
            val p2 = anchor2!!.pose
            val dx = p2.tx() - p1.tx()
            val dy = p2.ty() - p1.ty()
            val dz = p2.tz() - p1.tz()
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            distanceMeters = dist
            val cm = dist * 100f
            runOnUiThread {
                tvResult.text = String.format("دووری: %.2f مەتر (%.1f سم)", dist, cm)
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20Helper.setupBackground()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        android.opengl.GLES20.glViewport(0, 0, width, height)
        session?.setDisplayGeometry(display.rotation, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        android.opengl.GLES20.glClear(android.opengl.GLES20.GL_COLOR_BUFFER_BIT or android.opengl.GLES20.GL_DEPTH_BUFFER_BIT)
        val currentSession = session ?: return
        try {
            currentSession.setCameraTextureName(GLES20Helper.textureId)
            val frame = currentSession.update()
            GLES20Helper.drawCamera(frame)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            if (session == null) {
                try {
                    session = Session(this).apply {
                        val config = Config(this).apply {
                            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                        }
                        configure(config)
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "ARCore کار ناکات: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            try {
                session?.resume()
            } catch (_: CameraNotAvailableException) {
            }
        }
        glSurfaceView.onResume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
        session?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        session?.close()
    }
}

private object GLES20Helper {
    var textureId: Int = -1
    private var quadProgram: Int = 0
    private var posLoc: Int = 0
    private var texLoc: Int = 0

    private val quadVertices = floatArrayOf(
        -1f, -1f,
        1f, -1f,
        -1f, 1f,
        1f, 1f
    )

    private val quadTexCoords = floatArrayOf(
        0f, 1f,
        1f, 1f,
        0f, 0f,
        1f, 0f
    )

    private val vertexShader = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = aPosition;
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val fragmentShader = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        uniform samplerExternalOES sTexture;
        varying vec2 vTexCoord;
        void main() {
            gl_FragColor = texture2D(sTexture, vTexCoord);
        }
    """.trimIndent()

    fun setupBackground() {
        val textures = IntArray(1)
        android.opengl.GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        android.opengl.GLES20.glBindTexture(36197, textureId)
        android.opengl.GLES20.glTexParameteri(36197, android.opengl.GLES20.GL_TEXTURE_MIN_FILTER, android.opengl.GLES20.GL_LINEAR)
        android.opengl.GLES20.glTexParameteri(36197, android.opengl.GLES20.GL_TEXTURE_MAG_FILTER, android.opengl.GLES20.GL_LINEAR)

        val vs = compileShader(android.opengl.GLES20.GL_VERTEX_SHADER, vertexShader)
        val fs = compileShader(android.opengl.GLES20.GL_FRAGMENT_SHADER, fragmentShader)
        quadProgram = android.opengl.GLES20.glCreateProgram().also {
            android.opengl.GLES20.glAttachShader(it, vs)
            android.opengl.GLES20.glAttachShader(it, fs)
            android.opengl.GLES20.glLinkProgram(it)
        }
        posLoc = android.opengl.GLES20.glGetAttribLocation(quadProgram, "aPosition")
        texLoc = android.opengl.GLES20.glGetAttribLocation(quadProgram, "aTexCoord")
    }

    fun drawCamera(frame: Frame) {
        if (frame.hasDisplayGeometryChanged()) {
            val transformed = FloatArray(8)
            frame.transformDisplayUvCoords(
                java.nio.ByteBuffer.allocateDirect(8 * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    put(quadTexCoords)
                    position(0)
                },
                java.nio.ByteBuffer.allocateDirect(8 * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    put(transformed)
                    position(0)
                }
            )
        }

        android.opengl.GLES20.glDisable(android.opengl.GLES20.GL_DEPTH_TEST)
        android.opengl.GLES20.glDepthMask(false)
        android.opengl.GLES20.glUseProgram(quadProgram)

        val vBuf = java.nio.ByteBuffer.allocateDirect(quadVertices.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(quadVertices)
            position(0)
        }
        val tBuf = java.nio.ByteBuffer.allocateDirect(quadTexCoords.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(quadTexCoords)
            position(0)
        }

        android.opengl.GLES20.glEnableVertexAttribArray(posLoc)
        android.opengl.GLES20.glVertexAttribPointer(posLoc, 2, android.opengl.GLES20.GL_FLOAT, false, 0, vBuf)

        android.opengl.GLES20.glEnableVertexAttribArray(texLoc)
        android.opengl.GLES20.glVertexAttribPointer(texLoc, 2, android.opengl.GLES20.GL_FLOAT, false, 0, tBuf)

        android.opengl.GLES20.glActiveTexture(android.opengl.GLES20.GL_TEXTURE0)
        android.opengl.GLES20.glBindTexture(36197, textureId)
        android.opengl.GLES20.glDrawArrays(android.opengl.GLES20.GL_TRIANGLE_STRIP, 0, 4)

        android.opengl.GLES20.glDisableVertexAttribArray(posLoc)
        android.opengl.GLES20.glDisableVertexAttribArray(texLoc)
        android.opengl.GLES20.glDepthMask(true)
        android.opengl.GLES20.glEnable(android.opengl.GLES20.GL_DEPTH_TEST)
    }

    private fun compileShader(type: Int, code: String): Int {
        return android.opengl.GLES20.glCreateShader(type).also { shader ->
            android.opengl.GLES20.glShaderSource(shader, code)
            android.opengl.GLES20.glCompileShader(shader)
        }
    }
}
