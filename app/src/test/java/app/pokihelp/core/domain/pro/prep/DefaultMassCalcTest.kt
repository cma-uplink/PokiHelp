package app.pokihelp.core.domain.pro.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultMassCalcTest {
    private val data = RealData.data
    private val spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 0.5), SpreadShare("Impish:32/0/32/0/2/0", 0.3), SpreadShare("Careful:32/0/2/0/32/0", 0.2))
    private val incineroar = MetaFixtures.mon(
        "incineroar", 1, 0.4, items = listOf(Share("sitrusberry", 0.6)), abilities = listOf(Share("intimidate", 0.95)),
        moves = listOf(Share("fakeout", 0.9), Share("partingshot", 0.8), Share("flareblitz", 0.7), Share("knockoff", 0.6), Share("protect", 0.3)),
        spreads = spreads,
    )
    private val scarfChomp = MetaFixtures.mon(
        "garchomp", 2, 0.3, items = listOf(Share("choicescarf", 0.5)), abilities = listOf(Share("roughskin", 0.9)),
        moves = listOf(Share("earthquake", 1.0), Share("dragonclaw", 0.8), Share("rockslide", 0.7), Share("stompingtantrum", 0.4)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 1.0)),
    )
    private val format = MetaFixtures.format(incineroar, scarfChomp)
    private val threats = threatSets(format, data, 10)
    private val mine = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect"))
    private val doubles = MassOptions(doubles = true)

    @Test fun factoryReturnsTheRealMassCalc() = assertSame(DefaultMassCalc, MassCalcs.create())

    @Test fun rowsKeepTheUsageOrderAndAreDeterministic() {
        val rows = DefaultMassCalc.run(data, mine, threats, doubles.copy(spreads = 3))
        assertEquals(listOf("incineroar", "garchomp"), rows.map { it.threat.mon.id })
        assertEquals(rows, DefaultMassCalc.run(data, mine, threats, doubles.copy(spreads = 3)))
    }

    @Test fun threeSpreadsWeightTheKoChanceByShare() {
        val row = DefaultMassCalc.run(data, mine, threats, doubles.copy(spreads = 3)).first()
        val cell = row.myHit!!
        val species = battleSpecies(data, threats.first().slot)!!
        val me = memberSide(data, mine, battleSpecies(data, mine)!!).copy(moveId = cell.moveId)
        val parsed = DefaultMassCalc.threatSpreads(data, threats.first(), 3)
        assertEquals(listOf(0.5, 0.3, 0.2), parsed.map { it.second })
        // The default is the plain matchup: Incineroar's own Intimidate is not counted.
        val results = parsed.map { (slot, w) -> damageOf(data, CalcInputs(me, memberSide(data, slot, species).copy(intimidate = false), Field(doubles = true))) to w }
        val weighted = (0 until MAX_HITS).map { i -> results.sumOf { (md, w) -> w * md.koByUse(MAX_HITS, true)[i] } }
        assertEquals(koResultOf(weighted), cell.ko)
        assertEquals(results.minOf { it.first.minPercent }, cell.minPercent, 1e-9)
        assertEquals(results.maxOf { it.first.maxPercent }, cell.maxPercent, 1e-9)
        // One spread is the most common one alone: a narrower range.
        val one = DefaultMassCalc.run(data, mine, threats, doubles).first().myHit!!
        assertTrue(one.maxPercent - one.minPercent <= cell.maxPercent - cell.minPercent)
    }

    @Test fun theirHitUsesTheirMostUsedDamagingMoves() {
        val row = DefaultMassCalc.run(data, mine, threats, doubles).first()
        assertTrue(row.theirHit!!.moveId in setOf("fakeout", "flareblitz", "knockoff"))
    }

    // 0.23: no ability Intimidate by default, either way: the numbers are the plain calc of the two sides with Intimidate off.
    @Test fun theDefaultIsThePlainMatchupWithNoIntimidateEitherWay() {
        val row = DefaultMassCalc.run(data, mine, threats, doubles).first() // Incineroar, Intimidate
        val me = memberSide(data, mine, battleSpecies(data, mine)!!).copy(intimidate = false)
        val them = memberSide(data, DefaultMassCalc.threatSpreads(data, threats.first(), 1).first().first, battleSpecies(data, threats.first().slot)!!)
        assertTrue(them.intimidate) // its slot has Intimidate: the default must not count it
        val plain = them.copy(intimidate = false)
        val field = broughtField(data, me, plain, true)
        val mine1 = damageOf(data, CalcInputs(me.copy(moveId = row.myHit!!.moveId), plain, field))
        val theirs = damageOf(data, CalcInputs(plain.copy(moveId = row.theirHit!!.moveId), me, field))
        assertEquals(mine1.minPercent, row.myHit!!.minPercent, 1e-9)
        assertEquals(mine1.maxPercent, row.myHit!!.maxPercent, 1e-9)
        assertEquals(theirs.minPercent, row.theirHit!!.minPercent, 1e-9)
        assertEquals(theirs.maxPercent, row.theirHit!!.maxPercent, 1e-9)
        // The cheat sheet still counts each side's own Intimidate.
        assertTrue(DefaultMassCalc.run(data, mine, threats, doubles.copy(abilityIntimidate = true)).first().myHit!!.maxPercent < row.myHit!!.maxPercent)
    }

    @Test fun theirAttackDropLowersAPhysicalThreatAndLeavesASpecialOneAlone() {
        val gardevoir = MetaFixtures.mon(
            "gardevoir", 3, 0.2, abilities = listOf(Share("telepathy", 1.0)), moves = listOf(Share("moonblast", 1.0), Share("psychic", 0.8)),
            spreads = listOf(SpreadShare("Modest:2/0/0/32/0/32", 1.0)),
        )
        val both = threatSets(MetaFixtures.format(incineroar, gardevoir), data, 10)
        val plain = DefaultMassCalc.run(data, mine, both, doubles)
        val dropped = DefaultMassCalc.run(data, mine, both, doubles.copy(theirAtkDrop = true))
        assertEquals(listOf("incineroar", "gardevoir"), dropped.map { it.threat.mon.id })
        assertTrue(dropped[0].theirHit!!.maxPercent < plain[0].theirHit!!.maxPercent) // physical: Atk -1
        assertEquals(plain[1].theirHit, dropped[1].theirHit) // Moonblast: untouched
        assertEquals(plain.map { it.myHit }, dropped.map { it.myHit }) // their drop never changes your hit
        // Your Attack drop lowers your physical hit, not theirs.
        val mineDropped = DefaultMassCalc.run(data, mine, both, doubles.copy(myAtkDrop = true))
        assertTrue(mineDropped[0].myHit!!.maxPercent < plain[0].myHit!!.maxPercent)
        assertEquals(plain.map { it.theirHit }, mineDropped.map { it.theirHit })
    }

    @Test fun yourSpAtkDropLowersYourSpecialHit() {
        val gardevoir = TeamSlot("gardevoir", "telepathy", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), listOf("moonblast", null, null, null))
        val plain = DefaultMassCalc.run(data, gardevoir, threats, doubles).first().myHit!!
        val dropped = DefaultMassCalc.run(data, gardevoir, threats, doubles.copy(mySpaDrop = true)).first().myHit!!
        assertTrue(dropped.maxPercent < plain.maxPercent)
        assertEquals(plain, DefaultMassCalc.run(data, gardevoir, threats, doubles.copy(myAtkDrop = true)).first().myHit) // Attack drop: no change
        assertEquals(plain, DefaultMassCalc.run(data, gardevoir, threats, doubles.copy(theirSpaDrop = true)).first().myHit)
    }

    @Test fun aDropGoesThroughTheThreatsOwnAbility() {
        val clear = MetaFixtures.mon(
            "metagross", 1, 0.4, abilities = listOf(Share("clearbody", 1.0)), moves = listOf(Share("ironhead", 1.0)),
            spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 1.0)),
        )
        val defiant = MetaFixtures.mon(
            "kingambit", 1, 0.4, abilities = listOf(Share("defiant", 1.0)), moves = listOf(Share("ironhead", 1.0)),
            spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 1.0)),
        )
        fun theirMax(mon: app.pokihelp.core.data.meta.UsageMon, o: MassOptions) =
            DefaultMassCalc.run(data, mine, threatSets(MetaFixtures.format(mon), data, 1), o).single().theirHit!!.maxPercent
        assertEquals(theirMax(clear, doubles), theirMax(clear, doubles.copy(theirAtkDrop = true)), 1e-9) // Clear Body blocks it
        assertTrue(theirMax(defiant, doubles.copy(theirAtkDrop = true)) > theirMax(defiant, doubles)) // Defiant: Atk +1 overall
    }

    @Test fun icyWindSlowsAndPartingShotLowersBothAttacks() {
        val plain = DefaultMassCalc.run(data, mine, threats, doubles).first()
        val slow = DefaultMassCalc.run(data, mine, threats, doubles.copy(myIcyWind = true)).first()
        assertEquals(plain.speed.mine * 2 / 3, slow.speed.mine)
        assertEquals(plain.speed.theirs, slow.speed.theirs)
        assertEquals(plain.myHit, slow.myHit)
        val shot = DefaultMassCalc.run(data, mine, threats, doubles.copy(theirPartingShot = true)).first()
        val intimidated = DefaultMassCalc.run(data, mine, threats, doubles.copy(theirAtkDrop = true)).first()
        assertEquals(intimidated.theirHit!!.maxPercent, shot.theirHit!!.maxPercent, 1e-9) // Incineroar only hits physically
        assertTrue(shot.theirHit!!.maxPercent < plain.theirHit!!.maxPercent)
    }

    @Test fun speedCountsTheirScarf() {
        val chomp = DefaultMassCalc.run(data, mine, threats, doubles)[1]
        assertTrue(chomp.speed.theirs > chomp.speed.mine) // same Jolly 32 Spe, but theirs holds a Scarf
        assertEquals(Order.LAST, chomp.speed.order)
        assertTrue(speedWord(chomp.speed).startsWith("Slower "))
    }

    @Test fun thirtyThreatsWithThreeSpreadsIsFast() {
        val mons = data.species.filter { it.status == "legal" && !it.isMega && !it.isBattleOnly && defaultMoveId(data, it) != null }.take(30)
            .mapIndexed { i, s ->
                val moves = moveOptions(data, s).filter { it.supported }.take(6).map { Share(it.move.id, 0.5) }
                MetaFixtures.mon(s.id, i + 1, 0.3 - i * 0.005, moves = moves, abilities = listOf(Share(s.abilities.slot0, 1.0)), spreads = spreads)
            }
        val all = threatSets(MetaFixtures.format(*mons.toTypedArray()), data, 30)
        assertEquals(30, all.size)
        val options = doubles.copy(spreads = 3)
        repeat(2) { DefaultMassCalc.run(data, mine, all, options) } // warm up
        val ms = cpuMs { DefaultMassCalc.run(data, mine, all, options) }
        println("PERF mass calc $ms ms (thread CPU)")
        assertTrue("mass calc took $ms ms of CPU", ms < 150) // spec 11.2 JVM limit
    }

    @Test fun aSetWithNoDamagingMoveGivesRowsNotACrash() {
        val ditto = TeamSlot("ditto", "imposter", null, Nature.HARDY, Stats.ZERO, listOf("transform", null, null, null))
        val rows = DefaultMassCalc.run(data, ditto, threats, doubles)
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.myHit == null })
    }
}
