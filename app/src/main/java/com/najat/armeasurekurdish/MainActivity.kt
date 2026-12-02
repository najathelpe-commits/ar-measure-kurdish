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
        val
      
