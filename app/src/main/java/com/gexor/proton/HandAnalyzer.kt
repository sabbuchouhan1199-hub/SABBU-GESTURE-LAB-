package com.gexor.proton

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker

/** Created, invoked and closed on the same serial camera executor. */
class HandAnalyzer(
    private val context: Context,
    private val result: (Float?, Float?, Long, Int, Int) -> Unit,
    private val failure: (Throwable) -> Unit
) : ImageAnalysis.Analyzer, AutoCloseable {
    private var tracker: HandLandmarker? = null
    private var failed = false
    private var lastTime = -1L

    override fun analyze(frame: ImageProxy) {
        try {
            if (failed) return
            val detector = tracker ?: HandLandmarker.createFromOptions(
                context, HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumHands(1)
                    .setMinHandPresenceConfidence(0.65f)
                    .setMinHandDetectionConfidence(0.65f)
                    .setMinTrackingConfidence(0.55f)
                    .build()
            ).also { tracker = it }
            val ms = frame.imageInfo.timestamp / 1_000_000
            if (ms <= lastTime) return
            lastTime = ms
            val start = SystemClock.elapsedRealtime()
            val bitmap = frame.toBitmap()
            try {
                val image = BitmapImageBuilder(bitmap).build()
                try {
                    val ready = SystemClock.elapsedRealtime()
                    val tip = detector.detectForVideo(image, ms).landmarks().firstOrNull()?.getOrNull(8)
                    result(tip?.let { 1f - it.x() }, tip?.y(), ms, (ready - start).toInt(), (SystemClock.elapsedRealtime() - ready).toInt())
                } finally {
                    image.close()
                }
            } finally {
                bitmap.recycle()
            }
        } catch (e: Exception) {
            failed = true
            failure(e)
        } catch (e: LinkageError) {
            failed = true
            failure(e)
        } finally {
            frame.close()
        }
    }

    override fun close() {
        tracker?.close()
        tracker = null
    }
}
