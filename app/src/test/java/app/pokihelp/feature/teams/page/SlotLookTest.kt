package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.slotStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class SlotLookTest {
    private val data = RealData.data
    private fun view(slot: TeamSlot) = buildEditorState(Team("t", "T", listOf(slot) + List(5) { TeamSlot() }), data).slots[0]
    private val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("highhorsepower", "poltergeist", "drainpunch", "protect"))

    @Test fun aShinySlotLooksShinyOnlyWhenItIsOurs() {
        val v = view(golurk.copy(shiny = true))
        assertTrue(slotLook(v)!!.shiny); assertFalse(slotLook(v, own = false)!!.shiny)
        assertEquals("golurk-mega", slotLook(v)!!.spriteId)
    }

    @Test fun golurkHoldingGolurkiteShowsMegaGolurk() {
        val v = view(golurk)
        assertEquals("golurk", v.species!!.id); assertEquals("golurkmega", v.form!!.id)
        assertEquals(SlotLook("Mega Golurk", "golurk-mega", listOf("Ground", "Ghost")), slotLook(v))
        assertEquals("unseenfist", v.megaAbility!!.id); assertEquals("After Mega Evolving: Unseen Fist", megaAbilityLabel(v.megaAbility!!))
        assertEquals(statsAt50(Stats(89, 159, 105, 70, 105, 55), golurk.sp, Nature.ADAMANT, data.rules.maxSpPerStat), v.stats)
        assertEquals(listOf("ironfist", "klutz", "noguard"), v.abilities.map { it.id })
        assertEquals("golurk", v.slot.speciesId); assertEquals("ironfist", v.slot.ability)
    }

    @Test fun removingTheStoneSwitchesBack() {
        val v = view(golurk.copy(item = null))
        assertEquals(SlotLook("Golurk", "golurk", listOf("Ground", "Ghost")), slotLook(v)); assertNull(v.megaAbility)
        assertEquals(slotStats(data, golurk), v.stats)
    }

    @Test fun charizardFollowsTheStoneItHolds() {
        val c = TeamSlot("charizard", "blaze", "charizarditex")
        assertEquals(listOf("Fire", "Dragon"), slotLook(view(c))!!.types); assertEquals("toughclaws", view(c).megaAbility!!.id)
        assertEquals(listOf("Fire", "Flying"), slotLook(view(c.copy(item = "charizarditey")))!!.types)
    }

    @Test fun emptySlotHasNoLook() = assertNull(slotLook(view(TeamSlot())))
}
