package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private val earthquake = data.movesById.getValue("earthquake")

    private fun species(id: String) = data.speciesById.getValue(id)

    // Neutral 100 BP physical single-target move, for hand-computed cases.
    private val testMove = Move("test", "Test", "Normal", "Physical", 100, 100, 10, 0, "normal", "")
    private val flat = Stats(100, 100, 100, 100, 100, 100)
    private val plainAttacker = Battler(types = listOf("Water"), stats = flat)
    private val plainDefender = Battler(types = listOf("Water"), stats = flat)

    @Test fun stageMultipliers() {
        assertEquals(2.0 / 3, stageMultiplier(-1), 0.0)
        assertEquals(2.0, stageMultiplier(2), 0.0)
        assertEquals(0.25, stageMultiplier(-6), 0.0)
        assertEquals(1.0, stageMultiplier(0), 0.0)
    }

    @Test fun handoffGarchompEarthquakeIntoIncineroar() {
        // Atk: floor((130+32+20)*1.1) = 200 -> -1 stage: floor(200*2/3) = 133
        // Def: floor((90+32+20)*1.1) = 156; HP: 95+32+75 = 202
        // base = floor(floor(22*100*133/156)/50)+2 = floor(1875/50)+2 = 39
        // spread: pokeRound(39*0.75) = 29; rolls floor(29*r/100) = 24..29
        // STAB: 36..43; x2 (Ground vs Fire/Dark) = 72..86; Life Orb 5324/4096 = 94..112
        val garchomp = species("garchomp")
        val incineroar = species("incineroar")
        val attacker = Battler(
            types = garchomp.types,
            stats = statsAt50(garchomp.baseStats, Stats(0, 32, 0, 0, 0, 0), Nature.ADAMANT),
            boosts = mapOf(Stat.ATK to -1),
            item = "lifeorb",
        )
        val defender = Battler(
            types = incineroar.types,
            stats = statsAt50(incineroar.baseStats, Stats(32, 0, 32, 0, 0, 0), Nature.IMPISH),
            item = "sitrusberry",
        )
        val r = calcDamage(attacker, defender, earthquake, Field(doubles = true, spreadHitsMultiple = true), chart)
        assertEquals(202, r.defenderHp)
        assertEquals(2.0, r.effectiveness, 0.0)
        assertEquals(listOf(94, 94, 96, 96, 96, 101, 101, 101, 101, 104, 104, 104, 109, 109, 109, 112), r.rolls)
        assertEquals(94, r.min)
        assertEquals(112, r.max)
        assertEquals(94 * 100.0 / 202, r.minPercent, 1e-9)
        assertEquals(112 * 100.0 / 202, r.maxPercent, 1e-9)

        val ko = koChance(r.rolls, r.defenderHp, sitrus = true)!!
        assertEquals(2, ko.hits)
        assertEquals(20.0 / 256, ko.chance, 1e-12) // 0.078125
        assertEquals("7.8% chance to 2HKO", verdict(ko))
    }

    @Test fun spreadOnlyWhenHittingMultipleInDoubles() {
        val single = calcDamage(plainAttacker, plainDefender, testMove.copy(type = "Ground", target = "allAdjacent"),
            Field(doubles = true, spreadHitsMultiple = false), chart)
        val singlesBattle = calcDamage(plainAttacker, plainDefender, testMove.copy(type = "Ground", target = "allAdjacent"),
            Field(doubles = false), chart)
        val spread = calcDamage(plainAttacker, plainDefender, testMove.copy(type = "Ground", target = "allAdjacent"),
            Field(doubles = true, spreadHitsMultiple = true), chart)
        assertEquals(46, single.max)
        assertEquals(46, singlesBattle.max)
        assertEquals(34, spread.max) // pokeRound(46*0.75 = 34.5) rounds half down
    }

    @Test fun immunityGivesZeroRolls() {
        val garchomp = species("garchomp")
        val corviknight = species("corviknight")
        val attacker = Battler(garchomp.types, statsAt50(garchomp.baseStats, Stats(0, 32, 0, 0, 0, 0), Nature.ADAMANT))
        val defender = Battler(corviknight.types, statsAt50(corviknight.baseStats))
        val r = calcDamage(attacker, defender, earthquake, Field(), chart)
        assertEquals(0.0, r.effectiveness, 0.0)
        assertEquals(List(16) { 0 }, r.rolls)
        assertEquals("Not a KO within 4 hits", verdict(koChance(r.rolls, r.defenderHp)))
    }

    @Test fun plainHitRollsByHand() {
        // base = floor(floor(22*100*100/100)/50)+2 = 46; rolls floor(46*r/100)
        val r = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false), chart)
        assertEquals(listOf(39, 39, 40, 40, 40, 41, 41, 42, 42, 43, 43, 44, 44, 45, 45, 46), r.rolls)
        assertEquals(1.0, r.effectiveness, 0.0)
    }

    @Test fun reflectSinglesVsDoubles() {
        val singles = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false, reflect = true), chart)
        val doubles = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = true, reflect = true), chart)
        // singles: pokeRound(x*2048/4096); doubles: pokeRound(x*2732/4096)
        assertEquals(listOf(19, 19, 20, 20, 20, 20, 20, 21, 21, 21, 21, 22, 22, 22, 22, 23), singles.rolls)
        assertEquals(listOf(26, 26, 27, 27, 27, 27, 27, 28, 28, 29, 29, 29, 29, 30, 30, 31), doubles.rolls)
        // Screens do not apply on a crit or to the other category.
        val crit = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false, reflect = true, crit = true), chart)
        val noScreen = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false, crit = true), chart)
        assertEquals(noScreen.rolls, crit.rolls)
        val lightScreenOnPhysical = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false, lightScreen = true), chart)
        assertEquals(46, lightScreenOnPhysical.max)
    }

    @Test fun critIgnoresAttackDropsAndDefenseBoosts() {
        val field = Field(doubles = false, crit = true)
        val dropped = calcDamage(plainAttacker.copy(boosts = mapOf(Stat.ATK to -1)), plainDefender, testMove, field, chart)
        val neutral = calcDamage(plainAttacker, plainDefender, testMove, field, chart)
        val defBoosted = calcDamage(plainAttacker, plainDefender.copy(boosts = mapOf(Stat.DEF to 2)), testMove, field, chart)
        assertEquals(neutral.rolls, dropped.rolls)
        assertEquals(neutral.rolls, defBoosted.rolls)
        // crit: floor(46*1.5) = 69 is the top roll
        assertEquals(69, neutral.max)
        // A crit keeps a positive Atk stage.
        val boosted = calcDamage(plainAttacker.copy(boosts = mapOf(Stat.ATK to 1)), plainDefender, testMove, field, chart)
        assertTrue(boosted.max > neutral.max)
    }

    @Test fun itemsAndBoosts() {
        // Choice Band: Atk pokeRound(100*1.5) = 150; base = floor(floor(22*100*150/100)/50)+2 = 68
        val band = calcDamage(plainAttacker.copy(item = "choiceband"), plainDefender, testMove, Field(doubles = false), chart)
        assertEquals(68, band.max)
        // Specs do nothing for a physical move.
        val specs = calcDamage(plainAttacker.copy(item = "choicespecs"), plainDefender, testMove, Field(doubles = false), chart)
        assertEquals(46, specs.max)
        // Helping Hand: BP 150 -> same base as Band here.
        val hh = calcDamage(plainAttacker, plainDefender, testMove, Field(doubles = false, helpingHand = true), chart)
        assertEquals(68, hh.max)
        // Expert Belt only on super-effective: Fighting into Normal is 2x -> 92 * 4915/4096 = 110.4 -> 110
        val belt = Battler(listOf("Water"), flat, item = "expertbelt")
        val normalDefender = plainDefender.copy(types = listOf("Normal"))
        assertEquals(110, calcDamage(belt, normalDefender, testMove.copy(type = "Fighting"), Field(doubles = false), chart).max)
        assertEquals(46, calcDamage(belt, plainDefender, testMove, Field(doubles = false), chart).max)
        // Burn halves physical damage: pokeRound(46*0.5) = 23
        assertEquals(23, calcDamage(plainAttacker.copy(status = Status.BURN), plainDefender, testMove, Field(doubles = false), chart).max)
        // Burn does not halve Facade, and a status doubles its power: BP 200 -> base 22*200*100/100/50 + 2 = 90.
        assertEquals(90, calcDamage(plainAttacker.copy(status = Status.BURN), plainDefender, testMove.copy(id = "facade"), Field(doubles = false), chart).max)
        // STAB: pokeRound(46*1.5) = 69
        assertEquals(69, calcDamage(plainAttacker.copy(types = listOf("Normal")), plainDefender, testMove, Field(doubles = false), chart).max)
    }

    @Test fun weatherAndTerrain() {
        val fire = testMove.copy(type = "Fire")
        assertEquals(69, calcDamage(plainAttacker, plainDefender.copy(types = listOf("Normal")), fire, Field(doubles = false, weather = Weather.SUN), chart).max)
        assertEquals(23, calcDamage(plainAttacker, plainDefender.copy(types = listOf("Normal")), fire, Field(doubles = false, weather = Weather.RAIN), chart).max)
        // Grassy Terrain: BP pokeRound(100*5325/4096) = 130 -> base floor(floor(22*130*100/100)/50)+2 = 59
        val grass = testMove.copy(type = "Grass")
        val normalDefender = plainDefender.copy(types = listOf("Normal"))
        assertEquals(59, calcDamage(plainAttacker, normalDefender, grass, Field(doubles = false, terrain = Terrain.GRASSY), chart).max)
        assertEquals(46, calcDamage(plainAttacker.copy(grounded = false), normalDefender, grass, Field(doubles = false, terrain = Terrain.GRASSY), chart).max)
        assertEquals(59, calcDamage(plainAttacker, normalDefender, testMove.copy(type = "Electric"), Field(doubles = false, terrain = Terrain.ELECTRIC), chart).max)
        // Grassy halves Earthquake, Misty halves Dragon, into a grounded target: BP 50 -> base 24
        val eqSingle = testMove.copy(id = "earthquake", type = "Ground")
        assertEquals(24, calcDamage(plainAttacker, normalDefender, eqSingle, Field(doubles = false, terrain = Terrain.GRASSY), chart).max)
        assertEquals(24, calcDamage(plainAttacker, normalDefender, testMove.copy(type = "Dragon"), Field(doubles = false, terrain = Terrain.MISTY), chart).max)
        // Sand: Rock SpD x1.5 -> 150; base floor(floor(220000/150)/50)+2 = 31; Normal into Rock x0.5 -> 15
        val special = testMove.copy(category = "Special")
        val rock = plainDefender.copy(types = listOf("Rock"))
        assertEquals(15, calcDamage(plainAttacker, rock, special, Field(doubles = false, weather = Weather.SAND), chart).max)
        assertEquals(23, calcDamage(plainAttacker, rock, special, Field(doubles = false), chart).max)
        // Snow: Ice Def x1.5 -> base 31
        val ice = plainDefender.copy(types = listOf("Ice"))
        assertEquals(31, calcDamage(plainAttacker, ice, testMove, Field(doubles = false, weather = Weather.SNOW), chart).max)
    }

    @Test fun minimumDamageIsOne() {
        val weak = Battler(listOf("Water"), flat.copy(atk = 1))
        val wall = Battler(listOf("Water", "Dragon"), flat.copy(def = 999))
        // base 2 -> rolls 1..2 -> x0.25 floors to 0 -> clamped to 1
        val r = calcDamage(weak, wall, testMove.copy(type = "Fire", power = 10), Field(doubles = false), chart)
        assertEquals(0.25, r.effectiveness, 0.0)
        assertEquals(List(16) { 1 }, r.rolls)
    }
}
