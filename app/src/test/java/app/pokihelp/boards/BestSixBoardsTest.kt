package app.pokihelp.boards

import android.os.Looper
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.BestSixPage
import app.pokihelp.feature.teams.brainui.BestSixSession
import app.pokihelp.feature.teams.brainui.BestSixState
import app.pokihelp.feature.teams.brainui.teamSpeciesOf
import app.pokihelp.feature.teams.brainui.topUsageIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** Best 6 (B6 to B9) and Build around (B10): the real page on the real search, with the fixture data. */
class BestSixBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val data = f.data
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @After fun stop() = scope.cancel()

    private fun session(brain: TeamBrain = f.brain, owned: List<String> = OWNED, anchor: String? = null) = BestSixSession(
        scope, flowOf(brain), flowOf(CollectionState(owned.map { OwnedEntry(it, emptyList()) })), TeamsStore(MemoryPrefsStore()), initialAnchor = anchor,
        nameOf = { displayName(data, it) }, usageIds = flowOf(topUsageIds(f.usage.doubles, { teamSpeciesOf(data, it) })), baseOf = { teamSpeciesOf(data, it) },
    )

    private fun page(s: BestSixSession, bars: Boolean = true, rail: Boolean = false, around: String? = null) = show {
        TeamsSubPage(bars, rail) { BestSixPage(s, data, around, "Smogon", 20, {}, BattleFormat.DOUBLES, {}, {}, {}) }
    }

    /** Waits for work that ends on the main thread: the looper runs between two looks. */
    private fun wait(what: () -> Boolean) = compose.waitUntil(60_000) { shadowOf(Looper.getMainLooper()).idle(); what() }
    private fun there(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    /** The page after a finished build from every Pokémon. */
    private fun built(s: BestSixSession = session().apply { setOwnedOnly(false) }, bars: Boolean = true, rail: Boolean = false): BestSixSession {
        page(s, bars, rail)
        wait { s.topUsage.value.isNotEmpty() }
        s.build()
        wait { s.state.value is BestSixState.Done }
        // Its row gets a count, or goes, once the matchups are worked out.
        wait { compose.onAllNodesWithText("Watch out for").fetchSemanticsNodes().all { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].size > 1 } }
        return s
    }

    /** The engine as it is, but its search stands still at 60%. */
    private class Paused(private val real: TeamBrain) : TeamBrain by real {
        override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
            onProgress(0.6f)
            while (true) { checkCancel(); Thread.sleep(5) }
        }
    }

    /** The engine as it is, for a search whose best team is the safest and the most different one too. */
    private class OneTeam(private val real: TeamBrain) : TeamBrain by real {
        override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit) = real.bestSix(options, checkCancel, onProgress).copy(alternatives = emptyList())
    }

    private fun setup() {
        val s = session().apply { toggleMustHave("pelipper"); toggleLeaveOut("incineroar"); toggleLeaveOut("garchomp") }
        page(s)
        wait { there("Skip the 10 most used") }
        save()
    }
    @Test @Board("B6-best6-setup") fun setupPage() = setup()
    @Test @Board("B6-best6-setup-font-1.3") fun setupLarge() = setup()
    @Test @Board("B6a-best6-setup-none-owned") fun noneOwned() { page(session(owned = emptyList())); wait { there("You have not marked") }; save() }

    @Test @Board("B7-best6-working") fun working() {
        val s = session(Paused(f.brain)).apply { toggleMustHave("pelipper") }
        page(s)
        compose.mainClock.autoAdvance = false // the dots never stand still
        s.build()
        wait { s.state.value == BestSixState.Running(0.6f) }
        repeat(3) { shadowOf(Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeByFrame() }
        save()
    }

    @Test @Board("B8-best6-result") fun result() { built(); save() }
    @Test @Board("B8-best6-result-font-1.3") fun resultLarge() { built(); save() }
    @Test @Board("B8-best6-result-tablet") fun resultTablet() { built(rail = true); save() }
    @Test @Board("B8a-best6-result-safest") fun safest() { built(); compose.onNodeWithText("Safest", useUnmergedTree = true).performClick(); save() }
    @Test @Board("B8b-best6-result-same") fun same() { built(session(OneTeam(f.brain)).apply { setOwnedOnly(false) }, bars = false); save() }
    @Test @Board("B8c-best6-result-saved", height = 640) fun saved() {
        built()
        compose.onNodeWithText("Save team").performClick()
        wait { there("Saved as") }
        save()
    }
    @Test @Board("B8d-best6-result-other-picks", height = 800) fun otherPicks() {
        built()
        compose.onAllNodesWithText("Other picks", useUnmergedTree = true).onFirst().performScrollTo().performClick()
        wait { there("Swap in") }
        compose.onAllNodesWithText("Swap in").onFirst().performScrollTo()
        save()
    }
    @Test @Board("B9-best6-without") fun without() { built(bars = false); compose.onNodeWithText("Without…").performScrollTo().performClick(); tick(); save() }
    @Test @Board("B9a-best6-keep") fun keep() { built(bars = false); compose.onNodeWithText("Keep…").performScrollTo().performClick(); tick(); save() }

    /** Ticks the first of the six in the pop-up. */
    private fun tick() = compose.onAllNodes(androidx.compose.ui.test.isToggleable()).onFirst().performClick()

    private fun around(role: AnchorRole?, choose: String) {
        val s = session(anchor = choose)
        page(s, around = choose)
        role?.let(s::setRole)
        wait { s.brief.value != null && s.profile.value != null && (role != AnchorRole.SUPPORT || s.roleWarning.value != null) }
        save()
    }
    @Test @Board("B10-build-around") fun buildAround() = around(AnchorRole.SUPPORT, "kingambit")
    @Test @Board("B10-build-around", extra = "font", font = 1.3f, width = 360) fun buildAroundLarge() = around(AnchorRole.SUPPORT, "kingambit")
    @Test @Board("B6-best6-setup", extra = "narrow", width = 320, height = 640, font = 1.3f) fun setupNarrow() = setup()
    @Test @Board("B8-best6-result", extra = "narrow", width = 320, font = 1.3f) fun resultNarrow() { built(); save() }

    private companion object {
        /** My Pokémon on these boards. */
        val OWNED = listOf("pelipper", "archaludon", "basculegion", "farigiraf", "rillaboom", "milotic", "politoed", "garchomp", "whimsicott", "amoonguss", "indeedeef", "sinistcha")
    }
}
