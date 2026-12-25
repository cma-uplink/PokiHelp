package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.feature.pro.ProTool
import app.pokihelp.feature.pro.meaning
import app.pokihelp.ui.Routes
import app.pokihelp.ui.titleIconFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.IdentityHashMap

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

    /** Spec F5: a detail page's title shows no icon. */
    @Test fun detailScreensHaveNoTitleIcon() = listOf(Routes.ABILITY, Routes.ITEM, Routes.MOVE).forEach { assertNull(it, titleIconFor(it)) }

    /** Spec F5: a tool's title shows that tool's own icon, never its tab's. */
    @Test fun toolScreensShowTheirOwnIcon() {
        mapOf(
            Routes.SPEED to ProTool.SPEED, Routes.TYPE_CHART to ProTool.TYPE_CHART, Routes.COUNTERS to ProTool.COUNTERS,
            Routes.BEST_SIX to ProTool.BEST_SIX, Routes.COLLECTION to ProTool.MY_POKEMON, Routes.MATCH_FINDER to ProTool.MATCHUP,
            Routes.TRACKER to ProTool.TRACKER, Routes.OPTIMIZER to ProTool.OPTIMIZER,
            Routes.MASS_CALC to ProTool.MASS_CALC, Routes.KO_ODDS to ProTool.KO_ODDS, Routes.TEAM_SHEET to ProTool.TEAM_SHEET,
            Routes.MATCHES to ProTool.MATCH_LOG, Routes.SEASONS to ProTool.SEASONS, Routes.DRILLS to ProTool.DRILLS,
            Routes.RULES to ProTool.RULES, Routes.BOARD to ProTool.BOARD,
        ).forEach { (route, tool) -> assertEquals(route, tool.meaning, titleIconFor(route)) }
        mapOf(
            Routes.SETTINGS to IconMeaning.Settings, Routes.PRO to IconMeaning.AllTools, Routes.MATCH_STATS to IconMeaning.MatchStats,
            Routes.REGULATION to IconMeaning.Regulation,
        ).forEach { (route, m) -> assertEquals(route, m, titleIconFor(route)) }
    }
}
