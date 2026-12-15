package com.presently.app
import android.content.Context

/** angle: 0=east, 90=south, 180=west, 270=north (y grows downward). dist in tree units. */
class A(val id: String, val emoji: String, val title: String, val desc: String, val parent: String?, val angle: Int, val dist: Float, val ok: (Context) -> Boolean)

object Ach {
    private fun i(c: Context, k: String) = Store.i(c, k)
    val all = listOf(
        A("root", "🌱", "The Journey", "You opened Presently", null, 0, 0f) { true },
        // East: blocking
        A("first", "🛑", "First Stop", "Block your first scroll", "root", 0, 1f) { i(it, "blocks") >= 1 },
        A("b10", "🧱", "Wall Builder", "Block 10 urges", "first", 0, 2f) { i(it, "blocks") >= 10 },
        A("b50", "🏰", "Fortress", "Block 50 urges", "b10", 0, 3f) { i(it, "blocks") >= 50 },
        A("b100", "🛡️", "Unbreakable", "Block 100 urges", "b50", 0, 4f) { i(it, "blocks") >= 100 },
        A("b250", "👑", "Urge Slayer", "Block 250 urges", "b100", 0, 5f) { i(it, "blocks") >= 250 },
        // North: focus
        A("f1", "⏱️", "In the Zone", "Finish a focus session", "root", 270, 1f) { i(it, "fsess") >= 1 },
        A("f5", "🎯", "Deep Worker", "Finish 5 focus sessions", "f1", 270, 2f) { i(it, "fsess") >= 5 },
        A("m100", "💎", "100 Minutes", "Focus 100 minutes in total", "f5", 270, 3f) { i(it, "fmin") >= 100 },
        A("f25", "🔥", "Locked In", "Finish 25 focus sessions", "m100", 270, 4f) { i(it, "fsess") >= 25 },
        A("m500", "🏆", "Monk Mode", "Focus 500 minutes in total", "f25", 270, 5f) { i(it, "fmin") >= 500 },
        A("long60", "⌛", "Marathon", "Finish a 60 minute session", "f1", 250, 2.2f) { i(it, "f60") >= 1 },
        // West: breathing
        A("br1", "🌬️", "First Breath", "Finish a breathing session", "root", 180, 1f) { i(it, "breaths") >= 1 },
        A("br10", "🧘", "Zen Mode", "Finish 10 breathing sessions", "br1", 180, 2f) { i(it, "breaths") >= 10 },
        A("br25", "🕉️", "Inner Peace", "Finish 25 breathing sessions", "br10", 180, 3f) { i(it, "breaths") >= 25 },
        A("ex3", "🌈", "Breath Explorer", "Try all 3 breathing exercises", "br1", 160, 2f) { i(it, "ex0") > 0 && i(it, "ex1") > 0 && i(it, "ex2") > 0 },
        // South: streaks
        A("s3", "🔥", "3-Day Streak", "Be active 3 days in a row", "root", 90, 1f) { i(it, "best") >= 3 },
        A("s7", "🌟", "Week Warrior", "7 days in a row", "s3", 90, 2f) { i(it, "best") >= 7 },
        A("s14", "💫", "Fortnight", "14 days in a row", "s7", 90, 3f) { i(it, "best") >= 14 },
        A("s30", "🌙", "Monthly Master", "30 days in a row", "s14", 90, 4f) { i(it, "best") >= 30 },
        // North-east: games
        A("g1", "🎮", "Player One", "Play a mini game", "root", 315, 1f) { i(it, "gplays") >= 1 },
        A("math10", "➗", "Quick Maths", "Score 10 in Math Sprint", "g1", 315, 2f) { i(it, "hi_math") >= 10 },
        A("snake15", "🐍", "Snake Charmer", "Score 15 in Snake", "math10", 315, 3f) { i(it, "hi_snake") >= 15 },
        A("flow5", "🧩", "Flow State", "Clear 5 Flow levels", "snake15", 315, 4f) { i(it, "hi_flow") >= 5 },
        // South-east: discipline
        A("lock", "🔐", "Self Control", "Set an app lock", "root", 45, 1f) { Store.lockType(it) != "" },
        A("brute", "🔒", "Brute Force", "Start a Brute Block", "lock", 45, 2f) { i(it, "brutes") >= 1 },
        A("lim3", "⏳", "Limit Setter", "Set daily limits on 3 apps", "brute", 45, 3f) { c -> Store.blocked(c).count { Store.limit(c, it) > 0 } >= 3 },
        // South-west: levels
        A("l3", "🌿", "Level 3", "Reach level 3", "root", 135, 1f) { Store.level(it) >= 3 },
        A("l5", "🌳", "Level 5", "Reach level 5", "l3", 135, 2f) { Store.level(it) >= 5 },
        A("l10", "🌲", "Level 10", "Reach level 10", "l5", 135, 3f) { Store.level(it) >= 10 },
        // North-west: explore
        A("theme", "🎨", "Stylist", "Change the app theme", "root", 225, 1f) { i(it, "themechg") >= 1 },
        A("music", "🎧", "Soundtrack", "Play focus music", "theme", 225, 2f) { i(it, "musicplayed") >= 1 },
        A("remind", "🔔", "Gentle Nudge", "Change the reminder time", "music", 225, 3f) { i(it, "remindset") >= 1 },
        A("b500", "🗿", "Mountain Guard", "Block 500 urges", "b250", 0, 6f) { i(it, "blocks") >= 500 },
        A("m1000", "🌠", "Focus Legend", "Focus 1000 minutes in total", "m500", 270, 6f) { i(it, "fmin") >= 1000 },
        A("f60x", "🕰️", "Hour Hero", "Finish 5 sessions of 60+ minutes", "long60", 250, 3.2f) { i(it, "f60") >= 5 },
        A("br50", "🌊", "Breath Master", "Finish 50 breathing sessions", "br25", 180, 4f) { i(it, "breaths") >= 50 },
        A("s60", "🌌", "Two Months", "60 days in a row", "s30", 90, 5f) { i(it, "best") >= 60 },
        A("gall", "🕹️", "Triple Threat", "Score in Math, Snake and Flow", "flow5", 315, 5f) { i(it, "hi_math") >= 1 && i(it, "hi_snake") >= 1 && i(it, "hi_flow") >= 1 },
        A("math20", "🧮", "Mental Maths", "Score 20 in Math Sprint", "math10", 295, 3f) { i(it, "hi_math") >= 20 },
        A("snake30", "🐲", "Anaconda", "Score 30 in Snake", "snake15", 335, 4f) { i(it, "hi_snake") >= 30 },
        A("brute3", "⛓️", "Iron Mind", "Start Brute Block 3 times", "brute", 70, 3f) { i(it, "brutes") >= 3 },
        A("l15", "🌴", "Level 15", "Reach level 15", "l10", 135, 4f) { Store.level(it) >= 15 },
        A("collector", "🎒", "Collector", "Collect 10 items", "remind", 225, 4f) { Store.coll(it).size >= 10 },
        A("summit1", "🏔️", "First Summit", "Reach the top of a mountain", "collector", 225, 5f) { Store.coll(it).count { k -> k.startsWith("m") } >= 1 },
        A("summit5", "🗻", "Ridge Runner", "Climb 5 mountains", "summit1", 225, 6f) { Store.coll(it).count { k -> k.startsWith("m") } >= 5 },
        A("ranger", "👑", "Range Master", "Complete the Skyfall Range", "summit5", 225, 7f) { "range" in Store.coll(it) }
    )
    fun check(c: Context): List<A> {
        val have = Store.unlocked(c)
        val new = all.filter { it.id !in have && it.ok(c) }
        new.forEach { Store.addUnlocked(c, it.id) }
        return new
    }
    private val ranks = listOf("Seedling", "Sprout", "Sapling", "Branch", "Tree", "Grove", "Forest")
    fun rank(level: Int) = ranks[minOf(level - 1, ranks.size - 1)]
}
