package app.pokihelp.core.domain.pro.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.defenderBattler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KoOddsTest {
    private val data = RealData.data
    private val base = defaultInputs(data) // Garchomp Earthquake into Intimidate Incineroar with Sitrus
    private val none = EndOfTurn(leftovers = false, grassyHeal = false, sandChip = false)
    private fun hit(a: Side, field: Field = Field(), acc: Double = 1.0, crit: Double = 0.0, perHit: Boolean = false) = OddsHit(a, field, acc, crit, perHit)
    private fun twoTurns(defender: Side, h: OddsHit, crits: Boolean = false, acc: Boolean = false, hp: Double = 100.0) =
        OddsInput(defender, hp, listOf(OddsTurn(listOf(h), none), OddsTurn(listOf(h), none)), crits, acc)

    @Test fun equalsKoByUseWithCritsAndAccuracyOff() {
        val cases = listOf(
            base, // Sitrus, Intimidate
            base.copy(attacker = base.attacker.copy(moveId = "dragonclaw"), defender = Side("dragonite", Nature.HARDY, Stats.ZERO, null, null)), // Multiscale
            base.copy(attacker = Side("dragapult", Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 32), null, "dragondarts"), defender = base.defender.copy(item = null)), // two hits
            base.copy(attacker = base.attacker.copy(moveId = "stoneedge"), defender = Side("garchomp", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "focussash", null)), // Sash
        )
        for (c in cases) {
            val md = damageOf(data, c)
            val odds = koOdds(data, twoTurns(c.defender, hit(c.attacker, c.field, acc = 0.8, crit = 0.5)))
            assertEquals(md.koByUse(2, c.defender.item == "sitrusberry"), odds.byTurn)
            assertEquals(odds.byTurn, odds.noCrits)
            assertEquals(odds.byTurn, odds.alwaysHit)
        }
    }

    @Test fun critAndMissMixturesMatchABruteForceSum() {
        // Singles, no items, no Intimidate: two uses, each a miss (10%), a crit (1/8) or a normal hit, 16 rolls each.
        val c = base.copy(attacker = base.attacker.copy(item = null, moveId = "rockslide"), defender = base.defender.copy(item = null, intimidate = false), field = Field(doubles = false))
        val normal = damageOf(data, c).rolls
        val crit = damageOf(data, c.copy(field = c.field.copy(crit = true))).rolls
        val hp = damageOf(data, c).defenderHp
        val outcomes = listOf(0 to 0.1) + normal.map { it to 0.9 * (7.0 / 8) / 16 } + crit.map { it to 0.9 * (1.0 / 8) / 16 }
        val one = outcomes.filter { it.first >= hp }.sumOf { it.second }
        val two = outcomes.sumOf { (a, p) -> outcomes.sumOf { (b, q) -> if (a >= hp || a + b >= hp) p * q else 0.0 } }
        val odds = koOdds(data, twoTurns(c.defender, hit(c.attacker, c.field, acc = 0.9, crit = 1.0 / 8), crits = true, acc = true))
        assertEquals(one, odds.byTurn[0], 1e-12)
        assertEquals(two, odds.byTurn[1], 1e-12)
        assertTrue(odds.noCrits[1] < odds.byTurn[1])
        assertTrue(odds.alwaysHit[1] > odds.byTurn[1])
    }

    @Test fun tripleAxelChecksAccuracyOnEveryHit() {
        val c = CalcInputs(Side("weavile", Nature.JOLLY, Stats(0, 32, 0, 0, 0, 32), null, "tripleaxel"), Side("garchomp", Nature.HARDY, Stats.ZERO, null, null), Field(doubles = false))
        val md = damageOf(data, c)
        assertTrue(md.multiAccuracy)
        val h = oddsHit(data, c.attacker, c.defender, c.field)!!
        assertEquals(0.9, h.accuracy, 1e-12)
        assertTrue(h.perHitAccuracy)
        val odds = koOdds(data, OddsInput(c.defender, 100.0, listOf(OddsTurn(listOf(h), none)), countCrits = false, countAccuracy = true))
        assertEquals(md.koByUse(1, false, accuracy = true)[0], odds.byTurn[0], 1e-12)
    }

    @Test fun endOfTurnRunsSandThenGrassyThenLeftovers() {
        val d = base.defender.copy(item = "leftovers") // Incineroar: not sand-immune, grounded
        val maxHp = damageOf(data, base).defenderHp
        val chipPercent = (maxHp / 16 - 0.5) * 100.0 / maxHp // start exactly at one sand chip (ceil)
        fun odds(end: EndOfTurn, hp: Double) = koOdds(data, OddsInput(d, hp, listOf(OddsTurn(emptyList(), end)), false, false)).byTurn.single()
        assertEquals(1.0, odds(EndOfTurn(leftovers = true, grassyHeal = true, sandChip = true), chipPercent), 0.0) // healed only after the chip
        assertEquals(0.0, odds(EndOfTurn(leftovers = true, grassyHeal = true, sandChip = false), chipPercent), 0.0)
        val rock = Side("tyranitar", Nature.HARDY, Stats.ZERO, null, null)
        assertEquals(0.0, koOdds(data, OddsInput(rock, 1.0, listOf(OddsTurn(emptyList(), EndOfTurn(false, false, true))), false, false)).byTurn.single(), 0.0)
    }

    @Test fun theEndOfTurnRunsInOrderAndSkipsWhatDoesNothing() {
        fun battler(id: String, ability: String? = null) = defenderBattler(data, Side(id, Nature.HARDY, Stats.ZERO, null, null, ability = ability))
        val inc = battler("incineroar", "intimidate")
        val max = inc.stats.hp
        val all = EndOfTurn(leftovers = true, grassyHeal = true, sandChip = true, leechSeed = true, poison = true, burn = true)
        assertEquals(listOf(-(max / 16), max / 16, max / 16, -(max / 8), -(max / 8)), endOfTurnSteps(inc, all, 0)) // Fire: no burn
        assertEquals(listOf(-(max / 16) * 2), endOfTurnSteps(inc, none.copy(badPoison = true), 1))
        assertEquals(emptyList<Int>(), endOfTurnSteps(battler("rillaboom"), none.copy(leechSeed = true), 0))
        assertEquals(emptyList<Int>(), endOfTurnSteps(battler("kingambit"), none.copy(poison = true, sandChip = true), 0)) // Steel
        val clef = battler("clefable", "magicguard")
        assertEquals(emptyList<Int>(), endOfTurnSteps(clef, none.copy(leechSeed = true, poison = true, burn = true, sandChip = true), 0))
        val heal = battler("garchomp", "poisonheal")
        assertEquals(listOf(heal.stats.hp / 8), endOfTurnSteps(heal, none.copy(poison = true), 0))
        val chomp = battler("garchomp")
        assertEquals(listOf(-(chomp.stats.hp / 16)), endOfTurnSteps(chomp, none.copy(burn = true), 0))
    }

    @Test fun poisonCanBringTheSitrusAndThenTheKo() {
        val d = base.defender.copy(item = "sitrusberry")
        val max = damageOf(data, base).defenderHp
        fun odds(hp: Double, turns: Int) = koOdds(data, OddsInput(d, hp, List(turns) { OddsTurn(emptyList(), none.copy(poison = true)) }, false, false)).byTurn.last()
        assertEquals(1.0, odds((max / 8 - 0.5) * 100.0 / max, 1), 0.0) // exactly one hit of poison left
        assertEquals(0.0, odds(55.0, 4), 0.0) // the berry is eaten on the way down
        assertEquals(1.0, odds(45.0, 4), 0.0) // half or less at the start: the berry is long gone
    }

    @Test fun endOfTurnHealingKeepsATargetAlive() {
        // Two Earthquakes over two turns, with and without Leftovers: healing can only lower the KO chance.
        val d = base.defender.copy(item = null, intimidate = false)
        val h = hit(base.attacker)
        val plain = koOdds(data, OddsInput(d, 100.0, listOf(OddsTurn(listOf(h), none), OddsTurn(listOf(h), none)), false, false)).byTurn[1]
        val lefties = EndOfTurn(leftovers = true, grassyHeal = false, sandChip = false)
        val healed = koOdds(data, OddsInput(d.copy(item = "leftovers"), 100.0, listOf(OddsTurn(listOf(h), lefties), OddsTurn(listOf(h), lefties)), false, false)).byTurn[1]
        assertTrue(healed <= plain)
    }

    @Test fun critTableIdsExistAndStagesStack() {
        // Showdown's critRatio 2 moves (data/moves.ts at the pipeline's commit); some are not in Champions yet.
        val showdown = setOf(
            "aeroblast", "aircutter", "aquacutter", "attackorder", "blazekick", "crabhammer", "crosschop", "crosspoison", "drillrun",
            "esperwing", "ivycudgel", "karatechop", "leafblade", "nightslash", "poisontail", "psychocut", "razorleaf", "razorwind",
            "shadowclaw", "skyattack", "slash", "snipeshot", "spacialrend", "stoneedge", "triplearrows",
        )
        assertEquals(showdown, HIGH_CRIT_MOVES)
        listOf("stoneedge", "leafblade", "nightslash", "drillrun", "psychocut", "shadowclaw").forEach { assertTrue("$it missing", it in data.movesById) }
        listOf("flowertrick", "frostbreath", "stormthrow").forEach { assertTrue("$it should always crit", data.movesById.getValue(it).willCrit) }
        assertEquals(1.0 / 24, critRate(data, "earthquake", null, null), 0.0)
        assertEquals(1.0 / 8, critRate(data, "stoneedge", null, null), 0.0)
        assertEquals(1.0 / 8, critRate(data, "earthquake", "scopelens", null), 0.0)
        assertEquals(0.5, critRate(data, "stoneedge", "scopelens", null), 0.0)
        assertEquals(1.0, critRate(data, "flowertrick", null, null), 0.0)
        assertEquals(38, oddsStartHp(76, 50.0))
        assertEquals(39, oddsStartHp(77, 50.0))
    }

    @Test fun twoTurnsOfThreeHitsIsFast() {
        val partner = Side("incineroar", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 2), null, "flareblitz")
        val d = Side("kingambit", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 2), "sitrusberry", null)
        val hits = listOf(base.attacker, partner, base.attacker.copy(moveId = "rockslide")).map { oddsHit(data, it, d, Field())!! }
        val input = OddsInput(d, 100.0, listOf(OddsTurn(hits, none), OddsTurn(hits, EndOfTurn(true, true, true))), countCrits = true, countAccuracy = true)
        repeat(3) { koOdds(data, input) } // warm up
        val ms = cpuMs { koOdds(data, input) }
        println("PERF koOdds $ms ms (thread CPU)")
        assertTrue("koOdds took $ms ms of CPU", ms < 60) // spec 11.2 JVM limit
    }

    @Test fun aPartnersHitDoesNotCountAsTheNextAttackersOwnUse() {
        // Fake Out lands first; Draco Meteor's first use must still be at full SpA (its own -2 comes only after it lands).
        val def = Side("incineroar", Nature.HARDY, Stats.ZERO, null, null)
        val fakeOut = Side("incineroar", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 2), null, "fakeout")
        val draco = Side("garchomp", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), null, "dracometeor")
        val fo = damageOf(data, CalcInputs(fakeOut, def, Field())).hits.single().rolls
        val dm = damageOf(data, CalcInputs(draco, def, Field())).hits.single().rolls
        val maxHp = app.pokihelp.feature.calc.defenderBattler(data, def).stats.hp
        val percent = (fo.average() + dm.average()) * 100.0 / maxHp
        val startHp = oddsStartHp(maxHp, percent)
        val expected = fo.sumOf { f -> dm.count { d -> f + d >= startHp } } / 256.0
        assertTrue("the test needs a real roll, got $expected", expected > 0.0 && expected < 1.0)
        val odds = koOdds(data, OddsInput(def, percent, listOf(OddsTurn(listOf(hit(fakeOut), hit(draco)), none)), countCrits = false, countAccuracy = false))
        assertEquals(expected, odds.byTurn.single(), 1e-12)
    }

    @Test fun aHitWithNoMoveDoesNothingAndArmorStopsCrits() {
        val ditto = Side("ditto", Nature.HARDY, Stats.ZERO, null, null)
        val odds = koOdds(data, twoTurns(base.defender, hit(ditto), crits = true, acc = true))
        assertEquals(listOf(0.0, 0.0), odds.byTurn)
        val shell = Side("torkoal", Nature.HARDY, Stats.ZERO, null, null).copy(ability = "shellarmor")
        assertEquals(0.0, oddsHit(data, base.attacker.copy(moveId = "stoneedge"), shell, Field())!!.critRate, 0.0)
        assertEquals(1.0 / 8, oddsHit(data, base.attacker.copy(moveId = "stoneedge"), base.defender, Field())!!.critRate, 0.0)
    }
    @Test fun aSpreadHitOnOneTargetDoesFullDamage() {
        // Doubles Earthquake: x0.75 on two targets, full damage when it hits one (the switch sets spreadHitsMultiple = false).
        fun odds(field: Field) = koOdds(data, twoTurns(base.defender, oddsHit(data, base.attacker, base.defender, field)!!, hp = 60.0)).byTurn
        val both = odds(Field(doubles = true))
        val one = odds(Field(doubles = true, spreadHitsMultiple = false))
        assertEquals(odds(Field(doubles = false)), one) // the same as Singles: no spread cut
        assertTrue("$one vs $both", one.zip(both).all { (a, b) -> a >= b } && one != both)
    }
}
