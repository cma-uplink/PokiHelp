package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.feature.teams.slotWithSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
        // 0.18.0 B2: the most used nature (Bold, 11% summed), then its top spread; the Calm spread tops the list at 5% alone.
        assertEquals(Nature.BOLD, a.nature); assertEquals(Stats(32, 0, 20, 0, 14, 0), a.sp)
        assertEquals("Bold's most used spread: 3% of sets", a.spReasons.first().text)
    }

    @Test fun usageNatureIsTheMostUsedNatureNotTheTopSpread() { // 0.18.0 B2
        val slot = mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")
        val a = usageBrain().buildFor(six(slot), 0)
        assertEquals(Nature.BOLD, a.nature)                 // Bold 11.3% summed vs Calm 5.05% (Smogon Reg M-C Nov 2026)
        assertEquals(Stats(32, 0, 20, 0, 14, 0), a.sp)      // Bold's top listed spread
        assertEquals("Most used nature: Bold, 11% of sets", a.natureReasons.first().text)
        // Tips and the popular facts on the same card agree.
        assertEquals(a.nature, usageBrain().builds.usageOf(slot)!!.natures.first().first)
    }

    @Test fun aLiveShapedRowTakesItsTopNature() { // 0.18.0 B2: Battle Data Doubles, 23 Dec 2026
        val row = SlotUsage(emptyList(), emptyList(), emptyList(), listOf(Nature.BOLD to 0.289, Nature.CALM to 0.213),
            listOf(Nature.CALM to Stats(31, 0, 15, 0, 20, 0), Nature.BOLD to Stats(29, 0, 14, 0, 23, 0)), live = true, source = "Test", pairingGuessed = false)
        val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
        val slot = mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")
        val p = adv.completeBuild(slot, slot.moves.mapNotNull { it?.let(data.movesById::get) }, adv.needs(emptyList()))
        assertEquals(Nature.BOLD, p.slot.nature); assertEquals(Stats(29, 0, 14, 0, 23, 0), p.slot.sp)
    }

    @Test fun attackerSpeedAlwaysNamesATarget() = brain().roster.filter { it.baseStats.atk >= 110 || it.baseStats.spa >= 110 }.take(25).forEach { s ->
        val a = brain().buildFor(six(slotWithSpecies(TeamSlot(), s)), 0)
        if (a.sp.spe > 0 && SlotRole.TRICK_ROOM_SETTER !in roleOf(a.moves.map { data.movesById.getValue(it.moveId) }, s, null, true)) assertTrue(s.id, a.spReasons.any { "outspeeds" in it.text })
    }

    private val all = setOf(0, 1, 2, 3)

    @Test fun usageSpreadNeverFightsTheSetsAttacks() { // review I-1: Farigiraf's top spread is Calm (−Atk, 0 Atk SP)
        val a = usageBrain().buildFor(six(mon("farigiraf", "earthquake", "doubleedge", "highhorsepower", "psychicfangs", ability = "armortail")), 0, keep = all)
        assertNotEquals(Stat.ATK, a.nature.minus); assertTrue(a.sp.toString(), a.sp.atk > 0)
        // The mirror and the 0-SP rule, on hand-built rows: the first spread fights the set, the second fits.
        val modest = Nature.MODEST to Stats(4, 0, 0, 32, 0, 30); val jolly0 = Nature.JOLLY to Stats(4, 0, 0, 0, 30, 32)
        val adamant = Nature.ADAMANT to Stats(4, 32, 0, 0, 0, 30); val timid = Nature.TIMID to Stats(4, 0, 0, 32, 0, 30)
        fun row(vararg s: Pair<Nature, Stats>) = SlotUsage(emptyList(), emptyList(), emptyList(), emptyList(), s.toList(), live = false, source = "Test", pairingGuessed = false, spreadShares = s.map { 0.1 })
        fun built(usage: SlotUsage, slot: TeamSlot): Pair<Nature, Stats> {
            val adv = BuildAdvisor(data, true, brain().threats, usageFor = { usage })
            val p = adv.completeBuild(slot, slot.moves.mapNotNull { it?.let(data.movesById::get) }, adv.needs(emptyList()))
            return p.slot.nature to p.slot.sp
        }
        val chomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect")
        assertEquals(adamant, built(row(modest, adamant), chomp)) // −Atk on a physical set
        assertEquals(adamant, built(row(jolly0, adamant), chomp)) // no Atk SP on a physical set
        assertEquals(timid, built(row(adamant, timid), mon("gengar", "shadowball", "sludgebomb", "dazzlinggleam", "protect"))) // −SpA on a special set
    }

    @Test fun aShortSetWithoutTrickRoomIsNoSetter() { // review I-2: Trick Room on 97% of sets, not on this one
        // A row with no spreads, so no usage spread can hide the Trick Room reading.
        val m = data.movesById
        val row = SlotUsage(listOf(m.getValue("trickroom") to 0.97, m.getValue("helpinghand") to 0.60), emptyList(), emptyList(), emptyList(), emptyList(),
            live = false, source = "Test", pairingGuessed = false)
        val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
        fun built(vararg moves: String): Proposal { val slot = mon("farigiraf", *moves, ability = "armortail"); return adv.completeBuild(slot, moves.map(m::getValue), adv.needs(emptyList())) }
        fun texts(p: Proposal) = (p.natureReasons + p.spReasons).map { it.text }
        val short = built("psychic", "hypervoice")
        assertTrue(texts(short).toString(), texts(short).none { "Trick Room" in it }); assertNotEquals(Stat.SPE, short.slot.nature.minus)
        val setter = built("trickroom", "psychic")
        assertEquals(Stat.SPE, setter.slot.nature.minus); assertTrue(texts(setter).contains("Trick Room: no Speed SP"))
    }

    @Test fun supportGetsBulkAndNoAttackSp() { // Amoonguss is not in the data: Sinistcha is the Rage Powder support
        val a = brain().buildFor(six(mon("sinistcha", "ragepowder", "strengthsap", "matchagotcha", "protect")), 0)
        assertEquals(0, a.sp.atk); assertEquals(0, a.sp.spa); assertEquals(32, a.sp.hp)
    }
}
