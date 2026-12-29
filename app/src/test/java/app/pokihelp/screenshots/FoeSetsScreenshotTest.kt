package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.prep.VsMetaFoeRow
import app.pokihelp.feature.teams.page.FoeSetsFixture
import app.pokihelp.feature.teams.page.ThreatsTab
import org.junit.Test

/** Foes with several common sets (pair judge plan, Task 4): the Threats rows and the Vs meta cards that say which item turns the result. */
class FoeSetsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun threatRows() = snap("foe_sets_threats") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            val part = FoeSetsFixture.threats
            ThreatsTab(part.copy(rows = part.rows.filter { it.sets != null }.take(3)), false, {}) {}
        }
    }

    /** Worst first with "Fix" on the rows the team does not handle (0.49.0). */
    @Test fun threatRowsWithFix() = snap("threats_fix") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            val part = FoeSetsFixture.threats
            ThreatsTab(part.copy(rows = part.rows.groupBy { it.level }.flatMap { it.value.take(2) }), false, {}, onFix = {}) {}
        }
    }

    @Test fun vsMetaRows() = snap("foe_sets_vs_meta") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            FoeSetsFixture.vsMeta.filter { it.second != null }.take(3).forEach { (row, line, verdict) ->
                VsMetaFoeRow(FoeSetsFixture.data, row, verdict, null, rankOnly = true, sets = line) {}
            }
        }
    }
}
