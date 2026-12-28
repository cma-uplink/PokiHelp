package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestKind
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.rolePlan
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.Result
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/** The Best 6 result: Strongest, Safest and Different over the team, its worst matchup, and the lead and back of a chosen role. */
class BestThreeScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun three() = snap("best_three") { Body(strongest.copy(alternatives = listOf(safest, different))) }

    /** One team: the other two cells are dimmed; Sweep late names who leads and who waits. */
    @Test fun oneCardWithARole() = snap("best_three_one") { Body(withRole.copy(plan = rolePlan(MetaBrainFixture.brain, withRole.slots, AnchorRole.SWEEP)), anchored = true) }

    @androidx.compose.runtime.Composable
    private fun Body(team: BestTeam, anchored: Boolean = false) = Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        // The first two members are enough to see the card; the rest look the same.
        Result(team.copy(members = team.members.take(2)), MetaBrainFixture.brain.data, false, anchored, emptySet(), { MutableStateFlow(Load.Loading) }, { _, _ -> }, {})
    }

    companion object {
        private fun team(kind: BestKind, vararg ids: String): BestTeam {
            val b = MetaBrainFixture.brain
            val slots = MetaBrainFixture.usualTeam(*ids)
            val picks = slots.mapIndexed { i, s -> MemberPick(i, Candidate(s, false, BuildSource.PROPOSED), listOf(Reason("pick:job", "Main attacker", 1.0, Tone.GOOD))) }
            return BestTeam(slots, b.score(slots), picks, 6, false, 4391, kind = kind, worst = worstMatchups(b, slots).first())
        }
        private val withRole by lazy { team(BestKind.STRONGEST, "kingambit", "farigiraf", "incineroar", "venusaurmega", "primarina", "sylveon") }
        private val strongest by lazy { team(BestKind.STRONGEST, "dragapult", "whimsicott", "incineroar", "garchomp", "sylveon", "archaludon") }
        private val safest by lazy { team(BestKind.SAFEST, "kingambit", "farigiraf", "incineroar", "venusaurmega", "primarina", "sylveon") }
        private val different by lazy { team(BestKind.DIFFERENT, "torkoal", "hatterene", "camerupt", "goodrahisui", "drampa", "rillaboom") }
    }
}
