package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemIconsTest {
    private val items = RealData.data.items
    private val megaTypes: Map<String, List<String>> =
        RealData.data.species.filter { it.megaItem != null }.associate { it.megaItem!! to it.types }

    private fun icon(id: String): ImageVector = ItemIcons.forItem(id, megaTypes[id])
    private val ink = VoxelIcons.INK.toArgb()

    @Test fun everyItemHasItsOwnArt() {
        assertEquals(182, items.size)
        for (item in items) assertNotSame(item.id, ItemIcons.FALLBACK, icon(item.id))
    }

    /** A Mega Stone is known by the caller's id set (species.megaItem gives its types), never by its name. */
    @Test fun megaStonesAreKnownByTheIdSetNotTheirName() {
        for (id in megaTypes.keys) assertSame(id, ItemIcons.FALLBACK, ItemIcons.forItem(id))
        assertNotSame(ItemIcons.FALLBACK, ItemIcons.forItem("newstone", listOf("Fire")))
    }

    /** The star goes on exactly the stones of the Mega-Z forms. */
    @Test fun zMarkedStonesAreTheMegaZForms() {
        val z = RealData.data.species.filter { it.forme == "Mega-Z" }.mapNotNull { it.megaItem }.toSet()
        assertEquals(z, megaTypes.keys.filterTo(HashSet()) { ItemIcons.isZStone(it) })
    }

    @Test fun unknownIdsFallBack() {
        assertSame(ItemIcons.FALLBACK, ItemIcons.forItem("someitemfromthefuture"))
    }

    @Test fun everyIconIsA32GridWithAnInkOutline() {
        for (art in items.map { icon(it.id) } + ItemIcons.FALLBACK) {
            assertEquals(art.name, 32f, art.viewportWidth, 0f)
            assertEquals(art.name, 32f, art.viewportHeight, 0f)
            val px = art.pixels()
            assertTrue(art.name, px.opaqueCount() > 200)
            assertEquals(art.name, emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
        }
    }

    @Test fun familyTintsDiffer() {
        assertFalse(icon("occaberry").pixels().sameAs(icon("passhoberry").pixels()))
        assertFalse(icon("venusaurite").pixels().sameAs(icon("blastoisinite").pixels()))
        assertFalse(icon("charcoal").pixels().sameAs(icon("mysticwater").pixels()))
    }

    @Test fun zStonesCarryAMark() {
        val types = megaTypes.getValue("absolitez")
        assertFalse(ItemIcons.forItem("absolitez", types).pixels().sameAs(ItemIcons.forItem("absolite", types).pixels()))
    }

    /** Every item that is not a Mega Stone looks different from every other one. */
    @Test fun nonMegaItemsAreAllDistinct() {
        val others = items.filter { it.id !in megaTypes }
        val looks = others.map { icon(it.id).pixels().joinToString("|") { row -> row.joinToString(",") } }.toSet()
        assertEquals(others.size, looks.size)
    }

    /** Review sheets for the controller under app/build/art-preview: every item at x2 on the light and dark backgrounds. */
    @Test fun itemSheets() {
        val bgs = mapOf("light" to PokiLightColors.background.toArgb(), "dark" to PokiDarkColors.background.toArgb())
        val cells = items.map { it.id to icon(it.id).pixels().scaled(2) } + ("fallback" to ItemIcons.FALLBACK.pixels().scaled(2))
        for ((name, bg) in bgs) assertTrue(ArtPreview.sheet("items-$name.png", cells, bg, columns = 12).exists())
    }
}
