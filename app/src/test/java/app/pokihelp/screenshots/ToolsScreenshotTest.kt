package app.pokihelp.screenshots

import app.pokihelp.boards.ToolsFixtures
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.pro.ProHubContent
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.teams.CountersPage
import app.pokihelp.feature.teams.weakness.FinderActions
import app.pokihelp.feature.teams.weakness.FinderChoice
import app.pokihelp.feature.teams.weakness.FinderMode
import app.pokihelp.feature.teams.weakness.FinderUi
import app.pokihelp.feature.teams.weakness.MatchFinderContent
import app.pokihelp.feature.teams.weakness.findByMatchup
import org.junit.Test

/** 0.60.0: twelve tools, and one Counters page for "One Pokémon" and "By type". */
class ToolsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun allTools() = snap("all_tools") { ProHubContent(proHubSections(), {}) }

    @Test fun countersByType() = snap("counters_by_type") {
        val data = ToolsFixtures.data
        val c = FinderChoice(FinderMode.RESIST, listOf("Ground", "Fairy"))
        val rows = findByMatchup(data, calcRoster(data), c.selected, c.mode, c.abilities, setOf("garchomp"), c.ownedFirst)
        CountersPage(true, {}) { MatchFinderContent(FinderUi(c, emptyList(), rows), FinderActions({}, {}, {}, {}, {})) {} }
    }
}
