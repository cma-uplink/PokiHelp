package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.koByUse
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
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

    /** A column that rolls [min]..[max] tenths of a percent of the target's HP, with KO odds by use. */
    private fun column(label: String, min: Int, max: Int, curve: List<Double>, accuracy: Int? = null, missCurve: List<Double> = curve): CompareColumn {
        val c = view(d.attacker).a
        val hit = c.damage.hits.first().copy(rolls = List(8) { min } + List(8) { max }, defenderHp = 1000)
        return c.copy(label = label, damage = c.damage.copy(hits = listOf(hit), later = listOf(hit), accuracy = accuracy), curve = curve, missCurve = missCurve)
    }

    /** A column whose hits each always do the given damage to a 1000 HP target; its KO odds come from the calc. */
    private fun hits(label: String, rolls: List<Int>, counts: Map<Int, Double> = mapOf(rolls.size to 1.0), sash: Boolean = false, sturdy: Boolean = false): CompareColumn {
        val base = column(label, 10, 10, never)
        val all = rolls.map { n -> base.damage.hits.first().copy(rolls = List(16) { n }) }
        val dmg = base.damage.copy(hits = all, later = all, counts = counts, startHp = 1000, sash = sash, sturdy = sturdy)
        return base.copy(damage = dmg, curve = dmg.koByUse(MAX_HITS, false))
    }
    private fun verdict(a: CompareColumn, b: CompareColumn) = compareVerdict(a, b, sitrus = false, defender = "Incineroar")

    // ---- Misses (review 1) ----

    @Test fun missesAreSaidBesideTheDamage() {
        val v = verdict(column("A", 500, 600, sure2), column("B", 545, 650, sure2, accuracy = 70))
        assertEquals("B hits harder, but misses 30% of the time", v.text)
        assertEquals(listOf("When it hits: 4.5–5.0% more of Incineroar's HP."), v.notes)
        assertEquals(CompareWinner.SAME, v.winner) // 70% of 59.8 is less than 55
        assertEquals(CompareWinner.B, verdict(column("A", 500, 600, sure2), column("B", 900, 999, sure2, accuracy = 90)).winner)
        assertEquals("Same damage, but B misses 10% of the time", verdict(column("A", 500, 600, sure2), column("B", 500, 600, sure2, accuracy = 90)).text)
        // The side that misses is behind anyway: the lead stands, the miss is a note.
        val behind = verdict(column("A", 500, 600, sure2, accuracy = 80), column("B", 545, 650, sure2))
        assertEquals("B hits harder: 4.5–5.0% more of Incineroar's HP", behind.text)
        assertEquals(listOf("A misses 20% of the time."), behind.notes)
    }

    @Test fun aKoLeadThatMissesUndoIsNotCalledFaster() {
        val a = column("A", 500, 600, sure2)
        val ohko = column("B", 1000, 1200, List(5) { 1.0 }, accuracy = 70, missCurve = listOf(0.7, 0.91, 0.973, 0.992, 0.998))
        val v = verdict(a, ohko)
        assertEquals("B KOs faster when it hits, but misses 30% of the time", v.text)
        assertEquals(listOf("A always KOs in 2."), v.notes)
        assertEquals(CompareWinner.SAME, v.winner)
        // Counting misses puts A ahead at every number of uses.
        val w = verdict(column("A", 500, 600, listOf(0.0, 0.6, 1.0, 1.0, 1.0)), column("B", 520, 620, listOf(0.0, 0.8, 1.0, 1.0, 1.0), 50, listOf(0.0, 0.2, 0.5, 0.7, 0.8)))
        assertEquals("B is likelier to KO in 2 when it hits, but misses 50% of the time", w.text)
        assertEquals(listOf("Counting misses, A is likelier to KO."), w.notes)
        // Misses that change nothing leave the lead alone.
        val kept = verdict(column("A", 300, 340, never), column("B", 500, 600, sure2, 90, listOf(0.0, 0.81, 0.97, 0.99, 1.0)))
        assertEquals("B KOs faster: 2HKO vs no KO" to CompareWinner.B, kept.text to kept.winner)
        assertEquals(listOf("B misses 10% of the time."), kept.notes)
    }

    @Test fun realMovesCountTheirMisses() {
        // Stone Edge (80%) against Rock Slide (90%): the banner or its notes name the misses.
        val v = view(d.attacker.copy(moveId = "stoneedge"), a = d.attacker.copy(moveId = "rockslide"))
        assertTrue(v.verdict.toString(), "20%" in v.verdict.text + v.verdict.notes)
        assertTrue(v.b.missCurve.zip(v.b.curve).all { (miss, hit) -> miss <= hit })
        assertEquals(v.b.damage.expectedPercent() * 0.8, v.b.damage.expectedPercent(misses = true), 1e-9)
    }

    // ---- KO (reviews 2 and 3) ----

    @Test fun aKoLeadDecidesTheVerdict() {
        val a = verdict(column("A", 500, 600, sure2), column("B", 400, 450, sure3))
        assertEquals("A KOs faster: 2HKO vs 3HKO" to CompareWinner.A, a.text to a.winner)
        val b = verdict(column("A", 465, 554, listOf(0.0, 0.078, 1.0, 1.0, 1.0)), column("B", 480, 570, listOf(0.0, 0.625, 1.0, 1.0, 1.0)))
        assertEquals("B is likelier to KO in 2: 62.5% vs 7.8%" to CompareWinner.B, b.text to b.winner)
    }

    @Test fun aSmallChanceIsNeverCalledACanKo() {
        val tenPercent = listOf(0.0, 0.1, 0.9, 1.0, 1.0)
        val v = verdict(column("A", 300, 560, tenPercent), column("B", 470, 499, sure3))
        assertEquals("B hits harder, but A has a 10% chance to KO in 2" to CompareWinner.SAME, v.text to v.winner)
        assertEquals(listOf("B always KOs in 3."), v.notes)
        // The same crossing with A also doing more.
        assertEquals("A has a 10% chance to KO in 2, but B always KOs in 3", verdict(column("A", 450, 560, tenPercent), column("B", 400, 450, sure3)).text)
        // A certain KO that can miss is never "always".
        val risky = verdict(column("A", 450, 560, tenPercent), column("B", 400, 450, sure3, 90, listOf(0.0, 0.0, 0.7, 0.9, 0.97)))
        assertEquals("A has a 10% chance to KO in 2, but B KOs in 3 if it hits", risky.text)
    }

    @Test fun sitrusExplainsAWeakerHitWithTheBetterKo() {
        // The owner's case: Choice Band hits harder, but always drops Incineroar to Sitrus range; Life Orb's low rolls don't.
        val band = d.attacker.copy(item = "choiceband")
        val v = view(band)
        assertEquals("7.8% 2HKO" to "3.5% 2HKO", v.a.badge to v.b.badge)
        assertEquals("B hits harder, but A has a 7.8% chance to KO in 2 (B: 3.5%)", v.verdict.text)
        assertEquals(listOf("Sitrus Berry always heals after B's first hit, but not always after A's."), v.verdict.notes)
        assertEquals("A hits harder, but B has a 7.8% chance to KO in 2 (A: 3.5%)", view(d.attacker, a = band).verdict.text)
        // Without the berry the two agree.
        assertEquals(CompareWinner.B, view(band, d.copy(defender = d.defender.copy(item = null))).verdict.winner)
    }

    @Test fun sashSturdyAndHitCountsExplainAConflict() {
        val sash = verdict(hits("A", listOf(600, 600), sash = true), hits("B", listOf(1300), sash = true))
        assertEquals("B hits harder, but A always KOs in 1", sash.text)
        assertEquals(listOf("Focus Sash survives B's hit at 1 HP, but A hits more than once."), sash.notes)
        // Both first hits would KO from full HP: A's second hit is still what gets past Sturdy.
        assertEquals(listOf("Sturdy survives B's hit at 1 HP, but A hits more than once."), verdict(hits("A", listOf(1000, 200), sturdy = true), hits("B", listOf(1300), sturdy = true)).notes)
        val breaker = hits("A", listOf(1100)).copy(ability = "Mold Breaker")
        assertEquals(listOf("Sturdy survives B's hit at 1 HP, but A's Mold Breaker ignores it."), verdict(breaker, hits("B", listOf(1300), sturdy = true)).notes)
        val conflictWithNoCause = verdict(column("A", 500, 600, sure2), column("B", 700, 800, sure3))
        assertEquals("B hits harder, but A always KOs in 2" to emptyList<String>(), conflictWithNoCause.text to conflictWithNoCause.notes)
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
        val v = verdict(many.copy(curve = never), column("B", 330, 330, never))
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
        assertEquals(listOf("Item", "Nature", "HP SP", "Atk SP", "Boost", "Status", "Current HP"), rows.map { it.label })
        assertEquals(DiffCell("Life Orb", itemId = "lifeorb"), rows[0].a)
        assertEquals("32" to "0", rows[3].a.text to rows[3].b.text)
        assertEquals(Status.BURN, rows[5].b.status)
        // Left-over hits, switches and counters that this move and ability don't read are not differences.
        assertEquals(emptyList<DiffRow>(), rows(d.attacker, d.attacker.copy(hits = 3, abilityOn = true, timesHit = 2)))
        val shot = d.attacker.copy(moveId = "scaleshot")
        assertEquals(listOf(DiffRow("Hits", DiffCell("Usual"), DiffCell("3 hits"))), rows(shot, shot.copy(hits = 3)))
        val fist = d.attacker.copy(moveId = "ragefist", ability = "analytic")
        assertEquals(listOf("Ability effect", "Times hit"), rows(fist, fist.copy(abilityOn = true, timesHit = 2)).map { it.label })
    }

    @Test fun aNewPokemonShowsItsSpriteMoveAndStone() {
        val mega = data.speciesById.getValue("charizardmegay")
        val v = view(withSpecies(d.attacker, mega, data).copy(moveId = "blastburn"))
        assertEquals(mega, v.rows.first { it.label == "Pokémon" }.b.species)
        assertEquals("Fire", v.rows.first { it.label == "Move" }.b.moveType)
        assertEquals("charizarditey" to mega.types, v.rows.first { it.label == "Item" }.b.let { it.itemId to it.megaTypes })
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
        assertEquals("A knocks out faster: knocks out in 2 hits versus knocks out in 3 hits", spokenKo("A KOs faster: 2HKO vs 3HKO"))
        assertEquals("7.8% chance to knock out in 2 hits", spokenKo("7.8% 2HKO"))
        assertEquals("knocks out in 1 hit", spokenKo("OHKO"))
        assertEquals("B hits harder, but A has a 10% chance to knock out in 2 hits", spokenKo("B hits harder, but A has a 10% chance to KO in 2"))
        assertEquals("B always knocks out in 3 hits.", spokenKo("B always KOs in 3."))
        val v = view(d.attacker.copy(nature = Nature.JOLLY))
        assertTrue(compareSummary(v.a, "Incineroar").let { it.startsWith("A, pinned: Garchomp, Earthquake, Ground type, Life Orb. ") && "of Incineroar's HP, 7.8% chance to knock out in 2 hits." in it })
        assertEquals("Nature. A: Adamant, raises Atk, lowers SpA. B: Jolly, raises Spe, lowers SpA.", diffSpoken(v.rows.single()))
    }

    @Test fun longWordsShrinkInsteadOfBreaking() {
        assertEquals(listOf("Tatsugiri\u2060-", "Stretchy\u2060-", "Mega"), unbreakablePieces(breakAfterHyphen("Tatsugiri-Stretchy-Mega")))
        assertEquals(1f, wordScale(100, 100))
        assertEquals(0.784f, wordScale(125, 100), 1e-4f)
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
