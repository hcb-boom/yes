package com.presently.app
import android.content.Context

/** Summit Climb: 10 mountains in the Skyfall Range. 1 XP = 1 metre on the main path; side branches give collectibles and music. */
object Climb {
    val names = listOf("Kestrel Hill", "Pine Hollow", "Mistral Peak", "Amber Crest", "Glacier Tooth", "Thunder Spire", "Frost Crown", "Ember Horn", "Cloudbreaker", "Mount Eternal")
    val targets = intArrayOf(1000, 1500, 2000, 2600, 3200, 4000, 4800, 5700, 6700, 8000)
    val cum = IntArray(10).also { var s = 0; for (i in 0 until 10) { s += targets[i]; it[i] = s } }
    val emoji = listOf("⛰️", "🏔️", "🗻", "🌄", "🌋", "🏞️", "❄️", "🔥", "☁️", "👑")
    val themeNames = listOf("Focus Trail", "Mind Gym", "Zen Path", "Iron Will", "Gamer’s Pass", "Wild Explorer")
    val themeEmoji = listOf("⏱️", "🧠", "🌬️", "⛏️", "🎮", "🧭")
    private val items = listOf(
        listOf("🧭 Compass", "🔦 Headlamp", "🥾 Hiking Boots", "🧤 Gloves", "⛺ Tent", "🗺️ Trail Map", "⛓️ Chain Rope", "🍲 Camp Stove", "⌚ Altimeter", "🎒 Summit Pack"),
        listOf("🧩 Puzzle Cube", "📐 Set Square", "🧮 Abacus", "🎲 Dice", "♟️ Chess Knight", "🔢 Number Stone", "📏 Ruler", "💰 Lucky Purse", "🎯 Dartboard", "🏅 Brain Medal"),
        listOf("🌸 Blossom", "🍃 Wind Leaf", "🔘 Calm Pebble", "🕯️ Candle", "🕊️ Dove Feather", "🌙 Moon Charm", "🔔 Singing Bowl", "🍵 Mountain Tea", "🌿 Moss", "☯️ Zen Stone"),
        listOf("⛏️ Pickaxe", "🔱 Trident", "🛡️ Shield", "⚔️ Blade", "🔨 Hammer", "🧱 Stone Block", "⛑️ Helmet", "⚙️ Gear", "🔩 Bolt", "⚒️ Anvil"),
        listOf("🎮 Game Pad", "🐍 Snake Charm", "👾 Pixel Alien", "🕹️ Joystick", "🏆 Trophy", "🎧 Headset", "💾 Save Disk", "🔋 Power Cell", "🚀 Rocket", "📟 Retro Pager"),
        listOf("🦅 Eagle Feather", "🐐 Ibex Horn", "🦌 Antler", "🐻 Bear Claw", "🦉 Owl Eye", "🐇 Hare Foot", "🦊 Fox Tail", "🐺 Wolf Fang", "🐆 Leopard Spot", "🐉 Dragon Scale"))

    class T(val type: String, val target: Int) {
        fun label() = when (type) {
            "focus" -> "Finish a focus session of $target+ min"; "math" -> "Score $target+ in Math Sprint"; "snake" -> "Score $target+ in Snake"
            "flow" -> "Clear a Flow level"; "block" -> "Block $target urges"; else -> "Do the ${listOf("Calm down", "Focus", "Balance")[target]} breathing exercise" }
    }
    class Coll(val id: String, val emoji: String, val name: String, val desc: String)
    class Br(val m: Int, val k: Int, val theme: Int, val at: Float, val tasks: List<T>, val reward: Coll, val meters: Int, val track: Int) {
        val id: String get() = "b${m}_$k"; val title: String get() = themeNames[theme]
    }
    private fun trackFor(m: Int, t: Int) = when (m to t) { 1 to 1 -> 4; 2 to 2 -> 5; 3 to 3 -> 6; 4 to 4 -> 7; 6 to 0 -> 8; 8 to 2 -> 9; else -> -1 }
    private fun gen(m: Int): List<Br> {
        val n = 4 + m % 3; val f = minOf(10 + 5 * m, 60); val s = 6 + m; val t = 4 + (m * 3) / 2; val b = 4 + 2 * m
        return (0 until n).map { k ->
            val th = (m + k) % 6
            val tasks = when (th) {
                0 -> listOf(T("focus", f), T("math", s), T("focus", f + 10))
                1 -> listOf(T("math", s), T("snake", t), T("flow", 1))
                2 -> listOf(T("breathe", 0), T("breathe", 1), T("focus", f))
                3 -> listOf(T("block", b), T("focus", f), T("block", b * 2))
                4 -> listOf(T("snake", t), T("math", s), T("flow", 1), T("snake", t + 5))
                else -> listOf(T("breathe", 2), T("snake", t), T("focus", f), T("block", b))
            }
            val it = items[th][m]
            Br(m, k, th, (k + 1f) / (n + 1), tasks, Coll("c${m}_$th", it.substringBefore(' '), it.substringAfter(' '), "From the ${themeNames[th]} on ${names[m]}"), 150 + 60 * m, trackFor(m, th))
        }
    }
    val all: List<List<Br>> = (0 until 10).map { gen(it) }
    fun mountainColl(i: Int) = Coll("m$i", emoji[i], names[i], "Summit of ${names[i]} reached (${targets[i]} m)")
    fun pieceColl(i: Int) = Coll("p$i", "🧩", "Puzzle piece ${i + 1}", "Part of the Aurora Summit background")
    val rangeColl = Coll("range", "🌌", "Skyfall Range", "You climbed all 10 mountains")

    // Each mountain keeps its own metres ("mm<i>"). XP goes to the mountain you chose to climb; you can switch any time.
    private fun migrate(c: Context) {
        if (Store.i(c, "mmv") == 1) return
        var rest = Store.i(c, "meters")
        for (i in 0 until 10) { val v = minOf(rest, targets[i]); Store.setI(c, "mm$i", v); rest -= v }
        Store.setI(c, "mmv", 1)
    }
    fun mm(c: Context, m: Int): Int { migrate(c); return Store.i(c, "mm$m") }
    fun meters(c: Context) = (0 until 10).sumOf { minOf(mm(c, it), targets[it]) }
    fun done(c: Context, m: Int) = "m$m" in Store.coll(c)
    /** The mountain that currently receives your XP. */
    fun current(c: Context): Int { val s = Store.i(c, "csel").coerceIn(0, 9); return if (!done(c, s)) s else (0 until 10).firstOrNull { !done(c, it) } ?: 9 }
    fun select(c: Context, m: Int) { if (m in 0..9 && !done(c, m)) Store.setI(c, "csel", m) }
    fun local(c: Context, m: Int): Int = mm(c, m).coerceIn(0, targets[m])
    fun progress(c: Context, b: Br) = Store.i(c, "bp_${b.id}")
    fun unlocked(c: Context, b: Br) = local(c, b.m) >= (b.at * targets[b.m]).toInt()
    /** Only the mountain you are climbing, or one you already summited, can advance its branches. */
    private fun live(c: Context, m: Int) = m == current(c) || done(c, m)
    /** 0 locked, 1 active, 2 done */
    fun state(c: Context, b: Br) = if (progress(c, b) >= b.tasks.size) 2 else if (unlocked(c, b)) 1 else 0
    fun trackHint(i: Int): String { for (l in all) for (b in l) if (b.track == i) return "Finish ${b.title} on ${names[b.m]}"; return "Keep climbing" }

    private fun news(c: Context, s: String) = Store.setStr(c, "news", Store.str(c, "news") + s + "\n")
    fun pop(c: Context): List<String> { val l = Store.str(c, "news").split("\n").filter { it.isNotBlank() }; if (l.isNotEmpty()) Store.setStr(c, "news", ""); return l }
    private fun grant(c: Context, x: Coll) { if (x.id !in Store.coll(c)) Store.addColl(c, x.id) }

    fun gain(c: Context, xp: Int) {
        migrate(c); if ((0 until 10).all { done(c, it) }) return
        val m = current(c); Store.setI(c, "mm$m", Store.i(c, "mm$m") + xp); sync(c)
    }
    fun sync(c: Context) {
        migrate(c)
        for (i in 0 until 10) if (!done(c, i) && mm(c, i) >= targets[i]) {
            grant(c, mountainColl(i)); grant(c, pieceColl(i))
            news(c, "🏔️ SUMMIT! You reached the top of ${names[i]}. You collected the mountain, its background and puzzle piece ${i + 1}/10.")
            if ((0 until 10).any { !done(c, it) }) news(c, "➡️ Choose your next mountain in the Climb tab.")
        }
        if (done(c, 9) && (0 until 10).all { done(c, it) } && "range" !in Store.coll(c)) { grant(c, rangeColl); news(c, "🌌 RANGE COMPLETE! The Aurora Summit wallpaper is yours.") }
    }
    fun event(c: Context, type: String, value: Int) {
        var any = false
        for (m in 0 until 10) { if (!live(c, m)) continue; for (b in all[m]) {
            if (!unlocked(c, b)) continue
            val idx = progress(c, b); if (idx >= b.tasks.size) continue
            val t = b.tasks[idx]; if (t.type != type) continue
            val ok = when (type) {
                "block" -> { val n = Store.i(c, "bc_${b.id}") + value; Store.setI(c, "bc_${b.id}", n); n >= t.target }
                "breathe" -> value == t.target
                else -> value >= t.target }
            if (!ok) continue
            Store.setI(c, "bp_${b.id}", idx + 1); Store.setI(c, "bc_${b.id}", 0); any = true
            if (idx + 1 >= b.tasks.size) finish(c, b) else news(c, "✅ ${b.title} (${names[m]}): ${t.label()}. Next: ${b.tasks[idx + 1].label()}")
        } }
        if (any) sync(c)
    }
    private fun finish(c: Context, b: Br) {
        grant(c, b.reward); Store.setI(c, "mm${b.m}", Store.i(c, "mm${b.m}") + b.meters)
        news(c, "🎒 Branch complete! ${b.reward.emoji} ${b.reward.name} collected, +${b.meters} m")
        if (b.track >= 0 && b.track !in Store.tracks(c)) { Store.unlockTrack(c, b.track); news(c, "🎵 New focus music unlocked: ${Music.builtIn[b.track]}") }
    }
}
