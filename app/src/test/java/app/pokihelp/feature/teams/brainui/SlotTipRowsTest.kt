package app.pokihelp.feature.teams.brainui

import app.pokihelp.boards.SlotFixtures
import app.pokihelp.boards.TeamFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Tips for this slot" (T11): each tip as before and after, what "Use" and "Use all" change, and the set beside the popular one. */
class SlotTipRowsTest {
    private val data = SlotFixtures.data
    private val slots = SlotFixtures.team(SlotFixtures.older)
    private val slot = slots[3]
    private val tips by lazy { slotTips(TeamFixtures.brain.buildFor(slots, 3, slot.keep), slot, data) }

    @Test fun eachTipIsOneRowAndUsingItChangesOnlyThatPart() {
        val rows = tipRows(tips, slot, data)
        assertEquals(tips.count, rows.size)
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
        rows.forEach { r ->
            val next = withTip(slot, tips, r.key, data)
            assertNotEquals(r.part, slot, next)
            val changed = listOf(slot.moves != next.moves, slot.ability != next.ability, slot.nature != next.nature, slot.sp != next.sp).count { it }
            assertEquals(r.part, 1, changed)
        }
    }

    @Test fun useAllKeepsLockedMoves() {
        val all = withAllTips(slot, tips, data.speciesById.getValue("garchomp"), data)
        slot.keep.forEach { assertEquals(slot.moves[it], all.moves[it]) }
        assertTrue(all.sp.total <= data.rules.maxSpTotal)
    }

    @Test fun aGainIsNeverANothing() {
        val gains = tipGains(TeamFixtures.brain, slots, 3, tips, data)
        assertTrue((gains.keys - ALL_TIPS).all { k -> tipRows(tips, slot, data).any { it.key == k } })
        assertTrue(gains.values.all { it >= 0.05 })
    }

    @Test fun onlyTipsThatRaiseTheScoreAreOffered() {
        val gains = tipGains(TeamFixtures.brain, slots, 3, tips, data)
        val offered = tipRows(gainingTips(tips, gains), slot, data)
        assertEquals(gains.keys - ALL_TIPS, offered.map { it.key }.toSet())
        assertEquals(0, gainingTips(tips, emptyMap()).count)
    }

    @Test fun theSetBesideThePopularOneListsTheItemAndWhatDiffers() {
        val popular = TeamFixtures.brain.popularFor(slots, 3)!!
        val lines = setVsPopular(slot, popular, data)
        assertEquals("Item", lines.first().part)
        assertEquals("Choice Scarf", lines.first().mine)
        assertTrue(lines.toString(), lines.any { it.part == "Ability" && it.mine == "Sand Veil" })
        // A part that is the popular one already is not listed.
        val same = setVsPopular(slot.copy(ability = popular.ability!!.first.id), popular, data)
        assertTrue(same.none { it.part == "Ability" })
    }
}
