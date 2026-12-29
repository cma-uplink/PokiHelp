package app.pokihelp.boards

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollToNode
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.page.PickerSources
import app.pokihelp.feature.teams.page.PickerStart
import app.pokihelp.feature.teams.page.PokemonPicker
import app.pokihelp.feature.teams.page.TeamTab
import org.junit.Test

/** T12 to T12g: "Choose Pokémon" over the team page, with the scores of the real team brain on the bundled usage. */
class PokemonPickerBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val five = SlotFixtures.five
    private val owned = setOf("incineroar", "farigiraf", "kingambit", "indeedeef", "garchomp", "pelipper", "rillaboom")

    private fun picker(brain: TeamBrain? = f.brain, start: PickerStart = PickerStart()) = show {
        TeamPageBoard(slots = five, analysis = f.analysis(five, TeamTab.SUMMARY))
        PokemonPicker(f.data.species, owned, f.data, five, 5, brain, PickerSources(true, f.usage), {}, {}, {}, {}, start)
    }
    /** Waits until the scores are in. */
    private fun scored() = compose.waitUntil(300_000) { compose.onAllNodes(hasContentDescription("points", substring = true) or hasContentDescription("Why", substring = true)).fetchSemanticsNodes().isNotEmpty() }

    @Test @Board("T12-choose-pokemon-slot") fun choosePokemon() { picker(); scored(); save() }
    @Test @Board("T12-choose-pokemon-slot-font-1.3") fun largeText() { picker(); scored(); save() }
    @Test @Board("T12a-choose-pokemon-why") fun why() { picker(start = PickerStart(why = "incineroar")); compose.waitUntil(300_000) { compose.onAllNodesWithText("Add Incineroar").fetchSemanticsNodes().isNotEmpty() }; save() }
    @Test @Board("T12b-choose-pokemon-filters") fun filters() { picker(start = PickerStart(filters = true, types = listOf("Fairy"))); save() }
    @Test @Board("T12c-choose-pokemon-order") fun order() { picker(start = PickerStart(order = true)); save() }
    @Test @Board("T12d-choose-pokemon-taken") fun taken() { picker(start = PickerStart(typed = "garch")); save() }
    @Test @Board("T12e-choose-pokemon-working") fun working() { picker(brain = null); save() }
    @Test @Board("T12f-choose-pokemon-few-left") fun fewLeft() {
        val keep = listOf("farigiraf", "sneasler", "kingambit", "whimsicott").map { f.data.speciesById.getValue(it).num }
        val blocks = f.brain.roster.filter { it.num !in keep }.mapTo(HashSet()) { Block(BlockKind.POKEMON, it.id) }
        picker(DefaultTeamBrain(f.brain.context.copy(blocks = blocks))); scored(); save()
    }
    @Test @Board("T12g-choose-pokemon-end") fun end() {
        picker(start = PickerStart(all = true)); scored()
        compose.onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(hasText("Why not this one?"))
        save()
    }
}
