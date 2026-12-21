package app.pokihelp.core.designsystem

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every Inter role turns on "tnum" for aligned digits. Stock Inter's tnum also swaps the hyphen, space, period, comma,
 * colon and brackets for wide tabular forms, which drew "Venusaur - Mega" and loose sentences. The bundled font keeps
 * tnum for digits only. This reads the font's own tables, so a re-downloaded Inter fails here until it is trimmed again.
 */
class InterTnumTest {
    private val font = ByteBuffer.wrap(File("src/main/res/font/inter.ttf").readBytes())

    private fun table(tag: String): Int {
        val count = font.getShort(4).toInt() and 0xFFFF
        for (i in 0 until count) {
            val rec = 12 + 16 * i
            val t = String(ByteArray(4) { font.get(rec + it) }, Charsets.US_ASCII)
            if (t == tag) return font.getInt(rec + 8)
        }
        error("no $tag table")
    }

    private fun u16(at: Int) = font.getShort(at).toInt() and 0xFFFF

    /** Glyph id for [cp] from the Windows BMP cmap (format 4). */
    private fun glyph(cp: Int): Int {
        val cmap = table("cmap")
        val sub = (0 until u16(cmap + 2)).map { cmap + 4 + 8 * it }
            .first { u16(it) == 3 && u16(it + 2) == 1 }.let { cmap + font.getInt(it + 4) }
        val segs = u16(sub + 6) / 2
        val ends = sub + 14; val starts = ends + 2 * segs + 2; val deltas = starts + 2 * segs; val ranges = deltas + 2 * segs
        for (s in 0 until segs) {
            if (cp > u16(ends + 2 * s) || cp < u16(starts + 2 * s)) continue
            val ro = u16(ranges + 2 * s)
            val g = if (ro == 0) cp else u16(ranges + 2 * s + ro + 2 * (cp - u16(starts + 2 * s))).takeIf { it != 0 } ?: return 0
            return (g + u16(deltas + 2 * s)) and 0xFFFF
        }
        return 0
    }

    private fun coverage(at: Int): Set<Int> = when (u16(at)) {
        1 -> (0 until u16(at + 2)).map { u16(at + 4 + 2 * it) }.toSet()
        else -> (0 until u16(at + 2)).flatMap { val r = at + 4 + 6 * it; u16(r)..u16(r + 2) }.toSet()
    }

    /** Glyphs any single-substitution lookup of the "tnum" feature replaces. */
    private val tnumGlyphs: Set<Int> by lazy {
        val gsub = table("GSUB")
        val features = gsub + u16(gsub + 6); val lookups = gsub + u16(gsub + 8)
        val indices = (0 until u16(features)).map { features + 2 + 6 * it }
            .filter { String(ByteArray(4) { i -> font.get(it + i) }, Charsets.US_ASCII) == "tnum" }
            .flatMap { val f = features + u16(it + 4); (0 until u16(f + 2)).map { i -> u16(f + 4 + 2 * i) } }
        indices.flatMap { li ->
            val lookup = lookups + u16(lookups + 2 + 2 * li)
            check(u16(lookup) == 1) { "tnum lookup $li is not a single substitution" }
            (0 until u16(lookup + 4)).flatMap { val st = lookup + u16(lookup + 6 + 2 * it); coverage(st + u16(st + 2)) }
        }.toSet()
    }

    @Test fun digitsStayTabular() = "0123456789".forEach { assertTrue("'$it' should be tabular", glyph(it.code) in tnumGlyphs) }

    @Test fun punctuationAndSpacesKeepTheirNormalWidth() =
        " -.,:;()[]{}+\u00A0".forEach { assertFalse("'$it' should keep its normal width", glyph(it.code) in tnumGlyphs) }
}
