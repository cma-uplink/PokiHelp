package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.art.ArtPreview
import app.pokihelp.core.designsystem.art.CategoryBadgeArt
import app.pokihelp.core.designsystem.art.scaled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBadgeTest {
    private val categories = listOf("Physical", "Special", "Status")

    @Test fun fillsAreTheCategoryColours() {
        for (c in categories) assertEquals(c, MoveCategoryColors.fill(c), when (c) { "Physical" -> MoveCategoryColors.Physical; "Special" -> MoveCategoryColors.Special; else -> MoveCategoryColors.Status })
    }

    @Test fun glyphInkReadsOnTheFill() {
        for (c in categories) {
            val r = contrast(MoveCategoryColors.OnTile, MoveCategoryColors.fill(c))
            assertTrue("$c ink on fill is $r", r >= 3.0)
        }
    }

    /** The ink edge goes into the night page, so there the fill itself must show; by day the edge does. */
    @Test fun badgeShowsOnBothPageBackgrounds() {
        for (c in categories) for ((n, bg) in listOf("light" to PokiLightColors.background, "dark" to PokiDarkColors.background)) {
            val r = maxOf(contrast(MoveCategoryColors.OnTile, bg), contrast(MoveCategoryColors.fill(c), bg))
            assertTrue("$c on $n background is $r", r >= 3.0)
        }
    }

    /** The design's badge: square, one ink edge, one flat fill. No cut corners, no lit or dark bands. */
    @Test fun gridHasASquareInkEdgeAFlatFillAndTheGlyph() {
        for (grid in listOf(16, 24, 32)) for (c in categories) {
            val a = CategoryBadgeArt.paint(c, grid); val last = grid - 1; val t = maxOf(1, grid / 16)
            val ink = MoveCategoryColors.OnTile.toArgb(); val fill = MoveCategoryColors.fill(c).toArgb()
            for (y in 0 until grid) for (x in 0 until grid) {
                if (x < t || y < t || x > last - t || y > last - t) assertEquals("$c edge at $x,$y", ink, a[y][x])
                else assertTrue("$c only ink and fill", a[y][x] == ink || a[y][x] == fill)
            }
            assertTrue("$c glyph ink", (t until grid - t).any { y -> (t until grid - t).any { x -> a[y][x] == ink } })
            assertTrue("$c fill", a.any { row -> row.any { it == fill } })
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
