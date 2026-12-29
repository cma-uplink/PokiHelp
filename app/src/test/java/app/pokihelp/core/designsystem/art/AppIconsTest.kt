package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.feature.pro.ProTool
import app.pokihelp.feature.pro.meaning
import java.util.IdentityHashMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec F5: one icon per meaning, and every tool its own icon. */
class AppIconsTest {
    @Test fun everyMeaningHasAnIcon() = IconMeaning.entries.forEach {
        assertNotNull(it.name, AppIcons.get(it, false)); assertNotNull(it.name, AppIcons.get(it, true))
    }

    /** Keys grouped by the very same icon object (identity, not equality), keeping only the groups that share one. */
    private fun <K> sharing(pairs: List<Pair<K, ImageVector>>): List<List<K>> {
        val groups = IdentityHashMap<ImageVector, MutableList<K>>()
        pairs.forEach { (k, v) -> groups.getOrPut(v) { mutableListOf() }.add(k) }
        return groups.values.filter { it.size > 1 }
    }

    @Test fun oneIconPerMeaning() =
        assertEquals("meanings sharing one icon", emptyList<List<IconMeaning>>(), sharing(IconMeaning.entries.map { it to AppIcons.get(it, false) }))

    @Test fun oneDarkIconPerMeaning() =
        assertEquals("meanings sharing one icon", emptyList<List<IconMeaning>>(), sharing(IconMeaning.entries.map { it to AppIcons.get(it, true) }))

    @Test fun everyToolHasItsOwnIcon() {
        assertEquals("tools sharing one icon", emptyList<List<ProTool>>(), sharing(ProTool.entries.map { it to AppIcons.get(it.meaning, false) }))
        assertEquals(ProTool.entries.size, ProTool.entries.map { it.meaning }.toSet().size)
    }

    /** The new icons are coloured art: a registry icon in a button or a sheet row keeps its colours (PixelIcon tints only one-colour glyphs). */
    @Test fun newIconsKeepTheirColoursAsGlyphs() = WardekoIcons.all.forEach { assertTrue(it.name, PixelIcons.isColoured(it)) }

    @Test fun toolsDontBorrowTabIcons() {
        val tabs = listOf(IconMeaning.Home, IconMeaning.Dex, IconMeaning.Calc, IconMeaning.Teams, IconMeaning.Meta)
        // The damage calc is the Calc tab itself, so it keeps the tab's icon.
        assertEquals(IconMeaning.Calc, ProTool.CALC.meaning)
        (ProTool.entries - ProTool.CALC).forEach { t -> assertFalse("${t.name} borrows a tab icon", t.meaning in tabs) }
    }

    @Test fun everyToolHasADrawnGrid() = ProTool.entries.forEach { t -> assertNotNull(t.name, gridFor(t.meaning)) }

    @Test fun lightAndDarkAreTheirOwnArt() = IconMeaning.entries.filter { gridFor(it) != null }.forEach { m ->
        assertNotSame(m.name, AppIcons.get(m, false), AppIcons.get(m, true))
        assertTrue(AppIcons.get(m, false).name.endsWith("-light")); assertTrue(AppIcons.get(m, true).name.endsWith("-dark"))
    }

    @Test fun actionsStayOneColourGlyphs() {
        assertEquals(PixelIcons.plus, AppIcons.get(IconMeaning.Add, true)); assertEquals(PixelIcons.refresh, AppIcons.get(IconMeaning.Update, false))
        assertEquals(PixelIcons.restore, AppIcons.get(IconMeaning.Restore, true))
    }
}
