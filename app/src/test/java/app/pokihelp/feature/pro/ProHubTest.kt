package app.pokihelp.feature.pro

import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.feature.search.searchTools
import org.junit.Assert.assertEquals
import org.junit.Test

class ProHubTest {
    @Test fun twelveToolsInThreeGroups() {
        val all = proHubSections()
        assertEquals(listOf("Basics", "Battle", "Learn"), all.map { it.title })
        assertEquals(12, all.sumOf { it.tools.size })
        assertEquals(listOf(ProTool.TRACKER, ProTool.BOARD, ProTool.MATCH_LOG, ProTool.GUIDE, ProTool.DRILLS), all.drop(1).flatMap { it.tools })
        assertEquals("every tool once", ProTool.entries.toList(), all.flatMap { it.tools }.sorted())
    }

    @Test fun aToolBehindAFlagHides() {
        val off = proHubSections(ProFlags(tracker = false, ranked = false, drills = false))
        assertEquals(listOf(ProTool.BOARD, ProTool.GUIDE), off.drop(1).flatMap { it.tools }) // the Board and the Guide have no flag
    }

    /** What lost its tile stays findable by name. */
    @Test fun searchStillFindsTheFoldedPages() {
        val titles = searchTools().map { it.name }
        for (name in listOf("Vs the meta", "KO odds", "Season goals", "Counters", "Match log")) assertEquals(name, 1, titles.count { it == name })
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
