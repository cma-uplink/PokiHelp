package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.builder.BattleTip
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomeTeam
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.feature.teams.CounterActions
import app.pokihelp.feature.teams.CounterContent
import app.pokihelp.feature.teams.CounterUiState
import app.pokihelp.feature.teams.RankedThreat
import app.pokihelp.feature.teams.teamListItems
import app.pokihelp.feature.typechart.ChartView
import app.pokihelp.feature.typechart.TypeChartContent
import org.junit.Test

/** The first look of pages where nothing is picked yet, and the tip under the builder's progress. */
class NextStepScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = RealData.data
    private val popular = listOf("incineroar", "garchomp", "whimsicott", "kingambit", "sneasler", "milotic").map(data.speciesById::getValue)

    @Test fun homeEmptyTeam() = snap("home_empty_team") {
        val t = Team("e", "Rain", List(6) { TeamSlot() })
        HomeContent(previewDetailData, HomeUiState(), ScreenFixtures.homePage.copy(teams = HomeTeams.Loaded(listOf(HomeTeam(teamListItems(listOf(t), previewDetailData).single(), t.slots)))), {}, onOpenUpdate = {})
    }

    @Test fun typeChartStart() = snap("type_chart_start") { TypeChartContent(data.typeChart, ChartView.DEFENDING, emptyList(), -1, -1, {}, {}, {}, { _, _ -> }, {}, quick = popular) }

    @Test fun countersStart() = snap("counters_start") {
        val s = CounterUiState(
            null, null, null, null, 0, edited = false, fromUsage = false, setNote = "", sourceLabel = null, sourceText = null, sourceUrl = null, items = emptyList(), abilityShares = emptyMap(),
            teams = emptyList(), team = null, rows = emptyList(), rowsB = emptyList(), compare = false, itemB = null, doubles = true, roster = popular, quickCount = 0,
            ranked = popular.mapIndexed { i, sp -> RankedThreat(sp, i + 1, null) },
        )
        CounterContent(data, s, object : CounterActions {})
    }

    @Test fun battleTip() = snap("battle_tip") { Column { BattleTip(listOf("garchomp")) } }
}
