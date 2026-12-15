package com.presently.app
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.animation.OvershootInterpolator
import android.widget.*

class BlockActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); Ui.init(this); window.statusBarColor = Ui.P2; build() }
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); setIntent(i); build() }

    private fun build() {
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(Ui.dp(this@BlockActivity, 32), 0, Ui.dp(this@BlockActivity, 32), 0)
            background = Ui.grad(this@BlockActivity, Ui.P1, Ui.P2, 0)
        }
        val e = ImageView(this).apply { setImageResource(resources.getIdentifier("logo", "drawable", packageName)); scaleX = 0f; scaleY = 0f }
        l.addView(e, LinearLayout.LayoutParams(Ui.dp(this@BlockActivity, 112), Ui.dp(this@BlockActivity, 112)).apply { bottomMargin = Ui.dp(this@BlockActivity, 10) })
        l.addView(Ui.t(this, "You just beat the urge!", 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        val app = intent.getStringExtra("app"); if (app != null) l.addView(Ui.t(this, "$app is blocked", 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        l.addView(Ui.t(this, intent.getStringExtra("why") ?: "", 14f, Ui.LIGHT_MINT).apply { gravity = Gravity.CENTER })
        val ft = Store.focusTag(this); if (ft.isNotEmpty()) l.addView(Ui.t(this, "🎯 You’re focusing on: $ft", 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER; alpha = 0.85f })
        if (Store.bool(this, "bquote")) l.addView(Ui.t(this, "\n“" + Quotes.random() + "”\n", 18f, Color.WHITE).apply { gravity = Gravity.CENTER })
        l.addView(Ui.t(this, "+5 XP  ·  🔥 ${Store.streakNow(this)} day streak  ·  🛑 ${Store.i(this, "blocks")} blocks", 14f, Ui.GOLD, true).apply { gravity = Gravity.CENTER })
        val new = Ach.check(this)
        if (new.isNotEmpty()) l.addView(Ui.t(this, "\n🏆 Unlocked: " + new.joinToString { it.emoji + " " + it.title }, 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        l.addView(Button(this).apply {
            text = "Back to home"; isAllCaps = false; setTextColor(Ui.P2); background = Ui.shape(this@BlockActivity, Color.WHITE, 16); stateListAnimator = null
            setOnClickListener { home() }
            layoutParams = LinearLayout.LayoutParams(-1, Ui.dp(this@BlockActivity, 52)).apply { topMargin = Ui.dp(this@BlockActivity, 24) }
        })
        setContentView(l)
        e.animate().scaleX(1f).scaleY(1f).setDuration(700).setInterpolator(OvershootInterpolator(3f)).start()
    }
    private fun home() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
    @Deprecated("") override fun onBackPressed() = home()
}
