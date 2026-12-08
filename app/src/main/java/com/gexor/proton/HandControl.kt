package com.gexor.proton

import kotlin.math.exp
import kotlin.math.hypot

/** Coordinates are fractions of the usable screen. Time comes from the camera frame. */
class HandControl(private val maximumGapMs: Long = 220) {
    var x = 0f
        private set
    var y = 0f
        private set
    var visible = false
        private set
    var progress = 0f
        private set
    private var previous = -1L
    private var candidate = -1
    private var since = 0L
    private var fired = false

    fun clear() {
        visible = false
        candidate = -1
        progress = 0f
        fired = false
        previous = -1
    }

    fun update(rawX: Float, rawY: Float, time: Long, hit: (Float, Float) -> Int): Int? {
        if (previous >= 0 && time <= previous) return null
        if (previous >= 0 && time - previous > maximumGapMs) clear()
        if (visible) {
            val distance = hypot(rawX - x, rawY - y)
            val tau = if (distance > 0.06f) 18.0 else 65.0
            val gain = (1 - exp(-(time - previous) / tau)).toFloat()
            x += (rawX - x) * gain
            y += (rawY - y) * gain
        } else {
            x = rawX
            y = rawY
            visible = true
        }
        previous = time
        val target = hit(x, y)
        if (target != candidate) {
            candidate = target
            since = time
            fired = false
        }
        progress = if (target < 0) 0f else ((time - since) / 350f).coerceIn(0f, 1f)
        if (progress < 1f || fired) return null
        fired = true
        return target
    }
}
