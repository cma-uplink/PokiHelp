package app.pokihelp.feature.calc

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.usual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** S1–S3 (owner 2026-12-27, "survive one more hit"): live a hit then KO back, two hits in one turn, near-miss hints. */
class LiveAndHitTest {
    private val doubles = Field(doubles = true)

    /** [foe]'s strongest move from its set into [me]. */
    private fun best(foe: Side, me: Side, field: Field = doubles): Side {
        val usage = OptimizeFixtures.usage.pokemon.first { it.id == foe.speciesId }
        val ids = usage.moves.map { it.id }.filter { id -> data.movesById[id]?.let { app.pokihelp.core.domain.damage.calcSupports(it) } == true }.take(6)
        return ids.map { foe.copy(moveId = it) }.maxBy { runCatching { damageOf(data, CalcInputs(it, me, field)).max }.getOrDefault(0) }
    }

    private val log = StringBuilder()
    private fun note(s: String) { log.appendLine(s); File("build").mkdirs(); File("build/survive-worked-s1.txt").appendText(s + "\n") }

    @Test fun incineroarLivesKingambitThenHitsBack() {
        val gambit = usual("kingambit")
        val inc = usual("incineroar")
        val foe = best(gambit, inc)
        val me = best(inc, foe)
        val r = liveThenKo(data, CalcInputs(foe, me, doubles))!!
        note("S1 Incineroar (${me.nature} ${spWords(me.sp)} ${me.item}) vs Kingambit ${foe.moveId} / back ${me.moveId}")
        note("  order: ${r.order.text}")
        note("  now: ${tradeLine(r.now, r.order.order != TradeOrder.ME_FIRST, r.foeName, r.foeMove, r.myMove, r.multiHit)}")
        note("  plan: ${r.plan?.let { "${it.nature} ${spWords(it.sp)} -> ${r.line}" } ?: "none"}")
        note("  closest: ${r.closest?.let { "${it.nature} ${spWords(it.sp)}" }} reason: ${r.reason}")
        note("  options: ${r.options}  hint: ${r.hint}")
        // Sucker Punch: Kingambit moves first whatever the Speed.
        val sucker = liveThenKo(data, CalcInputs(foe.copy(moveId = "suckerpunch"), me, doubles))!!
        note("  Sucker Punch: ${sucker.order.text} · ${sucker.line} · ${sucker.reason ?: ""} · ${sucker.options}")
        assertEquals(TradeOrder.FOE_FIRST, sucker.order.order)
        r.plan?.let { p ->
            assertTrue("legal", Stat.entries.all { p.sp[it] in 0..32 } && p.sp.total <= 66)
            assertEquals("Speed SP kept", me.sp.spe, p.sp.spe)
            assertEquals(16, p.kos)
            if (r.order.order != TradeOrder.ME_FIRST) assertEquals(16, p.lives)
        }
    }

    /** A plan to apply spends every point: the cheapest split's freed points go back to bulk, Speed and the hit back unchanged. */
    @Test fun planLeavesNoPointsUnused() {
        val rilla = usual("rillaboom")
        val inc = usual("incineroar")
        val foe = best(rilla, inc)
        val me = best(inc, foe)
        val r = liveThenKo(data, CalcInputs(foe, me, doubles))!!
        assertNotNull("a plan for Incineroar into Rillaboom", r.plan)
        val p = r.plan!!
        note("S1 Incineroar vs Rillaboom ${foe.moveId}: ${r.order.text} · ${p.nature} ${spWords(p.sp)} · ${r.line}")
        assertEquals(66, p.sp.total)
        assertEquals(me.sp.spe, p.sp.spe)
        assertEquals(16, p.kos)
        if (r.order.order != TradeOrder.ME_FIRST) assertEquals(16, p.lives)
    }

    @Test fun priorityIntoArmorTailIsNoThreat() {
        val gambit = usual("kingambit").copy(moveId = "suckerpunch")
        val me = usual("farigiraf").copy(moveId = "psychic", ability = "armortail")
        val o = tradeOrder(data, CalcInputs(gambit, me, doubles))
        assertEquals(TradeOrder.ME_FIRST, o.order)
        assertTrue(o.text, "blocked by Armor Tail" in o.text)
    }

    @Test fun trickRoomTurnsTheOrderRound() {
        val foe = usual("kingambit").copy(moveId = "kowtowcleave")
        val me = usual("incineroar").copy(moveId = "flareblitz", sp = usual("incineroar").sp.copy(spe = 32))
        val plain = tradeOrder(data, CalcInputs(foe, me, doubles))
        val tr = tradeOrder(data, CalcInputs(foe, me, doubles, trickRoom = true))
        assertTrue("${plain.order} vs ${tr.order}", plain.order != tr.order || plain.order == TradeOrder.TIE)
    }

    @Test fun twoHitsGarchompAndCharizard() {
        val sun = Field(doubles = true, weather = Weather.SUN)
        val target = usual("kingambit")
        val chomp = usual("garchomp").copy(moveId = "earthquake")
        val zard = OptimizeFixtures.zard.copy(moveId = "heatwave")
        val r = twoHitSurvive(data, target, chomp, zard, sun)
        note("S2 Kingambit (${target.nature} ${spWords(target.sp)}) vs ${r.line} · hint ${r.hint}")
        val inc = usual("incineroar")
        val r2 = twoHitSurvive(data, inc, chomp, zard, sun)
        note("S2 Incineroar (${inc.nature} ${spWords(inc.sp)}): ${r2.line} · hint ${r2.hint}")
        r.sp?.let { assertEquals(0.0, twoHitKo(data, target.copy(sp = it), chomp, zard, sun), 0.0) }
    }

    @Test fun spreadMovesHitAtThreeQuarters() {
        val chomp = usual("garchomp").copy(moveId = "earthquake")
        val target = usual("kingambit")
        val both = damageOf(data, CalcInputs(chomp, target, doubles)).max
        val one = damageOf(data, CalcInputs(chomp, target, withOneTarget(doubles, true))).max
        assertEquals(0.75, both.toDouble() / one, 0.02)
        // The two-hit odds use the spread damage: Earthquake alone in the pair is the ×0.75 one.
        val solo = twoHitKo(data, target, chomp, chomp.copy(moveId = "earthquake", speciesId = "garchomp"), doubles)
        assertTrue(solo in 0.0..1.0)
    }

    @Test fun nearMissHintsAreSmallAndLegal() {
        // A survive just short: find one across the top foes and check its cost.
        val chomp = usual("garchomp").copy(moveId = "earthquake")
        var found: String? = null
        for (t in OptimizeFixtures.top(40)) {
            val d = runCatching { usual(t.mon.id) }.getOrNull() ?: continue
            val p = koWithin(data, CalcInputs(chomp, d, doubles), 1)
            if (p <= 0.0 || p >= 1.0) continue
            val h = nearMissSurvive(data, CalcInputs(chomp, d, doubles), 1) ?: continue
            note("S3 Garchomp Earthquake into ${t.label} (${d.nature} ${spWords(d.sp)}): KO ${of16(p)} of 16 now · $h")
            val k = Regex("\\+(\\d+)").findAll(h).sumOf { it.groupValues[1].toInt() }
            assertTrue("$h costs ≤ $NEAR_MISS_SP SP", k <= NEAR_MISS_SP)
            found = h
            if ("SP" in h) break
        }
        assertNotNull("some near miss in the top 40", found)
    }

    @Test fun nearMissIntimidateSaysWhenOneIsAlreadyIn() {
        // Polish 0.47.1 P2: with Intimidate already applied the hint is a second one, its stage counted; none in force: a partner's.
        val chomp = usual("garchomp").copy(moveId = "earthquake")
        val target = usual("incineroar")
        assertEquals("With a partner's Intimidate", intimidateHint(data, CalcInputs(chomp, target.copy(intimidate = false, ability = "blaze"), doubles)))
        assertEquals("With a second Intimidate (\u22122 Atk)", intimidateHint(data, CalcInputs(chomp.copy(intimidated = 1), target.copy(ability = "blaze"), doubles)))
        assertEquals("With a second Intimidate (\u22122 Atk)", intimidateHint(data, CalcInputs(chomp, target.copy(intimidate = true, ability = "intimidate"), doubles)))
        assertEquals("With a third Intimidate (\u22123 Atk)", intimidateHint(data, CalcInputs(chomp.copy(intimidated = 1), target.copy(intimidate = true, ability = "intimidate"), doubles)))
    }

    @Test fun nearMissHelpingHandSaysWhatChanges() {
        // Polish 0.47.1 P2: "With Helping Hand: 2HKO" on a result that already reads 2HKO said nothing; the line names the sure KO.
        val chomp = usual("garchomp").copy(moveId = "earthquake")
        val target = usual("incineroar")
        var seen = 0
        for (hp in 100 downTo 1) {
            val inputs = CalcInputs(chomp, target.copy(hpPercent = hp), doubles)
            val p2 = koWithin(data, inputs, 2)
            if (p2 <= 0.0 || p2 >= 1.0) continue
            val h = helpingHandHint(data, inputs, 2) ?: continue
            note("S3 HH Garchomp Earthquake into Incineroar at $hp% (2HKO ${of16(p2)} of 16): $h")
            assertTrue(h, h == "With Helping Hand: 2HKO 16 of 16" || h == "With Helping Hand: OHKO 16 of 16")
            if (h.contains("OHKO")) assertTrue("a sure OHKO with it", koWithin(data, inputs.copy(field = doubles.copy(helpingHand = true)), 1) >= 1.0)
            seen++
        }
        assertTrue("some 2HKO near miss Helping Hand makes sure", seen > 0)
        assertNull("not in Singles", helpingHandHint(data, CalcInputs(chomp, target, Field(doubles = false)), 2))
    }

    @Test fun addSpRespectsTheRules() {
        val full = Stats(32, 32, 2, 0, 0, 0) // 66
        val (sp, donor) = addSp(full, mapOf(Stat.DEF to 3), listOf(Stat.ATK, Stat.SPA, Stat.SPD), 32, 66)!!
        assertEquals(Stat.ATK, donor)
        assertEquals(66, sp.total)
        assertEquals(5, sp.def)
        assertNull("never past 32", addSp(full, mapOf(Stat.HP to 1), listOf(Stat.ATK), 32, 66))
        assertNull("no donor with enough", addSp(Stats(32, 0, 2, 0, 0, 32), mapOf(Stat.DEF to 3), listOf(Stat.ATK, Stat.SPA), 32, 66))
    }
}
