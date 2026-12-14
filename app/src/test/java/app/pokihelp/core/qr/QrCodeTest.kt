package app.pokihelp.core.qr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class QrCodeTest {
    private fun QrCode.rows(): List<String> = List(size) { y -> String(CharArray(size) { x -> if (this[x, y]) '#' else '.' }) }
    private fun sha256(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // Reference symbols from an independent encoder (segno 1.6.6, level M, byte mode, no error boost), with its one known
    // padding slip patched: it adds 8 zero bits when the stream already ends on a byte boundary, where the spec adds none.
    private val helloV1 = listOf(
            "#######.##..#.#######",
            "#.....#....#..#.....#",
            "#.###.#..#.#..#.###.#",
            "#.###.#.#..#..#.###.#",
            "#.###.#.###.#.#.###.#",
            "#.....#.#..#..#.....#",
            "#######.#.#.#.#######",
            "........#..##........",
            "#...#.######.#####..#",
            "...#....#.###....####",
            "..######..##.##.#..#.",
            "#####...##...#.......",
            "#####.#.#.#.#.##..##.",
            "........#.#.####.#.##",
            "#######.###.#.#.##.#.",
            "#.....#..#.###.##..##",
            "#.###.#.##.#.##...##.",
            "#.###.#..#..#...##.##",
            "#.###.#..###...###...",
            "#.....#....#.#.......",
            "#######.#########.#.#",
    )
    private val alphabetV7 = listOf(
            "#######.#....##...#.#.###.#..##.##..#.#######",
            "#.....#..##.###..###...##.#.#.##...#..#.....#",
            "#.###.#....##.##..#...#.###.#.##.#.#..#.###.#",
            "#.###.#.#..#.####..#..##..#.####...##.#.###.#",
            "#.###.#.###...#.#.#.#####..####...###.#.###.#",
            "#.....#.###..###..###...###...#.##....#.....#",
            "#######.#.#.#.#.#.#.#.#.#.#.#.#.#.#.#.#######",
            "........##....#.#..##...######.#..##.........",
            "#...#.####.##.....#.#####..#.#..#...######..#",
            "#.###.....###.#.###.#...#.#.####.#.##.#.#.###",
            "##.#..#.#.....#####.....##.......##....#...#.",
            "#####...#.##.#.#.#.##.####..###..#..##.##....",
            "#####.####.#...#.###...#.##...#.##..#.##..###",
            "####.#.###.########.....#.##.##.##.##.#.#####",
            "##....###.####.###....#..#.##..#####.....###.",
            "#.##.#....##.###..##.####.#.###....##.###...#",
            "#.###.#...#.##...###.#..#.##....#.#.##.#..##.",
            "#.#....##......#..#.##.##.########.##.##...##",
            "...#..#.#.#.#.#..##..##..#..##..###.#..#..##.",
            "....##.#.##..#..##.#..#.#...#.##.###.####..#.",
            "#...######...##..##.#####.##.#..#########.#.#",
            "..#.#...#.#######.###...###.####.#..#...#..##",
            ".####.#.#.##.#.##.#.#.#.##.##..#..#.#.#.#.##.",
            "....#...#..#.##..##.#...#..##..#..###...#...#",
            ".#.######.#.#....#..########..#.##.######.##.",
            "#..##..###..#####.##.#.##.##.##.##..#..#..#.#",
            "..#..###.##.##.####..#...#.......###.#.#####.",
            "..##.#....#.####.#.##.#..#.####..#.###..#..#.",
            "#....######.##.#..##.#....#####.#.#.#####.#..",
            "##..##.##..#.####..###..#.#.######....#..####",
            "##.#..#.#..##..####.#.#..#.....####..#..#.##.",
            "#..#.#..##.###.#.##..###..#.###....##..##..#.",
            "##.#.#####....#.#..###.###.#.#..###...#...##.",
            "#......####......###....#.#.###..#.#.#.#.#.##",
            "....#.#...####..#...#..#....##.#..##.#..##.#.",
            ".####.....#.##......##...##.##.#..###........",
            "#..##.##.......#.#.#######.#..#.#...#####.#.#",
            "........##.....###.##...#..#.##.##..#...#...#",
            "#######.#.#....##.#.#.#.#..##..#..#.#.#.##.#.",
            "#.....#..###.#....###...#..##..#..###...##.#.",
            "#.###.#.#..#..####.######.##.##.#.#.######.#.",
            "#.###.#...#.##.###.#.####.#..#####.###....##.",
            "#.###.#..#...#.#....####.#.......##..##.#.##.",
            "#.....#.....####.#.#..#..#.####..#.#.#.##....",
            "#######.####..####..##.###......###.###.#.#.#",
    )
    private val alphabet = "PKH1:".toByteArray() + ByteArray(26 * 4) { (65 + it % 26).toByte() }
    private val binary300 = ByteArray(300) { ((it * 37 + 11) % 256).toByte() }

    @Test fun matchesReferenceVersion1() {
        val q = QrCode.encode("HELLO WORLD".toByteArray(), forceMask = 4)
        assertEquals(1, q.version)
        assertEquals(helloV1, q.rows())
    }

    @Test fun matchesReferenceVersion7WithVersionInfoAndTwoBlockGroups() {
        val q = QrCode.encode(alphabet, forceMask = 4)
        assertEquals(7, q.version)
        assertEquals(alphabetV7, q.rows())
    }

    @Test fun matchesReferenceVersion13WithSixteenBitCount() {
        val q = QrCode.encode(binary300, forceMask = 4)
        assertEquals(13, q.version)
        assertEquals("b5305c0a50775a4942a579faf4ed916ad847e388f1d5358f64b687f1c6d77741", sha256(q.rows().joinToString("\n")))
    }

    /** The reference scores masks before drawing the format bits; we score after (as ZXing and Nayuki do), so only the rule is pinned. */
    @Test fun autoMaskIsTheLowestPenalty() {
        for (data in listOf("HELLO WORLD".toByteArray(), alphabet, binary300)) {
            val auto = QrCode.encode(data)
            val best = (0..7).minBy { QrCode.encode(data, forceMask = it).penalty }
            assertEquals(best, auto.mask)
        }
    }

    @Test fun penaltyRulesOnHandMadeSymbols() {
        // All light, 21x21: rule 1 = 42 lines x (21 - 2), rule 2 = 20 x 20 x 3, rule 4 = 50% off -> 10 x 10.
        assertEquals(42 * 19 + 1200 + 100, QrCode.penalty(Array(21) { BooleanArray(21) }))
        // Same runs, blocks and dark count; only the first row holds a 1:1:3:1:1 pattern (light past the edge): exactly rule 3.
        fun row10(vararg xs: Int) = Array(21) { y -> BooleanArray(21) { x -> y == 10 && x in xs } }
        assertEquals(40, QrCode.penalty(row10(0, 2, 3, 4, 6)) - QrCode.penalty(row10(0, 2, 3, 5, 6)))
    }

    /** ISO 18004 table C.1: the 32 format strings (level bits L=01, M=00, Q=11, H=10). */
    @Test fun formatBitsMatchTheSpecTable() {
        val table = mapOf(
            1 to listOf("111011111000100", "111001011110011", "111110110101010", "111100010011101", "110011000101111", "110001100011000", "110110001000001", "110100101110110"),
            0 to listOf("101010000010010", "101000100100101", "101111001111100", "101101101001011", "100010111111001", "100000011001110", "100111110010111", "100101010100000"),
            3 to listOf("011010101011111", "011000001101000", "011111100110001", "011101000000110", "010010010110100", "010000110000011", "010111011011010", "010101111101101"),
            2 to listOf("001011010001001", "001001110111110", "001110011100111", "001100111010000", "000011101100010", "000001001010101", "000110100001100", "000100000111011"),
        )
        for ((level, masks) in table) masks.forEachIndexed { mask, bits -> assertEquals("level $level mask $mask", bits.toInt(2), QrCode.formatBits(mask, level)) }
    }

    /** ISO 18004 table D.1. */
    @Test fun versionBitsMatchTheSpecTable() {
        assertEquals("000111110010010100".toInt(2), QrCode.versionBits(7))
        assertEquals("001000010110111100".toInt(2), QrCode.versionBits(8))
        assertEquals("101000110001101001".toInt(2), QrCode.versionBits(40))
    }

    /** The worked "HELLO WORLD" 1-M example: data codewords and their ten Reed-Solomon codewords. */
    @Test fun reedSolomonKnownVector() {
        val data = intArrayOf(32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236, 17, 236, 17)
        assertArrayEquals(intArrayOf(196, 35, 39, 119, 235, 215, 231, 226, 93, 23), QrCode.rsRemainder(data, QrCode.rsDivisor(10)))
    }

    /** ISO 18004 table 7, level M data codewords (byte capacity + 2 below version 10, + 3 from it). */
    @Test fun dataCapacityMatchesTheSpecTable() {
        val expected = mapOf(1 to 16, 2 to 28, 5 to 86, 7 to 124, 10 to 216, 13 to 334, 15 to 415, 20 to 669, 25 to 1000, 30 to 1373, 40 to 2334)
        for ((v, n) in expected) assertEquals("version $v", n, QrCode.dataCodewords(v))
    }

    /** ISO 18004 annex E. */
    @Test fun alignmentPositionsMatchTheSpecTable() {
        assertArrayEquals(intArrayOf(), QrCode.alignmentPositions(1))
        assertArrayEquals(intArrayOf(6, 18), QrCode.alignmentPositions(2))
        assertArrayEquals(intArrayOf(6, 22, 38), QrCode.alignmentPositions(7))
        assertArrayEquals(intArrayOf(6, 26, 46, 66), QrCode.alignmentPositions(14))
        assertArrayEquals(intArrayOf(6, 34, 60, 86, 112, 138), QrCode.alignmentPositions(32))
        assertArrayEquals(intArrayOf(6, 30, 58, 86, 114, 142, 170), QrCode.alignmentPositions(40))
    }

    @Test fun everyVersionHasFindersTimingAndTheDarkModule() {
        for (v in listOf(1, 2, 6, 7, 10, 21, 27, 40)) {
            val q = QrCode.encode(ByteArray(QrCode.dataCodewords(v) - 3) { it.toByte() })
            assertEquals(v, q.version)
            assertEquals(v * 4 + 17, q.size)
            val n = q.size
            for ((ox, oy) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) for (dy in 0..6) for (dx in 0..6) {
                val d = maxOf(kotlin.math.abs(dx - 3), kotlin.math.abs(dy - 3))
                assertEquals("v$v finder ($ox,$oy)+($dx,$dy)", d != 2, q[ox + dx, oy + dy])
            }
            for (i in 8 until n - 8) { assertEquals(i % 2 == 0, q[i, 6]); assertEquals(i % 2 == 0, q[6, i]) }
            assertTrue(q[8, n - 8])
            // Both format copies say the same thing.
            val a = (0..5).map { q[8, it] } + listOf(q[8, 7], q[8, 8], q[7, 8]) + (9 until 15).map { q[14 - it, 8] }
            val b = (0 until 8).map { q[n - 1 - it, 8] } + (8 until 15).map { q[8, n - 15 + it] }
            assertEquals(a, b)
            assertEquals(QrCode.formatBits(q.mask), a.withIndex().sumOf { (i, on) -> if (on) 1 shl i else 0 })
        }
    }

    @Test fun picksTheSmallestVersionThatFits() {
        assertEquals(1, QrCode.encode(ByteArray(14)).version) // 16 codewords - mode and count = 14 bytes
        assertEquals(2, QrCode.encode(ByteArray(15)).version)
        assertEquals(40, QrCode.encode(ByteArray(2331)).version)
    }

    @Test(expected = IllegalArgumentException::class) fun tooLongThrows() { QrCode.encode(ByteArray(2332)) }
}
