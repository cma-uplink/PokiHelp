package app.pokihelp.core.designsystem.art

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

/** Spec F5: one icon per meaning, and every tool its own icon. */
class AppIconsTest {
    @Test fun everyMeaningHasAnIcon() = assertEquals(IconMeaning.entries.toSet(), AppIcons.all.keys)

    @Test fun oneIconPerMeaning() {
        val shared = AppIcons.all.entries.groupBy({ System.identityHashCode(it.value) }, { it.key }).values.filter { it.size > 1 }
        assertEquals("meanings sharing one icon", emptyList<List<IconMeaning>>(), shared)
    }

    @Test fun everyToolHasItsOwnIcon() {
        val shared = ProTool.entries.groupBy({ System.identityHashCode(it.icon) }, { it }).values.filter { it.size > 1 }
        assertEquals("tools sharing one icon", emptyList<List<ProTool>>(), shared)
        assertEquals(ProTool.entries.size, ProTool.entries.map { it.icon }.toSet().size)
    }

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
