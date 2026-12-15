package com.presently.app
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar

object Usage {
    private var cacheAt = 0L; private var cache: Map<String, Long> = emptyMap(); private var cacheAny = false
    /** Foreground time per app since local midnight, built from the real foreground/background events.
     *  Screen-off closes every open interval, so a phone left on an app never keeps counting. */
    private fun today(c: Context): Map<String, Long> {
        val now = System.currentTimeMillis()
        if (now - cacheAt < 2500L) return cache
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val total = HashMap<String, Long>(); val open = HashMap<String, Long>(); var any = false
        try {
            val ev = (c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(cal.timeInMillis, now); val e = UsageEvents.Event()
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e); any = true
                when (e.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> if (!open.containsKey(e.packageName)) open[e.packageName] = e.timeStamp
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> open.remove(e.packageName)?.let { total[e.packageName] = (total[e.packageName] ?: 0L) + (e.timeStamp - it) }
                    16 -> { for ((p, t) in open) total[p] = (total[p] ?: 0L) + (e.timeStamp - t); open.clear() }   // SCREEN_NON_INTERACTIVE
                }
            }
            val pm = c.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (pm.isInteractive) for ((p, t) in open) total[p] = (total[p] ?: 0L) + minOf(now - t, 4L * 3600_000L)
        } catch (ex: Exception) {}
        cache = total; cacheAny = any; cacheAt = now; return total
    }
    /** App in front right now according to the system, or "" (used to recover after the screen was off). */
    fun topApp(c: Context): String {
        val now = System.currentTimeMillis(); var fg = ""
        try {
            val ev = (c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(now - 3L * 3600_000L, now); val e = UsageEvents.Event()
            while (ev.hasNextEvent()) { ev.getNextEvent(e)
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) fg = e.packageName
                else if ((e.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND && e.packageName == fg) || e.eventType == 16) fg = "" }
        } catch (ex: Exception) {}
        return fg
    }
    fun usedMs(c: Context, pkg: String): Long {
        val m = today(c)
        return if (cacheAny) m[pkg] ?: 0L else Store.use(c, pkg)   // no usage access yet: fall back to Presently's own count
    }
}
