package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.badgeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Compare card's verdict, "What's different" rows, speed line and spoken text. */
class CompareLogicTest {
    private val data = RealData.data
    private val d = defaultInputs(data) // Garchomp (Adamant, Life Orb) Earthquake into Incineroar, Doubles
    private fun view(b: Side, inputs: CalcInputs = d) = compareView(data, inputs.copy(compare = d.attacker, attacker = b))!!

    /** The default column with its damage scaled to [min]..[max] % of a 1000 HP target, and [ko]. */
    private fun column(label: String, min: Int, max: Int, ko: KoResult?): CompareColumn {
        val c = view(d.attacker).a
        val hit = c.damage.hits.first().copy(rolls = List(15) { min } + max, defenderHp = 1000)
        return c.copy(label = label, damage = c.damage.copy(hits = listOf(hit), later = listOf(hit)), ko = ko, badge = badgeText(ko))
    }
    private fun verdict(a: CompareColumn, b: CompareColumn) = compareVerdict(a, b).let { it.text to it.winner }

    @Test fun aDifferentKoDecidesTheVerdict() {
        val two = KoResult(2, 1.0)
        val three = KoResult(3, 1.0)
        assertEquals("A KOs faster: 2HKO vs 3HKO" to CompareWinner.A, verdict(column("A", 500, 600, two), column("B", 400, 450, three)))
        assertEquals("B KOs faster: 2HKO vs no KO" to CompareWinner.B, verdict(column("A", 10, 20, null), column("B", 500, 600, two)))
        assertEquals(
            "B is likelier to KO: 62.5% 2HKO vs 7.8% 2HKO" to CompareWinner.B,
            verdict(column("A", 465, 554, KoResult(2, 0.078)), column("B", 480, 570, KoResult(2, 0.625))),
        )
    }

    @Test fun sitrusExplainsAWeakerHitWithTheBetterKo() {
        // The owner's case: Choice Band hits harder, but always drops Incineroar to Sitrus range; Life Orb's low rolls don't.
        val v = view(d.attacker.copy(item = "choiceband"))
        assertEquals("7.8% 2HKO" to "3.5% 2HKO", v.a.badge to v.b.badge)
        assertEquals("B hits harder, but A is likelier to KO in 2: Sitrus Berry always heals after B's first hit, but not always after A's.", v.verdict.text)
        assertEquals(CompareWinner.SAME, v.verdict.winner)
        // Swapped, the letters follow.
        val swapped = compareView(data, d.copy(compare = d.attacker.copy(item = "choiceband")))!!
        assertEquals("A hits harder, but B is likelier to KO in 2: Sitrus Berry always heals after A's first hit, but not always after B's.", swapped.verdict.text)
        // Without the berry the two agree.
        val bare = view(d.attacker.copy(item = "choiceband"), d.copy(defender = d.defender.copy(item = null)))
        assertFalse(bare.verdict.text, "but" in bare.verdict.text)
        assertEquals(CompareWinner.B, bare.verdict.winner)
    }

    @Test fun sashAndHitCountsExplainAConflict() {
        fun col(label: String, rolls: List<Int>, counts: Map<Int, Double> = mapOf(rolls.size to 1.0), sash: Boolean = false, sturdy: Boolean = false): CompareColumn {
            val base = column(label, 10, 10, null)
            val hits = rolls.map { base.damage.hits.first().copy(rolls = List(16) { _ -> it }) }
            val dmg = base.damage.copy(hits = hits, later = hits, counts = counts, startHp = 1000, sash = sash, sturdy = sturdy)
            val ko = koOf(dmg, false)
            return base.copy(damage = dmg, ko = ko, badge = badgeText(ko))
        }
        assertEquals("B hits harder, but A can KO in 1: Focus Sash survives B's hit at 1 HP, and A hits more than once.", compareVerdict(col("A", listOf(600, 600), sash = true), col("B", listOf(1300), sash = true)).text)
        assertEquals("B hits harder, but A can KO in 1: Sturdy survives B's hit at 1 HP, and A hits more than once.", compareVerdict(col("A", listOf(600, 600), sturdy = true), col("B", listOf(1300), sturdy = true)).text)
        val many = col("A", List(5) { 210 }, mapOf(2 to 0.35, 3 to 0.35, 4 to 0.15, 5 to 0.15))
        assertEquals("B hits harder on average, but A can KO in 1: A can land up to 5 hits.", compareVerdict(many, col("B", listOf(800))).text)
    }

    @Test fun aConflictWithNoShownCauseJustStatesBothFacts() {
        val two = KoResult(2, 1.0)
        assertEquals("B hits harder, but A can KO in 2." to CompareWinner.SAME, verdict(column("A", 500, 600, two), column("B", 700, 800, KoResult(3, 1.0))))
        assertEquals("B hits harder, but A is likelier to KO in 2." to CompareWinner.SAME, verdict(column("A", 500, 600, KoResult(2, 0.5)), column("B", 700, 800, KoResult(2, 0.2))))
    }

    @Test fun sameKoComparesTheDamage() {
        val two = KoResult(2, 1.0)
        assertEquals("B hits harder: 4.5–5.0% more damage" to CompareWinner.B, verdict(column("A", 500, 600, two), column("B", 545, 650, two)))
        assertEquals("A hits harder: 2.0% more damage" to CompareWinner.A, verdict(column("A", 520, 620, two), column("B", 500, 600, two)))
        assertEquals("Same damage" to CompareWinner.SAME, verdict(column("A", 500, 600, two), column("B", 500, 600, two)))
        // Ahead at one roll, behind at the other: the average decides.
        assertEquals("B hits harder: 2.0% more damage on average" to CompareWinner.B, verdict(column("A", 500, 600, two), column("B", 490, 650, two)))
        assertEquals("Same damage on average" to CompareWinner.SAME, verdict(column("A", 500, 600, two), column("B", 490, 610, two)))
    }

    @Test fun rowsListOnlyWhatDiffers() {
        assertEquals(emptyList<DiffRow>(), view(d.attacker).rows)
        assertEquals(CompareWinner.SAME, view(d.attacker).verdict.winner)
        val b = d.attacker.copy(item = "choiceband", nature = Nature.JOLLY, sp = d.attacker.sp.copy(atk = 0), boost = 1, status = Status.BURN)
        val rows = view(b).rows
        assertEquals(listOf("Item", "Nature", "Atk SP", "Boost", "Status"), rows.map { it.label })
        assertEquals(DiffCell("Life Orb", itemId = "lifeorb"), rows[0].a)
        assertEquals(Nature.JOLLY, rows[1].b.nature)
        assertEquals("32" to "0", rows[2].a.text to rows[2].b.text)
        assertEquals("0" to "+1", rows[3].a.text to rows[3].b.text)
        assertEquals(Status.BURN, rows[4].b.status)
        // What the damage also reads: hits, the ability switch, the counters.
        assertEquals(listOf("Hits", "Ability effect", "Times hit"), compareRows(data, d.attacker, d.attacker.copy(hits = 3, abilityOn = true, timesHit = 2)).map { it.label })
        // No text ever carries an arrow: A and B sit in their own cells.
        assertTrue(rows.none { "→" in it.a.text || "→" in it.b.text })
    }

    @Test fun aNewPokemonShowsItsSpriteMoveAndStone() {
        val zard = withSpecies(d.attacker, data.speciesById.getValue("charizardmegay"), data).copy(moveId = "blastburn")
        val v = view(zard)
        assertEquals("charizardmegay", v.b.species.id)
        assertEquals("charizardmegay", v.rows.first { it.label == "Pokémon" }.b.species!!.id)
        assertEquals("Fire", v.rows.first { it.label == "Move" }.b.moveType)
        val stone = v.rows.first { it.label == "Item" }.b
        assertEquals("charizarditey", stone.itemId)
        assertEquals(zard.speciesId.let(data.speciesById::getValue).types, stone.megaTypes)
    }

    @Test fun speedLineShowsOnlyWhenTheOrderChanges() {
        assertNull(view(d.attacker.copy(item = "choiceband")).speed)
        val slow = d.attacker.copy(nature = Nature.BRAVE, sp = d.attacker.sp.copy(spe = 0), item = "ironball")
        assertEquals("A moves before Incineroar · B moves after it", view(slow).speed)
        assertEquals("B moves before Incineroar · A moves after it", view(slow, d.copy(trickRoom = true)).speed)
    }

    @Test fun spokenTextReadsAsSentences() {
        val v = view(d.attacker.copy(nature = Nature.JOLLY))
        assertTrue(compareSummary(v.a, v.defender.name).startsWith("A, pinned: Garchomp, Earthquake, Ground type, Life Orb. "))
        assertEquals("Nature. A: Adamant, raises Atk, lowers SpA. B: Jolly, raises Spe, lowers SpA.", diffSpoken(v.rows.single()))
        assertNull(compareView(data, d))
        assertNotNull(buildState(d.copy(compare = d.attacker), data).compareView)
    }
}
