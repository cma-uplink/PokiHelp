package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SummaryLayoutTest {
    private val src = File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText()

    /** Audit 18: a check row is its name and sentence, the badge and the chevron; the decorative icon in front is gone. */
    @Test fun checkRowsHaveNoIconInFront() {
        val row = src.substringAfter("private fun HeadlineRow(").substringBefore("\n}")
        assertFalse(row, "AppIcon(" in row)
        assertTrue(row, "StatusBadge(" in row && "chevronRight" in row)
    }

    @Test fun summaryNamesWhatItCheckedAgainst() {
        assertEquals("Top 20", foesShort(Foes.Top(List(20) { "garchomp" })))
        assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
    }

    /**
     * Q39 and Q40, set builder 3 and audit items 3-4: the grade leads, then the checks with the Mega note under them, What your team
     * brings and Left to do as sections, Score details, and the source as the one footer line at the very end.
     */
    @Test fun theSummaryKeepsEveryBlockInTheDesignOrder() {
        val body = src.substringAfter("internal fun SummaryTab(").substringBefore("\n}")
        val at = listOf("GradeCard(", "headlines(analysis)", "SwitchInsRow(", "megaInfo(", "JobsSection(", "TodoSection(", "ScoreDetailsCard(", "summarySources(").map { body.indexOf(it) }
        assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
    }

    /** Audit 3-4: no "Against" line in the middle, and no cards around the sections; their labels are the shared eyebrow. */
    @Test fun theSectionsSitOnThePage() {
        assertFalse("\"Against " in src)
        assertFalse("FoesSource(" in src)
        assertTrue(src, "SectionLabel(\"What your team brings\")" in src && "SectionLabel(\"Left to do\")" in src)
        listOf("JobsSection(", "TodoSection(").forEach { f ->
            val section = src.substringAfter("private fun $f").substringBefore("\n}")
            assertFalse(f, "PixelCard" in section)
            assertFalse(f, "cardTitle" in section.substringBefore("SpriteSlot")) // the Pokémon's name keeps its own style
        }
        val mega = src.substringAfter("megaInfo(").substringBefore("\n")
        assertFalse(mega, "PixelCard" in mega)
    }

    /** Wisp ideas 6 and 8 (coach: now the Game plan): How it wins sits after What your team brings, on the page; the badge opens its reasons; one "?". */
    @Test fun howItWinsFollowsTheJobsWithItsBadgeAndHelp() {
        val body = src.substringAfter("internal fun SummaryTab(").substringBefore("\n}")
        val at = listOf("JobsSection(", "WinPlansSection(", "TodoSection(").map { body.indexOf(it) }
        assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
        val section = src.substringAfter("private fun WinPlansSection(").substringBefore("\n}")
        assertTrue(section, "SectionLabel(GAME_PLAN)" in section)
        assertFalse(section, "PixelCard" in section)
        assertTrue(section, "PilotBadge(" in section && "HelpButton(PILOT_HELP" in section && "PixelBottomSheet(" in section)
        assertTrue(section, "GamePlanRows(" in section && "PILOT_GUIDE" in section)
        // Every line is one line that shrinks, then ends in an ellipsis.
        assertFalse(section, Regex("""\bText\(""").containsMatchIn(section))
        val badge = src.substringAfter("private fun PilotBadge(").substringBefore("\n}")
        assertTrue(badge, "heightIn(min = 48.dp)" in badge && "StatusBadge(" in badge)
        listOf("win %", "win rate", "Win rate").forEach { assertFalse(it, it in src) }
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
