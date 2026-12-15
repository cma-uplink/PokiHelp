package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.MODELLED_ABILITIES
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.threatSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for the 0.11.0 release review (calc screen, counters). */
class ReleaseReviewCalcTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)
    private val d = defaultInputs(data)

    // 2. A move the Air Balloon blocks shows no KO, and nothing on the bar.
    @Test fun aBlockedMoveHasNoKo() {
        val lucario = withSpecies(d.attacker, species("lucario"), data).copy(moveId = "bonerush", hits = 3)
        val s = buildState(d.copy(attacker = lucario, defender = d.defender.copy(item = "airballoon")), data)
        assertEquals(0, s.result.max)
        assertNull(s.ko)
        assertEquals("Safe", app.pokihelp.core.domain.damage.badgeText(s.ko))
    }

    // 4. A Mega in Team Counters and Meta threats holds its stone.
    @Test fun countersGiveMegasTheirStone() {
        val mega = data.species.first { it.isMega && it.megaItem != null && it.status == "legal" }
        assertEquals(mega.megaItem, threatSide(data, mega).item)
        assertNull(threatSide(data, species("garchomp")).item)
        val slot = TeamSlot(mega.baseSpecies, null, mega.megaItem, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 32))
        assertEquals(mega.megaItem, memberSide(data, slot, mega).item)
        val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 32))
        assertEquals("lifeorb", memberSide(data, chomp, species("garchomp")).item)
    }

    // Re-review N1: a Mega cannot Fling its own Mega Stone; another item still has its Fling power.
    @Test fun megaCannotFlingItsOwnStone() {
        val mega = data.species.first { it.isMega && it.megaItem != null && it.status == "legal" }
        assertEquals(0, defenderBattler(data, threatSide(data, mega)).flingPower)
        val other = data.items.first { (it.fling ?: 0) > 0 && it.id != mega.megaItem && data.species.none { s -> s.megaItem == it.id } }
        assertEquals(other.fling, defenderBattler(data, threatSide(data, mega).copy(item = other.id)).flingPower)
    }

    // 5. The HP bar starts from the target's current HP.
    @Test fun hpBarUsesCurrentHp() {
        val r = MoveDamage(listOf(DamageResult(List(16) { 40 + it / 2 }, 100, 1.0)), startHp = 50)
        val seg = hpSegments(r)
        assertEquals(0.03, seg.safe, 1e-9)   // 50 - 47
        assertEquals(0.10, seg.rollEnd, 1e-9) // 50 - 40
        assertEquals(hpSegments(r.min, r.max, 100), hpSegments(r.copy(startHp = 100)))
    }

    // 6. Weather and terrain setters are the default ability, and set the field.
    @Test fun settersAreTheDefaultAbility() {
        val expected = mapOf(
            "torkoal" to "drought", "pelipper" to "drizzle", "tyranitar" to "sandstream", "hippowdon" to "sandstream",
            "abomasnow" to "snowwarning", "politoed" to "drizzle", "ninetales" to "drought", "ninetalesalola" to "snowwarning", "rillaboom" to "grassysurge",
        )
        for ((id, ability) in expected) assertEquals(id, ability, defaultAbility(species(id)))
        assertTrue((WEATHER_SETTERS.keys + TERRAIN_SETTERS.keys).all { it in MODELLED_ABILITIES })
        val torkoal = d.copy(defender = withSpecies(d.defender, species("torkoal"), data))
        assertEquals(Weather.SUN, withSetter(torkoal, data, CalcSide.DEFENDER).field.weather)
    }

    // 7. Sturdy at full HP: no OHKO, and the Applied line says why.
    @Test fun sturdyShowsOnTheResultCard() {
        // Garchomp (Life Orb) Flamethrower into 0-SP Forretress (x4): even the low roll beats its 150 HP.
        val big = d.copy(defender = withSpecies(d.defender, species("forretress"), data), attacker = d.attacker.copy(moveId = "flamethrower"))
        val s = buildState(big, data)
        assertEquals("sturdy", s.defender.ability.id)
        assertTrue(s.result.hits.first().min >= s.result.defenderHp)
        assertEquals(2, s.ko!!.hits)
        assertTrue(s.applied!!, "Sturdy holds on at 1 HP" in s.applied!!)
        // Mold Breaker gets through.
        assertEquals(1, buildState(big.copy(attacker = big.attacker.copy(ability = "moldbreaker")), data).ko!!.hits)
        // The bar keeps 1 HP, not 0%.
        assertEquals(1.0 / s.result.defenderHp, hpSegments(s.result).safe, 1e-9)
        assertEquals("1 HP", hpLeftText(s.result))
    }

    // Sturdy or a Focus Sash: the bar and its text show the 1 HP left; a multi-hit move gets through.
    @Test fun heldAtOneHpReadsOneHpLeft() {
        val sash = MoveDamage(listOf(DamageResult(List(16) { 140 + it }, 150, 1.0)), sash = true) // 140..155 into 150 HP
        assertEquals(1.0 / 150, hpSegments(sash).safe, 1e-9)
        assertEquals("1 HP to 6.7%", hpLeftText(sash))
        assertEquals("0% to 6.7%", hpLeftText(sash.copy(sash = false)))
        assertEquals("0%", hpLeftText(sash.copy(startHp = 100))) // not from full HP: no hold
        val twoHits = DamageResult(List(16) { 100 }, 150, 1.0)
        assertEquals(0.0, hpSegments(MoveDamage(listOf(twoHits, twoHits), sturdy = true)).safe, 0.0)
    }
}
