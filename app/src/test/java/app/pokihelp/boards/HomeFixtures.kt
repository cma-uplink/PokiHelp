package app.pokihelp.boards

import app.pokihelp.feature.home.RiserNow
import app.pokihelp.feature.home.QuizNow
import app.pokihelp.RealData
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.NoteGroup
import app.pokihelp.core.data.Release
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.home.Attention
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeam
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.MOVERS_TITLE
import app.pokihelp.feature.home.MetaNow
import app.pokihelp.feature.home.PickUp
import app.pokihelp.feature.home.PickUpKind
import app.pokihelp.feature.home.SeasonNow
import app.pokihelp.feature.home.TeamGlance
import app.pokihelp.feature.home.liveMoversTitle
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.ui.Routes

/** Home with the values the batch 1 boards show, on the app's own game data. */
internal object HomeFixtures {
    val data: GameData = RealData.data
    private val rain = listOf("pelipper" to "damprock", "archaludon" to "assaultvest", "rillaboom" to "miracleseed", "dragonite" to "lifeorb", "basculegion" to "choicescarf", "incineroar" to "sitrusberry")

    fun team(id: String, name: String) = HomeTeam(
        TeamListItem(id, name, rain.map { (s, _) -> data.speciesById.getValue(s).let { TeamMember(it.spriteId, it.types.first(), it.name) } }), rain.map { (s, i) -> TeamSlot(s, item = i) },
    )
    val teams = listOf(team("a", "Rain Balance"), team("b", "Sun Offense"))

    fun glance(vararg attention: String, weak: Set<Int> = emptySet()) = TeamGlance(
        GradeView("A", "Grade A · 82 of 100", "Grade A, 82 of 100", StatusTone.GOOD), attention.map { Attention(it, "") }, source = "Top 6", top = 6, liveDate = "26 Dec 2026", usageLabel = BATTLE_DATA_NAME, weakSlots = weak,
    )
    private val glance = glance("Weak to Rock: 2 of 6", "No answer to Sneasler", weak = setOf(5))
    val battle = PickUp(PickUpKind.BATTLE, listOf("Continue battle, turn 4"), Routes.tracker())
    val calc = PickUp(PickUpKind.CALC, listOf("Garchomp, Earthquake vs Incineroar", "Garchomp vs Incineroar"), Routes.CALC)
    val season = SeasonNow("Season Dec 2026", WinLoss(12, 8), GoalProgress("Wins 12 of 30", 0.4f, false, "18 wins to go"))

    private fun row(id: String, rank: Int, usage: Double, up: Double, places: Boolean): UsageRow {
        val mon = UsageMon(id, rank, usage, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
        val s = data.speciesById.getValue(id)
        return UsageRow(mon, s, displayName(s), MoverRow(mon, Mover.RISING, up, places = places), rankOnly = places)
    }
    private val winner = Tournament("cup", "Champions Cup", "2026-12-20", 64, "https://play.limitlesstcg.com/tournament/cup/standings", "Reg M-D", 3, emptyList()) to
        TourTeam(1, 7, 1, 0, listOf("raichu", "sneasler", "kingambit", "milotic", "whimsicott", "garchomp").map { TeamSlot(it) }, spGuessed = false)

    /** Ranks and places moved: what the app shows with live data. */
    val live = MetaNow(
        listOf(row("kingambit", 3, 0.0, 4.0, true), row("sneasler", 1, 0.0, 3.0, true), row("whimsicott", 8, 0.0, 2.0, true)),
        BATTLE_DATA_NAME, sourceLabel(live = true, updated = "26 Dec 2026"), BATTLE_DATA_SITE, winner, "Limitless", liveMoversTitle("2026-12-19"), winnerSource = "Limitless TCG", winnerUrl = "https://play.limitlesstcg.com/",
    )
    /** Percent and share points: Smogon's data, which the boards draw. */
    val smogon = MetaNow(
        listOf(row("kingambit", 3, 0.335, 0.068, false), row("sneasler", 1, 0.414, 0.058, false), row("whimsicott", 8, 0.167, 0.051, false)),
        "Smogon", "Smogon, Nov 2026", "https://www.smogon.com/stats/", winner, "Limitless", MOVERS_TITLE, winnerSource = "Limitless TCG", winnerUrl = "https://play.limitlesstcg.com/",
    )
    private val riser = RiserNow(teams[0], data.speciesById.getValue("kingambit"), "Kingambit is up 4 places since 19 Dec", "Only Incineroar answers it on Rain Balance")
    val page = HomePage(HomeTeams.Loaded(teams), calc, teams.associateWith { glance }, live, season, battle, quiz = QuizNow(streak = 3), riser = riser)
    val oneTeam = teams.take(1).let { one -> HomePage(HomeTeams.Loaded(one), calc, one.associateWith { glance() }, live, season, quiz = QuizNow(score = 8, streak = 1)) }
    val release = AppRelease("0.51.0", 5100, "## New\n- Home shows what to do next.\n- Every screen has one plain look.\n- Update inside the app.", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.51.0")
    val update = UpdateState.Available(release)

    private fun notes(version: String, date: String, vararg groups: Pair<String, List<String>>) = Release(version, groups.map { NoteGroup(it.first, it.second) }, date)
    val notes = notes(
        "0.51.0", "2026-12-26", "New" to listOf("Learn from my games", "Don’t suggest list", "Fix what beat you"),
        "Better" to listOf("Best 6: three choices", "Filters on one line"), "Fixed" to listOf("Speed ties in Trick Room"),
    )
    val older = listOf(notes("0.50.0", "2026-12-05", "New" to listOf("Battle plan", "Meta check")), notes("0.49.0", "2026-11-14", "New" to listOf("Log")), notes("0.48.0", "2026-10-24", "New" to listOf("Log")))
}
