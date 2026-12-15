package com.presently.app
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

/** 20-second breathing pause shown before a limited app opens. Open it only if you still want to. */
class PauseActivity : Activity() {
    private var bv: BreathView? = null
    override fun onCreate(b: Bundle?) { super.onCreate(b); Ui.init(this); Ui.apply(1); window.statusBarColor = Ui.P2; build() }
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); setIntent(i); build() }
    override fun onPause() { super.onPause(); bv?.stop(); Haptics.stop(this) }

    private fun build() {
        val pkg = intent.getStringExtra("pkg") ?: ""; val app = intent.getStringExtra("app") ?: "this app"; val left = intent.getLongExtra("left", 0L)
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(Ui.dp(this@PauseActivity, 28), 0, Ui.dp(this@PauseActivity, 28), 0)
            background = Ui.grad(this@PauseActivity, Ui.P1, Ui.P2, 0)
        }
        l.addView(Ui.t(this, "Take a breath", 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        l.addView(Ui.t(this, "$app has reached its daily limit. Do you really need it?", 15f, Ui.LIGHT_MINT).apply { gravity = Gravity.CENTER })
        l.addView(Ui.t(this, "$left unlock${if (left == 1L) "" else "s"} left today · 5 minutes each", 12f, Color.WHITE).apply { gravity = Gravity.CENTER; alpha = 0.7f })
        val v = BreathView(this); bv = v
        l.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@PauseActivity, 10); bottomMargin = Ui.dp(this@PauseActivity, 10) })
        val open = Ui.btn(this, "Unlock $app for 5 min") { if (!Store.useUnlock(this, pkg)) { notNow(); return@btn }; val li = packageManager.getLaunchIntentForPackage(pkg); if (li != null) startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() }
        open.visibility = View.INVISIBLE
        val no = Ui.btn(this, "Not now") { notNow() }
        l.addView(open); l.addView(no)
        setContentView(l)
        val ph = listOf(BreathView.Ph("Breathe in", 4f, 1f), BreathView.Ph("Breathe out", 6f, 0.55f))
        v.onPhase = { p -> if (Store.bool(this, "vib")) Haptics.phase(this, if (p.name.contains("in")) 0 else 2) }
        v.onDone = { open.visibility = View.VISIBLE; no.text = "Never mind" }
        v.startSec(ph, 20)
    }
    private fun notNow() {
        val now = System.currentTimeMillis()
        if (now - Store.l(this, "lastgate") > 5 * 60_000L) { Store.setL(this, "lastgate", now); Store.block(this) }   // reward the urge you resisted, at most every 5 min
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish()
    }
    @Deprecated("") override fun onBackPressed() = notNow()
}
