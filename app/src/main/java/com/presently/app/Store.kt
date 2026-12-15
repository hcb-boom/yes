package com.presently.app
import android.content.Context
import java.util.TimeZone

object Store {
    private fun p(c: Context) = c.getSharedPreferences("presently", Context.MODE_PRIVATE)
    fun i(c: Context, k: String) = p(c).getInt(k, 0)
    fun inc(c: Context, k: String, by: Int = 1) = p(c).edit().putInt(k, i(c, k) + by).apply()

    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", emptySet())!!.toSet()
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", s).apply()
    fun limit(c: Context, pkg: String) = p(c).getInt("lim_$pkg", 0)
    fun setLimit(c: Context, pkg: String, m: Int) = p(c).edit().putInt("lim_$pkg", m).apply()

    fun enabled(c: Context) = p(c).getBoolean("on", true)
    fun setEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("on", v).apply()
    fun pausedUntil(c: Context) = p(c).getLong("pause", 0L)
    fun setPausedUntil(c: Context, t: Long) = p(c).edit().putLong("pause", t).apply()

    fun focusUntil(c: Context) = p(c).getLong("focus", 0L)
    private fun fz(c: Context) = p(c).getLong("fz", 0L)
    private fun fzEnd(c: Context) = p(c).getLong("fzend", 0L)
    /** When the running focus session ends. Time spent frozen (break / blocker off) is added on. */
    fun focusEnd(c: Context): Long { val u = focusUntil(c); if (u <= 0) return 0L; val z = fz(c); return if (z > 0) u + (minOf(System.currentTimeMillis(), fzEnd(c)) - z) else u }
    fun focusOn(c: Context) = focusUntil(c) > 0 && System.currentTimeMillis() < focusEnd(c)
    fun focusLeftMs(c: Context) = maxOf(0L, focusEnd(c) - System.currentTimeMillis())
    fun onBreak(c: Context) = focusOn(c) && fz(c) > 0 && System.currentTimeMillis() < fzEnd(c)
    fun stalled(c: Context) = onBreak(c) && fzEnd(c) > System.currentTimeMillis() + 365L * 86_400_000L
    fun breakUsed(c: Context) = i(c, "fbreak") > 0
    fun startFocus(c: Context, m: Int) { p(c).edit().putLong("focus", System.currentTimeMillis() + m * 60_000L).putInt("fdur", m).putLong("fz", 0L).putLong("fzend", 0L).putInt("fbreak", 0).putString("s_ftag", tag(c)).apply(); beginFree(c) }
    fun stopFocus(c: Context) { p(c).edit().putLong("focus", 0L).putLong("fz", 0L).putLong("fzend", 0L).apply(); endFree(c) }
    /** Freeze the focus clock until [until]. A real break counts as the session's one break. */
    fun freezeFocus(c: Context, until: Long, countBreak: Boolean = true) {
        val z = fz(c); val now = System.currentTimeMillis()
        if (z > 0) { if (now < fzEnd(c)) return; p(c).edit().putLong("focus", focusUntil(c) + (fzEnd(c) - z)).putLong("fz", 0L).putLong("fzend", 0L).apply() }
        p(c).edit().putLong("fz", System.currentTimeMillis()).putLong("fzend", until).apply(); if (countBreak) setI(c, "fbreak", 1)
    }
    fun endBreakEarly(c: Context) { if (fz(c) > 0) p(c).edit().putLong("fzend", System.currentTimeMillis()).apply() }
    fun resumeIfStalled(c: Context) { if (stalled(c)) endBreakEarly(c) }
    fun settleFocus(c: Context): Int {
        val u = focusUntil(c)
        if (u <= 0 || System.currentTimeMillis() < focusEnd(c)) return 0
        val m = i(c, "fdur"); stopFocus(c)
        inc(c, "fsess"); inc(c, "fmin", m); inc(c, "dm" + day(), m); if (m >= 60) inc(c, "f60"); win(c, focusXp(m)); Climb.event(c, "focus", m)
        return m
    }

    fun unlocked(c: Context): Set<String> = p(c).getStringSet("ach", emptySet())!!.toSet()
    fun addUnlocked(c: Context, id: String) = p(c).edit().putStringSet("ach", unlocked(c) + id).apply()

    fun day(): Int { val n = System.currentTimeMillis(); return ((n + TimeZone.getDefault().getOffset(n)) / 86_400_000L).toInt() }
    fun streakNow(c: Context) = if (i(c, "last") >= day() - 1) i(c, "streak") else 0
    private fun active(c: Context) {
        val t = day(); val l = i(c, "last"); if (l == t) return
        val old = i(c, "streak")
        if (l != t - 1 && old >= 2 && l in 1 until t - 1) p(c).edit().putInt("pstreak", old).putInt("plast", l).putInt("pday", t).apply()
        val s = if (l == t - 1) old + 1 else 1
        p(c).edit().putInt("streak", s).putInt("last", t).apply()
        if (s > i(c, "best")) p(c).edit().putInt("best", s).apply()
    }
    fun win(c: Context, xp: Int) { inc(c, "xp", xp); active(c); Climb.gain(c, xp) }
    fun block(c: Context) { inc(c, "blocks"); inc(c, "db" + day()); win(c, 5); Climb.event(c, "block", 1) }
    fun breath(c: Context) { inc(c, "breaths"); inc(c, "dr" + day()); win(c, 3) }
    // ---- 5-minute unlocks after a limit is reached (2 per app per day) ----
    fun ulockUntil(c: Context, pkg: String) = l(c, "ulu_$pkg")
    fun ulockLeft(c: Context, pkg: String) = maxOf(0, 2 - i(c, "uc" + day() + pkg))
    fun useUnlock(c: Context, pkg: String): Boolean { if (ulockLeft(c, pkg) <= 0) return false; inc(c, "uc" + day() + pkg); setL(c, "ulu_$pkg", System.currentTimeMillis() + 5 * 60_000L); return true }
    fun bool(c: Context, k: String, d: Boolean = true) = p(c).getBoolean("b_$k", d)
    fun setBool(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean("b_$k", v).apply()
    fun brute(c: Context) = bool(c, "brute", false)
    fun phrase(c: Context) = p(c).getString("phrase", "")!!
    fun startBrute(c: Context, ph: String) { p(c).edit().putString("phrase", ph).apply(); setBool(c, "brute", true); setEnabled(c, true); setPausedUntil(c, 0L); beginFree(c) }
    fun endBrute(c: Context) { setBool(c, "brute", false); endFree(c) }
    private fun hash(s: String, salt: String) = java.security.MessageDigest.getInstance("SHA-256").digest((salt + s).toByteArray()).joinToString("") { "%02x".format(it) }
    fun lockType(c: Context) = p(c).getString("ltype", "")!!
    fun setLock(c: Context, type: String, secret: String) { val salt = java.util.UUID.randomUUID().toString(); p(c).edit().putString("ltype", type).putString("lsalt", salt).putString("lhash", hash(secret, salt)).apply() }
    fun clearLock(c: Context) = p(c).edit().remove("ltype").remove("lsalt").remove("lhash").apply()
    fun checkLock(c: Context, s: String) = lockType(c) != "" && hash(s, p(c).getString("lsalt", "")!!) == p(c).getString("lhash", "")
    fun needAuth(c: Context, a: String) = lockType(c) != "" && when (a) {
        Notif.PAUSE -> bool(c, "lkpause"); Notif.DISABLE, Notif.PAUSE_LONG -> bool(c, "lkdis"); Notif.BRUTE_EXIT, "LOCK_EDIT" -> true; else -> false }
    fun pauseLimit(c: Context) = p(c).getInt("plimit", 3)
    fun setPauseLimit(c: Context, n: Int) = p(c).edit().putInt("plimit", n).apply()
    fun pausesUsed(c: Context) = i(c, "pd" + day())
    fun pausesLeft(c: Context) = maxOf(0, pauseLimit(c) - pausesUsed(c))
    fun usePause(c: Context): Boolean { if (pausesLeft(c) <= 0) return false; inc(c, "pd" + day()); return true }
    fun hist(c: Context, pre: String, ago: Int) = i(c, pre + (day() - ago))

    fun setL(c: Context, k: String, v: Long) = p(c).edit().putLong(k, v).apply()

    // ---- streak rescue: pay XP (maybe even a level) to keep a broken streak ----
    class Lost(val streak: Int, val missed: Int, val cost: Int)
    fun lostStreak(c: Context): Lost? {
        val t = day()
        val (s, l) = if (i(c, "pstreak") > 0 && i(c, "pday") == t) i(c, "pstreak") to i(c, "plast")
            else if (i(c, "streak") >= 2 && i(c, "last") in 1 until t - 1) i(c, "streak") to i(c, "last") else return null
        if (s < 2) return null
        val missed = (t - 1) - l
        return Lost(s, missed, 200 + 50 * s + 150 * missed)
    }
    fun restoreStreak(c: Context): Boolean {
        val lost = lostStreak(c) ?: return false; val xp = i(c, "xp"); if (xp < lost.cost) return false
        val t = day(); val activeToday = i(c, "last") == t
        val ns = if (activeToday) lost.streak + 1 else lost.streak
        p(c).edit().putInt("xp", xp - lost.cost).putInt("streak", ns).putInt("last", if (activeToday) t else t - 1).putInt("pstreak", 0).apply()
        if (ns > i(c, "best")) setI(c, "best", ns)
        return true
    }
    fun forgetStreak(c: Context) { setI(c, "pstreak", 0); if (i(c, "last") < day() - 1) setI(c, "streak", 0) }

    // ---- auto-block schedule ----
    fun schOn(c: Context) = bool(c, "schon", false)
    fun schDays(c: Context) = p(c).getInt("sch_days", 62)   // bit 0 = Sunday ... bit 6 = Saturday; default Mon-Fri
    fun schStart(c: Context) = p(c).getInt("sch_s", 9 * 60)
    fun schEnd(c: Context) = p(c).getInt("sch_e", 17 * 60)
    fun fmtTime(m: Int) = "%02d:%02d".format(m / 60, m % 60)
    fun schActive(c: Context): Boolean {
        if (!schOn(c)) return false
        val cal = java.util.Calendar.getInstance(); val dow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        val m = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val s = schStart(c); val e = schEnd(c); val days = schDays(c)
        fun has(d: Int) = (days shr ((d + 7) % 7)) and 1 == 1
        return if (s == e) false else if (s < e) has(dow) && m in s until e else (has(dow) && m >= s) || (has(dow - 1) && m < e)
    }

    // ---- focus tags (optional intention for a session) ----
    private val defTags = listOf("📚 Study", "💼 Work")
    fun tags(c: Context): List<String> = if (!p(c).contains("s_tags")) defTags else str(c, "tags").split("\n").filter { it.isNotBlank() }
    fun setTags(c: Context, l: List<String>) = setStr(c, "tags", l.joinToString("\n"))
    fun pins(c: Context): List<String> { val t = tags(c); return if (!p(c).contains("s_pins")) t.take(3) else str(c, "pins").split("\n").filter { it in t }.take(3) }
    fun setPins(c: Context, l: List<String>) = setStr(c, "pins", l.joinToString("\n"))
    fun tag(c: Context): String = str(c, "tag").let { if (it in tags(c)) it else "" }
    fun focusTag(c: Context): String = if (focusOn(c)) str(c, "ftag") else ""

    fun setI(c: Context, k: String, v: Int) = p(c).edit().putInt(k, v).apply()
    fun num(c: Context, k: String, d: Int) = p(c).getInt("n_$k", d)
    fun setNum(c: Context, k: String, v: Int) = p(c).edit().putInt("n_$k", v).apply()
    fun l(c: Context, k: String) = p(c).getLong(k, 0L)
    fun use(c: Context, pkg: String) = l(c, "u" + day() + pkg)
    fun addUse(c: Context, pkg: String, ms: Long) { if (ms in 1..600_000L) p(c).edit().putLong("u" + day() + pkg, use(c, pkg) + ms).apply() }
    fun themeMode(c: Context) = i(c, "theme")
    fun setTheme(c: Context, v: Int) = p(c).edit().putInt("theme", v).apply()
    fun level(c: Context) = 1 + Math.sqrt(i(c, "xp") / 50.0).toInt()
    fun musicFiles(c: Context): List<Pair<String, String>> = p(c).getString("music", "")!!.split("\n").filter { it.isNotBlank() }.map { val s = it.split("\t"); s[0] to (s.getOrNull(1) ?: "Track") }
    fun addMusic(c: Context, uri: String, name: String) { if (musicFiles(c).none { it.first == uri }) p(c).edit().putString("music", p(c).getString("music", "") + uri + "\t" + name.replace("\n", " ") + "\n").apply() }
    fun clearMusic(c: Context) = p(c).edit().remove("music").apply()
    fun str(c: Context, k: String) = p(c).getString("s_$k", "")!!
    fun setStr(c: Context, k: String, v: String) = p(c).edit().putString("s_$k", v).apply()
    fun coll(c: Context): Set<String> = p(c).getStringSet("coll", emptySet())!!.toSet()
    fun addColl(c: Context, id: String) = p(c).edit().putStringSet("coll", coll(c) + id).apply()
    fun tracks(c: Context): Set<Int> = setOf(0, 1, 2, 3) + p(c).getStringSet("tracks", emptySet())!!.map { it.toInt() }
    fun unlockTrack(c: Context, i: Int) = p(c).edit().putStringSet("tracks", (tracks(c) + i).map { it.toString() }.toSet()).apply()
    fun focusXp(m: Int) = m * 6 + 40
    fun free(c: Context): Set<String> = p(c).getStringSet("free", emptySet())!!.toSet()
    fun setFree(c: Context, s: Set<String>) = p(c).edit().putStringSet("free", s).apply()
    fun sessionFree(c: Context): Set<String> = p(c).getStringSet("fsfree", emptySet())!!.toSet()
    fun pendFree(c: Context): Set<String> = p(c).getStringSet("pendfree", emptySet())!!.toSet()
    fun clearPend(c: Context) = p(c).edit().remove("pendfree").apply()
    /** Free apps stay usable during a focus or brute session, unless their daily timer has already run out. */
    fun beginFree(c: Context) {
        val bl = blocked(c)
        val ok = free(c).filter { k -> val lim = limit(c, k); !(k in bl && lim > 0 && Usage.usedMs(c, k) >= lim * 60_000L) }.toSet()
        p(c).edit().putStringSet("fsfree", ok).apply()
    }
    fun endFree(c: Context) { val s = sessionFree(c); if (s.isNotEmpty()) p(c).edit().putStringSet("pendfree", pendFree(c) + s).remove("fsfree").apply() }
}
