package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.art.CategoryBadgeArt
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
        for (grid in listOf(16)) for (c in categories) {
            val s = MoveCategoryColors.shade(c); val a = CategoryBadgeArt.paint(c, grid); val last = grid - 1; val mid = grid / 2
            assertEquals("$c corner", 0, a[0][0]); assertEquals(0, a[last][last])
            val ink = MoveCategoryColors.OnTile.toArgb()
            assertTrue("$c ink outline differs from the dark band", ink != s.dark.toArgb())
            assertEquals("$c outline top", ink, a[0][mid]); assertEquals(ink, a[mid][0])
            assertEquals(ink, a[last][mid]); assertEquals(ink, a[mid][last])
            assertEquals("$c lit top", s.light.toArgb(), a[1][mid]); assertEquals("$c lit left", s.light.toArgb(), a[mid][1])
            assertEquals("$c dark bottom", s.dark.toArgb(), a[last - 1][mid]); assertEquals("$c dark right", s.dark.toArgb(), a[mid][last - 1])
            assertTrue("$c glyph ink", a.any { row -> row.any { it == MoveCategoryColors.OnTile.toArgb() } })
            assertTrue("$c fill", a.any { row -> row.any { it == s.fill.toArgb() } })
        }
    }
}
