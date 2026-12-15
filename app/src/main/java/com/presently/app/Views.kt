package com.presently.app
import android.animation.*
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator

class FocusOrb(c: Context) : View(c) {
    var title = ""; var sub = ""; var prog = -1f
    var cA = Ui.P1; var cB = Ui.P2; var ring = Ui.ORANGE; var glass = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val s = width.toFloat(); val cx = s / 2; val cy = s / 2; val r = s * 0.34f
        val pulse = (0.5 + 0.5 * Math.sin((System.currentTimeMillis() % 3000) / 3000.0 * 2 * Math.PI)).toFloat()
        p.style = Paint.Style.FILL; p.shader = null
        p.color = cA; p.alpha = (35 + 45 * pulse).toInt(); c.drawCircle(cx, cy, r + s * (0.05f + 0.05f * pulse), p)
        p.color = cB; p.alpha = (25 + 25 * pulse).toInt(); c.drawCircle(cx, cy, r + s * (0.10f + 0.04f * pulse), p)
        p.alpha = 255
        p.style = Paint.Style.STROKE; p.strokeWidth = s * 0.035f; p.strokeCap = Paint.Cap.ROUND
        val rr = r + s * 0.045f; val rect = RectF(cx - rr, cy - rr, cx + rr, cy + rr)
        p.color = Ui.TRACK; c.drawCircle(cx, cy, rr, p)
        if (prog >= 0) { p.color = ring; c.drawArc(rect, -90f, 360f * prog.coerceIn(0f, 1f), false, p) }
        p.style = Paint.Style.FILL; p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Color.argb(if (glass) 120 else 255, Color.red(cA), Color.green(cA), Color.blue(cA)), Color.argb(if (glass) 120 else 255, Color.red(cB), Color.green(cB), Color.blue(cB)), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        if (glass) { p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.argb(180, 255, 255, 255); c.drawCircle(cx, cy, r, p); p.style = Paint.Style.FILL; p.setShadowLayer(10f, 0f, 2f, Color.BLACK) }
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = s * 0.15f; c.drawText(title, cx, cy + s * 0.02f, p)
        p.typeface = Typeface.DEFAULT; p.textSize = s * 0.05f; p.alpha = 220; c.drawText(sub, cx, cy + s * 0.10f, p); p.clearShadowLayer()
        postInvalidateOnAnimation()
    }
}

class BreathView(c: Context) : View(c) {
    class Ph(val name: String, val sec: Float, val to: Float)
    private var phases = listOf<Ph>(); private var on = false
    private var startAt = 0L; private var total = 0f; private var len = 1f; private var cycles = 1; private var lastSec = -1
    private var scale = 0.55f; private var label = "Ready"; private var count = ""; private var lastIdx = -1; private var cycleTxt = ""; private var prog = 0f
    var onPhase: ((Ph) -> Unit)? = null; var onDone: (() -> Unit)? = null; var onTick: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val running: Boolean get() = on
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 300))

    /** Driven by the real clock each frame, so it works even if the phone has animations switched off. */
    private val frame = object : Runnable { override fun run() {
        if (!on) return
        val t = (SystemClock.elapsedRealtime() - startAt) / 1000f
        if (t >= total) { on = false; keepScreenOn = false; label = "Well done 🌿"; count = ""; cycleTxt = ""; scale = 0.55f; prog = 1f; invalidate(); onTick?.invoke(0); onDone?.invoke(); return }
        update(t % len, (t / len).toInt() + 1); prog = t / total
        val s = Math.ceil((total - t).toDouble()).toInt(); if (s != lastSec) { lastSec = s; onTick?.invoke(s) }
        invalidate(); postOnAnimation(this) } }

    fun start(ph: List<Ph>, minutes: Int) = startSec(ph, minutes * 60)
    fun startSec(ph: List<Ph>, seconds: Int) {
        stop(); phases = ph; len = ph.sumOf { it.sec.toDouble() }.toFloat(); cycles = maxOf(1, Math.round(seconds / len)); total = len * cycles
        lastIdx = -1; lastSec = -1; startAt = SystemClock.elapsedRealtime(); on = true; keepScreenOn = true; postOnAnimation(frame)
    }
    fun stop() { on = false; removeCallbacks(frame); keepScreenOn = false; label = "Ready"; count = ""; cycleTxt = ""; scale = 0.55f; prog = 0f; invalidate() }

    private fun update(t: Float, cyc: Int) {
        var acc = 0f
        for ((i, ph) in phases.withIndex()) {
            if (t < acc + ph.sec || i == phases.lastIndex) {
                val f = ((t - acc) / ph.sec).coerceIn(0f, 1f); val from = if (i == 0) phases.last().to else phases[i - 1].to
                scale = from + (ph.to - from) * (f * f * (3 - 2 * f)); label = ph.name; cycleTxt = "Cycle $cyc/$cycles"
                count = Math.ceil((ph.sec * (1 - f)).toDouble()).toInt().coerceAtLeast(1).toString()
                if (i != lastIdx) { lastIdx = i; onPhase?.invoke(ph) }
                break
            }
            acc += ph.sec
        }
    }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val m = minOf(width, height).toFloat(); val r = m * 0.32f * scale
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = Ui.dp(context, 5).toFloat(); p.strokeCap = Paint.Cap.ROUND
        val rr = m * 0.46f; p.color = Ui.TRACK; c.drawCircle(cx, cy, rr, p)
        p.color = Ui.ORANGE; c.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), -90f, 360f * prog, false, p)
        p.style = Paint.Style.FILL
        for (k in 3 downTo 1) { p.color = Ui.P1; p.alpha = 22 + (3 - k) * 10; c.drawCircle(cx, cy, r * (1f + 0.12f * k), p) }
        p.alpha = 255; p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Ui.P1, Ui.P2, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = Ui.dp(context, 20).toFloat(); c.drawText(label, cx, cy - Ui.dp(context, 4), p)
        p.textSize = Ui.dp(context, 34).toFloat(); c.drawText(count, cx, cy + Ui.dp(context, 36), p)
        p.typeface = Typeface.DEFAULT; p.textSize = Ui.dp(context, 12).toFloat(); p.alpha = 220; c.drawText(cycleTxt, cx, cy + Ui.dp(context, 62), p); p.alpha = 255
    }
}

class XpBar(c: Context, private val xp: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var k = 0f
    override fun onAttachedToWindow() { super.onAttachedToWindow(); ValueAnimator.ofFloat(0f, 1f).apply { duration = 1000; addUpdateListener { k = it.animatedValue as Float }; start() } }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 46))
    override fun onDraw(c: Canvas) {
        val lv = 1 + Math.sqrt(xp / 50.0).toInt(); val base = 50 * (lv - 1) * (lv - 1); val next = 50 * lv * lv
        val frac = (xp - base).toFloat() / (next - base); val d = Ui.dp(context, 1).toFloat()
        val bx = 48 * d; val bh = 14 * d; val by = 14 * d; val bw = width - bx
        p.style = Paint.Style.FILL; p.shader = null
        p.color = Color.argb(70, 255, 255, 255); c.drawRoundRect(bx, by, bx + bw, by + bh, bh, bh, p)
        val fw = maxOf(bh, bw * frac * k)
        p.shader = LinearGradient(bx, 0f, bx + bw, 0f, intArrayOf(Ui.GOLD, Ui.ORANGE, Color.parseColor("#FF4D8D")), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(bx, by, bx + fw, by + bh, bh, bh, p); p.shader = null
        val sx = bx + ((System.currentTimeMillis() % 2200) / 2200f) * fw
        p.color = Color.argb(90, 255, 255, 255); c.drawRoundRect(minOf(sx, bx + fw - 24 * d).coerceAtLeast(bx), by + 2 * d, minOf(sx + 24 * d, bx + fw), by + bh - 2 * d, 6 * d, 6 * d, p)
        p.shader = LinearGradient(0f, 0f, 40 * d, 40 * d, Ui.GOLD, Ui.ORANGE, Shader.TileMode.CLAMP); c.drawCircle(22 * d, 22 * d, 20 * d, p); p.shader = null
        p.color = Color.parseColor("#3A2300"); p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 17 * d
        c.drawText("$lv", 22 * d, 28 * d, p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.RIGHT; p.textSize = 11 * d; p.typeface = Typeface.DEFAULT
        c.drawText("${xp - base} / ${next - base} XP to level ${lv + 1}", width.toFloat(), 41 * d, p)
        postInvalidateOnAnimation()
    }
}

class PatternView(c: Context, private val onDone: (String) -> Unit) : View(c) {
    private val sel = ArrayList<Int>(); private var fx = -1f; private var fy = -1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val value: String get() = sel.joinToString("")
    override fun onMeasure(w: Int, h: Int) { val s = minOf(MeasureSpec.getSize(w), Ui.dp(context, 280)); setMeasuredDimension(s, s) }
    private fun cx(i: Int) = width * (0.17f + 0.33f * (i % 3)); private fun cy(i: Int) = height * (0.17f + 0.33f * (i / 3))
    fun clear() { sel.clear(); fx = -1f; invalidate() }
    private fun hit(x: Float, y: Float) {
        for (i in 0 until 9) if ((i + 1) !in sel && Math.hypot((x - cx(i)).toDouble(), (y - cy(i)).toDouble()) < Ui.dp(context, 34)) { sel.add(i + 1); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); sel.clear(); fx = e.x; fy = e.y; hit(e.x, e.y) }
            MotionEvent.ACTION_MOVE -> { fx = e.x; fy = e.y; hit(e.x, e.y) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { fx = -1f; if (sel.isNotEmpty()) onDone(value) }
        }
        invalidate(); return true
    }
    override fun onDraw(c: Canvas) {
        p.style = Paint.Style.STROKE; p.strokeWidth = Ui.dp(context, 5).toFloat(); p.strokeCap = Paint.Cap.ROUND; p.color = Ui.P1
        for (k in 1 until sel.size) c.drawLine(cx(sel[k - 1] - 1), cy(sel[k - 1] - 1), cx(sel[k] - 1), cy(sel[k] - 1), p)
        if (fx >= 0 && sel.isNotEmpty()) c.drawLine(cx(sel.last() - 1), cy(sel.last() - 1), fx, fy, p)
        p.style = Paint.Style.FILL
        for (i in 0 until 9) {
            val on = (i + 1) in sel
            p.color = if (on) Ui.P1 else Ui.TRACK; c.drawCircle(cx(i), cy(i), Ui.dp(context, if (on) 16 else 12).toFloat(), p)
            if (on) { p.color = Color.WHITE; c.drawCircle(cx(i), cy(i), Ui.dp(context, 5).toFloat(), p) }
        }
    }
}

class AchTree(c: Context, private val have: Set<String>, private val onTap: (A) -> Unit) : View(c) {
    private var ox = 0f; private var oy = 0f; private var lx = 0f; private var ly = 0f; private var sx = 0f; private var sy = 0f; private var moved = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = Ui.dp(c, 78).toFloat(); private val r = Ui.dp(c, 25).toFloat()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 460))
    private fun pos(a: A): PointF { val rad = Math.toRadians(a.angle.toDouble()); return PointF(width / 2f + ox + (Math.cos(rad) * a.dist * u).toFloat(), height / 2f + oy + (Math.sin(rad) * a.dist * u).toFloat()) }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); lx = e.x; ly = e.y; sx = e.x; sy = e.y; moved = false }
            MotionEvent.ACTION_MOVE -> {
                ox = (ox + e.x - lx).coerceIn(-u * 7.5f, u * 7.5f); oy = (oy + e.y - ly).coerceIn(-u * 7.5f, u * 7.5f); lx = e.x; ly = e.y
                if (Math.hypot((e.x - sx).toDouble(), (e.y - sy).toDouble()) > Ui.dp(context, 8)) moved = true; invalidate()
            }
            MotionEvent.ACTION_UP -> if (!moved) Ach.all.firstOrNull { val q = pos(it); Math.hypot((e.x - q.x).toDouble(), (e.y - q.y).toDouble()) < r * 1.2 }?.let { onTap(it) }
        }
        return true
    }
    override fun onDraw(c: Canvas) {
        val t = System.currentTimeMillis() / 1000.0; val byId = Ach.all.associateBy { it.id }
        p.style = Paint.Style.STROKE; p.strokeWidth = Ui.dp(context, 4).toFloat(); p.strokeCap = Paint.Cap.ROUND
        for (a in Ach.all) { val par = a.parent?.let { byId[it] } ?: continue
            val on = a.id in have && par.id in have; p.color = if (on) Ui.GOLD else Ui.TRACK
            p.pathEffect = if (on) DashPathEffect(floatArrayOf(18f, 12f), (-(t * 30) % 30).toFloat()) else null
            val s0 = pos(par); val e = pos(a); c.drawLine(s0.x, s0.y, e.x, e.y, p) }
        p.pathEffect = null
        for (a in Ach.all) {
            val q = pos(a); val got = a.id in have; val qy = q.y + (Math.sin(t * 1.4 + a.angle) * Ui.dp(context, 2)).toFloat()
            if (got) { val ph = (0.5 + 0.5 * Math.sin(t * 2 + a.dist)).toFloat(); p.style = Paint.Style.FILL; p.color = Ui.GOLD; p.alpha = (40 + 50 * ph).toInt(); c.drawCircle(q.x, qy, r * (1.2f + 0.25f * ph), p); p.alpha = 255 }
            p.style = Paint.Style.FILL; p.color = if (got) Ui.GOLD else Ui.CARD; c.drawCircle(q.x, qy, r, p)
            p.style = Paint.Style.STROKE; p.color = if (got) Ui.ORANGE else Ui.MUTE; p.strokeWidth = Ui.dp(context, 2).toFloat(); c.drawCircle(q.x, qy, r, p)
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = r; p.color = Color.BLACK; p.alpha = if (got) 255 else 70
            c.drawText(a.emoji, q.x, qy + r * 0.35f, p)
            p.alpha = 255; p.color = if (got) Ui.INK else Ui.MUTE; p.textSize = Ui.dp(context, 10).toFloat(); c.drawText(a.title, q.x, qy + r + Ui.dp(context, 13), p)
        }
        postInvalidateOnAnimation()
    }
}
