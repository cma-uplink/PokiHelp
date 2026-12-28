package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OptionsDialogBody
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.teams.page.LearnRowBody
import app.pokihelp.feature.teams.page.LearnState
import org.junit.Test

/** 0.50.0, "yours": weights learned from the match log, and the Don't suggest list. */
class YoursScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val foes = listOf("Sneasler" to 1.6, "Kingambit" to 1.4, "Garchomp" to 1.2, "Incineroar" to 1.1)

    /** The Top N dialog with "Learn from my games" under its sizes. */
    @Test fun topFoesDialog() = snap("top_foes_learn") {
        PixelDialogSurface {
            OptionsDialogBody("Top foes", TEAM_FOE_COUNTS.map { n -> FilterOption("Top $n", n == 20, {}, role = Role.RadioButton) }, true, {}, below = { LearnRowBody(LearnState(true, 24, foes)) {} })
        }
    }

    /** The row before it has learned, with one foe, with nothing to say, and off. */
    @Test fun learnRowStates() = snap("learn_row_states") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(LearnState(true, 3), LearnState(true, 12, foes.take(1)), LearnState(true, 12), LearnState(false, 12, foes)).forEach { LearnRowBody(it) {} }
        }
    }
}
