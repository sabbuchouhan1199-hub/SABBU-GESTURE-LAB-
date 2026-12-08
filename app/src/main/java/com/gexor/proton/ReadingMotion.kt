package com.gexor.proton

import kotlin.math.abs

/** Recognises movement in fractions of the viewport using camera timestamps. */
class ReadingMotion {
    enum class Action { NONE, SCROLL, BACK, FORWARD }
    var delta = 0f
        private set
    private var anchorX = 0f
    private var anchorY = 0f
    private var lastY = 0f
    private var lastX = 0f
    private var lastTime = -1L
    private var start = 0L
    private var vertical = false
    private var locked = false
    private var quietSince = -1L

    fun reset() { lastTime = -1L; delta = 0f }

    private fun anchor(x: Float, y: Float, t: Long) {
        anchorX = x; anchorY = y; start = t
        vertical = false; locked = false; quietSince = -1L
        lastX = x; lastY = y
    }

    fun move(x: Float, y: Float, t: Long): Action {
        delta = 0f
        if (lastTime < 0 || t <= lastTime || t - lastTime > 420) {
            anchor(x, y, t); lastTime = t; return Action.NONE
        }
        lastTime = t
        val dx = x - anchorX
        val dy = y - anchorY
        val step = y - lastY
        val steady = abs(x - lastX) < .015f && abs(step) < .013f
        lastX = x
        if (steady) {
            if (quietSince < 0) quietSince = t
            if (t - quietSince >= 220) anchor(x, y, t)
        } else quietSince = -1
        if (locked) { lastY = y; return Action.NONE }
        if (!vertical && t - start <= 820 && abs(dx) >= .26f && abs(dx) > abs(dy) * 2.4f) {
            locked = true; lastY = y
            return if (dx > 0) Action.BACK else Action.FORWARD
        }
        if (!vertical && abs(dy) >= .035f && abs(dy) > abs(dx) * 1.35f) vertical = true
        if (vertical && abs(step) >= .012f) {
            lastY = y; delta = -step
            return Action.SCROLL
        }
        if (!vertical) {
            lastY = y
            if (t - start > 820) anchor(x, y, t)
        }
        return Action.NONE
    }
}
