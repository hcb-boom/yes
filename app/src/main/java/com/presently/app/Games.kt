package com.presently.app
import android.app.Activity
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.*
import android.view.animation.OvershootInterpolator
import android.widget.*

/** Root layout that sees every touch on the screen (used so Snake can be steered from anywhere). */
class TouchRoot(c: Context) : LinearLayout(c) {
    var tap: ((MotionEvent) -> Unit)? = null
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { tap?.invoke(e); return super.dispatchTouchEvent(e) }
}

class SnakeView(c: Context, private val onOver: (Int) -> Unit) : View(c) {
    private val cols = 16; private val rows = 22
    private val body = java.util.ArrayDeque<Int>(); private var dir = 1; private var nd = 1; private var food = 0; private var alive = true
    var score = 0; private val h = Handler(Looper.getMainLooper()); private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dx = 0f; private var dy = 0f
    private val loop = object : Runnable { override fun run() { if (!isAttachedToWindow) return; step(); if (alive) h.postDelayed(this, maxOf(70L, 160L - score * 4L)) } }
    init { body.addFirst(11 * cols + 8); body.addLast(11 * cols + 7); body.addLast(11 * cols + 6); placeFood(); h.postDelayed(loop, 600) }
    override fun onMeasure(w: Int, hh: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, s * rows / cols) }
    private fun placeFood() { do { food = (0 until cols * rows).random() } while (food in body) }
    private fun step() {
        dir = nd; val hd = body.first; var x = hd % cols; var y = hd / cols
        when (dir) { 0 -> y--; 1 -> x++; 2 -> y++; else -> x-- }
        if (x < 0 || y < 0 || x >= cols || y >= rows || (y * cols + x) in body) { alive = false; invalidate(); onOver(score); return }
        val nh = y * cols + x; body.addFirst(nh)
        if (nh == food) { score++; placeFood() } else body.removeLast()
        invalidate()
    }
    /** Called for every touch anywhere on screen. */
    fun swipe(e: MotionEvent) {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { dx = e.x; dy = e.y }
            MotionEvent.ACTION_MOVE -> {
                val mx = e.x - dx; val my = e.y - dy
                if (Math.abs(mx) > Ui.dp(context, 22) || Math.abs(my) > Ui.dp(context, 22)) {
                    val d = if (Math.abs(mx) > Math.abs(my)) (if (mx > 0) 1 else 3) else (if (my > 0) 2 else 0)
                    if ((d + 2) % 4 != dir) nd = d; dx = e.x; dy = e.y
                }
            }
        }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean = true
    override fun onDraw(c: Canvas) {
        val s = width / cols.toFloat()
        p.style = Paint.Style.FILL; p.color = Ui.TRACK; c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 24f, 24f, p)
        p.color = Ui.GOLD; c.drawCircle((food % cols + 0.5f) * s, (food / cols + 0.5f) * s, s * 0.38f, p)
        var k = 0
        for (cell in body) { p.color = if (k == 0) Ui.ORANGE else Ui.P1; val x = (cell % cols) * s; val y = (cell / cols) * s
            c.drawRoundRect(x + 2, y + 2, x + s - 2, y + s - 2, s * 0.3f, s * 0.3f, p); k++ }
    }
}

class FlowView(c: Context, private val lvl: List<String>, private val onWin: () -> Unit) : View(c) {
    private val n = lvl.size; private val K = 8
    private val cols = intArrayOf(Color.parseColor("#FF4D4D"), Color.parseColor("#3D8BFF"), Color.parseColor("#2FC47A"), Color.parseColor("#FFC83D"), Color.parseColor("#B04DFF"), Color.parseColor("#FF8A1F"), Color.parseColor("#19C3E6"), Color.parseColor("#FF6FB5"))
    private val ends = HashMap<Int, IntArray>(); private val paths = Array(K) { ArrayList<Int>() }; private val owner = IntArray(n * n) { -1 }
    private var cur = -1; private var won = false; private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var onStatus: ((Int, Int, Int) -> Unit)? = null
    init { for (r in 0 until n) for (k in 0 until n) { val ch = lvl[r][k]; if (ch != '.') { val i = ch - 'A'; val a = ends.getOrPut(i) { intArrayOf(-1, -1) }; if (a[0] < 0) a[0] = r * n + k else a[1] = r * n + k } } }
    override fun onMeasure(w: Int, h: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, s) }
    private fun cell(x: Float, y: Float): Int { val s = width / n.toFloat(); val k = (x / s).toInt(); val r = (y / s).toInt(); return if (k in 0 until n && r in 0 until n) r * n + k else -1 }
    private fun endColor(cl: Int): Int { for ((k, a) in ends) if (a[0] == cl || a[1] == cl) return k; return -1 }
    private fun clear(k: Int) { for (x in paths[k]) owner[x] = -1; paths[k].clear() }
    private fun trunc(k: Int, keep: Int) { while (paths[k].size > keep) owner[paths[k].removeAt(paths[k].size - 1)] = -1 }
    private fun complete(k: Int): Boolean { val a = ends[k] ?: return false; val pa = paths[k]; return pa.size >= 2 && ((pa[0] == a[0] && pa.last() == a[1]) || (pa[0] == a[1] && pa.last() == a[0])) }
    private fun adj(a: Int, b: Int) = Math.abs(a / n - b / n) + Math.abs(a % n - b % n) == 1
    private fun check() { if (!won && ends.keys.all { complete(it) } && owner.all { it >= 0 }) { won = true; post { onWin() } } }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (won) return true
        val cl = cell(e.x, e.y)
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); if (cl < 0) return true
                val k = endColor(cl)
                if (k >= 0) { clear(k); paths[k].add(cl); owner[cl] = k; cur = k }
                else if (owner[cl] >= 0) { cur = owner[cl]; trunc(cur, paths[cur].indexOf(cl) + 1) } }
            MotionEvent.ACTION_MOVE -> if (cur >= 0 && cl >= 0) {
                val pa = paths[cur]; val last = pa.last()
                if (cl != last && adj(last, cl) && !complete(cur)) {
                    if (pa.size >= 2 && pa[pa.size - 2] == cl) trunc(cur, pa.size - 1)
                    else { val ek = endColor(cl)
                        if (ek >= 0 && ek != cur) return true
                        if (cl == pa[0]) return true
                        if (owner[cl] == cur) trunc(cur, pa.indexOf(cl) + 1)
                        else { val ow = owner[cl]; if (ow >= 0) trunc(ow, paths[ow].indexOf(cl)); pa.add(cl); owner[cl] = cur }
                    }
                } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { cur = -1 }
        }
        check(); onStatus?.invoke(ends.keys.count { complete(it) }, ends.size, owner.count { it >= 0 }); invalidate(); return true
    }
    override fun onDraw(c: Canvas) {
        val s = width / n.toFloat()
        p.style = Paint.Style.FILL; p.color = Ui.TRACK; c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 24f, 24f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Ui.MUTE; p.alpha = 80
        for (i in 1 until n) { c.drawLine(i * s, 0f, i * s, height.toFloat(), p); c.drawLine(0f, i * s, width.toFloat(), i * s, p) }
        p.alpha = 255; p.strokeWidth = s * 0.34f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        for (k in 0 until K) { val pa = paths[k]; if (pa.size < 2) continue; p.color = cols[k]
            val path = Path(); pa.forEachIndexed { j, x -> val px = (x % n + 0.5f) * s; val py = (x / n + 0.5f) * s; if (j == 0) path.moveTo(px, py) else path.lineTo(px, py) }; c.drawPath(path, p) }
        p.style = Paint.Style.FILL
        for ((k, a) in ends) for (x in a) { p.color = cols[k]; c.drawCircle((x % n + 0.5f) * s, (x / n + 0.5f) * s, s * 0.32f, p) }
    }
}

object Games {
    val flow = listOf(listOf(".....", "...BC", "..A.A", "....B", "....C"),
        listOf("CB...", ".A.CB", "..A..", ".....", "....."),
        listOf("C...A", ".....", ".AB..", ".....", "...CB"),
        listOf(".DC..", ".....", ".BA.C", ".D..B", "..A.."),
        listOf("..DB.", "DC.A.", "..A..", "....B", "....C"),
        listOf("....D", ".DA..", ".CB.A", ".B...", ".C..."),
        listOf("D.AB.", "C..D.", "..A..", ".....", "CB..."),
        listOf("....D", "B..A.", "CBA..", ".....", "CD..."),
        listOf("A.A.C", ".EB.D", "EB...", "DC...", "....."),
        listOf("...CE", ".A.D.", ".....", "BCA.E", "..B.D"),
        listOf("E...E", "C...D", "B.A..", ".AB..", "...CD"),
        listOf("....E", ".C.A.", ".D.BA", ".....", "ED.CB"),
        listOf("DC...", "..BC.", "..A..", "D.BA.", "E...E"),
        listOf("E....", "...DE", "...CB", ".CB..", ".DA.A"),
        listOf(".ED..", ".A.A.", "EBCD.", ".....", "...BC"),
        listOf("AD...", ".C.ED", "AB...", "...C.", "...BE"),
        listOf("F.F..", "EA...", ".DC..", "E.BCA", "D...B"),
        listOf("..FE.", ".D.DE", "FC.BA", "...A.", ".CB.."),
        listOf("FE.ED", "..BC.", "..A..", ".....", "FBACD"),
        listOf("ED...", "...FD", "EF..C", ".ACB.", "AB..."),
        listOf(".DE.F", ".....", ".CD..", "..BEF", "CBA.A"),
        listOf(".EF.F", "EB.A.", "DC.BA", ".....", ".DC.."),
        listOf("F.FB.", "E..A.", "DEA..", ".C...", ".D.CB"),
        listOf("D..DE", "CB.E.", ".C.F.", "...A.", "BA..F"),
        listOf("F...A", "..C..", "..B.C", "F.ABD", "E.ED."))
    private val diffNames = listOf("Easy", "Medium", "Hard")

    private lateinit var fx: FxView
    fun open(a: Activity, key: String, onClose: () -> Unit) {
        val d = Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen)
        val root = TouchRoot(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.BG); val q = Ui.dp(a, 18); setPadding(q, q * 2, q, q) }
        d.setContentView(root); fx = FxView(a); d.addContentView(fx, ViewGroup.LayoutParams(-1, -1)); d.setOnDismissListener { onClose() }
        launch(a, d, root, key); d.show()
    }
    private fun launch(a: Activity, d: Dialog, root: TouchRoot, key: String) {
        root.tap = null; root.tag = null; root.removeAllViews()
        val top = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(Ui.t(a, when (key) { "math" -> "➗ Math Sprint"; "snake" -> "🐍 Snake"; else -> "🧩 Flow" }, 22f, Ui.INK, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Ui.chip(a, "✕ Close", false) { d.dismiss() }); root.addView(top)
        when { key == "math" -> mathMenu(a, d, root); key == "snake" -> snake(a, d, root); key == "flow" -> flowMenu(a, d, root); key == "flowc" -> flowGame(a, d, root); else -> flowRandom(a, d, root, key.last() - '0') }
    }
    private fun result(a: Activity, d: Dialog, root: TouchRoot, key: String, score: Int, xp: Int, detail: String = "") {
        root.tap = null
        val best = Store.i(a, "hi_$key"); val isBest = score > best && score > 0; if (score > best) Store.setI(a, "hi_$key", score)
        Store.inc(a, "gplays"); Store.win(a, xp); Climb.event(a, key, score)
        root.removeAllViews()
        val title = Ui.t(a, if (isBest) "🏆 New best!" else "🏁 Game over", 30f, Ui.INK, true).apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(a, 30), 0, Ui.dp(a, 6)); scaleX = 0.4f; scaleY = 0.4f; alpha = 0f }
        title.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(450).setInterpolator(OvershootInterpolator(3f)).start()
        root.addView(title)
        if (detail.isNotEmpty()) root.addView(Ui.t(a, detail, 14f, Ui.MUTE).apply { gravity = Gravity.CENTER })
        val line = Ui.t(a, "Score $score · Best ${maxOf(best, score)} · +0 XP", 17f, Ui.ACC, true).apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8)) }
        root.addView(line)
        ValueAnimator.ofInt(0, xp).apply { duration = 800; addUpdateListener { line.text = "Score $score · Best ${maxOf(best, score)} · +${it.animatedValue} XP" } }.start()
        if (isBest) { Sfx.cheer(a); Haptics.cheer(a); root.post { fx.rain(70) } } else if (score > 0) Sfx.good(a)
        root.addView(Ui.btn(a, "▶ Play again") { launch(a, d, root, key) }); root.addView(Ui.btn(a, "Done") { d.dismiss() })
    }
    private fun mathMenu(a: Activity, d: Dialog, root: TouchRoot) {
        root.addView(Ui.t(a, "Choose a level. Harder levels count for more.", 15f, Ui.MUTE).apply { setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 8)) })
        listOf("🟢 Easy", "🟡 Medium", "🔴 Hard").forEachIndexed { i, s ->
            root.addView(Ui.btn(a, s) { root.removeAllViews(); root.addView(Ui.t(a, "➗ Math Sprint · ${diffNames[i]}", 18f, Ui.INK, true)); math(a, d, root, i) })
            root.addView(Ui.t(a, when (i) { 0 -> "Add and subtract small numbers. Score x0.7"; 1 -> "Add, subtract and multiply. Score x1"; else -> "Big numbers, times tables and division. Score x1.5" }, 12f, Ui.MUTE))
        }
    }
    private fun math(a: Activity, d: Dialog, root: TouchRoot, diff: Int) {
        var score = 0; var left = 45; var ans = 0; var streak = 0; var bestStreak = 0; var right = 0; var wrong = 0; var locked = false
        val h = Handler(Looper.getMainLooper()); val r = java.util.Random(); val dp = { v: Int -> Ui.dp(a, v) }
        val info = Ui.t(a, "", 16f, Ui.MUTE, true)
        val combo = Ui.t(a, " ", 20f, Ui.GOLD, true).apply { gravity = Gravity.CENTER }
        val q = Ui.t(a, "", 48f, Ui.INK, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(22), 0, dp(20)) }
        root.addView(info); root.addView(combo); root.addView(q)
        val opts = List(4) { Ui.btn(a, "") {} }
        val rest = opts.map { it.background }
        for (rw in 0..1) { val row = LinearLayout(a); for (k in 0..1) row.addView(opts[rw * 2 + k], Ui.w1(a)); root.addView(row) }
        var ol = listOf<Int>(); var next: () -> Unit = {}
        fun head() { info.text = "⏱ ${left}s   ·   Score $score"; info.setTextColor(if (left <= 5) Ui.CORAL else Ui.MUTE) }
        fun comboText() {
            combo.text = when { streak >= 10 -> "⚡ x$streak UNSTOPPABLE"; streak >= 5 -> "🔥 x$streak ON FIRE"; streak >= 2 -> "✨ x$streak streak"; else -> " " }
            combo.setTextColor(if (streak >= 10) Ui.CORAL else if (streak >= 5) Ui.ORANGE else Ui.GOLD)
            if (streak >= 2) { combo.scaleX = 0.6f; combo.scaleY = 0.6f; combo.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(3.5f)).start() }
        }
        fun praise(s: Int) = when { s >= 10 -> listOf("Unstoppable!", "Legend!", "Genius!"); s >= 5 -> listOf("Awesome!", "On fire!", "Brilliant!"); s >= 3 -> listOf("Great!", "Sharp!", "Nice streak!"); else -> listOf("Nice!", "Yes!", "Correct!", "Good!") }.random()
        fun answer(i: Int) {
            if (locked || !d.isShowing) return; locked = true
            val b = opts[i]; val (cx, cy) = fx.centerOf(b); val (qx, qy) = fx.centerOf(q)
            if (ol[i] == ans) {
                streak++; right++; bestStreak = maxOf(bestStreak, streak)
                val milestone = streak % 5 == 0; var gain = 1; var msg = praise(streak)
                if (milestone) { gain = 2; left += 3; msg = "COMBO x$streak! +3s" }
                score += gain
                b.background = Ui.chunk(a, Ui.OK)
                b.animate().cancel(); b.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).withEndAction { b.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(3f)).start() }.start()
                Sfx.pop(a, streak); if (milestone) { Sfx.cheer(a); Haptics.cheer(a) } else Haptics.tick(a)
                fx.burst(cx, cy, 12 + minOf(streak, 12) * 3, 0.8f + minOf(streak, 10) * 0.05f)
                fx.text("+$gain", cx, cy - dp(26), Ui.GOLD, 30f)
                fx.text(msg, qx, qy - dp(34), if (streak >= 5) Ui.ORANGE else Ui.OK, (22 + minOf(streak, 10)).toFloat())
                if (milestone) { fx.flash(Ui.GOLD); fx.burst(qx, qy, 44, 1.3f) }
                comboText(); head()
                h.postDelayed({ next() }, 230)
            } else {
                streak = 0; wrong++; score = maxOf(0, score - 1)
                b.background = Ui.chunk(a, Ui.CORAL)
                val ci = ol.indexOf(ans); if (ci >= 0 && ci != i) opts[ci].background = Ui.chunk(a, Ui.OK)
                ObjectAnimator.ofFloat(b, "translationX", 0f, -dp(14).toFloat(), dp(14).toFloat(), -dp(9).toFloat(), dp(9).toFloat(), -dp(4).toFloat(), 0f).setDuration(360).start()
                Sfx.miss(a); Haptics.miss(a); fx.flash(Ui.CORAL)
                comboText(); head()
                h.postDelayed({ next() }, 600)
            }
        }
        next = {
            if (d.isShowing) {
                var txt = ""
                when (diff) {
                    0 -> { val x = 2 + r.nextInt(11); val y = 2 + r.nextInt(11); if (r.nextBoolean()) { txt = "$x + $y"; ans = x + y } else { txt = "${maxOf(x, y)} − ${minOf(x, y)}"; ans = Math.abs(x - y) } }
                    1 -> { val x = 2 + r.nextInt(11); val y = 2 + r.nextInt(11); when (r.nextInt(3)) { 0 -> { txt = "$x + $y"; ans = x + y }; 1 -> { txt = "${x + y} − $y"; ans = x }; else -> { txt = "$x × $y"; ans = x * y } } }
                    else -> when (r.nextInt(4)) {
                        0 -> { val x = 12 + r.nextInt(49); val y = 12 + r.nextInt(49); txt = "$x + $y"; ans = x + y }
                        1 -> { val x = 30 + r.nextInt(60); val y = 11 + r.nextInt(x - 12); txt = "$x − $y"; ans = x - y }
                        2 -> { val x = 6 + r.nextInt(10); val y = 6 + r.nextInt(10); txt = "$x × $y"; ans = x * y }
                        else -> { val y = 3 + r.nextInt(10); val z = 3 + r.nextInt(12); txt = "${y * z} ÷ $y"; ans = z }
                    }
                }
                val spread = if (diff == 2) 15 else if (diff == 1) 10 else 6
                val set = linkedSetOf(ans); while (set.size < 4) set.add(ans + (-spread..spread).random())
                ol = set.shuffled(); q.text = txt
                q.alpha = 0f; q.scaleX = 0.8f; q.scaleY = 0.8f; q.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(OvershootInterpolator(2f)).start()
                opts.forEachIndexed { i, b -> b.text = ol[i].toString(); b.background = rest[i]; b.translationX = 0f; b.setOnClickListener { answer(i) } }
                locked = false
            }
        }
        next(); head()
        h.postDelayed(object : Runnable { override fun run() {
            if (!d.isShowing) return
            left--; head()
            if (left <= 0) { val eff = when (diff) { 0 -> score * 7 / 10; 1 -> score; else -> score * 3 / 2 }
                result(a, d, root, "math", eff, eff / 3 + 1, "${diffNames[diff]}: $right correct · best streak $bestStreak" + if (wrong == 0 && right > 0) " · perfect 🎯" else " · $wrong missed") } else h.postDelayed(this, 1000) } }, 1000)
    }
    private fun snake(a: Activity, d: Dialog, root: TouchRoot) {
        root.addView(Ui.t(a, "Swipe anywhere on the screen to steer. Eat the gold dots.", 14f, Ui.MUTE))
        val sv = SnakeView(a) { s -> result(a, d, root, "snake", s, s / 3 + 1) }
        root.tap = { e -> sv.swipe(e) }
        root.addView(sv, LinearLayout.LayoutParams(-1, -2))
    }
    private fun flowMenu(a: Activity, d: Dialog, root: TouchRoot) {
        root.addView(Ui.t(a, "Join matching dots with a line and fill every square.", 15f, Ui.MUTE).apply { setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 8)) })
        root.addView(Ui.btn(a, "🧩 Classic levels · ${minOf(Store.i(a, "flowlvl") + 1, flow.size)}/${flow.size}") { launch(a, d, root, "flowc") })
        root.addView(Ui.t(a, "25 hand-made 5×5 puzzles.", 12f, Ui.MUTE))
        root.addView(Ui.btn(a, "🎲 Random 5×5 · solved ${Store.i(a, "frs5")}") { launch(a, d, root, "flowr5") })
        root.addView(Ui.t(a, "A brand-new puzzle every time. Endless.", 12f, Ui.MUTE))
        root.addView(Ui.btn(a, "🎲 Random 6×6 · solved ${Store.i(a, "frs6")}") { launch(a, d, root, "flowr6") })
        root.addView(Ui.t(a, "Bigger grid, more dots. Harder.", 12f, Ui.MUTE))
    }
    private fun flowRandom(a: Activity, d: Dialog, root: TouchRoot, n: Int) {
        val token = Any(); root.tag = token
        root.addView(Ui.t(a, "Random ${n}×$n · join matching dots and fill every square", 14f, Ui.MUTE))
        val holder = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }; root.addView(holder)
        var show: (List<String>) -> Unit = {}
        fun fresh() {
            holder.tag = null; holder.removeAllViews()
            holder.addView(Ui.t(a, "🎲 Making a new puzzle…", 16f, Ui.ACC, true).apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(a, 60), 0, Ui.dp(a, 60)) })
            Thread { val lv = FlowGen.make(n); a.runOnUiThread { if (root.tag === token && d.isShowing) show(lv) } }.start()
        }
        show = { lv ->
            holder.tag = null; holder.removeAllViews()
            val st = Ui.t(a, "Connected 0 · Filled 0/${n * n}", 14f, Ui.ACC, true); holder.addView(st)
            val fv = FlowView(a, lv) {
                Store.inc(a, "frs$n"); Store.inc(a, "gplays"); val xp = if (n == 5) 2 else 3; Store.win(a, xp); Climb.event(a, "flow", 1)
                holder.removeAllViews(); val tk = Any(); holder.tag = tk
                val t = Ui.t(a, "🎉 Solved! +$xp XP", 28f, Ui.INK, true).apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(a, 40), 0, Ui.dp(a, 8)); scaleX = 0.5f; scaleY = 0.5f }
                t.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(OvershootInterpolator(3f)).start(); holder.addView(t)
                Sfx.cheer(a); Haptics.cheer(a); fx.rain(50)
                holder.addView(Ui.t(a, "Solved so far: ${Store.i(a, "frs$n")}", 14f, Ui.MUTE).apply { gravity = Gravity.CENTER })
                holder.addView(Ui.btn(a, "Next puzzle ▶") { fresh() })
                Handler(Looper.getMainLooper()).postDelayed({ if (d.isShowing && holder.tag === tk) fresh() }, 1600)
            }
            fv.onStatus = { c0, t0, f0 -> st.text = "Connected $c0/$t0 · Filled $f0/${n * n}" + if (c0 == t0 && f0 < n * n) " · fill every square too!" else "" }
            holder.addView(fv, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(a, 12) })
            val rr = LinearLayout(a)
            rr.addView(Ui.chip(a, "↺ Restart", false) { show(lv) }, Ui.w1(a)); rr.addView(Ui.chip(a, "🎲 New", false) { fresh() }, Ui.w1(a)); rr.addView(Ui.chip(a, "← Modes", false) { launch(a, d, root, "flow") }, Ui.w1(a))
            holder.addView(rr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(a, 8) })
        }
        fresh()
    }
    private fun flowGame(a: Activity, d: Dialog, root: TouchRoot) {
        val idx = minOf(Store.i(a, "flowlvl"), flow.size - 1)
        root.addView(Ui.t(a, "Level ${idx + 1}/${flow.size} · join matching dots and fill every square", 14f, Ui.MUTE))
        val st = Ui.t(a, "Connected 0 · Filled 0/25", 14f, Ui.ACC, true); root.addView(st)
        val fv = FlowView(a, flow[idx]) {
            Store.setI(a, "hi_flow", maxOf(Store.i(a, "hi_flow"), idx + 1)); val last = idx >= flow.size - 1
            Store.setI(a, "flowlvl", minOf(idx + 1, flow.size - 1)); Store.inc(a, "gplays"); val xp = 3 + idx / 8; Store.win(a, xp); Climb.event(a, "flow", 1)
            root.removeAllViews(); root.tag = "win$idx"; Sfx.cheer(a); Haptics.cheer(a); fx.rain(50)
            root.addView(Ui.t(a, "🎉 Level ${idx + 1} cleared!", 28f, Ui.INK, true).apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(a, 40), 0, Ui.dp(a, 8)) })
            root.addView(Ui.t(a, "+$xp XP" + (if (last) " · all ${flow.size} levels done!" else " · next level loading…"), 16f, Ui.ACC, true).apply { gravity = Gravity.CENTER })
            root.addView(Ui.btn(a, if (last) "↺ Replay last level" else "Next level ▶") { launch(a, d, root, "flowc") }); root.addView(Ui.btn(a, "Done") { d.dismiss() })
            if (!last) Handler(Looper.getMainLooper()).postDelayed({ if (d.isShowing && root.tag == "win$idx") launch(a, d, root, "flowc") }, 1400)
        }
        fv.onStatus = { c0, t0, f0 -> st.text = "Connected $c0/$t0 · Filled $f0/25" + if (c0 == t0 && f0 < 25) " · fill every square too!" else "" }
        root.addView(fv, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(a, 12) })
        val rr = LinearLayout(a); rr.addView(Ui.chip(a, "↺ Restart", false) { launch(a, d, root, "flowc") }, Ui.w1(a)); rr.addView(Ui.chip(a, "← Modes", false) { launch(a, d, root, "flow") }, Ui.w1(a)); root.addView(rr)
    }
}
