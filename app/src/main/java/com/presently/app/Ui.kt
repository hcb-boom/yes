package com.presently.app
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.app.Dialog
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.*

object Ui {
    private fun p(s: String) = Color.parseColor(s)
    class Pal(val a: String, val b: String, val acc: String, val accD: String, val bgL: String, val bgD: String, val cardD: String)
    // Palettes per tab: Focus = work blue + orange energy, Breathe = calm teal, Play = playful pink/orange, Stats = reward violet, Settings = neutral slate
    private val pals = listOf(
        Pal("#3D5AFE", "#1A237E", "#3D5AFE", "#8C9EFF", "#EEF1FF", "#0B1026", "#161C3B"),
        Pal("#1FA7A0", "#2E5C9E", "#168F89", "#6FE0D6", "#E8F8F6", "#09191D", "#112A2F"),
        Pal("#F0417F", "#FF8A3D", "#D92B6A", "#FF7AA8", "#FFF0F5", "#1D0E17", "#2B1520"),
        Pal("#2E8B57", "#1B4F72", "#23804F", "#6FDDA0", "#EAF6EF", "#0A1712", "#12261E"),
        Pal("#7C4DFF", "#4527A0", "#6A3DE8", "#B79BFF", "#F3EEFF", "#110B23", "#1D1537"),
        Pal("#4A6FA5", "#2F4468", "#3F6199", "#9DB8E6", "#EEF2F8", "#0D121A", "#17202C"))
    val AMBER = p("#FFB020"); val CORAL = p("#FF5A4E"); val GOLD = p("#FFC83D"); val ORANGE = p("#FF8A1F")
    val OK = p("#2FC47A"); val LIGHT_MINT = p("#E8ECFF")
    var dark = false
    var P1 = 0; var P2 = 0; var ACC = 0; var BG = 0; var CARD = 0; var CARD_SOLID = 0; var INK = 0; var MUTE = 0; var TRACK = 0
    val GREEN: Int get() = ACC
    val BTN: Int get() = P1
    val DARK_GREEN: Int get() = P2

    fun init(c: Context) {
        val sys = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        dark = when (Store.themeMode(c)) { 1 -> false; 2 -> true; else -> sys }
        apply(0)
    }
    fun apply(tab: Int) {
        val q = pals[tab]; P1 = p(q.a); P2 = p(q.b); ACC = p(if (dark) q.accD else q.acc)
        BG = p(if (dark) q.bgD else q.bgL); CARD = p(if (dark) q.cardD else "#FFFFFF"); CARD_SOLID = CARD
        INK = p(if (dark) "#EEF0FB" else "#1B1F33"); MUTE = p(if (dark) "#9BA3C4" else "#667088")
        TRACK = p(if (dark) "#26FFFFFF" else "#14000000")
    }
    fun applyGlass(tab: Int) {
        ACC = p(pals[tab].accD); CARD = Color.argb(0xB8, 14, 18, 34); CARD_SOLID = p("#161B33")
        INK = p("#F4F6FF"); MUTE = p("#C9CEEA"); TRACK = p("#33FFFFFF")
    }
    fun goodColor(f: Float) = if (f >= 1f) GOLD else if (f >= 0.34f) P1 else AMBER
    fun riskColor(f: Float) = if (f < 0.5f) OK else if (f < 0.85f) AMBER else CORAL

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()
    fun shape(c: Context, color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(c, r).toFloat() }
    fun grad(c: Context, a: Int, b: Int, r: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(a, b)).apply { cornerRadius = dp(c, r).toFloat() }
    fun mix(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) * (1 - t) + Color.red(b) * t).toInt(), (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(), (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt())
    /** Chunky "pressable" button: soft top gradient plus a darker bottom edge (the style used by Duolingo-like apps). */
    fun chunk(c: Context, color: Int, r: Int = 16, edge: Int = 4): Drawable {
        val top = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(mix(color, Color.WHITE, 0.16f), color)).apply { cornerRadius = dp(c, r).toFloat() }
        return LayerDrawable(arrayOf(shape(c, mix(color, Color.BLACK, 0.30f), r), top)).apply { setLayerInset(1, 0, 0, 0, dp(c, edge)) }
    }
    /** Press feedback: quick squash on touch-down, springy overshoot on release. Does not consume the touch, so clicks still work. */
    fun press(v: View, depth: Float = 0.96f, dy: Int = 0): View {
        val d = dp(v.context, dy).toFloat()
        v.setOnTouchListener { x, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(depth).scaleY(depth).translationY(d).setDuration(70).setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(260).setInterpolator(OvershootInterpolator(2.6f)).start()
            }
            false
        }
        return v
    }
    /** Dialog entrance: fade and scale up a little. */
    fun pop(d: Dialog) {
        val v = d.window?.decorView ?: return
        v.alpha = 0f; v.scaleX = 0.9f; v.scaleY = 0.9f
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(230).setInterpolator(OvershootInterpolator(1.4f)).start()
    }
    /** Friction gate: a "Yes" button that jumps between preset spots. Each tap shows "No, I need to focus"; [need] taps get you through. */
    fun yesGate(a: Activity, title: String, need: Int = 5, onPass: () -> Unit) {
        val spots = listOf(0.08f to 0.06f, 0.92f to 0.20f, 0.50f to 0.48f, 0.08f to 0.82f, 0.92f to 0.90f, 0.55f to 0.04f)
        val f = form(a, title); var n = 0; var at = -1; val ref = arrayOfNulls<AlertDialog>(1)
        val cnt = t(a, "Yes 0/$need", 14f, MUTE, true); f.addView(cnt)
        val field = FrameLayout(a)
        val yes = btn(a, "Yes") {}.apply { setOnTouchListener(null) }
        field.addView(yes, FrameLayout.LayoutParams(dp(a, 100), dp(a, 54)))
        val big = t(a, "No, I need to focus", 38f, CORAL, true).apply { gravity = Gravity.CENTER; alpha = 0f }
        field.addView(big, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        f.addView(field, LinearLayout.LayoutParams(-1, dp(a, 260)))
        f.addView(btn(a, "No, keep it on") { ref[0]?.dismiss() })
        fun place(animate: Boolean) {
            var k: Int; do { k = spots.indices.random() } while (k == at); at = k
            val x = spots[k].first * (field.width - yes.width); val y = spots[k].second * (field.height - yes.height)
            if (animate) yes.animate().translationX(x).translationY(y).setDuration(160).start() else { yes.translationX = x; yes.translationY = y }
        }
        var gen = 0
        /** Drives the big "No, I need to focus" text from the real clock, so it still shows when the phone has animations switched off. */
        fun flashNo() {
            val my = ++gen; val t0 = android.os.SystemClock.uptimeMillis()
            val r = object : Runnable { override fun run() {
                if (my != gen || !big.isAttachedToWindow) return
                val k = ((android.os.SystemClock.uptimeMillis() - t0) / 1250f).coerceAtMost(1f)
                val g = if (k < 0.16f) OvershootInterpolator(2f).getInterpolation(k / 0.16f) else 1f
                val sc = 0.6f + 0.52f * g; big.scaleX = sc; big.scaleY = sc
                big.alpha = if (k < 0.3f) 1f else (1f - (k - 0.3f) / 0.7f).coerceIn(0f, 1f)
                if (k < 1f) big.postOnAnimation(this) else big.alpha = 0f
            } }
            big.postOnAnimation(r)
        }
        yes.setOnClickListener {
            n++; cnt.text = "Yes $n/$need"; Haptics.tick(a)
            if (n >= need) { ref[0]?.dismiss(); Sfx.good(a); onPass() }
            else {
                flashNo()
                Sfx.miss(a); place(true)
            }
        }
        ref[0] = dialog(a, f); field.post { place(false) }
    }
    fun w1(c: Context) = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(c, 5), dp(c, 5), dp(c, 5), dp(c, 5)) }

    fun box(c: Context, bg: Drawable = shape(c, CARD, 22)) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL; background = bg; elevation = dp(c, 3).toFloat()
        setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(c, 18)) }
    }
    fun t(c: Context, s: String, size: Float = 15f, color: Int = INK, bold: Boolean = false) = TextView(c).apply {
        text = s; textSize = size; setTextColor(color); setPadding(0, dp(c, 3), 0, dp(c, 3))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    fun btn(c: Context, s: String, f: () -> Unit) = Button(c).apply {
        text = s; isAllCaps = false; textSize = 15f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE)
        background = chunk(c, P1, 16); stateListAnimator = null; minHeight = 0; minimumHeight = dp(c, 52); setPadding(dp(c, 16), 0, dp(c, 16), dp(c, 4))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(c, 8), 0, dp(c, 8)) }
        press(this, 0.97f, 2)
        setOnClickListener { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); f() }
    }
    fun chip(c: Context, s: String, sel: Boolean, f: () -> Unit) = TextView(c).apply {
        text = s; textSize = 13f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (sel) Color.WHITE else INK); background = if (sel) grad(c, P1, P2, 20) else shape(c, TRACK, 20)
        setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10)); press(this, 0.93f); setOnClickListener { f() }
    }
    fun sw(c: Context, checked: Boolean, f: (Boolean) -> Unit) = Switch(c).apply {
        isChecked = checked
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(st, intArrayOf(P1, MUTE))
        trackTintList = ColorStateList(st, intArrayOf((P1 and 0x00FFFFFF) or 0x66000000, TRACK))
        setOnCheckedChangeListener { _, on -> f(on) }
    }

    fun form(a: Activity, title: String) = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(a, 22), dp(a, 22), dp(a, 22), dp(a, 14)); addView(t(a, title, 20f, INK, true)) }
    fun dialog(a: Activity, v: View): AlertDialog { val d = AlertDialog.Builder(a).setView(v).create(); d.window?.setBackgroundDrawable(shape(a, CARD_SOLID, 24)); d.show(); pop(d); return d }
    fun info(a: Activity, title: String, text: String) {
        val f = form(a, title); f.addView(t(a, text, 14f, MUTE)); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(btn(a, "Close") { ref[0]?.dismiss() }); ref[0] = dialog(a, f)
    }

    fun celebrate(a: Activity, emoji: String, title: String, body: String) {
        if (a.isFinishing || !Store.bool(a, "celeb")) return
        Sfx.good(a)
        val l = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(a, 28), dp(a, 28), dp(a, 28), dp(a, 20)) }
        val e = t(a, emoji, 72f).apply { gravity = Gravity.CENTER; scaleX = 0f; scaleY = 0f }
        l.addView(e)
        l.addView(t(a, title, 22f, ACC, true).apply { gravity = Gravity.CENTER })
        l.addView(t(a, body, 15f, INK).apply { gravity = Gravity.CENTER; setPadding(0, dp(a, 10), 0, dp(a, 16)) })
        val fx = FxView(a); val wrap = FrameLayout(a).apply { addView(l); addView(fx, FrameLayout.LayoutParams(-1, -1)) }
        val d = AlertDialog.Builder(a).setView(wrap).create()
        l.addView(btn(a, "Claim ✨") { d.dismiss() })
        d.window?.setBackgroundDrawable(shape(a, CARD_SOLID, 28))
        d.show(); pop(d)
        e.animate().scaleX(1f).scaleY(1f).setDuration(700).setInterpolator(OvershootInterpolator(3f)).start()
        l.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        wrap.postDelayed({ val (cx, cy) = fx.centerOf(e); fx.burst(cx, cy, 34, 1.1f); fx.rain(36) }, 250)
    }
}
