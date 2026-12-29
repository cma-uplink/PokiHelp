package app.pokihelp.screenshots

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.feature.teams.brainui.GuidedContent
import app.pokihelp.feature.teams.brainui.GuidedUi
import app.pokihelp.feature.teams.brainui.guidedStepContent
import org.junit.Test

/** The step-by-step build (guided spec G1) on the worked check, a Mega Camerupt anchor against the top 20: each step, then the full team. */
class GuidedScreenshotTest(look: Look) : ScreenshotTest(look) {
    private fun shot(name: String, step: GuidedStep, team: List<TeamSlot>) = snap(name) {
        GuidedContent(ui(step, team), MetaBrainFixture.brain.data)
    }

    @Test fun anchor() = shot("guided_anchor", GuidedStep.ANCHOR, start)

    @Test fun covers() = shot("guided_covers", GuidedStep.COVERS, start)

    @Test fun weak() = shot("guided_weak", GuidedStep.WEAK, start)

    @Test fun mode() = shot("guided_mode", GuidedStep.MODE, partial)

    @Test fun fill() = shot("guided_fill", GuidedStep.FILL, partial)

    @Test fun fillFull() = shot("guided_fill_full", GuidedStep.FILL, full)

    companion object {
        private val g by lazy { GuidedBuild(MetaBrainFixture.brain) }
        private val start by lazy { pad(listOf(g.anchorSlot("cameruptmega")!!)) }
        /** The anchor with its first switch-in and its first Trick Room setter, as a player would take them. */
        private val partial by lazy {
            val switchIn = g.picks(start, GuidedLane.SWITCH_IN).first().candidate.slot
            val two = pad(listOf(start[0], switchIn))
            pad(listOf(start[0], switchIn, g.picks(two, GuidedLane.SPEED).first().candidate.slot))
        }
        private val full by lazy { g.autoRest(partial)!! }
        private val uis = HashMap<Pair<GuidedStep, List<TeamSlot>>, GuidedUi>()

        private fun pad(slots: List<TeamSlot>) = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

        private fun ui(step: GuidedStep, team: List<TeamSlot>): GuidedUi = synchronized(uis) {
            uis.getOrPut(step to team) {
                val done = step == GuidedStep.FILL && team.all { it.speciesId != null }
                GuidedUi(step, GuidedStep.FILL, done, "cameruptmega", team, guidedStepContent(g, step, team, complete = done))
            }
        }
    }
}
