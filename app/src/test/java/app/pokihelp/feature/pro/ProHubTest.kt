package app.pokihelp.feature.pro

import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MetaFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProHubTest {
    private val off = ProFlags(tracker = false, replay = false, prep = false, sheet = false, ranked = false, drills = false)

    @Test fun allFlagsOnShowsEverySectionInOrder() {
        val all = proHubSections(ProFlags(tracker = true, replay = true, prep = true, sheet = true, ranked = true, drills = true))
        assertEquals(listOf("Battle", "Prep", "Ranked", "Practice"), all.map { it.title })
        assertEquals(
            listOf(ProTool.TRACKER, ProTool.REPLAY, ProTool.OPTIMIZER, ProTool.MASS_CALC, ProTool.KO_ODDS, ProTool.TEAM_SHEET, ProTool.MATCH_LOG, ProTool.SEASONS, ProTool.DRILLS),
            all.flatMap { it.tools },
        )
    }

    @Test fun rowsFollowTheirFlagsAndEmptySectionsHide() {
        assertEquals(emptyList<ProSection>(), proHubSections(off))
        assertFalse(off.any)
        val sheetOnly = proHubSections(off.copy(sheet = true))
        assertEquals(listOf(ProSection("Prep", listOf(ProTool.TEAM_SHEET))), sheetOnly)
        assertEquals(listOf("Battle"), proHubSections(off.copy(replay = true)).map { it.title })
        assertTrue(off.copy(drills = true).any)
    }

    @Test fun everyRowButTeamSheetHasARoute() {
        assertEquals(listOf(ProTool.TEAM_SHEET), ProTool.entries.filter { it.route == null })
    }

    @Test fun percentAndTrendWords() {
        assertEquals("49.4%", percentText(0.4942))
        assertEquals("<0.1%", percentText(0.0004))
        assertEquals("0.1%", percentText(0.001))
        assertEquals("Up 3.1", trendText(Mover.RISING, 0.031))
        assertEquals("Down 1.2", trendText(Mover.FALLING, -0.012))
        assertEquals("New", trendText(Mover.NEW, 0.02))
        assertEquals("up 3.1 points", trendSpoken(Mover.RISING, 0.031))
        assertEquals("Nov 2026", monthText("2026-11"))
        assertEquals("Smogon · Reg M-D · Nov 2026 · 1630+ · 1,000 battles", usageSourceText("Smogon", MetaFixtures.format()))
    }
}
