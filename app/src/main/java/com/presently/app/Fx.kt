package com.presently.app
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ScrollView

/** Transparent overlay (never takes touches) that draws confetti bursts, floating "+1" texts and screen flashes. */
class FxView(c: Context) : View(c) {
    private class P(var x: Float, var y: Float, var vx: Float, var vy: Float, val born: Long, val life: Long, val color: Int, val size: Float, var rot: Float, val vr: Float, val round: Boolean)
    private class T(val s: String, val x: Float, val y: Float, val born: Long, val life: Long, val color: Int, val size: Float)
    private val ps = ArrayList<P>(); private val ts = ArrayList<T>(); private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var last = 0L; private var flashAt = 0L; private var flashColor = 0
    private val d = c.resources.displayMetrics.density
    private val rnd = java.util.Random()
    init { isClickable = false; isFocusable = false }
    companion object { val COLORS = intArrayOf(Color.parseColor("#FFC83D"), Color.parseColor("#FF5A4E"), Color.parseColor("#2FC47A"), Color.parseColor("#3D8BFF"), Color.parseColor("#B04DFF"), Color.parseColor("#FF8A1F"), Color.parseColor("#19C3E6")) }

    fun centerOf(v: View): Pair<Float, Float> {
        val a = IntArray(2); val b = IntArray(2); v.getLocationInWindow(a); getLocationInWindow(b)
        return (a[0] - b[0] + v.width / 2f) to (a[1] - b[1] + v.height / 2f)
    }
    fun burst(x: Float, y: Float, n: Int = 24, power: Float = 1f, colors: IntArray = COLORS) {
        val now = SystemClock.uptimeMillis()
        repeat(n) {
            val ang = rnd.nextFloat() * 6.2832f; val sp = (180f + rnd.nextFloat() * 520f) * d * power
            ps.add(P(x, y, Math.cos(ang.toDouble()).toFloat() * sp, Math.sin(ang.toDouble()).toFloat() * sp - 220f * d, now, 700L + rnd.nextInt(500), colors[rnd.nextInt(colors.size)], (4f + rnd.nextFloat() * 5f) * d, rnd.nextFloat() * 360f, (rnd.nextFloat() - 0.5f) * 720f, rnd.nextInt(3) == 0))
        }
        kick()
    }
    /** Confetti falling from the top of the screen. */
    fun rain(n: Int = 60) {
        val now = SystemClock.uptimeMillis(); val w = width.toFloat().coerceAtLeast(1f)
        repeat(n) {
            ps.add(P(rnd.nextFloat() * w, -20f * d - rnd.nextFloat() * 120f * d, (rnd.nextFloat() - 0.5f) * 160f * d, (120f + rnd.nextFloat() * 260f) * d, now + rnd.nextInt(500), 2200L + rnd.nextInt(900), COLORS[rnd.nextInt(COLORS.size)], (5f + rnd.nextFloat() * 6f) * d, rnd.nextFloat() * 360f, (rnd.nextFloat() - 0.5f) * 540f, rnd.nextInt(4) == 0))
        }
        kick()
    }
    fun text(s: String, x: Float, y: Float, color: Int, sp: Float = 26f) { ts.add(T(s, x, y, SystemClock.uptimeMillis(), 900L, color, sp * d)); kick() }
    fun flash(color: Int) { flashAt = SystemClock.uptimeMillis(); flashColor = color; kick() }
    private fun kick() { last = SystemClock.uptimeMillis(); postInvalidateOnAnimation() }

    override fun onDraw(cv: Canvas) {
        val now = SystemClock.uptimeMillis(); val dt = ((now - last).coerceIn(0L, 50L)) / 1000f; last = now
        if (flashAt > 0) { val k = (now - flashAt) / 380f; if (k < 1f) { p.style = Paint.Style.FILL; p.color = flashColor; p.alpha = ((1f - k) * 70).toInt(); cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p) } else flashAt = 0L }
        val it = ps.iterator()
        while (it.hasNext()) {
            val q = it.next(); val age = now - q.born; if (age < 0) continue
            if (age > q.life) { it.remove(); continue }
            q.vy += 1500f * d * dt; q.vx *= (1f - 1.4f * dt); q.x += q.vx * dt; q.y += q.vy * dt; q.rot += q.vr * dt
            p.style = Paint.Style.FILL; p.color = q.color; p.alpha = (255 * (1f - Math.max(0f, (age - q.life * 0.6f) / (q.life * 0.4f)))).toInt().coerceIn(0, 255)
            if (q.round) cv.drawCircle(q.x, q.y, q.size * 0.6f, p) else { cv.save(); cv.rotate(q.rot, q.x, q.y); cv.drawRect(q.x - q.size, q.y - q.size * 0.5f, q.x + q.size, q.y + q.size * 0.5f, p); cv.restore() }
        }
        val ti = ts.iterator()
        while (ti.hasNext()) {
            val t = ti.next(); val k = (now - t.born).toFloat() / t.life; if (k >= 1f) { ti.remove(); continue }
            val pop = if (k < 0.18f) OvershootInterpolator(3f).getInterpolation(k / 0.18f) else 1f
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = t.size * pop
            p.setShadowLayer(6f, 0f, 2f, Color.argb(120, 0, 0, 0)); p.color = t.color; p.alpha = (255 * (1f - Math.max(0f, (k - 0.6f) / 0.4f))).toInt().coerceIn(0, 255)
            cv.drawText(t.s, t.x, t.y - 70f * d * k, p); p.clearShadowLayer()
        }
        if (ps.isNotEmpty() || ts.isNotEmpty() || flashAt > 0) postInvalidateOnAnimation()
    }
}

/** ScrollView that reports a fast horizontal fling so tabs can be switched by swiping. */
class SwipeScroll(c: Context) : ScrollView(c) {
    var onSwipe: ((Int) -> Unit)? = null
    var allow: () -> Boolean = { true }
    private val gd = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (e1 == null || !allow()) return false
            val dx = e2.x - e1.x; val dy = e2.y - e1.y
            if (Math.abs(dx) > Ui.dp(context, 110) && Math.abs(dx) > Math.abs(dy) * 2.2f && Math.abs(vx) > 1100f) { onSwipe?.invoke(if (dx < 0) 1 else -1); return true }
            return false
        }
    })
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { gd.onTouchEvent(e); return super.dispatchTouchEvent(e) }
}
