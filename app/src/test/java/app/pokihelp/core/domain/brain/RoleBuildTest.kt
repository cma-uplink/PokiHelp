package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.feature.teams.slotWithSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 2 Task 8: nature and Stat Points by role, usage spreads first, the Trick Room setter read from SlotRole. */
class RoleBuildTest {
    @Test fun trickRoomSetterGetsBulkAndNoAttackSp() { // spec item 12; plan 1's farigirafKeepsTrickRoomAndImprison owns the nature and Speed checks
        val team = six(mon("farigiraf", "trickroom", "imprison", "psychic", "protect", ability = "armortail"), mon("incineroar", "fakeout", "flareblitz", ability = "intimidate"), mon("garchomp", "earthquake", "rockslide"))
        val a = brain().buildFor(team, 0)
        assertEquals(0, a.sp.atk); assertEquals(0, a.sp.spa); assertEquals(32, a.sp.hp)
    }

    @Test fun usageSpreadComesFirst() {
        val a = usageBrain().buildFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")), 0)
        assertEquals(Nature.CALM, a.nature); assertEquals(Stats(31, 0, 15, 0, 20, 0), a.sp) // Smogon Reg M-C top spread, 5%
        assertTrue(a.spReasons.first().text.startsWith("Most used spread"))
    }

    @Test fun attackerSpeedAlwaysNamesATarget() = brain().roster.filter { it.baseStats.atk >= 110 || it.baseStats.spa >= 110 }.take(25).forEach { s ->
        val a = brain().buildFor(six(slotWithSpecies(TeamSlot(), s)), 0)
        if (a.sp.spe > 0 && SlotRole.TRICK_ROOM_SETTER !in roleOf(a.moves.map { data.movesById.getValue(it.moveId) }, s, null, true)) assertTrue(s.id, a.spReasons.any { "outspeeds" in it.text })
    }

    @Test fun supportGetsBulkAndNoAttackSp() { // Amoonguss is not in the data: Sinistcha is the Rage Powder support
        val a = brain().buildFor(six(mon("sinistcha", "ragepowder", "strengthsap", "matchagotcha", "protect")), 0)
        assertEquals(0, a.sp.atk); assertEquals(0, a.sp.spa); assertEquals(32, a.sp.hp)
    }
}
