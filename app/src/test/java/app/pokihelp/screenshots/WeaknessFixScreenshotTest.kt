package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.DefenseTab
import app.pokihelp.feature.teams.page.FixBody
import app.pokihelp.feature.teams.page.FixHost
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.Looking
import app.pokihelp.feature.teams.page.Mend
import app.pokihelp.feature.teams.page.MendRows
import app.pokihelp.feature.teams.page.Mends
import app.pokihelp.feature.teams.page.WeaknessHost
import app.pokihelp.feature.teams.page.WhatStopsIt
import app.pokihelp.feature.teams.page.defenseAdvice
import app.pokihelp.feature.teams.page.defensePart
import org.junit.Test

/** Defense with "How to fix" under the tiles, and an opened type with what stops it and the best swaps (owner 2027-01-01). */
class WeaknessFixScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = RealData.data
    private val part = defensePart(AnalysisInput(data, emptySet(), listOf("golisopod", "tyranitar", "farigiraf", "staraptor", "heatran", "primarina").map { TeamSlot(it) }, true, null, Foes.Top(emptyList())))
    private val host = WeaknessHost(null, data.species.filter { !it.isMega }, data, null, { _, _, _ -> }) {}

    @Test fun howToFix() = snap("defense_how_to_fix") {
        Column(Modifier.padding(16.dp)) { DefenseTab(part, false, defenseAdvice(part, data.typeChart), host = host) {} }
    }

    /** What Threats, Offense and Speed show for a problem: a set change first, then the swaps, then the builder. */
    @Test fun openedProblem() = snap("fix_problem_open") {
        Column(Modifier.padding(16.dp)) {
            val set = Mend(GapFix(FixKind.MOVE, "", "", 1.2, Change(4, ChangeKind.SET, "Heatran", "Flash Cannon", "Flamethrower", "") { it }, null, Grade.A), true, emptyList(), emptyList(),
                listOf("New answer to Kingambit"), listOf("No super effective move vs Fairy"), solved = "Heatran beats Archaludon: Flamethrower, KO in 2")
            val swap = Mend(GapFix(FixKind.SWAP, "", "", 2.1, Change(3, ChangeKind.SWAP, "Staraptor", "Staraptor", "Garchomp", "") { it }, TeamSlot("garchomp"), Grade.A), true, listOf("Electric"), emptyList(),
                listOf("Does better against Sun"), emptyList(), solved = "Garchomp beats Archaludon: Earthquake, KO in 1")
            FixBody(Looking.Found(Mends(listOf(swap), listOf(set), 3, null)), FixHost(true, data, { i -> part.types.first().hits.firstOrNull { it.slot == i }?.form }, { _, _ -> null }, {}) {})
        }
    }

    @Test fun openedType() = snap("defense_type_open") {
        Column(Modifier.padding(16.dp)) {
            val tile = part.types.single { it.type == "Electric" }
            fun swap(id: String, name: String, gain: Double, also: List<String>, gains: List<String>, costs: List<String>) =
                Mend(GapFix(FixKind.SWAP, "Staraptor → $name", "", gain, Change(3, ChangeKind.SWAP, "Staraptor", "Staraptor", name, "") { it }, TeamSlot(id), Grade.A), true, also, emptyList(), gains, costs)
            WhatStopsIt(tile, part.open.map { it.type }, host, 3)
            MendRows(tile, Looking.Found(Mends(listOf(
                swap("rillaboom", "Rillaboom", 2.4, listOf("Water"), listOf("Adds Fake Out"), emptyList()),
                swap("garchomp", "Garchomp", 0.6, emptyList(), listOf("New answer to Archaludon"), listOf("No answer to Mega Froslass")),
            ), emptyList(), 3, null)), host)
        }
    }
}
