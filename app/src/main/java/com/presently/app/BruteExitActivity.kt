package com.presently.app
import android.app.Activity
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*

class BruteExitActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var words: List<String>
    private var shown = 1; private var next = 5
    private lateinit var phraseV: TextView; private lateinit var timerV: TextView

    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim().replace(Regex("\\s+"), " ")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Ui.init(this); window.statusBarColor = Ui.DARK_GREEN
        if (!Store.brute(this)) { finish(); return }
        words = Store.phrase(this).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val sv = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        val c = Ui.box(this); c.layoutParams = FrameLayout.LayoutParams(-1, -2).apply { setMargins(32, 64, 32, 32) }
        c.addView(Ui.t(this, "🔓 Exit Brute Block", 22f, Ui.INK, true))
        c.addView(Ui.t(this, "Type the phrase exactly. One new word is revealed every 5 seconds. Capitals and punctuation don’t matter.", 13f, Ui.MUTE))
        phraseV = Ui.t(this, "", 17f, Ui.GREEN, true); c.addView(phraseV)
        timerV = Ui.t(this, "", 14f, Ui.AMBER, true); c.addView(timerV)
        val input = EditText(this).apply {
            hint = "Type the phrase here…"; setHintTextColor(Ui.MUTE); setTextColor(Ui.INK); minLines = 3
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isLongClickable = false
            customSelectionActionModeCallback = object : ActionMode.Callback {
                override fun onCreateActionMode(m: ActionMode?, menu: Menu?) = false
                override fun onPrepareActionMode(m: ActionMode?, menu: Menu?) = false
                override fun onActionItemClicked(m: ActionMode?, i: MenuItem?) = false
                override fun onDestroyActionMode(m: ActionMode?) {}
            }
        }
        c.addView(input)
        c.addView(Ui.btn(this, "Unlock and end Brute Block") {
            if (norm(input.text.toString()) == norm(Store.phrase(this))) {
                Store.endBrute(this); Sfx.bad(this); Notif.show(this)
                Toast.makeText(this, "Brute Block ended", Toast.LENGTH_LONG).show(); finish()
            } else Toast.makeText(this, "Doesn’t match yet. Keep going or stay locked in.", Toast.LENGTH_SHORT).show()
        })
        c.addView(Ui.btn(this, "Stay locked in 💪") { finish() })
        sv.addView(c); setContentView(sv)
        render(); h.postDelayed(object : Runnable { override fun run() {
            if (shown < words.size) { next--; if (next <= 0) { shown++; next = 5 } }
            render(); h.postDelayed(this, 1000)
        } }, 1000)
    }
    private fun render() {
        phraseV.text = words.mapIndexed { i, w -> if (i < shown) w else "•".repeat(minOf(w.length, 6)) }.joinToString(" ")
        if (shown < words.size) {
            val left = (words.size - shown - 1) * 5 + next
            timerV.text = "⏳ Next word in ${next}s  ·  Word $shown/${words.size}  ·  Full phrase in %d:%02d".format(left / 60, left % 60)
        } else timerV.text = "✅ All ${words.size} words revealed. Type it to exit."
    }
    override fun onDestroy() { super.onDestroy(); h.removeCallbacksAndMessages(null) }
}
