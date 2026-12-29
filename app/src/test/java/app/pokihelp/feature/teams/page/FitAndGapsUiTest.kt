package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.CoverNeed
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamGap
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fit team's button in the slot editor and Check gaps' sheet on the Summary (owner 2026-12-25): when they show, their words, their wiring. */
class FitAndGapsUiTest {
    private fun source(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readText()

    @Test fun fitTeamShowsOnlyWithATeammate() {
        assertFalse(fitTeamShown(listOf(TeamSlot("garchomp"), TeamSlot()), 0))
        assertTrue(fitTeamShown(listOf(TeamSlot("garchomp"), TeamSlot("incineroar")), 0))
        assertFalse(fitTeamShown(listOf(TeamSlot(), TeamSlot("incineroar")), 0))
    }

    @Test fun fitTeamIsGoldAndAnUntouchedSetStartsWithAutofill() {
        val sheet = source("PokemonSheet.kt")
        assertEquals("Fill this Pokémon for your team", FIT_SPOKEN)
        assertTrue(sheet.contains("val gold = if (fill != null && (untouched(slot) || fitting == null)) fill else fitting"))
        assertTrue(sheet.contains("actions.onApplySlot(index, p.result.slot)")) // one Undo step, from the preview's Apply changes
        assertFalse(sheet.contains("IntrinsicSize.Min"))
        assertTrue(untouched(TeamSlot("garchomp", ability = "roughskin")))
        assertFalse(untouched(TeamSlot("garchomp", item = "lifeorb")))
        assertFalse(untouched(TeamSlot("garchomp", moves = listOf(null, "earthquake", null, null))))
    }

    @Test fun checkGapsShowsFromThreeMembers() {
        assertFalse(checkGapsShown(List(2) { TeamSlot("garchomp") } + List(4) { TeamSlot() }))
        assertTrue(checkGapsShown(List(3) { TeamSlot("garchomp") } + List(3) { TeamSlot() }))
        assertTrue(checkGapsShown(List(5) { TeamSlot("garchomp") } + TeamSlot()))
        assertTrue(checkGapsShown(List(6) { TeamSlot("garchomp") }))
        // Fit whole team needs a teammate to fit to.
        assertFalse(fitAllShown(listOf(TeamSlot("garchomp")) + List(5) { TeamSlot() }))
        assertTrue(fitAllShown(List(2) { TeamSlot("garchomp") } + List(4) { TeamSlot() }))
        assertEquals("Fitting 3 of 6…", fitAllProgress(3, 6))
    }

    /** B1: the row names the problem, the badge says how bad it is; a foe nobody answers is the only problem (▲), the rest are ! */
    @Test fun aGapReadsAsAProblemAndABadge() {
        fun words(key: String, title: String, points: String? = null) = gapWords(TeamGap(key, title, 3.0, emptyList(), points = points))
        assertEquals(GapWords("No answer to Incineroar", "No answer", StatusTone.BAD), words("threat:incineroar", "No answer to Incineroar"))
        assertEquals(GapWords("One answer to Raichu", "1 answer", StatusTone.WARN), words("threat:raichu", "One answer to Raichu"))
        assertEquals(GapWords("Open to Dragon", "4 weak", StatusTone.WARN), words("weak:Dragon", "Weak to Dragon: 4 of 6"))
        assertEquals(GapWords("No Fake Out", "Missing", StatusTone.WARN), words("fakeout", "No Fake Out"))
        assertEquals("1 of 4", words("switch", "No safe switch-in", "1 of 4").badge)
        val open = TeamGap("switch", "No safe switch-in into Kingambit's Kowtow Cleave", 3.0, emptyList(), points = "1 of 4", open = 3)
        assertEquals("3 switch-ins open", gapWords(open).title)
        assertEquals("1 switch-in open", gapWords(open.copy(open = 1)).title)
        // Not read as expected: the title stays whole.
        assertEquals(GapWords("Weak to Shadow", "Weak", StatusTone.WARN), words("weak:Shadow", "Weak to Shadow"))
    }

    /** One line per fix: a Pokémon for a Pokémon, a move or an item over the old one. */
    @Test fun aFixReadsInOneLine() {
        assertEquals("Farigiraf for Rillaboom", gapFixWords(Change(2, ChangeKind.SWAP, "Slot 3", "Rillaboom", "Farigiraf", "") { it }))
        assertEquals("Flash Cannon over Protect", gapFixWords(Change(1, ChangeKind.SET, "Archaludon", "Protect", "Flash Cannon", "") { it }))
    }

    /** One judge: a fix that costs team score is never offered, and the row says why there is none. */
    @Test fun aFixThatCostsScoreIsNotOffered() {
        fun fix(line: String, gain: Double) = GapFix(FixKind.MOVE, line, "", gain, Change(0, ChangeKind.SET, "A", "x", line, "") { it })
        val gap = TeamGap("fakeout", "No Fake Out", 3.0, listOf(fix("a", -1.0), fix("b", 0.0)))
        assertEquals(GAPS_FIX_COSTS, gapLine(gap, running = false))
        val mixed = TeamGap("redirect", "No redirection", 3.0, listOf(fix("a", -1.0), fix("b", 2.0)))
        assertEquals(listOf("b"), shownGaps(GapReport(70.0, listOf(gap, mixed))).first { it.key == "redirect" }.fixes.map { it.line })
    }

    @Test fun spokenTextStaysPlainWords() {
        val sheet = source("GapsSheet.kt")
        assertTrue(sheet.contains("clearAndSetSemantics { contentDescription = coverSpoken(cover) }"))
        val cover = listOf(CoverNeed("weak:Dragon", "Dragon", type = "Dragon"), CoverNeed("fakeout", "Fake Out"), CoverNeed("threat:incineroar", "Incineroar"))
        assertEquals("Your next Pokémon should cover: Dragon, Fake Out, Incineroar", coverSpoken(cover))
        // Sprites are runtime-loaded, decorative: the line names the Pokémon.
        assertTrue(sheet.contains("SpriteSlot(form.spriteId, form.types.first(), size, Modifier.alpha(if (greyed) 0.45f else 1f), shiny = slot.shiny, contentDescription = null)"))
    }

    @Test fun theSheetReadsItsState() {
        val gap = TeamGap("weak:Fairy", "Weak to Fairy: 4 of 6", 3.0, emptyList())
        assertEquals(GapsView.WORKING, gapsView(null, false))
        assertEquals(GapsView.FAILED, gapsView(null, true))
        assertEquals(GapsView.EMPTY, gapsView(GapReport(80.0, emptyList()), false))
        assertEquals(GapsView.GAPS, gapsView(GapReport(70.0, listOf(gap)), false))
        // A Speed tie inside the team is a row of its own, after the gaps, also when there is no gap.
        val tie = gap.copy(key = "order:0:1", title = "Farigiraf and Terrakion tie at 73")
        assertEquals(GapsView.GAPS, gapsView(GapReport(80.0, emptyList(), orders = listOf(tie)), false))
        assertEquals(listOf(gap.key, tie.key), shownGaps(GapReport(70.0, listOf(gap), orders = listOf(tie))).map { it.key })
        assertEquals("No big gaps.", GAPS_EMPTY_TITLE)
        assertEquals("Check gaps", GAPS_TITLE)
    }

    @Test fun applyIsSpokenWithItsGain() {
        val fix = GapFix(FixKind.MOVE, "Garchomp: Dragon Claw → Iron Head", "hits Fairy super effectively", 3.2,
            Change(1, ChangeKind.SET, "Garchomp", "Dragon Claw", "Iron Head", "hits Fairy super effectively") { it })
        assertTrue(applySpoken(fix), applySpoken(fix).startsWith("Apply: Garchomp: Dragon Claw → Iron Head, +3.2"))
        assertEquals("0.0", fixGain(0.0))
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
        assertEquals(GAPS_OUT_OF_TIME, gapLine(gap(GapStage.OWN), running = false))
        assertEquals(GAPS_LOOKING_FIXES, gapLine(gap(GapStage.SWAPS), running = true))
        assertEquals(GAPS_OUT_OF_TIME, gapLine(gap(GapStage.SWAPS), running = false))
        assertEquals(null, gapLine(gap(GapStage.SWAPS, List(3) { fix }), running = false))
        assertEquals(null, gapLine(gap(GapStage.DONE, listOf(fix)), running = false))
        assertEquals(GAPS_NO_FIX, gapLine(gap(GapStage.DONE), running = false))
        assertEquals(GAPS_NO_FIX, gapLine(gap(GapStage.DONE, why = "None of your six learns Fake Out."), running = false)) // the why shows in the open row
        // "Check again" only once the search stopped with a gap not done.
        val out = GapReport(70.0, listOf(gap(GapStage.SWAPS)), timedOut = true)
        assertTrue(checkAgainShown(out, running = false))
        assertFalse(checkAgainShown(out, running = true))
        assertFalse(checkAgainShown(GapReport(70.0, listOf(gap(GapStage.DONE))), running = false))
        assertEquals("Not every fix was checked.", GAPS_OUT_OF_TIME)
    }

    @Test fun theSummaryOpensTheSheetAndAppliesAsOneEdit() {
        val summary = source("SummaryTab.kt")
        assertTrue(summary.contains("GapsSheet("))
        assertTrue(summary.contains("rememberGapsRunner()"))
        assertTrue(summary.contains("runner.update(request, now = gaps)"))
        // Its change goes through the page's one way to apply, which offers Undo.
        assertTrue(summary.contains("onSlots(\"Applied: ${'$'}{fix.line}\", slots, applyChanges(slots, listOf(fix.change)))".replace("${'$'}", "$")))
        val gaps = source("GapsSheet.kt")
        assertTrue(gaps.contains("EngineNothing("))
        assertTrue(gaps.contains("HelpButton("))
        assertFalse(gaps.contains("win %"))
        assertFalse(gaps.contains("IntrinsicSize.Min"))
        assertTrue(source("GapsRunner.kt").contains("GapCheck.of("))
        assertTrue(source("GapsRunner.kt").contains("withContext(dispatcher)"))
    }
}
