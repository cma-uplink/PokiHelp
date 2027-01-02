package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.teams.mostUsedFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class AbilityCardsTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private fun mv(vararg ids: String) = ids.map { data.movesById.getValue(it) }
    private val claw = sp("clawitzer")

    @Test fun synergyCountsTheBoostedMoves() {
        assertEquals("Mega Launcher boosts 3 of your 4 moves", abilitySynergy("megalauncher", mv("waterpulse", "darkpulse", "dragonpulse", "protect"), claw, data))
        assertEquals("Mega Launcher but no pulse moves", abilitySynergy("megalauncher", mv("icebeam", "muddywater", "flashcannon", "protect"), claw, data))
        assertEquals("Iron Fist but no punch moves", abilitySynergy("ironfist", mv("highhorsepower", "protect"), sp("golurk"), data))
        assertNull(abilitySynergy("intimidate", mv("fakeout"), sp("incineroar"), data))
        assertNull(abilitySynergy("megalauncher", emptyList(), claw, data))
    }

    @Test fun recommendedIsTheMostUsedElseTheBestBooster() {
        val inc = sp("incineroar"); val abil = listOf("blaze", "intimidate").map { data.abilitiesById.getValue(it) }
        val u = SlotUsage(emptyList(), listOf(abil[1] to 1.0, abil[0] to 0.0), emptyList(), emptyList(), emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)
        assertEquals("intimidate", recommendedAbility(abil, u, mv("fakeout"), inc))
        val golurk = sp("golurk"); val g = listOf("ironfist", "klutz", "noguard").map { data.abilitiesById.getValue(it) }
        assertEquals("ironfist", recommendedAbility(g, null, mv("drainpunch", "shadowpunch", "highhorsepower"), golurk))
        assertNull(recommendedAbility(g, null, mv("highhorsepower", "protect"), golurk))
    }

    @Test fun pickersReadTheChipsOwnRow() {
        val used = mostUsedFor(TeamSlot("incineroar"), parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()), true, data)!!
        val u = pickerUsage(used)!!
        assertEquals(used.first.moves, u.moves); assertEquals(used.first.items, u.items); assertEquals(used.second, u.source); assertFalse(u.pairingGuessed)
        assertNull(pickerUsage(null))
    }
}
