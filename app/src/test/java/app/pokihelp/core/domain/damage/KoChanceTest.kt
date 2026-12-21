package app.pokihelp.core.domain.damage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KoChanceTest {
    /** hitsToKo reads it this way: entry n is the chance of a KO within n + 1 uses, never less than the one before. */
    @Test fun aMissedFirstUseStillLeavesFirstUseRollsForTheNextOne() {
        // First-use hits do 10 (Multiscale, resist berry), later ones 20, 70% accuracy, 20 HP. Within two uses only hit-hit
        // KOs (0.49): after a miss nothing has landed, so the next use still rolls first-use damage.
        val first = listOf(List(16) { 10 })
        val later = listOf(List(16) { 20 })
        val byUse = koByUse(first, later, maxHp = 20, startHp = 20, maxUses = 2, sitrus = false, counts = mapOf(1 to 0.7, 0 to 0.3))
        assertEquals(0.0, byUse[0], 1e-12)
        assertEquals(0.49, byUse[1], 1e-12)
    }

    @Test fun koByUseIsCumulative() {
        assertEquals(listOf(0.0, 0.0, 1.0, 1.0, 1.0), koByUse(listOf(List(16) { 40 }), 100, 5))
        val ko = koByUse(listOf(rolls), 100, 5)
        assertTrue("$ko", ko.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(0.0, ko[1], 0.0) // two hits do at most 92
        assertEquals(1.0, ko[2], 0.0) // three always do at least 117
    }

    private val rolls = listOf(39, 39, 40, 40, 40, 41, 41, 42, 42, 43, 43, 44, 44, 45, 45, 46)

    @Test fun guaranteedOhko() {
        val ko = koChance(rolls, 30)
        assertEquals(KoResult(1, 1.0), ko)
        assertEquals("Guaranteed OHKO", verdict(ko))
    }

    @Test fun fractionalOhko() {
        // 14 of 16 rolls reach 40 HP
        val ko = koChance(rolls, 40)!!
        assertEquals(1, ko.hits)
        assertEquals(14.0 / 16, ko.chance, 0.0)
        assertEquals("87.5% chance to OHKO", verdict(ko))
    }

    @Test fun guaranteedTwoHko() {
        // 39 + 39 = 78 >= 78
        val ko = koChance(rolls, 78)
        assertEquals(KoResult(2, 1.0), ko)
        assertEquals("Guaranteed 2HKO", verdict(ko))
    }

    @Test fun fractionalTwoHko() {
        // 91 HP: count ordered roll pairs summing to >= 91
        val ko = koChance(rolls, 91)!!
        assertEquals(2, ko.hits)
        val hits = rolls.sumOf { a -> rolls.count { b -> a + b >= 91 } }
        assertEquals(hits / 256.0, ko.chance, 1e-12)
    }

    @Test fun notAKoWithinMaxHits() {
        assertNull(koChance(List(16) { 0 }, 100))
        assertNull(koChance(List(16) { 10 }, 100)) // needs 10 hits
        assertEquals(KoResult(10, 1.0), koChance(List(16) { 10 }, 100, maxHits = 10))
        assertEquals("Not a KO within 4 hits", verdict(null))
        assertEquals("Not a KO within 6 hits", verdict(null, 6))
    }

    @Test fun sitrusTurnsTwoHkoIntoThreeHko() {
        val sixty = List(16) { 60 }
        assertEquals(KoResult(2, 1.0), koChance(sixty, 100))
        // hit 1: 100 -> 40 (<= 50) heals 25 -> 65; hit 2: 65 -> 5; hit 3 KOs
        val ko = koChance(sixty, 100, sitrus = true)
        assertEquals(KoResult(3, 1.0), ko)
        assertEquals("Guaranteed 3HKO", verdict(ko))
    }

    @Test fun sitrusHealsOnlyOnce() {
        // 100 -> 70 -> 40 heal 25 -> 65 -> 35 (no second heal) -> 5 -> KO on hit 5.
        // Healing every time would never KO.
        assertEquals(KoResult(5, 1.0), koChance(List(16) { 30 }, 100, maxHits = 5, sitrus = true))
    }

    @Test fun sitrusDoesNotSaveFromOhko() {
        assertEquals(KoResult(1, 1.0), koChance(List(16) { 100 }, 100, sitrus = true))
    }

    @Test fun verdictRoundsToOneDecimal() {
        assertEquals("54.7% chance to 2HKO", verdict(KoResult(2, 0.5468)))
        assertEquals("7.8% chance to 2HKO", verdict(KoResult(2, 0.078125)))
    }

    @Test fun verdictNeverPrintsHundredOrZero() {
        assertEquals("99.9% chance to 4HKO", verdict(KoResult(4, 65535.0 / 65536)))
        assertEquals("0.1% chance to 4HKO", verdict(KoResult(4, 1.0 / 65536)))
    }

    @Test fun verdictKinds() {
        assertEquals(VerdictKind.SURVIVES, verdictKind(null))
        assertEquals(VerdictKind.OHKO, verdictKind(KoResult(1, 1.0)))
        assertEquals(VerdictKind.GUARANTEED, verdictKind(KoResult(2, 1.0)))
        assertEquals(VerdictKind.CHANCE, verdictKind(KoResult(1, 0.5)))
        assertEquals(VerdictKind.CHANCE, verdictKind(KoResult(2, 20.0 / 256)))
    }

    @Test fun badgeTextFollowsThe14BitRules() {
        assertEquals("OHKO", badgeText(KoResult(1, 1.0)))
        assertEquals("2HKO", badgeText(KoResult(2, 1.0)))
        assertEquals("7.8% 2HKO", badgeText(KoResult(2, 0.078125)))
        assertEquals("87.5% OHKO", badgeText(KoResult(1, 0.875)))
        assertEquals("Safe", badgeText(null))
        assertEquals("99.9% 4HKO", badgeText(KoResult(4, 65535.0 / 65536)))
    }

    @Test fun twoHitsInOneUseEqualTwoSingleHits() {
        val two = koChanceHits(listOf(rolls, rolls), 91, maxUses = 1)!!
        assertEquals(1, two.hits)
        assertEquals(koChance(rolls, 91)!!.chance, two.chance, 0.0)
    }

    @Test fun sitrusCanActivateBetweenHitsOfOneUse() {
        val sixty = List(16) { 60 }
        // Without the berry two 60s KO 100 HP in one use. With it: 100 -> 40, heals 25 -> 65, -> 5; the second use KOs.
        assertEquals(KoResult(1, 1.0), koChanceHits(listOf(sixty, sixty), 100))
        assertEquals(KoResult(2, 1.0), koChanceHits(listOf(sixty, sixty), 100, sitrus = true))
    }

    @Test fun koByUseIsCumulativeAndTenHitsStayCertain() {
        assertEquals(listOf(1.0, 1.0), koByUse(List(10) { List(16) { 10 } }, 100, maxUses = 2))
        val byUse = koByUse(listOf(rolls), 91, maxUses = 3)
        assertEquals(0.0, byUse[0], 0.0)
        assertTrue(byUse[1] > 0.0 && byUse[1] < 1.0)
        assertEquals(1.0, byUse[2], 0.0) // three hits of at least 39 always reach 91
    }
}
