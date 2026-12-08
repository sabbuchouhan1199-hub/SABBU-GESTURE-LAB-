package com.gexor.proton

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import kotlin.math.roundToInt

class NotesSurface(context: Context, state: Bundle?, private val cameraChanged: () -> Unit) : FrameLayout(context) {
    private val prefs = context.getSharedPreferences("reader", 0)
    val twoHands get() = prefs.getBoolean("twoHands", false)
    private val notes = listOf("Project Proton" to R.string.project_note, "Gesture guide" to R.string.gesture_note)
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val title = TextView(context)
    private val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val viewport = ScrollView(context)
    private val bar = LinearLayout(context)
    private val info = TextView(context)
    private val controls = mutableListOf<Button>()
    private val motion = ReadingMotion()
    private var aim = HandControl(420)
    private val loc = IntArray(2)
    private val origin = IntArray(2)
    private var note = state?.getInt("note", -1) ?: -1
    private var forward = state?.getInt("forward", -1) ?: -1
    private var offset = state?.getInt("offset", 0) ?: 0
    private var blockedButton: Button? = null
    private var arrow = 0
    private var speed = prefs.getInt("gain", 1).coerceIn(0, 2)
    private var lastFrame = -1L
    private var heldByTouch = 0
    private val repeatTouch = object : Runnable {
        override fun run() {
            if (heldByTouch != 0) {
                viewport.scrollBy(0, dp(heldByTouch * 9)); postDelayed(this, 32)
            }
        }
    }
    private var shownX = 0f
    private var shownY = 0f
    private var fromX = 0f
    private var fromY = 0f
    private var transitionStart = 0L
    private var transitionMs = 0L
    private var lastLabel = -1000L

    private val cursor = object : View(context) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            if (!aim.visible) return
            val fraction = if (transitionMs == 0L) 1f else
                ((android.os.SystemClock.uptimeMillis() - transitionStart).toFloat() / transitionMs).coerceIn(0f, 1f)
            val weight = 1f - (1f - fraction) * (1f - fraction)
            shownX = fromX + (aim.x - fromX) * weight
            shownY = fromY + (aim.y - fromY) * weight
            if (fraction < 1f) postInvalidateOnAnimation()
            val x = shownX * width; val y = shownY * height
            paint.style = Paint.Style.FILL; paint.color = Color.BLACK
            c.drawCircle(x, y, dp(6).toFloat(), paint)
            paint.color = Color.WHITE; c.drawCircle(x, y, dp(3).toFloat(), paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(3).toFloat()
            val r = dp(12).toFloat()
            c.drawArc(x-r,y-r,x+r,y+r,-90f,360f * aim.progress,false,paint)
        }
    }
    private val directions = mutableMapOf<Button,Int>()
    init {
        setBackgroundColor(Color.rgb(15,23,26))
        addView(column, LayoutParams(-1,-1))
        column.setPadding(dp(12), 0, dp(12), dp(4))
        title.textSize = 22f; title.gravity = Gravity.CENTER_VERTICAL; title.setTextColor(Color.WHITE)
        column.addView(title, LinearLayout.LayoutParams(-1,dp(52)))
        viewport.addView(body); column.addView(viewport, LinearLayout.LayoutParams(-1,0,1f))
        column.addView(bar); column.addView(info)
        info.textSize = 13f; info.setTextColor(Color.LTGRAY)
        addView(cursor, LayoutParams(-1,-1))
        render()
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).roundToInt()
    private fun button(parent: LinearLayout, name: String, action: () -> Unit): Button {
        val b = Button(context).apply {
            text = name; isAllCaps = false; textSize = 14f
            setPadding(dp(3),0,dp(3),0); setOnClickListener { action() }
        }
        controls.add(b)
        parent.addView(b, if (parent === bar) LinearLayout.LayoutParams(0,dp(48),1f)
            else LinearLayout.LayoutParams(-1,dp(54)))
        return b
    }
    private fun render() {
        stopInputs(); controls.clear(); directions.clear(); body.removeAllViews(); bar.removeAllViews()
        title.text = notes.getOrNull(note)?.first ?: "Notes"
        if (note in notes.indices) {
            body.addView(TextView(context).apply {
                textSize = 20f; setTextColor(Color.WHITE); setLineSpacing(dp(5).toFloat(),1f)
                setPadding(dp(7),dp(12),dp(7),dp(36)); setText(notes[note].second)
            })
            button(bar,"Back") { back() }
            scrollButton("↑", -1); scrollButton("↓", 1)
        } else {
            notes.forEachIndexed { i, n -> button(body,n.first) { note=i; forward=-1; offset=0; render() } }
            button(bar,"Forward") { ahead() }.isEnabled = forward in notes.indices
            button(bar,"Gain " + listOf("low","mid","high")[speed]) {
                speed=(speed+1)%3; prefs.edit().putInt("gain",speed).apply(); render()
            }
            button(bar,if (twoHands) "2 hands" else "1 hand") {
                prefs.edit().putBoolean("twoHands",!twoHands).apply(); render(); cameraChanged()
            }
        }
        val destination = if (note >= 0) offset else 0
        viewport.post { viewport.scrollTo(0,destination) }
    }
    private fun scrollButton(label: String, dir: Int) {
        val b = button(bar,label) { viewport.scrollBy(0, dp(32)*dir) }
        directions[b] = dir
        b.contentDescription = if(dir < 0) "Scroll up" else "Scroll down"
        b.setOnTouchListener { v,e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { stopTouch(); heldByTouch=dir; repeatTouch.run(); v.isPressed=true }
                MotionEvent.ACTION_MOVE -> if(e.x !in 0f..v.width.toFloat() || e.y !in 0f..v.height.toFloat()) {
                    stopTouch(); v.isPressed=false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { stopTouch(); v.isPressed=false }
            }
            true
        }
    }
    private fun back() { if(note >= 0) { offset=viewport.scrollY; forward=note; note=-1; render() } }
    private fun ahead() { if(note < 0 && forward in notes.indices) { note=forward; forward=-1; render() } }
    private fun stopTouch() { heldByTouch=0; removeCallbacks(repeatTouch) }
    private fun clearHand() { aim.clear(); motion.reset(); arrow=0; lastFrame=-1; cursor.invalidate() }
    fun stopInputs() { clearHand(); stopTouch() }
    fun status(s: String) { clearHand(); lastLabel = -1000; if (info.text != s) info.text=s }
    fun save(state: Bundle) {
        state.putInt("note",note); state.putInt("forward",forward)
        state.putInt("offset",if(note >= 0) viewport.scrollY else offset)
    }
    private fun target(x: Float,y: Float): Int {
        val px=origin[0]+x*width; val py=origin[1]+y*height
        return controls.indexOfFirst { b ->
            b.getLocationInWindow(loc)
            b.isEnabled && px>=loc[0] && px<loc[0]+b.width && py>=loc[1] && py<loc[1]+b.height
        }
    }
    fun hand(x: Float?,y: Float?, t: Long,prep: Int,model: Int,paused: Boolean, backend: String) {
        if(paused || x==null || y==null) {
            status(if(paused) "Palm pause" else "Show one hand in good light"); return
        }
        val gain = when(speed) { 0 -> 1.05f; 2 -> 1.85f; else -> 1.43f }
        val px=(.5f+(x-.5f)*gain).coerceIn(0f,1f)
        val py=(.5f+(y-.5f)*gain).coerceIn(0f,1f)
        val elapsed = if(lastFrame < 0) 0 else (t-lastFrame).coerceIn(0,240).toInt()
        lastFrame=t
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastLabel >= 350) {
            info.text="$backend · Prep $prep ms · Model $model ms"
            lastLabel = now
        }
        fromX = shownX
        fromY = shownY
        transitionStart = now
        transitionMs = if (aim.visible && elapsed in 1..230) (elapsed / 3L).coerceAtMost(45L) else 0L
        getLocationInWindow(origin)
        val action=aim.update(px,py,t) { nx,ny ->
            val index=target(nx,ny)
            if (blockedButton != null && controls.getOrNull(index) === blockedButton) -1
            else { blockedButton=null; index }
        }
        val over=controls.getOrNull(target(aim.x,aim.y))
        val dir=directions[over] ?: 0
        if(dir != arrow) arrow=0
        when(motion.move(px,py,t)) {
            ReadingMotion.Action.BACK -> { back(); return }
            ReadingMotion.Action.FORWARD -> { ahead(); return }
            ReadingMotion.Action.SCROLL -> if(note >= 0 && dir==0)
                viewport.scrollBy(0,(motion.delta*height).roundToInt())
            ReadingMotion.Action.NONE -> Unit
        }
        if(action!=null) {
            val b=controls.getOrNull(action)
            if(b!=null && b===over) {
                if(dir!=0) arrow=dir else { b.performClick(); blockedButton=controls.getOrNull(target(px,py)); return }
            }
        }
        if(arrow!=0) viewport.scrollBy(0, (arrow*dp(250)*elapsed/1000f).roundToInt())
        cursor.invalidate()
    }
}
