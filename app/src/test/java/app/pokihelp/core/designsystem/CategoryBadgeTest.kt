package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.art.ArtPreview
import app.pokihelp.core.designsystem.art.CategoryBadgeArt
import app.pokihelp.core.designsystem.art.scaled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBadgeTest {
    private val categories = listOf("Physical", "Special", "Status")

    @Test fun midTonesStayTheOldFills() {
        for (c in categories) assertEquals(c, MoveCategoryColors.shade(c).fill, when (c) { "Physical" -> MoveCategoryColors.Physical; "Special" -> MoveCategoryColors.Special; else -> MoveCategoryColors.Status })
    }

    @Test fun glyphInkReadsOnTheFill() {
        for (c in categories) {
            val r = contrast(MoveCategoryColors.OnTile, MoveCategoryColors.shade(c).fill)
            assertTrue("$c ink on fill is $r", r >= 3.0)
            val sh = MoveCategoryColors.shade(c)
            assertTrue("$c ink on light is ${contrast(MoveCategoryColors.OnTile, sh.light)}", contrast(MoveCategoryColors.OnTile, sh.light) >= 3.0)
            assertTrue("$c ink on dark is ${contrast(MoveCategoryColors.OnTile, sh.dark)}", contrast(MoveCategoryColors.OnTile, sh.dark) >= 3.0)
        }
    }

    @Test fun outlineShowsOnBothPageBackgrounds() {
        for (c in categories) for ((n, bg) in listOf("light" to PokiLightColors.background, "dark" to PokiDarkColors.background)) {
            val r = contrast(MoveCategoryColors.shade(c).dark, bg)
            assertTrue("$c outline on $n background is $r", r >= 3.0)
        }
    }

    @Test fun lightIsLighterAndDarkIsDarkerThanFill() {
        for (c in categories) {
            val s = MoveCategoryColors.shade(c)
            assertTrue("$c light", s.light.luminance() > s.fill.luminance())
            assertTrue("$c dark", s.dark.luminance() < s.fill.luminance())
        }
    }

    @Test fun gridHasOutlineBandsAndGlyph() {
        for (grid in listOf(16, 24, 32)) for (c in categories) {
            val s = MoveCategoryColors.shade(c); val a = CategoryBadgeArt.paint(c, grid); val last = grid - 1; val mid = grid / 2; val t = maxOf(1, grid / 16)
            for (i in 0 until t) for (j in 0 until t) { assertEquals("$c corner", 0, a[i][j]); assertEquals(0, a[last - i][last - j]); assertEquals(0, a[i][last - j]) }
            assertEquals("$c ink beside the notch", MoveCategoryColors.OnTile.toArgb(), a[0][t])
            val ink = MoveCategoryColors.OnTile.toArgb()
            assertTrue("$c ink outline differs from the dark band", ink != s.dark.toArgb())
            for (i in 0 until t) {
                assertEquals("$c outline top", ink, a[i][mid]); assertEquals(ink, a[mid][i])
                assertEquals(ink, a[last - i][mid]); assertEquals(ink, a[mid][last - i])
                assertEquals("$c lit top", s.light.toArgb(), a[t + i][mid]); assertEquals("$c lit left", s.light.toArgb(), a[mid][t + i])
                assertEquals("$c dark bottom", s.dark.toArgb(), a[last - t - i][mid]); assertEquals("$c dark right", s.dark.toArgb(), a[mid][last - t - i])
            }
            // The cell just inside each band is flat fill (x or y = 2t is outside the glyph margin): bands are no thicker than t.
            assertEquals("$c fill below lit rows", s.fill.toArgb(), a[2 * t][2 * t])
            assertEquals("$c fill above dark rows", s.fill.toArgb(), a[last - 2 * t][2 * t])
            assertEquals("$c fill left of dark columns", s.fill.toArgb(), a[2 * t][last - 2 * t])
            for (y in 0 until grid) for (x in 0 until grid) if (a[y][x] == ink && x in t until grid - t && y in t until grid - t)
                assertTrue("$c glyph clear of bands at $x,$y", x >= 2 * t && y >= 2 * t && x < grid - 2 * t && y < grid - 2 * t)
            assertTrue("$c glyph ink", a.any { row -> row.any { it == MoveCategoryColors.OnTile.toArgb() } })
            assertTrue("$c fill", a.any { row -> row.any { it == s.fill.toArgb() } })
        }
    }

    /** Owner, 0.19.2: a sword, a wizard's hat and a scroll. The three must not read alike at any size. */
    @Test fun theThreeGlyphsDifferAtEverySize() {
        for (grid in listOf(16, 24, 32)) {
            val ink = MoveCategoryColors.OnTile.toArgb()
            val masks = categories.map { c -> CategoryBadgeArt.paint(c, grid).map { row -> row.map { it == ink } } }
            for (i in masks.indices) for (j in i + 1 until masks.size) {
                val differ = masks[i].indices.sumOf { y -> masks[i][y].indices.count { x -> masks[i][y][x] != masks[j][y][x] } }
                assertTrue("${categories[i]} vs ${categories[j]} differ in only $differ cells at $grid", differ >= grid)
            }
        }
    }

    /** Writes the badges at all three grids, x8, on both page colours for review: app/build/art-preview/move-badges-*.png. */
    @Test fun previewSheet() {
        for ((n, bg) in listOf("light" to PokiLightColors.background.toArgb(), "dark" to PokiDarkColors.background.toArgb())) {
            val cells = listOf(16, 24, 32).flatMap { g -> categories.map { c -> "$c $g" to CategoryBadgeArt.paint(c, g).scaled(192 / g) } }
            assertTrue(ArtPreview.sheet("move-badges-$n.png", cells, bg, columns = 3).exists())
        }
    }
}
