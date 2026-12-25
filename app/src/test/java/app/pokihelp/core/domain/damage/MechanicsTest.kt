package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reference cases for the abilities, items and move conditions, worked by hand with the Smogon calc's Champions order
 * (calc/src/mechanics/champions.ts): base power and its chained modifiers (pokeRound, x.5 rounds down), then
 * floor(floor(22 * BP * A / D) / 50) + 2, the 16 rolls floor(base * r / 100), STAB, type, burn, then the final modifiers.
 *
 * The plain setup: every stat 100, a Water attacker into a Water defender (no STAB), a 100 BP Normal physical move, so
 * base = floor(2200 / 50) + 2 = 46 and the rolls run 39..46.
 */
class MechanicsTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private val flat = Stats(100, 100, 100, 100, 100, 100)
    private val atk = Battler(types = listOf("Water"), stats = flat)
    private val def = Battler(types = listOf("Water"), stats = flat)
    private val singles = Field(doubles = false)
    private val hit = Move("test", "Test", "Normal", "Physical", 100, 100, 10, 0, "normal", "")

    private fun dmg(a: Battler = atk, d: Battler = def, m: Move = hit, f: Field = singles) = calcDamage(a, d, m, f, chart)
    private fun data(id: String) = data.movesById.getValue(id)

    @Test fun slowStartHalvesAttackButNotSpecialAttack() {
        val slow = atk.copy(ability = "slowstart", abilityOn = true)
        assertTrue(dmg(a = slow).max < dmg().max)
        val special = hit.copy(category = "Special")
        assertEquals(dmg(m = special).max, dmg(a = slow, m = special).max)
    }

    @Test fun plainSetupIs39To46() {
        assertEquals(39, dmg().min)
        assertEquals(46, dmg().max)
    }

    @Test fun knockOffGainsHalfAgainOnlyWhenTheTargetHasARemovableItem() {
        val knock = hit.copy(id = "knockoff", type = "Dark", power = 65, flags = listOf("contact"))
        // 65 * 6144 / 4096 = 97.5 -> pokeRound 97; base floor(22 * 97 / 50) + 2 = 44
        val held = dmg(d = def.copy(item = "leftovers"), m = knock)
        assertEquals(44, held.max)
        assertEquals(37, held.min)
        assertTrue(held.effects.any { it.id == "knockoff" && it.note == "×1.5" })
        // No item: floor(22 * 65 / 50) + 2 = 30
        assertEquals(30, dmg(m = knock).max)
        // Its own Mega Stone can't be knocked off: no bonus.
        assertEquals(30, dmg(d = def.copy(item = "garchompite", itemRemovable = false), m = knock).max)
    }

    @Test fun multiscaleHalvesOnlyAtFullHp() {
        val ms = def.copy(ability = "multiscale")
        // pokeRound(46 * 0.5) = 23, pokeRound(39 * 0.5) = 19.5 -> 19
        assertEquals(23, dmg(d = ms).max)
        assertEquals(19, dmg(d = ms).min)
        assertEquals(46, dmg(d = ms.copy(hpPercent = 99)).max)
        // Mold Breaker ignores it.
        assertEquals(46, dmg(a = atk.copy(ability = "moldbreaker"), d = ms).max)
    }

    @Test fun levitateMakesEarthquakeMiss() {
        val eq = data("earthquake")
        val r = dmg(d = def.copy(types = listOf("Normal"), ability = "levitate"), m = eq)
        assertEquals(0.0, r.effectiveness, 0.0)
        assertEquals("levitate", r.blockedBy)
        assertTrue(dmg(a = atk.copy(ability = "moldbreaker"), d = def.copy(types = listOf("Normal"), ability = "levitate"), m = eq).max > 0)
        // Air Balloon too, and an Iron Ball grounds the holder.
        assertEquals("airballoon", dmg(d = def.copy(types = listOf("Normal"), item = "airballoon"), m = eq).blockedBy)
    }

    @Test fun ironBallMakesGroundNeutralOnAFlyingType() {
        // Showdown (Iron Ball onEffectiveness): a grounded Flying type drops only the Flying immunity, so the other type
        // still counts. The Smogon calc turns the whole hit into 1x instead (Skarmory 1x), which is wrong.
        val eq = data("earthquake")
        assertEquals(2.0, dmg(d = def.copy(types = listOf("Steel", "Flying"), item = "ironball"), m = eq).effectiveness, 0.0)
        assertEquals(1.0, dmg(d = def.copy(types = listOf("Water", "Flying"), item = "ironball"), m = eq).effectiveness, 0.0)
        assertEquals(2.0, dmg(d = def.copy(types = listOf("Fire", "Flying"), item = "ironball"), m = eq).effectiveness, 0.0)
        assertEquals(0.5, dmg(d = def.copy(types = listOf("Grass", "Flying"), item = "ironball"), m = eq).effectiveness, 0.0)
        assertEquals(1.0, dmg(d = def.copy(types = listOf("Flying"), item = "ironball"), m = eq).effectiveness, 0.0)
        assertEquals(0.0, dmg(d = def.copy(types = listOf("Steel", "Flying")), m = eq).effectiveness, 0.0)
        assertEquals(2.0, dmg(d = def.copy(types = listOf("Steel"), item = "ironball"), m = eq).effectiveness, 0.0) // no Flying: unchanged
    }

    @Test fun hugePowerDoublesAttack() {
        // A = 200: base floor(4400 / 50) + 2 = 90; min floor(90 * 0.85) = 76
        val r = dmg(a = atk.copy(ability = "hugepower"))
        assertEquals(90, r.max)
        assertEquals(76, r.min)
        assertEquals(46, dmg(a = atk.copy(ability = "hugepower"), m = hit.copy(category = "Special")).max) // physical only
    }

    @Test fun toughClawsBoostsContactMovesOnly() {
        // 100 * 5325 / 4096 = 130.0 -> 130; base floor(2860 / 50) + 2 = 59
        val claws = atk.copy(ability = "toughclaws")
        assertEquals(59, dmg(a = claws, m = hit.copy(flags = listOf("contact"))).max)
        assertEquals(46, dmg(a = claws).max)
    }

    @Test fun technicianBoostsMovesOf60BpOrLess() {
        val tech = atk.copy(ability = "technician")
        // 60 * 1.5 = 90: floor(1980 / 50) + 2 = 41
        assertEquals(41, dmg(a = tech, m = hit.copy(power = 60)).max)
        // 61 stays 61: floor(1342 / 50) + 2 = 28
        assertEquals(28, dmg(a = tech, m = hit.copy(power = 61)).max)
    }

    @Test fun lowKickScalesWithTheTargetsWeight() {
        val lowKick = data("lowkick")
        val normal = def.copy(types = listOf("Normal")) // Fighting into Normal: x2
        // 200 kg or more: 120 BP -> floor(2640 / 50) + 2 = 54, x2 = 108
        assertEquals(108, dmg(d = normal.copy(weightKg = 220.0), m = lowKick).max)
        // 60 kg: 80 BP -> floor(1760 / 50) + 2 = 37, x2 = 74
        assertEquals(74, dmg(d = normal.copy(weightKg = 60.0), m = lowKick).max)
        // Float Stone halves the weight: 220 -> 110 kg, 100 BP -> floor(2200 / 50) + 2 = 46, x2 = 92
        assertEquals(92, dmg(d = normal.copy(weightKg = 220.0, item = "floatstone"), m = lowKick).max)
    }

    @Test fun eruptionAtHalfHpHasHalfPower() {
        val eruption = data("eruption")
        val target = def.copy(types = listOf("Normal"))
        // floor(150 * 50 / 100) = 75 BP: floor(1650 / 50) + 2 = 35
        assertEquals(35, dmg(a = atk.copy(hpPercent = 50), d = target, m = eruption).max)
        // Full HP: 150 BP -> floor(3300 / 50) + 2 = 68
        assertEquals(68, dmg(d = target, m = eruption).max)
    }

    @Test fun aResistBerryHalvesTheSuperEffectiveFirstHit() {
        val fire = hit.copy(type = "Fire")
        val grass = def.copy(types = listOf("Grass"))
        // x2: 78..92; Occa Berry x0.5: 39..46
        assertEquals(92, dmg(d = grass, m = fire).max)
        val berry = dmg(d = grass.copy(item = "occaberry"), m = fire)
        assertEquals(46, berry.max)
        assertEquals(39, berry.min)
        // Only against its type, and only when it is super effective.
        assertEquals(46, dmg(d = def.copy(types = listOf("Normal"), item = "occaberry"), m = fire).max)
        // A later use: the berry is gone.
        val use = calcMoveDamage(atk, grass.copy(item = "occaberry"), fire, singles, chart)
        assertEquals(46, use.hits.single().max)
        assertEquals(92, use.later.single().max)
    }

    @Test fun sheerForceKeepsLifeOrbsBoost() {
        val secondary = hit.copy(secondary = true)
        // 130 BP: base 59; Life Orb 5324: pokeRound(59 * 1.2998) = 77, min pokeRound(50 * 1.2998) = 65
        val r = dmg(a = atk.copy(ability = "sheerforce", item = "lifeorb"), m = secondary)
        assertEquals(77, r.max)
        assertEquals(65, r.min)
        assertEquals(59, dmg(a = atk.copy(ability = "sheerforce"), m = secondary).max)
        assertEquals(60, dmg(a = atk.copy(item = "lifeorb")).max) // no secondary: Life Orb only, pokeRound(46 * 1.2998) = 60
    }

    @Test fun hexAndFacadeFollowStatus() {
        val hex = data("hex") // 65 Ghost special
        val normalTarget = def.copy(types = listOf("Psychic"))
        // 130 BP into a statused target: floor(2860 / 50) + 2 = 59, x2 (Ghost into Psychic) = 118
        assertEquals(118, dmg(d = normalTarget.copy(status = Status.SLEEP), m = hex).max)
        assertEquals(60, dmg(d = normalTarget, m = hex).max) // 65 BP: 30, x2
    }

    @Test fun acrobaticsDoublesWithoutAnItem() {
        val acro = data("acrobatics") // 55 Flying physical
        assertEquals(dmg(m = acro.copy(id = "plain", power = 110)).max, dmg(m = acro).max)
        assertEquals(dmg(m = acro.copy(id = "plain")).max, dmg(a = atk.copy(item = "leftovers"), m = acro).max)
    }

    @Test fun parentalBondAddsAQuarterPowerSecondHit() {
        // Child: pokeRound(46 * 0.25) = 11.5 -> 11, rolls 9..11. Total 48..57.
        val r = calcMoveDamage(atk.copy(ability = "parentalbond"), def, hit, singles, chart)
        assertEquals(2, r.hits.size)
        assertEquals(57, r.max)
        assertEquals(48, r.min)
    }

    @Test fun accuracyCombinesWithTheKoChance() {
        // HP 78: one hit (max 46) never KOs, two (min 78) always do.
        val target = def.copy(stats = flat.copy(hp = 78))
        val r = calcMoveDamage(atk, target, hit.copy(accuracy = 90), singles, chart)
        assertEquals(90, r.accuracy)
        assertEquals(1.0, r.koByUse(2, false)[1], 1e-9)
        assertEquals(0.81, r.koByUse(2, false, accuracy = true)[1], 1e-9)
        // No Guard: it can't miss.
        assertNull(calcMoveDamage(atk.copy(ability = "noguard"), target, hit.copy(accuracy = 90), singles, chart).accuracy)
    }

    @Test fun multiscaleCountsOnlyOnTheFirstUse() {
        // HP 70: first use 19..23 (Multiscale), later 39..46. Two uses: 58..69 < 70; three always KO.
        val target = def.copy(stats = flat.copy(hp = 70), ability = "multiscale")
        val ko = calcMoveDamage(atk, target, hit, singles, chart).koByUse(3, false)
        assertEquals(0.0, ko[1], 0.0)
        assertEquals(1.0, ko[2], 1e-9)
    }

    // Weather and terrain.

    @Test fun solarBeamIsHalvedInRainSandAndSnow() {
        val beam = data("solarbeam") // 120 Grass special into Water: x2
        // 60 BP: floor(1320 / 50) + 2 = 28, x2 = 56
        for (w in listOf(Weather.RAIN, Weather.SAND, Weather.SNOW)) {
            val r = dmg(m = beam, f = singles.copy(weather = w))
            assertEquals(w.name, 56, r.max)
            assertTrue(w.name, r.effects.any { it.id == w.name.lowercase() && it.note == "Solar Beam ×0.5" })
        }
        // Sun or none: 120 BP -> floor(2640 / 50) + 2 = 54, x2 = 108
        assertEquals(108, dmg(m = beam, f = singles.copy(weather = Weather.SUN)).max)
        assertEquals(108, dmg(m = beam).max)
    }

    @Test fun sunAndRainShowOnTheAppliedList() {
        val fire = hit.copy(type = "Fire")
        val normal = def.copy(types = listOf("Normal"))
        val sun = dmg(d = normal, m = fire, f = singles.copy(weather = Weather.SUN))
        assertEquals(69, sun.max) // pokeRound(46 * 1.5)
        assertTrue(Effect("sun", "Fire ×1.5") in sun.effects)
        val rain = dmg(d = normal, m = fire, f = singles.copy(weather = Weather.RAIN))
        assertEquals(23, rain.max)
        assertTrue(Effect("rain", "Fire ×0.5") in rain.effects)
    }

    @Test fun sandAndSnowRaiseTheRightDefenceAndSay() {
        val rock = def.copy(types = listOf("Rock"))
        val special = hit.copy(type = "Ghost", category = "Special") // neutral on Rock
        // Sp. Def 150: floor(floor(2200 * 100 / 150) / 50) + 2 = floor(1466 / 50) + 2 = 31
        val sand = dmg(d = rock, m = special, f = singles.copy(weather = Weather.SAND))
        assertEquals(31, sand.max)
        assertTrue(Effect("sand", "Rock Sp. Def ×1.5") in sand.effects)
        val snow = dmg(d = def.copy(types = listOf("Ice")), f = singles.copy(weather = Weather.SNOW))
        assertEquals(31, snow.max)
        assertTrue(Effect("snow", "Ice Def ×1.5") in snow.effects)
    }

    @Test fun sandForceAndSolarPower() {
        val rockMove = hit.copy(type = "Rock")
        val sand = singles.copy(weather = Weather.SAND)
        assertEquals(59, dmg(a = atk.copy(ability = "sandforce"), m = rockMove, f = sand).max) // 130 BP
        assertEquals(46, dmg(a = atk.copy(ability = "sandforce"), m = rockMove).max)
        assertEquals(46, dmg(a = atk.copy(ability = "sandforce"), f = sand).max) // Normal: no boost
        // Solar Power: Sp. Atk 150 in sun -> floor(3300 / 50) + 2 = 68
        val special = hit.copy(category = "Special")
        assertEquals(68, dmg(a = atk.copy(ability = "solarpower"), m = special, f = singles.copy(weather = Weather.SUN)).max)
        assertEquals(46, dmg(a = atk.copy(ability = "solarpower"), m = special).max)
    }

    @Test fun cloudNineAndAirLockCancelTheWeather() {
        val fire = hit.copy(type = "Fire")
        val sun = singles.copy(weather = Weather.SUN)
        val r = dmg(d = def.copy(types = listOf("Normal"), ability = "cloudnine"), m = fire, f = sun)
        assertEquals(46, r.max)
        assertTrue(Effect("cloudnine", "cancels weather") in r.effects)
        assertEquals(46, dmg(a = atk.copy(ability = "airlock"), d = def.copy(types = listOf("Normal")), m = fire, f = sun).max)
        // Weather Ball stays Normal and 50 BP.
        assertEquals(dmg(m = data("weatherball")).max, dmg(a = atk.copy(ability = "cloudnine"), m = data("weatherball"), f = sun).max)
        assertEquals(Weather.NONE, weatherFor(sun, "cloudnine", null).weather)
        assertEquals(Weather.SUN, weatherFor(sun, "drought", null).weather)
    }

    @Test fun protosynthesisRaisesTheHighestStatInSun() {
        val proto = atk.copy(stats = flat.copy(atk = 120), ability = "protosynthesis")
        // A = pokeRound(120 * 1.3) = 156: floor(3432 / 50) + 2 = 70
        val r = dmg(a = proto, f = singles.copy(weather = Weather.SUN))
        assertEquals(70, r.max)
        assertTrue(r.effects.any { it.id == "protosynthesis" })
        // Without sun: A 120 -> floor(2640 / 50) + 2 = 54
        assertEquals(54, dmg(a = proto).max)
        // Quark Drive in Electric Terrain.
        assertEquals(70, dmg(a = proto.copy(ability = "quarkdrive"), f = singles.copy(terrain = Terrain.ELECTRIC)).max)
    }

    @Test fun terrainBoostShowsItsName() {
        val elec = hit.copy(type = "Electric", category = "Special")
        val r = dmg(d = def.copy(types = listOf("Normal")), m = elec, f = singles.copy(terrain = Terrain.ELECTRIC))
        assertEquals(59, r.max) // 130 BP
        assertTrue(Effect("electricterrain", "Electric ×1.3") in r.effects)
    }

    @Test fun weatherSpeedAbilitiesAndParalysis() {
        val b = atk.copy(stats = flat.copy(spe = 101))
        val sun = singles.copy(weather = Weather.SUN)
        assertEquals(101, finalSpeed(b, false, singles))
        assertEquals(202, finalSpeed(b.copy(ability = "chlorophyll"), false, sun))
        assertEquals(101, finalSpeed(b.copy(ability = "chlorophyll"), false, singles))
        assertEquals(202, finalSpeed(b.copy(ability = "swiftswim"), false, singles.copy(weather = Weather.RAIN)))
        assertEquals(202, finalSpeed(b.copy(ability = "sandrush"), false, singles.copy(weather = Weather.SAND)))
        assertEquals(202, finalSpeed(b.copy(ability = "slushrush"), false, singles.copy(weather = Weather.SNOW)))
        // Tailwind and Chlorophyll chain: 101 * 4 = 404.
        assertEquals(404, finalSpeed(b.copy(ability = "chlorophyll"), true, sun))
        // Scarf: pokeRound(101 * 1.5) = 151.5 -> 151; paralysis halves after: 75.
        assertEquals(151, finalSpeed(b.copy(item = "choicescarf"), false, singles))
        assertEquals(75, finalSpeed(b.copy(item = "choicescarf", status = Status.PARALYSIS), false, singles))
        // Quick Feet: x1.5 with a status, and paralysis does not halve it.
        assertEquals(151, finalSpeed(b.copy(ability = "quickfeet", status = Status.PARALYSIS), false, singles))
        // Cloud Nine on the field (the caller passes the field after weatherFor).
        assertEquals(101, finalSpeed(b.copy(ability = "chlorophyll"), false, weatherFor(sun, "chlorophyll", "cloudnine")))
    }

    @Test fun weatherSettersAreKnown() {
        assertEquals(Weather.SUN, WEATHER_SETTERS["drought"])
        assertEquals(Weather.RAIN, WEATHER_SETTERS["drizzle"])
        assertEquals(Weather.SAND, WEATHER_SETTERS["sandstream"])
        assertEquals(Weather.SNOW, WEATHER_SETTERS["snowwarning"])
        assertEquals(Terrain.ELECTRIC, TERRAIN_SETTERS["electricsurge"])
        assertFalse("cloudnine" in WEATHER_SETTERS)
        for (id in WEATHER_SETTERS.keys + TERRAIN_SETTERS.keys) assertTrue(id, id in data.abilitiesById)
    }

    @Test fun staminaRaisesDefenceForLaterHits() {
        // Stamina: +1 Def after each hit, so a two-hit move's second hit does less.
        val twice = data("doublehit")
        val r = calcMoveDamage(atk, def.copy(ability = "stamina"), twice, singles, chart)
        assertTrue(r.hits[1].max < r.hits[0].max)
        assertEquals(1, r.hits.size - 1)
        assertTrue(Stat.DEF in Stat.entries)
    }
}
