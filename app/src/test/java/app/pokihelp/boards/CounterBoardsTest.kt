package app.pokihelp.boards

import app.pokihelp.feature.teams.bestCounters
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.teams.COUNTERS_HELP
import app.pokihelp.feature.teams.CounterActions
import app.pokihelp.feature.teams.CounterChoice
import app.pokihelp.feature.teams.CounterContent
import app.pokihelp.feature.teams.buildCounterState
import app.pokihelp.feature.teams.prefillBuild
import java.io.File
import org.junit.Test

/** The counter finder with real data: Garchomp's most used set against a rain team. */
class CounterBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val best by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true) }
    private val roster by lazy { attackerRoster(data, calcRoster(data)) }
    private val scarf = Stats(2, 32, 0, 0, 0, 32)
    private val set = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, scarf, listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum"))
    private val rain by lazy {
        Team("r", "Rain Balance", listOf("pelipper", "archaludon", "rillaboom", "basculegion", "incineroar").map { prefillBuild(data, it, best.format)!!.first } + set)
    }

    private fun state(compare: Boolean = false) = buildCounterState(
        data, CounterChoice("garchomp", "r", builds = mapOf("garchomp" to set), compare = compare, itemB = "lifeorb".takeIf { compare }, itemBSet = compare), listOf(rain), true, roster, best,
    )

    private fun counters(compare: Boolean = false, picker: Boolean = false) {
        val s = state(compare)
        val top = if (compare || picker) null else bestCounters(data, set, true, roster, best.format)
        show { DexSubPage("Counters", help = COUNTERS_HELP) { CounterContent(data, s, object : CounterActions {}, pickerOpen = picker, best = top) } }
        compose.waitForIdle()
    }

    @Test @Board("P9-counters") fun finder() { counters(); save() }
    @Test @Board("P9a-counters-choose") fun choose() { counters(picker = true); save() }
    private fun openSet() { counters(); compose.onNode(hasText("Choice Scarf ·", substring = true)).performClick(); compose.waitForIdle() }
    @Test @Board("P9b-counters-edit-set") fun editSet() { openSet(); save() }
    @Test @Board("P9c-counters-sp") fun sp() { openSet(); compose.onNode(hasText("2 HP ·", substring = true)).performClick(); save() }
    @Test @Board("P9d-counters-two-items") fun twoItems() { counters(compare = true); save() }
}
