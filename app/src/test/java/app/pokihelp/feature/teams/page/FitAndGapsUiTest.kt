package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamGap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Fit team's button in the slot editor and Check gaps' sheet on the Summary (owner 2026-12-25): when they show, their words, their wiring. */
class FitAndGapsUiTest {
    private fun source(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readText()

    @Test fun fitTeamShowsOnlyWithATeammate() {
        assertFalse(fitTeamShown(listOf(TeamSlot("garchomp"), TeamSlot()), 0))
        assertTrue(fitTeamShown(listOf(TeamSlot("garchomp"), TeamSlot("incineroar")), 0))
        assertFalse(fitTeamShown(listOf(TeamSlot(), TeamSlot("incineroar")), 0))
    }

    @Test fun fitTeamIsGoldBesideASecondaryAutofill() {
        val sheet = source("PokemonSheet.kt")
        assertEquals("Fill this Pokémon for your team", FIT_SPOKEN)
        assertTrue(sheet.contains("style = if (fit) PixelButtonStyle.Secondary else PixelButtonStyle.Primary"))
        assertTrue(sheet.contains("spokenText = FIT_SPOKEN"))
        assertTrue(sheet.contains("actions.onApplySlot(index, result.slot)")) // one Undo step
        assertFalse(sheet.contains("IntrinsicSize.Min"))
    }

    @Test fun checkGapsShowsForAFullTeam() {
        assertFalse(checkGapsShown(List(5) { TeamSlot("garchomp") } + TeamSlot()))
        assertTrue(checkGapsShown(List(6) { TeamSlot("garchomp") }))
    }

    @Test fun theSheetReadsItsState() {
        val gap = TeamGap("weak:Fairy", "Weak to Fairy: 4 of 6", 3.0, emptyList())
        assertEquals(GapsView.WORKING, gapsView(null, false))
        assertEquals(GapsView.FAILED, gapsView(null, true))
        assertEquals(GapsView.EMPTY, gapsView(GapReport(80.0, emptyList()), false))
        assertEquals(GapsView.GAPS, gapsView(GapReport(70.0, listOf(gap)), false))
        assertEquals("No big gaps.", GAPS_EMPTY_TITLE)
        assertEquals("Your team covers the top threats.", GAPS_EMPTY_BODY)
        assertEquals("Gaps and fixes", GAPS_TITLE)
    }

    @Test fun applyIsSpokenWithItsGain() {
        val fix = GapFix(FixKind.MOVE, "Garchomp: Dragon Claw → Iron Head", "hits Fairy super effectively", 3.2,
            Change(1, ChangeKind.SET, "Garchomp", "Dragon Claw", "Iron Head", "hits Fairy super effectively") { it })
        assertTrue(applySpoken(fix), applySpoken(fix).startsWith("Apply: Garchomp: Dragon Claw → Iron Head, +3.2"))
        assertEquals("±0.0", fixGain(0.0))
        assertEquals("+3.2", fixGain(3.2))
        // One decimal always: "+10" would read differently beside "+13.2".
        assertEquals("+10.0", fixGain(10.0))
        assertEquals("+9.3", fixGain(9.25001))
    }

    @Test fun aGapStillSearchedNeverSaysNoFix() {
        val fix = GapFix(FixKind.MOVE, "Garchomp: Earthquake → Bulldoze", "adds Bulldoze", 3.0,
            Change(0, ChangeKind.SET, "Garchomp", "Earthquake", "Bulldoze", "adds Bulldoze") { it })
        fun gap(stage: GapStage, fixes: List<GapFix> = emptyList(), why: String? = null) = TeamGap("fakeout", "No Fake Out", 4.0, fixes, stage, why)
        assertEquals(GAPS_LOOKING_FIXES, gapLine(gap(GapStage.OWN), running = true))
        assertEquals(GAPS_OUT_OF_TIME_FIXES, gapLine(gap(GapStage.OWN), running = false))
        assertEquals(GAPS_LOOKING_SWAPS, gapLine(gap(GapStage.SWAPS), running = true))
        assertEquals(GAPS_LOOKING_SWAPS, gapLine(gap(GapStage.SWAPS, listOf(fix)), running = true))
        assertEquals(GAPS_OUT_OF_TIME, gapLine(gap(GapStage.SWAPS), running = false))
        assertEquals(null, gapLine(gap(GapStage.SWAPS, List(3) { fix }), running = false))
        assertEquals(null, gapLine(gap(GapStage.DONE, listOf(fix)), running = false))
        assertEquals(GAPS_NO_FIX, gapLine(gap(GapStage.DONE), running = false))
        assertEquals("None of your six learns Fake Out.", gapLine(gap(GapStage.DONE, why = "None of your six learns Fake Out."), running = false))
        // "Check again" only once the search stopped with a gap not done.
        val out = GapReport(70.0, listOf(gap(GapStage.SWAPS)), timedOut = true)
        assertTrue(checkAgainShown(out, running = false))
        assertFalse(checkAgainShown(out, running = true))
        assertFalse(checkAgainShown(GapReport(70.0, listOf(gap(GapStage.DONE))), running = false))
        assertEquals("Ran out of time looking for swaps.", GAPS_OUT_OF_TIME)
        assertEquals("Looking for swaps…", GAPS_LOOKING_SWAPS)
    }

    @Test fun theSummaryOpensTheSheetAndAppliesAsOneEdit() {
        val summary = source("SummaryTab.kt")
        assertTrue(summary.contains("GapsSheet("))
        assertTrue(summary.contains("actions.onReplaceTeam(state.team.copy(slots = slots))"))
        assertTrue(summary.contains("style = PixelButtonStyle.Secondary"))
        val gaps = source("GapsSheet.kt")
        assertTrue(gaps.contains("EmptyState("))
        assertTrue(gaps.contains("HelpButton("))
        assertFalse(gaps.contains("win %"))
        // One gold action at most: "Check again"; Apply stays secondary (ActionRow).
        assertEquals(1, Regex("PixelButtonStyle\\.Primary").findAll(gaps).count())
        assertFalse(gaps.contains("IntrinsicSize.Min"))
        assertTrue(gaps.contains("GapCheck.of("))
    }
}
