package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for the 0.11.0 release review (engine side). Plain setup as MechanicsTest: base 46, rolls 39..46. */
class ReleaseReviewFixesTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private val flat = Stats(100, 100, 100, 100, 100, 100)
    private val atk = Battler(types = listOf("Water"), stats = flat)
    private val def = Battler(types = listOf("Water"), stats = flat)
    private val singles = Field(doubles = false)
    private val hit = Move("test", "Test", "Normal", "Physical", 100, 100, 10, 0, "normal", "")
    private fun move(id: String) = data.movesById.getValue(id)
    private fun use(a: Battler = atk, d: Battler = def, m: Move = hit, f: Field = singles, hits: Int? = null) = calcMoveDamage(a, d, m, f, chart, hits)

    // 1. Parental Bond skips charge and noparentalbond moves; a single-target spread move gets it.
    @Test fun parentalBondSkipsChargeAndNoParentalBondMoves() {
        val pb = atk.copy(ability = "parentalbond", hpPercent = 25)
        for (id in listOf("endeavor", "fling", "solarbeam")) assertEquals(id, 1, use(a = pb.copy(flingPower = 80), m = move(id)).hits.size)
        // Endeavor from 25% HP into a full target can't KO in one use.
        assertEquals(0.0, use(a = pb, d = def.copy(types = listOf("Normal")), m = move("endeavor")).koByUse(1, false)[0], 0.0)
        val eq = move("earthquake")
        val target = def.copy(types = listOf("Normal"))
        assertEquals(2, use(a = pb, d = target, m = eq, f = Field(doubles = true, spreadHitsMultiple = false)).hits.size)
        assertEquals(1, use(a = pb, d = target, m = eq, f = Field(doubles = true, spreadHitsMultiple = true)).hits.size)
        assertEquals(2, use(a = pb, d = target, m = eq).hits.size)
    }

    // 2. A blocked hit does not pop the Air Balloon: the rest of the move stays blocked.
    @Test fun airBalloonBlocksEveryHitOfAMultiHitMove() {
        val balloon = def.copy(types = listOf("Normal"), item = "airballoon")
        val boneRush = use(d = balloon, m = move("bonerush"), hits = 3)
        assertEquals(0, boneRush.max)
        assertEquals("airballoon", boneRush.hits.first().blockedBy)
        val pbEq = use(a = atk.copy(ability = "parentalbond"), d = balloon, m = move("earthquake"))
        assertEquals(0, pbEq.max)
        // A landed hit still pops it: a Normal hit, then Earthquake on a later use, is another matter (afterHit).
        assertNull(afterHit(balloon, hit, null).item)
    }

    // 3. After Knock Off takes a Sitrus Berry, later hits get no heal.
    @Test fun knockOffStopsTheSitrusHealInTheKoOdds() {
        val rolls = listOf(List(16) { 30 })
        // 100 -> 70 (berry knocked off) -> 40 -> 10 -> KO: 4 uses.
        assertEquals(4, koResultOf(koByUse(rolls, rolls, 100, 100, 6, true, mapOf(1 to 1.0), knockAt = 0))!!.hits)
        // Kept berry: 100 -> 70 -> 40 (+25 = 65) -> 35 -> 5 -> KO: 5 uses.
        assertEquals(5, koResultOf(koByUse(rolls, rolls, 100, 100, 6, true, mapOf(1 to 1.0)))!!.hits)
        val knock = hit.copy(id = "knockoff", type = "Dark", power = 65)
        assertEquals(0, use(d = def.copy(item = "sitrusberry"), m = knock).knockAt)
        assertNull(use(d = def.copy(item = "sitrusberry"), m = hit).knockAt)
        // Parental Bond: hit 1 takes the berry before hit 2.
        assertEquals(0, use(a = atk.copy(ability = "parentalbond"), d = def.copy(item = "sitrusberry"), m = knock).knockAt)
    }

    // 7. Sturdy and Focus Sash leave 1 HP from full; Mold Breaker breaks Sturdy, multi-hit beats both.
    @Test fun sturdyAndFocusSashSurviveFromFullHp() {
        val frail = def.copy(stats = flat.copy(hp = 30))
        val sturdy = use(d = frail.copy(ability = "sturdy"))
        assertEquals(listOf(0.0, 1.0), sturdy.koByUse(2, false))
        assertTrue(Effect("sturdy", "holds on at 1 HP") in sturdy.effects)
        assertEquals(1.0, use(a = atk.copy(ability = "moldbreaker"), d = frail.copy(ability = "sturdy")).koByUse(1, false)[0], 0.0)
        val sash = use(d = frail.copy(item = "focussash"))
        assertEquals(listOf(0.0, 1.0), sash.koByUse(2, false))
        assertTrue(Effect("focussash", "holds on at 1 HP") in sash.effects)
        // Not at full HP: no help.
        assertEquals(1.0, use(d = frail.copy(ability = "sturdy", hpPercent = 99)).koByUse(1, false)[0], 0.0)
        // Two hits in one use (Double Hit: 14..17 each into 10 HP): the first leaves 1 HP, the second KOs.
        val tiny = def.copy(stats = flat.copy(hp = 10))
        assertEquals(1.0, use(d = tiny.copy(ability = "sturdy"), m = move("doublehit")).koByUse(1, false)[0], 0.0)
        assertEquals(1.0, use(d = tiny.copy(item = "focussash"), m = move("doublehit")).koByUse(1, false)[0], 0.0)
        // A hit that can't KO from full: nothing to say.
        assertTrue(use(d = def.copy(ability = "sturdy")).effects.none { it.id == "sturdy" })
    }

    // Minor: Mold Breaker ignores Sticky Hold, so the item is gone and a second Knock Off gets no bonus.
    @Test fun moldBreakerKnocksOffThroughStickyHold() {
        val knock = hit.copy(id = "knockoff", type = "Dark", power = 65)
        val sticky = def.copy(ability = "stickyhold", item = "leftovers")
        val plain = use(d = sticky, m = knock)
        assertEquals(plain.hits.first().max, plain.later.first().max) // Sticky Hold keeps it
        val breaker = use(a = atk.copy(ability = "moldbreaker"), d = sticky, m = knock)
        assertTrue(breaker.later.first().max < breaker.hits.first().max)
    }

    // Minor: Heavy Slam compares whole hectograms, so an exact 3x is 80 BP, not 60.
    @Test fun heavySlamUsesWholeHectograms() {
        val slam = move("heavyslam")
        val r = calcDamage(atk.copy(weightKg = 4.8), def.copy(types = listOf("Normal"), weightKg = 1.6), slam, singles, chart)
        val eighty = calcDamage(atk, def.copy(types = listOf("Normal")), slam.copy(id = "plain", power = 80), singles, chart)
        assertEquals(eighty.max, r.max)
    }
}
