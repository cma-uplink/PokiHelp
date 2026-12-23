package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.feature.teams.brainui.suggestedItemRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 2 Task 9: items players run come first with their share; rule items stay the app's pick. */
class UsageItemsTest {
    @Test fun usageItemsComeFirst() {
        val a = usageBrain().itemsFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect")), 0)
        assertEquals(listOf("sitrusberry", "colburberry"), a.suggested.take(2).map { it.itemId })
        assertEquals(0.7451, a.suggested.first().usage!!, 1e-4)
        assertEquals("On 75% of sets", a.suggested.first().reasons.first().text)
    }

    @Test fun itemClauseStillHolds() {
        val a = usageBrain().itemsFor(six(mon("farigiraf", "trickroom"), mon("incineroar", item = "sitrusberry")), 0)
        assertTrue(a.suggested.none { it.itemId == "sitrusberry" }); assertEquals("sitrusberry", a.betterButTaken?.itemId)
    }

    @Test fun noUsageMeansAppPicks() = assertTrue(brain().itemsFor(six(mon("farigiraf")), 0).suggested.all { it.usage == null })

    @Test fun rowsKeepTheShare() {
        val team = six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect"))
        val rows = suggestedItemRows(usageBrain().itemsFor(team, 0), team, 0, data)
        assertEquals(0.7451, rows.first().usage!!, 1e-4)
        assertNull(suggestedItemRows(brain().itemsFor(team, 0), team, 0, data).first().usage)
    }
}
