package app.pokihelp.screenshots

import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import app.pokihelp.feature.builder.BuildTrouble
import app.pokihelp.core.domain.builder.DefaultTeamBuilder
import app.pokihelp.core.domain.builder.builderChoose
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.SurprisePlan
import app.pokihelp.feature.builder.BuildContent
import app.pokihelp.feature.builder.BuildUi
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

    @Test fun choose() = shot("build_choose") { BuildUi(styles = styles) }
    @Test fun set() = shot("build_set") { step(BuildStep.SET) }
    @Test fun speed() = shot("build_speed") { step(BuildStep.SPEED) }
    @Test fun stops() = shot("build_stops") { step(BuildStep.STOPS) }
    @Test fun help() = shot("build_help") { step(BuildStep.HELP) }
    @Test fun support() = shot("build_support") { step(BuildStep.SUPPORT) }
    @Test fun gaps() = shot("build_gaps") { step(BuildStep.GAPS) }
    @Test fun finish() = shot("build_finish") { step(BuildStep.FINISH, full = true) }
    @Test fun finished() = shot("build_finished") { step(BuildStep.HELP).copy(finished = teams) }
    @Test fun surprise() = shot("build_surprise") { step(BuildStep.HELP).copy(finished = teams, shown = 2) }
    @Config(qualifiers = "w320dp-h2400dp-mdpi") @Test fun surpriseTight() = tight("build_surprise_tight") { step(BuildStep.HELP).copy(finished = teams, shown = 2) }
    @Test fun progress() = shot("build_progress") { step(BuildStep.HELP).copy(progress = BuilderProgress(0.4f, "Trying Swampert")) }

    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun setTight() = tight("build_set_tight") { step(BuildStep.SET) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun speedTight() = tight("build_speed_tight") { step(BuildStep.SPEED) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun stopsTight() = tight("build_stops_tight") { step(BuildStep.STOPS) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun finishedTight() = tight("build_finished_tight") { step(BuildStep.HELP).copy(finished = teams) }

    @Config(qualifiers = "w800dp-h1280dp-mdpi") @Test fun finishedTablet() { assumeTrue(look == Look.LIGHT); shot("build_finished_tablet") { step(BuildStep.HELP).copy(finished = teams) } }
    @Config(qualifiers = "w800dp-h360dp-land-mdpi") @Test fun setLandscape() { assumeTrue(look == Look.LIGHT); shot("build_set_landscape") { step(BuildStep.SET) } }

    private val styles = BuilderStyle.entries - BuilderStyle.BOTH - BuilderStyle.PERISH_SONG
    private fun limits() = BuildUi(styles = styles, style = BuilderStyle.TAILWIND, ownedOnly = true, exclude = setOf("incineroar"), disliked = setOf("incineroar"))
    @Test fun chooseLimits() {
        show { BuildContent(limits(), data) }
        snapNow("build_choose_limits")
    }
    @Test fun strongTeam() = shot("build_strong") { BuildUi(finished = teams, styles = styles) }
    @Test fun strongProgress() = shot("build_strong_progress") { BuildUi(progress = BuilderProgress(0.4f, "Trying Swampert"), styles = styles) }
    @Test fun strongFailed() = shot("build_strong_failed") { BuildUi(trouble = BuildTrouble.FINISH, styles = styles) }
    @Config(qualifiers = "w320dp-h900dp-mdpi") @Test fun chooseTight() = tight("build_choose_tight") { BuildUi(styles = styles) }
    @Config(qualifiers = "w320dp-h1800dp-mdpi") @Test fun helpTight() = tight("build_help_tight") { step(BuildStep.HELP) }
    @Config(qualifiers = "w800dp-h360dp-land-mdpi") @Test fun chooseLandscape() { assumeTrue(look == Look.LIGHT); shot("build_choose_landscape") { BuildUi(styles = styles) } }

    companion object {
        private val data get() = MetaBrainFixture.brain.data
        /** With all the time it wants: a picture must not depend on how busy the PC is. */
        private val builder by lazy { DefaultTeamBuilder(MetaBrainFixture.brain, chooses = { b, r, place, cancel -> builderChoose(b, r, place, 600_000L, cancel) }) }
        private val six = listOf(TeamSlot("pinsir", item = "pinsirite", moves = listOf("thrash", "quickattack", null, null), keep = setOf(0, 1), locks = SlotLocks(pokemon = true))) + List(TEAM_SIZE - 1) { TeamSlot() }
        private fun ask(slots: List<TeamSlot>) = BuilderRequest(BuilderTask.AROUND, slots, "pinsir", style = BuilderStyle.TAILWIND)
        /** Teams written down here, with their real scores: the search stops by the clock, so its teams may differ from run to run. */
        private val teams: FinishedTeams by lazy {
            val pinsir = builder.step(ask(six), BuildStep.SET).slots[0]
            fun team(plays: String, differs: String?, vararg ids: String) = (listOf(pinsir) + MetaBrainFixture.usualTeam(*ids)).let {
                FinishedTeam(it, builder.scoreOf(it, emptyList()), plays, differs, listOf("Has an answer to 18 of the top 20, one against one", "Mega Pinsir beats the most: 13"), listOf("Sylveon: only Gholdengo beats it"))
            }
            FinishedTeams(
                listOf(
                    team("Tailwind: start with Whimsicott and Incineroar", null, "whimsicott", "incineroar", "gholdengo", "garchomp", "milotic"),
                    team("Balance: start with Sneasler and Farigiraf", "Balance instead of Tailwind, with Sneasler, Farigiraf and Kingambit", "sneasler", "farigiraf", "kingambit", "garchomp", "milotic"),
                    // The plan's words are the engine's own for a Bulldoze into a Weakness Policy under Trick Room.
                    team("Trick Room: start with Farigiraf and Tyranitar", "Trick Room instead of Tailwind, with Farigiraf, Tyranitar and Excadrill", "farigiraf", "tyranitar", "excadrill", "incineroar", "milotic").copy(
                        surprise = SurprisePlan(
                            listOf("Farigiraf sets Trick Room", "Bulldoze from Farigiraf sets off Tyranitar's Weakness Policy (+2 Attack, +2 Sp. Atk, −1 Speed)", "Tyranitar sweeps: it beats 15 of the top 20, not 9"),
                            listOf("Tyranitar loses about 18% of its HP to its own partner", "It takes Farigiraf's turn"),
                            listOf("A Taunt on Farigiraf, though not a Prankster one", "A knockout on Tyranitar before it moves", "Knock Off, which takes its Weakness Policy, and Haze", "Their own Trick Room, or Protect until it ends"),
                        ),
                    ),
                ),
                "No third team is about as good and plays differently.", timedOut = true,
            )
        }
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
