package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Applying what an engine found, and Undo: both touch only the slots the engine changed, and only while nobody changed them. */
class SlotsChangeTest {
    private val data = RealData.data
    private val team = listOf(TeamSlot("garchomp", item = "lifeorb"), TeamSlot("incineroar", item = "sitrusberry"), TeamSlot("farigiraf"), TeamSlot(), TeamSlot(), TeamSlot())
    private fun List<TeamSlot>.with(i: Int, s: TeamSlot) = mapIndexed { n, x -> if (n == i) s else x }
    private val found = team.with(0, team[0].copy(item = "yacheberry"))
    private val change = slotsChange(team, found)

    @Test fun onlyTheChangedSlotsAreHeld() {
        assertEquals(setOf(0), change.now.keys)
        assertTrue(slotsChange(team, team).now.isEmpty())
        assertNull(applySlots(data, team, slotsChange(team, team)))
    }

    @Test fun applyKeepsALaterEditOfAnotherSlot() {
        val edited = team.with(2, team[2].copy(item = "leftovers"))
        assertEquals(found.with(2, edited[2]), applySlots(data, edited, change))
    }

    @Test fun applyRefusesASlotThatChanged() = assertNull(applySlots(data, team.with(0, TeamSlot("rillaboom")), change))

    @Test fun applyRefusesATeamItWouldBreak() {
        // Somebody else took the item meanwhile: Item Clause.
        assertNull(applySlots(data, team.with(1, team[1].copy(item = "yacheberry")), change))
    }

    @Test fun undoTakesBackOnlyTheChange() {
        val later = found.with(2, team[2].copy(item = "leftovers"))
        assertEquals(team.with(2, later[2]), undoSlots(data, later, change))
        assertNull("the slot was edited since", undoSlots(data, found.with(0, found[0].copy(item = "leftovers")), change))
    }

    @Test fun theMessageCountsWhatChanged() {
        assertEquals("Changed 1 Pokémon", improvedLine(team, found))
        assertEquals("Changed 2 Pokémon", improvedLine(team, found.with(2, team[2].copy(item = "leftovers"))))
    }
}
