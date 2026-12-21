package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.MANY_HITS
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.ProFixtures.data
import app.pokihelp.core.domain.pro.ProFixtures.garchomp
import app.pokihelp.core.domain.pro.ProFixtures.kingambit
import app.pokihelp.core.domain.pro.ProFixtures.my
import app.pokihelp.core.domain.pro.ProFixtures.slot
import app.pokihelp.core.domain.pro.ProFixtures.usage
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.cappedChance
import app.pokihelp.core.domain.pro.theirSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/** The tracker review's engine cases (I1, I3, I4, I6). */
class LiveMatchupsTest {
    private val engine = DefaultBattleEngine(data, usage)
    private val singles = FieldState(doubles = false)

    private fun set(id: String, ability: String, item: String? = null, nature: Nature = Nature.ADAMANT, sp: Stats = Stats(2, 32, 0, 0, 0, 32)) =
        SetGuess(id, item, ability, nature, sp, false)
    private fun belief(id: String, vararg moves: String, sets: List<Weighted<SetGuess>>) = Belief(id, sets, moves.map { MoveGuess(it, 1.0, true) }, emptyList(), false)
    private fun one(me: MyMon, b: Belief, field: FieldState = singles, hp: Double = 100.0): LiveMatchup =
        engine.matchups(BattleView(listOf(me), listOf(TheirMon(b.speciesId, b, hp, TheirSpeedState())), emptyList(), field, 2)).single()

    // ---- I1: later hits are not the first hit ----

    @Test fun multiscaleOnlySoftensTheFirstHit() {
        val me = my(slot("dragonite", "multiscale", null, Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), "extremespeed"))
        val h = one(me, belief("garchomp", "dragonclaw", sets = listOf(Weighted(set("garchomp", "roughskin"), 1.0)))).theirBest!!
        val firstHitOnly = ceil(100 / h.likelyMax).toInt()
        assertTrue("$h", h.likelyMax < 50) // at full HP one hit does less than half
        assertEquals(3, firstHitOnly)
        assertEquals("$h", 2, h.fewestHits)
        assertEquals("$h", 2, h.mostHits)
    }

    @Test fun aResistBerryIsEatenOnce() {
        val me = my(slot("lucario", "innerfocus", null, Nature.CALM, Stats(32, 0, 2, 0, 32, 0), "aurasphere"))
        fun hits(item: String?) = one(me, belief("kingambit", "ironhead", sets = listOf(Weighted(set("kingambit", "defiant", item, Nature.CAREFUL, Stats(32, 2, 0, 0, 32, 0)), 1.0)))).myBest!!
        val berry = hits("chopleberry")
        val plain = hits(null)
        assertTrue("$berry", berry.likelyMax < plain.likelyMax) // the first hit is halved
        // Hits after the first do full damage, so the berry costs well under the double that the first hit alone suggests.
        val later = 1 + ceil((100 - berry.likelyMax) / plain.likelyMax).toInt()
        assertTrue("$berry", later < ceil(100 / berry.likelyMax).toInt())
        assertEquals("$berry", later, berry.fewestHits)
    }

    @Test fun hitsCountFromTheHpLeftAndStopAtMany() {
        val b = belief("garchomp", "dragonclaw", sets = listOf(Weighted(set("garchomp", "roughskin"), 1.0)))
        val weak = my(slot("incineroar", "intimidate", null, Nature.CAREFUL, Stats(32, 0, 0, 0, 32, 0), "fakeout"), firstTurnOut = true)
        assertEquals(MANY_HITS, one(weak, b).myBest!!.mostHits)
        val h = one(weak, b, hp = 1.0).myBest!!
        assertEquals(1 to 1, h.fewestHits to h.mostHits)
    }

    @Test fun intimidateCountsOnlyAsTheDropsTheTrackerLogged() {
        val chomp = belief("garchomp", "earthquake", sets = listOf(Weighted(set("garchomp", "roughskin"), 1.0)))
        fun vs(me: MyMon, intimidated: Int) =
            engine.matchups(BattleView(listOf(me), listOf(TheirMon("garchomp", chomp, 100.0, TheirSpeedState(intimidated = intimidated))), emptyList(), singles, 2)).single()
        val roar = my(slot("incineroar", "intimidate", null, Nature.CAREFUL, Stats(32, 0, 0, 0, 32, 0), "flareblitz"))
        val blaze = my(roar.slot.copy(ability = "blaze"))
        // Intimidate is a drop on the foes out when it came in, not a shield on its user: a foe that missed it hits at full Attack.
        assertEquals(one(blaze, chomp).theirBest!!.likelyMax, vs(roar, 0).theirBest!!.likelyMax, 1e-9)
        // A dropped foe hits every one of mine for less, not just the Intimidate user.
        assertTrue(vs(blaze, 1).theirBest!!.likelyMax < vs(blaze, 0).theirBest!!.likelyMax)
        assertTrue(vs(blaze, 2).theirBest!!.likelyMax < vs(blaze, 1).theirBest!!.likelyMax)
        // Mine took their Intimidate: its own attack is lower.
        assertTrue(vs(blaze.copy(intimidated = 1), 0).myBest!!.likelyMax < vs(blaze, 0).myBest!!.likelyMax)
    }

    // ---- I3: which sets a number stands for ----

    /** Nine slow sets and one fast: the fast one is outside the top 8. */
    private val mostlySlow = belief(
        "kingambit", "kowtowcleave",
        sets = List(9) { i -> Weighted(set("kingambit", "defiant", sp = Stats(32, 32 - i, 0, 0, i, 0), nature = Nature.BRAVE), 0.1) } +
            Weighted(set("kingambit", "defiant", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32)), 0.1),
    )

    @Test fun whoMovesFirstCountsEverySet() {
        val me = my(slot("incineroar", "intimidate", null, Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "flareblitz"))
        assertEquals(listOf(9, 1), mostlySlow.sets.partition { theirSpeed(data, it.value, TheirSpeedState(), singles) < 100 }.let { listOf(it.first.size, it.second.size) })
        assertEquals(0.1, one(me, mostlySlow).theyFirstChance, 1e-9)
    }

    @Test fun aHitSaysHowMuchOfTheBeliefItStandsFor() {
        val me = my(garchomp)
        assertEquals(0.8, one(me, mostlySlow).myBest!!.share, 1e-9)
        assertEquals(0.8, one(me, mostlySlow).theirBest!!.share, 1e-9)
        assertTrue(one(me, engine.inference.prior("kingambit")).myBest!!.share < 0.9)
        assertEquals(1.0, one(me, belief("garchomp", "dragonclaw", sets = listOf(Weighted(set("garchomp", "roughskin"), 1.0)))).myBest!!.share, 1e-9)
    }

    @Test fun aWideOpenPokemonShowsAWideRange() {
        // Every set is under 2%: the range still spans the sets used.
        val sets = List(60) { i -> Weighted(set("kingambit", "defiant", sp = if (i % 2 == 0) Stats(32, 2, 32, 0, 0, 0) else Stats(0, 32, 0, 0, 2, 32)), 1.0 / 60) }
        val h = one(my(garchomp), belief("kingambit", "kowtowcleave", sets = sets)).myBest!!
        assertTrue("$h", h.max > h.likelyMax || h.min < h.likelyMin)
    }

    @Test fun nearCertainOddsFromSomeSetsAreNotCertain() {
        assertNull(cappedChance(1.0, 1.0))
        assertNull(cappedChance(1.0, 0.95))
        assertEquals(">90%", cappedChance(1.0, 0.94))
        assertEquals("likely", cappedChance(1.0, 0.5))
        assertEquals("likely", cappedChance(0.95, 0.94)) // 89% of all sets at least
        assertNull(cappedChance(0.89, 0.2))
        assertNull(cappedChance(0.0, 0.2))
    }

    @Test fun turnIdeasUseTheSameRule() {
        fun texts(me: MyMon, b: Belief, hp: Double) = engine.turnIdeas(BattleView(listOf(me), listOf(TheirMon(b.speciesId, b, hp, TheirSpeedState())), emptyList(), singles, 2))
            .flatMap { i -> i.reasons.map { it.text } }
        // A bulkier set outside the top 8 could live: "likely", never a flat 100%.
        val open = texts(floette, frailThenBulky, 70.0)
        assertTrue("$open", open.any { "likely to KO" in it })
        assertTrue("$open", open.none { Regex("""(100|9\\d)%""").containsMatchIn(it) })
        // Every set falls: the exact chance, as on the tile.
        assertTrue(texts(floette, frailThenBulky, 25.0).any { "100% to KO" in it })
        val known = texts(my(garchomp), belief("kingambit", "kowtowcleave", sets = listOf(Weighted(set("kingambit", "defiant"), 1.0))), 1.0)
        assertTrue("$known", known.any { "100% to KO" in it })
    }

    // ---- Re-review: the cap only while another set could survive ----

    private fun archaludon(hp: Int, spd: Int, nature: Nature, item: String?) = set("archaludon", "stamina", item, nature, Stats(hp, 0, 0, 32 - spd, spd, 0))
    /** Eight frail sets, then two bulky ones outside the top 8. */
    private val frailThenBulky = belief(
        "archaludon", "flashcannon",
        sets = List(8) { Weighted(archaludon(0, 0, Nature.TIMID, "leftovers"), 0.1) } + List(2) { Weighted(archaludon(32, 32, Nature.CALM, "assaultvest"), 0.1) },
    )
    private val floette = my(slot("floetteeternal", "flowerveil", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "moonblast"))

    @Test fun aHitFarAboveTheHpLeftIsSureForEverySet() {
        val h = one(floette, frailThenBulky, hp = 25.0).myBest!!
        assertEquals(1.0, h.koChance, 1e-9)
        assertEquals(1.0, h.share, 1e-9) // the bulky sets fall too, so no "likely"
        assertNull(cappedChance(h.koChance, h.share))
    }

    @Test fun theCapStaysWhileABulkierSetCouldSurvive() {
        val h = one(floette, frailThenBulky, hp = 70.0).myBest!!
        assertTrue("$h", h.koChance >= 0.9)
        assertEquals(0.8, h.share, 1e-9)
        assertEquals("likely", cappedChance(h.koChance, h.share))
    }

    // ---- I4: forms whose baseSpecies is another Pokémon ----

    @Test fun floettesMegaIsReadWhenItEvolves() {
        val b = engine.inference.prior("floetteeternal")
        assertEquals(1.0, engine.inference.evidence(b, Observation.MegaEvolved("floettemega")), 1e-9)
        assertTrue(engine.inference.update(b, Observation.MegaEvolved("floettemega")).sets.all { it.value.formId == "floettemega" })
        val fem = engine.inference.prior("meowsticf")
        assertTrue(engine.inference.update(fem, Observation.MegaEvolved("meowsticfmega")).sets.all { it.value.formId == "meowsticfmega" })
        assertEquals(0.0, engine.inference.evidence(fem, Observation.MegaEvolved("meowsticmmega")), 1e-9)
    }

    // ---- I6: a hit now beats a hit next turn ----

    private val beamer = listOf(Weighted(set("charizard", "blaze", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32)), 1.0))

    @Test fun aChargeMoveRanksBelowAHitThatLandsNow() {
        val me = my(slot("basculegion", "adaptability", null, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "wavecrash"))
        val both = belief("charizard", "solarbeam", "airslash", sets = beamer)
        assertEquals("airslash", one(me, both).theirBest!!.moveId)
        assertFalse(one(me, both).theirBest!!.charges)
        // In the sun it doesn't charge, and it hits harder.
        val sun = one(me, both, singles.copy(weather = Weather.SUN)).theirBest!!
        assertEquals("solarbeam" to false, sun.moveId to sun.charges)
        // The only move it has: shown, and marked.
        val only = one(me, belief("charizard", "solarbeam", sets = beamer)).theirBest!!
        assertEquals("solarbeam" to true, only.moveId to only.charges)
    }

    @Test fun megaSolAndASunOnTheWaySkipTheCharge() {
        val me = my(kingambit)
        fun charges(form: String, ability: String) = one(me, belief(data.speciesById.getValue(form).baseSpecies!!, "solarbeam", sets = listOf(Weighted(set(form, ability, nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32)), 1.0)))).theirBest!!.charges
        assertFalse(charges("meganiummega", "megasol"))
        assertFalse(charges("charizardmegay", "drought")) // it evolves, and the sun comes up, before it moves
    }

    @Test fun rainSkipsElectroShotsChargeButNotSolarBeams() {
        val rain = singles.copy(weather = Weather.RAIN)
        val shot = listOf(Weighted(set("archaludon", "stamina", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0)), 1.0))
        val me = my(kingambit)
        assertTrue(one(me, belief("archaludon", "electroshot", sets = shot)).theirBest!!.charges)
        assertFalse(one(me, belief("archaludon", "electroshot", sets = shot), rain).theirBest!!.charges)
        assertTrue(one(me, belief("charizard", "solarbeam", sets = beamer), rain).theirBest!!.charges)
    }
}
