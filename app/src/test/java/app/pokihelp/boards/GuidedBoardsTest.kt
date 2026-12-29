package app.pokihelp.boards

import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.GuidedActions
import app.pokihelp.feature.teams.brainui.GuidedBuildViewModel
import app.pokihelp.feature.teams.brainui.GuidedContent
import app.pokihelp.feature.teams.brainui.GuidedHelp
import app.pokihelp.feature.teams.brainui.STEP_BY_STEP
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** Step by step (B12): the real page on the real view model and engine, walked to the step a board shows. It has no tab bar. */
class GuidedBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val data = f.data
    private var made: GuidedBuildViewModel? = null
    @After fun stop() { made?.viewModelScope?.cancel() }

    private fun open(anchor: String?): GuidedBuildViewModel {
        val vm = GuidedBuildViewModel(flowOf(f.brain), TeamsStore(MemoryPrefsStore()), initialAnchor = anchor, nameOf = { displayName(data, it) })
        made = vm
        show {
            TeamsSubPage(bars = false) {
                val ui by vm.ui.collectAsState()
                TitleInTopBar(STEP_BY_STEP)
                HelpInTopBar(GuidedHelp)
                GuidedContent(
                    ui, data, usage = { BestUsage(f.usage.doubles, f.usage.label) },
                    act = GuidedActions(vm::setAnchor, vm::startOver, vm::setRole, vm::goTo, vm::add, vm::remove, vm::remove, vm::autoRest, { vm.next() }, vm::cancel, vm::startOver, { vm.save {} }),
                )
            }
        }
        ready(vm)
        return vm
    }

    /** Waits for work that ends on the main thread: the looper runs between two looks. */
    private fun wait(what: () -> Boolean) = compose.waitUntil(60_000) { shadowOf(Looper.getMainLooper()).idle(); what() }
    private fun ready(vm: GuidedBuildViewModel) = wait { vm.ui.value.let { !it.loading && it.progress == null } }

    /** The page on [step]; [adds]: the first pick of the first lane that has one is added on the way, once per step. */
    private fun at(step: GuidedStep, anchor: String = ANCHOR, adds: Boolean = true): GuidedBuildViewModel {
        val vm = open(anchor)
        while (vm.ui.value.step != step) {
            if (adds) vm.ui.value.content.lanes.flatMap { it.picks }.firstOrNull()?.let(vm::add)
            vm.next()
            ready(vm)
        }
        return vm
    }

    @Test @Board("B12a-steps-start") fun start() { open(null); save() }
    @Test @Board("B12b-steps-anchor") fun anchor() { open(ANCHOR); save() }
    @Test @Board("B12c-steps-covers") fun covers() { at(GuidedStep.COVERS); save() }
    @Test @Board("B12d-steps-weak") fun weak() { at(GuidedStep.WEAK); save() }
    @Test @Board("B12e-steps-mode") fun mode() { at(GuidedStep.MODE, "torkoal"); save() }
    @Test @Board("B12e-steps-mode-font-1.3") fun modeLarge() { at(GuidedStep.MODE, "torkoal"); save() }
    @Test @Board("B12f-steps-fill") fun fill() { at(GuidedStep.FILL); save() }
    @Test @Board("B12g-steps-complete") fun complete() { val vm = at(GuidedStep.FILL); vm.autoRest(); ready(vm); wait { vm.ui.value.complete }; ready(vm); save() }
    @Test @Board("B12h-steps-added", height = 640) fun added() {
        val vm = at(GuidedStep.WEAK, adds = false)
        vm.add(vm.ui.value.content.lanes.flatMap { it.picks }.first())
        compose.waitForIdle()
        compose.onAllNodesWithText("Add", useUnmergedTree = true).onFirst().performScrollTo()
        save()
    }
    @Test @Board("B12i-steps-filling") fun filling() {
        val vm = at(GuidedStep.FILL)
        compose.mainClock.autoAdvance = false
        show60(vm)
    }

    /** Auto the rest while it runs: the picture is taken on the first progress it reports. */
    private fun show60(vm: GuidedBuildViewModel) {
        vm.autoRest()
        wait { (vm.ui.value.progress ?: 0f) > 0.05f }
        compose.mainClock.advanceTimeByFrame()
        save()
    }

    @Test @Board("B12e-steps-mode", extra = "narrow", width = 320, font = 1.3f) fun modeNarrow() { at(GuidedStep.MODE, "torkoal"); save() }

    private companion object { const val ANCHOR = "garchomp" }
}
