package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.pro.prep.DefaultMassCalc
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.KoOdds
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.speed.SpeedMods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrepLogicTest {
    private val data = RealData.data
    private val calc = defaultInputs(data)

    @Test fun spLineListsStatsWithSpAndTheTotal() {
        assertEquals("HP 20 · Atk 32 · Def 6 · Spe 8 (66 of 66)", spLine(Stats(20, 32, 6, 0, 0, 8), 66))
        assertEquals("No SP (0 of 66)", spLine(Stats.ZERO, 66))
    }

    @Test fun goalLabelsReadPlainly() {
        assertEquals("Survive Garchomp Earthquake · 2 hits · always", goalLabel(data, Goal.Survive(calc.attacker, 2, Field(), 0.0, false)))
        assertEquals("KO Incineroar with Earthquake · 1 hit · 50% or more", goalLabel(data, Goal.Ko(calc.defender, "earthquake", 1, Field(), 0.5, true)))
        assertEquals("Outspeed Dragapult (213) · Tailwind", goalLabel(data, Goal.Outspeed(213, "Dragapult", SpeedMods(tailwind = true), false, false)))
        assertEquals("Slower than Speed 80 (80) · Trick Room", goalLabel(data, Goal.Outspeed(80, "Speed 80", SpeedMods(), true, false)))
    }

    @Test fun aCalcMegaBecomesItsBaseHoldingTheStone() {
        val mega = Side("charizardmegay", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "charizarditey", "heatwave")
        val slot = sideToSlot(data, mega)
        assertEquals("charizard", slot.speciesId)
        assertEquals("charizarditey", slot.item)
        assertEquals(listOf("heatwave", null, null, null), slot.moves)
        assertEquals("charizardmegay", slotSide(data, slot)!!.speciesId)
    }

    @Test fun aTeamSlotIsTheSetAndItsFirstSupportedMoveAttacks() {
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("protect", "earthquake", null, null))
        val set = prepSetFromTeam(data, Team("t", "Sand", listOf(slot, TeamSlot())), 0)!!
        assertEquals("earthquake", set.side.moveId)
        assertEquals("Sand, slot 1", set.source)
        assertNull(prepSetFromTeam(data, Team("t", "Sand", listOf(slot, TeamSlot())), 1))
    }

    @Test fun aRowOpensTheCalcWithThatMatchupEitherWay() {
        val inc = MetaFixtures.mon(
            "incineroar", 1, 0.4, items = listOf(Share("sitrusberry", 0.6)), abilities = listOf(Share("intimidate", 1.0)),
            moves = listOf(Share("flareblitz", 0.9), Share("knockoff", 0.8)), spreads = listOf(SpreadShare("Impish:32/0/32/0/2/0", 1.0)),
        )
        val threats = threatSets(MetaFixtures.format(inc), data, 1)
        val mine = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        val row = DefaultMassCalc.run(data, mine, threats, MassOptions(doubles = true)).single()
        val mineIn = massCalcInputs(data, mine, row, mineAttacks = true, doubles = true, countIntimidate = true)!!
        assertEquals("garchomp", mineIn.attacker.speciesId)
        assertEquals("earthquake", mineIn.attacker.moveId)
        assertEquals(Nature.IMPISH, mineIn.defender.nature)
        assertEquals(true, mineIn.defender.intimidate)
        val theirsIn = massCalcInputs(data, mine, row, mineAttacks = false, doubles = true, countIntimidate = false)!!
        assertEquals("incineroar", theirsIn.attacker.speciesId)
        assertEquals(row.theirHit!!.moveId, theirsIn.attacker.moveId)
        assertEquals(false, theirsIn.attacker.intimidate)
    }

    @Test fun oddsNotesSayWhatCritsAndMissesChange() {
        val rockSlide = OddsHit(calc.attacker.copy(moveId = "rockslide"), Field(), 0.9, 1.0 / 24, false)
        val odds = KoOdds(byTurn = listOf(0.1, 0.8), noCrits = listOf(0.05, 0.759), alwaysHit = listOf(0.12, 0.898))
        assertEquals(listOf("Crits add 4.1%", "Misses cost 9.8% (Rock Slide, 90% accuracy)"), oddsNotes(data, odds, listOf(rockSlide), true, true))
        assertEquals(emptyList<String>(), oddsNotes(data, odds, listOf(rockSlide), false, false))
        assertEquals("KO by end of turn 2: 87.9%", turnLine(1, 0.879))
    }

    @Test fun intimidateLowersPhysicalAttackOnly() {
        assertEquals(-1, withIntimidate(data, calc.attacker, -1).boost) // Earthquake
        assertEquals(0, withIntimidate(data, calc.attacker.copy(moveId = "dracometeor"), -1).boost)
        assertEquals(0, withIntimidate(data, calc.attacker.copy(moveId = "bodypress"), -2).boost)
        assertEquals("crit 1/24", critWord(1.0 / 24))
        assertEquals("always crits", critWord(1.0))
    }

    @Test fun aPartnerUsesMyTeamBuildElseAMaxAttackBuild() {
        val mine = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 2, 0, 0, 32, 0), listOf("fakeout", "flareblitz", null, null))
        val fromTeam = partnerSide(data, listOf(mine), "incineroar")
        assertEquals(Nature.CAREFUL, fromTeam.nature)
        assertEquals("fakeout", fromTeam.moveId)
        val fresh = partnerSide(data, emptyList(), "incineroar")
        assertEquals(Nature.ADAMANT, fresh.nature)
        assertEquals(32, fresh.sp.atk)
    }
}
