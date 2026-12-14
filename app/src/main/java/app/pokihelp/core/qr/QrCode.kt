package app.pokihelp.core.qr

/**
 * A QR code symbol drawn by our own encoder (ISO/IEC 18004): byte mode, error correction level M, the smallest of
 * versions 1-40 that fits, the mask with the lowest spec penalty. [get] is true for a dark module.
 */
class QrCode private constructor(val version: Int, val mask: Int, private val modules: Array<BooleanArray>) {
    val size: Int get() = modules.size

    internal val penalty: Int get() = penalty(modules)

    operator fun get(x: Int, y: Int): Boolean = modules[y][x]

    companion object {
        /** Level M can be restored with up to ~15% of the symbol damaged. */
        private const val ECC_BITS_M = 0 // the level's two format bits: L=01, M=00, Q=11, H=10

        // ISO 18004 table 9, level M, index = version (0 unused).
        private val ECC_PER_BLOCK = intArrayOf(
            -1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26,
            26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28,
        )
        private val BLOCKS = intArrayOf(
            -1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16,
            17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49,
        )

        /** Throws [IllegalArgumentException] when [data] is too long for version 40 (2331 bytes at level M). */
        fun encode(data: ByteArray, forceMask: Int = -1): QrCode {
            require(forceMask in -1..7) { "mask must be -1 (auto) or 0..7" }
            val version = (1..40).firstOrNull { 4 + countBits(it) + data.size * 8 <= dataCodewords(it) * 8 }
            requireNotNull(version) { "too long for a QR code: ${data.size} bytes" }
            val codewords = withEcc(dataBits(data, version), version)
            val m = Matrix(version)
            m.drawFunctionPatterns()
            m.drawCodewords(codewords)
            val mask = if (forceMask >= 0) forceMask else (0..7).minBy { k ->
                m.applyMask(k); m.drawFormat(k)
                penalty(m.dark).also { m.applyMask(k) } // XOR again undoes it
            }
            m.applyMask(mask)
            m.drawFormat(mask)
            return QrCode(version, mask, m.dark)
        }

        fun encode(text: String): QrCode = encode(text.toByteArray(Charsets.UTF_8))

        private fun countBits(version: Int) = if (version <= 9) 8 else 16

        internal fun rawDataModules(version: Int): Int {
            var result = (16 * version + 128) * version + 64
            if (version >= 2) {
                val align = version / 7 + 2
                result -= (25 * align - 10) * align - 55
                if (version >= 7) result -= 36
            }
            return result
        }

        internal fun dataCodewords(version: Int): Int = rawDataModules(version) / 8 - ECC_PER_BLOCK[version] * BLOCKS[version]

        /** Mode, count, bytes, terminator, then 0xEC 0x11 padding: exactly [dataCodewords] bytes. */
        internal fun dataBits(data: ByteArray, version: Int): IntArray {
            val bits = ArrayList<Boolean>()
            fun put(value: Int, n: Int) { for (i in n - 1 downTo 0) bits += (value ushr i) and 1 == 1 }
            put(0b0100, 4)
            put(data.size, countBits(version))
            data.forEach { put(it.toInt() and 0xFF, 8) }
            val capacity = dataCodewords(version) * 8
            put(0, minOf(4, capacity - bits.size))
            put(0, (8 - bits.size % 8) % 8)
            var pad = 0xEC
            while (bits.size < capacity) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
            return IntArray(capacity / 8) { i -> (0 until 8).fold(0) { acc, b -> (acc shl 1) or if (bits[i * 8 + b]) 1 else 0 } }
        }

        /** Splits [data] into blocks, adds each block's Reed-Solomon codewords, and interleaves them (spec 7.6). */
        internal fun withEcc(data: IntArray, version: Int): IntArray {
            val blocks = BLOCKS[version]
            val eccLen = ECC_PER_BLOCK[version]
            val raw = rawDataModules(version) / 8
            val shortBlocks = blocks - raw % blocks
            val shortLen = raw / blocks
            val divisor = rsDivisor(eccLen)
            var k = 0
            // Every block padded to shortLen + 1 with a placeholder in short blocks, skipped when interleaving.
            val all = List(blocks) { i ->
                val dat = data.copyOfRange(k, k + shortLen - eccLen + if (i < shortBlocks) 0 else 1)
                k += dat.size
                (if (i < shortBlocks) dat + 0 else dat) + rsRemainder(dat, divisor)
            }
            val out = ArrayList<Int>(raw)
            for (i in 0 until shortLen + 1) for (j in 0 until blocks) {
                if (i != shortLen - eccLen || j >= shortBlocks) out += all[j][i]
            }
            return out.toIntArray()
        }

        /** Generator polynomial of [degree] over GF(256), highest coefficient (always 1) dropped. */
        internal fun rsDivisor(degree: Int): IntArray {
            val result = IntArray(degree).also { it[degree - 1] = 1 }
            var root = 1
            repeat(degree) {
                for (j in result.indices) {
                    result[j] = gfMul(result[j], root)
                    if (j + 1 < result.size) result[j] = result[j] xor result[j + 1]
                }
                root = gfMul(root, 0x02)
            }
            return result
        }

        internal fun rsRemainder(data: IntArray, divisor: IntArray): IntArray {
            val result = IntArray(divisor.size)
            for (b in data) {
                val factor = b xor result[0]
                System.arraycopy(result, 1, result, 0, result.size - 1)
                result[result.size - 1] = 0
                for (i in result.indices) result[i] = result[i] xor gfMul(divisor[i], factor)
            }
            return result
        }

        /** Multiply in GF(2^8) modulo x^8 + x^4 + x^3 + x^2 + 1 (0x11D). */
        internal fun gfMul(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor (((y ushr i) and 1) * x)
            }
            return z
        }

        /** 15 format bits for level M and [mask]: BCH(15,5), then XOR 0x5412. */
        internal fun formatBits(mask: Int, eccBits: Int = ECC_BITS_M): Int {
            val data = (eccBits shl 3) or mask
            var rem = data
            repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
            return ((data shl 10) or (rem and 0x3FF)) xor 0x5412
        }

        /** 18 version bits (versions 7+): BCH(18,6). */
        internal fun versionBits(version: Int): Int {
            var rem = version
            repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
            return (version shl 12) or (rem and 0xFFF)
        }

        internal fun alignmentPositions(version: Int): IntArray {
            if (version == 1) return IntArray(0)
            val n = version / 7 + 2
            val step = (version * 8 + n * 3 + 5) / (n * 4 - 4) * 2
            val size = version * 4 + 17
            return IntArray(n) { i -> if (i == 0) 6 else size - 7 - (n - 1 - i) * step }
        }

        /**
         * The four penalty rules of spec 7.8.3, scored with the format bits drawn (as ZXing and Nayuki do); modules outside
         * the symbol count as light for rule 3.
         */
        internal fun penalty(dark: Array<BooleanArray>): Int {
            val size = dark.size
            var score = 0
            fun line(get: (Int) -> Boolean) {
                var run = 1
                for (i in 1..size) {
                    if (i < size && get(i) == get(i - 1)) run++ else { if (run >= 5) score += run - 2; run = 1 }
                }
                fun light(from: Int, to: Int) = (from until to).all { it !in 0 until size || !get(it) }
                for (i in 0..size - 7) {
                    if (get(i) && !get(i + 1) && get(i + 2) && get(i + 3) && get(i + 4) && !get(i + 5) && get(i + 6) &&
                        (light(i - 4, i) || light(i + 7, i + 11))
                    ) score += 40
                }
            }
            for (y in 0 until size) line { dark[y][it] }
            for (x in 0 until size) line { dark[it][x] }
            for (y in 0 until size - 1) for (x in 0 until size - 1) {
                val c = dark[y][x]
                if (c == dark[y][x + 1] && c == dark[y + 1][x] && c == dark[y + 1][x + 1]) score += 3
            }
            val darkCount = dark.sumOf { row -> row.count { it } }
            val total = size * size
            score += kotlin.math.abs(darkCount * 2 - total) * 10 / total * 10
            return score
        }

        internal fun maskBit(mask: Int, x: Int, y: Int): Boolean = when (mask) {
            0 -> (x + y) % 2 == 0
            1 -> y % 2 == 0
            2 -> x % 3 == 0
            3 -> (x + y) % 3 == 0
            4 -> (x / 3 + y / 2) % 2 == 0
            5 -> x * y % 2 + x * y % 3 == 0
            6 -> (x * y % 2 + x * y % 3) % 2 == 0
            else -> ((x + y) % 2 + x * y % 3) % 2 == 0
        }
    }

    private class Matrix(val version: Int) {
        val size = version * 4 + 17
        val dark = Array(size) { BooleanArray(size) }
        val function = Array(size) { BooleanArray(size) }

        fun set(x: Int, y: Int, on: Boolean) { dark[y][x] = on; function[y][x] = true }

        fun drawFunctionPatterns() {
            for (i in 0 until size) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
            finder(3, 3); finder(size - 4, 3); finder(3, size - 4)
            val pos = alignmentPositions(version)
            for (i in pos.indices) for (j in pos.indices) {
                val corner = (i == 0 && j == 0) || (i == 0 && j == pos.size - 1) || (i == pos.size - 1 && j == 0)
                if (!corner) align(pos[i], pos[j])
            }
            drawFormat(0) // reserves the format areas; the real bits come with the mask
            if (version >= 7) {
                val bits = versionBits(version)
                for (i in 0 until 18) {
                    val on = (bits ushr i) and 1 == 1
                    val a = size - 11 + i % 3
                    val b = i / 3
                    set(a, b, on); set(b, a, on)
                }
            }
        }

        private fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx; val y = cy + dy
                val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                if (x in 0 until size && y in 0 until size) set(x, y, d != 2 && d != 4)
            }
        }

        private fun align(cx: Int, cy: Int) {
            for (dy in -2..2) for (dx in -2..2) set(cx + dx, cy + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
        }

        fun drawFormat(mask: Int) {
            val bits = formatBits(mask)
            fun bit(i: Int) = (bits ushr i) and 1 == 1
            for (i in 0..5) set(8, i, bit(i))
            set(8, 7, bit(6)); set(8, 8, bit(7)); set(7, 8, bit(8))
            for (i in 9 until 15) set(14 - i, 8, bit(i))
            for (i in 0 until 8) set(size - 1 - i, 8, bit(i))
            for (i in 8 until 15) set(8, size - 15 + i, bit(i))
            set(8, size - 8, true) // the dark module
        }

        /** Two-column zigzag from the bottom right, skipping the vertical timing column (spec 7.7.3). */
        fun drawCodewords(data: IntArray) {
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (vert in 0 until size) for (j in 0..1) {
                    val x = right - j
                    val upward = (right + 1) and 2 == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!function[y][x] && i < data.size * 8) {
                        dark[y][x] = (data[i ushr 3] ushr (7 - (i and 7))) and 1 == 1
                        i++
                    }
                }
                right -= 2
            }
        }

        fun applyMask(mask: Int) {
            for (y in 0 until size) for (x in 0 until size) if (!function[y][x] && maskBit(mask, x, y)) dark[y][x] = !dark[y][x]
        }
    }
}
