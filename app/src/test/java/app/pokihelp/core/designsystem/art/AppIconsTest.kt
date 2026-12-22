package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.feature.pro.ProTool
import app.pokihelp.feature.pro.icon
import app.pokihelp.ui.Routes
import app.pokihelp.ui.titleIconFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.IdentityHashMap

/** Spec F5: one icon per meaning, and every tool its own icon. */
class AppIconsTest {
    @Test fun everyMeaningHasAnIcon() = assertEquals(IconMeaning.entries.toSet(), AppIcons.all.keys)

    /** Keys grouped by the very same icon object (identity, not equality), keeping only the groups that share one. */
    private fun <K> sharing(pairs: List<Pair<K, ImageVector>>): List<List<K>> {
        val groups = IdentityHashMap<ImageVector, MutableList<K>>()
        pairs.forEach { (k, v) -> groups.getOrPut(v) { mutableListOf() }.add(k) }
        return groups.values.filter { it.size > 1 }
    }

    @Test fun oneIconPerMeaning() =
        assertEquals("meanings sharing one icon", emptyList<List<IconMeaning>>(), sharing(AppIcons.all.toList()))

    @Test fun everyToolHasItsOwnIcon() {
        assertEquals("tools sharing one icon", emptyList<List<ProTool>>(), sharing(ProTool.entries.map { it to it.icon }))
        val icons = Collections.newSetFromMap(IdentityHashMap<ImageVector, Boolean>()).apply { ProTool.entries.forEach { add(it.icon) } }
        assertEquals(ProTool.entries.size, icons.size)
    }

    /** Registry voxels drawn in a button or a sheet row keep their colours: PixelIcon tints only one-colour glyphs. */
    @Test fun voxelsKeepTheirColoursAsGlyphs() = VoxelIcons.all.forEach { (n, v) -> assertTrue(n, PixelIcons.isColoured(v)) }

    @Test fun toolsDontBorrowTabIcons() {
        val tabs = listOf(VoxelIcons.home, VoxelIcons.dex, VoxelIcons.calc, VoxelIcons.teams, VoxelIcons.meta)
        // The damage calc is the Calc tab itself, so it keeps the tab's icon.
        assertSame(VoxelIcons.calc, ProTool.CALC.icon)
        (ProTool.entries - ProTool.CALC).forEach { t -> assertFalse("${t.name} borrows a tab icon", tabs.any { it === t.icon }) }
    }

    /** Spec F5: voxel at 28dp for destinations and tools. */
    @Test fun everyToolIsAVoxel() = ProTool.entries.forEach { t -> assertTrue(t.name, VoxelIcons.all.values.any { it === t.icon }) }

    @Test fun lookupReadsTheRegistry() = IconMeaning.entries.forEach { assertSame(it.name, AppIcons.all.getValue(it), AppIcons[it]) }

    /** Spec F5: a detail page's title shows no icon. */
    @Test fun detailScreensHaveNoTitleIcon() = listOf(Routes.ABILITY, Routes.ITEM, Routes.MOVE).forEach { assertNull(it, titleIconFor(it)) }

    /** Spec F5: a tool's title shows that tool's own icon, never its tab's. */
    @Test fun toolScreensShowTheirOwnIcon() {
        mapOf(
            Routes.SPEED to ProTool.SPEED, Routes.TYPE_CHART to ProTool.TYPE_CHART, Routes.COUNTERS to ProTool.COUNTERS,
            Routes.BEST_SIX to ProTool.BEST_SIX, Routes.COLLECTION to ProTool.MY_POKEMON, Routes.MATCH_FINDER to ProTool.MATCHUP,
            Routes.TRACKER to ProTool.TRACKER, Routes.REPLAY to ProTool.REPLAY, Routes.OPTIMIZER to ProTool.OPTIMIZER,
            Routes.MASS_CALC to ProTool.MASS_CALC, Routes.KO_ODDS to ProTool.KO_ODDS, Routes.TEAM_SHEET to ProTool.TEAM_SHEET,
            Routes.MATCHES to ProTool.MATCH_LOG, Routes.SEASONS to ProTool.SEASONS, Routes.DRILLS to ProTool.DRILLS,
        ).forEach { (route, tool) -> assertSame(route, tool.icon, titleIconFor(route)) }
        mapOf(
            Routes.SETTINGS to IconMeaning.Settings, Routes.PRO to IconMeaning.AllTools, Routes.MATCH_STATS to IconMeaning.MatchStats,
            Routes.REGULATION to IconMeaning.Regulation,
        ).forEach { (route, m) -> assertSame(route, AppIcons[m], titleIconFor(route)) }
    }
}
