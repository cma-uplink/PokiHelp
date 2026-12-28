package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.prep.MassRowCard
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.feature.teams.page.FixUi
import app.pokihelp.feature.teams.page.FoeSetsFixture
import app.pokihelp.feature.teams.page.MatchupFixBody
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

    private fun fixBody(name: String, vararg fixes: FixUi) = snap(name) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            fixes.forEach { MatchupFixBody(it, FoeSetsFixture.data, OptimizeFixtures.ownerTeam) {} }
        }
    }

    @Test fun matchupFix() = fixBody(
        "matchup_fix",
        FixUi.Done(MatchupFix(
            Change(4, ChangeKind.SET, "Heatran", "Protect", "Flash Cannon", "") { it },
            "Fixes Sylveon: 2HKO with Flash Cannon, its Hyper Voice needs 4 hits", "You lose Protect\nLoses: their Garchomp (its Earthquake OHKOs Heatran now; was 2 hits)", 88.1, 90.3,
        )),
        FixUi.Done(MatchupFix(
            Change(5, ChangeKind.SWAP, "Slot 6", "Primarina", "Swampert", "") { it.copy(speciesId = "swampert") },
            "Fixes Kingambit: 2HKO with High Horsepower, its Sucker Punch needs 3 hits", "You lose Primarina", 80.8, 83.5,
        )),
    )

    @Test fun matchupFixStates() = fixBody("matchup_fix_states", FixUi.Working, FixUi.Done(null), FixUi.Done(null, timedOut = true), FixUi.Failed)

    @Test fun vsMetaRows() = snap("foe_sets_vs_meta") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            FoeSetsFixture.vsMeta.filter { it.second != null }.take(3).forEach { (row, line, verdict) ->
                MassRowCard(FoeSetsFixture.data, row, null, Modifier.fillMaxWidth(), sets = line, verdict = verdict) {}
            }
        }
    }
}
