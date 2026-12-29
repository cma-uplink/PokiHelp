package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.koByUse
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Compare card's verdict, "What's different" rows, pinned field, speed line and spoken text. */
class CompareLogicTest {
    private val data = RealData.data
    private val d = defaultInputs(data) // Garchomp (Adamant, Life Orb) Earthquake into Incineroar (Sitrus Berry), Doubles
    private fun view(b: Side, inputs: CalcInputs = d, a: Side = d.attacker) = compareView(data, inputs.copy(compare = a, attacker = b))!!
    private fun rows(a: Side, b: Side) = compareRows(data, d.copy(attacker = a), d.copy(attacker = b))

    private val sure2 = listOf(0.0, 1.0, 1.0, 1.0, 1.0)
    private val sure3 = listOf(0.0, 0.0, 1.0, 1.0, 1.0)
    private val never = List(5) { 0.0 }

    /** [curve] when each use lands only [accuracy]% of the time: the odds that k of n uses land, times the chance after k hits. */
    private fun withMisses(curve: List<Double>, accuracy: Int): List<Double> = curve.indices.map { i ->
        val n = i + 1
        val p = accuracy / 100.0
        (1..n).sumOf { k -> (1..k).fold(1.0) { c, j -> c * (n - k + j) / j } * Math.pow(p, k.toDouble()) * Math.pow(1 - p, (n - k).toDouble()) * curve[k - 1] }
    }

    /** A column that rolls [min]..[max] tenths of a percent of the target's HP, with KO odds by use (when every use hits). */
    private fun column(label: String, min: Int, max: Int, curve: List<Double>, accuracy: Int? = null): CompareColumn {
        val missCurve = if (accuracy == null) curve else withMisses(curve, accuracy)
        val c = view(d.attacker).a
        val hit = c.damage.hits.first().copy(rolls = List(8) { min } + List(8) { max }, defenderHp = 1000)
        return c.copy(label = label, damage = c.damage.copy(hits = listOf(hit), later = listOf(hit), accuracy = accuracy), curve = curve, missCurve = missCurve)
    }

    /** A column whose hits each always do the given damage to a 1000 HP target; its KO odds come from the calc. */
    private fun hits(label: String, rolls: List<Int>, counts: Map<Int, Double> = mapOf(rolls.size to 1.0), sash: Boolean = false, sturdy: Boolean = false): CompareColumn {
        val base = column(label, 10, 10, never)
        val all = rolls.map { n -> base.damage.hits.first().copy(rolls = List(16) { n }) }
        val dmg = base.damage.copy(hits = all, later = all, counts = counts, startHp = 1000, sash = sash, sturdy = sturdy)
        return dmg.koByUse(MAX_HITS, false).let { base.copy(damage = dmg, curve = it, missCurve = it) }
    }
    private fun verdict(a: CompareColumn, b: CompareColumn) = compareVerdict(a, b, sitrus = false, defender = "Incineroar")

    // ---- Misses: every number and winner counts them ----

    @Test fun sureKosThatCanMissLoseToSureKosThatCannot() {
        // Dragon Pulse (never misses) against Draco Meteor (90%), both a sure KO when they hit: the extra damage is overkill.
        val target = data.species.first { t ->
            t.status == "legal" && "Dragon" in t.types && compareView(data, meteor(t))!!.let { it.a.curve[0] == 1.0 && it.b.curve[0] == 1.0 }
        }
        val v = compareView(data, meteor(target))!!
        assertEquals("B hits harder, but A always KOs in 1 hit (B: 90%)", v.verdict.text)
        assertEquals(CompareWinner.SAME, v.verdict.winner)
        assertEquals(listOf("B misses 10% of the time."), v.verdict.notes)
        // The same for two sure 2HKOs: 81% against 100%.
        assertEquals("B hits harder, but A always KOs in 2 hits (B: 81%)", verdict(column("A", 500, 600, sure2), column("B", 700, 800, sure2, 90)).text)
        // No damage lead left once misses count, and the sentence says so.
        assertEquals("B hits harder when it lands, but A always KOs in 2 hits (B: 49%)", verdict(column("A", 500, 600, sure2), column("B", 545, 650, sure2, 70)).text)
        // Equal damage: the safer side simply wins.
        val even = verdict(column("A", 500, 600, sure2), column("B", 500, 600, sure2, 90))
        assertEquals("A is likelier to KO in 2 hits: 100% vs 81%" to CompareWinner.A, even.text to even.winner)
    }
    private fun meteor(t: app.pokihelp.core.data.Species) = d.copy(
        defender = withSpecies(d.defender, t, data).copy(item = null), compare = d.attacker.copy(moveId = "dragonpulse", boost = 6), attacker = d.attacker.copy(moveId = "dracometeor", boost = 6),
    )

    @Test fun theSameRiskyMoveTwiceUsesTheRealChances() {
        // Stone Edge (80%) with two items into bare Incineroar: the numbers are the ones with misses, as on the result card.
        val edge = d.attacker.copy(moveId = "stoneedge", item = null, sp = d.attacker.sp.copy(atk = 0))
        val bare = d.copy(defender = d.defender.copy(item = null))
        val v = view(edge.copy(item = "choiceband"), bare, edge)
        for (c in listOf(v.a, v.b)) assertEquals(koOf(c.damage, false)!!.let { k -> c.damage.koByUse(k.hits, false, accuracy = true).last() }, c.missCurve[c.ko!!.hits - 1], 1e-12)
        assertFalse(v.verdict.toString(), "100%" in v.verdict.text || "always" in v.verdict.text)
        assertEquals("Both miss 20% of the time.", v.verdict.notes.last())
        val w = verdict(column("A", 465, 554, listOf(0.0, 0.625, 1.0, 1.0, 1.0), 80), column("B", 535, 634, sure2, 80))
        assertEquals("B is likelier to KO in 2 hits: 64% vs 40%" to CompareWinner.B, w.text to w.winner)
        assertEquals(listOf("Both miss 20% of the time."), w.notes)
        // A 10% chance on a 70% move is a 4.9% chance.
        assertEquals("A has a 4.9% chance to KO in 2 hits, but B always KOs in 3 hits", verdict(column("A", 450, 560, listOf(0.0, 0.1, 0.9, 1.0, 1.0), 70), column("B", 300, 350, sure3)).text)
    }

    @Test fun aKoLeadThatMissesUndoHasNoWinner() {
        val v = verdict(column("A", 500, 600, sure2), column("B", 1000, 1200, List(5) { 1.0 }, 70))
        assertEquals("B KOs faster when it hits, but misses 30% of the time" to CompareWinner.SAME, v.text to v.winner)
        assertEquals(listOf("A always KOs in 2 hits."), v.notes)
        // Counting misses puts A ahead at every number of uses.
        val w = verdict(column("A", 500, 600, listOf(0.0, 0.6, 1.0, 1.0, 1.0)), column("B", 520, 620, listOf(0.0, 0.8, 1.0, 1.0, 1.0), 50))
        assertEquals("B is likelier to KO in 2 hits when it hits, but misses 50% of the time" to CompareWinner.SAME, w.text to w.winner)
        assertEquals(listOf("Counting misses, A is likelier to KO in 2 hits: 60% vs 20%."), w.notes)
        // Misses that change nothing leave the lead alone; the odds shown count them.
        val kept = verdict(column("A", 300, 340, never), column("B", 500, 600, sure2, 90))
        assertEquals("B is likelier to KO in 2 hits: 81% vs 0%" to CompareWinner.B, kept.text to kept.winner)
        assertEquals(listOf("B misses 10% of the time."), kept.notes)
    }

    @Test fun damageCountsMisses() {
        // Neither KOs, so the average decides. Behind once misses count: no winner.
        val v = verdict(column("A", 100, 120, never), column("B", 120, 140, never, 70))
        assertEquals("B hits harder, but misses 30% of the time" to CompareWinner.SAME, v.text to v.winner)
        assertEquals(listOf("Counting misses, A does 1.9% more of Incineroar's HP."), v.notes)
        // Still ahead: it wins, by the gap that is left.
        val still = verdict(column("A", 100, 120, never), column("B", 180, 200, never, 90))
        assertEquals("B hits harder, but misses 10% of the time" to CompareWinner.B, still.text to still.winner)
        assertEquals(listOf("Counting misses, it still does 6.1% more of Incineroar's HP."), still.notes)
        // The weaker side is the one that misses.
        val behind = verdict(column("A", 100, 120, never, 80), column("B", 120, 140, never))
        assertEquals("B hits harder, counting misses: 4.2% more of Incineroar's HP", behind.text)
        assertEquals(listOf("A misses 20% of the time."), behind.notes)
        val same = verdict(column("A", 100, 120, never), column("B", 100, 120, never, 90))
        assertEquals("Same damage, but B misses 10% of the time" to CompareWinner.A, same.text to same.winner)
    }

    @Test fun aMoveThatRollsEveryHitKeepsLessThanItsListedAccuracy() {
        // Three hits at 90% each keep (0.9 + 0.81 + 0.729) / 3 = 81% of the damage; one roll at 90% keeps 90%.
        val axel = hits("A", listOf(70, 70, 70)).let { it.copy(damage = it.damage.copy(accuracy = 90, multiAccuracy = true), curve = never, missCurve = never) }
        assertEquals(21 * 0.813, axel.damage.expectedPercent(misses = true), 1e-9)
        val v = verdict(axel, column("B", 200, 200, never, 90))
        assertEquals("A hits harder, but each hit can miss (10% chance)" to CompareWinner.SAME, v.text to v.winner)
        assertEquals(listOf("Counting misses, B does 0.9% more of Incineroar's HP.", "B misses 10% of the time."), v.notes)
        assertEquals(listOf("Each of A's hits can miss (10% chance), B misses 10% of the time."), verdict(axel, column("B", 400, 400, never, 90)).notes)
    }

    // ---- KO ----

    @Test fun aKoLeadDecidesTheVerdict() {
        val a = verdict(column("A", 500, 600, sure2), column("B", 400, 450, sure3))
        assertEquals("A KOs faster: 2HKO vs 3HKO" to CompareWinner.A, a.text to a.winner)
        val b = verdict(column("A", 465, 554, listOf(0.0, 0.078, 1.0, 1.0, 1.0)), column("B", 480, 570, listOf(0.0, 0.625, 1.0, 1.0, 1.0)))
        assertEquals("B is likelier to KO in 2 hits: 62.5% vs 7.8%" to CompareWinner.B, b.text to b.winner)
        // A 0.02% chance one use earlier is too small to show and never becomes the headline.
        val tiny = verdict(column("A", 300, 340, listOf(0.0, 0.0, 0.0002, 1.0, 1.0)), column("B", 250, 260, listOf(0.0, 0.0, 0.0, 0.0, 1.0)))
        assertEquals("A KOs faster: 4HKO vs 5HKO", tiny.text)
    }

    @Test fun aSmallChanceIsNeverCalledACanKo() {
        val tenPercent = listOf(0.0, 0.1, 0.9, 1.0, 1.0)
        val v = verdict(column("A", 300, 560, tenPercent), column("B", 470, 499, sure3))
        assertEquals("B hits harder, but A has a 10% chance to KO in 2 hits" to CompareWinner.SAME, v.text to v.winner)
        assertEquals(listOf("B always KOs in 3 hits."), v.notes)
        assertEquals("A has a 10% chance to KO in 2 hits, but B always KOs in 3 hits", verdict(column("A", 450, 560, tenPercent), column("B", 400, 450, sure3)).text)
        // B's misses put it behind at 3 uses as well, so the second half is not said.
        val risky = verdict(column("A", 450, 560, tenPercent), column("B", 400, 450, sure3, 90))
        assertEquals("A is likelier to KO in 2 hits: 10% vs 0%", risky.text)
    }

    @Test fun sitrusExplainsAWeakerHitWithTheBetterKo() {
        // The owner's case: Choice Band hits harder, but always drops Incineroar to Sitrus range; Life Orb's low rolls don't.
        val band = d.attacker.copy(item = "choiceband")
        val v = view(band)
        assertEquals("7.8% 2HKO" to "3.5% 2HKO", v.a.badge to v.b.badge)
        assertEquals("B hits harder, but A has a 7.8% chance to KO in 2 hits (B: 3.5%)", v.verdict.text)
        assertEquals(listOf("Sitrus Berry always heals after B's first hit, but not always after A's."), v.verdict.notes)
        assertEquals("A hits harder, but B has a 7.8% chance to KO in 2 hits (A: 3.5%)", view(d.attacker, a = band).verdict.text)
        // Without the berry the two agree.
        assertEquals(CompareWinner.B, view(band, d.copy(defender = d.defender.copy(item = null))).verdict.winner)
    }

    @Test fun sashSturdyAndHitCountsExplainAConflict() {
        val sash = verdict(hits("A", listOf(600, 600), sash = true), hits("B", listOf(1300), sash = true))
        assertEquals("B hits harder, but A always KOs in 1 use", sash.text) // A hits twice in one use
        assertEquals(listOf("Focus Sash survives B's hit at 1 HP, but A hits more than once."), sash.notes)
        // Both first hits would KO from full HP: A's second hit is still what gets past Sturdy.
        assertEquals(listOf("Sturdy survives B's hit at 1 HP, but A hits more than once."), verdict(hits("A", listOf(1000, 200), sturdy = true), hits("B", listOf(1300), sturdy = true)).notes)
        val breaker = hits("A", listOf(1100)).copy(ability = "Mold Breaker")
        assertEquals(listOf("Sturdy survives B's hit at 1 HP, but A's Mold Breaker ignores it."), verdict(breaker, hits("B", listOf(1300), sturdy = true)).notes)
        val conflictWithNoCause = verdict(column("A", 500, 600, sure2), column("B", 700, 800, sure3))
        assertEquals("B hits harder, but A always KOs in 2 hits" to emptyList<String>(), conflictWithNoCause.text to conflictWithNoCause.notes)
    }

    @Test fun noEffectIsSaid() {
        val immune = d.copy(defender = withSpecies(d.defender, data.speciesById.getValue("charizard"), data))
        val v = view(d.attacker.copy(moveId = "dragonclaw"), immune)
        assertEquals("No effect", v.a.badge)
        assertEquals("A has no effect on Charizard" to CompareWinner.B, v.verdict.text to v.verdict.winner)
        assertTrue(compareSummary(v.a, "Charizard").endsWith("No effect on Charizard."))
        assertEquals("Neither move has any effect on Charizard", view(d.attacker, immune).verdict.text)
    }

    // ---- Expected damage (review 4) ----

    @Test fun theAverageComesFromTheRollsAndHitOdds() {
        val odds = mapOf(2 to 0.35, 3 to 0.35, 4 to 0.15, 5 to 0.15)
        val many = hits("A", List(5) { 100 }, odds)
        assertEquals(31.0, many.damage.expectedPercent(), 1e-9) // 3.1 hits, not the 3.5 midway between 2 and 5
        // B's 33% beats A's real 31%, though it loses to A's midpoint of 35%.
        val v = verdict(many.copy(curve = never, missCurve = never), column("B", 330, 330, never))
        assertEquals("B hits harder on average: 2.0% more of Incineroar's HP" to CompareWinner.B, v.text to v.winner)
    }

    @Test fun sameKoComparesTheDamage() {
        assertEquals("B hits harder: 4.5–5.0% more of Incineroar's HP", verdict(column("A", 500, 600, sure2), column("B", 545, 650, sure2)).text)
        assertEquals("A hits harder: 2.0% more of Incineroar's HP", verdict(column("A", 520, 620, sure2), column("B", 500, 600, sure2)).text)
        assertEquals("Same damage", verdict(column("A", 500, 600, sure2), column("B", 500, 600, sure2)).text)
        // Level at the low roll: one honest average, never "0.0–5.0%".
        assertEquals("B hits harder on average: 2.5% more of Incineroar's HP", verdict(column("A", 500, 600, sure2), column("B", 500, 650, sure2)).text)
        assertEquals("Same damage on average", verdict(column("A", 500, 600, sure2), column("B", 490, 610, sure2)).text)
    }

    // ---- The pinned field (review 5) ----

    @Test fun aKeepsTheFieldItWasPinnedOn() {
        val pinned = toggleCompare(d)
        val alone = view(d.attacker).a.range
        val live = pinned.copy(field = pinned.field.copy(reflect = true, weather = Weather.SUN), tailwind = true)
        val v = compareView(data, live)!!
        assertEquals(alone, v.a.range)
        assertTrue(v.b.damage.max < v.a.damage.max)
        assertEquals(listOf(DiffRow("Field", DiffCell("Nothing on"), DiffCell("Sun · Reflect · Tailwind"))), v.rows)
        // Swapping carries each side's field along; the format stays the app's.
        val swapped = swapCompare(live)
        assertEquals(d.field, swapped.field)
        assertEquals(live.field, swapped.compareField!!.field)
        assertEquals(v.b.range, compareView(data, swapped)!!.a.range)
        assertEquals(live, swapCompare(swapped))
        val singles = live.copy(field = live.field.copy(doubles = false))
        assertEquals(false, pinnedInputs(singles)!!.field.doubles)
        assertEquals(d, toggleCompare(pinned))
    }

    @Test fun aTargetThatSetsWeatherOrTerrainSetsItForBothSides() {
        val pinned = toggleCompare(d).copy(attacker = d.attacker.copy(item = "choiceband"))
        for ((id, ability) in listOf("rillaboom" to "grassysurge", "torkoal" to "drought", "tyranitar" to "sandstream")) {
            val target = withSpecies(d.defender, data.speciesById.getValue(id), data).copy(ability = ability, item = null)
            val i = withSetter(pinned.copy(defender = target), data, CalcSide.DEFENDER)
            assertTrue(id, i.field != d.field)
            assertEquals(id, i.field, i.compareField!!.field)
            val v = compareView(data, i)!!
            assertEquals(id, listOf("Item"), v.rows.map { it.label })
            assertTrue(id, v.b.damage.expectedPercent() > v.a.damage.expectedPercent()) // Choice Band is the stronger item on both fields
            assertFalse(id, v.verdict.text.startsWith("A hits harder"))
        }
        // B's own weather stays B's: A is saved without it.
        val drought = withSetter(pinned.copy(attacker = pinned.attacker.copy(ability = "drought")), data, CalcSide.ATTACKER)
        assertEquals(Weather.SUN, drought.field.weather)
        assertEquals(d.field, drought.compareField!!.field)
    }

    @Test fun aCalcSavedWithoutAFieldUsesTheLiveOne() {
        val old = d.copy(compare = d.attacker, field = d.field.copy(reflect = true))
        val v = compareView(data, old)!!
        assertEquals(v.b.range, v.a.range)
        assertEquals(emptyList<DiffRow>(), v.rows)
        assertNull(swapCompare(old).compareField)
        val json = encodeLastCalc(toggleCompare(old.copy(compare = null))).replace(Regex(",\"compareField\":\\{.*\\}\\}"), "}")
        assertTrue("compareField" !in json)
        assertEquals(old, decodeLastCalc(json, data))
    }

    @Test fun aNewerEditCancelsTheCalc() {
        val i = toggleCompare(d)
        assertThrows(CancellationException::class.java) { compareView(data, i) { throw CancellationException() } }
    }

    // ---- Rows, speed, speech ----

    @Test fun rowsListOnlyWhatDiffers() {
        assertEquals(emptyList<DiffRow>(), view(d.attacker).rows)
        val b = d.attacker.copy(item = "choiceband", nature = Nature.JOLLY, sp = d.attacker.sp.copy(atk = 0, hp = 0), boost = 1, status = Status.BURN, hpPercent = 50)
        val rows = view(b).rows
        assertEquals(listOf("Item", "Nature", "HP SP", "Atk SP", "Attack boost", "Status", "Current HP"), rows.map { it.label })
        assertEquals(DiffCell("Life Orb"), rows[0].a)
        assertEquals("32" to "0", rows[3].a.text to rows[3].b.text)
        assertEquals("0" to "+1", rows[4].a.text to rows[4].b.text)
        assertEquals(Status.BURN.label, rows[5].b.text)
        // Left-over hits, switches and counters that this move and ability don't read are not differences.
        assertEquals(emptyList<DiffRow>(), rows(d.attacker, d.attacker.copy(hits = 3, abilityOn = true, timesHit = 2)))
        val shot = d.attacker.copy(moveId = "scaleshot")
        assertEquals(listOf(DiffRow("Hits", DiffCell("Usual"), DiffCell("3 hits"))), rows(shot, shot.copy(hits = 3)))
        val fist = d.attacker.copy(moveId = "ragefist", ability = "analytic")
        assertEquals(listOf("Ability effect", "Times hit"), rows(fist, fist.copy(abilityOn = true, timesHit = 2)).map { it.label })
    }

    /** Every stage of the attacker counts, not only the one it attacks with; Foul Play's stepper is the target's. */
    @Test fun stagesAreDifferencesToo() {
        val fast = d.attacker.copy(stages = mapOf(Stat.SPE to 1))
        assertEquals(listOf(DiffRow("Speed boost", DiffCell("0"), DiffCell("+1"))), rows(d.attacker, fast))
        val foul = withSpecies(d.attacker, data.speciesById.getValue("umbreon"), data).copy(moveId = "foulplay")
        assertEquals(listOf("Target's Attack boost"), rows(foul, foul.copy(boost = 2)).map { it.label })
        assertEquals("B hits harder", verdictShort("B hits harder: 22.8\u201326.8% more of Incineroar's HP"))
        assertEquals("Same damage", verdictShort("Same damage"))
    }

    @Test fun aNewPokemonNamesItsMoveAndStone() {
        val mega = data.speciesById.getValue("charizardmegay")
        val v = view(withSpecies(d.attacker, mega, data).copy(moveId = "blastburn"))
        fun b(label: String) = v.rows.first { it.label == label }.b.text
        assertEquals(listOf("Mega Charizard Y", "Blast Burn", "Charizardite Y"), listOf("Pok\u00e9mon", "Move", "Item").map(::b))
    }

    @Test fun speedLineShowsOnlyWhenTheOrderChanges() {
        assertNull(view(d.attacker.copy(item = "choiceband")).speed)
        val slow = d.attacker.copy(nature = Nature.BRAVE, sp = d.attacker.sp.copy(spe = 0), item = "ironball")
        assertEquals("A moves before Incineroar · B moves after it", view(slow).speed)
        assertEquals("A moves after Incineroar · B moves before it", view(slow, d.copy(trickRoom = true)).speed)
        val mirror = d.copy(defender = d.attacker)
        assertEquals("A ties with Garchomp · B moves after it", view(slow, mirror).speed)
    }

    @Test fun talkBackHearsWordsNotShorthand() {
        assertEquals("A knocks out faster: knocks out in 2 uses versus knocks out in 3 uses", spokenKo("A KOs faster: 2HKO vs 3HKO"))
        assertEquals("7.8% chance to knock out in 2 uses", spokenKo("7.8% 2HKO"))
        assertEquals("knocks out in 1 use", spokenKo("OHKO"))
        assertEquals("B hits harder, but A has a 10% chance to knock out in 2 uses", spokenKo("B hits harder, but A has a 10% chance to KO in 2 uses"))
        // Uses, not hits: A's one use is several hits here.
        assertEquals("A always knocks out in 1 use.", spokenKo("A always KOs in 1 use."))
        val v = view(d.attacker.copy(nature = Nature.JOLLY))
        assertTrue(compareSummary(v.a, "Incineroar").let { it.startsWith("A, pinned: Garchomp, Earthquake, Ground type, Life Orb. ") && "of Incineroar's HP, 7.8% chance to knock out in 2 uses." in it })
        assertEquals("Nature. A: Adamant, raises Atk, lowers SpA. B: Jolly, raises Spe, lowers SpA.", diffSpoken(v.rows.single()))
    }

    /** Two lines at 411dp hold about 80 characters of the banner and 84 of a note; checked over real pairs with the longest name. */
    @Test fun sentencesStayShort() {
        val target = data.species.filter { it.status == "legal" }.maxBy { it.name.length }
        val inputs = d.copy(defender = withSpecies(d.defender, target, data).copy(item = "sitrusberry"))
        val moves = moveOptions(data, data.speciesById.getValue("garchomp")).filter { it.supported }.map { it.move.id }
        for (x in moves) for (y in listOf("stoneedge", "scaleshot", "earthquake")) {
            val v = view(d.attacker.copy(moveId = y, item = "choiceband"), inputs, d.attacker.copy(moveId = x)).verdict
            assertTrue(v.text, v.text.length <= 80)
            v.notes.forEach { assertTrue(it, it.length <= 84) }
            assertTrue(v.toString(), "can KO" !in v.text && v.notes.size <= 2)
        }
    }
}
