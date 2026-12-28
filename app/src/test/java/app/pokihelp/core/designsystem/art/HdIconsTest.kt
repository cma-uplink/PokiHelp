package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** HD spec H2 §1: every icon twin is 32x32 with a 1px clear margin and is finer than a plain 2x upscale. */
class HdIconsTest {
    private val ink = VoxelIcons.INK.toArgb()

    private fun hd(name: String) = PixelIconsHd.all[name] ?: throw AssertionError("$name has no HD twin")

    private fun checkGrid(name: String): Pixels {
        val v = hd(name)
        assertEquals(name, 32f, v.viewportWidth, 0f)
        assertEquals(name, 32f, v.viewportHeight, 0f)
        val px = v.pixels()
        val b = px.bounds() ?: throw AssertionError("$name is empty")
        assertTrue("$name keeps a 1px clear margin: ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
        assertFalse("$name is a plain 2x upscale", px.isPlainUpscale())
        return px
    }

    /** Spec ruling 6 and plan ruling 10: the small icon is coloured; the twin has ink, all three tones, no fill touching the outside. */
    private fun checkColoured(name: String, ramp: VoxelIcons.Ramp) {
        val px = checkGrid(name)
        assertTrue(name, PixelIcons.isColoured(PixelIcons.all.getValue(name)))
        assertTrue("$name: ink and all three tones", px.colours().containsAll(listOf(ink, ramp.h.toArgb(), ramp.m.toArgb(), ramp.l.toArgb())))
        assertEquals("$name: fill outside the ink outline", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
    }

    /** Spec ruling 5 and plan ruling 10: one colour (tinted by callers), strokes of at least 2 art px apart from pointed tips. */
    private fun checkUtility(name: String) {
        val px = checkGrid(name)
        assertFalse(name, PixelIcons.isColoured(PixelIcons.all.getValue(name)))
        assertEquals("$name is one colour", 1, px.colours().size)
        val thin = px.hairlines()
        assertTrue("$name: ${thin.size} hairline pixels $thin", thin.size <= 8)
    }

    /** The silhouette: top-left light is lopsided by design, so symmetry is checked on the shape, not the tones. */
    private fun silhouette(name: String) = hd(name).pixels().crop().tinted(ink)

    private fun assertMirrored(name: String) {
        val px = silhouette(name)
        assertTrue("$name is not left-right symmetric", px.sameAs(px.mirrorX()))
    }

    private fun assertFlippedY(name: String) {
        val px = silhouette(name)
        assertTrue("$name is not top-bottom symmetric", px.sameAs(px.flipY()))
    }

    /** Spec ruling 6: lit from the top left on the 32 grid, ink around. */
    @Test fun colouriseLightsFromTheTopLeft() {
        val (rows, palette) = PixelIconsHd.colourise(List(4) { "####" }, VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        assertEquals(32, rows.size)
        assertEquals(32, rows[0].length)
        // A 4x4 mask centred at 14..17: light top row and left column, dark bottom row and right column, mid inside.
        assertEquals(".kkkk.", rows[13].substring(13, 19))
        assertEquals("khhhhk", rows[14].substring(13, 19))
        assertEquals("khmmlk", rows[15].substring(13, 19))
        assertEquals("khmmlk", rows[16].substring(13, 19))
        assertEquals("khlllk", rows[17].substring(13, 19))
        assertEquals(".kkkk.", rows[18].substring(13, 19))
        assertEquals(VoxelIcons.INK, palette['k'])
    }

    @Test fun colouredGlyphsAreHd() {
        mapOf(
            "starFilled" to VoxelIcons.GOLD, "calc" to VoxelIcons.GOLD, "compare" to VoxelIcons.BLUE, "swap" to VoxelIcons.BLUE,
            "refresh" to VoxelIcons.GREEN, "copy" to VoxelIcons.PURPLE, "cross" to VoxelIcons.RED, "plus" to VoxelIcons.GREEN,
            "minus" to VoxelIcons.RED, "info" to VoxelIcons.BLUE, "restore" to VoxelIcons.BLUE,
        ).forEach { (n, r) -> checkColoured(n, r) }
        listOf("starFilled", "swap", "plus", "minus").forEach(::assertMirrored)
        listOf("swap", "plus", "minus").forEach(::assertFlippedY)
    }

    @Test fun chromeGlyphsAreHd() {
        listOf("home", "dex", "teams", "meta", "search", "settings", "back", "chevronDown", "chevronRight", "chevronUp").forEach(::checkUtility)
        listOf("home", "dex", "teams", "chevronDown", "chevronUp").forEach(::assertMirrored)
        listOf("back", "chevronRight").forEach(::assertFlippedY)
    }

    @Test fun statusGlyphsAreHd() {
        listOf("star", "physical", "special", "status", "sparkle", "twinkle", "twinkleFilled", "bolt", "flame").forEach(::checkUtility)
        listOf("star", "physical", "special", "sparkle", "twinkle", "twinkleFilled").forEach(::assertMirrored)
        listOf("physical", "special", "status", "sparkle", "twinkle", "twinkleFilled").forEach(::assertFlippedY)
    }

    @Test fun objectGlyphsAreHd() {
        listOf("gift", "download", "eyeOff", "user", "news", "trophy", "cloudOff", "calendar", "card", "clock", "bars", "bell", "expand").forEach(::checkUtility)
        listOf("gift", "download", "user", "news", "trophy", "bell").forEach(::assertMirrored)
        assertMirrored("expand")
        assertFlippedY("expand")
    }

    /** The outline star traces the filled star: every outline pixel is inside the filled star's fill. */
    @Test fun starOutlineMatchesTheFilledStar() {
        val outline = hd("star").pixels()
        val filled = hd("starFilled").pixels()
        val inside = filled.indices.flatMap { y -> filled[y].indices.filter { x -> filled[y][x] != 0 && filled[y][x] != ink }.map { x -> x to y } }.toSet()
        val drawn = outline.indices.flatMap { y -> outline[y].indices.filter { x -> outline[y][x] != 0 }.map { x -> x to y } }
        assertTrue("star outline leaves the filled star", drawn.all { it in inside })
    }

    /** The 2.5D status marks: coloured, ink-ringed, every tone of their ramp (the cross and info are checked above). */
    @Test fun statusMarksAreHd() {
        mapOf(
            "check" to VoxelIcons.GREEN, "warn" to VoxelIcons.GOLD, "warnDouble" to VoxelIcons.GOLD, "shield" to VoxelIcons.BLUE,
            "shieldDouble" to VoxelIcons.BLUE, "immune" to VoxelIcons.PURPLE,
        ).forEach { (n, r) -> checkColoured(n, r) }
    }

    /** The flame's side lick is on the same side as the small flame's: the far run of the first row that splits in two. */
    @Test fun flameLicksOnTheSameSideAsTheSmallFlame() {
        fun lickSide(px: Pixels): Int {
            val tip = px[0].indexOfFirst { it != 0 }
            val row = px.first { r -> r.indices.count { x -> r[x] != 0 && (x == 0 || r[x - 1] == 0) } == 2 }
            val far = row.indices.filter { row[it] != 0 }.maxBy { abs(it - tip) }
            return Integer.signum(far - tip)
        }
        assertEquals(lickSide(PixelIcons.all.getValue("flame").pixels().crop()), lickSide(silhouette("flame")))
    }

    /** The trophy's handles are loops beside the bowl, not a band as wide as the rim: the top row is the bowl alone. */
    @Test fun trophyHandlesStandOutBesideTheBowl() {
        val px = silhouette("trophy")
        val width = px.map { r -> r.indexOfLast { it != 0 } - r.indexOfFirst { it != 0 } + 1 }
        assertTrue("rim ${width[0]} vs widest ${width.max()}", width[0] <= 20 && width.max() == px[0].size)
    }

    /** Restore is the refresh arrow turned back (anticlockwise), nothing added inside, so it reads at 16dp. */
    @Test fun restoreIsRefreshTurnedBack() = assertTrue(silhouette("restore").sameAs(silhouette("refresh").mirrorX()))

    /** Up is down flipped, right is down turned on its side: one chevron. */
    @Test fun chevronsShareOneShape() {
        val down = hd("chevronDown").pixels().crop()
        assertTrue(hd("chevronUp").pixels().crop().sameAs(down.flipY()))
        assertTrue(hd("chevronRight").pixels().crop().sameAs(down.transposed()))
    }

    /** Nature raise and lower marks: shaded greys (tinted by callers through a multiply) with an ink ring. */
    @Test fun statArrowsAreHd() {
        listOf("arrowUp", "arrowDown").forEach { n ->
            val px = checkGrid(n)
            assertTrue(n, PixelIcons.isShaded(PixelIcons.all.getValue(n)))
            val shade = StatusArt.SHADE
            assertTrue("$n: ink and all three greys", px.colours().containsAll(listOf(ink, shade.h.toArgb(), shade.m.toArgb(), shade.l.toArgb())))
            assertEquals("$n: fill outside the ink outline", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
        }
    }
}
