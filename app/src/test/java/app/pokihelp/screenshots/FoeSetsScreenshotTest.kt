package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.prep.MassRowCard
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

    @Test fun vsMetaRows() = snap("foe_sets_vs_meta") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            FoeSetsFixture.vsMeta.filter { it.second != null }.take(3).forEach { (row, line, verdict) ->
                MassRowCard(FoeSetsFixture.data, row, null, Modifier.fillMaxWidth(), sets = line, verdict = verdict) {}
            }
        }
    }
}
