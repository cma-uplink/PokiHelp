package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.luminance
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
}
