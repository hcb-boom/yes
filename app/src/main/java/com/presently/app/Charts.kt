package com.presently.app
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View

class Ring(c: Context, private val frac: Float, private val col: Int, private val big: String, private val small: String) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var k = 0f
    override fun onAttachedToWindow() { super.onAttachedToWindow(); ValueAnimator.ofFloat(0f, 1f).apply { duration = 900; addUpdateListener { k = it.animatedValue as Float; invalidate() }; start() } }
    override fun onMeasure(w: Int, h: Int) { val s = minOf(MeasureSpec.getSize(w).takeIf { it > 0 } ?: Ui.dp(context, 110), Ui.dp(context, 120)); setMeasuredDimension(s, s) }
    override fun onDraw(c: Canvas) {
        val s = width.toFloat(); val st = Ui.dp(context, 9).toFloat(); val r = RectF(st, st, s - st, s - st)
        p.style = Paint.Style.STROKE; p.strokeWidth = st; p.strokeCap = Paint.Cap.ROUND
        p.color = Ui.TRACK; c.drawArc(r, 0f, 360f, false, p)
        p.color = col; c.drawArc(r, -90f, 360f * frac.coerceIn(0f, 1f) * k, false, p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER
        p.color = Ui.INK; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = Ui.dp(context, 20).toFloat(); c.drawText(big, s / 2, s / 2 + Ui.dp(context, 2), p)
        p.color = Ui.MUTE; p.typeface = Typeface.DEFAULT; p.textSize = Ui.dp(context, 10).toFloat(); c.drawText(small, s / 2, s / 2 + Ui.dp(context, 18), p)
    }
}

class Bars(c: Context, private val v: List<Int>, private val l: List<String>, private val col: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var k = 0f
    override fun onAttachedToWindow() { super.onAttachedToWindow(); ValueAnimator.ofFloat(0f, 1f).apply { duration = 800; addUpdateListener { k = it.animatedValue as Float; invalidate() }; start() } }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 160))
    override fun onDraw(c: Canvas) {
        val mx = maxOf(v.maxOrNull() ?: 1, 1); val n = v.size; val slot = width / n.toFloat(); val bw = slot * 0.55f
        val top = Ui.dp(context, 22).toFloat(); val bottom = height - Ui.dp(context, 22).toFloat(); val min = Ui.dp(context, 4).toFloat()
        p.textAlign = Paint.Align.CENTER; p.textSize = Ui.dp(context, 11).toFloat()
        for (i in 0 until n) {
            val cx = slot * i + slot / 2; val hh = maxOf((bottom - top) * v[i] / mx * k, min)
            p.style = Paint.Style.FILL; p.color = if (v[i] == 0) Ui.TRACK else if (i == n - 1) Ui.GOLD else col
            c.drawRoundRect(cx - bw / 2, bottom - hh, cx + bw / 2, bottom, 14f, 14f, p)
            p.color = Ui.INK; c.drawText(v[i].toString(), cx, bottom - hh - 8f, p)
            p.color = Ui.MUTE; c.drawText(l[i], cx, height - 4f, p)
        }
    }
}
