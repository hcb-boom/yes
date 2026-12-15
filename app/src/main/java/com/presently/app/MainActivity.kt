package com.presently.app
import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.Dialog
import android.app.TimePickerDialog
import android.text.InputFilter
import android.text.TextUtils
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity() {
    class App(val pkg: String, val label: String, val icon: Drawable)
    class Ex(val emoji: String, val name: String, val desc: String, val ph: List<BreathView.Ph>)

    private val h = Handler(Looper.getMainLooper())
    private lateinit var body: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var scroll: SwipeScroll; private var animDir = 0; private var promptOpen = false
    private lateinit var col: LinearLayout
    private lateinit var fab: IconView; private lateinit var fab2: IconView; private var calmOn = false
    private var tab = 0; private var exIdx = 0; private var exMin = 1; private var glass = false; private var statSub = 0; private var viewM = -1
    private var orb: FocusOrb? = null; private var bv: BreathView? = null
    private val crimsonA = Color.parseColor("#E53935"); private val crimsonB = Color.parseColor("#6A1B9A")

    private val apps: List<App> by lazy {
        val pm = packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
            .filter { it.pkg != packageName }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    }
    private val exs = listOf(
        Ex("🌙", "Calm down", "4-7-8 breathing. A long exhale slows your heart rate.", listOf(BreathView.Ph("Breathe in", 4f, 1f), BreathView.Ph("Hold", 7f, 1f), BreathView.Ph("Breathe out", 8f, 0.55f))),
        Ex("🎯", "Focus", "Box breathing 4-4-4-4. Steady and sharp.", listOf(BreathView.Ph("Breathe in", 4f, 1f), BreathView.Ph("Hold", 4f, 1f), BreathView.Ph("Breathe out", 4f, 0.55f), BreathView.Ph("Hold", 4f, 0.55f))),
        Ex("⚖️", "Balance", "Coherent 5-5 breathing. Evens out stress.", listOf(BreathView.Ph("Breathe in", 5f, 1f), BreathView.Ph("Breathe out", 5f, 0.55f))))

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Ui.init(this)
        val frame = FrameLayout(this); val d = Ui.dp(this, 16)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(d, d, d, Ui.dp(this@MainActivity, 90)) }
        scroll = SwipeScroll(this).apply { addView(body, FrameLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels, Ui.dp(this@MainActivity, 640)), -2, Gravity.CENTER_HORIZONTAL)); isVerticalScrollBarEnabled = false }
        col.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        tabs = LinearLayout(this).apply { elevation = 12f }
        col.addView(tabs, LinearLayout.LayoutParams(-1, -2)); frame.addView(col, FrameLayout.LayoutParams(-1, -1))
        fab = IconView(this, Icons.music, Color.WHITE, 0.27f).apply { elevation = 16f; setOnClickListener { musicSheet() } }
        frame.addView(fab, FrameLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, Ui.dp(this@MainActivity, 18), Ui.dp(this@MainActivity, 88)) })
        fab2 = IconView(this, Icons.pause, Color.WHITE, 0.28f).apply { elevation = 16f; setOnClickListener { Music.togglePause(); updateMusicBtn() } }
        frame.addView(fab2, FrameLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, Ui.dp(this@MainActivity, 24), Ui.dp(this@MainActivity, 154)) })
        setContentView(frame)
        scroll.onSwipe = { dir -> go(tab + dir, dir) }
        scroll.allow = { tab in 0..3 && !Store.focusOn(this) && bv?.running != true }
        Ui.press(fab, 0.88f); Ui.press(fab2, 0.88f)
    }
    private fun go(i: Int, dir: Int) { if (i !in 0..5) return; if (i != tab) animDir = dir; tab = i; build(); scroll.scrollTo(0, 0) }
    /** Tab change animation: content slides in from the swipe direction, cards rise in one after another. */
    private fun enter(dir: Int) {
        body.translationX = dir * dp(34).toFloat(); body.alpha = 0f
        body.animate().translationX(0f).alpha(1f).setDuration(230).setInterpolator(DecelerateInterpolator()).start()
        for (i in 0 until minOf(body.childCount, 7)) { val v = body.getChildAt(i); v.translationY = dp(24).toFloat(); v.alpha = 0f
            v.animate().translationY(0f).alpha(1f).setStartDelay(45L * i).setDuration(320).setInterpolator(DecelerateInterpolator(1.6f)).start() }
    }
    override fun onResume() { super.onResume(); if (a11yOn()) Notif.show(this); settle() }
    override fun onPause() { super.onPause(); bv?.stop(); h.removeCallbacksAndMessages(null); Haptics.stop(this); calmOn = false }

    private fun settle() {
        val m = Store.settleFocus(this); build()
        reward(if (m > 0) "Focus complete: $m min!\n+${Store.focusXp(m)} XP\n\n" else ""); freeSummary(); streakPrompt()
    }
    private fun reward(prefix: String, emoji: String = "🎉") {
        val n = Ach.check(this); Climb.sync(this); val news = Climb.pop(this)
        if (prefix.isEmpty() && n.isEmpty() && news.isEmpty()) return
        val s = StringBuilder(prefix); n.forEach { s.append("${it.emoji} ${it.title}\n") }; news.forEach { s.append(it + "\n") }; s.append("\n“" + Quotes.random() + "”")
        val summit = news.any { it.contains("SUMMIT") || it.contains("RANGE") }
        Ui.celebrate(this, if (summit) "🏔️" else if (n.isNotEmpty()) n[0].emoji else emoji,
            if (summit) "Summit reached!" else if (n.isNotEmpty()) "Achievement unlocked!" else if (news.isNotEmpty()) "Climb update!" else "Nice work!", s.toString()); build()
    }
    private fun a11yOn() = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains(packageName)
    private fun usageOn(): Boolean { val ops = getSystemService(APP_OPS_SERVICE) as AppOpsManager; return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED }
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { refresh(); build() }
    private fun refresh() { if (a11yOn()) Notif.show(this) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun dp(v: Int) = Ui.dp(this, v)

    private fun build() {
        if (Store.focusOn(this)) tab = 0
        h.removeCallbacksAndMessages(null); bv?.stop(); bv = null; orb = null
        Ui.apply(tab)
        val bgd = if (tab == 0) Bg.drawable(this) else null; glass = bgd != null
        if (glass) Ui.applyGlass(0)
        window.statusBarColor = Ui.P2
        if (bgd != null) col.background = bgd else col.setBackgroundColor(Ui.BG)
        tabs.setBackgroundColor(Ui.CARD_SOLID)
        body.removeAllViews(); tabs.removeAllViews()
        val tabIcons = listOf(Icons.focus, Icons.breathe, null, Icons.climb, Icons.stats, null)
        listOf("🏠" to "Focus", "🌬️" to "Breathe", "🎮" to "Play", "⛰️" to "Climb", "📊" to "Stats", "⚙️" to "Settings").forEachIndexed { i, (e, s) ->
            val on = i == tab; val ic = tabIcons[i]
            val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(7))
                if (on) background = Ui.shape(this@MainActivity, Color.argb(34, Color.red(Ui.ACC), Color.green(Ui.ACC), Color.blue(Ui.ACC)), 16) }
            if (ic != null) v.addView(IconView(this, ic, if (on) Ui.ACC else Ui.MUTE), LinearLayout.LayoutParams(dp(28), dp(28)))
            else v.addView(Ui.t(this, e, 20f).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, 0) }, LinearLayout.LayoutParams(-2, dp(28)))
            v.addView(Ui.t(this, s, 11f, if (on) Ui.ACC else Ui.MUTE, on).apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) })
            Ui.press(v, 0.9f)
            if (on && animDir != 0) { v.scaleX = 0.75f; v.scaleY = 0.75f; v.animate().scaleX(1f).scaleY(1f).setDuration(340).setInterpolator(OvershootInterpolator(3.5f)).start() }
            v.setOnClickListener { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); go(i, if (i > tab) 1 else if (i < tab) -1 else 0) }
            tabs.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }
        fab.visibility = if (tab == 0) View.VISIBLE else View.GONE
        fab.background = Ui.grad(this, Ui.P1, Ui.P2, 29)
        tabs.visibility = if (tab == 0 && Store.focusOn(this)) View.GONE else View.VISIBLE; updateMusicBtn()
        if ((tab == 0 && !Store.focusOn(this)) || tab == 4) header()
        when (tab) { 0 -> home(); 1 -> breathe(); 2 -> play(); 3 -> climbTab(); 4 -> stats(); else -> settings() }
        if (animDir != 0) { enter(animDir); animDir = 0 }
    }

    private var quoteTv: TextView? = null; private var fq: TextView? = null
    private fun quoteLoop() { h.postDelayed({ quoteTv?.text = "“" + Quotes.current(this) + "”"; quoteLoop() }, 30_000L) }
    /** Compact progress box. Shown on the Focus and Stats pages only; the logo and name appear on Focus only. */
    private fun header() {
        val lvl = Store.level(this); val home = tab == 0
        val c = Ui.box(this, Ui.grad(this, Ui.P1, Ui.P2, 22)); c.setPadding(dp(14), dp(10), dp(14), dp(10))
        val tr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        if (home) {
            tr.addView(ImageView(this).apply { setImageResource(resources.getIdentifier("logo", "drawable", packageName)) }, LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(8) })
            tr.addView(Ui.t(this, "Presently", 20f, Color.WHITE, true).apply { setPadding(0, 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        } else tr.addView(Ui.t(this, "Your progress", 18f, Color.WHITE, true).apply { setPadding(0, 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        tr.addView(Ui.t(this, "🔥 ${Store.streakNow(this)} day streak", 13f, Color.parseColor("#3A2300"), true).apply { setPadding(dp(10), dp(4), dp(10), dp(4)); background = Ui.grad(this@MainActivity, Ui.GOLD, Ui.ORANGE, 14) })
        c.addView(tr)
        val cm = Climb.current(this)
        c.addView(Ui.t(this, "Level $lvl  ·  ${Climb.emoji[cm]} ${Climb.names[cm]} ${Climb.local(this, cm)}/${Climb.targets[cm]} m", 12f, Ui.GOLD, true).apply { setPadding(0, dp(4), 0, 0) })
        c.addView(XpBar(this, Store.i(this, "xp")), LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(2) })
        val q = Ui.t(this, "“" + Quotes.current(this) + "”", 12f, Ui.LIGHT_MINT).apply { setPadding(0, 0, 0, 0) }; quoteTv = q; c.addView(q); body.addView(c)
        if (Store.brute(this)) quoteLoop()
    }

    // ---------------- FOCUS TAB ----------------
    private fun permissionsCard() {
        val needN = Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (a11yOn() && usageOn() && !needN) return
        val s = Ui.box(this); s.addView(Ui.t(this, "Quick setup", 18f, Ui.INK, true))
        if (!a11yOn()) s.addView(Ui.btn(this, "1. Enable blocker (Accessibility)") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        if (!usageOn()) s.addView(Ui.btn(this, "2. Allow usage access (daily limits)") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) })
        if (needN) s.addView(Ui.btn(this, "3. Allow notifications (pause + reminders)") { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) })
        body.addView(s)
    }
    private fun updateMusicBtn() {
        fab2.visibility = if (tab == 0 && Music.playing()) View.VISIBLE else View.GONE
        fab2.prims = if (Music.paused) Icons.play else Icons.pause
        fab2.background = if (Music.paused) Ui.grad(this, Ui.ORANGE, Ui.AMBER, 23) else Ui.grad(this, Ui.P1, Ui.P2, 23); fab2.invalidate()
    }
    private fun orbSize(d: Int) = minOf(dp(d), (resources.displayMetrics.widthPixels * 0.72f).toInt())
    private fun iconTitle(p: List<Pr>, t: String, size: Float = 17f): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(IconView(this@MainActivity, p, Ui.ACC), LinearLayout.LayoutParams(dp(24), dp(24)).apply { rightMargin = dp(8) }); addView(Ui.t(this@MainActivity, t, size, Ui.INK, true))
    }
    private fun labelOf(pkg: String) = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
    private fun drawerCard(title: String, desc: String, free: Boolean) {
        val dc = Ui.box(this); dc.addView(Ui.t(this, title, 17f, Ui.INK, true)); dc.addView(Ui.t(this, desc, 13f, Ui.MUTE)); dc.addView(Ui.t(this, "︿", 20f, Ui.ACC, true).apply { gravity = Gravity.CENTER })
        var y0 = 0f
        dc.setOnTouchListener { _, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { y0 = e.rawY; true }
            MotionEvent.ACTION_UP -> { if (y0 - e.rawY > dp(40) || Math.abs(y0 - e.rawY) < dp(10)) openApps(free); true }
            else -> true } }
        body.addView(dc)
    }
    private fun pauseDialog() {
        val f = Ui.form(this, "🕒 Pause Presently"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "Blocking switches off for the time you choose, then comes back by itself.", 13f, Ui.MUTE))
        fun go(m: Int) { ref[0]?.dismiss(); val a = Notif.PAUSE_LONG
            if (Store.needAuth(this, a)) startActivity(Intent(this, AuthActivity::class.java).putExtra("act", a).putExtra("mins", m)) else Actions.pauseFor(this, m); build() }
        for (m in intArrayOf(5, 15, 30, 60, 120, 240)) f.addView(optBtn(if (m < 60) "$m minutes" else "${m / 60} hour" + (if (m > 60) "s" else "")) { go(m) })
        f.addView(optBtn("✏️ Custom…") { ref[0]?.dismiss(); numDialog("Pause for how many minutes?", 1, 1440, 30) { go(it) } })
        f.addView(Ui.btn(this, "Cancel") { ref[0]?.dismiss() }); ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    /** After a focus or Brute session: how much time the "kept free" apps have left today. */
    private fun freeSummary() {
        val pend = Store.pendFree(this); if (pend.isEmpty()) return; Store.clearPend(this)
        val f = Ui.form(this, "✅ Free apps this session"); val ref = arrayOfNulls<AlertDialog>(1); var n = 0
        for (pkg in pend) {
            val lim = Store.limit(this, pkg); if (pkg !in Store.blocked(this) || lim == 0) continue
            val left = lim * 60_000L - Usage.usedMs(this, pkg); val name = labelOf(pkg); n++
            if (left > 0) f.addView(Ui.t(this, "⏳ $name: ${left / 60000 + 1} min left today", 14f, Ui.INK))
            else { f.addView(Ui.t(this, "⛔ $name has run out of time. It won’t be available in your next focus session. To keep it available, remove its timer.", 14f, Ui.AMBER, true))
                f.addView(Ui.btn(this, "Remove timer for $name") { Store.setBlocked(this, Store.blocked(this) - pkg); Store.setLimit(this, pkg, 0); build(); toast("$name is free now") }) }
        }
        if (n == 0) return
        f.addView(Ui.btn(this, "Close") { ref[0]?.dismiss() }); ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    private fun calmBox() {
        val c = Ui.box(this); c.addView(Ui.t(this, "Calming vibration", 17f, Ui.INK, true))
        c.addView(Ui.t(this, "A steady, strong vibration to hold in your hand or against your chest. It runs at maximum strength until you pause it.", 12f, Ui.MUTE))
        val bref = arrayOfNulls<Button>(1)
        bref[0] = Ui.btn(this, if (calmOn) "⏸ Pause calming vibration" else "▶ Start calming vibration") {
            if (calmOn) { Haptics.stop(this); calmOn = false } else if (!Store.bool(this, "vibe")) { toast("Vibration is turned off in Settings"); return@btn } else { Haptics.calm(this); calmOn = true }
            bref[0]?.text = if (calmOn) "⏸ Pause calming vibration" else "▶ Start calming vibration" }
        c.addView(bref[0]); body.addView(c)
    }
    private fun badgeCell(i: Int, got: Boolean): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(2), dp(8), dp(2), dp(8)); alpha = if (got) 1f else 0.4f
        addView(ImageView(this@MainActivity).apply { setImageResource(resources.getIdentifier("badge_%02d".format(i), "drawable", packageName)); if (!got) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }) }, LinearLayout.LayoutParams(dp(54), dp(54)))
        addView(Ui.t(this@MainActivity, if (got) Climb.names[i] else "???", 10f, Ui.INK).apply { gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0); maxLines = 2 })
        setOnClickListener { Ui.info(this@MainActivity, if (got) "${Climb.emoji[i]} ${Climb.names[i]}" else "Not climbed yet", if (got) Climb.mountainColl(i).desc else "Reach the summit to collect this mountain.") }
    }

    private fun updateOrb(o: FocusOrb) {
        val left = Store.focusLeftMs(this); val total = Store.i(this, "fdur") * 60000f; val now = System.currentTimeMillis()
        o.title = "%d:%02d".format(left / 60000, left / 1000 % 60); o.prog = if (total > 0) 1 - left / total else 0f
        o.sub = if (Store.stalled(this)) "paused · blocker off" else if (Store.onBreak(this)) { val b = maxOf(0L, Store.pausedUntil(this) - now) / 1000; "☕ break %d:%02d".format(b / 60, b % 60) } else "focusing"
    }
    private fun focusTick() {
        h.postDelayed(object : Runnable { override fun run() {
            if (tab != 0) return
            if (!Store.focusOn(this@MainActivity)) { settle(); return }
            orb?.let { updateOrb(it) }; fq?.let { val n = "“" + Quotes.current(this@MainActivity) + "”"; if (it.text.toString() != n) it.text = n }; h.postDelayed(this, 1000) } }, 1000)
    }
    private fun focusDialog() {
        val f = Ui.form(this, "⏱ Focus session"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "${Store.focusLeftMs(this) / 60000 + 1} min left. Stay with it!", 14f, Ui.MUTE))
        if (Store.onBreak(this) && !Store.stalled(this)) f.addView(Ui.btn(this, "▶ End break and resume") { ref[0]?.dismiss(); Actions.run(this, Notif.RESUME); build() })
        else if (!Store.breakUsed(this)) f.addView(Ui.btn(this, "☕ Take a 2 min break (once per session)") { ref[0]?.dismiss(); if (Store.pausesLeft(this) == 0) toast("No emergency pauses left today") else doAction(Notif.PAUSE) })
        else f.addView(Ui.t(this, "☕ This session’s break is already used.", 13f, Ui.MUTE))
        f.addView(Ui.t(this, "⚠️ If you stop now, this session will NOT be counted. No XP and no progress.", 13f, Ui.AMBER, true).apply { setPadding(0, dp(10), 0, dp(4)) })
        f.addView(Ui.btn(this, "⏹ Stop focus (not counted)") { ref[0]?.dismiss(); Store.stopFocus(this); Store.setPausedUntil(this, 0L); Sfx.bad(this); refresh(); build(); freeSummary() }.apply { background = Ui.chunk(this@MainActivity, Ui.CORAL) })
        f.addView(Ui.btn(this, "Keep going") { ref[0]?.dismiss() })
        ref[0] = Ui.dialog(this, f)
    }

    private fun home() {
        val brute = Store.brute(this); val sel = Store.bool(this, "brutesel", false)
        val focusOn = Store.focusOn(this); val dur = Store.num(this, "dur", 25)
        val o = FocusOrb(this); orb = o; o.glass = glass; o.keepScreenOn = focusOn
        when {
            brute -> { o.title = "LOCKED"; o.sub = "tap to exit"; o.cA = crimsonA; o.cB = crimsonB; o.ring = Ui.GOLD }
            focusOn -> { o.cA = Ui.P1; o.cB = Ui.P2; o.ring = Ui.ORANGE; updateOrb(o) }
            sel -> { o.title = "BRUTE"; o.sub = "tap to lock in"; o.cA = crimsonA; o.cB = crimsonB }
            else -> { o.title = "START"; o.sub = "$dur min focus"; o.cA = Ui.P1; o.cB = Ui.P2 }
        }
        Ui.press(o, 0.95f)
        o.setOnClickListener {
            when {
                brute -> startActivity(Intent(this, AuthActivity::class.java).putExtra("act", Notif.BRUTE_EXIT))
                focusOn -> focusDialog()
                Store.blocked(this).isEmpty() -> { toast("Pick apps to block first"); openApps() }
                !a11yOn() -> toast("Turn on the blocker first (Quick setup, Accessibility)")
                !Store.enabled(this) -> toast("Switch “Blocker enabled” on first. Focus needs blocking.")
                sel -> bruteDialog()
                else -> { if (Music.previewing) Music.stop(); Store.setPausedUntil(this, 0L); Store.startFocus(this, dur); Sfx.good(this); refresh(); build() }
            }
        }
        if (focusOn) {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(70), 0, 0) }
            box.addView(Ui.t(this, "Focus session", 22f, Ui.INK, true).apply { gravity = Gravity.CENTER })
            Store.focusTag(this).let { if (it.isNotEmpty()) box.addView(Ui.t(this, "🎯 $it", 13f, Ui.MUTE).apply { gravity = Gravity.CENTER; alpha = 0.85f }) }
            box.addView(o, LinearLayout.LayoutParams(orbSize(300), orbSize(300)).apply { topMargin = dp(10) })
            box.addView(Ui.t(this, if (Store.breakUsed(this)) "Tap the timer to stop (this session’s break is used)" else "Tap the timer for your 2 min break, or to stop", 13f, Ui.MUTE).apply { gravity = Gravity.CENTER })
            fq = Ui.t(this, "“" + Quotes.current(this) + "”", 14f, Ui.INK).apply { gravity = Gravity.CENTER; setPadding(dp(18), dp(22), dp(18), 0); alpha = 0.9f }; box.addView(fq)
            body.addView(box); focusTick(); return
        }
        permissionsCard()
        val hero = Ui.box(this); hero.gravity = Gravity.CENTER_HORIZONTAL
        hero.addView(o, LinearLayout.LayoutParams(orbSize(270), orbSize(270)))
        if (!brute && !sel) {
            val row = LinearLayout(this)
            for (m in intArrayOf(15, 25, 45, 60)) row.addView(Ui.chip(this, "$m", dur == m) { Store.setNum(this, "dur", m); build() }, Ui.w1(this))
            row.addView(Ui.chip(this, "✏️", dur !in intArrayOf(15, 25, 45, 60)) { numDialog("Focus length (minutes)", 1, 240, dur) { Store.setNum(this, "dur", it); build() } }, Ui.w1(this))
            hero.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            hero.addView(tagRow(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
        }
        val sr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, 0) }
        sr.addView(iconTitle(Icons.lock, "Brute Block mode", 15f), LinearLayout.LayoutParams(0, -2, 1f))
        sr.addView(Ui.sw(this, sel) { Store.setBool(this, "brutesel", it); build() }.apply { isEnabled = !brute })
        hero.addView(sr, LinearLayout.LayoutParams(-1, -2))
        hero.addView(Ui.t(this, if (sel) "Locks chosen apps until you type a long phrase." else "Switch on for a no-escape lock.", 12f, Ui.MUTE))
        body.addView(hero)

        val st = Ui.box(this)
        st.addView(Ui.t(this, when { brute -> "🔒 Brute Block is ON"; !Store.enabled(this) -> "⛔ Blocker is disabled"; System.currentTimeMillis() < Store.pausedUntil(this) -> "⏸ Paused for a moment"; else -> "✅ Protecting your focus" }, 17f, Ui.INK, true))
        val sr2 = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sr2.addView(Ui.t(this, "Blocker enabled", 15f, Ui.INK), LinearLayout.LayoutParams(0, -2, 1f))
        sr2.addView(Ui.sw(this, Store.enabled(this)) { doAction(if (it) Notif.ENABLE else Notif.DISABLE) }.apply { isEnabled = !brute })
        st.addView(sr2)
        if (!brute && Store.enabled(this)) st.addView(Ui.btn(this, "⏸ Emergency pause 2 min (${Store.pausesLeft(this)} left)") { doAction(Notif.PAUSE) })
        if (!brute && System.currentTimeMillis() < Store.pausedUntil(this)) st.addView(Ui.btn(this, "▶ Resume blocking now") { doAction(Notif.RESUME) })
        else if (!brute) st.addView(Ui.btn(this, "🕒 Pause Presently for…") { pauseDialog() })
        body.addView(st)
        drawerCard("📱 Apps to block", "${Store.blocked(this).size} selected · tap or swipe up to choose, search and set limits", false)
        drawerCard("✅ Keep free during focus", "${Store.free(this).size} selected · these stay usable in focus and Brute sessions until their timer runs out", true)
        body.addView(Ui.chip(this, "🖼 Focus background", false) { bgDialog() }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun doAction(a: String) {
        if (a == Notif.PAUSE && Store.pausesLeft(this) == 0) { toast("No pauses left today"); return }
        if (Store.needAuth(this, a)) startActivity(Intent(this, AuthActivity::class.java).putExtra("act", a)) else Actions.run(this, a)
        build()
    }

    // ---------------- APP DRAWER ----------------
    private fun openApps(free: Boolean = false) {
        val d = Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sh = resources.displayMetrics.heightPixels
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply { setColor(Ui.CARD_SOLID); val r = dp(28).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        }
        val handle = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(10)) }
        handle.addView(View(this).apply { background = Ui.shape(this@MainActivity, Ui.MUTE, 3) }, LinearLayout.LayoutParams(dp(44), dp(5)))
        var y0 = 0f
        handle.setOnTouchListener { _, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { y0 = e.rawY; true }
            MotionEvent.ACTION_UP -> { if (e.rawY - y0 > dp(60)) sheet.animate().translationY(sh.toFloat()).setDuration(220).withEndAction { d.dismiss() }.start(); true }
            else -> true } }
        sheet.addView(handle)
        sheet.addView(Ui.t(this, if (free) "Keep free during focus" else "Apps to block", 20f, Ui.INK, true))
        if (free) sheet.addView(Ui.t(this, "These stay usable in focus and Brute sessions, until their timer runs out.", 12f, Ui.MUTE))
        val search = EditText(this).apply {
            hint = "🔍  Search apps"; setHintTextColor(Ui.MUTE); setTextColor(Ui.INK); isSingleLine = true; background = Ui.shape(this@MainActivity, Ui.TRACK, 16)
            setPadding(dp(14), dp(12), dp(14), dp(12)); imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        sheet.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, dp(8)) })
        fun cur() = if (free) Store.free(this) else Store.blocked(this)
        fun put(s: Set<String>) { if (free) Store.setFree(this, s) else Store.setBlocked(this, s) }
        val order = apps.sortedWith(compareByDescending<App> { it.pkg in cur() }.thenBy { it.label.lowercase() })
        var shown: List<App> = order
        val lv = ListView(this).apply { divider = null; setBackgroundColor(Color.TRANSPARENT) }
        val ad = object : BaseAdapter() {
            override fun getCount() = shown.size; override fun getItem(p: Int) = shown[p]; override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, g: ViewGroup?): View {
                val a = shown[p]; val on = a.pkg in cur(); val lim = Store.limit(this@MainActivity, a.pkg)
                val row = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(10), dp(4), dp(10)) }
                row.addView(ImageView(this@MainActivity).apply { setImageDrawable(a.icon) }, LinearLayout.LayoutParams(dp(40), dp(40)))
                val tx = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
                tx.addView(Ui.t(this@MainActivity, a.label, 15f, Ui.INK, on).apply { setPadding(0, 0, 0, 0); isSingleLine = true })
                if (free) { if (a.pkg in Store.blocked(this@MainActivity)) tx.addView(Ui.t(this@MainActivity, if (lim == 0) "Also blocked by Presently" else "Also limited to $lim min/day", 12f, Ui.ACC).apply { setPadding(0, 0, 0, 0) }) }
                else if (on) tx.addView(Ui.t(this@MainActivity, if (lim == 0) "Always blocked" else "$lim min/day", 12f, Ui.ACC).apply { setPadding(0, 0, 0, 0) })
                row.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
                if (!free) row.addView(Ui.chip(this@MainActivity, "⏱ Limit", false) { limitDialog(a) { notifyDataSetChanged() } })
                row.addView(CheckBox(this@MainActivity).apply { isChecked = on; isClickable = false; buttonTintList = ColorStateList.valueOf(Ui.P1) })
                row.setOnClickListener { put(cur().let { if (on) it - a.pkg else it + a.pkg }); notifyDataSetChanged() }
                return row
            }
        }
        lv.adapter = ad
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { val q = s.toString().trim().lowercase(); shown = if (q.isEmpty()) order else order.filter { it.label.lowercase().contains(q) }; ad.notifyDataSetChanged() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        sheet.addView(lv, LinearLayout.LayoutParams(-1, 0, 1f))
        sheet.addView(Ui.btn(this, "Done") { d.dismiss() })
        d.setContentView(sheet); d.setOnDismissListener { build() }
        d.window?.apply { setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setLayout(-1, (sh * 0.9f).toInt()); setGravity(Gravity.BOTTOM); setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) }
        d.setOnShowListener { sheet.translationY = sh.toFloat(); sheet.animate().translationY(0f).setDuration(280).start() }
        d.show()
    }

    private fun recommended(pkg: String, cur: Int): Int? {
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager; val now = System.currentTimeMillis()
        val ds = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 7 * 86_400_000L, now).filter { it.packageName == pkg && it.totalTimeInForeground > 0 }
        if (ds.isEmpty()) return null
        var avg = ds.sumOf { it.totalTimeInForeground } / ds.size / 60000.0
        if (cur > 0) avg = minOf(avg, cur.toDouble())
        return maxOf(5, ((avg * 0.75) / 5).roundToInt() * 5)
    }
    private fun limitDialog(a: App, done: () -> Unit) {
        val f = Ui.form(this, a.label); val ref = arrayOfNulls<AlertDialog>(1); val cur = Store.limit(this, a.pkg)
        fun pick(m: Int) { Store.setLimit(this, a.pkg, m); if (a.pkg !in Store.blocked(this)) Store.setBlocked(this, Store.blocked(this) + a.pkg); ref[0]?.dismiss(); done() }
        fun opt(s: String, f2: () -> Unit) = Ui.chip(this, s, false, f2).apply { setPadding(dp(14), dp(14), dp(14), dp(14)); textSize = 15f; gravity = Gravity.START or Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) } }
        f.addView(Ui.t(this, "Current: " + if (cur == 0) "always blocked" else "$cur min per day", 13f, Ui.MUTE))
        val rec = recommended(a.pkg, cur)
        f.addView(opt(if (rec != null) "⭐ Recommended: $rec min/day" else "⭐ Recommended: not enough usage data yet") { if (rec != null) pick(rec) })
        f.addView(Ui.t(this, "Recommended = 75% of your recent daily average. It recalibrates every time you open this, and never changes by itself.", 11f, Ui.MUTE))
        f.addView(opt("⛔ Always blocked") { pick(0) })
        for (m in intArrayOf(5, 10, 15, 20, 30, 45, 60, 90, 120)) f.addView(opt("$m min per day") { pick(m) })
        f.addView(opt("✏️ Custom…") { ref[0]?.dismiss(); numDialog("Daily limit (minutes)", 1, 600, if (cur > 0) cur else 30) { pick(it) } })
        ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    private fun numDialog(title: String, min: Int, max: Int, def: Int, ok: (Int) -> Unit) {
        val f = Ui.form(this, title); val ref = arrayOfNulls<AlertDialog>(1)
        val e = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; setText(def.toString()); setTextColor(Ui.INK); gravity = Gravity.CENTER; textSize = 24f }
        f.addView(e)
        f.addView(Ui.btn(this, "Save") { val v = e.text.toString().toIntOrNull(); if (v == null || v < min || v > max) toast("Enter $min to $max") else { ref[0]?.dismiss(); ok(v) } })
        f.addView(Ui.btn(this, "Cancel") { ref[0]?.dismiss() }); ref[0] = Ui.dialog(this, f)
    }

    // ---------------- BRUTE ----------------
    private fun bruteDialog() {
        var q = Quotes.lock.random(); val f = Ui.form(this, "🔒 Brute Block"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "Your chosen apps are blocked ALL the time. No pause, no disable. To exit you must type the phrase below, revealed one word every 5 seconds.", 13f, Ui.MUTE))
        val qt = Ui.t(this, q, 15f, Ui.ACC, true); f.addView(qt)
        f.addView(Ui.btn(this, "🎲 Reroll quote") { var n = Quotes.lock.random(); while (n == q) n = Quotes.lock.random(); q = n; qt.text = n })
        val own = EditText(this).apply { hint = "…or write your own phrase (20+ words)"; setTextColor(Ui.INK); setHintTextColor(Ui.MUTE); minLines = 2 }; f.addView(own)
        f.addView(Ui.btn(this, "Lock me in 🔒") {
            val mine = own.text.toString().trim(); val phrase = if (mine.isEmpty()) q else mine
            if (phrase.split(Regex("\\s+")).size < 20) { toast("Your phrase needs at least 20 words"); return@btn }
            Store.startBrute(this, phrase); Store.inc(this, "brutes"); Sfx.good(this); refresh(); ref[0]?.dismiss(); build()
        })
        f.addView(Ui.btn(this, "Cancel") { ref[0]?.dismiss() }); ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }

    // ---------------- BREATHE ----------------
    private fun breathe() {
        calmBox()
        val c = Ui.box(this); c.addView(Ui.t(this, "Choose an exercise", 17f, Ui.INK, true))
        exs.forEachIndexed { i, e ->
            val r = Ui.box(this, Ui.shape(this, if (i == exIdx) Ui.P1 else Ui.TRACK, 16)); r.setPadding(dp(14), dp(10), dp(14), dp(10))
            (r.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(8)
            r.addView(Ui.t(this, "${e.emoji} ${e.name}", 15f, if (i == exIdx) Color.WHITE else Ui.INK, true)); r.addView(Ui.t(this, e.desc, 12f, if (i == exIdx) Color.WHITE else Ui.MUTE))
            r.setOnClickListener { exIdx = i; build() }; c.addView(r)
        }
        val row = LinearLayout(this)
        for (m in intArrayOf(1, 3, 5)) row.addView(Ui.chip(this, "$m min", exMin == m) { exMin = m; build() }, Ui.w1(this)); c.addView(row)
        val v = BreathView(this); bv = v; c.addView(v, LinearLayout.LayoutParams(-1, dp(300)))
        v.onPhase = { ph -> if (Store.bool(this, "vib")) Haptics.phase(this, if (ph.name.startsWith("Breathe in")) 0 else if (ph.name.startsWith("Breathe out")) 2 else 1) }
        v.onDone = { Store.breath(this); Store.inc(this, "ex$exIdx"); Climb.event(this, "breathe", exIdx); reward("Breathing complete! +3 XP\n\n", "🌬️") }
        val rem = Ui.t(this, "", 14f, Ui.MUTE, true).apply { gravity = Gravity.CENTER }; c.addView(rem)
        val bref = arrayOfNulls<Button>(1)
        v.onTick = { s -> rem.text = if (s > 0) "%d:%02d left".format(s / 60, s % 60) else "" }
        val prevDone = v.onDone; v.onDone = { bref[0]?.text = "Begin"; prevDone?.invoke() }
        bref[0] = Ui.btn(this, "Begin") { if (v.running) { v.stop(); rem.text = ""; bref[0]?.text = "Begin" } else { Sfx.good(this); v.start(exs[exIdx].ph, exMin); bref[0]?.text = "⏹ Stop" } }
        c.addView(bref[0])
        c.addView(Ui.t(this, "Sessions completed: ${Store.i(this, "breaths")}", 13f, Ui.MUTE).apply { gravity = Gravity.CENTER })
        body.addView(c)
    }

    // ---------------- PLAY ----------------
    private fun play() {
        listOf(Triple("➗ Math Sprint", "45 seconds. Solve as many as you can.", "math"), Triple("🐍 Snake", "Swipe to steer. Don’t hit the walls.", "snake"), Triple("🧩 Flow 5×5", "Join matching dots and fill the whole grid.", "flow")).forEach { (t, d, k) ->
            val c = Ui.box(this); c.addView(Ui.t(this, t, 18f, Ui.INK, true)); c.addView(Ui.t(this, d, 13f, Ui.MUTE))
            c.addView(Ui.t(this, if (k == "flow") "Levels cleared: ${Store.i(this, "hi_flow")}/${Games.flow.size}" else "Best: ${Store.i(this, "hi_$k")}", 13f, Ui.ACC, true))
            c.addView(Ui.btn(this, "▶ Play") { Games.open(this, k) { build(); reward("") } }); body.addView(c)
        }
        body.addView(Ui.t(this, "Games give XP and unlock achievements. A tiny break, not a rabbit hole!", 12f, Ui.MUTE))
    }

    // ---------------- STATS ----------------
    private fun dayLabel(ago: Int) = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -ago) }.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault())!!.take(2)
    private fun stats() {
        val xp = Store.i(this, "xp"); val fToday = Store.hist(this, "dm", 0); val goal = 60
        val used = Store.pausesUsed(this); val lim = maxOf(Store.pauseLimit(this), 1); val ff = fToday / goal.toFloat(); val uf = used / lim.toFloat()
        val t = Ui.box(this); t.addView(Ui.t(this, "Today", 18f, Ui.INK, true)); val rings = LinearLayout(this)
        listOf(Ring(this, ff, Ui.goodColor(ff), "$fToday", "of $goal focus min"), Ring(this, 0f.coerceAtLeast(Store.i(this, "blocks") % 10 / 10f), Ui.ACC, "${Store.i(this, "blocks")}", "urges blocked"),
            Ring(this, uf, Ui.riskColor(uf), "$used/${Store.pauseLimit(this)}", "pauses used")).forEach { rings.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        t.addView(rings); body.addView(t)
        val days = (6 downTo 0).toList(); val lbl = days.map { dayLabel(it) }
        listOf(Triple("🛑 Urges blocked", days.map { Store.hist(this, "db", it) }, Ui.ACC), Triple("⏱️ Focus minutes", days.map { Store.hist(this, "dm", it) }, Ui.P2)).forEach { (title, v, col) ->
            val c = Ui.box(this); c.addView(Ui.t(this, "$title · last 7 days", 16f, Ui.INK, true)); c.addView(Bars(this, v, lbl, col))
            c.addView(Ui.t(this, "Total: ${v.sum()}   ·   🔥 ${Store.streakNow(this)} day streak", 13f, Ui.MUTE)); body.addView(c)
        }
        val sub = LinearLayout(this)
        sub.addView(Ui.chip(this, "🏆 Achievements", statSub == 0) { statSub = 0; build() }, Ui.w1(this))
        sub.addView(Ui.chip(this, "🎒 Collectibles", statSub == 1) { statSub = 1; build() }, Ui.w1(this))
        body.addView(sub, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        if (statSub == 0) achievements() else collectibles()
    }

    private fun achievements() {
        val have = Store.unlocked(this) + "root"; val ac = Ui.box(this)
        ac.addView(iconTitle(Icons.trophy, "Achievements ${have.size}/${Ach.all.size}", 18f))
        ac.addView(Ui.t(this, "Drag to explore the tree. Tap a node for details.", 12f, Ui.MUTE))
        ac.addView(AchTree(this, have) { a -> Ui.info(this, "${a.emoji} ${a.title}", a.desc + if (a.id in have) "\n\n✅ Unlocked" else "\n\n🔒 Not yet unlocked") })
        body.addView(ac)
    }

    private fun optBtn(s: String, on: Boolean = false, f: () -> Unit) = Ui.chip(this, s, on, f).apply { setPadding(dp(14), dp(13), dp(14), dp(13)); textSize = 14f; gravity = Gravity.START or Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) } }

    private fun collectibles() {
        val have = Store.coll(this)
        fun cell(e: String, n: String, got: Boolean, desc: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(2), dp(10), dp(2), dp(10))
            background = Ui.shape(this@MainActivity, if (got) Ui.TRACK else Color.TRANSPARENT, 14); alpha = if (got) 1f else 0.45f
            addView(Ui.t(this@MainActivity, if (got) e else "❔", 26f).apply { gravity = Gravity.CENTER })
            addView(Ui.t(this@MainActivity, if (got) n else "???", 10f, Ui.INK).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, 0); maxLines = 2 })
            setOnClickListener { Ui.info(this@MainActivity, if (got) "$e $n" else "Not found yet", if (got) desc else "Keep climbing and finish branches to find it.") }
        }
        fun grid(cells: List<View>, per: Int): LinearLayout { val g = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            cells.chunked(per).forEach { r -> val row = LinearLayout(this); r.forEach { row.addView(it, Ui.w1(this)) }; repeat(per - r.size) { row.addView(View(this), Ui.w1(this)) }; g.addView(row) }; return g }
        val mc = Ui.box(this); mc.addView(Ui.t(this, "🏔️ Mountains ${(0 until 10).count { "m$it" in have }}/10", 17f, Ui.INK, true))
        mc.addView(grid((0 until 10).map { i -> badgeCell(i, "m$i" in have) }, 5)); body.addView(mc)
        val all = Climb.all.flatten(); val bc = Ui.box(this)
        bc.addView(iconTitle(Icons.bag, "Branch items ${all.count { it.reward.id in have }}/${all.size}"))
        bc.addView(grid(all.map { cell(it.reward.emoji, it.reward.name, it.reward.id in have, it.reward.desc) }, 4)); body.addView(bc)
        val pc = Ui.box(this); pc.addView(Ui.t(this, "🧩 Summit puzzle ${(0 until 10).count { "p$it" in have }}/10", 17f, Ui.INK, true))
        pc.addView(Ui.t(this, "Collect one piece at every summit. Finish it to reveal Aurora Summit.", 12f, Ui.MUTE))
        pc.addView(PuzzleView(this, (0 until 10).filter { "p$it" in have }.toSet()), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }); body.addView(pc)
        val bg = Ui.box(this); bg.addView(Ui.t(this, "🖼 Backgrounds", 17f, Ui.INK, true)); bg.addView(Ui.t(this, "Tap one to use it on the Focus tab. Locked ones open as a preview.", 12f, Ui.MUTE))
        val views = (0..17).map { i -> val un = Bg.unlocked(this, i)
            ScenicView(this, i, !un, Scenic.name(i)).apply { setOnClickListener { if (un) { Store.setStr(this@MainActivity, "bgsel", "s$i"); toast("Background set. Check the Focus tab!") } else previewBg(i) } } }
        bg.addView(grid(views, 2)); body.addView(bg)
    }

    // ---------------- CLIMB ----------------
    private fun climbTab() {
        val cur = Climb.current(this); if (viewM < 0) viewM = cur
        val m = viewM; val local = Climb.local(this, m); val tgt = Climb.targets[m]; val done = Climb.done(this, m)
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }; val row = LinearLayout(this)
        for (i in 0 until 10) row.addView(Ui.chip(this, (if (Climb.done(this, i)) "✅" else "") + "${i + 1}", i == m) { viewM = i; build() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) })
        hs.addView(row); body.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        val c = Ui.box(this)
        c.addView(Ui.t(this, "${Climb.emoji[m]} Mountain ${m + 1}/10 · ${Climb.names[m]}", 18f, Ui.INK, true))
        c.addView(Ui.t(this, if (done) "✅ Summit reached (${tgt} m)" else "$local / $tgt m · ${local * 100 / tgt}%", 13f, Ui.MUTE))
        if (!done) { if (m == cur) c.addView(Ui.t(this, "📍 You are climbing this mountain. Your XP goes here.", 13f, Ui.ACC, true))
            else c.addView(Ui.btn(this, "🧗 Climb this mountain") { Climb.select(this, m); toast("Now climbing ${Climb.names[m]}"); build() }) }
        c.addView(MountainView(this, m, local.toFloat() / tgt, Climb.all[m], Climb.all[m].map { Climb.state(this, it) }) { branchDialog(it) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) })
        c.addView(Ui.t(this, "Every XP you earn is 1 metre on the mountain you are climbing. Pick any mountain, one at a time; progress on the others is kept. Tap a side branch to see its tasks and rewards. Reaching the top gives you the mountain, its background and a puzzle piece.", 12f, Ui.MUTE))
        body.addView(c)
        val rc = Ui.box(this); val have = Store.coll(this)
        rc.addView(Ui.t(this, "🌌 Skyfall Range", 17f, Ui.INK, true))
        rc.addView(Ui.t(this, "Mountains ${(0 until 10).count { "m$it" in have }}/10 · Puzzle ${(0 until 10).count { "p$it" in have }}/10 · ${Climb.meters(this)} of ${Climb.cum[9]} m", 13f, Ui.MUTE))
        rc.addView(Ui.t(this, if ("range" in have) "✅ Range complete. Aurora Summit unlocked!" else "Finish all 10 mountains to unlock the Aurora Summit background.", 12f, Ui.ACC, true)); body.addView(rc)
        body.addView(Ui.t(this, "BRANCHES ON THIS MOUNTAIN", 13f, Ui.ACC, true).apply { setPadding(dp(6), dp(6), 0, dp(6)) })
        Climb.all[m].forEach { b ->
            val s = Climb.state(this, b); val idx = Climb.progress(this, b); val r = Ui.box(this)
            r.addView(Ui.t(this, "${Climb.themeEmoji[b.theme]} ${b.title}   " + when (s) { 2 -> "✅"; 0 -> "🔒"; else -> "$idx/${b.tasks.size}" }, 16f, Ui.INK, true))
            r.addView(Ui.t(this, when (s) { 2 -> "Collected: ${b.reward.emoji} ${b.reward.name}"; 0 -> "Opens at ${(b.at * 100).toInt()}% of this mountain"; else -> "Next: ${b.tasks[idx].label()}" + (if (m != cur && !done) "  ·  climb this mountain to progress" else "") }, 13f, Ui.MUTE))
            r.setOnClickListener { branchDialog(b) }; body.addView(r)
        }
    }
    private fun branchDialog(b: Climb.Br) {
        val s = Climb.state(this, b); val idx = Climb.progress(this, b); val sb = StringBuilder()
        b.tasks.forEachIndexed { i, t -> sb.append(if (i < idx) "✅ " else if (i == idx && s == 1) "▶ " else "⬜ ").append(t.label()).append("\n") }
        sb.append("\nReward: ${b.reward.emoji} ${b.reward.name}, +${b.meters} m")
        if (b.track >= 0) sb.append("\n🎵 Unlocks music: ${Music.builtIn[b.track]}")
        if (s == 0) sb.append("\n\n🔒 Opens at ${(b.at * 100).toInt()}% of ${Climb.names[b.m]}")
        Ui.info(this, "${Climb.themeEmoji[b.theme]} ${b.title}", sb.toString())
    }

    // ---------------- BACKGROUND ----------------
    private fun bgDialog() {
        val f = Ui.form(this, "🖼 Focus background"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(optBtn("🚫 No background") { Store.setStr(this, "bgsel", "none"); ref[0]?.dismiss(); build() })
        f.addView(optBtn("📷 Upload a photo…") { ref[0]?.dismiss(); startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 9) })
        if (java.io.File(filesDir, "bg.jpg").exists()) f.addView(optBtn("🖼 Use my uploaded photo") { Store.setStr(this, "bgsel", "photo"); ref[0]?.dismiss(); build() })
        for (i in 0..17) { val un = Bg.unlocked(this, i)
            f.addView(optBtn(if (un) "${if (i < 10) Climb.emoji[i] else if (i == 10) "🌌" else "🎨"} ${Scenic.name(i)}" else "🔒 ${Scenic.name(i)} · ${if (i < 10) "summit mountain ${i + 1}" else "finish all 10 mountains"} · tap to preview") { if (un) { Store.setStr(this, "bgsel", "s$i"); ref[0]?.dismiss(); build() } else previewBg(i) }) }
        ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    /** Full-screen look at a wallpaper. Locked ones can be previewed but not applied. */
    private fun previewBg(i: Int) {
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen); val un = Bg.unlocked(this, i)
        val fl = FrameLayout(this); fl.background = ScenicDrawable(this, i)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(14), dp(20), dp(26)); setBackgroundColor(Color.argb(150, 0, 0, 0)) }
        bar.addView(Ui.t(this, Scenic.name(i), 20f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        bar.addView(Ui.t(this, if (un) "Unlocked" else "🔒 Preview only. " + (if (i < 10) "Reach the summit of ${Climb.names[i]} to use it." else "Finish all 10 mountains to use it."), 13f, Color.WHITE).apply { gravity = Gravity.CENTER })
        if (un) bar.addView(Ui.btn(this, "Use this background") { Store.setStr(this, "bgsel", "s$i"); d.dismiss(); build() })
        bar.addView(Ui.btn(this, "Close") { d.dismiss() })
        fl.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); d.setContentView(fl); d.show()
    }
    private fun savePhoto(u: Uri) {
        try {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
            var ss = 1; while (o.outWidth / ss > 2200 || o.outHeight / ss > 2200) ss *= 2
            val o2 = android.graphics.BitmapFactory.Options().apply { inSampleSize = ss }
            val bmp = contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o2) } ?: return
            val dm = resources.displayMetrics; val ratio = dm.widthPixels.toFloat() / dm.heightPixels
            var cw = bmp.width; var ch = (cw / ratio).toInt(); if (ch > bmp.height) { ch = bmp.height; cw = (ch * ratio).toInt() }
            val crop = android.graphics.Bitmap.createBitmap(bmp, (bmp.width - cw) / 2, (bmp.height - ch) / 2, cw, ch)
            val ow = minOf(cw, 1080); val out = android.graphics.Bitmap.createScaledBitmap(crop, ow, (ow / ratio).toInt(), true)
            java.io.FileOutputStream(java.io.File(filesDir, "bg.jpg")).use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
            Bg.reset(); Store.setStr(this, "bgsel", "photo"); toast("Background set!"); build()
        } catch (e: Exception) { toast("Couldn’t load that image") }
    }

    // ---------------- MUSIC ----------------
    private fun musicSheet() {
        val f = Ui.form(this, "🎵 Focus music"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "Calm, lyric-free tracks generated on your phone (no copyright), or add your own files.", 12f, Ui.MUTE))
        fun opt(s: String, on: Boolean, f2: () -> Unit) = Ui.chip(this, s, on, f2).apply { setPadding(dp(14), dp(13), dp(14), dp(13)); textSize = 14f; gravity = Gravity.START or Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) } }
        if (!Store.bool(this, "allsound")) f.addView(Ui.t(this, "🔇 All sound is turned off in Settings.", 13f, Ui.AMBER, true))
        Music.builtIn.forEachIndexed { i, n -> val un = i in Store.tracks(this)
            f.addView(opt(if (un) n else "🔒 $n · ${Climb.trackHint(i)} · tap to preview", Music.cur == i) { if (!Store.bool(this, "allsound")) toast("Sound is turned off in Settings") else if (un) { Music.playBuiltIn(this, i); Store.inc(this, "musicplayed"); ref[0]?.dismiss(); musicSheet() } else { Music.preview(this, i); toast("Previewing for 25 seconds. Locked: " + Climb.trackHint(i)); ref[0]?.dismiss(); musicSheet() } }) }
        val files = Store.musicFiles(this)
        if (files.isNotEmpty()) f.addView(Ui.t(this, "Your files", 13f, Ui.ACC, true))
        files.forEachIndexed { i, p -> f.addView(opt("🎶 " + p.second, Music.file == i) { Music.playFile(this, i); Store.inc(this, "musicplayed"); ref[0]?.dismiss(); musicSheet() }) }
        f.addView(Ui.btn(this, "➕ Add music from this phone") { ref[0]?.dismiss(); pickAudio() })
        if (files.isNotEmpty()) f.addView(Ui.chip(this, "🗑 Remove added files", false) { Store.clearMusic(this); if (Music.file >= 0) Music.stop(); ref[0]?.dismiss() })
        f.addView(Ui.t(this, "Volume", 13f, Ui.MUTE))
        f.addView(SeekBar(this).apply { max = 100; progress = Store.num(this@MainActivity, "musicvol", 40); progressTintList = ColorStateList.valueOf(Ui.P1); thumbTintList = ColorStateList.valueOf(Ui.P1)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { if (u) { Store.setNum(this@MainActivity, "musicvol", p); Music.setVolume(p / 100f) } }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) })
        if (Music.playing()) f.addView(Ui.btn(this, if (Music.paused) "▶ Resume music" else "⏸ Pause music") { Music.togglePause(); ref[0]?.dismiss() })
        f.addView(Ui.btn(this, "⏹ Stop music") { Music.stop(); ref[0]?.dismiss() })
        ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) }); ref[0]?.setOnDismissListener { updateMusicBtn() }
    }
    private fun pickAudio() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        startActivityForResult(i, 8)
    }
    override fun onActivityResult(r: Int, res: Int, d: Intent?) {
        if (r == 7 && res == RESULT_OK) lockChooser()
        if (r == 9 && res == RESULT_OK && d?.data != null) savePhoto(d.data!!)
        if (r == 8 && res == RESULT_OK && d != null) {
            val uris = ArrayList<Uri>(); d.clipData?.let { for (k in 0 until it.itemCount) uris.add(it.getItemAt(k).uri) }; d.data?.let { uris.add(it) }
            for (u in uris.distinct()) {
                try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Exception) {}
                var name = "Track"; try { contentResolver.query(u, null, null, null, null)?.use { if (it.moveToFirst()) name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) } } catch (e: Exception) {}
                Store.addMusic(this, u.toString(), name)
            }
            toast("Added ${uris.distinct().size} file(s)"); musicSheet()
        }
    }

    // ---------------- LOCK DIALOGS ----------------
    private fun setPinDialog() {
        val f = Ui.form(this, "Set app PIN"); val ref = arrayOfNulls<AlertDialog>(1)
        fun field(h2: String) = EditText(this).apply { hint = h2; setHintTextColor(Ui.MUTE); setTextColor(Ui.INK); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        f.addView(Ui.t(this, "⚠️ If you forget it, the only way back in is clearing Presently’s data, which erases ALL your achievements and progress.", 12f, Ui.AMBER))
        val a = field("New PIN (4–12 digits)"); val b = field("Repeat PIN"); f.addView(a); f.addView(b)
        f.addView(Ui.btn(this, "Save PIN") { val x = a.text.toString(); if (x.length in 4..12 && x == b.text.toString()) { Store.setLock(this, "pin", x); ref[0]?.dismiss(); refresh(); build() } else toast("PINs must match and be 4–12 digits") })
        f.addView(Ui.btn(this, "Cancel") { ref[0]?.dismiss() }); ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    private fun setPatternDialog() {
        val f = Ui.form(this, "Set app pattern"); val ref = arrayOfNulls<AlertDialog>(1); var first = ""
        f.addView(Ui.t(this, "⚠️ If you forget it, the only way back in is clearing Presently’s data, which erases ALL your achievements and progress.", 12f, Ui.AMBER))
        val msg = Ui.t(this, "Drag across at least 4 dots", 13f, Ui.MUTE); f.addView(msg)
        lateinit var pv: PatternView
        pv = PatternView(this) { s ->
            if (first.isEmpty()) { if (s.length < 4) { toast("Connect at least 4 dots"); pv.clear() } else { first = s; msg.text = "Draw the same pattern again to confirm"; pv.postDelayed({ pv.clear() }, 400) } }
            else if (s == first) { Store.setLock(this, "pattern", s); ref[0]?.dismiss(); refresh(); build() }
            else { toast("Patterns didn’t match, start again"); first = ""; msg.text = "Drag across at least 4 dots"; pv.clear() }
        }
        f.addView(pv, LinearLayout.LayoutParams(-1, -2).apply { gravity = Gravity.CENTER }); f.addView(Ui.btn(this, "Cancel") { ref[0]?.dismiss() })
        ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    private fun lockChooser() {
        val f = Ui.form(this, "App lock"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.btn(this, "Set / change PIN") { ref[0]?.dismiss(); setPinDialog() }); f.addView(Ui.btn(this, "Set / change pattern") { ref[0]?.dismiss(); setPatternDialog() })
        f.addView(Ui.btn(this, "Remove lock") { Store.clearLock(this); ref[0]?.dismiss(); refresh(); build() }); ref[0] = Ui.dialog(this, f)
    }

    // ---------------- SETTINGS ----------------
    private fun label(t: String) = body.addView(Ui.t(this, t, 13f, Ui.ACC, true).apply { setPadding(dp(6), dp(14), 0, dp(6)) })
    private fun card(title: String, desc: String, ctrl: View? = null, below: View? = null): LinearLayout {
        val c = Ui.box(this); (c.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(12)
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }; val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(Ui.t(this, title, 15f, Ui.INK, true).apply { setPadding(0, 0, 0, 0) }); if (desc.isNotEmpty()) tx.addView(Ui.t(this, desc, 12f, Ui.MUTE))
        top.addView(tx, LinearLayout.LayoutParams(0, -2, 1f)); if (ctrl != null) top.addView(ctrl); c.addView(top); if (below != null) c.addView(below)
        body.addView(c); return c
    }
    private fun toggle(title: String, desc: String, key: String, def: Boolean = true) = card(title, desc, Ui.sw(this, Store.bool(this, key, def)) { Store.setBool(this, key, it); refresh() })
    private fun slider(title: String, desc: String, cur: Int, onSet: (Int) -> Unit, onDone: (() -> Unit)? = null, onStart: (() -> Unit)? = null) = card(title, desc, null, SeekBar(this).apply {
        max = 100; progress = cur; progressTintList = ColorStateList.valueOf(Ui.P1); thumbTintList = ColorStateList.valueOf(Ui.P1)
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { if (u) onSet(p) }
            override fun onStartTrackingTouch(s: SeekBar?) { onStart?.invoke() }; override fun onStopTrackingTouch(s: SeekBar?) { onDone?.invoke() } }) })

    // ---------------- SCHEDULE ----------------
    private fun gate(f: () -> Unit) { if (Store.schActive(this)) Ui.yesGate(this, "Your schedule is active right now. Change it anyway?", 5, f) else f() }
    private fun scheduleCard() {
        val on = Store.schOn(this); val below = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (on) {
            val days = Store.schDays(this); val dr = LinearLayout(this)
            listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { i, d -> dr.addView(Ui.chip(this, d, (days shr i) and 1 == 1) { gate { Store.setI(this, "sch_days", days xor (1 shl i)); build() } }, Ui.w1(this)) }
            below.addView(dr)
            val tr = LinearLayout(this); val st = Store.schStart(this); val en = Store.schEnd(this)
            tr.addView(Ui.chip(this, "From ${Store.fmtTime(st)}", false) { gate { TimePickerDialog(this, { _, h, m -> Store.setI(this, "sch_s", h * 60 + m); build() }, st / 60, st % 60, true).show() } }, Ui.w1(this))
            tr.addView(Ui.chip(this, "To ${Store.fmtTime(en)}", false) { gate { TimePickerDialog(this, { _, h, m -> Store.setI(this, "sch_e", h * 60 + m); build() }, en / 60, en % 60, true).show() } }, Ui.w1(this))
            below.addView(tr)
        }
        card("🗓 Auto-block schedule", if (on) "Blocked apps stay blocked in these hours (apps on your “keep free” list excepted)." else "Block your apps automatically on chosen days and hours.", Ui.sw(this, on) { v -> if (!v && Store.schActive(this)) { build(); Ui.yesGate(this, "Turn off your schedule during a block?") { Store.setBool(this, "schon", false); refresh(); build() } } else { Store.setBool(this, "schon", v); refresh(); build() } }, if (on) below else null)
    }

    // ---------------- FOCUS TAGS ----------------
    private fun tagChip(s: String, sel: Boolean, f: () -> Unit) = TextView(this).apply {
        text = s; textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER; setTextColor(Ui.INK)
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat()
            setColor(if (sel) Color.argb(70, Color.red(Ui.ACC), Color.green(Ui.ACC), Color.blue(Ui.ACC)) else Color.argb(if (glass) 40 else 22, 128, 128, 128))
            setStroke(dp(1), if (sel) Ui.ACC else Color.argb(50, 128, 128, 128)) }
        setPadding(dp(10), dp(6), dp(10), dp(6)); Ui.press(this, 0.93f); setOnClickListener { f() }
    }
    private fun tagRow(): View {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, 0) }
        val cur = Store.tag(this); val custom = Store.tags(this).size > 2
        fun lp(wrap: Boolean) = LinearLayout.LayoutParams(if (wrap) -2 else 0, -2, if (wrap) 0f else 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
        Store.pins(this).forEach { t -> r.addView(tagChip(t, t == cur) { Store.setStr(this, "tag", if (t == cur) "" else t); build() }, lp(false)) }
        if (!custom) r.addView(tagChip("✏️ Custom", false) { textDialog("Custom focus tag", "e.g. Reading", "") { if (addTag(it)) build() } }, lp(false))
        else r.addView(tagChip("＋", false) { tagManager() }, lp(true))
        return r
    }
    private fun addTag(raw: String): Boolean {
        var n = raw.trim().take(18); if (n.isEmpty()) return false
        if (n.first().isLetterOrDigit()) n = "🎯 $n"
        val t = Store.tags(this); if (n in t) { toast("That tag already exists"); return false }
        val pins = Store.pins(this)
        Store.setTags(this, t + n); if (pins.size < 3) Store.setPins(this, pins + n)
        Store.setStr(this, "tag", n); return true
    }
    private fun renameTag(old: String, raw: String) {
        val n = raw.trim().take(20); if (n.isEmpty() || n == old) return
        val t = Store.tags(this); if (n in t) { toast("That tag already exists"); return }
        Store.setTags(this, t.map { if (it == old) n else it }); Store.setPins(this, Store.pins(this).map { if (it == old) n else it })
        if (Store.str(this, "tag") == old) Store.setStr(this, "tag", n)
    }
    private fun tagManager() {
        val f = Ui.form(this, "🏷 Focus tags"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "Tap 📌 to choose which 3 show on the Focus tab. Tap a name to rename it.", 12f, Ui.MUTE))
        val pins = Store.pins(this)
        fun again() { ref[0]?.dismiss(); build(); tagManager() }
        Store.tags(this).forEach { t ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, dp(3)) }
            row.addView(Ui.t(this, t, 15f, Ui.INK).apply { setOnClickListener { ref[0]?.dismiss(); textDialog("Rename tag", "", t) { renameTag(t, it); build(); tagManager() } } }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Ui.chip(this, if (t in pins) "📌 shown" else "📌", t in pins) {
                if (t in pins) Store.setPins(this, pins - t) else if (pins.size >= 3) toast("Only 3 can be shown. Unpin one first.") else Store.setPins(this, pins + t); again() })
            row.addView(Ui.chip(this, "🗑", false) { Store.setTags(this, Store.tags(this) - t); Store.setPins(this, pins - t); if (Store.str(this, "tag") == t) Store.setStr(this, "tag", ""); again() })
            f.addView(row)
        }
        f.addView(Ui.btn(this, "＋ Add a tag") { ref[0]?.dismiss(); textDialog("New tag", "e.g. Reading", "") { addTag(it); build(); tagManager() } })
        f.addView(Ui.btn(this, "Done") { ref[0]?.dismiss() })
        ref[0] = Ui.dialog(this, ScrollView(this).apply { addView(f) })
    }
    private fun textDialog(title: String, hint: String, init: String, ok: (String) -> Unit) {
        val f = Ui.form(this, title); val ref = arrayOfNulls<AlertDialog>(1)
        val et = EditText(this).apply { setText(init); setHint(hint); setTextColor(Ui.INK); setHintTextColor(Ui.MUTE); isSingleLine = true; inputType = InputType.TYPE_CLASS_TEXT; filters = arrayOf(InputFilter.LengthFilter(20)) }
        f.addView(et); f.addView(Ui.btn(this, "Save") { val v = et.text.toString(); ref[0]?.dismiss(); ok(v) })
        ref[0] = Ui.dialog(this, f)
    }

    // ---------------- STREAK RESCUE ----------------
    private fun streakPrompt() {
        val lost = Store.lostStreak(this) ?: return; if (promptOpen || isFinishing) return
        promptOpen = true
        val xp = Store.i(this, "xp"); val after = maxOf(0, xp - lost.cost)
        val lv0 = Store.level(this); val lv1 = 1 + Math.sqrt(after / 50.0).toInt()
        val f = Ui.form(this, "💔 Your streak ended"); val ref = arrayOfNulls<AlertDialog>(1)
        f.addView(Ui.t(this, "Your ${lost.streak}-day 🔥 streak broke after ${lost.missed} missed day${if (lost.missed == 1) "" else "s"}. You can keep it, but it costs a lot:", 14f, Ui.INK))
        f.addView(Ui.t(this, "−${lost.cost} XP", 32f, Ui.CORAL, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) })
        if (xp >= lost.cost) {
            f.addView(Ui.t(this, if (lv1 < lv0) "⚠️ You would drop from Level $lv0 to Level $lv1." else "You would stay on Level $lv0.", 14f, Ui.AMBER, true).apply { gravity = Gravity.CENTER })
            f.addView(Ui.t(this, "Your climb progress, collectibles and achievements stay safe.", 12f, Ui.MUTE).apply { gravity = Gravity.CENTER })
            f.addView(Ui.btn(this, "🔥 Pay ${lost.cost} XP, keep streak") { if (Store.restoreStreak(this)) { ref[0]?.dismiss(); Sfx.good(this); toast("Streak saved: ${Store.streakNow(this)} days 🔥"); build() } }.apply { background = Ui.chunk(this@MainActivity, Ui.ORANGE) })
        } else f.addView(Ui.t(this, "Not enough XP to save it (you have $xp, you need ${lost.cost}).", 13f, Ui.CORAL, true).apply { gravity = Gravity.CENTER })
        f.addView(Ui.btn(this, "Let it go and start again") { Store.forgetStreak(this); ref[0]?.dismiss(); build() })
        ref[0] = Ui.dialog(this, f).also { it.setCancelable(false); it.setCanceledOnTouchOutside(false); it.setOnDismissListener { promptOpen = false } }
    }

    private fun settings() {
        card("💛 Support the creator", "Coming soon. Thank you for using Presently!", null, Ui.btn(this, "Support") { toast("Coming soon 💛") })
        label("APPEARANCE")
        val tr = LinearLayout(this); listOf("Auto", "Light", "Dark").forEachIndexed { i, m -> tr.addView(Ui.chip(this, m, Store.themeMode(this) == i) { Store.setTheme(this, i); Store.inc(this, "themechg"); recreate() }, Ui.w1(this)) }
        card("Theme", "Auto follows your phone", null, tr)
        card("Focus background", "Upload a photo or use a mountain you unlocked. The focus button turns translucent.", null, Ui.btn(this, "🖼 Choose background") { bgDialog() })

        label("BLOCKING")
        toggle("Quote on block screen", "Show a motivational line when an app is blocked", "bquote")
        toggle("Celebration pop-ups", "Achievements, focus complete and rewards", "celeb")
        val opts = intArrayOf(0, 1, 2, 3, 5, 10); val sp = Spinner(this)
        sp.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, opts.map { if (it == 0) "None" else "$it / day" }) {
            override fun getView(p: Int, v: View?, g: ViewGroup): View = (super.getView(p, v, g) as TextView).apply { setTextColor(Ui.INK) }
            override fun getDropDownView(p: Int, v: View?, g: ViewGroup): View = (super.getDropDownView(p, v, g) as TextView).apply { setTextColor(Ui.INK); setBackgroundColor(Ui.CARD_SOLID); setPadding(dp(16), dp(12), dp(16), dp(12)) } }
        sp.setSelection(opts.indexOf(Store.pauseLimit(this)).coerceAtLeast(0))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) { if (opts[pos] != Store.pauseLimit(this@MainActivity)) { Store.setPauseLimit(this@MainActivity, opts[pos]); refresh() } }
            override fun onNothingSelected(a: AdapterView<*>?) {} }
        card("Emergency pauses", "How many 2-minute pauses you get per day", sp)
        toggle("Time-left reminders", "Notify you when you open a limited app, and again while you use it", "remindon")
        val rr = LinearLayout(this); val rv = Store.num(this, "remind", 5)
        for (m in intArrayOf(1, 2, 5, 10, 15)) rr.addView(Ui.chip(this, "$m", rv == m) { Store.setNum(this, "remind", m); if (m != 5) Store.inc(this, "remindset"); build() }, Ui.w1(this))
        rr.addView(Ui.chip(this, "✏️", rv !in intArrayOf(1, 2, 5, 10, 15)) { numDialog("Remind every (minutes)", 1, 120, rv) { Store.setNum(this, "remind", it); Store.inc(this, "remindset"); build() } }, Ui.w1(this))
        card("Remind every", "$rv min while you use a limited app", null, rr)
        toggle("Breathing pause at the limit", "When an app hits its daily limit, a 20-second breathing pause comes first. After it you can unlock the app for 5 minutes, twice a day per app. Off = hard block.", "pausegate")
        scheduleCard()

        label("SOUND & VIBRATION")
        card("All sound", "Master switch. Turns off every sound effect and the focus music.", Ui.sw(this, Store.bool(this, "allsound")) { Store.setBool(this, "allsound", it); if (!it) Music.stop(); build() })
        toggle("Sound effects", "Chime when a timer starts, low buzz on pause or disable", "sound")
        slider("Sound effects volume", "Only affects Presently’s own sounds", Store.num(this, "sfxvol", 80), { Store.setNum(this, "sfxvol", it) }, { Sfx.good(this) })
        slider("Background music volume", "Focus music on the Focus tab (🎵 button)", Store.num(this, "musicvol", 40), { Store.setNum(this, "musicvol", it); Music.setVolume(it / 100f) })
        toggle("Vibration", "Master switch for all vibration", "vibe")
        slider("Vibration strength", "Hold and drag: the phone vibrates non-stop while you adjust", Store.num(this, "vibstr", 70), { Store.setNum(this, "vibstr", it); Haptics.loopStrength(this) }, { Haptics.stop(this) }, { Haptics.loopStrength(this) })
        toggle("Vibrate while breathing", "A gentle pulse guides each phase", "vib")
        calmBox()
        val tb = LinearLayout(this); tb.addView(Ui.btn(this, "▶ Good sound") { if (!Store.bool(this, "allsound") || !Store.bool(this, "sound")) toast("Sound effects are switched off above") else Sfx.good(this) }, Ui.w1(this)); tb.addView(Ui.btn(this, "▶ Bad sound") { if (!Store.bool(this, "allsound") || !Store.bool(this, "sound")) toast("Sound effects are switched off above") else Sfx.bad(this) }, Ui.w1(this)); card("Test sounds", "", null, tb)

        label("APP LOCK")
        val lt = Store.lockType(this)
        val lr = LinearLayout(this)
        if (lt == "") { lr.addView(Ui.btn(this, "Set PIN") { setPinDialog() }, Ui.w1(this)); lr.addView(Ui.btn(this, "Set pattern") { setPatternDialog() }, Ui.w1(this)) }
        else lr.addView(Ui.btn(this, "Change or remove lock") { startActivityForResult(Intent(this, AuthActivity::class.java).putExtra("act", "LOCK_EDIT"), 7) }, Ui.w1(this))
        card(if (lt == "") "No lock set" else "Lock active: ${if (lt == "pin") "PIN" else "pattern"} ✅", "This secret exists only inside Presently (stored as a hash). It never reads your phone’s lock.", null, lr)
        toggle("Ask before emergency pause", "Needs your app PIN or pattern", "lkpause"); toggle("Ask before disabling", "Needs your app PIN or pattern", "lkdis")
        card("⚠️ Don’t forget it", "If the app is locked and you can’t unlock it, the only way back in is clearing Presently’s data in Android settings. That erases ALL your achievements and progress.")
        card("Brute Block exit", "Always asks for your lock when one is set.")

        label("POWER MANAGEMENT")
        val pm = getSystemService(POWER_SERVICE) as PowerManager; val ign = pm.isIgnoringBatteryOptimizations(packageName)
        val pb = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (!ign) pb.addView(Ui.btn(this, "Allow unrestricted background use") { try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:$packageName"))) } catch (e: Exception) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } })
        pb.addView(Ui.btn(this, "Open Battery Saver settings") { try { startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) } catch (e: Exception) { Power.details(this) } })
        pb.addView(Ui.btn(this, "Open auto-start manager (${Build.MANUFACTURER})") { Power.openOem(this) })
        pb.addView(Ui.btn(this, "Open Presently app info") { Power.details(this) })
        card(if (ign) "✅ Background use allowed" else "⚠️ Battery optimisation may stop the blocker", if (pm.isPowerSaveMode) "Battery Saver is ON right now and can delay blocking." else "On Samsung remove Presently from Sleeping apps. On Xiaomi/Oppo/Vivo/Realme/OnePlus turn on Auto-start and set battery to No restrictions.", null, pb)

        label("ABOUT")
        card("Offline by design", "Presently has no internet permission. Everything stays on this phone.")
    }
}
