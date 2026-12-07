package com.gexor.proton

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

class HandSurface(context: Context, initial: Int) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val control = HandControl()
    private val names = listOf("Aqua", "Amber", "Iris")
    private val accents = intArrayOf(0xff68ead7.toInt(), 0xffffbc66.toInt(), 0xffbaabff.toInt())
    private val targets = List(3) { RectF() }
    private val density = resources.displayMetrics.density
    private var message = "Starting camera…"
    private val trial = ColourTrial()
    private val trialButton = RectF()
    private var prepMs = 0
    private var modelMs = 0
    private var finalMedian = 0
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    var selected = initial.coerceIn(0, 2)
        private set

    fun status(text: String) {
        control.clear()
        message = text
        contentDescription = text
        invalidate()
    }

    fun hand(x: Float?, y: Float?, frameMs: Long, preparation: Int, inference: Int) {
        if (x == null || y == null) {
            status("Show one hand in good light")
            return
        }
        message = "Tracking"
        prepMs = preparation
        modelMs = inference
        trial.sample(preparation + inference)
        // Expand the central camera region so the edges are reachable at arm's length.
        val px = ((x - 0.15f) / 0.70f).coerceIn(0f, 1f)
        val py = ((y - 0.16f) / 0.68f).coerceIn(0f, 1f)
        val action = control.update(px, py, frameMs) { nx, ny ->
            if (trialButton.contains(nx * width, ny * height) && !trial.running) 3
            else targets.indexOfFirst { it.contains(nx * width, ny * height) }
        }
        if (action == 3) {
            trial.start()
        } else if (action != null) {
            trial.choose(action)
            if (trial.finished) finalMedian = trial.medianMs ?: 0
            selected = action
            contentDescription = "Screen colour " + names[action]
            announceForAccessibility(contentDescription)
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val margin = min(22 * density, w * 0.055f)
        val gap = min(10 * density, w * 0.024f)
        val tile = (w - margin * 2 - gap * 2) / 3
        targets.forEachIndexed { i, rect ->
            val left = margin + (tile + gap) * i
            rect.set(left, h * 0.64f, left + tile, h * 0.88f)
        }
        trialButton.set(w * 0.27f, h * 0.40f, w * 0.73f, h * 0.55f)
        control.clear()
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, sp: Float, color: Int) {
        ink.style = Paint.Style.FILL
        ink.color = color
        ink.textSize = min(sp * density, height * sp / 305f)
        ink.typeface = medium
        c.drawText(text, x, y, ink)
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat()
        val h = height.toFloat()
        val margin = targets.first().left
        val accent = accents[selected]
        c.drawColor(Color.rgb(Color.red(accent) / 10, Color.green(accent) / 10, Color.blue(accent) / 10))
        label(c, "PROTON", margin, h * 0.095f, 14f, accent)
        label(c, "Screen colour", margin, h * 0.245f, 32f, Color.WHITE)
        val prompt = if (trial.running) "Round " + (trial.round + 1) + "/10  ·  Select " + names[trial.target]
            else if (trial.finished) "Score " + trial.correct + "/10  ·  Median " + finalMedian + " ms"
            else "Point at a colour and hold the dot still."
        label(c, prompt, margin, h * 0.33f, 15f, Color.LTGRAY)
        val radius = min(w * 0.079f, h * 0.102f)
        ink.color = accent
        if (trial.running) c.drawCircle(w / 2, h * 0.475f, radius, ink)
        else {
            c.drawRoundRect(trialButton, 14 * density, 14 * density, ink)
            val caption = if (trial.finished) "Try again" else "Test × 10"
            ink.textAlign = Paint.Align.CENTER
            label(c, caption, trialButton.centerX(), trialButton.centerY() + 5 * density, 15f, Color.BLACK)
            ink.textAlign = Paint.Align.LEFT
        }
        targets.forEachIndexed { i, rect ->
            ink.style = Paint.Style.FILL
            ink.color = if (i == selected) accents[i] else Color.rgb(41, 49, 55)
            c.drawRoundRect(rect, 14 * density, 14 * density, ink)
            val textColor = if (i == selected) Color.BLACK else Color.WHITE
            label(c, names[i], rect.left + margin * 0.55f, rect.centerY() + 5 * density, 17f, textColor)
        }
        val status = if (control.visible) "Prep " + prepMs + " ms  ·  Model " + modelMs + " ms" else message
        label(c, status, margin, h * 0.95f, 13f, Color.LTGRAY)
        if (control.visible) {
            val cx = control.x * w
            val cy = control.y * h
            val r = 13 * density
            ink.style = Paint.Style.FILL
            ink.color = Color.BLACK
            c.drawCircle(cx, cy, 6 * density, ink)
            ink.color = Color.WHITE
            c.drawCircle(cx, cy, 4 * density, ink)
            ink.style = Paint.Style.STROKE
            ink.strokeWidth = 3 * density
            ink.color = 0xff687881.toInt()
            c.drawCircle(cx, cy, r, ink)
            ink.color = Color.WHITE
            c.drawArc(cx - r, cy - r, cx + r, cy + r, -90f, control.progress * 360f, false, ink)
            ink.style = Paint.Style.FILL
        }
    }
}
