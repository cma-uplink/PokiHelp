package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Priority blockers (Gen 9): Armor Tail, Queenly Majesty, Dazzling on the target or its partner, Psychic Terrain, Prankster on Dark. */
class PriorityTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private fun move(id: String) = data.movesById.getValue(id)
    private val flat = Stats(150, 120, 100, 100, 100, 100)
    private val user = Battler(types = listOf("Normal"), stats = flat)
    private val target = Battler(types = listOf("Water"), stats = flat)
    private val doubles = Field(doubles = true)

    private fun hit(id: String, a: Battler = user, d: Battler = target, f: Field = doubles) = calcDamage(a, d, move(id), f, chart)

    @Test fun effectivePriorityCountsPranksterGaleWingsTriageAndGrassyGlide() {
        assertEquals(1, effectivePriority(move("thunderwave"), "prankster", 100.0, Terrain.NONE))
        assertEquals(0, effectivePriority(move("bodyslam"), "prankster", 100.0, Terrain.NONE))
        assertEquals(1, effectivePriority(move("bravebird"), "galewings", 100.0, Terrain.NONE))
        assertEquals(0, effectivePriority(move("bravebird"), "galewings", 99.0, Terrain.NONE)) // full HP only
        assertEquals(3, effectivePriority(move("drainpunch"), "triage", 40.0, Terrain.NONE))
        assertEquals(1, effectivePriority(move("grassyglide"), null, 100.0, Terrain.GRASSY))
        assertEquals(0, effectivePriority(move("grassyglide"), null, 100.0, Terrain.GRASSY, grounded = false)) // a flying user
        assertEquals(0, effectivePriority(move("grassyglide"), null, 100.0, Terrain.NONE))
        assertEquals(3, effectivePriority(move("fakeout"), null, 100.0, Terrain.NONE))
    }

    @Test fun theTargetsOwnBlockerStopsFakeOut() {
        val r = hit("fakeout", d = target.copy(ability = "armortail"))
        assertEquals(0.0, r.effectiveness, 0.0)
        assertEquals("armortail", r.blockedBy)
        assertEquals("queenlymajesty", hit("suckerpunch", d = target.copy(ability = "queenlymajesty")).blockedBy)
        assertEquals("dazzling", hit("extremespeed", d = target.copy(ability = "dazzling")).blockedBy)
        assertTrue(hit("bodyslam", d = target.copy(ability = "armortail")).max > 0) // no priority: it hits
    }

    @Test fun thePartnersBlockerGuardsItsAllyInDoublesOnly() {
        val guarded = target.copy(allyAbility = "armortail")
        val r = hit("fakeout", d = guarded)
        assertEquals("ally:armortail", r.blockedBy)
        assertTrue(isPriorityBlock(r.blockedBy))
        assertEquals("armortail", allyBlocker(r.blockedBy))
        assertTrue(hit("fakeout", d = guarded, f = Field(doubles = false)).max > 0) // Singles has no partner
        // The calc's "Defender's ally" chip says the same.
        assertEquals("ally:armortail", hit("fakeout", f = doubles.copy(fieldAbilities = setOf("armortail"))).blockedBy)
    }

    @Test fun moldBreakerIgnoresBothBlockers() {
        val breaker = user.copy(ability = "moldbreaker")
        assertTrue(hit("fakeout", a = breaker, d = target.copy(ability = "armortail")).max > 0)
        assertTrue(hit("fakeout", a = user.copy(ability = "teravolt"), d = target.copy(allyAbility = "queenlymajesty")).max > 0)
        assertTrue(hit("fakeout", a = user.copy(ability = "turboblaze"), d = target.copy(allyAbility = "dazzling")).max > 0)
    }

    @Test fun psychicTerrainStopsPriorityOnGroundedTargetsOnly() {
        val psychic = doubles.copy(terrain = Terrain.PSYCHIC)
        assertEquals(PSYCHIC_TERRAIN_BLOCK, hit("fakeout", f = psychic).blockedBy)
        assertTrue(hit("fakeout", d = target.copy(types = listOf("Water", "Flying"), grounded = false), f = psychic).max > 0)
        assertTrue(hit("fakeout", d = target.copy(ability = "levitate"), f = psychic).max > 0)
        assertTrue(hit("fakeout", d = target.copy(item = "airballoon"), f = psychic).max > 0)
        // Iron Ball grounds a Flying type: the terrain reaches it again.
        assertEquals(PSYCHIC_TERRAIN_BLOCK, hit("fakeout", d = target.copy(types = listOf("Water", "Flying"), grounded = false, item = "ironball"), f = psychic).blockedBy)
        assertTrue(hit("bodyslam", f = psychic).max > 0)
    }

    @Test fun galeWingsAndTriageMeetTheBlockersAtTheirRaisedPriority() {
        val giraf = target.copy(ability = "armortail")
        assertEquals("armortail", hit("bravebird", a = user.copy(ability = "galewings"), d = giraf).blockedBy)
        assertTrue(hit("bravebird", a = user.copy(ability = "galewings", hpPercent = 90), d = giraf).max > 0)
        assertEquals("armortail", hit("drainpunch", a = user.copy(ability = "triage"), d = giraf).blockedBy)
        // Grassy Glide gets its +1 only in Grassy Terrain.
        assertEquals("ally:armortail", hit("grassyglide", d = target.copy(allyAbility = "armortail"), f = doubles.copy(terrain = Terrain.GRASSY)).blockedBy)
        assertTrue(hit("grassyglide", d = target.copy(allyAbility = "armortail")).max > 0)
    }

    @Test fun pranksterStatusFailsOnDarkTypesAndMeetsTheBlockers() {
        val twave = move("thunderwave")
        val dark = listOf("Dark")
        assertEquals(PRANKSTER_DARK_BLOCK, priorityBlock(twave, 1, "prankster", null, null, dark, true, Terrain.NONE))
        assertNull(priorityBlock(twave, 0, null, null, null, dark, true, Terrain.NONE)) // no Prankster: Dark types take it
        assertEquals("armortail", priorityBlock(twave, 1, "prankster", "armortail", null, listOf("Normal"), true, Terrain.NONE))
        assertEquals(PSYCHIC_TERRAIN_BLOCK, priorityBlock(twave, 1, "prankster", null, null, listOf("Normal"), true, Terrain.PSYCHIC))
        assertFalse(pranksterBoosted(move("shadowball"), "prankster"))
    }

    @Test fun movesOnTheUserOrItsSideAreNeverBlocked() {
        // Tailwind (its own side), Follow Me (itself), Helping Hand (its partner): a Prankster boost doesn't meet Armor Tail.
        listOf("tailwind", "followme", "helpinghand").forEach { id ->
            assertNull(id, priorityBlock(move(id), 3, "prankster", "armortail", "armortail", listOf("Dark"), true, Terrain.PSYCHIC))
        }
        assertFalse(isPriorityBlock("levitate"))
        assertFalse(isPriorityBlock(null))
    }
}
