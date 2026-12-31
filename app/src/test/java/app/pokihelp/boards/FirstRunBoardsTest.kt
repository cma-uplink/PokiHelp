package app.pokihelp.boards

import androidx.compose.runtime.Composable
import app.pokihelp.feature.firstrun.FirstRunFormatScreen
import app.pokihelp.feature.firstrun.FirstRunPicturesScreen
import app.pokihelp.feature.firstrun.FirstRunViewScreen
import app.pokihelp.feature.firstrun.detailSamples
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.feature.firstrun.FirstRunAlertsScreen
import app.pokihelp.feature.firstrun.FirstRunLookScreen
import app.pokihelp.feature.firstrun.FirstRunSoundsScreen
import app.pokihelp.feature.settings.AlertRows
import app.pokihelp.feature.settings.SettingsActions
import app.pokihelp.feature.settings.SettingsState
import org.junit.Test

/** Batch 1: the three first-run questions. */
class FirstRunBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures

    @Test @Board("H5a-first-run-format") fun format() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail") fun detail() = board { Detail() }
    @Test @Board("H5c-first-run-pictures") fun pictures() = board { FirstRunPicturesScreen(18, {}, {}, {}) }

    @Test @Board("H5a-first-run-format", extra = "look") fun look() = board { FirstRunLookScreen(dark, {}, {}, {}) }
    @Test @Board("H5a-first-run-format", extra = "sounds") fun sounds() = board { FirstRunSoundsScreen(true, false, false, {}, {}, {}, {}) }
    @Composable private fun Alerts() = FirstRunAlertsScreen(true, {}, {}) { AlertRows(SettingsState(notify = setOf(NotifyKind.CODES)), SettingsActions()) }
    @Test @Board("H5a-first-run-format", extra = "alerts") fun alerts() = board { Alerts() }
    @Test @Board("H5a-first-run-format", extra = "alerts-320", width = 320, font = 1.3f) fun alertsNarrow() = board { Alerts() }

    // The same questions with large text and on the narrowest phone.
    @Composable private fun Detail() = FirstRunViewScreen(detailSamples(f.data, null, null).mapIndexed { i, s -> s.copy(rank = listOf(7, 2)[i], places = listOf(-2, -1)[i], item = listOf("Choice Scarf", "Sitrus Berry")[i]) }, {}, {})
    @Test @Board("H5a-first-run-format", extra = "font-1.3", font = 1.3f) fun formatLargeText() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5a-first-run-format", extra = "320", width = 320) fun formatNarrow() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail", extra = "font-1.3", font = 1.3f) fun detailLargeText() = board { Detail() }
    @Test @Board("H5b-first-run-detail", extra = "320", width = 320) fun detailNarrow() = board { Detail() }
    @Test @Board("H5c-first-run-pictures", extra = "font-1.3", font = 1.3f) fun picturesLargeText() = board { FirstRunPicturesScreen(18, {}, {}, {}) }
    @Test @Board("H5c-first-run-pictures", extra = "320", width = 320) fun picturesNarrow() = board { FirstRunPicturesScreen(18, {}, {}, {}) }
}
