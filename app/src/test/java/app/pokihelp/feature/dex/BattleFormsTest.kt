package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.inDex
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.attackerBattler
import app.pokihelp.feature.calc.canBring
import app.pokihelp.feature.calc.defenderBattler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Forms a Pokemon only takes in battle: the Dex shows them, a team holds their base. */
class BattleFormsTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun everyBattleFormIsInTheDexWithANoteAndNoTeamHoldsIt() {
        val forms = data.species.filter { it.isBattleOnly && it.status == "legal" }
        assertTrue(forms.map { it.id }.containsAll(listOf("aegislashblade", "mimikyubusted", "palafinhero", "morpekohangry")))
        for (f in forms) {
            assertTrue(f.id, f.inDex)
            assertNotNull(f.id, battleFormNote(f))
            assertFalse(f.id, canBring(f))
            assertEquals(f.baseSpecies, anchorTarget(data, f.id)?.speciesId)
            assertEquals(f.baseSpecies, newMemberSlot(data, f.id)?.speciesId)
            assertTrue(f.id, f in formGroup(data, sp(f.baseSpecies)))
        }
        assertNull(battleFormNote(sp("aegislash")))
    }

    @Test fun theDexFoldsThemIntoTheirBaseUntilFormsAreShown() {
        val (shown, hidden) = foldForms(listOf(sp("aegislash"), sp("aegislashblade"), sp("mimikyu"), sp("mimikyubusted")), data)
        assertEquals(listOf("aegislash", "mimikyu"), shown.map { it.id })
        assertEquals(mapOf("aegislash" to 1, "mimikyu" to 1), hidden)
    }

    @Test fun aegislashHitsAsBladeAndIsHitAsShield() {
        val side = Side("aegislash", Nature.SERIOUS, Stats.ZERO, null, "ironhead")
        val hits = attackerBattler(data, side, data.movesById.getValue("ironhead"), false).stats
        val taken = defenderBattler(data, side).stats
        assertEquals(160, hits.atk)
        assertEquals(70, taken.atk)
        assertEquals(160, taken.def)
        assertEquals(hits.hp, taken.hp)
        assertEquals(hits.spe, taken.spe)
    }
}
