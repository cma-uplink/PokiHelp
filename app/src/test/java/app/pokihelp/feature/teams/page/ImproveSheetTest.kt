package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.builtAroundName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    /** Owner 2026-12-26: at the top the headline says so with the score, never "already tuned"; a ticked option shows its score. */
    @Test fun theHeadlineAtThePlateau() {
        val option = Change(2, ChangeKind.SWAP, "Slot 3", "Sinistcha", "Hatterene", "Fixes: Fire weakness", -0.3) { it }
        val top = Improvement(92.1, 92.1, emptyList(), options = listOf(option))
        assertEquals("Team score 92: no change raises it", improveTitle(top, 92.1, anyChosen = false))
        assertEquals("Team score 92.1 → 91.8", improveTitle(top, 91.8, anyChosen = true))
        val found = Improvement(68.1, 92.0, listOf(option.copy(gain = 5.0)))
        assertEquals("Team score 68 → 92", improveTitle(found, 92.0, anyChosen = false))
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
        assertTrue(page.contains("ImproveSheet(brain, data, state.team.slots, state.team.name, { slots -> actions.onReplaceTeam(state.team.copy(slots = slots)); close() }, close)"))
        val sheet = File("src/main/java/app/pokihelp/feature/teams/page/ImproveSheet.kt").readLines().filterNot { it.trimStart().startsWith("import") || it.trimStart().startsWith("*") }
        // "Keep looking" is the only other button, and it is never gold.
        assertEquals(2, sheet.count { "PixelButton(" in it })
        assertEquals(1, sheet.count { "PixelButton(" in it && "PixelButtonStyle.Secondary" in it })
        assertTrue(sheet.none { "PixelButtonStyle.Primary" in it })
    }
}
