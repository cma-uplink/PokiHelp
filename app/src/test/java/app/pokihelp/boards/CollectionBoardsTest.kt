package app.pokihelp.boards

import app.pokihelp.feature.collection.missingMostUsed
import app.pokihelp.feature.collection.collectionProgress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.collection.BuildActions
import app.pokihelp.feature.collection.BuildEditor
import app.pokihelp.feature.collection.BuildPickSheet
import app.pokihelp.feature.collection.BulkAddContent
import app.pokihelp.feature.collection.CollectionActions
import app.pokihelp.feature.collection.CollectionContent
import app.pokihelp.feature.collection.OwnedBuildState
import app.pokihelp.feature.collection.Removal
import app.pokihelp.feature.collection.RemoveDialog
import app.pokihelp.feature.teams.rankedThreats
import app.pokihelp.feature.teams.teamRoster
import java.io.File
import org.junit.Test

/** My Pokémon with real data: a small collection with builds. */
class CollectionBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val best by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true) }
    private val scarf = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum"))
    private val sash = scarf.copy(item = "focussash", moves = listOf("earthquake", "dragonclaw", "rockslide", "protect"))
    private val builds = listOf(OwnedBuild("a", "Scarf", scarf), OwnedBuild("b", "Sash lead", sash))
    private fun one(id: String, n: Int) = OwnedEntry(id, List(n) { OwnedBuild("$id$it", "", TeamSlot(id)) })
    private val entries = listOf(
        one("archaludon", 1), one("basculegion", 0), one("charizard", 2), one("farigiraf", 0), OwnedEntry("garchomp", builds), one("incineroar", 1),
        one("kingambit", 0), one("pelipper", 1), one("rillaboom", 1), one("sneasler", 0), one("venusaur", 1),
    )
    private val roster by lazy { teamRoster(data) }
    private val none = object : CollectionActions {}

    @Composable
    private fun Page(owned: List<OwnedEntry> = entries, tab: Int = 0, open: String? = null) = CollectionContent(
        data, owned, collectionProgress(data, owned, emptyList(), roster), missingMostUsed(rankedThreats(best, roster), owned.map { it.speciesId }.toSet()), emptyList(), none, tab, open,
    )
    private fun page(owned: List<OwnedEntry> = entries, tab: Int = 0, open: String? = null) = show { DexSubPage("My Pokémon") { Page(owned, tab, open) } }

    @Test @Board("P10-my-pokemon") fun list() { page(); save() }
    @Test @Board("P10-my-pokemon-tablet") fun tablet() = board { DexSubPage("My Pokémon", rail = true) { Page(open = "garchomp") } }
    @Test @Board("P10a-my-pokemon-empty") fun empty() = board { DexSubPage("My Pokémon", tabs = false) { Page(emptyList()) } }
    @Test @Board("P10b-my-pokemon-progress") fun progress() { page(roster.filterIndexed { i, s -> i % 5 < 2 && s.id != "whimsicott" }.map { OwnedEntry(it.id) }, 1); save() }
    @Test @Board("P10c-my-pokemon-entry") fun entry() { page(open = "garchomp"); save() }
    @Test @Board("P10d-my-pokemon-remove") fun remove() = board { DexSubPage("My Pokémon", tabs = false) { Page() }; RemoveDialog("Garchomp", 2, {}) {} }

    @Composable
    private fun Many(leaving: Boolean = false) = DexSubPage("Add Pokémon", tabs = false) {
        BulkAddContent(roster, setOf("venusaur", "blastoise", "beedrill", "arbok", "pikachu", "clefable"), 14, Removal(0, 0), false, {}, {}, {}, {}, leaving)
    }
    @Test @Board("P11-add-many") fun addMany() = board { Many() }
    @Test @Board("P11a-add-many-leave") fun leave() = board { Many(true) }

    @Composable
    private fun Editor() = DexSubPage(bar = false, tabs = false) { BuildEditor(data, OwnedBuildState.Ready(builds[0], 0), false, object : BuildActions {}, {}) {} }
    @Test @Board("P12-my-build-editor") fun build() = board { Editor() }
    @Test @Board("P12a-use-my-build") fun useBuild() = board { Editor(); BuildPickSheet(data, builds, {}) {} }
}
