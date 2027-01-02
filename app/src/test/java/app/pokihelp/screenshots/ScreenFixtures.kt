package app.pokihelp.screenshots

import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.home.RiserNow
import app.pokihelp.feature.home.QuizNow
import app.pokihelp.RealData
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.feature.home.Attention
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeam
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.PickUp
import app.pokihelp.feature.home.PickUpKind
import app.pokihelp.feature.home.SeasonNow
import app.pokihelp.feature.home.TeamGlance
import app.pokihelp.feature.meta.MetaState
import app.pokihelp.feature.meta.buildMetaState
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.analysisPart
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import java.io.File

/** The data the screenshot and accessibility tests draw: the app's preview data, plus the bundled meta files for the Meta tabs. */
object ScreenFixtures {
    private fun homeTeam(id: String, name: String) = HomeTeam(
        TeamListItem(
            id, name,
            listOf("garchomp" to "Dragon", "incineroar" to "Fire", "rillaboom" to "Grass", "sneasler" to "Fighting", "pelipper" to "Water")
                .map { (s, t) -> TeamMember(s, t, s) } + TeamMember(null, "normal", "Empty slot"),
        ),
        emptyList(),
    )

    /** Home with two teams, a pick-up row and a season, as in HomeScreen's previews. */
    val homePage: HomePage by lazy {
        val teams = listOf(homeTeam("a", "Rain Balance"), homeTeam("b", "A team with a rather long name"))
        HomePage(
            HomeTeams.Loaded(teams), PickUp(PickUpKind.CALC, listOf("Garchomp, Earthquake vs Incineroar", "Garchomp vs Incineroar"), app.pokihelp.ui.Routes.CALC),
            teams.associateWith {
                TeamGlance(
                    GradeView("B", "Grade B · 68 of 100", "Grade B, 68 of 100", StatusTone.WARN),
                    listOf(Attention("Weak to Rock: 3 of 6", ""), Attention("No answer to Garchomp", "")),
                    source = "Updated 20 Dec 2026", top = 6, liveDate = "20 Dec 2026",
                )
            },
            season = SeasonNow("Season Dec 2026", WinLoss(12, 8), GoalProgress("Wins 12 of 30", 0.4f, false, "18 wins to go")),
            quiz = QuizNow(streak = 3),
            riser = RiserNow(teams[0], previewDetailData.speciesById.getValue("garchomp"), "Garchomp is up 4 places since 13 Dec", "Rain Balance has no answer to it"),
        )
    }

    /** Every team page tab worked out for the preview team, as TeamPage's previews do. */
    val teamAnalysis: TeamAnalysis by lazy {
        val input = AnalysisInput(previewTeamData, setOf("garchomp", "incineroar"), previewTeam.slots, true, null, Foes.Top(listOf("garchomp", "incineroar")))
        TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }
    }

    /** The Meta tabs on the bundled Smogon usage file and tournament list (no live ranks: the Smogon fallback). */
    val metaState: MetaState by lazy {
        buildMetaState(
            RealData.data, parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()),
            parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()), doubles = true,
        )
    }
}
