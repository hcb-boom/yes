package com.presently.app
import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import android.util.LruCache
import android.view.MotionEvent
import android.view.View

/** Scenic backgrounds are bundled images (bg_00..bg_16). 0-9 mountains, 10 Aurora Summit (range reward), 11-16 free scenes. */
object Scenic {
    private val cache = LruCache<Int, Bitmap>(14)
    private val extra = listOf("Aurora Summit", "Dawn Meadow", "Misty Lake", "Desert Canyon", "Sakura Hill", "Starry Camp", "Ocean Cliff", "Deep Focus")
    fun name(i: Int) = if (i < 10) Climb.names[i] else extra[i - 10]
    fun bitmap(c: Context, i: Int, sample: Int): Bitmap? {
        val key = i * 10 + sample; cache.get(key)?.let { return it }
        val id = c.resources.getIdentifier("bg_%02d".format(i), "drawable", c.packageName); if (id == 0) return null
        val b = BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        cache.put(key, b); return b
    }
    /** Draws scene i cropped to fill w by h. vAlign 0 = top, 1 = bottom. */
    fun draw(c: Context, cv: Canvas, w: Float, h: Float, i: Int, sample: Int = 2, vAlign: Float = .3f) {
        val b = bitmap(c, i, sample) ?: run { cv.drawColor(Color.parseColor("#1B2040")); return }
        var sw = b.width.toFloat(); var sh = sw * h / w
        if (sh > b.height) { sh = b.height.toFloat(); sw = sh * w / h }
        val x = (b.width - sw) / 2; val y = (b.height - sh) * vAlign
        cv.drawBitmap(b, Rect(x.toInt(), y.toInt(), (x + sw).toInt(), (y + sh).toInt()), RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
    }
}

class ScenicDrawable(private val ctx: Context, private val idx: Int) : Drawable() {
    override fun draw(c: Canvas) { Scenic.draw(ctx, c, bounds.width().toFloat(), bounds.height().toFloat(), idx, 1, .3f) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.OPAQUE
}

object Bg {
    private var cache: Bitmap? = null; private var cacheT = 0L
    fun reset() { cache = null; cacheT = 0L }
    fun unlocked(c: Context, i: Int) = if (i >= 11) true else if (i == 10) "range" in Store.coll(c) else "m$i" in Store.coll(c)
    fun drawable(c: Context): Drawable? {
        val raw = Store.str(c, "bgsel"); if (raw == "none") return null; val sel = raw.ifEmpty { "s17" }
        val base: Drawable = if (sel == "photo") {
            val f = java.io.File(c.filesDir, "bg.jpg"); if (!f.exists()) return null
            if (cache == null || cacheT != f.lastModified()) { cache = BitmapFactory.decodeFile(f.path); cacheT = f.lastModified() }
            BitmapDrawable(c.resources, cache ?: return null)
        } else { val i = sel.removePrefix("s").toIntOrNull() ?: return null; if (!unlocked(c, i)) return null; ScenicDrawable(c, i) }
        return LayerDrawable(arrayOf(base, ColorDrawable(Color.argb(95, 0, 0, 0))))
    }
}

class ScenicView(c: Context, private val idx: Int, private val locked: Boolean, private val label: String) : View(c) {
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 110))
    override fun onDraw(cv: Canvas) {
        val clip = Path(); clip.addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 28f, 28f, Path.Direction.CW); cv.clipPath(clip)
        Scenic.draw(context, cv, width.toFloat(), height.toFloat(), idx, 4, .3f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (locked) { p.color = Color.argb(170, 0, 0, 0); cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p) }
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = Ui.dp(context, 12).toFloat(); p.setShadowLayer(6f, 0f, 2f, Color.BLACK)
        cv.drawText((if (locked) "🔒 " else "") + label, width / 2f, height - Ui.dp(context, 10).toFloat(), p)
    }
}

/** 2 x 5 puzzle of the Aurora Summit scene; one piece per mountain summit. */
class PuzzleView(c: Context, private val got: Set<Int>) : View(c) {
    override fun onMeasure(w: Int, h: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, minOf(s, Ui.dp(context, 230)) * 16 / 9) }
    override fun onDraw(c: Canvas) {
        val b = Scenic.bitmap(context, 10, 2) ?: return; val pw = minOf(width, Ui.dp(context, 230)).toFloat(); val ph = pw * 16 / 9; val ox = (width - pw) / 2
        val cw = pw / 2; val chh = ph / 5; val sw = b.width / 2f; val sh = b.height / 5f; val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (i in 0 until 10) {
            val col = i % 2; val row = i / 2; val dst = RectF(ox + col * cw + 3, row * chh + 3, ox + (col + 1) * cw - 3, (row + 1) * chh - 3)
            if (i in got) c.drawBitmap(b, Rect((col * sw).toInt(), (row * sh).toInt(), ((col + 1) * sw).toInt(), ((row + 1) * sh).toInt()), dst, p)
            else { p.style = Paint.Style.FILL; p.color = Ui.TRACK; c.drawRoundRect(dst, 14f, 14f, p); p.color = Ui.MUTE; p.textAlign = Paint.Align.CENTER; p.textSize = chh * .4f; c.drawText("🧩", dst.centerX(), dst.centerY() + chh * .14f, p) }
        }
    }
}

class MountainView(c: Context, private val m: Int, private val frac: Float, private val brs: List<Climb.Br>, private val st: List<Int>, private val onTap: (Climb.Br) -> Unit) : View(c) {
    private val pts = arrayOf(0.12f to 0.93f, 0.42f to 0.82f, 0.22f to 0.64f, 0.56f to 0.50f, 0.38f to 0.33f, 0.60f to 0.15f)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val nodes = ArrayList<PointF>()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(context, 400))
    private fun pt(i: Int) = PointF(pts[i].first * width, pts[i].second * height)
    private fun at(f: Float): PointF {
        val segs = FloatArray(pts.size - 1) { Math.hypot((pt(it + 1).x - pt(it).x).toDouble(), (pt(it + 1).y - pt(it).y).toDouble()).toFloat() }
        var d = segs.sum() * f.coerceIn(0f, 1f)
        for (i in segs.indices) { if (d <= segs[i] || i == segs.lastIndex) { val t = (d / segs[i]).coerceIn(0f, 1f); val a = pt(i); val b = pt(i + 1); return PointF(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) }; d -= segs[i] }
        return pt(0)
    }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val t = System.currentTimeMillis() / 1000.0
        val clip = Path(); clip.addRoundRect(RectF(0f, 0f, w, h), 40f, 40f, Path.Direction.CW); c.clipPath(clip)
        Scenic.draw(context, c, w, h, m, 2, .12f)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        val full = Path(); for (i in pts.indices) { val q = pt(i); if (i == 0) full.moveTo(q.x, q.y) else full.lineTo(q.x, q.y) }
        p.strokeWidth = Ui.dp(context, 9).toFloat(); p.color = Color.argb(110, 0, 0, 0); c.drawPath(full, p)
        p.strokeWidth = Ui.dp(context, 5).toFloat(); p.color = Color.WHITE; p.pathEffect = DashPathEffect(floatArrayOf(22f, 14f), 0f); c.drawPath(full, p); p.pathEffect = null
        val prog = Path(); for (i in 0..40) { val q = at(frac * i / 40f); if (i == 0) prog.moveTo(q.x, q.y) else prog.lineTo(q.x, q.y) }
        p.color = Ui.GOLD; c.drawPath(prog, p)
        nodes.clear(); p.textAlign = Paint.Align.CENTER
        for ((k, b) in brs.withIndex()) {
            val a = at(b.at); val side = if (a.x < w * 0.5f) 1 else -1; val n = PointF(a.x + side * w * 0.27f, a.y - h * 0.035f); nodes.add(n); val s = st[k]
            p.style = Paint.Style.STROKE; p.strokeWidth = Ui.dp(context, 3).toFloat(); p.color = if (s == 2) Ui.GOLD else if (s == 1) Color.WHITE else Color.argb(120, 255, 255, 255)
            p.pathEffect = DashPathEffect(floatArrayOf(14f, 10f), (-(t * 25) % 24).toFloat()); c.drawLine(a.x, a.y, n.x, n.y, p); p.pathEffect = null
            val pulse = if (s == 1) (0.5 + 0.5 * Math.sin(t * 3 + k)).toFloat() else 0f; val r = Ui.dp(context, 19) + pulse * Ui.dp(context, 3)
            p.style = Paint.Style.FILL; p.color = Color.argb(225, 20, 24, 44); c.drawCircle(n.x, n.y, r, p)
            p.style = Paint.Style.STROKE; p.color = if (s == 2) Ui.GOLD else if (s == 1) Ui.ORANGE else Color.GRAY; c.drawCircle(n.x, n.y, r, p)
            p.style = Paint.Style.FILL; p.textSize = Ui.dp(context, 20).toFloat(); p.color = Color.WHITE
            c.drawText(if (s == 2) b.reward.emoji else if (s == 1) Climb.themeEmoji[b.theme] else "🔒", n.x, n.y + Ui.dp(context, 7), p)
        }
        p.style = Paint.Style.FILL; val top = pt(pts.size - 1); p.textSize = Ui.dp(context, 26).toFloat(); c.drawText("🚩", top.x, top.y - Ui.dp(context, 4), p)
        val cl = at(frac); p.textSize = Ui.dp(context, 28).toFloat(); c.drawText("🧗", cl.x, cl.y + (Math.sin(t * 4) * Ui.dp(context, 3)).toFloat(), p)
        postInvalidateOnAnimation()
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) nodes.forEachIndexed { i, n -> if (Math.hypot((e.x - n.x).toDouble(), (e.y - n.y).toDouble()) < Ui.dp(context, 26)) onTap(brs[i]) }
        return e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_UP
    }
}
