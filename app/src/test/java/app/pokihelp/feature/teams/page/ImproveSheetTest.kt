package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.HeldBack
import app.pokihelp.core.domain.brain.ImproveTry
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.builtAroundName
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Improve team's sheet (Wisp ideas spec 5): its words, the Build around anchor read from the name, and Apply as one edit. */
class ImproveSheetTest {
    private val data = RealData.data
    private val slots = listOf(TeamSlot("incineroar"), TeamSlot("charizard", item = "charizarditey"), TeamSlot())

    @Test fun theHeadlineShowsBeforeAndAfter() {
        assertEquals("Team score 69 → 76", improveHeadline(69.4, 76.2))
        assertEquals("Team score 69.2 → 69.4", improveHeadline(69.2, 69.4))
        assertEquals("Team score 70 → 70", improveHeadline(70.0, 70.0))
    }

    @Test fun aRowReadsWhoFromTo() {
        assertEquals("Slot 4: Regigigas → Incineroar", changeLine(Change(3, ChangeKind.SWAP, "Slot 4", "Regigigas", "Incineroar", "r") { it }))
        assertEquals("Arcanine: Life Orb → Sitrus Berry", changeLine(Change(0, ChangeKind.ITEM, "Arcanine", "Life Orb", "Sitrus Berry", "r") { it }))
    }

    @Test fun theAnchorComesFromTheBuiltAroundName() {
        assertEquals("incineroar", anchorFromName(data, builtAroundName("Incineroar"), slots))
        assertEquals("charizard", anchorFromName(data, builtAroundName(displayName(data, "charizardmegay")), slots))
        assertNull(anchorFromName(data, "My team", slots))
        assertNull(anchorFromName(data, builtAroundName("Garchomp"), slots))
    }

    @Test fun theCopyIsTheSpecs() {
        assertEquals("Improve team", IMPROVE_TITLE)
        assertEquals("Tries partners top players pair with your team, then swaps, sets, moves and items. It keeps your Mega, your plan and every job on the team (speed setter, Fake Out, screens, attackers), and swaps at most two Pokémon. A change shows only when it wins a real matchup against a top threat; each says the duel it wins and what it loses. A guide, not a rule.", IMPROVE_HELP_LINE)
    }

    /** At the top the sheet says so beside the score (B2), and "nothing at all" only when there is nothing to say. */
    @Test fun nothingToChangeStillShowsWhatHoldsItBack() {
        assertEquals("No change raises it", IMPROVE_EMPTY)
        val held = Improvement(92.1, 92.1, emptyList(), heldBack = listOf(HeldBack(Part.THREATS, "Their Rillaboom beats 4 of your 6", 3.9, movable = true)))
        assertFalse(improveEmpty(held))
        assertTrue(nothingToTick(held)) // it says what holds the team back, and has no Apply button
        assertTrue(improveEmpty(Improvement(92.1, 92.1, emptyList())))
    }

    @Test fun reasonsAreGainsAndCosts() {
        val c = Change(5, ChangeKind.SWAP, "Slot 6", "Primarina", "Swampert", "Beats their Sylveon: 2HKO with Wave Crash, you move first\nBeats their Kingambit: 2HKO with High Horsepower\nLoses: their Whimsicott (it 2HKOs Swampert)", 2.7) { it }
        val all = changeReasons(c)
        assertEquals(listOf(true, true, false), all.map { it.good })
        assertEquals("Beats their Sylveon: 2HKO with Wave Crash", shortReason(all[0]).text)
        assertEquals("Loses: their Whimsicott", shortReason(all[2]).text)
    }

    /** The set check's first line is the problem it fixes, never a gain. */
    @Test fun aSetCheckStartsWithTheProblem() {
        val c = Change(1, ChangeKind.SET, "Archaludon", "Set check", "Body Press → Dragon Pulse", "Body Press is rare on Archaludon\nBeats their Garchomp: OHKO with Dragon Pulse\nLoses: Body Press", 0.4) { it }
        assertEquals(listOf(StatusTone.WARN, StatusTone.GOOD, StatusTone.BAD), changeReasons(c).map { it.tone })
    }

    @Test fun theSearchSaysWhatItTries() {
        assertEquals("Trying swaps, sets and items", tryingWords(null))
        assertEquals("Trying Swampert in slot 6", tryingWords(ImproveTry("Swampert", 5, swap = true)))
        assertEquals("Trying sets for Archaludon", tryingWords(ImproveTry("Archaludon", 1, swap = false)))
    }

    /** "Keep looking" never puts a worse answer in the place of a better one, and says whether the new search ended by itself. */
    @Test fun keepLookingKeepsTheBetterAnswer() {
        val best = Improvement(70.0, 80.0, emptyList(), timedOut = true)
        assertEquals(80.0, betterOf(best, Improvement(70.0, 75.0, emptyList())).after, 1e-9)
        assertFalse(betterOf(best, Improvement(70.0, 75.0, emptyList())).timedOut)
        assertEquals(82.0, betterOf(best, Improvement(70.0, 82.0, emptyList())).after, 1e-9)
    }

    /** A set check fix shows here only when it raises the score. */
    @Test fun onlySetFixesThatPayAreOffered() {
        fun fix(gain: Double) = Change(0, ChangeKind.SET, "A", "x", "y$gain", "r", gain) { it }
        assertEquals(listOf(1.2), offeredFixes(Improvement(70.0, 70.0, emptyList(), setFixes = listOf(fix(-0.5), fix(1.2), fix(0.0)))).map { it.gain })
    }

    /** Ticked rows: changes start ticked, options start unticked; both go into Apply. */
    @Test fun applyTakesTickedChangesAndOptions() {
        fun c(slot: Int) = Change(slot, ChangeKind.SWAP, "Slot ${slot + 1}", "A", "B", "r") { it }
        val r = Improvement(70.0, 80.0, listOf(c(0), c(1)), options = listOf(c(2), c(3)))
        assertEquals(listOf(0, 1), chosenChanges(r, emptySet(), emptySet()).map { it.slot })
        assertEquals(listOf(1, 3), chosenChanges(r, setOf(0), setOf(1)).map { it.slot })
    }

    /** Review focus 4: Apply is one edit of the whole team (one undo step), and the sheet has one gold action. */
    @Test fun applyIsOneEditAndTheOnlyGoldAction() {
        val page = File("src/main/java/app/pokihelp/feature/teams/page/TeamPage.kt").readText()
        assertTrue(page.contains("ImproveSheet(brain, data, state.team.slots, state.team.name, { next -> onSlots(improvedLine(state.team.slots, next), state.team.slots, next) }, close)"))
        val sheet = File("src/main/java/app/pokihelp/feature/teams/page/ImproveSheet.kt").readLines().filterNot { it.trimStart().startsWith("import") || it.trimStart().startsWith("*") }
        assertEquals(1, sheet.count { "EngineApply(" in it })
        assertTrue(sheet.none { "PixelButton(" in it })
    }
}
