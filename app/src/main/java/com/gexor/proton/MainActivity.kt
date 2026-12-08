package com.gexor.proton

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var layout: FrameLayout
    private lateinit var surface: NotesSurface
    private lateinit var updates: ProtonUpdates
    private lateinit var recovery: Button
    private val worker = Executors.newSingleThreadExecutor()
    private var analyzer: HandAnalyzer? = null
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private var camera: androidx.camera.core.Camera? = null
    private var generation = 0
    private var asked = false
    private var started = false
    private val requestCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (started && granted) startCamera() else if (started) permissionNeeded()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        asked = state?.getBoolean("asked") ?: false
        layout = FrameLayout(this)
        surface = NotesSurface(this, state) { if (started && checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera() }
        layout.addView(surface)
        recovery = Button(this).apply { visibility = android.view.View.GONE }
        layout.addView(recovery, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        updates = ProtonUpdates(this)
        val menu = Button(this).apply {
            text = "Updates"
            setOnClickListener { updates.check(manual = true) }
        }
        layout.addView(menu, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        setContentView(layout)
        layout.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        started = true
        updates.onStart()
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else if (!asked) ask() else permissionNeeded()
    }

    private fun ask() {
        asked = true
        requestCamera.launch(Manifest.permission.CAMERA)
    }

    private fun permissionNeeded() {
        surface.status("Camera permission needed for hand control")
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            showButton("Allow camera") { ask() }
        } else {
            showButton("Camera settings") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName)))
            }
        }
    }

    private fun showButton(label: String, action: () -> Unit) {
        recovery.text = label
        recovery.setOnClickListener { action() }
        recovery.visibility = android.view.View.VISIBLE
    }

    private fun stopCamera() {
        surface.stopInputs()
        surface.keepScreenOn = false
        generation++
        camera?.cameraInfo?.cameraState?.removeObservers(this)
        camera = null
        analysis?.let { it.clearAnalyzer(); provider?.unbind(it) }
        analysis = null
        analyzer?.let { worker.execute { it.close() } }
        analyzer = null
        provider = null
    }

    private fun startCamera() {
        stopCamera()
        val session = generation
        recovery.visibility = android.view.View.GONE
        surface.status("Starting front camera…")
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (session != generation) return@addListener
            try {
                val cameras = future.get()
                provider = cameras
                if (!cameras.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    surface.status("Front camera unavailable")
                    return@addListener
                }
                val stream = ImageAnalysis.Builder()
                    .setTargetRotation(windowManager.defaultDisplay.rotation)
                    .setOutputImageRotationEnabled(true)
                    .setResolutionSelector(ResolutionSelector.Builder()
                        .setResolutionStrategy(ResolutionStrategy(Size(480, 360),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build())
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis = stream
                val reader = HandAnalyzer(applicationContext, surface.twoHands,
                    { x, y, ms, prep, inference, paused, backend -> runOnUiThread {
                        if (session == generation) surface.hand(x, y, ms, prep, inference, paused, backend)
                    } },
                    { error -> runOnUiThread { if (session == generation) cameraError(error) } })
                analyzer = reader
                stream.setAnalyzer(worker, reader)
                val bound = cameras.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, stream)
                camera = bound
                bound.cameraInfo.cameraState.observe(this) { state ->
                    if (session == generation && state.error != null)
                        cameraError(IllegalStateException("Camera state error " + state.error?.code))
                    else if (session == generation && state.type == CameraState.Type.OPEN) {
                        surface.keepScreenOn = true
                        surface.status("Show one hand in good light")
                    }
                }
            } catch (error: Exception) {
                cameraError(error)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun cameraError(error: Throwable) {
        Log.w("Proton", "Hand tracking unavailable", error)
        stopCamera()
        surface.status("Tracking unavailable. Retry camera.")
        showButton("Retry camera") { startCamera() }
    }

    override fun onStop() {
        started = false
        updates.onStop()
        stopCamera()
        super.onStop()
    }

    override fun onDestroy() {
        updates.close()
        worker.shutdown()
        super.onDestroy()
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putBoolean("asked", asked)
        surface.save(state)
    }
}
