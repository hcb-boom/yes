package com.presently.app

object Quotes {
    const val FAV = "I can believe in my own abilities, or the choices of companions I trust, but no one ever knows how it will turn out. So choose for yourself whichever decision you’ll regret least."
    val all = listOf(
        "Every minute you don’t scroll is a minute you give back to yourself.",
        "You’re not missing out. You’re tuning in.",
        "Small pauses build big freedom.",
        "The urge passes. Your progress stays.",
        "Be where your feet are.",
        "Your attention is the most valuable thing you own. Spend it well.",
        "Future you is cheering for this moment.",
        "One quiet minute can change the whole day.",
        "You chose real life over the feed. That’s strength.",
        "Boredom is the doorway to your best ideas.",
        "Discipline is a gift to the person you’re becoming.",
        "Look up. The good stuff is out here.",
        "Progress, not perfection. You showed up.",
        "Calm mind, clear goals, full battery.",
        "You’re winning back your time, one choice at a time."
    )
    val lock = listOf(
        FAV,
        "I am choosing my real life over my screen right now, and every minute I stay present is a promise I keep to the person I am becoming.",
        "The urge to scroll is only a wave, and waves always pass, so I will stay here, breathe slowly, and let it fade without feeding it.",
        "Nothing on this phone is more important than the people, the work, and the dreams that are waiting for my full attention today.",
        "Discipline is simply choosing what I want most over what I want right now, and right now I want my focus, my time, and my peace.",
        "Every time I resist the easy distraction I become stronger, calmer, and more in control of my life, and that feels better than any notification.",
        "I do not need another refresh, another video, or another feed to feel okay, because I already have everything I need in this present moment.",
        "My attention is the most valuable thing I own, and I refuse to give it away for free to apps designed to keep me hooked.",
        "Boredom is not my enemy, it is the quiet doorway to my best ideas, so I will sit with it and see what appears.",
        "Future me is watching what I do right now, and I want to make that person proud, rested, focused, and free from endless scrolling.",
        "I am locked in, I am committed, and I will not trade my goals for a few seconds of empty entertainment that leaves me feeling worse.",
        "Small choices repeated every day build a great life, and today my small choice is to put the phone down and be fully here.",
        "I am not missing out on anything important, I am tuning in to my own life, my own mind, and the real world around me.",
        "The version of me who finishes what he starts does not check the phone every few minutes, and today I choose to be that person.",
        "Calm mind, clear goals, steady hands, and a full battery of attention, that is what I am building every time I stay off these apps.",
        "I made this commitment when I was thinking clearly, and I will honor it now even if my impulses argue, because my future depends on it.",
        "Real rest, real connection, and real progress all begin the moment I stop reaching for the screen and start looking up at the world.",
        "Cravings are temporary but regret is not, so I will wait out this feeling, drink some water, take a breath, and keep my promise.",
        "I have time for the things that matter because I am taking it back from the things that do not, one deliberate decision at a time.",
        "Strong people are not the ones who never feel the pull, they are the ones who feel it and still choose their goals every single time.",
        "Today I am proving to myself that I am in charge of my phone, my habits, and my time, and nothing can take that away.")
    /** The favourite quote shows up about 3 times in 10. */
    fun random(): String = if (java.util.Random().nextInt(100) < 30) FAV else all.random()
    /** One quote per day normally. While a focus or Brute session runs it changes every 5 minutes instead. */
    fun current(c: android.content.Context): String {
        val live = Store.focusOn(c) || Store.brute(c)
        val key = if (live) System.currentTimeMillis() / 300_000L else System.currentTimeMillis() / 86_400_000L
        val r = java.util.Random(key * 7919L + 13)
        return if (r.nextInt(100) < 30) FAV else all[r.nextInt(all.size)]
    }
    fun daily(): String { val d = (System.currentTimeMillis() / 86_400_000L).toInt(); return if (d % 2 == 0) FAV else all[d % all.size] }
}
