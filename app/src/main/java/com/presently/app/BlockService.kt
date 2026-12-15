package com.presently.app
import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import java.util.Calendar

/** The app the person just approved after the breathing pause. Cleared as soon as they switch to something else. */
object Gate { @Volatile var ok = ""; @Volatile var at = 0L }

class BlockService : AccessibilityService() {
    private val h = Handler(Looper.getMainLooper())
    private var cur = ""; private var curStart = 0L; private var lastRemind = 0L; private var lastBlock = 0L
    private val tick = object : Runnable { override fun run() { try { poll() } catch (e: Exception) {}; h.postDelayed(this, 4000) } }

    override fun onServiceConnected() { Store.resumeIfStalled(this); Notif.show(this); h.removeCallbacks(tick); h.post(tick) }
    override fun onUnbind(i: Intent?): Boolean { if (Store.focusOn(this)) Store.freezeFocus(this, Long.MAX_VALUE / 4, false); h.removeCallbacks(tick); return super.onUnbind(i) }
    override fun onInterrupt() {}

    private fun ignored(p: String) = p.contains("systemui") || p.contains("inputmethod") || p.contains("keyboard")
    private fun switchTo(pkg: String) {
        val now = System.currentTimeMillis()
        if (cur.isNotEmpty()) Store.addUse(this, cur, now - curStart)
        if (pkg.isNotEmpty() && pkg != Gate.ok && now - Gate.at > 4000L) Gate.ok = ""
        cur = pkg; curStart = now; lastRemind = 0L
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) { switchTo(""); return }
        if (ignored(pkg)) return
        val fresh = pkg != cur
        if (fresh) switchTo(pkg)
        evaluate(pkg, fresh)
    }

    /** Every 4s: bank usage time, double-check who is in front (fallback if an event was missed), re-check limits. */
    private fun poll() {
        val now = System.currentTimeMillis()
        val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
        if (!pm.isInteractive) { if (cur.isNotEmpty()) switchTo(""); return }          // screen off: nothing is being used
        if (cur.isNotEmpty()) { Store.addUse(this, cur, now - curStart); curStart = now }
        else { val top = Usage.topApp(this); if (top.isNotEmpty() && top != packageName && !ignored(top)) { switchTo(top); evaluate(top, false); return } }
        var fresh = false
        try {
            val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
            val ev = usm.queryEvents(now - 8000, now); val e = UsageEvents.Event(); var fg = ""
            while (ev.hasNextEvent()) { ev.getNextEvent(e); if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) fg = e.packageName }
            if (fg.isNotEmpty() && fg != packageName && !ignored(fg) && fg != cur) { switchTo(fg); fresh = true }
        } catch (e: Exception) {}
        if (cur.isNotEmpty()) evaluate(cur, fresh)
    }

    private fun usm(pkg: String): Long {
        val m = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        return m.queryAndAggregateUsageStats(c.timeInMillis, System.currentTimeMillis())[pkg]?.totalTimeInForeground ?: 0L
    }
    private fun label(pkg: String) = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }

    private fun evaluate(pkg: String, fresh: Boolean) {
        if (pkg !in Store.blocked(this)) return
        if ((Store.brute(this) || Store.focusOn(this)) && pkg in Store.sessionFree(this)) return
        val brute = Store.brute(this); val now = System.currentTimeMillis()
        if (!brute && (!Store.enabled(this) || now < Store.pausedUntil(this))) return
        val lim = Store.limit(this, pkg)
        val used = Usage.usedMs(this, pkg)
        val why = when {
            brute -> "Brute Block is on."
            Store.focusOn(this) -> "Focus session is running."
            Store.schActive(this) && pkg !in Store.free(this) -> "Auto-block schedule is on until ${Store.fmtTime(Store.schEnd(this))}."
            lim == 0 -> "You chose to keep this app blocked."
            else -> null
        }
        var reason = why
        if (reason == null) {
            if (lim > 0 && used >= lim * 60_000L) {
                if (now < Store.ulockUntil(this, pkg)) return                      // inside a 5-minute unlock
                if (Store.bool(this, "pausegate") && Store.ulockLeft(this, pkg) > 0) {
                    if (now - lastBlock < 1500) return
                    lastBlock = now
                    startActivity(Intent(this, PauseActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                        .putExtra("pkg", pkg).putExtra("app", label(pkg)).putExtra("left", Store.ulockLeft(this, pkg).toLong()))
                    return
                }
                reason = "Daily limit of $lim min reached." + if (Store.bool(this, "pausegate")) " Both of today’s 5-minute unlocks are used." else ""
            } else { if (lim > 0 && Store.bool(this, "remindon")) remind(pkg, lim, used, fresh); return }
        }
        if (now - lastBlock < 1500) return
        lastBlock = now
        Store.block(this)
        startActivity(Intent(this, BlockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra("why", reason).putExtra("app", label(pkg)))
    }

    private fun remind(pkg: String, lim: Int, used: Long, fresh: Boolean) {
        val now = System.currentTimeMillis()
        if (!fresh && now - lastRemind < Store.num(this, "remind", 5) * 60_000L) return
        lastRemind = now
        val left = maxOf(0L, lim * 60_000L - used) / 60_000L
        Notif.remind(this, "⏳ ${label(pkg)}: $left min left today", "Daily limit is $lim min. Stay intentional.")
    }
}
