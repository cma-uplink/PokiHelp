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
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.withOneTarget
import app.pokihelp.feature.speed.SpeedMods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        val options = MassOptions(doubles = true)
        val row = DefaultMassCalc.run(data, mine, threats, options).single()
        val mineIn = massCalcInputs(data, mine, row, mineAttacks = true, options)!!
        assertEquals("garchomp", mineIn.attacker.speciesId)
        assertEquals("earthquake", mineIn.attacker.moveId)
        assertEquals(Nature.IMPISH, mineIn.defender.nature)
        assertEquals(false, mineIn.defender.intimidate) // the plain matchup, as the row
        assertEquals(row.myHit!!.maxPercent, damageOf(data, mineIn).maxPercent, 1e-9)
        val theirsIn = massCalcInputs(data, mine, row, mineAttacks = false, options)!!
        assertEquals("incineroar", theirsIn.attacker.speciesId)
        assertEquals(row.theirHit!!.moveId, theirsIn.attacker.moveId)
        assertEquals(false, theirsIn.attacker.intimidate)
    }

    // 0.23: the drops reach the calc as each side's stepper stage on its move's attack stat, so the page shows them and matches the row.
    @Test fun theOpenedCalcCarriesTheDropsOnTheStepper() {
        val inc = MetaFixtures.mon(
            "incineroar", 1, 0.4, abilities = listOf(Share("intimidate", 1.0)),
            moves = listOf(Share("flareblitz", 0.9)), spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 1.0)),
        )
        val threats = threatSets(MetaFixtures.format(inc), data, 1)
        val mine = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        val options = MassOptions(doubles = true, theirAtkDrop = true, mySpaDrop = true)
        val row = DefaultMassCalc.run(data, mine, threats, options).single()
        val theirsIn = massCalcInputs(data, mine, row, mineAttacks = false, options)!!
        assertEquals(-1, theirsIn.attacker.boost) // Flare Blitz, Atk -1
        assertEquals(0, theirsIn.attacker.intimidated)
        assertEquals(0, theirsIn.defender.boost) // your Sp. Atk drop: Earthquake is physical
        val d = damageOf(data, theirsIn)
        assertEquals(row.theirHit!!.minPercent, d.minPercent, 1e-9)
        assertEquals(row.theirHit!!.maxPercent, d.maxPercent, 1e-9)
        val mineIn = massCalcInputs(data, mine, row, mineAttacks = true, options)!!
        assertEquals(0, mineIn.attacker.boost)
        assertEquals(-1, mineIn.defender.boost) // their drop rides along for the calc's swap
        assertEquals(row.myHit!!.maxPercent, damageOf(data, mineIn).maxPercent, 1e-9)
    }

    @Test fun oddsNotesSayWhatCritsAndMissesChange() {
        val rockSlide = OddsHit(calc.attacker.copy(moveId = "rockslide"), Field(), 0.9, 1.0 / 24, false)
        val odds = KoOdds(byTurn = listOf(0.1, 0.8), noCrits = listOf(0.05, 0.759), alwaysHit = listOf(0.12, 0.898))
        assertEquals(listOf("Crits add 4.1%", "Misses cost 9.8% (Rock Slide at 90%)"), oddsNotes(data, odds, listOf(rockSlide), true, true))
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

    @Test fun aCalcSetIsAFreshBuild() {
        val tired = calc.copy(attacker = calc.attacker.copy(hpPercent = 40, status = app.pokihelp.core.domain.damage.Status.BURN, burned = true, boost = 2))
        val side = prepSetFromCalc(data, tired).side
        assertEquals(100, side.hpPercent)
        assertEquals(app.pokihelp.core.domain.damage.Status.NONE, side.status)
        assertEquals(false, side.burned)
        assertEquals(0, side.boost)
    }

    @Test fun aSpreadGoesOnlyToTheSlotThatStillHoldsThatPokemon() {
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.HARDY, Stats.ZERO, listOf("earthquake", null, null, null))
        val team = Team("t", "Sand", listOf(slot))
        val saved = applySpread(data, team, 0, "garchomp", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32))!!
        assertEquals(Nature.JOLLY, saved.slots[0].nature)
        assertNull(applySpread(data, team.copy(slots = listOf(slot.copy(speciesId = "incineroar"))), 0, "garchomp", Nature.JOLLY, Stats.ZERO))
        assertNull(applySpread(data, team, 3, "garchomp", Nature.JOLLY, Stats.ZERO))
    }

    @Test fun outspeedStartsWithScarfWhenTheSetHoldsOne() {
        assertEquals(true, scarfDefault(calc.attacker.copy(item = "choicescarf")))
        assertEquals(false, scarfDefault(calc.attacker))
    }

    @Test fun safelyTurnsFailuresIntoResultsButKeepsCancels() = kotlinx.coroutines.runBlocking {
        assertEquals(true, safely { error("stale id") }.isFailure)
        assertEquals(3, safely { 3 }.getOrNull())
        val cancelled = runCatching { safely { throw kotlinx.coroutines.CancellationException("stop") } }
        assertEquals(true, cancelled.exceptionOrNull() is kotlinx.coroutines.CancellationException)
    }

    @Test fun sandAndGrassyChipsSetTheField() {
        assertEquals(app.pokihelp.core.domain.damage.Weather.SAND, withSand(Field(), true).weather)
        assertEquals(app.pokihelp.core.domain.damage.Weather.NONE, withSand(withSand(Field(), true), false).weather)
        assertEquals(app.pokihelp.core.domain.damage.Weather.RAIN, withSand(Field(weather = app.pokihelp.core.domain.damage.Weather.RAIN), false).weather)
        assertEquals(app.pokihelp.core.domain.damage.Terrain.GRASSY, withGrassy(Field(), true).terrain)
    }

    @Test fun koOddsStartsEmptyForAnAttackerWithNoMove() {
        val ditto = calc.copy(attacker = Side("ditto", Nature.HARDY, Stats.ZERO, null, null))
        val st = KoOddsState()
        st.start(data, PrepStart(prepSetFromCalc(data, ditto), ditto))
        assertEquals(emptyList<Side>(), st.turn1)
        assertNull(app.pokihelp.core.domain.pro.prep.oddsHit(data, ditto.attacker, ditto.defender, Field()))
    }

    @Test fun changingTheTargetLeavesNoIntimidateBehind() {
        val st = KoOddsState()
        st.start(data, PrepStart(prepSetFromCalc(data, calc), calc))
        assertEquals(-1, st.intimidate) // default calc target is an Intimidate Incineroar
        st.setTarget(data, "garchomp")
        assertEquals(0, st.intimidate)
        assertEquals("garchomp", st.defender!!.speciesId)
    }

    @Test fun theOneTargetSwitchShowsForASpreadHitInDoubles() {
        val eq = OddsHit(calc.attacker, Field(), 1.0, 0.0, false)
        val claw = OddsHit(calc.attacker.copy(moveId = "dragonclaw"), Field(), 1.0, 0.0, false)
        assertTrue(hasSpreadHit(data, Field(), listOf(claw, eq)))
        assertFalse(hasSpreadHit(data, Field(), listOf(claw)))
        assertFalse(hasSpreadHit(data, Field(doubles = false), listOf(eq))) // Singles: never a spread cut
        assertEquals(false, withOneTarget(Field(), true).spreadHitsMultiple)
        assertEquals(Field(), withOneTarget(withOneTarget(Field(), true), false))
    }

    @Test fun vsTheMetaSaysWhenItsUsageIsAnotherRegulations() {
        val md = MetaFixtures.format() // the app's regulation (Reg M-D)
        assertNull(vsMetaUsageNote(data, md))
        assertEquals("Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet.", vsMetaUsageNote(data, md.copy(regulation = "Reg M-C")))
    }

    @Test fun vsTheMetaNamesTheMovesItSkipsAndWhy() {
        // Incineroar can't learn Knock Off in Champions; Parting Shot is a status move, left out by design and not listed.
        val inc = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.BOLD, Stats.ZERO, listOf("fakeout", "flareblitz", "knockoff", "partingshot"))
        assertEquals(listOf("fakeout", "flareblitz"), slotMoves(data, inc))
        assertEquals("Knock Off: can't learn, skipped.", skippedMovesLine(data, inc))
        assertEquals("Knock Off, Moonblast: can't learn, skipped.", skippedMovesLine(data, inc.copy(moves = listOf("knockoff", "flareblitz", "moonblast", null))))
        val gambit = TeamSlot("kingambit", "defiant", null, Nature.ADAMANT, Stats.ZERO, listOf("kowtowcleave", "metalburst", "nosuchmove", "protect"))
        assertEquals("Metal Burst: the calc can't work it out, skipped. nosuchmove: not in the game data, skipped.", skippedMovesLine(data, gambit))
        assertNull(skippedMovesLine(data, inc.copy(moves = listOf("fakeout", "flareblitz", "partingshot", null))))
    }

    @Test fun aTurnLineSplitsIntoLabelAndChance() {
        assertEquals("KO by end of turn 2", turnLabel(1))
        assertEquals("${turnLabel(1)}: 87.9%", turnLine(1, 0.879))
    }
}
