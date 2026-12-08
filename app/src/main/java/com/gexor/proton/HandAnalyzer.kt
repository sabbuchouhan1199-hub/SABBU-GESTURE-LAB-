package com.gexor.proton

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker

/** Created, invoked and closed on the same serial camera executor. */
class HandAnalyzer(
    private val context: Context,
    private val twoHands: Boolean,
    private val result: (Float?, Float?, Long, Int, Int, Boolean, String) -> Unit,
    private val failure: (Throwable) -> Unit
) : ImageAnalysis.Analyzer, AutoCloseable {
    private var tracker: HandLandmarker? = null
    private var failed = false
    private var lastTime = -1L

    private var palmX = Float.NaN
    private var palmY = Float.NaN
    private var palmSince = 0L
    private var pointingX = .5f
    private var pointingY = .5f

    private var delegate = Delegate.GPU

    private fun createTracker(delegate: Delegate): HandLandmarker =
        HandLandmarker.createFromOptions(
                context, HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setDelegate(delegate).setModelAssetPath("hand_landmarker.task").build())
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumHands(if (twoHands) 2 else 1)
                    .setMinHandPresenceConfidence(0.65f)
                    .setMinHandDetectionConfidence(0.65f)
                    .setMinTrackingConfidence(0.55f)
                    .build()
            )

    private fun handleError(error: Throwable) {
        if (delegate == Delegate.GPU) {
            android.util.Log.i("Proton", "Switching hand tracking to CPU", error)
            delegate = Delegate.CPU
            val old = tracker
            tracker = null
            old?.close()
            palmX = Float.NaN
        } else {
            failed = true
            failure(error)
        }
    }

    override fun analyze(frame: ImageProxy) {
        try {
            if (failed) return
            val detector = tracker ?: createTracker(delegate).also { tracker = it }
            val ms = frame.imageInfo.timestamp / 1_000_000
            if (ms <= lastTime) return
            lastTime = ms
            val start = SystemClock.elapsedRealtime()
            val bitmap = frame.toBitmap()
            try {
                val image = BitmapImageBuilder(bitmap).build()
                try {
                    val ready = SystemClock.elapsedRealtime()
                    val hands = detector.detectForVideo(image, ms).landmarks()
                    val primary = hands.minByOrNull { hand ->
                        kotlin.math.hypot(hand[0].x() - pointingX, hand[0].y() - pointingY)
                    }
                    if (primary != null) {
                        pointingX = primary[0].x()
                        pointingY = primary[0].y()
                    }
                    val other = hands.firstOrNull { it !== primary }
                    val open = other != null && listOf(8, 12, 16, 20).all { i ->
                        val wrist = other[0]
                        fun distance(j: Int) = kotlin.math.hypot(other[j].x() - wrist.x(), other[j].y() - wrist.y())
                        distance(i) > distance(i - 2) * 1.12f
                    }
                    if (other == null || !open) palmX = Float.NaN
                    else if (palmX.isNaN() || kotlin.math.hypot(other[0].x() - palmX, other[0].y() - palmY) > .05f) {
                        palmX = other[0].x(); palmY = other[0].y(); palmSince = ms
                    }
                    val paused = !palmX.isNaN() && ms - palmSince >= 160
                    val tip = primary?.getOrNull(8)
                    result(tip?.let { 1f - it.x() }, tip?.y(), ms, (ready - start).toInt(), (SystemClock.elapsedRealtime() - ready).toInt(), paused, delegate.name)
                } finally {
                    image.close()
                }
            } finally {
                bitmap.recycle()
            }
        } catch (e: Exception) {
            handleError(e)
        } catch (e: LinkageError) {
            handleError(e)
        } finally {
            frame.close()
        }
    }

    override fun close() {
        tracker?.close()
        tracker = null
    }
}
