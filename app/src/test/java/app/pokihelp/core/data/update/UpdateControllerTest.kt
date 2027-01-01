package app.pokihelp.core.data.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateControllerTest {
    private val page = "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0"
    private val release = AppRelease("0.3.0", 300, "notes", page)

    private fun TestScope.controller(
        enabled: Boolean = true,
        result: AppUpdateResult = AppUpdateResult.Available(release),
        onCheck: () -> Unit = {},
    ) = UpdateController(enabled, { onCheck(); result }, TestScope(StandardTestDispatcher(testScheduler)))

    @Test fun disabledNeverChecks() = runTest {
        var called = false
        val c = controller(enabled = false, onCheck = { called = true })
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        assertFalse(called)
    }

    @Test fun newerReleaseGivesItsDownloadPage() = runTest {
        val c = controller()
        c.check(); advanceUntilIdle()
        assertEquals(page, (c.state.value as UpdateState.Available).release.pageUrl)
    }

    @Test fun failedCheckOnlyShownWhenForced() = runTest {
        val c = controller(result = AppUpdateResult.Failed)
        c.check(force = false); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Failed("Couldn't check for updates"), c.state.value)
    }

    @Test fun upToDateOnlyShownWhenForced() = runTest {
        val c = controller(result = AppUpdateResult.UpToDate)
        c.check(force = false); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.UpToDate, c.state.value)
    }

    @Test fun oneCheckAtATime() = runTest {
        var calls = 0
        val c = controller(onCheck = { calls++ })
        c.check(); c.check(force = true); advanceUntilIdle()
        assertEquals(1, calls)
    }

    /** 0.76.1: coming back to the app asks again, but not each time, and a failed answer takes nothing away. */
    @Test fun comingBackAsksAgainAtMostEveryQuarterHour() = runTest {
        var calls = 0
        var time = 1_000_000L
        var answer: AppUpdateResult = AppUpdateResult.UpToDate
        val c = UpdateController(true, { calls++; answer }, TestScope(StandardTestDispatcher(testScheduler)), now = { time })
        c.check(force = true); advanceUntilIdle()
        c.recheck(); advanceUntilIdle()
        assertEquals(1, calls)
        time += UpdateController.RECHECK_MS
        answer = AppUpdateResult.Available(release)
        c.recheck(); advanceUntilIdle()
        assertEquals(UpdateState.Available(release), c.state.value)
        time += UpdateController.RECHECK_MS
        answer = AppUpdateResult.Failed
        c.recheck(); advanceUntilIdle()
        assertEquals(3, calls)
        assertEquals(UpdateState.Available(release), c.state.value)
    }

    @Test fun dismissHidesTheCard() = runTest {
        val c = controller()
        c.check(); advanceUntilIdle()
        c.dismiss()
        assertEquals(UpdateState.Idle, c.state.value)
    }
}
