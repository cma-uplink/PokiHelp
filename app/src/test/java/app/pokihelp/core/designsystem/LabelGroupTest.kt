package app.pokihelp.core.designsystem

import app.pokihelp.feature.calc.FIELD_WIDE_ABILITIES
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner ruling (final gate): one font face per row or group. A chip row, segmented control or tab row is never mixed: if one
 * label needs the body face, the whole group uses it.
 */
class LabelGroupTest {
    private val tag = PokiTypography.Default.pixelTag // the face-picking rules apply to the pixel face

    @Test fun aGroupIsPixelOnlyWhenEveryLabelFits() {
        assertTrue(labelsFitPixel(listOf("Tailwind", "Trick Room", "Choice Scarf")))
        assertFalse(labelsFitPixel(listOf("Fairy Aura", "Tablets of Ruin")))
        assertTrue(labelsFitPixel(emptyList()))
    }

    @Test fun theGroupDecidesTheFaceOfEveryLabel() {
        assertEquals(AppFont.Pixel, tag.forLabel("Leftovers 3%", groupPixel = true).fontFamily)
        // "Leftovers 3%" fits the pixel face alone, but beside "Assault Vest 6%" the group is the body face.
        val group = labelsFitPixel(listOf("Leftovers 3%", "Assault Vest 6%", "Sitrus Berry 63%"))
        assertEquals(AppFont.Body, tag.forLabel("Leftovers 3%", group).fontFamily)
        assertEquals(AppFont.Body, tag.forLabel("Sitrus Berry 63%", group).fontFamily)
        // No group: each label decides alone, as before.
        assertEquals(AppFont.Pixel, tag.forLabel("Leftovers 3%", null).fontFamily)
        // A style that is not the pixel face is never changed.
        assertEquals(PokiTypography.Default.body, PokiTypography.Default.body.forLabel("x", false))
    }

    @Test fun tabsShareOneFace() {
        val tabs = listOf("Usage", "Movers", "Teams", "Watchlist")
        val g = labelsFitPixel(tabs)
        assertEquals(1, tabs.map { tabLabel(1f, tag, it, g).second.fontFamily }.distinct().size)
        val mixed = listOf("Summary", "Long tab name here")
        val m = labelsFitPixel(mixed)
        assertEquals(listOf(AppFont.Body), mixed.map { tabLabel(1f, tag, it, m).second.fontFamily }.distinct())
    }

    /** Rows whose labels are fixed in code and not wrapped in a LabelGroup must already be all one face. */
    @Test fun fixedChipRowsAreAlreadyOneFace() {
        fun uniform(l: List<String>) = labelsFitPixel(l) || l.none(::fitsPixelLabel)
        listOf(
            listOf("Leftovers", "Grassy Terrain", "Sand"), // KO odds
            listOf("Tailwind", "Scarf", "Trick Room"), // optimizer
            listOf("My Tailwind", "Their Tailwind", "Trick Room"), listOf("Choice Scarf", "Paralysis"), // Speed tiers
            listOf("Tailwind", "Choice Scarf", "Trick Room"), // Team page Speed tab
        ).forEach { assertTrue(it.toString(), uniform(it)) }
        // Why these rows need their group: they mix on their own.
        assertFalse(uniform(FIELD_WIDE_ABILITIES.map { it.second }))
        assertFalse(uniform(listOf("Owned first", "Count abilities")))
    }

    @Test fun groupsAreWiredWhereLabelsVary() {
        fun read(p: String) = File("src/main/java/app/pokihelp/$p").readText()
        assertTrue("LocalLabelGroupPixel.current" in read("core/designsystem/components/PixelFilterChip.kt"))
        assertTrue("forLabel(label, groupPixel)" in read("core/designsystem/components/SegmentedControl.kt"))
        assertTrue("PokiTypography.Default.tag" in read("core/designsystem/components/PixelTabRow.kt")) // the body face for every tab
        assertEquals(1, Regex("LabelGroup\\(pixel = false\\)").findAll(read("feature/teams/page/SheetHeader.kt")).count()) // the four small buttons
        assertTrue("LabelGroup(pixel = false)" in read("feature/teams/page/AbilityChooser.kt")) // wave 4: the ability chips moved there
        for (p in listOf(
            "feature/calc/FieldPanel.kt", "feature/teams/CounterScreen.kt",
            "feature/tracker/TrackerSheets.kt", "feature/teams/page/MovePicker.kt", "feature/ranked/MatchLogScreen.kt", "feature/dex/SpriteViewer.kt", "feature/teams/weakness/MatchFinderScreen.kt",
        )) assertTrue(p, "LabelGroup(" in read(p))
        // The team page's chips stand in the compact row, which has one face for all; they need no group.
        for (p in listOf("feature/teams/page/DamageTab.kt", "feature/teams/TeamDataUi.kt")) assertFalse(p, "PixelFilterChip(" in read(p))
        assertFalse("forLabel" in read("core/designsystem/components/CompactFilterRow.kt"))
    }

    /** The bottom bar and the wide window's rail draw their words in the same face. */
    @Test fun barAndRailShareOneFace() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt").readText()
        assertEquals("one key draws both", 2, Regex("""-> NavKey\(""").findAll(src).count())
        assertFalse("the keys' words are the caption style", "pixelTag" in src)
    }
}
