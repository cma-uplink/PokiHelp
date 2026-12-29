package app.pokihelp.boards

import app.pokihelp.feature.ranked.versionRecord
import app.pokihelp.feature.ranked.versionStats
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.feature.ranked.AFTER_LOSS
import app.pokihelp.feature.ranked.AfterLossBody
import app.pokihelp.feature.ranked.DiscardDialog
import app.pokihelp.feature.ranked.Goal
import app.pokihelp.feature.ranked.GoalKind
import app.pokihelp.feature.ranked.LossRead
import app.pokihelp.feature.ranked.MatchEditContent
import app.pokihelp.feature.ranked.MatchLogContent
import app.pokihelp.feature.ranked.MatchLogPanes
import app.pokihelp.feature.ranked.MatchStatsContent
import app.pokihelp.feature.ranked.RatingPoint
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonsContent
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Batch 11, the match log's side: R1 to R5e. */
class RankedBoardsTest(look: String) : BoardTest(look) {
    private val data = BrainFixtures.data
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 12, 28)
    private fun at(day: Int, hour: Int, minute: Int = 0, month: Int = 12) = LocalDateTime.of(2026, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val rain = Team("rain", "Rain Balance", listOf("pelipper", "archaludon", "rillaboom", "garchomp", "basculegion", "incineroar").map { TeamSlot(speciesId = it, item = "leftovers") })
    private val sun = Team("sun", "Sun Offense", listOf("charizard", "venusaur", "garchomp", "sneasler", "sylveon", "kingambit").map { TeamSlot(speciesId = it) })
    private val room = Team("room", "Trick Room Test", listOf("indeedee", "kingambit", "torkoal", "sylveon").map { TeamSlot(speciesId = it) })
    private val teams = listOf(rain, sun, room)

    private val sunFoe = listOf("charizard", "venusaur", "whimsicott", "kingambit", "kangaskhan", "sneasler")
    private val steelFoe = listOf("incineroar", "archaludon", "garchomp", "sneasler", "indeedeef", "rillaboom")
    private val rainFoe = listOf("pelipper", "garchomp", "rillaboom", "kingambit", "sylveon", "incineroar")

    private fun match(id: String, at: Long, won: Boolean, team: Team, rating: Int?, foe: List<String>, mine: List<String>, theirs: List<String>, key: String = versionKey(team.slots)) = MatchRecord(
        id, at, BattleFormat.DOUBLES, if (won) MatchResult.WIN else MatchResult.LOSS, team.id, team.name, oppPreview = foe, myLeads = mine, oppLeads = theirs, rating = rating, versionKey = key,
    )

    private val log = listOf(
        match("a", at(28, 11), true, rain, 1612, sunFoe, listOf("pelipper", "basculegion"), listOf("charizard", "whimsicott")),
        match("b", at(28, 10, 42), false, rain, 1598, steelFoe, listOf("pelipper", "basculegion"), listOf("sneasler", "indeedeef")).copy(
            note = "Fake Out stopped Tailwind", myBrought = listOf("pelipper", "basculegion", "archaludon", "garchomp"), oppBrought = listOf("sneasler", "indeedeef", "incineroar", "archaludon"),
        ),
        match("c", at(27, 20), true, rain, 1613, rainFoe, listOf("garchomp", "rillaboom"), listOf("sneasler", "kingambit")),
        match("d", at(27, 19), true, sun, 1601, sunFoe.reversed(), listOf("charizard", "venusaur"), listOf("sneasler", "kingambit")),
        match("e", at(26, 19), false, rain, 1588, listOf("garchomp", "sneasler", "indeedeef"), listOf("pelipper", "basculegion"), listOf("sneasler", "indeedeef")),
    ) + (0 until 10).map { match("r$it", at(20, 1 + it), it < 7, rain, 1602 - it, sunFoe, listOf("pelipper", "basculegion"), listOf("charizard", "whimsicott")) } +
        (0 until 5).map { match("s$it", at(19, 1 + it), it < 2, sun, null, steelFoe, listOf("charizard", "venusaur"), listOf("sneasler", "indeedeef")) }

    @Composable
    private fun Log(matches: List<MatchRecord> = log, team: String? = null, start: Dp = 16.dp) = MatchLogContent(
        data, MatchLogState(matches), BattleFormat.DOUBLES, team, false, today, zone, teams.associate { it.id to it.name }, {}, {}, {}, {}, {}, {}, {}, onFix = {}, onDelete = {}, startPadding = start,
    )

    @Test @Board("R1-match-log") fun log() = board { PushedPage { Log() } }
    @Test @Board("R1-match-log-font-1.3") fun logLarge() = board { PushedPage { Log() } }
    @Test @Board("R1a-match-log-empty") fun logEmpty() = board { PushedPage { Log(emptyList()) } }
    @Test @Board("R1-match-log-tablet") fun logTablet() = board {
        Row(Modifier.fillMaxSize()) {
            PixelNavigationRail(NAV, 0, {})
            Box(Modifier.weight(1f)) { MatchLogPanes({ Log(start = 24.dp) }) { Stats() } }
        }
    }
    @Test @Board("R1b-match-log-filtered") fun logFiltered() {
        show { PushedPage(nav = false) { Log(team = "rain") } }
        save()
    }

    private val sneasler = checkNotNull(memberFacts(data, MetaBrainFixture.usualSets.getValue("sneasler")))
    @Composable
    private fun Fix(read: LossRead) = PushedPage {
        Log()
        PixelBottomSheet({}, title = AFTER_LOSS) { AfterLossBody(read, false, data, rain.slots, record = versionRecord(log, log[1])) }
    }
    private val fix = MatchupFix(Change(1, ChangeKind.SET, "Archaludon", "Leftovers", "Chople Berry", "") { it }, "Lives through both hits", "You lose Leftovers", 82.0, 82.4)
    @Test @Board("R2-fix-what-beat-you") fun fix() = board { Fix(LossRead(LossReport(sneasler, 3, 4, fix), searching = false)) }
    @Test @Board("R2a-fix-what-beat-you-working") fun fixWorking() {
        compose.mainClock.autoAdvance = false
        show { Fix(LossRead(LossReport(sneasler, 3, 4, null))) }
        compose.mainClock.advanceTimeBy(1_500)
        save()
    }
    @Test @Board("R2b-fix-what-beat-you-none") fun fixNone() = board { Fix(LossRead(LossReport(sneasler, 3, 4, null), searching = false)) }

    @Composable
    private fun Edit() = PushedPage { MatchEditContent(data, log[1], teams, existing = true, resultChosen = true, {}, {}, {}, {}, today = today) }
    @Test @Board("R3-match-edit") fun edit() = board { Edit() }
    @Test @Board("R3a-match-discard") fun discard() = board { Edit(); DiscardDialog({}) {} }
    @Test @Board("R3b-match-deleted") fun deleted() {
        val host = SnackbarHostState()
        show {
            LaunchedEffect(Unit) { host.showSnackbar("Match deleted", "Undo", duration = SnackbarDuration.Indefinite) }
            PushedPage { Box(Modifier.fillMaxSize()) { Log(log - log[1]); PixelSnackbarHost(host, Modifier.align(Alignment.BottomCenter)) } }
        }
        compose.onNode(hasScrollAction()).performScrollToIndex(4)
        save()
    }

    private val many = buildList {
        fun add(n: Int, wins: Int, team: Team, foe: List<String>, mine: List<String>, theirs: List<String>, key: String = versionKey(team.slots)) =
            repeat(n) { add(match("m$size", at(1 + size / 2, size % 2 + 10), it < wins, team, null, foe, mine, theirs, key)) }
        add(8, 6, rain, sunFoe, listOf("pelipper", "basculegion"), listOf("charizard", "whimsicott"))
        add(6, 4, rain, rainFoe, listOf("pelipper", "basculegion"), listOf("pelipper", "kingambit"), "old1")
        add(10, 5, rain, steelFoe, listOf("garchomp", "rillaboom"), listOf("sneasler", "indeedeef"), "old2")
        add(9, 5, sun, rainFoe, listOf("charizard", "venusaur"), listOf("pelipper", "garchomp"))
        add(7, 3, room, steelFoe, listOf("indeedee", "torkoal"), listOf("sneasler", "indeedeef"))
    }
    @Composable
    private fun Stats() = MatchStatsContent(data, many, BattleFormat.DOUBLES, null, "rain", teams, versionStats("rain", BattleFormat.DOUBLES, many, rain.slots, emptyList()) { "12 Dec, 14:32" }, {}, {}, {}, {})
    @Test @Board("R4-match-stats") fun stats() = board { PushedPage { Stats() } }

    private fun goal(kind: GoalKind, target: Int) = Goal(kind.name, kind, target)
    private val season = Season(
        "dec", "Season Dec 2026", "2026-12-01", "2026-12-31",
        listOf(goal(GoalKind.RATING, 1700), goal(GoalKind.RANK, 5000), goal(GoalKind.WINS, 30), goal(GoalKind.MATCHES, 50), goal(GoalKind.WIN_RATE, 55)),
        ratings = emptyList(), reminder = true, ranks = listOf(RatingPoint(1, 10_900), RatingPoint(2, 8_420)),
    )
    private val older = (0 until 41).map { match("n$it", at(3, 1, month = 11), it < 22, rain, null, sunFoe, emptyList(), emptyList()) } + (0 until 36).map { match("o$it", at(3, 1, month = 10), it < 17, rain, null, sunFoe, emptyList(), emptyList()) }
    private val seasons = listOf(season, Season("nov", "Season Nov 2026", "2026-11-01", "2026-11-30"), Season("oct", "Season Oct 2026", "2026-10-01", "2026-10-31"))
    @Composable
    private fun Seasons(list: List<Season> = seasons, matches: List<MatchRecord> = log + older) = PushedPage { SeasonsContent(list, matches, today, zone, false, {}, {}, { _, _, _ -> }, { _, _ -> }, {}) }

    @Test @Board("R5-season-goals") fun goals() = board { Seasons() }
    @Test @Board("R5a-goal-type") fun goalType() {
        show { Seasons(listOf(season.copy(goals = emptyList()))) }
        compose.onNodeWithText("Add goal").performClick()
        save()
    }
    @Test @Board("R5b-goal-number") fun goalNumber() {
        show { Seasons(listOf(season.copy(goals = season.goals.drop(1)))) }
        compose.onNodeWithText("Add goal").performClick()
        compose.onNodeWithText("The points you reach").performClick()
        listOf("1", "7", "0", "0").forEach { compose.onNodeWithText(it).performClick() }
        save()
    }
    @Test @Board("R5c-season-edit") fun seasonEdit() {
        show { Seasons() }
        compose.onNodeWithContentDescription("Edit season").performClick()
        save()
    }
    @Test @Board("R5d-season-none") fun seasonNone() = board { Seasons(emptyList()) }
    @Test @Board("R5e-season-all-done") fun seasonDone() = board {
        Seasons(listOf(season.copy(goals = listOf(goal(GoalKind.RATING, 1600), goal(GoalKind.WINS, 12), goal(GoalKind.WIN_RATE, 55)))))
    }
}
