package com.presently.app
import android.content.Context
import android.graphics.*
import android.view.View

sealed class Pr
class PC(val x: Float, val y: Float, val r: Float, val fill: Boolean) : Pr()
class PL(val pts: List<Pair<Float, Float>>, val closed: Boolean = false) : Pr()
class PP(val pts: List<Pair<Float, Float>>) : Pr()
class PR(val x: Float, val y: Float, val w: Float, val h: Float, val rad: Float, val fill: Boolean) : Pr()

object Icons {
    private fun arc(cx: Float, cy: Float, r: Float, a0: Int, a1: Int): List<Pair<Float, Float>> = (0..14).map { val a = Math.toRadians((a0 + (a1 - a0) * it / 14.0)); (cx + r * Math.cos(a)).toFloat() to (cy + r * Math.sin(a)).toFloat() }
    private fun wave(y: Float, ph: Float) = PL((0..24).map { (3 + it * .75f) to (y + 2.2f * Math.sin(it * .4 + ph).toFloat()) })
    val focus = listOf(PC(12f, 12f, 8.5f, false), PC(12f, 12f, 4.5f, false), PC(12f, 12f, 1.6f, true))
    val breathe = listOf(wave(8f, 0f), wave(12.5f, 1f), wave(17f, 2f))
    val climb = listOf(PL(listOf(2.5f to 19.5f, 9.5f to 7.5f, 13f to 13.5f, 15.5f to 10f, 21.5f to 19.5f), true), PL(listOf(9.5f to 7.5f, 9.5f to 3f)), PP(listOf(9.5f to 3f, 14f to 4.5f, 9.5f to 6f)))
    val stats = listOf(PR(4f, 12f, 3.6f, 8f, 1f, true), PR(10.2f, 6f, 3.6f, 14f, 1f, true), PR(16.4f, 9.5f, 3.6f, 10.5f, 1f, true))
    val music = listOf(PC(8f, 17.5f, 3f, true), PL(listOf(11f to 17.5f, 11f to 5f)), PL(listOf(11f to 5f, 19f to 7.5f, 19f to 10f)))
    val lock = listOf(PR(5f, 11f, 14f, 10f, 2.5f, true), PL(arc(12f, 11f, 4.5f, 180, 360)))
    val trophy = listOf(PL(listOf(7f to 4f, 17f to 4f, 16.5f to 10f, 12f to 13f, 7.5f to 10f), true), PL(listOf(7f to 6f, 4f to 6f, 4.5f to 9f, 7.5f to 10f)), PL(listOf(17f to 6f, 20f to 6f, 19.5f to 9f, 16.5f to 10f)), PL(listOf(12f to 13f, 12f to 17.5f)), PR(8f, 17.5f, 8f, 2.5f, 1f, true))
    val bag = listOf(PR(5f, 8f, 14f, 13f, 4f, false), PL(arc(12f, 8f, 3.6f, 180, 360)), PR(8.5f, 14.5f, 7f, 4f, 1.5f, false))
    val bell = listOf(PL(arc(12f, 11f, 6.5f, 180, 360) + listOf(18.5f to 16f, 20f to 17.5f, 4f to 17.5f, 5.5f to 16f), true), PL(arc(12f, 19.5f, 2f, 0, 180)))
    val pause = listOf(PR(6f, 5f, 4f, 14f, 1.2f, true), PR(14f, 5f, 4f, 14f, 1.2f, true))
    val play = listOf(PP(listOf(8f to 5f, 19f to 12f, 8f to 19f)))
}

class IconView(c: Context, var prims: List<Pr>, var col: Int, var pad: Float = 0f) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) { val s = Ui.dp(context, 26); setMeasuredDimension(resolveSize(s, w), resolveSize(s, h)) }
    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) * (1 - 2 * pad); val k = s / 24f; val ox = (width - s) / 2; val oy = (height - s) / 2
        p.color = col; p.strokeWidth = 2.1f * k; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        for (q in prims) when (q) {
            is PC -> { p.style = if (q.fill) Paint.Style.FILL else Paint.Style.STROKE; c.drawCircle(ox + q.x * k, oy + q.y * k, q.r * k, p) }
            is PL -> { p.style = Paint.Style.STROKE; val path = Path(); q.pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(ox + x * k, oy + y * k) else path.lineTo(ox + x * k, oy + y * k) }; if (q.closed) path.close(); c.drawPath(path, p) }
            is PP -> { p.style = Paint.Style.FILL; val path = Path(); q.pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(ox + x * k, oy + y * k) else path.lineTo(ox + x * k, oy + y * k) }; path.close(); c.drawPath(path, p) }
            is PR -> { p.style = if (q.fill) Paint.Style.FILL else Paint.Style.STROKE; c.drawRoundRect(RectF(ox + q.x * k, oy + q.y * k, ox + (q.x + q.w) * k, oy + (q.y + q.h) * k), q.rad * k, q.rad * k, p) }
        }
    }
}
