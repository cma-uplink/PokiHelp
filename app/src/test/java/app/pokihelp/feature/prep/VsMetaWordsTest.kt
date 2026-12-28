package app.pokihelp.feature.prep

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.21 Part 1: the Vs the meta verdict, its order and filter, and the plain words in each row. */
class VsMetaWordsTest {
    private fun cell(hits: Int?, chance: Double = 1.0, move: String = "gigaimpact") =
        CalcCell(move, 40.0, 50.0, hits?.let { KoResult(it, chance) }, "", VerdictKind.SURVIVES)

    private fun row(id: String, mine: CalcCell?, theirs: CalcCell?, order: Order = Order.FIRST) = MassRow(
        ThreatSet(MetaFixtures.mon(id, 1, 0.3), TeamSlot(speciesId = id), id), mine, theirs,
        SpeedCompare(if (order == Order.LAST) 100 else 150, if (order == Order.FIRST) 100 else 150, order),
    )

    @Test fun fewerHitsToKoWins() {
        assertEquals(Verdict.WIN, matchupVerdict(row("a", cell(1), cell(2), Order.LAST)))
        assertEquals(Verdict.LOSE, matchupVerdict(row("a", cell(3), cell(2), Order.FIRST)))
    }

    @Test fun equalHitsGoToWhoeverMovesFirst() {
        assertEquals(Verdict.WIN, matchupVerdict(row("a", cell(2), cell(2), Order.FIRST)))
        assertEquals(Verdict.LOSE, matchupVerdict(row("a", cell(2), cell(2), Order.LAST)))
        assertEquals(Verdict.EVEN, matchupVerdict(row("a", cell(2), cell(2), Order.TIE)))
    }

    /** Over a threat's sets: three quarters won is a win, a quarter or less a loss; the usual set's own while the rest loads. */
    @Test fun aVerdictOverSeveralSets() {
        val won = row("a", cell(1), cell(2))
        val lost = row("a", cell(3), cell(2))
        fun sets(top: Double) = listOf(FoeSet(TeamSlot("a"), top, top), FoeSet(TeamSlot("a"), 1 - top, 1 - top))
        assertEquals(Verdict.WIN, setsVerdict(listOf(won, lost), sets(0.8)))
        assertEquals(Verdict.EVEN, setsVerdict(listOf(won, lost), sets(0.6)))
        assertEquals(Verdict.LOSE, setsVerdict(listOf(lost, won), sets(0.8)))
        assertEquals(Verdict.LOSE, setsVerdict(listOf(lost, null), sets(0.6)))
        val rows = listOf(won, lost)
        assertEquals(mapOf(Verdict.WIN to 0, Verdict.EVEN to 2, Verdict.LOSE to 0), verdictCounts(rows) { Verdict.EVEN })
        assertEquals(rows, filterByVerdict(rows, Verdict.EVEN) { Verdict.EVEN })
        assertEquals(listOf(lost, won), orderRows(listOf(won, lost), byTrouble = true) { if (it === lost) Verdict.LOSE else Verdict.EVEN })
    }

    @Test fun noCellOrNoKoIsNever() {
        assertEquals(Verdict.WIN, matchupVerdict(row("a", cell(4), null)))
        assertEquals(Verdict.WIN, matchupVerdict(row("a", cell(4), cell(null))))
        assertEquals(Verdict.LOSE, matchupVerdict(row("a", null, cell(4), Order.FIRST)))
        assertEquals(Verdict.EVEN, matchupVerdict(row("a", null, null)))
        assertEquals(Verdict.EVEN, matchupVerdict(row("a", cell(null), cell(null), Order.LAST)))
    }

    @Test fun aChanceStillCountsItsHits() {
        assertEquals(Verdict.WIN, matchupVerdict(row("a", cell(1, 0.125), cell(2))))
    }

    private val win = row("win", cell(1), cell(3))
    private val even = row("even", null, null)
    private val loss = row("loss", cell(3), cell(1))
    private val win2 = row("win2", cell(2), null)
    private val loss2 = row("loss2", null, cell(2))
    private val usageOrder = listOf(win, loss, even, win2, loss2)

    @Test fun countsHaveEveryVerdict() {
        assertEquals(mapOf(Verdict.WIN to 2, Verdict.EVEN to 1, Verdict.LOSE to 2), verdictCounts(usageOrder))
        assertEquals(mapOf(Verdict.WIN to 0, Verdict.EVEN to 0, Verdict.LOSE to 0), verdictCounts(emptyList()))
    }

    @Test fun byTroublePutsLossesFirstAndKeepsUsageOrderWithin() {
        assertEquals(usageOrder, orderRows(usageOrder, byTrouble = false))
        assertEquals(listOf(loss, loss2, even, win, win2), orderRows(usageOrder, byTrouble = true))
    }

    @Test fun aTappedCountShowsOnlyItsRows() {
        assertEquals(usageOrder, filterByVerdict(usageOrder, null))
        assertEquals(listOf(win, win2), filterByVerdict(usageOrder, Verdict.WIN))
        assertEquals(listOf(even), filterByVerdict(usageOrder, Verdict.EVEN))
        assertEquals(listOf(loss, loss2), filterByVerdict(usageOrder, Verdict.LOSE))
    }

    @Test fun koWordsArePlain() {
        assertEquals("KO in 1 hit", koWords(cell(1)))
        assertEquals("KO in 2 hits", koWords(cell(2)))
        assertEquals("87.5% to KO in 1 hit", koWords(cell(1, 0.875)))
        assertEquals("12.5% to KO in 3 hits", koWords(cell(3, 0.125)))
        assertEquals("99.9% to KO in 2 hits", koWords(cell(2, 0.99995)))
        assertEquals("No KO in 5 hits", koWords(cell(null)))
        assertEquals("No KO in 4 hits", koWords(cell(null), maxHits = 4))
    }

    @Test fun speedWordsSayWhoMovesFirst() {
        assertEquals("You move first · 153 vs 113", speedWords(SpeedCompare(153, 113, Order.FIRST)))
        assertEquals("They move first · 172 vs 153", speedWords(SpeedCompare(153, 172, Order.LAST)))
        assertEquals("Speed tie · 153", speedWords(SpeedCompare(153, 153, Order.TIE)))
    }

    @Test fun noHitWords() {
        assertEquals("Giga Impact can't hit it", myNoHitWords("Giga Impact"))
        assertEquals("Your moves can't hit it", myNoHitWords(null))
        assertEquals("No attack that hurts you", THEIR_NO_HIT)
    }

    @Test fun theSpokenRowSaysWhoseHpTheRangeIs() {
        assertEquals("You: Giga Impact, 40.0–50.0% of their HP, KO in 2 hits.", spokenSide("You", "Giga Impact", cell(2), "40.0–50.0%", "x", "their"))
        assertEquals("Them: No attack that hurts you.", spokenSide("Them", null, null, null, THEIR_NO_HIT, "your"))
        val guide = VS_META_GUIDE.joinToString(" ") { it.second }
        assertTrue("% of their HP" in guide && "% of your HP" in guide)
    }

    // Part A3: the guide's samples read like the new rows (whole-number ranges, short hit words on the same line).
    @Test fun theGuideSamplesMatchTheRows() {
        val samples = VS_META_GUIDE.map { it.first }
        assertTrue("You  Giga Impact  ${rowRange(45.2, 53.1)} · ${koShort(cell(2))}" in samples)
        assertTrue("Them  Earthquake  ${rowRange(30.1, 35.6)} · ${koShort(cell(3))}" in samples)
        assertTrue(koShort(cell(1, 0.75)) in samples)
        assertTrue(koShort(cell(null)) in samples)
        assertTrue(samples.none { "KO in" in it }) // the long words are TalkBack's now
    }

    @Test fun summaryWords() {
        assertEquals("Pidgeot vs the top 10", vsTopTitle("Pidgeot", 10))
        assertEquals(listOf("Win", "Wins", "Even", "Loss", "Losses"),
            listOf(verdictCountLabel(Verdict.WIN, 1), verdictCountLabel(Verdict.WIN, 3), verdictCountLabel(Verdict.EVEN, 1), verdictCountLabel(Verdict.LOSE, 1), verdictCountLabel(Verdict.LOSE, 0)))
        assertEquals("Losses only", verdictFilterLabel(Verdict.LOSE))
        assertEquals("No wins against these threats.", noneOfVerdict(Verdict.WIN))
    }

    // 0.22 wave 1, Part A2: the folded settings row says what the list is tested against in one line.
    @Test fun testAgainstSummaryWords() {
        assertEquals("Top 10 · 1 spread · 4 attacks", testAgainstSummary(10, 1, 4, 4))
        assertEquals("Top 20 · 3 spreads · 4 attacks", testAgainstSummary(20, 3, 4, 4))
        assertEquals("Top 10 · 1 spread · 3 of 4 attacks", testAgainstSummary(10, 1, 3, 4))
        assertEquals("Top 10 · 1 spread · 1 of 4 attacks", testAgainstSummary(10, 1, 1, 4))
        assertEquals("Top 10 · 1 spread · 1 attack", testAgainstSummary(10, 1, 1, 1))
        assertEquals("Top 10 · 3 spreads · 2 attacks", testAgainstSummary(10, 3, 2, 2))
        assertEquals("Top 10 · 1 spread · No attacks", testAgainstSummary(10, 1, 0, 0))
        // Each drop that is on, in order; none of them: the plain matchup, nothing added.
        assertEquals("Top 10 · 1 spread · 4 attacks · Their Atk −1", testAgainstSummary(10, 1, 4, 4, theirAtkDrop = true))
        assertEquals("Top 10 · 1 spread · 4 attacks · Your SpA −1", testAgainstSummary(10, 1, 4, 4, mySpaDrop = true))
        assertEquals(
            "Top 30 · 1 spread · 3 of 4 attacks · Your Atk −1 · Their Atk −1 · Your SpA −1 · Their SpA −1",
            testAgainstSummary(30, 1, 3, 4, myAtkDrop = true, theirAtkDrop = true, mySpaDrop = true, theirSpaDrop = true),
        )
        assertTrue(listOf(true, false).none { testAgainstSummary(10, 1, 4, 4, it, it, it, it).contains("Intimidate") })
    }

    @Test fun testAgainstIsSpokenInFullWords() {
        assertEquals("Test against: Top 10, 1 spread, 4 attacks", testAgainstSpoken("Top 10 · 1 spread · 4 attacks"))
        assertEquals(
            "Test against: Top 10, 1 spread, 4 attacks, Your Attack minus 1, Their Special Attack minus 1",
            testAgainstSpoken(testAgainstSummary(10, 1, 4, 4, myAtkDrop = true, theirSpaDrop = true)),
        )
    }

    // Part A3: ranges in rows are whole numbers, each end rounded half up, with formatRange's en dash.
    @Test fun rowRangeIsWholeNumbers() {
        assertEquals("53–62%", rowRange(52.5, 62.3))
        assertEquals("53–63%", rowRange(52.5, 62.5))
        assertEquals("45–53%", rowRange(45.2, 53.1))
        assertEquals("0–1%", rowRange(0.0, 0.6))
        assertEquals("96–114%", rowRange(96.4, 113.5))
        assertEquals("100–100%", rowRange(99.5, 100.0))
    }

    @Test fun koShortWords() {
        assertEquals("1 hit", koShort(cell(1)))
        assertEquals("2 hits", koShort(cell(2)))
        assertEquals("75.0% for 1 hit", koShort(cell(1, 0.75)))
        assertEquals("12.5% for 3 hits", koShort(cell(3, 0.125)))
        assertEquals("99.9% for 2 hits", koShort(cell(2, 0.9999)))
        assertEquals("5+ hits", koShort(cell(null)))
    }
}
