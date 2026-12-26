package app.pokihelp.core.designsystem.art

import java.util.concurrent.ConcurrentHashMap

/**
 * Every pose and loop frame of Jushi, made from [JushiSprite.IDLE] by hand-picked edits: a hop, the body settling a row (breath,
 * yawn, sit), the head tilting or leaning, the far arm raised or held out, a boot stepping up, the gold "14" glowing, dimming or
 * turning red, a glint on the shield rim, and small stamps drawn pixel by pixel (!, ?, Zs, sparkles, a sweat drop, a cloud, a team
 * card, confetti). The 14 and the glint carry the moods the old lantern glow did.
 */
internal object JushiFrames {
    private val BANG = listOf(".o.", "oyo", "oyo", "oyo", ".o.", "oyo", ".o.")
    private val QUESTION = listOf(".ooo.", "oyyyo", "oo.yo", "..oyo", ".oyo.", ".oo..", ".oyo.", "..o..")
    private val Z_SMALL = listOf("bbb", ".b.", "b..", "bbb")
    private val Z_BIG = listOf("bbbb", "..b.", ".b..", "b...", "bbbb")
    private val SPARK = listOf(".w.", "wyw", ".w.")
    private val DROP = listOf(".b.", "bwb", "bbb")
    private val CROSS = listOf("r.r", ".r.", "r.r")
    private val DOTS = listOf("f.f.f")
    private val CLOUD = listOf(".ooo...", "osjso..", "osjjsoo", "oskssso", ".ooooo.")
    private val CARD = listOf("oooooo", "oiiiio", "ojkjko", "ojjjjo", "ojkjko", "ojjjjo", "ojkjko", "oooooo")
    /** The far arm raised: a gauntlet with a gold cuff; its foot meets the shoulder. */
    private val ARM_UP = listOf(".ooo..", "ojjso.", "osnno.", "oiipo.", ".ojso.", ".osno.", "..ojso", "..oso.")
    private val ARM_OUT = listOf(".ooo...", "ojjsooo", "osnsijo", ".oooooo")
    private val CONFETTI = listOf(Triple(2, 2, 'r'), Triple(6, 0, 'i'), Triple(24, 1, 'b'), Triple(29, 4, 'r'), Triple(27, 9, 'i'), Triple(1, 9, 'b'))

    private val cache = ConcurrentHashMap<Pair<BittoPose, Int>, List<String>>()

    /** The rows of [pose]'s loop [frame] (wrapping past [BittoPose.frames]). */
    fun frame(pose: BittoPose, frame: Int): List<String> = frame.mod(pose.frames).let { f -> cache.getOrPut(pose to f) { draw(pose, f) } }

    private class Grid(rows: List<String>) {
        var g: Array<CharArray> = Array(rows.size) { rows[it].toCharArray() }
        private val n = rows.size
        private fun blank() = CharArray(n) { '.' }

        fun stamp(x: Int, y: Int, rows: List<String>) {
            rows.forEachIndexed { j, r -> r.forEachIndexed { i, c -> if (c != '.' && y + j in 0 until n && x + i in 0 until n) g[y + j][x + i] = c } }
        }

        /** Everything up one row. */
        fun hop() { g = Array(n) { if (it < n - 1) g[it + 1] else blank() } }

        /** The body above [row] settles [by] rows: [row] goes and everything above drops. */
        fun settle(row: Int = 23, by: Int = 1) = repeat(by) {
            for (y in row downTo 1) g[y] = g[y - 1].copyOf()
            g[0] = blank()
        }

        /** Rows [top]..[bottom] move [dx] columns: a head tilt or a lean. */
        fun shiftRows(top: Int, bottom: Int, dx: Int) {
            for (y in top..bottom) {
                val r = g[y]
                g[y] = CharArray(n) { x -> (x - dx).let { if (it in 0 until n) r[it] else '.' } }
            }
        }

        /** The boot in columns [x0]..[x1] steps up a row. */
        fun lift(x0: Int, x1: Int, top: Int = 26, bottom: Int = 30) {
            for (y in top..bottom) for (x in x0..x1) {
                if (y > top || g[y][x] != '.') g[y - 1][x] = g[y][x]
                if (y == bottom) g[y][x] = '.'
            }
        }

        fun recolor(x0: Int, y0: Int, x1: Int, y1: Int, from: Char, to: Char) {
            for (y in y0..y1) for (x in x0..x1) if (g[y][x] == from) g[y][x] = to
        }

        // The 14 recolours read the idle rows, so a pose recolours before it settles, hops or shifts.
        fun glow() = recolor(11, 14, 15, 16, 'i', 'y')
        fun dim() = recolor(11, 14, 15, 16, 'i', 'n')
        fun red() = recolor(11, 14, 15, 16, 'i', 'r')
        fun glint() = stamp(21, 7, listOf("ww"))

        /** The far gauntlet leaves its place by the hip. */
        private fun freeArm() {
            for (y in 17..21) { for (x in 5..7) g[y][x] = '.'; g[y][7] = 'o' }
        }

        fun armUp() { freeArm(); stamp(2, 4, ARM_UP) }
        fun armOut() { freeArm(); stamp(1, 12, ARM_OUT) }

        /** Facing right, with the 14 still reading 14. */
        fun mirror() {
            val digits = (13..17).map { y -> g[y].copyOfRange(11, 16) }
            g = Array(n) { g[it].reversedArray() }
            digits.forEachIndexed { j, r -> r.copyInto(g[13 + j], n - 16) }
        }

        fun rows(): List<String> = g.map { String(it) }
    }

    private fun draw(pose: BittoPose, f: Int): List<String> = Grid(JushiSprite.IDLE).apply {
        when (pose) {
            BittoPose.Idle -> { if (f == 1 || f == 3) settle(); if (f >= 2) glint() }
            BittoPose.Happy -> {
                glow(); if (f != 1) hop()
                stamp(intArrayOf(24, 26, 23)[f], intArrayOf(1, 0, 2)[f], SPARK); stamp(intArrayOf(2, 1, 3)[f], intArrayOf(5, 7, 3)[f], SPARK)
            }
            BittoPose.Thinking -> { shiftRows(1, 13, 1); stamp(23, 2 - f, DOTS) }
            BittoPose.Sleeping -> { dim(); settle(27, 2); if (f == 0) stamp(22, 3, Z_SMALL) else stamp(23, 0, Z_BIG) }
            BittoPose.Error -> { red(); settle(); stamp(23, 2 + f, CROSS); if (f == 1) stamp(4, 6, DROP) }
            BittoPose.Celebrating -> {
                glow(); armUp(); if (f % 2 == 0) hop()
                for ((x, y, c) in CONFETTI) {
                    val cx = if (f == 0) x else x + f % 2; val cy = if (f == 0) y else (y + 2 * f) % 12
                    g[cy][cx] = c
                }
            }
            BittoPose.Searching -> { glow(); shiftRows(1, 13, intArrayOf(0, -1, 0, 1)[f]); if (f == 2) glint(); if (f == 3) stamp(25, 2, SPARK) }
            BittoPose.NoResults -> { settle(); shiftRows(1, 13, intArrayOf(0, -1, 1)[f]); stamp(23, intArrayOf(0, 1, 0)[f], QUESTION) }
            BittoPose.Offline -> { dim(); settle(27, 2); stamp(22 + f, 1, CLOUD) }
            BittoPose.NoTeams -> { stamp(26, 16 - f, CARD); if (f == 1) glint() }
            BittoPose.Wave -> { if (f % 2 == 0) armUp() else armOut(); if (f >= 2) settle() }
            BittoPose.Surprised -> { glint(); if (f == 0) hop(); stamp(24, if (f == 0) 0 else 1, BANG) }
            BittoPose.Proud -> { glow(); stamp(intArrayOf(17, 9, 16)[f], intArrayOf(12, 13, 17)[f], SPARK) }
            BittoPose.Worried -> { shiftRows(1, 25, 1); stamp(6, 4 + 2 * f, DROP); if (f == 1) settle() }
            BittoPose.Cheering -> {
                glow(); armUp(); if (f % 2 == 1) hop()
                stamp(24, intArrayOf(1, 3, 0, 2)[f], SPARK); stamp(27, intArrayOf(8, 6, 9, 7)[f], if (f % 2 == 1) SPARK else listOf("w"))
            }
            BittoPose.Confused -> { shiftRows(1, 13, intArrayOf(-1, 0, 1)[f]); stamp(23, intArrayOf(1, 0, 1)[f], QUESTION) }
            BittoPose.Yawn -> { settle(23, if (f == 1) 2 else 1); stamp(22, intArrayOf(4, 2, 1)[f], Z_SMALL); if (f == 0) shiftRows(1, 12, -1) }
            BittoPose.Determined -> { if (f >= 1) glow(); shiftRows(1, 25, -1); if (f == 2) glint() }
            // He walks to the right along the download bar.
            BittoPose.Walking -> { if (f == 0) lift(15, 21); if (f == 1) settle(); if (f == 2) lift(7, 12); mirror() }
        }
    }.rows()
}
