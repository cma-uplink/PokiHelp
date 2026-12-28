package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WHY_ON_TEAM
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.feature.teams.brainui.WhyNotBody
import app.pokihelp.feature.teams.brainui.WhyNotLine
import org.junit.Test

/** The "Why not this one?" row and sheet: a full answer, and a Pokémon that is on the team already. */
class WhyNotScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val team = MetaBrainFixture.usualTeam("farigiraf", "torkoal", "incineroar", "camerupt", "kingambit", "sylveon")
    private val asked = MetaBrainFixture.usualTeam("dragapult").single()

    @Composable
    private fun Body(why: WhyNot) = Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        WhyNotLine {}
        WhyNotBody(why, team, data) {}
    }

    @Test fun answer() = snap("why_not") {
        Body(
            WhyNot(
                team.mapIndexed { i, s -> if (i == 5) asked else s }, 5, 86.4, 81.2,
                listOf(
                    Reason("why:win", "Beats their Whimsicott: 2HKO with Draco Meteor (90% to hit), it can't KO back", 0.0, Tone.GOOD),
                    Reason("why:win", "Beats their Rillaboom: 2HKO with Fire Blast, it 2HKOs back, but you move first (Speed 213 vs 113)", 0.0, Tone.GOOD),
                ),
                listOf(Reason("why:lose", "Their Kingambit (its Sucker Punch OHKOs Dragapult; Sylveon took 3 hits)", 0.0, Tone.WARN)),
                "Too fast for your Trick Room",
            ),
        )
    }

    @Test fun onTheTeam() = snap("why_not_on_team") { Body(WhyNot(null, null, 86.4, null, emptyList(), emptyList(), WHY_ON_TEAM)) }
}
