package app.pokihelp.boards

import androidx.compose.runtime.Composable
import app.pokihelp.feature.firstrun.FirstRunFormatScreen
import app.pokihelp.feature.firstrun.FirstRunViewScreen
import app.pokihelp.feature.firstrun.detailSamples
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.feature.firstrun.FirstRunLookScreen
import app.pokihelp.feature.firstrun.FirstRunExtrasScreen
import app.pokihelp.feature.firstrun.FirstRunPickScreen
import app.pokihelp.feature.firstrun.FirstRunTeamScreen
import app.pokihelp.feature.firstrun.FirstTeamUi
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.feature.guide.GuideExample
import app.pokihelp.feature.teams.brainui.TERMS
import app.pokihelp.feature.teams.brainui.TermBody
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.settings.AlertRows
import app.pokihelp.feature.settings.SettingsActions
import app.pokihelp.feature.settings.SettingsState
import org.junit.Test

/** The first-run questions and the team at their end. */
class FirstRunBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures

    @Test @Board("H5a-first-run-format") fun format() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail") fun detail() = board { Detail() }

    @Test @Board("H5a-first-run-format", extra = "look") fun look() = board { FirstRunLookScreen(dark, {}, {}, {}) }

    // The same questions with large text and on the narrowest phone.
    @Composable private fun Detail() = FirstRunViewScreen(detailSamples(f.data, null, null).mapIndexed { i, s -> s.copy(rank = listOf(7, 2)[i], places = listOf(-2, -1)[i], item = listOf("Choice Scarf", "Sitrus Berry")[i]) }, {}, {})
    @Test @Board("H5a-first-run-format", extra = "font-1.3", font = 1.3f) fun formatLargeText() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5a-first-run-format", extra = "320", width = 320) fun formatNarrow() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail", extra = "font-1.3", font = 1.3f) fun detailLargeText() = board { Detail() }
    @Test @Board("H5b-first-run-detail", extra = "320", width = 320) fun detailNarrow() = board { Detail() }
    @Composable private fun Extras() = FirstRunExtrasScreen(false, true, false, {}, {}, 18, {}, {}) { AlertRows(SettingsState(notify = setOf(NotifyKind.CODES)), SettingsActions()) }
    @Composable private fun Team(ui: FirstTeamUi) = FirstRunTeamScreen("Mega Pinsir", ui, MetaBrainFixture.brain.data, {}, {}, {}, {}, {}, {}, {})
    private val found = FirstTeamUi.Found(GuideExample.finished.teams.first())
    @Test @Board("H5a-first-run-format", extra = "extras") fun extras() = board { Extras() }
    @Test @Board("H5a-first-run-format", extra = "extras-320", width = 320, font = 1.3f) fun extrasNarrow() = board { Extras() }
    @Test @Board("H5a-first-run-format", extra = "pick") fun pick() = board { FirstRunPickScreen(MetaBrainFixture.brain.data, null, {}, {}) }
    @Test @Board("H5a-first-run-format", extra = "pick-320", width = 320, font = 1.3f) fun pickNarrow() = board { FirstRunPickScreen(MetaBrainFixture.brain.data, null, {}, {}) }
    @Test @Board("H5a-first-run-format", extra = "team") fun team() = board { Team(found) }
    @Test @Board("H5a-first-run-format", extra = "team-320", width = 320, font = 1.3f) fun teamNarrow() = board { Team(found) }
    @Test @Board("H5a-first-run-format", extra = "team-looking") fun teamLooking() = board { Team(FirstTeamUi.Looking(BuilderProgress(0.4f, "Trying Swampert"))) }
    @Test @Board("H5a-first-run-format", extra = "team-failed") fun teamFailed() = board { Team(FirstTeamUi.Failed) }
    @Test @Board("H5a-first-run-format", extra = "word") fun word() = board { PixelDialogSurface { TermBody(TERMS[1]) {} } }
}
