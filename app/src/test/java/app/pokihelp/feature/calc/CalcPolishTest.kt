package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.teams.formatShowdownSet
import app.pokihelp.feature.teams.parseShowdownSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Release J calc polish (spec 4, B1, B4): field abilities, status rules, meta sets, Showdown text, compare, spread, reverse. */
class CalcPolishTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private fun species(id: String) = data.speciesById.getValue(id)
    private val d = defaultInputs(data) // Garchomp (Life Orb) Earthquake into Intimidate Incineroar, Doubles
    private fun withField(vararg ids: String, doubles: Boolean = true) = d.copy(field = d.field.copy(doubles = doubles, fieldAbilities = ids.toSet()))

    @Test fun fieldAbilitiesCountAndAreListed() {
        val base = buildState(d, data).result.max
        val tablets = buildState(withField("tabletsofruin"), data)
        assertTrue(tablets.result.max < base)
        assertTrue(tablets.applied!!, "Tablets of Ruin ×0.75" in tablets.applied!!)
        assertTrue(buildState(withField("swordofruin"), data).result.max > base)
        val spot = buildState(withField("powerspot"), data)
        assertTrue(spot.result.max > base && "Power Spot ×1.3" in spot.applied!!)
        assertEquals(base, buildState(withField("battery"), data).result.max) // special moves only
        // Singles: only the two Pokémon's own abilities are in play.
        assertEquals(buildState(d.copy(field = d.field.copy(doubles = false)), data).result.max, buildState(withField("powerspot", "swordofruin", doubles = false), data).result.max)
    }

    @Test fun aurasAndHelpingHandAreListed() {
        val dark = d.copy(attacker = withSpecies(d.attacker, species("incineroar"), data).copy(moveId = "knockoff"), defender = withSpecies(d.defender, species("garchomp"), data))
        val aura = buildState(dark.copy(field = dark.field.copy(fieldAbilities = setOf("darkaura"))), data)
        assertTrue(aura.applied!!, "Dark Aura ×1.33" in aura.applied!!)
        val broken = buildState(dark.copy(field = dark.field.copy(fieldAbilities = setOf("darkaura", "aurabreak"))), data)
        assertTrue(broken.applied!!, "Aura Break ×0.75" in broken.applied!!)
        assertTrue("Helping Hand ×1.5" in buildState(d.copy(field = d.field.copy(helpingHand = true)), data).applied!!)
    }

    @Test fun blockedStatusesAreDropped() {
        val burnedFoe = d.copy(defender = d.defender.copy(status = Status.BURN))
        assertEquals(Status.NONE, withLegalStatuses(burnedFoe, data).defender.status) // Incineroar is Fire
        assertEquals(Status.BURN, withLegalStatuses(d.copy(attacker = d.attacker.copy(status = Status.BURN)), data).attacker.status)
        assertEquals(Status.NONE, withLegalStatus(d.attacker.copy(burned = true, speciesId = "charizard"), data).effectiveStatus)
    }

    @Test fun metaSetFillsTheTopRealSet() {
        val f = usage.doubles!!
        val chomp = metaSet(data, f, d.attacker)!!
        assertEquals("garchomp", chomp.speciesId)
        val top = f.pokemon.first { it.id == "garchomp" }.items.maxBy { it.p }.id
        assertEquals(top.ifEmpty { null }, chomp.item)
        // A Mega entry stays the Mega with its stone.
        val zard = withSpecies(d.attacker, species("charizardmegay"), data)
        val set = metaSet(data, f, zard)!!
        assertEquals("charizardmegay", set.speciesId)
        assertEquals(species("charizardmegay").megaItem, set.item)
        val s = buildState(d, data, usage = usage)
        assertEquals("Showdown ladder, Nov 2026", s.meta!!.source)
        assertNotNull(s.meta.attacker)
        assertEquals("Sample", metaSourceText("Sample", "2026-11"))
        assertNull(buildState(d, data).meta)
        assertEquals("No usage data for this format yet", metaSetReason(null, null, "Garchomp"))
        assertEquals("No meta set for Ditto in Sample", metaSetReason(MetaSets("Sample", null, null), null, "Ditto"))
    }

    @Test fun showdownTextRoundTrips() {
        for (side in listOf(d.attacker, metaSet(data, usage.doubles!!, withSpecies(d.attacker, species("charizardmegay"), data))!!)) {
            val text = formatShowdownSet(sideToSlot(data, side), data)
            val back = calcSideFromSlot(data, parseShowdownSet(text, data).slot!!, side)!!
            assertEquals(text, side.speciesId, back.speciesId)
            assertEquals(side.item, back.item)
            assertEquals(side.nature, back.nature)
            assertEquals(side.sp, back.sp)
            assertEquals(side.moveId, back.moveId)
        }
    }

    @Test fun shareLineReadsLikeTheSmogonCalc() {
        val line = calcShareText(buildState(d, data), data)
        assertTrue(line, line.startsWith("32+ Atk Life Orb Garchomp Earthquake vs. 32 HP / 32+ Def Sitrus Berry Incineroar: "))
        assertTrue(line, " -- " in line && line.endsWith("2HKO"))
    }

    @Test fun compareListsWhatDiffersAndTheDamageGap() {
        val b = d.attacker.copy(item = "choiceband", nature = Nature.JOLLY)
        assertEquals(listOf("Life Orb → Choice Band", "Adamant → Jolly"), sideDiffs(data, d.attacker, b))
        assertEquals(emptyList<String>(), sideDiffs(data, d.attacker, d.attacker))
        val s = buildState(d.copy(compare = d.attacker, attacker = b), data)
        assertEquals(listOf("Life Orb → Choice Band", "Adamant → Jolly"), s.compareDiffs)
        assertTrue(s.compareDelta!!, s.compareDelta.startsWith("B vs A: "))
        val a = CompareLine("A", "", "", "", "", s.verdict.kind, 40.0, 50.0)
        assertEquals("B vs A: +5.0% to +6.5%", compareDelta(a, a.copy(minPercent = 45.0, maxPercent = 56.5)))
        assertEquals("B vs A: -1.0%", compareDelta(a, a.copy(minPercent = 39.0, maxPercent = 49.0)))
    }

    @Test fun spreadMovesShowFoe2AndTheAlly() {
        val foe2 = withSpecies(d.defender, species("rillaboom"), data)
        val ally = withSpecies(d.defender, species("sneasler"), data)
        val s = buildState(d.copy(foe2 = foe2, ally = ally), data)
        assertTrue(s.hitsAlly) // Earthquake hits allies
        assertEquals(listOf("Foe 2", "Ally"), s.spread!!.map { it.role })
        val r = damageOf(data, d.copy(defender = foe2.copy(intimidate = false)))
        assertEquals(formatRange(r.minPercent, r.maxPercent), s.spread[0].range)
        assertEquals(emptyList<SpreadLine>(), buildState(d, data).spread) // spread move, no partners picked yet
        assertNull(buildState(d.copy(field = d.field.copy(doubles = false), foe2 = foe2), data).spread)
        val swapped = swapSides(d.copy(foe2 = foe2, ally = ally))
        assertEquals(ally, swapped.foe2)
        assertEquals(foe2, swapped.ally)
    }

    @Test fun foreignAbilityIsFlagged() {
        val s = buildState(d.copy(attacker = d.attacker.copy(ability = "hugepower")), data)
        assertTrue(s.warning!!, "Huge Power: not legal on Garchomp" in s.warning!!)
        assertFalse(buildState(d, data).warning.orEmpty().contains("not legal"))
    }

    @Test fun speedShareComesFromUsage() {
        val m = buildState(d, data, usage = usage).metaSpeed!!
        assertEquals(50, m.total)
        assertTrue(metaSpeedText(m).matches(Regex("Outspeeds \\d+% of the top 50")))
    }

    @Test fun reverseAsksPlainQuestions() {
        assertEquals("How much bulk does Incineroar need to survive 2 Earthquakes?", reverseQuestion(ReverseGoal.SURVIVE, 2, "Garchomp", "Earthquake", "Incineroar"))
        assertEquals("How much bulk does Incineroar need to survive 1 Earthquake?", reverseQuestion(ReverseGoal.SURVIVE, 1, "Garchomp", "Earthquake", "Incineroar"))
        assertEquals("How much bulk does Incineroar need to survive 2 hits of Psychic Fangs?", reverseQuestion(ReverseGoal.SURVIVE, 2, "Garchomp", "Psychic Fangs", "Incineroar"))
        assertEquals("How much power does Garchomp need to OHKO Incineroar?", reverseQuestion(ReverseGoal.KO, 1, "Garchomp", "Earthquake", "Incineroar"))
    }

    @Test fun impossibleReverseSaysHowClose() {
        // Choice Band Garchomp Earthquake into Arcanine (weak to it): two hits can't be survived; one hit can't be a sure OHKO into bulky Incineroar.
        val frail = d.copy(attacker = d.attacker.copy(item = "choiceband"), defender = withSpecies(d.defender, species("arcanine"), data))
        val r = reverseCalc(data, frail, ReverseGoal.SURVIVE, 2)
        assertTrue(r.plans.isEmpty())
        assertTrue(r.closest!!, r.closest.startsWith("With all bulk SP: "))
        val ko = reverseCalc(data, d.copy(attacker = d.attacker.copy(item = null)), ReverseGoal.KO, 1)
        assertTrue(ko.plans.isEmpty())
        assertTrue(ko.closest!!, ko.closest.startsWith("With all Atk SP: "))
        assertNull(reverseCalc(data, d, ReverseGoal.SURVIVE, 1).closest)
    }
}
