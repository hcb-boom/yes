package com.presently.app
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*

class AuthActivity : Activity() {
    private lateinit var act: String
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Ui.init(this); Ui.apply(5); window.statusBarColor = Ui.P2
        act = intent.getStringExtra("act") ?: run { finish(); return }
        if (!Store.needAuth(this, act)) { done(); return }
        val root = LinearLayout(this).apply { gravity = Gravity.CENTER; setBackgroundColor(Ui.BG); setPadding(40, 40, 40, 40) }
        val c = Ui.box(this); c.gravity = Gravity.CENTER_HORIZONTAL
        c.addView(Ui.t(this, "🔐 Unlock Presently", 22f, Ui.INK, true))
        if (Store.lockType(this) == "pin") {
            c.addView(Ui.t(this, "Enter your app PIN", 14f, Ui.MUTE))
            val e = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; setTextColor(Ui.INK); gravity = Gravity.CENTER; textSize = 22f }
            c.addView(e); c.addView(Ui.btn(this, "Unlock") { verify(e.text.toString()) { e.text.clear() } })
        } else {
            c.addView(Ui.t(this, "Draw your pattern", 14f, Ui.MUTE))
            c.addView(PatternView(this) { s -> verify(s) {} }.also { pv -> pv.postDelayed({ }, 0) })
        }
        c.addView(Ui.t(this, "Forgot it? The only way back in is clearing Presently’s data in Android settings, which erases all your achievements.", 11f, Ui.MUTE))
        c.addView(Ui.btn(this, "Cancel") { finish() })
        root.addView(c, LinearLayout.LayoutParams(-1, -2)); setContentView(root)
    }
    private fun verify(s: String, bad: () -> Unit) { if (Store.checkLock(this, s)) done() else { Toast.makeText(this, "Wrong, try again", Toast.LENGTH_SHORT).show(); bad() } }
    private fun done() {
        when (act) {
            Notif.BRUTE_EXIT -> startActivity(Intent(this, BruteExitActivity::class.java))
            "LOCK_EDIT" -> setResult(RESULT_OK)
            Notif.PAUSE_LONG -> Actions.pauseFor(this, intent.getIntExtra("mins", 15))
            else -> Actions.run(this, act)
        }
        finish()
    }
}
