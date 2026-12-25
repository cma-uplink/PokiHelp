package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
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
        assertEquals("No change scored higher. Your team is already tuned for these checks.", IMPROVE_EMPTY)
        assertEquals("Tries swaps, sets and items and keeps what raises the team score. A guide, not a rule.", IMPROVE_HELP_LINE)
    }

    /** Review focus 4: Apply is one edit of the whole team (one undo step), and the sheet has one gold action. */
    @Test fun applyIsOneEditAndTheOnlyGoldAction() {
        val page = File("src/main/java/app/pokihelp/feature/teams/page/TeamPage.kt").readText()
        assertTrue(page.contains("ImproveSheet(brain, data, state.team.slots, state.team.name, { slots -> actions.onReplaceTeam(state.team.copy(slots = slots)); close() }, close)"))
        val sheet = File("src/main/java/app/pokihelp/feature/teams/page/ImproveSheet.kt").readLines().filterNot { it.trimStart().startsWith("import") || it.trimStart().startsWith("*") }
        assertEquals(1, sheet.count { "PixelButton(" in it })
        assertTrue(sheet.none { "PixelButtonStyle.Primary" in it })
    }
}
