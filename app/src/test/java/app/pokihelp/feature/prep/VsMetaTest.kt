package app.pokihelp.feature.prep

import androidx.compose.runtime.saveable.SaverScope
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.components.LineMark
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.DefaultMassCalc
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vs the meta (C14): the setup and its one line, the words of a row, and which sources are named. */
class VsMetaTest {
    /** The row under the wide line is the list's first foe whose sprite the line opens on, not one that is scrolled away. */
    @Test fun theFirstRowIsInView() {
        fun mark(key: String, percent: Double) = LineMark(key, key, null, "normal", percent)
        val marks = listOf(mark("a", 180.0), mark("b", 90.0), mark("c", 50.0), mark("d", 0.0))
        assertEquals("b", firstInView(marks, 360f))
        assertEquals("a", firstInView(marks, 840f))
        assertEquals(null, firstInView(listOf(mark("d", 0.0)), 360f))
    }

    @Test fun theSetupLineSaysHowManyFoesThereAre() {
        assertEquals("Top 20 \u00b7 1 spread \u00b7 4 attacks", setupLine(VsMetaSetup(), 4, 4))
        assertEquals("Top 7 \u00b7 1 spread \u00b7 4 attacks", setupLine(VsMetaSetup(), 4, 4, foes = 7))
    }

    @Test fun smogonKeepsItsShareLiveShowsTheRank() {
        val m = mon("garchomp", 1, 0.414)
        assertEquals("#1 · 41.4%", vsMetaRankText(m, rankOnly = false))
        assertEquals("#1", vsMetaRankText(m, rankOnly = true))
    }

    @Test fun theSetupIsOneLine() {
        val s = VsMetaSetup()
        assertEquals("Top 20 · 1 spread · 4 attacks", setupLine(s, 4, 4))
        assertEquals("Top 10 · 3 spreads · 3 of 4 attacks", setupLine(s.copy(top = 10, topSpreads = true), 3, 4))
        assertEquals("Top 20 · 1 spread · 1 attack", setupLine(s, 1, 1))
        assertEquals("Top 20 · 1 spread · No attacks", setupLine(s, 0, 0))
        assertEquals("Top 20 · 1 spread · 4 attacks · Intimidate, Parting Shot", setupLine(s.copy(intimidate = true, partingShot = true), 4, 4))
        assertEquals("Top 20 · 1 spread · 4 attacks · Icy Wind, Snarl on them", setupLine(s.copy(icyWind = true, snarl = true, dropsOn = DropsOn.THEM), 4, 4))
    }

    @Test fun thePlainMatchupIsTheDefaultAndEachDropReachesItsSide() {
        assertEquals(MassOptions(doubles = true), VsMetaSetup().options(true))
        val all = VsMetaSetup(topSpreads = true, intimidate = true, icyWind = true, snarl = true, partingShot = true)
        assertEquals(MassOptions(false, 3, true, true, true, true, false, true, true, true, true), all.options(false))
        assertEquals(MassOptions(true, 3, myAtkDrop = true, mySpaDrop = true, myIcyWind = true, myPartingShot = true), all.copy(dropsOn = DropsOn.YOU).options(true))
        assertEquals(MassOptions(true, 3, theirAtkDrop = true, theirSpaDrop = true, theirIcyWind = true, theirPartingShot = true), all.copy(dropsOn = DropsOn.THEM).options(true))
    }

    @Test fun theSetupSurvivesProcessDeath() {
        val s = VsMetaSetup(30, true, true, intimidate = true, icyWind = false, snarl = true, partingShot = true, dropsOn = DropsOn.YOU)
        val saved = with(VsMetaSetup.Saver) { SaverScope { true }.save(s) }!!
        assertEquals(s, VsMetaSetup.Saver.restore(saved))
    }

    private fun cell(min: Double, max: Double, hits: Int?, chance: Double = 1.0) = CalcCell("earthquake", min, max, hits?.let { KoResult(it, chance) }, "", VerdictKind.SURVIVES)

    @Test fun aRowCountsTheHitsOfTheLowestRoll() {
        assertEquals("1 hit", lowRollHits(cell(100.0, 120.0, 1)))
        assertEquals("2 hits", lowRollHits(cell(90.0, 106.0, 1, 0.4)))
        assertEquals("3 hits", lowRollHits(cell(45.0, 53.0, 2, 0.6)))
        assertEquals("2 hits", lowRollHits(cell(45.0, 53.0, 2))) // sure in two with what the calc counts beside the damage
        assertEquals("5+ hits", lowRollHits(cell(5.0, 6.0, null)))
        assertEquals("5+ hits", lowRollHits(cell(19.0, 23.0, 5, 0.5)))
    }

    private fun row(mine: CalcCell?, theirs: CalcCell?, order: Order) = MassRow(ThreatSet(mon("kingambit", 1, 0.3), TeamSlot("kingambit"), "a"), mine, theirs, SpeedCompare(150, 150, order))

    @Test fun theVerdictLineNamesWhoKosFirst() {
        val one = cell(100.0, 120.0, 1)
        fun line(r: MassRow, v: Verdict = matchupVerdict(r)) = verdictLine("Garchomp", "Kingambit", r, v)
        assertEquals("Garchomp gets the KO first", line(row(one, null, Order.LAST)))
        assertEquals("Kingambit gets the KO first", line(row(null, one, Order.FIRST)))
        assertEquals("Neither gets a KO", line(row(null, null, Order.FIRST)))
        assertEquals("A Speed tie decides", line(row(one, one, Order.TIE)))
        assertEquals("It depends on Kingambit\u2019s set", line(row(one, null, Order.FIRST), Verdict.EVEN))
        assertEquals(listOf("Garchomp first", "Kingambit first", "Speed tie"), Order.entries.sortedBy { listOf(Order.FIRST, Order.LAST, Order.TIE).indexOf(it) }.map { speedFirst("Garchomp", "Kingambit", SpeedCompare(1, 1, it)) })
    }

    @Test fun theLineStandsAtTheAverageOfTheChosenSide() {
        val r = row(cell(40.0, 50.0, 3), cell(0.0, 0.0, null), Order.FIRST)
        assertEquals(45.0, averageDamage(r, take = false)!!, 1e-9)
        assertNull(averageDamage(r, take = true)) // no damage: no mark
        assertEquals(listOf(45.0), lineMarks(data, listOf(r), take = false).map { it.percent })
        assertTrue(lineMarks(data, listOf(r), take = true).isEmpty())
    }

    @Test fun rowsOfOtherSetsGiveTheVerdictAndTheLine() {
        val run = DefaultMassCalc
        val threats = threatSets(garchomp, data, 1)
        val mine = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        val perMove = mapOf("earthquake" to run.run(data, mine, threats, MassOptions(true)))
        val done = doneRows(data, perMove, null, emptyMap(), listOf("earthquake"), setOf("earthquake")) as VsMetaRows.Done
        assertEquals(matchupVerdict(done.rows.single()), done.verdict(done.rows.single()))
        assertTrue(doneRows(data, mapOf("earthquake" to emptyList()), null, emptyMap(), listOf("earthquake"), setOf("earthquake")) is VsMetaRows.Note)
    }

    @Test fun theSetIsOneLine() {
        val slot = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(0, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        assertEquals("Jolly · Choice Scarf · Rough Skin", vsMetaSetWords(data, slot))
        assertEquals("Jolly", vsMetaSetWords(data, slot.copy(item = null, ability = null)))
    }

    private val data = RealData.data
    private val garchomp = MetaFixtures.format(mon("garchomp", 1, 0.4, moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.8))))
    private val live = BestUsage(garchomp, "Pokémon Champions Battle Data", updated = "2026-12-22", url = "https://example.invalid")
    private val smogon = BestUsage(garchomp, "Smogon")

    @Test fun aPlainBuildKeepsItsOwnLine() {
        val plain = prepSetFromSpecies(data, "incineroar", live)!!
        assertTrue(setLineNeeded(plain, live, live))
        assertTrue(setLineNeeded(plain, smogon, smogon))
    }

    @Test fun aSetWithTheUsersOwnMovesNeedsNoLine() {
        val calc = prepSetFromCalc(data, defaultInputs(data)) // the calc's own move, no usage format
        assertFalse(calc.fromUsage)
        assertFalse(setLineNeeded(calc, live, live))
        assertFalse(setLineNeeded(calc.copy(team = Team("a", "Rain"), index = 0), live, live))
    }

    @Test fun aUsageSetNeedsALineOnlyWhenItsSourceDiffers() {
        val set = prepSetFromSpecies(data, "garchomp", smogon)!!
        assertTrue(set.fromUsage)
        assertTrue("Smogon set under live threats", setLineNeeded(set, smogon, live))
        assertTrue("live set under Smogon threats", setLineNeeded(set, live, smogon))
        assertFalse(setLineNeeded(set, live, live))
        assertFalse(setLineNeeded(set, smogon, smogon))
        assertFalse("no usage behind the set: nothing to say", setLineNeeded(set, null, live))
    }
}
