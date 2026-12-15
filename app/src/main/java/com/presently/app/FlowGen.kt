package com.presently.app

/** Random Flow puzzle generator. Cuts a random Hamiltonian path into coloured segments (so a full-cover solution always exists),
 *  then keeps puzzles whose solution is unique when it can find one in time. Pure Kotlin, safe to run on a background thread. */
object FlowGen {
    private val rnd = java.util.Random()
    private fun nb(n: Int, c: Int): IntArray { val r = c / n; val k = c % n; val l = IntArray(4); var m = 0
        if (r > 0) l[m++] = c - n; if (r < n - 1) l[m++] = c + n; if (k > 0) l[m++] = c - 1; if (k < n - 1) l[m++] = c + 1; return l.copyOf(m) }

    /** Rows of n chars: '.' empty, 'A'.. = the two dots of that colour. */
    fun make(n: Int, budgetMs: Long = 1400): List<String> {
        val end = System.currentTimeMillis() + budgetMs; var fallback: List<String>? = null
        while (true) {
            val path = hamiltonian(n)
            if (path != null) {
                val k = if (n == 5) 5 + rnd.nextInt(3) else 6 + rnd.nextInt(3)
                val segs = cut(path, k)
                val lvl = render(n, segs); if (fallback == null) fallback = lvl
                val pairs = segs.map { it.first() to it.last() }.sortedBy { Math.abs(it.first / n - it.second / n) + Math.abs(it.first % n - it.second % n) }
                if (count(n, pairs) == 1) return lvl
            }
            if (System.currentTimeMillis() > end && fallback != null) return fallback
        }
    }

    private fun hamiltonian(n: Int): IntArray? {
        val total = n * n; val vis = BooleanArray(total); val path = IntArray(total); var steps = 0
        fun free(c: Int) = nb(n, c).count { !vis[it] }
        fun go(c: Int, d: Int): Boolean {
            if (++steps > 4000) return false
            vis[c] = true; path[d] = c; if (d == total - 1) return true
            val cand = nb(n, c).filter { !vis[it] }.shuffled(rnd).sortedBy { free(it) + if (rnd.nextInt(3) == 0) 1 else 0 }
            for (x in cand) if (go(x, d + 1)) return true
            vis[c] = false; return false
        }
        return if (go(rnd.nextInt(total), 0)) path else null
    }

    private fun cut(path: IntArray, k: Int): List<List<Int>> {
        val len = IntArray(k) { 3 }; var rest = path.size - 3 * k
        while (rest > 0) { len[rnd.nextInt(k)]++; rest-- }
        val order = (0 until k).shuffled(rnd); var pos = 0; val out = ArrayList<List<Int>>()
        for (i in order) { out.add(path.slice(pos until pos + len[i]).let { if (rnd.nextBoolean()) it else it.reversed() }); pos += len[i] }
        return out.shuffled(rnd)
    }

    private fun render(n: Int, segs: List<List<Int>>): List<String> {
        val g = CharArray(n * n) { '.' }
        segs.forEachIndexed { i, s -> g[s.first()] = 'A' + i; g[s.last()] = 'A' + i }
        return (0 until n).map { String(g, it * n, n) }
    }

    /** Number of full-cover solutions, capped at 2. Returns -1 if the search was too big to finish. */
    private fun count(n: Int, pairs: List<Pair<Int, Int>>): Int {
        val total = n * n; val k = pairs.size; val grid = IntArray(total) { -1 }; val isEnd = BooleanArray(total); val done = BooleanArray(k)
        pairs.forEachIndexed { i, p -> grid[p.first] = i; grid[p.second] = i; isEnd[p.first] = true; isEnd[p.second] = true }
        var nodes = 0; var found = 0; val limit = 40000
        fun dead(head: Int): Boolean {
            for (c in 0 until total) { if (grid[c] >= 0) continue
                var ok = 0; for (x in nb(n, c)) if (grid[x] < 0 || x == head || (isEnd[x] && !done[grid[x]])) ok++
                if (ok < 2) return true }
            return false
        }
        fun rec(c: Int, head: Int) {
            if (found >= 2 || nodes > limit) return
            val target = pairs[c].second
            for (x in nb(n, head)) {
                if (found >= 2 || nodes > limit) return
                nodes++
                if (x == target) {
                    done[c] = true
                    if (c + 1 == k) { if (grid.none { it < 0 }) found++ }
                    else if (!dead(pairs[c + 1].first)) rec(c + 1, pairs[c + 1].first)
                    done[c] = false
                } else if (grid[x] < 0) {
                    grid[x] = c
                    if (!dead(x)) rec(c, x)
                    grid[x] = -1
                }
            }
        }
        if (!dead(pairs[0].first)) rec(0, pairs[0].first)
        return if (nodes > limit) -1 else found
    }
}
