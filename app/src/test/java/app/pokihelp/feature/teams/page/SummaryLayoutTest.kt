package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryLayoutTest {
    private val src = File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText()

    private val blocks = File("src/main/java/app/pokihelp/feature/teams/page/SummaryBlocks.kt").readText()

    /** Audit 18: a check row is its name and sentence, the badge and the chevron; no decorative icon in front. */
    @Test fun checkRowsHaveNoIconInFront() {
        val row = blocks.substringAfter("internal fun StatusRow(").substringBefore("\n}")
        assertFalse(row, "AppIcon(" in row)
        assertTrue(row, "StatusBadge(" in row && "chevronRight" in row)
    }

    @Test fun summaryNamesWhatItCheckedAgainst() {
        assertEquals("Top 20", foesShort(Foes.Top(List(20) { "garchomp" })))
        assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
    }

    /** T3: the blocks in the design's order, the source as the one line at the very end. */
    @Test fun theSummaryKeepsEveryBlockInTheDesignOrder() {
        val body = src.substringAfter("internal fun SummaryTab(").substringBefore("\n}")
        val at = listOf("GradeRow(", "add(Block(0) { learn() })", "add(Block(0, buttons))", "statusRows(lines)", "MetaShiftBlock(", "ChecksBlock(", "GamePlanBlock(", "SwitchInsBlock(", "JobsBlock(", "HowItWinsRow(", "TodoBlock(", "megaInfo(", "summarySources(").map { body.indexOf(it) }
        assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
    }

    /** No cards and no "Against" line: rows on the page with dividers between the blocks. */
    @Test fun theBlocksSitOnThePage() {
        listOf(src, blocks, File("src/main/java/app/pokihelp/feature/teams/page/GamePlanSection.kt").readText()).forEach { s ->
            assertFalse("\"Against " in s)
            assertFalse("FoesSource(" in s)
            assertFalse("PixelCard(" in s || "PixelCard {" in s)
            listOf("win %", "win rate", "Win rate").forEach { assertFalse(it, it in s) }
        }
        val sheet = blocks.substringAfter("internal fun HowItWinsSheet(").substringBefore("\n}")
        assertTrue(sheet, "HelpButton(PILOT_HELP" in sheet && "PILOT_GUIDE" in sheet && "pilot.reasons" in sheet)
    }

    private val live = Foes.Top(listOf("garchomp"), BATTLE_DATA_NAME, updated = "2026-12-22")
    private fun brain(updated: String?) = BrainThreats(emptyList(), "Battle Data top 12", "line", isSample = false, liveUpdated = updated)

    /** Audit 3: the credit is said once, and stays whenever the tab shows live data. */
    @Test fun theFooterGivesTheLiveCreditOnce() {
        val credit = "$BATTLE_DATA_CREDIT · updated 22 Dec 2026"
        assertEquals(listOf(SourceParts(BATTLE_DATA_NAME, credit, BATTLE_DATA_SITE)), summarySources(live, brain("2026-12-22")))
        assertEquals(listOf(SourceParts(BATTLE_DATA_NAME, credit, BATTLE_DATA_SITE)), summarySources(live, null))
        // Checked against one team: the grade's live data still carries the credit.
        assertEquals(listOf(SourceParts(BATTLE_DATA_NAME, credit, BATTLE_DATA_SITE)), summarySources(Foes.Team("Rain", emptyList()), brain("2026-12-22")))
        // The checks still on their way: the grade's credit stands in.
        assertEquals(listOf(SourceParts(BATTLE_DATA_NAME, credit, BATTLE_DATA_SITE)), summarySources(null, brain("2026-12-22")))
        assertTrue(summarySources(Foes.Team("Rain", emptyList()), brain(null)).isEmpty())
        assertTrue(summarySources(null, null).isEmpty())
    }

    @Test fun theFooterNamesSmogonAndTheLiveGradeApart() {
        val smogon = Foes.Top(listOf("garchomp"), "Smogon")
        assertEquals(listOf("Smogon"), summarySources(smogon, brain(null)).map { it.label })
        assertEquals(listOf("Smogon", BATTLE_DATA_NAME), summarySources(smogon, brain("2026-12-22")).map { it.label })
    }
}
