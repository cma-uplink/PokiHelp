package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.koWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every stat has its own stage since 0.51: how a stage is kept, moved and stored, and what one tap changes and takes back. */
class StagesTest {
    private val data = RealData.data
    private val d = defaultInputs(data)

    @Test fun theAttackStageIsTheStepperAndTheOthersAreKeptBeside() {
        val a = withStage(data, withStage(data, d.attacker, Stat.ATK, 2, attacker = true), Stat.SPE, 1, attacker = true)
        assertEquals(2, a.boost)
        assertEquals(mapOf(Stat.SPE to 1), a.stages)
        assertEquals(2, stageOf(data, a, Stat.ATK, attacker = true))
        assertEquals(1, stageOf(data, a, Stat.SPE, attacker = true))
        assertEquals(6, stageOf(data, withStage(data, a, Stat.DEF, 9, attacker = true), Stat.DEF, attacker = true))
        assertEquals(a.copy(stages = emptyMap()), withStage(data, a, Stat.SPE, 0, attacker = true))
    }

    @Test fun aStageStaysWithItsStatWhenTheMoveChanges() {
        val a = d.attacker.copy(boost = 2)
        val special = withMove(data, a, "dracometeor")
        assertEquals(0, special.boost)
        assertEquals(2, stageOf(data, special, Stat.ATK, attacker = true))
        assertEquals(2, withMove(data, special, "earthquake").boost)
    }

    @Test fun aDefendersStageLowersTheHitAndSwapsWithIt() {
        val up = d.copy(defender = withStage(data, d.defender, Stat.DEF, 1, attacker = false))
        assertTrue(damageOf(data, up).max < damageOf(data, d).max)
        val turned = swapSides(up, data)
        assertEquals(1, stageOf(data, turned.attacker, Stat.DEF, attacker = true))
    }

    @Test fun aSpeedStageCountsInWhoMovesFirst() {
        val plain = sideSpeed(data, d, d.attacker, false)
        assertEquals(plain * 3 / 2, sideSpeed(data, d, withStage(data, d.attacker, Stat.SPE, 1, attacker = true), false))
    }

    @Test fun stagesAreStoredAndOldCalcsStillOpen() {
        val i = d.copy(defender = d.defender.copy(stages = mapOf(Stat.SPD to -1)))
        assertEquals(i, decodeLastCalc(encodeLastCalc(i), data))
        val old = encodeLastCalc(d).replace(Regex(",\"stages\":\\{[^}]*\\}"), "")
        assertFalse("stages" in old)
        assertEquals(d, decodeLastCalc(old, data))
    }

    @Test fun otherWaysOnlyShowsWhatHitsHarder() {
        val ways = damageWays(data, d)
        val now = damageOf(data, d)
        assertTrue(ways.size in 1..DAMAGE_WAYS_SHOWN)
        assertTrue(ways.all { it.maxPercent > now.maxPercent })
        assertEquals(ways.map { it.maxPercent }.sortedDescending(), ways.map { it.maxPercent })
        for (w in ways) assertEquals(w.label, w.maxPercent, damageOf(data, withSingleChange(data, d, w.change)).maxPercent, 1e-9)
        // Nothing helps a hit that does nothing.
        val flying = d.copy(defender = withSpecies(d.defender, data.speciesById.getValue("corviknight"), data))
        assertEquals(emptyList<DamageWay>(), damageWays(data, flying))
    }

    @Test fun undoTakesBackOneTapAndKeepsWhatCameAfter() {
        val after = d.copy(attacker = d.attacker.copy(item = "choiceband"))
        val later = after.copy(attacker = after.attacker.copy(nature = Nature.JOLLY), trickRoom = true)
        assertEquals(d.copy(attacker = d.attacker.copy(nature = Nature.JOLLY), trickRoom = true), undoChange(data, later, d, after))
        val bulk = d.copy(defender = d.defender.copy(nature = Nature.CAREFUL, sp = Stats(32, 0, 0, 0, 32, 2)))
        assertEquals(d, undoChange(data, bulk, d, bulk))
        // Another Pok\u00e9mon since: its set is not touched.
        val other = after.copy(attacker = withSpecies(after.attacker, data.speciesById.getValue("rillaboom"), data))
        assertEquals(other, undoChange(data, other, d, after))
    }

    /** Every part goes back only while it still is what the tap made it: what was set on the same side since stays. */
    @Test fun undoLeavesWhatWasEditedSince() {
        val spread = d.copy(attacker = d.attacker.copy(nature = Nature.JOLLY, sp = Stats(0, 20, 14, 0, 0, 32)))
        // Attack points moved on by hand; the rest is still the applied spread.
        val later = spread.copy(attacker = spread.attacker.copy(sp = Stats(0, 25, 9, 0, 0, 32)))
        val undone = undoChange(data, later, d, spread).attacker
        assertEquals(Nature.ADAMANT, undone.nature)
        assertEquals("HP has no room left in the total", Stats(0, 25, 9, 0, 0, 32), undone.sp)
        // The item was changed again: Undo of the first swap leaves it.
        val band = d.copy(attacker = d.attacker.copy(item = "choiceband"))
        val scarf = band.copy(attacker = band.attacker.copy(item = "choicescarf"))
        assertEquals(scarf, undoChange(data, scarf, d, band))
    }

    @Test fun undoGivesPointsBackWithinTheTotal() {
        val before = d.copy(attacker = d.attacker.copy(sp = Stats(32, 32, 2, 0, 0, 0)))
        val after = before.copy(attacker = before.attacker.copy(sp = Stats(0, 32, 2, 0, 0, 32)))
        assertEquals(before, undoChange(data, after, before, after))
        val later = after.copy(attacker = after.attacker.copy(sp = Stats(20, 14, 0, 0, 0, 32))) // HP, Attack and Defense by hand since
        val undone = undoChange(data, later, before, after).attacker.sp
        assertEquals(Stats(20, 14, 0, 0, 0, 0), undone)
        assertTrue(undone.total <= data.rules.maxSpTotal)
    }

    @Test fun undoKeepsAStageAndAConditionSetSince() {
        val boosted = withSingleChange(data, d, SingleChange.Boost)
        val more = boosted.copy(attacker = withStage(data, boosted.attacker, Stat.SPE, 1, attacker = true), field = boosted.field.copy(weather = Weather.RAIN))
        val undone = undoChange(data, more, d, boosted)
        assertEquals(0, undone.attacker.boost)
        assertEquals(mapOf(Stat.SPE to 1), undone.attacker.stages)
        assertEquals(Weather.RAIN, undone.field.weather)
        val helped = withSingleChange(data, d, SingleChange.HelpingHand)
        assertEquals(d.field.copy(crit = true), undoChange(data, helped.copy(field = helped.field.copy(crit = true)), d, helped).field)
        // Another move, then a stage for that move: Undo brings the move and its own stage back, the new stage stays with its stat.
        val up = d.copy(attacker = d.attacker.copy(boost = 2))
        val special = withSingleChange(data, up, SingleChange.OtherMove("dracometeor"))
        val raised = special.copy(attacker = withStage(data, special.attacker, Stat.SPA, 1, attacker = true))
        val back = undoChange(data, raised, up, special).attacker
        assertEquals("earthquake", back.moveId)
        assertEquals(2, back.boost)
        assertEquals(mapOf(Stat.SPA to 1), back.stages)
    }

    /** The hit back is the same calc as the swapped one, whatever stages stand on either side. */
    @Test fun theHitBackCountsBothSidesStages() {
        val base = d.copy(defender = d.defender.copy(intimidate = false, moveId = "flareblitz"))
        val plain = damageOf(data, backInputs(data, base))
        val up = base.copy(defender = withStage(data, base.defender, Stat.ATK, 1, attacker = false))
        assertTrue("my Attack stage counts", damageOf(data, backInputs(data, up)).max > plain.max)
        assertEquals(damageOf(data, swapSides(up, data)).rolls, damageOf(data, backInputs(data, up)).rolls)
        assertTrue(liveThenKo(data, up)!!.backRange != liveThenKo(data, base)!!.backRange)
        // Foul Play hits with the foe's Attack: its own stage is a stage of the target then.
        val foul = base.copy(attacker = base.attacker.copy(boost = 2), defender = base.defender.copy(moveId = "foulplay"))
        assertTrue(damageOf(data, backInputs(data, foul)).max > damageOf(data, backInputs(data, foul.copy(attacker = foul.attacker.copy(boost = 0)))).max)
        assertEquals(damageOf(data, swapSides(foul, data)).rolls, damageOf(data, backInputs(data, foul)).rolls)
    }

    @Test fun aStageSetBeforeTheFirstMoveCounts() {
        val none = withStage(data, d.attacker.copy(moveId = null), Stat.ATK, 2, attacker = true)
        val first = withMove(data, none, "earthquake")
        assertEquals(2, first.boost)
        assertEquals(emptyMap<Stat, Int>(), first.stages)
    }

    /** Icy Wind lowers the Speed the Speed-based moves read, not only who moves first. */
    @Test fun icyWindCountsInSpeedBasedDamage() {
        val slowed = d.defender.copy(icyWinds = 1)
        assertTrue(sideSpeed(data, d, slowed, false) < sideSpeed(data, d, d.defender, false))
        assertEquals(sideSpeed(data, d, withStage(data, d.defender, Stat.SPE, -1, attacker = false), false), sideSpeed(data, d, slowed, false))
        val ball = d.copy(attacker = d.attacker.copy(moveId = "electroball"), defender = withSpecies(d.defender, data.speciesById.getValue("pelipper"), data))
        val more = ball.copy(defender = ball.defender.copy(icyWinds = 2))
        assertTrue(damageOf(data, more).max > damageOf(data, ball).max)
    }

    @Test fun theMovePickerKnowsEveryAttacksDamage() {
        val all = moveDamages(data, d)
        val now = damageOf(data, d)
        assertEquals(now.minPercent to now.maxPercent, all["earthquake"])
        assertTrue("dragonclaw" in all && "protect" !in all)
    }

    @Test fun koWordsAreShort() {
        assertEquals("Immune", koWord(null, immune = true))
        assertEquals("Survives", koWord(null))
        assertEquals("OHKO", koWord(KoResult(1, 1.0)))
        assertEquals("2HKO", koWord(KoResult(2, 1.0)))
        assertEquals("3 hits", koWord(KoResult(3, 1.0)))
        assertEquals("2 uses", koWord(KoResult(2, 1.0), uses = true))
        assertEquals("7.8% 2HKO", koWord(KoResult(2, 0.078)))
    }

    @Test fun checkedFoesFollowTheSearch() {
        assertEquals(listOf(0, 8, 20), listOf(0f, 0.4f, 1f).map { checkedFoes(it, 20) })
    }

    /** The second foe the player picks: its used set, the hardest hit unless an attack is named, and nobody's stages. */
    @Test fun aChosenSecondFoeBringsItsOwnSet() {
        val rilla = data.speciesById.getValue("rillaboom")
        val boosted = d.copy(attacker = d.attacker.copy(boost = 2, stages = mapOf(Stat.SPE to 1)))
        val foe = chosenFoe(data, boosted, null, rilla)!!
        assertEquals("rillaboom", foe.speciesId)
        assertEquals(0 to emptyMap<Stat, Int>(), foe.boost to foe.stages)
        val best = damageOf(data, boosted.copy(attacker = foe)).max
        assertTrue(moveDamages(data, boosted.copy(attacker = foe)).values.all { it.second <= best * 100.0 / damageOf(data, d).defenderHp + 1e-6 })
        assertEquals("fakeout", chosenFoe(data, d, null, rilla, "fakeout")!!.moveId)
    }

    @Test fun turnOrderNamesWhoIsFaster() {
        // Garchomp (base 102) against Incineroar (60) and Sneasler (120), all with the same points.
        fun side(id: String, move: String) = withSpecies(d.attacker, data.speciesById.getValue(id), data).copy(moveId = move, item = null, nature = Nature.HARDY, sp = Stats.ZERO)
        val me = side("garchomp", "earthquake")
        val i = d.copy(attacker = side("incineroar", "flareblitz"), defender = me, tailwind = false)
        val cat = side("sneasler", "closecombat")
        assertEquals("Garchomp moves before Incineroar, after Sneasler", turnOrder(data, i, cat, myTailwind = false))
        assertEquals("Garchomp moves before both", turnOrder(data, i, cat, myTailwind = true))
        assertEquals("Garchomp moves before Sneasler, after Incineroar", turnOrder(data, i.copy(trickRoom = true), cat, myTailwind = false))
        assertEquals("Garchomp moves after both", turnOrder(data, i.copy(attacker = i.attacker.copy(moveId = "fakeout")), cat, myTailwind = false))
        assertNull(turnOrder(data, i.copy(defender = me.copy(moveId = null)), cat, false))
    }

    @Test fun theHitBackCardSaysWhatIsMissing() {
        val i = swapSides(d.copy(defender = d.defender.copy(moveId = "flareblitz")), data).let { it.copy(defender = it.defender.copy(moveId = "earthquake")) }
            .let { it.copy(attacker = it.attacker.copy(intimidate = false), defender = it.defender.copy(intimidate = false), trickRoom = true) } // the foe moves first
        val r = liveThenKo(data, i)!!
        assertEquals("Not yet" to StatusTone.WARN, tradeBadge(r))
        assertTrue(r.line, r.line.startsWith("Lives Flare Blitz (16 of 16 rolls), then"))
        assertTrue(r.step!!.title, r.step.label == "Closest" && r.step.item != null || r.step.plan != null)
        assertEquals("With Helping Hand: OHKO 16 of 16", nearMissWords("To KO back: With Helping Hand: OHKO 16 of 16"))
        assertEquals("To live it: a \u00b7 To KO back: b", nearMissWords("To live it: a \u00b7 To KO back: b"))
        assertEquals("Moves first, then never OHKOs it", tradeLine(TradePlan(Nature.JOLLY, Stats.ZERO, 16, 0), false, "Flare Blitz", false))
    }
}
