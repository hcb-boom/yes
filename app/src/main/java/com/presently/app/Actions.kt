package com.presently.app
import android.content.Context
import android.os.Handler
import android.os.Looper

object Actions {
    fun pauseFor(c: Context, mins: Int) {
        if (Store.brute(c) || Store.focusOn(c)) return
        Store.setPausedUntil(c, System.currentTimeMillis() + mins * 60_000L); Sfx.bad(c)
        val app = c.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({ Notif.show(app) }, mins * 60_000L + 1000L)
        Notif.show(c)
    }
    fun run(c: Context, a: String) {
        val brute = Store.brute(c); val focus = Store.focusOn(c)
        when (a) {
            Notif.PAUSE -> if (!brute && !(focus && Store.breakUsed(c)) && Store.usePause(c)) {
                val end = System.currentTimeMillis() + 120_000L
                Store.setPausedUntil(c, end); if (focus) Store.freezeFocus(c, end); Sfx.bad(c)
                val app = c.applicationContext
                Handler(Looper.getMainLooper()).postDelayed({ Notif.show(app) }, 121_000L)
            }
            Notif.RESUME -> if (!brute) { Store.setPausedUntil(c, 0L); Store.endBreakEarly(c) }
            Notif.DISABLE -> if (!brute && !focus) { Store.setEnabled(c, false); Sfx.bad(c) }
            Notif.ENABLE -> { Store.setEnabled(c, true); Store.setPausedUntil(c, 0L) }
        }
        Notif.show(c)
    }
}
