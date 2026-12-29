package app.pokihelp.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.feature.builder.BuildContent
import app.pokihelp.feature.builder.BuildUi
import app.pokihelp.feature.builder.OwnBody
import app.pokihelp.feature.builder.StandInBuilder
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** Building around Mega Pinsir with Thrash and Quick Attack locked, on real numbers against the top 20: each step, the finished teams, the edges. */
@Config(qualifiers = "w393dp-h1400dp-mdpi")
class BuildScreenshotTest(look: Look) : ScreenshotTest(look) {
    private fun shot(name: String, ui: () -> BuildUi) { assumeTrue(look != Look.LARGE); val u = ui(); snap(name) { BuildContent(u, data) } }

    /** Font 2.0 on the narrowest phone, once. */
    private fun tight(name: String, ui: () -> BuildUi) {
        assumeTrue(look == Look.LARGE)
        val u = ui()
        snap(name) { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) { Surface(Modifier.fillMaxSize()) { BuildContent(u, data) } } }
    }

    @Test fun choose() = shot("build_choose") { BuildUi() }
    @Test fun set() = shot("build_set") { step(BuildStep.SET) }
    @Test fun speed() = shot("build_speed") { step(BuildStep.SPEED) }
    @Test fun stops() = shot("build_stops") { step(BuildStep.STOPS) }
    @Test fun help() = shot("build_help") { step(BuildStep.HELP) }
    @Test fun support() = shot("build_support") { step(BuildStep.SUPPORT) }
    @Test fun gaps() = shot("build_gaps") { step(BuildStep.GAPS) }
    @Test fun finish() = shot("build_finish") { step(BuildStep.FINISH, full = true) }
    @Test fun finished() = shot("build_finished") { step(BuildStep.HELP).copy(finished = teams) }
    @Test fun progress() = shot("build_progress") { step(BuildStep.HELP).copy(progress = BuilderProgress(0.4f, "Trying Swampert")) }

    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun setTight() = tight("build_set_tight") { step(BuildStep.SET) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun speedTight() = tight("build_speed_tight") { step(BuildStep.SPEED) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun stopsTight() = tight("build_stops_tight") { step(BuildStep.STOPS) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun finishedTight() = tight("build_finished_tight") { step(BuildStep.HELP).copy(finished = teams) }

    @Config(qualifiers = "w800dp-h1280dp-mdpi") @Test fun finishedTablet() { assumeTrue(look == Look.LIGHT); shot("build_finished_tablet") { step(BuildStep.HELP).copy(finished = teams) } }
    @Config(qualifiers = "w800dp-h360dp-land-mdpi") @Test fun setLandscape() { assumeTrue(look == Look.LIGHT); shot("build_set_landscape") { step(BuildStep.SET) } }

    @Test fun own() = snap("build_own") {
        PixelDialogSurface { OwnBody(OwnVerdict("garchomp", OwnFit.RISKY, listOf(Reason("a", "Takes Rock attacks for Pinsir", tone = Tone.GOOD)), listOf(Reason("b", "Its Earthquake hits its partner too", tone = Tone.WARN)), 1, six, -2.0), data, {}, {}) }
    }

    companion object {
        private val data get() = MetaBrainFixture.brain.data
        private val builder by lazy { StandInBuilder(MetaBrainFixture.brain) }
        private val six = listOf(TeamSlot("pinsir", item = "pinsirite", moves = listOf("thrash", "quickattack", null, null), keep = setOf(0, 1), locks = SlotLocks(pokemon = true))) + List(TEAM_SIZE - 1) { TeamSlot() }
        private fun ask(slots: List<TeamSlot>) = BuilderRequest(BuilderTask.AROUND, slots, "pinsir", style = BuilderStyle.TAILWIND)
        private val teams: FinishedTeams by lazy { builder.finish(ask(six)) }
        private val uis = HashMap<Pair<BuildStep, Boolean>, BuildUi>()

        private fun step(step: BuildStep, full: Boolean = false): BuildUi = synchronized(uis) {
            uis.getOrPut(step to full) {
                val slots = if (full) teams.teams.first().slots else builder.step(ask(six), BuildStep.SET).slots
                val v = builder.step(ask(slots), step)
                BuildUi("pinsirmega", v.slots, step, step, BuilderStyle.TAILWIND, view = v, score = if (full) builder.scoreOf(v.slots, emptyList()) else null)
            }
        }
    }
}
