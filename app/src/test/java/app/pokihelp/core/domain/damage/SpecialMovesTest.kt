package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialMovesTest {
    private val chart = RealData.data.typeChart
    private val flat = Stats(100, 100, 100, 100, 100, 100)
    private val attacker = Battler(types = listOf("Water"), stats = flat)
    private val defender = Battler(types = listOf("Water"), stats = flat)
    private val singles = Field(doubles = false)

    private fun move(id: String, type: String, category: String, power: Int, target: String = "normal") =
        Move(id, id, type, category, power, 100, 10, 0, target, "")
    private fun plain(m: Move) = m.copy(id = "plain") // same numbers, no special rule
    private fun rolls(a: Battler, d: Battler, m: Move, f: Field = singles) = calcDamage(a, d, m, f, chart).rolls

    private val bodyPress = move("bodypress", "Fighting", "Physical", 80)
    private val foulPlay = move("foulplay", "Dark", "Physical", 95)
    private val psyshock = move("psyshock", "Psychic", "Special", 80)
    private val facade = move("facade", "Normal", "Physical", 70)
    private val weatherBall = move("weatherball", "Normal", "Special", 50)
    private val terrainPulse = move("terrainpulse", "Normal", "Special", 50)
    private val risingVoltage = move("risingvoltage", "Electric", "Special", 70)
    private val expandingForce = move("expandingforce", "Psychic", "Special", 80)

    @Test fun bodyPressUsesTheUsersDefenseAndItsStages() {
        val bulky = attacker.copy(stats = flat.copy(atk = 50, def = 150))
        val strong = attacker.copy(stats = flat.copy(atk = 150, def = 50))
        assertEquals(rolls(strong, defender, plain(bodyPress)), rolls(bulky, defender, bodyPress))
        assertEquals(
            rolls(strong.copy(boosts = mapOf(Stat.ATK to 2)), defender, plain(bodyPress)),
            rolls(bulky.copy(boosts = mapOf(Stat.DEF to 2)), defender, bodyPress),
        )
        // Intimidate (Attack -1) does not touch it. Choice Band still boosts it: getDamage resets attackStat to 'atk' by category
        // before runEvent('Modify' + statTable[attackStat]), so ModifyAtk runs, not ModifyDef (sim/battle-actions.ts, Showdown 24c80ee).
        assertEquals(rolls(bulky, defender, bodyPress), rolls(bulky.copy(boosts = mapOf(Stat.ATK to -1)), defender, bodyPress))
        assertEquals(
            rolls(strong.copy(item = "choiceband"), defender, plain(bodyPress)),
            rolls(bulky.copy(item = "choiceband"), defender, bodyPress),
        )
    }

    @Test fun foulPlayUsesTheTargetsAttackAndItsStages() {
        val weak = attacker.copy(stats = flat.copy(atk = 50))
        val target = defender.copy(stats = flat.copy(atk = 180), boosts = mapOf(Stat.ATK to 1))
        val asIfStrong = attacker.copy(stats = flat.copy(atk = 180), boosts = mapOf(Stat.ATK to 1))
        assertEquals(rolls(asIfStrong, defender, plain(foulPlay)), rolls(weak, target, foulPlay))
        // The user's own Attack and stages do not matter...
        assertEquals(rolls(weak, target, foulPlay), rolls(weak.copy(stats = flat.copy(atk = 250), boosts = mapOf(Stat.ATK to 6)), target, foulPlay))
        // ...but the user's burn still halves it.
        assertTrue(rolls(weak.copy(burned = true), target, foulPlay).max() < rolls(weak, target, foulPlay).max())
    }

    @Test fun psyshockHitsDefenseButStaysSpecial() {
        val frail = defender.copy(stats = flat.copy(def = 50, spd = 200))
        val mirror = defender.copy(stats = flat.copy(def = 200, spd = 50))
        assertEquals(rolls(attacker, mirror, plain(psyshock)), rolls(attacker, frail, psyshock))
        // Light Screen applies (it goes by category), Reflect does not.
        assertEquals(rolls(attacker, frail, psyshock), rolls(attacker, frail, psyshock, singles.copy(reflect = true)))
        assertTrue(rolls(attacker, frail, psyshock, singles.copy(lightScreen = true)).max() < rolls(attacker, frail, psyshock).max())
        // Sand raises a Rock type's Sp. Def, which Psyshock does not hit.
        val rock = frail.copy(types = listOf("Rock"))
        assertEquals(rolls(attacker, rock, psyshock), rolls(attacker, rock, psyshock, singles.copy(weather = Weather.SAND)))
    }

    @Test fun facadeDoublesWhenBurnedAndIgnoresTheBurnHalving() {
        assertEquals(rolls(attacker, defender, plain(facade).copy(power = 140)), rolls(attacker.copy(burned = true), defender, facade))
        assertEquals(rolls(attacker, defender, plain(facade)), rolls(attacker, defender, facade))
    }

    @Test fun weatherBallTakesTheWeathersTypeAndDoublesInPower() {
        for ((weather, type) in listOf(Weather.SUN to "Fire", Weather.RAIN to "Water", Weather.SAND to "Rock", Weather.SNOW to "Ice")) {
            val f = singles.copy(weather = weather)
            assertEquals(weather.name, rolls(attacker, defender, plain(weatherBall).copy(type = type, power = 100), f), rolls(attacker, defender, weatherBall, f))
        }
        assertEquals(rolls(attacker, defender, plain(weatherBall)), rolls(attacker, defender, weatherBall))
    }

    @Test fun terrainPulseNeedsAGroundedUser() {
        for ((terrain, type) in listOf(Terrain.ELECTRIC to "Electric", Terrain.GRASSY to "Grass", Terrain.PSYCHIC to "Psychic", Terrain.MISTY to "Fairy")) {
            val f = singles.copy(terrain = terrain)
            assertEquals(terrain.name, rolls(attacker, defender, plain(terrainPulse).copy(type = type, power = 100), f), rolls(attacker, defender, terrainPulse, f))
        }
        val floating = attacker.copy(grounded = false)
        val electric = singles.copy(terrain = Terrain.ELECTRIC)
        assertEquals(rolls(floating, defender, plain(terrainPulse), electric), rolls(floating, defender, terrainPulse, electric))
    }

    @Test fun risingVoltageDoublesIntoAGroundedTargetInElectricTerrain() {
        val f = singles.copy(terrain = Terrain.ELECTRIC)
        assertEquals(rolls(attacker, defender, plain(risingVoltage).copy(power = 140), f), rolls(attacker, defender, risingVoltage, f))
        val flying = defender.copy(grounded = false)
        assertEquals(rolls(attacker, flying, plain(risingVoltage), f), rolls(attacker, flying, risingVoltage, f))
        assertEquals(rolls(attacker, defender, plain(risingVoltage)), rolls(attacker, defender, risingVoltage))
    }

    @Test fun expandingForceInPsychicTerrain() {
        // BP: chain(Psychic Terrain 5325, own 6144) = 7987 -> pokeRound(80 * 7987/4096) = 156; base 22*156*100/100/50 + 2 = 70.
        assertEquals(70, calcDamage(attacker, defender, expandingForce, singles.copy(terrain = Terrain.PSYCHIC), chart).max)
        // In Doubles it hits both foes: pokeRound(70 * 0.75) = 52.
        assertEquals(52, calcDamage(attacker, defender, expandingForce, Field(doubles = true, terrain = Terrain.PSYCHIC), chart).max)
        // Without the terrain it is a plain 80 BP move: base 22*80*100/100/50 + 2 = 37.
        assertEquals(37, calcDamage(attacker, defender, expandingForce, singles, chart).max)
    }

    @Test fun statPicks() {
        assertEquals(Stat.DEF, offenseStat(bodyPress))
        assertEquals(Stat.ATK, offenseStat(foulPlay))
        assertEquals(Stat.SPA, offenseStat(psyshock))
        assertEquals(Stat.DEF, defenseStat(psyshock))
        assertEquals(Stat.SPD, defenseStat(weatherBall))
        assertEquals(Stat.DEF, defenseStat(bodyPress))
    }

    @Test fun specialMovesAreTheTwentyFour() {
        // The plan listed 23; Tail Slap is also multihit [2, 5] in Showdown (data/moves.ts) and is in the Champions data.
        assertEquals(
            setOf(
                "scaleshot", "bulletseed", "rockblast", "iciclespear", "dualwingbeat", "tripleaxel", "doublehit", "dragondarts",
                "populationbomb", "watershuriken", "pinmissile", "bonerush", "twinbeam", "tailslap", "bodypress", "foulplay", "psyshock",
                "psystrike", "secretsword", "facade", "weatherball", "expandingforce", "risingvoltage", "terrainpulse",
            ),
            SPECIAL_MOVES,
        )
        assertEquals(24, SPECIAL_MOVES.size)
    }

    @Test fun hitPowersFollowTheTable() {
        val axel = move("tripleaxel", "Ice", "Physical", 20)
        assertEquals(listOf(20, 40, 60), hitPowers(axel, null))
        assertEquals(listOf(20, 40), hitPowers(axel, 2))
        val seed = move("bulletseed", "Grass", "Physical", 25)
        assertEquals(listOf(25, 25, 25), hitPowers(seed, null))
        assertEquals(List(5) { 25 }, hitPowers(seed, 9)) // clamped to 5
        assertEquals(listOf(25, 25), hitPowers(seed, 1)) // clamped to 2
        assertEquals(List(10) { 20 }, hitPowers(move("populationbomb", "Normal", "Physical", 20), null))
        assertEquals(listOf(50, 50), hitPowers(move("dragondarts", "Dragon", "Physical", 50), 5)) // fixed at 2
        assertEquals(listOf(25, 25, 25), hitPowers(move("tailslap", "Normal", "Physical", 25), null))
        assertEquals(listOf(100), hitPowers(move("plain", "Normal", "Physical", 100), 3))
    }

    @Test fun moveDamageSumsTheHits() {
        val seed = move("bulletseed", "Grass", "Physical", 25)
        val one = calcDamage(attacker, defender, seed, singles, chart)
        val three = calcMoveDamage(attacker, defender, seed, singles, chart)
        assertEquals(3, three.hits.size)
        assertEquals(one.min * 3, three.min)
        assertEquals(one.max * 3, three.max)
        assertTrue(three.sameHits)
        val axel = calcMoveDamage(attacker, defender, move("tripleaxel", "Ice", "Physical", 20), singles, chart)
        val byHand = listOf(20, 40, 60).sumOf { calcDamage(attacker, defender, move("tripleaxel", "Ice", "Physical", it), singles, chart).max }
        assertEquals(byHand, axel.max)
        // An ordinary move is one hit, the same as calcDamage.
        assertEquals(rolls(attacker, defender, plain(facade)), calcMoveDamage(attacker, defender, plain(facade), singles, chart).rolls)
        assertEquals(1, calcMoveDamage(attacker, defender, plain(facade), singles, chart).hits.size)
    }
}
