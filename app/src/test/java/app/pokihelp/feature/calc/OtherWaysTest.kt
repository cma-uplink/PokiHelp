package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class OtherWaysTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    private fun species(id: String) = data.speciesById.getValue(id)

    // As ReverseCalcTest: Singles, no items, no Intimidate. Adamant 32 Atk Earthquake does 146-174 to 32 HP / 32 Def Impish
    // Incineroar (202 HP): no OHKO at any Atk SP, but Choice Band (x1.5) gets one.
    private val hard = base.copy(
        attacker = base.attacker.copy(item = null),
        defender = base.defender.copy(intimidate = false, item = null),
        field = Field(doubles = false),
    )

    private fun ways(i: CalcInputs, goal: ReverseGoal, hits: Int) = otherWays(data, i, goal, hits, reverseCalc(data, i, goal, hits))
    private fun OtherWays.item(id: String) = rows.firstOrNull { (it.change as? WayChange.HeldItem)?.id == id }
    private fun koSure(i: CalcInputs, hits: Int) = koWithin(data, i, hits) >= SURE_KO

    @Test fun anItemRowReachesAKoTheCurrentSetupCannot() {
        assertTrue(reverseCalc(data, hard, ReverseGoal.KO, 1).plans.isEmpty())
        val w = ways(hard, ReverseGoal.KO, 1)!!
        assertEquals(CalcSide.ATTACKER, w.side)
        assertEquals(Stat.ATK, w.stat)
        val band = w.item("choiceband")!!
        val banded = hard.copy(attacker = hard.attacker.copy(item = "choiceband"))
        assertEquals(Nature.ADAMANT, band.plan.nature)
        assertEquals(powerToKo(data, banded, 1, Nature.ADAMANT), band.plan.sp)
        assertEquals(band.plan.sp.atk, band.cost)
        assertTrue(koSure(banded.copy(attacker = banded.attacker.copy(sp = band.plan.sp)), 1))
        assertEquals("locks you into one move", band.note)
        // Use applies the item and the SP, and the live calc then KOs.
        val used = applyWay(data, hard, w, band)
        assertEquals("choiceband", used.attacker.item)
        assertEquals(band.plan.sp, used.attacker.sp)
        assertTrue(koSure(used, 1))
        assertEquals(
            "Choice Band · ${planLine(band.plan, Stat.ATK, ReverseGoal.KO, species("garchomp").baseStats, 32)} · locks you into one move",
            wayLine(band, w, species("garchomp").baseStats, 32),
        )
    }

    @Test fun aSetupRowRaisesTheStepperAndSaysItNeedsATurn() {
        val w = ways(hard, ReverseGoal.KO, 1)!!
        val sd = w.rows.single { it.change is WayChange.Setup }
        assertEquals(WayChange.Setup("swordsdance", "Swords Dance", Stat.ATK, 2), sd.change)
        assertEquals("After Swords Dance (+2 Atk)", sd.change.label)
        assertEquals("needs a turn", sd.note)
        assertEquals(powerToKo(data, hard.copy(attacker = hard.attacker.copy(boost = 2)), 1, Nature.ADAMANT), sd.plan.sp)
        val used = applyWay(data, hard, w, sd)
        assertEquals(2, used.attacker.boost)
        assertTrue(koSure(used, 1))
    }

    @Test fun aPhysicalMoveGetsNoChoiceSpecsRowBecauseSpecsChangeNothing() {
        val w = ways(hard, ReverseGoal.KO, 1)!!
        assertNull(w.item("choicespecs"))
        assertNull(w.item("wiseglasses"))
        // The engine agrees: Specs leave every roll of a physical move as it is.
        val specs = hard.copy(attacker = hard.attacker.copy(item = "choicespecs"))
        assertEquals(damageOf(data, hard).hits.map { it.rolls }, damageOf(data, specs).hits.map { it.rolls })
    }

    @Test fun assaultVestOrAResistBerrySurvivesASpecialHit() {
        // Modest 32 SpA Hydreigon's Draco Meteor does 188-226 to Garchomp; even 32 HP / 32 Sp. Def Careful (215 HP) can't be sure.
        val hydreigon = withSpecies(hard.attacker, species("hydreigon"), data)
            .copy(nature = Nature.MODEST, sp = Stats(0, 0, 0, 32, 0, 32), moveId = "dracometeor", item = null)
        val chomp = withSpecies(hard.defender, species("garchomp"), data).copy(nature = Nature.CAREFUL, sp = Stats.ZERO, item = null)
        val draco = hard.copy(attacker = hydreigon, defender = chomp)
        assertTrue(reverseCalc(data, draco, ReverseGoal.SURVIVE, 1).plans.isEmpty())
        val w = ways(draco, ReverseGoal.SURVIVE, 1)!!
        assertEquals(CalcSide.DEFENDER, w.side)
        assertEquals(Stat.SPD, w.stat)
        val vest = w.item("assaultvest")!!
        val vested = draco.copy(defender = chomp.copy(item = "assaultvest"))
        assertEquals(bulkToSurvive(data, vested, 1, vest.plan.nature), vest.plan.sp)
        assertEquals(0.0, koWithin(data, vested.copy(defender = vested.defender.copy(nature = vest.plan.nature, sp = vest.plan.sp)), 1), 0.0)
        assertEquals("no status moves", vest.note)
        val haban = w.item("habanberry")!! // halves the super-effective Dragon hit
        assertEquals(bulkToSurvive(data, draco.copy(defender = chomp.copy(item = "habanberry")), 1, haban.plan.nature), haban.plan.sp)
        assertEquals("one use", haban.note)
        assertTrue(haban.cost < vest.cost)
        val sash = w.item("focussash")!! // the engine's Focus Sash: one hit from full HP leaves 1 HP
        assertEquals(0, sash.cost)
        assertEquals("only from full HP; breaks after", sash.note)
        // Focus Sash is offered for one hit only.
        assertNull(ways(draco, ReverseGoal.SURVIVE, 2)?.item("focussash"))
        // Use on the vest row: the defender then survives in the live calc.
        val used = applyWay(data, draco, w, vest)
        assertEquals("assaultvest", used.defender.item)
        assertEquals(0.0, koWithin(data, used, 1), 0.0)
    }

    @Test fun anotherLegalAbilityCanBeTheWay() {
        // Adamant 32 Atk Garchomp's Outrage does up to 200 to 32 HP / 32 Def Impish Inner Focus Dragonite (198 HP); Multiscale halves it.
        val nite = withSpecies(hard.defender, species("dragonite"), data).copy(ability = "innerfocus", nature = Nature.IMPISH, sp = Stats.ZERO, item = null)
        val outrage = hard.copy(attacker = hard.attacker.copy(moveId = "outrage"), defender = nite)
        assertTrue(reverseCalc(data, outrage, ReverseGoal.SURVIVE, 1).plans.isEmpty())
        val w = ways(outrage, ReverseGoal.SURVIVE, 1)!!
        val row = w.rows.single { it.change is WayChange.NewAbility }
        assertEquals(WayChange.NewAbility("multiscale", "Multiscale"), row.change)
        assertEquals("Multiscale (ability)", row.change.label)
        assertEquals("only at full HP", row.note)
        assertEquals(bulkToSurvive(data, outrage.copy(defender = nite.copy(ability = "multiscale")), 1, row.plan.nature), row.plan.sp)
        val used = applyWay(data, outrage, w, row)
        assertEquals("multiscale", used.defender.ability)
        assertEquals(0.0, koWithin(data, used, 1), 0.0)
    }

    @Test fun aMegaGetsNoItemRows() {
        val mega = withSpecies(hard.attacker, species("garchompmega"), data).copy(nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32), moveId = "earthquake")
        val i = hard.copy(attacker = mega)
        assertEquals("garchompite", mega.item)
        // A Choice Band would get the KO, but a Mega can't let go of its stone.
        assertNotNull(powerToKo(data, i.copy(attacker = mega.copy(item = "choiceband")), 1, Nature.ADAMANT))
        val w = ways(i, ReverseGoal.KO, 1)
        assertTrue(w == null || w.rows.none { it.change is WayChange.HeldItem || it.change is WayChange.ItemAndAbility })
        assertTrue(w == null || w.nearMiss == null || !w.nearMiss!!.startsWith("Choice"))
    }

    @Test fun rowsThatDoNotBeatTheCurrentSetupAreDropped() {
        // Life Orb already gets the KO on 32 HP / 16 Def Impish Incineroar; Choice Band does it with fewer Atk SP.
        val orb = hard.copy(attacker = hard.attacker.copy(item = "lifeorb"), defender = hard.defender.copy(sp = Stats(32, 0, 16, 0, 0, 0)))
        val r = reverseCalc(data, orb, ReverseGoal.KO, 1)
        val toBeat = r.plans.minOf { it.sp.atk }
        val w = otherWays(data, orb, ReverseGoal.KO, 1, r)!!
        assertNotNull(w.item("choiceband"))
        assertTrue(w.rows.all { it.cost < toBeat })
        // Brute force: an item has a row exactly when the engine's fewest SP with it beat today's.
        for (item in calcItems(data)) {
            if (item.id == "lifeorb") continue
            val best = powerToKo(data, orb.copy(attacker = orb.attacker.copy(item = item.id)), 1, Nature.ADAMANT)?.atk
            val row = w.item(item.id)
            if (best != null && best < toBeat) assertEquals(item.id, best, row?.cost) else assertNull(item.id, row)
        }
    }

    @Test fun rowsSortByFewestSpThenItemsAbilitiesSetupAndPairs() {
        val w = ways(hard, ReverseGoal.KO, 1)!!
        assertEquals(w.rows.sortedWith(WAY_ORDER), w.rows)
        assertTrue(w.rows.zipWithNext().all { (a, b) -> a.cost <= b.cost })
        val plan = SpPlan(Nature.ADAMANT, Stats.ZERO)
        val item = WayChange.HeldItem("choiceband", "Choice Band")
        val ability = WayChange.NewAbility("toughclaws", "Tough Claws")
        val setup = WayChange.Setup("swordsdance", "Swords Dance", Stat.ATK, 2)
        val pair = WayChange.ItemAndAbility(item, ability)
        fun row(c: WayChange, cost: Int) = OtherWay(c, plan, cost, null)
        val mixed = listOf(row(pair, 4), row(setup, 4), row(ability, 4), row(item, 4), row(WayChange.HeldItem("lifeorb", "Life Orb"), 2))
        assertEquals(listOf("Life Orb", "Choice Band", "Tough Claws (ability)", "After Swords Dance (+2 Atk)", "Choice Band + Tough Claws (ability)"), mixed.sortedWith(WAY_ORDER).map { it.change.label })
    }

    @Test fun fiveRowsShowThenShowAll() {
        val plan = SpPlan(Nature.ADAMANT, Stats.ZERO)
        val seven = (1..7).map { OtherWay(WayChange.HeldItem("i$it", "Item $it"), plan, it, null) }
        assertEquals(5, shownWays(seven, all = false).size)
        assertEquals(seven, shownWays(seven, all = true))
        assertEquals("Show all (7)", showAllLabel(seven))
        assertNull(showAllLabel(seven.take(5)))
        assertEquals(previewOtherWays().rows.size, 7) // the preview shows the cap and the button
    }

    @Test fun pairsOnlyWhenNoSingleChangeReaches() {
        // Adamant 32 Atk Thick Fat Azumarill's Liquidation vs 32 HP / 0 Def Impish Incineroar: Huge Power (x2) alone tops out at
        // 180-212 of 202 HP and Choice Band alone does less; together (x3) they OHKO.
        val azu = withSpecies(hard.attacker, species("azumarill"), data)
            .copy(nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32), moveId = "liquidation", item = null, ability = "thickfat")
        val i = hard.copy(attacker = azu, defender = hard.defender.copy(sp = Stats(32, 0, 0, 0, 0, 0)))
        assertTrue(reverseCalc(data, i, ReverseGoal.KO, 1).plans.isEmpty())
        val w = ways(i, ReverseGoal.KO, 1)!!
        assertTrue(w.rows.isNotEmpty())
        assertTrue(w.rows.size <= OTHER_WAYS_PAIRS)
        assertTrue(w.rows.all { it.change is WayChange.ItemAndAbility })
        w.rows.forEach { row ->
            val c = row.change as WayChange.ItemAndAbility
            val t = i.copy(attacker = azu.copy(item = c.item.id, ability = c.ability.id))
            assertEquals(powerToKo(data, t, 1, row.plan.nature), row.plan.sp)
        }
        assertTrue(w.rows.any { (it.change as WayChange.ItemAndAbility).ability.id == "hugepower" })
        assertNull(w.nearMiss)
        // A single change reaches here, so no pairs.
        assertTrue(ways(hard, ReverseGoal.KO, 1)!!.rows.none { it.change is WayChange.ItemAndAbility })
    }

    @Test fun nothingReachesShowsTheClosestChange() {
        // Same Azumarill into an Intimidate: Huge Power plus Choice Band at -1 still falls short; the pair comes closest.
        val azu = withSpecies(hard.attacker, species("azumarill"), data)
            .copy(nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32), moveId = "liquidation", item = null, ability = "thickfat")
        val i = hard.copy(attacker = azu, defender = hard.defender.copy(sp = Stats(32, 0, 0, 0, 0, 0), intimidate = true))
        val w = ways(i, ReverseGoal.KO, 1)!!
        assertTrue(w.rows.isEmpty())
        val miss = w.nearMiss!!
        assertTrue(miss, miss.startsWith("Choice Band + Huge Power (ability) · Closest: 32 Atk SP (Adamant): OHKO "))
    }

    @Test fun notesOnlyOnTheItemsTheSpecLists() {
        assertEquals("locks you into one move", itemNote("choiceband"))
        assertEquals("locks you into one move", itemNote("choicespecs"))
        assertEquals("locks you into one move", itemNote("choicescarf"))
        assertEquals("no status moves", itemNote("assaultvest"))
        assertEquals("loses 10% HP per attack", itemNote("lifeorb"))
        assertEquals("one use", itemNote("sitrusberry"))
        assertEquals("one use", itemNote("habanberry"))
        assertEquals("one use", itemNote("normalgem"))
        assertEquals("only from full HP; breaks after", itemNote("focussash"))
        val listed = setOf("choiceband", "choicespecs", "choicescarf", "assaultvest", "lifeorb", "focussash")
        calcItems(data).forEach { item ->
            val spec = item.id in listed || item.id.endsWith("berry") || item.id.endsWith("gem")
            assertEquals(item.id, spec, itemNote(item.id) != null)
        }
        assertEquals("only at full HP", abilityNote("multiscale"))
        assertEquals("only at full HP", abilityNote("shadowshield"))
        assertNull(abilityNote("toughclaws"))
        assertEquals("needs a turn", wayNote(WayChange.Setup("swordsdance", "Swords Dance", Stat.ATK, 2)))
        assertEquals(
            "locks you into one move; only at full HP",
            wayNote(WayChange.ItemAndAbility(WayChange.HeldItem("choiceband", "Choice Band"), WayChange.NewAbility("multiscale", "Multiscale"))),
        )
    }

    @Test fun setupTableMovesAreStatusMovesAndGrowthDoublesInSun() {
        val known = SETUP_MOVES.keys.filter { it in data.movesById }
        assertTrue(known.containsAll(listOf("swordsdance", "nastyplot", "irondefense", "calmmind", "bulkup", "dragondance")))
        known.forEach { assertEquals(it, "Status", data.movesById.getValue(it).category) }
        assertEquals(2, setupStage("swordsdance", Stat.ATK, Weather.NONE))
        assertEquals(0, setupStage("swordsdance", Stat.SPA, Weather.NONE))
        assertEquals(-1, setupStage("shellsmash", Stat.DEF, Weather.NONE))
        assertEquals(1, setupStage("growth", Stat.SPA, Weather.NONE))
        assertEquals(2, setupStage("growth", Stat.SPA, Weather.SUN))
    }

    @Test fun cancellingStopsTheSweep() {
        val r = reverseCalc(data, hard, ReverseGoal.KO, 1)
        var checks = 0
        otherWays(data, hard, ReverseGoal.KO, 1, r) { checks++ }
        assertTrue(checks > 100) // one per trial calc: about 100 items alone
        var seen = 0
        assertThrows(CancellationException::class.java) {
            otherWays(data, hard, ReverseGoal.KO, 1, r) { if (++seen > 20) throw CancellationException("newer input") }
        }
        assertEquals(21, seen) // nothing ran past the throw
    }

    @Test fun aTypicalSweepFinishesInUnderOneAndAHalfSeconds() {
        // The default calc (Garchomp into Intimidate Sitrus Incineroar, Doubles), with a neutral nature so both natures are tried.
        val typical = base.copy(defender = base.defender.copy(nature = Nature.HARDY))
        val cases = listOf(ReverseGoal.SURVIVE to 2, ReverseGoal.SURVIVE to 1, ReverseGoal.KO to 1, ReverseGoal.KO to 2)
        val bases = cases.map { (g, h) -> reverseCalc(data, typical, g, h) }
        otherWays(data, typical, ReverseGoal.KO, 1, bases[2]) // class loading and JIT warm-up
        cases.forEachIndexed { n, (g, h) ->
            // Best of three: other builds share this machine, and a stall there is not the sweep's time.
            var calcs = 0
            val times = (1..3).map {
                calcs = 0
                val start = System.nanoTime()
                otherWays(data, typical, g, h, bases[n]) { calcs++ }
                (System.nanoTime() - start) / 1_000_000
            }
            val w = otherWays(data, typical, g, h, bases[n])
            println("OtherWays timing $g $h: ${times.min()} ms (runs $times, $calcs trial calcs), rows=${w?.rows?.map { "${it.change.label}:${it.cost}" }}, nearMiss=${w?.nearMiss}")
            assertTrue("$g $h took ${times.min()} ms", times.min() < 1500)
        }
    }

    @Test fun theOwnersCaseNoItemOhkosOnlySwordsDanceDoes() {
        // Default Doubles calc: Adamant Life Orb Garchomp's Earthquake into Intimidate Sitrus 32/32 Impish Incineroar, one hit.
        val r = reverseCalc(data, base, ReverseGoal.KO, 1)
        assertTrue(r.plans.isEmpty())
        // The engine: no calc item gets a sure OHKO at any Atk SP (spread x0.75 and Intimidate each stop Choice Band).
        calcItems(data).forEach { assertNull(it.id, powerToKo(data, base.copy(attacker = base.attacker.copy(item = it.id)), 1, Nature.ADAMANT)) }
        val w = otherWays(data, base, ReverseGoal.KO, 1, r)!!
        assertTrue(w.rows.none { it.change is WayChange.HeldItem || it.change is WayChange.ItemAndAbility })
        val sd = w.rows.single()
        assertEquals(WayChange.Setup("swordsdance", "Swords Dance", Stat.ATK, 2), sd.change)
        assertEquals(Nature.ADAMANT, sd.plan.nature)
        assertEquals(25, sd.plan.sp.atk)
        assertEquals(powerToKo(data, base.copy(attacker = base.attacker.copy(boost = 2)), 1, Nature.ADAMANT), sd.plan.sp)
    }

    @Test fun aDefenderSetupRowIsRealButItsUseIsOff() {
        // Default calc, Hardy Incineroar, two Earthquakes: Bulk Up (+1 Def) is a way, computed with the engine's defender stage.
        val typical = base.copy(defender = base.defender.copy(nature = Nature.HARDY))
        val w = ways(typical, ReverseGoal.SURVIVE, 2)!!
        val bulk = w.rows.single { it.change is WayChange.Setup }
        assertEquals(WayChange.Setup("bulkup", "Bulk Up", Stat.DEF, 1), bulk.change)
        assertEquals("needs a turn", bulk.note)
        assertEquals(bulkToSurvive(data, typical, 2, bulk.plan.nature, mapOf(Stat.DEF to 1)), bulk.plan.sp)
        assertEquals(0.0, koWithin(data, typical.copy(defender = typical.defender.copy(nature = bulk.plan.nature, sp = bulk.plan.sp)), 2, mapOf(Stat.DEF to 1)), 0.0)
        // The calc has no defender stage, so Use would leave a calc that doesn't survive: it is off and changes nothing.
        assertEquals("The calc has no defender stages", wayUseBlocked(w, bulk))
        assertEquals(typical, applyWay(data, typical, w, bulk))
        assertNull(wayUseBlocked(w, w.rows.first { it.change is WayChange.HeldItem }))
    }

    @Test fun aBlockedUseSaysWhyOnItsOwnLineAndNeverWidensTheButton() {
        val inc = species("incineroar").baseStats
        val w = previewSurviveWays()
        val bulk = w.rows.single { it.change is WayChange.Setup }
        val parts = wayRowParts(w, bulk, inc, 32)
        assertEquals("After Bulk Up (+1 Def)", parts.label)
        assertFalse(parts.useEnabled)
        assertEquals("Use off: the calc has no defender stages", parts.offNote)
        assertEquals("Use After Bulk Up (+1 Def), off: the calc has no defender stages", parts.useSpoken)
        assertEquals(wayLine(bulk, w, inc, 32) + ". Use off: the calc has no defender stages", parts.description)
        assertEquals("${planLine(bulk.plan, Stat.DEF, ReverseGoal.SURVIVE, inc, 32)} · needs a turn", parts.plan) // the off note is not squeezed in here
        val vest = wayRowParts(w, w.rows.first(), inc, 32)
        assertTrue(vest.useEnabled)
        assertNull(vest.offNote)
        assertEquals("Use Air Balloon", vest.useSpoken)
        // A disabled reason turns PixelButton into a full-width column, which leaves the row's weighted label 0 dp wide.
        val card = java.io.File("src/main/java/app/pokihelp/feature/calc/OtherWaysCard.kt").readText()
        assertFalse("disabledReason =" in card)
        assertTrue("parts.offNote" in card)
    }

    @Test fun aHarmfulItemCollapsesIntoOneNoItemRow() {
        // Iron Ball grounds a Flying Corviknight, so Earthquake hits it. Any item the engine ignores only drops the Iron Ball:
        // one "No item" row, not a Leftovers or Rocky Helmet row each.
        val corv = withSpecies(hard.defender, species("corviknight"), data).copy(item = "ironball", nature = Nature.IMPISH, sp = Stats.ZERO)
        val grounded = hard.copy(defender = corv)
        val w = ways(grounded, ReverseGoal.SURVIVE, 1)!!
        val items = w.rows.filter { it.change is WayChange.HeldItem }
        assertEquals(listOf(WayChange.HeldItem(null, "No item")), items.map { it.change })
        assertEquals(0, items.single().cost)
        assertNull(items.single().note)
        assertNull(w.item("leftovers"))
        assertNull(w.item("airballoon")) // a balloon on a Flying type adds nothing either
        val used = applyWay(data, grounded, w, items.single())
        assertNull(used.defender.item)
        assertEquals(0.0, koWithin(data, used, 1), 0.0)
    }

    @Test fun theSetupLabelSaysWhatTheStepperReallyGains() {
        val chomp = species("garchomp")
        fun setup(boost: Int) = setupFor(data, hard, CalcSide.ATTACKER, hard.attacker.copy(boost = boost), chomp.learnset, Stat.ATK, "roughskin")
        assertEquals(2, setup(0)!!.stages)
        assertEquals(2, setup(-2)!!.stages)
        assertEquals("After Swords Dance (+1 Atk)", setup(5)!!.label)
        assertNull(setup(6))
        assertNull(setupFor(data, hard, CalcSide.ATTACKER, hard.attacker, chomp.learnset, Stat.ATK, "contrary"))
    }
}
