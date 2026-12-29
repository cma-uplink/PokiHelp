package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.core.data.HistoryState
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.feature.teams.history.DiffUi
import app.pokihelp.feature.teams.history.HistoryContent
import app.pokihelp.feature.teams.history.HistoryUi
import app.pokihelp.feature.teams.history.ScoreChange
import app.pokihelp.feature.teams.history.TeamDiffContent
import app.pokihelp.feature.teams.history.buildHistoryUi
import app.pokihelp.feature.teams.history.clockLabel
import app.pokihelp.feature.teams.history.diffTeams
import app.pokihelp.feature.teams.history.timeLabel
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.SubTopBar
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Test

/** A team's History (TH), its row menu, the name pop-up, the empty page and Compare with now, built from real versions by the app's own diff. */
class TeamHistoryBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val zone = ZoneOffset.UTC
    private fun at(day: Int, clock: String) = LocalDateTime.parse("2026-12-${day}T$clock").toInstant(zone).toEpochMilli()
    private val now = at(28, "09:00")

    private fun TeamSlot.with(vararg moves: Pair<String, String>) = copy(moves = this.moves.map { m -> moves.firstOrNull { it.first == m }?.second ?: m })
    /** The team at each step, oldest first: what the board's rows tell. */
    private val steps: List<List<TeamSlot>> = run {
        val r = f.rain
        val none = TeamSlot()
        val garchomp = r[3].copy(item = "lifeorb", nature = Nature.ADAMANT)
        val cat = r[5].copy(nature = Nature.CAREFUL)
        val monkey = r[2].with("uturn" to "protect")
        val v1 = listOf(none, none, monkey, garchomp, none, cat)
        val v2 = listOf(r[0], r[1]) + v1.drop(2)
        val v3 = v2.toMutableList().also { it[5] = cat.copy(nature = Nature.IMPISH) }
        val v4 = v3.toMutableList().also { it[4] = r[4] }
        val v5 = v4.toMutableList().also {
            it[0] = r[0].copy(nature = Nature.BOLD, item = "sitrusberry").with("protect" to "wideguard")
            it[5] = it[5].copy(item = "safetygoggles").with("closecombat" to "darkestlariat")
            it[1] = r[1].copy(item = "leftovers")
        }
        val v6 = v5.toMutableList().also { it[3] = garchomp.copy(item = "choicescarf", nature = Nature.JOLLY) }
        listOf(v1, v2, v3, v4, v5, v6, v6.toMutableList().also { it[2] = r[2] })
    }
    private val times = listOf(at(20, "17:58"), at(20, "18:05"), at(26, "20:31"), at(26, "20:40"), at(26, "21:14"), at(28, "07:50"), at(28, "08:22"))
    private val versions = steps.mapIndexed { i, s -> TeamVersion("v$i", times[i], Team("rain", "Rain Balance", s), label = "Cup version".takeIf { i == 4 }, kind = if (i == 0) "opened" else "edit") }
    private val current = versions.last().team
    private val ui = buildHistoryUi(f.data, "rain", TeamsState(listOf(current)), emptyMap(), HistoryState(versions))
    private val label = { t: Long -> timeLabel(t, now, zone, true) }

    @Composable private fun Page(title: String, bars: Boolean, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
        SubTopBar(title, null) {}
        Box(Modifier.weight(1f)) { content() }
        if (bars) BottomBar(BarTab.Teams)
    }
    @Composable private fun History(state: HistoryUi = ui, bars: Boolean = false) = Page("History", bars) {
        HistoryContent(state, { _, _ -> }, { _, _ -> }, { _, _ -> }, now, zone, label) { clockLabel(it, zone, true) }
    }
    private fun menu() { show { History() }; compose.onNode(hasContentDescription("Actions for 26 Dec, 21:14", substring = true)).performClick() }

    @Test @Board("TH-history") fun history() = board { History(bars = true) }
    @Test @Board("TH2-history-row-menu") fun rowMenu() { menu(); save() }
    @Test @Board("THb-history-name") fun name() { menu(); compose.onNodeWithText("Name").performClick(); save() }
    @Test @Board("THc-history-empty") fun empty() = board { History(HistoryUi(current, false, emptyList(), emptyMap(), false)) }
    @Test @Board("THa-history-compare") fun compare() = board {
        val from = versions[4]
        val score = { s: List<TeamSlot> -> f.brain.score(s) }
        val (before, after) = score(from.team.slots) to score(current.slots)
        Page("Compare with now", true) {
            TeamDiffContent(DiffUi.Ready(from.at, null, from.team, current, diffTeams(from.team, current, f.data)), ScoreChange(before, after, diffReasons(before, after)), f.data, label, onRestore = {})
        }
    }
}
