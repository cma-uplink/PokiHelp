package app.pokihelp.core.data.update

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateControllerTest {
    private val release = AppRelease("0.3.0", 300, "notes", RELEASE_DOWNLOAD_PREFIX + "v0.3.0/a.apk", 10, null)
    private val apk = File("a.apk")

    private fun TestScope.controller(
        enabled: Boolean = true,
        result: AppUpdateResult = AppUpdateResult.Available(release),
        download: suspend (AppRelease, (Float) -> Unit) -> File = { _, p -> p(0.5f); apk },
        install: (File) -> Unit = {},
        onCheck: () -> Unit = {},
    ): UpdateController {
        val d = StandardTestDispatcher(testScheduler)
        return UpdateController(enabled, { onCheck(); result }, download, install, TestScope(d), d)
    }

    private suspend fun TestScope.installing(c: UpdateController) {
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
    }

    @Test fun disabledNeverChecks() = runTest {
        var called = false
        val c = controller(enabled = false, onCheck = { called = true })
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        assertFalse(called)
    }

    @Test fun availableThenDownloadThenInstall() = runTest {
        var installed: File? = null
        val c = controller(install = { installed = it })
        c.check(); advanceUntilIdle()
        assertEquals(UpdateState.Available(release), c.state.value)
        c.startUpdate()
        assertEquals(UpdateState.Downloading(release, 0f), c.state.value)
        advanceUntilIdle()
        assertEquals(UpdateState.Installing(release), c.state.value)
        assertEquals(apk, installed)
    }

    @Test fun progressIsObserved() = runTest {
        val gate = CompletableDeferred<Unit>()
        val c = controller(download = { _, p -> p(0.5f); gate.await(); apk })
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
        assertEquals(UpdateState.Downloading(release, 0.5f), c.state.value)
        gate.complete(Unit); advanceUntilIdle()
        assertEquals(UpdateState.Installing(release), c.state.value)
    }

    @Test fun downloadFailureThenRetry() = runTest {
        var fail = true
        val c = controller(download = { _, _ -> if (fail) throw IOException("disk full") else apk })
        installing(c)
        assertEquals(UpdateState.Failed(release, "Download failed: disk full"), c.state.value)
        fail = false
        c.startUpdate(); advanceUntilIdle()
        assertEquals(UpdateState.Installing(release), c.state.value)
    }

    @Test fun installThrowingSaysInstallFailed() = runTest {
        val c = controller(install = { throw IOException("no space") })
        installing(c)
        assertEquals(UpdateState.Failed(release, "Install failed: no space"), c.state.value)
    }

    @Test fun failedCheckOnlyShownWhenForced() = runTest {
        val c = controller(result = AppUpdateResult.Failed)
        c.check(force = false); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Failed(null, "Couldn't check for updates"), c.state.value)
    }

    @Test fun upToDateOnlyShownWhenForced() = runTest {
        val c = controller(result = AppUpdateResult.UpToDate)
        c.check(force = false); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.UpToDate, c.state.value)
    }

    @Test fun installFailedKeepsRelease() = runTest {
        val c = controller()
        installing(c)
        c.installFailed("Install blocked")
        assertEquals(UpdateState.Failed(release, "Install blocked"), c.state.value)
    }

    @Test fun confirmRunsActionThenInstalling() = runTest {
        var ran = false
        val c = controller()
        installing(c)
        c.awaitConfirmation { ran = true }
        assertEquals(UpdateState.AwaitingConfirmation(release), c.state.value)
        assertFalse(ran)
        c.check(); advanceUntilIdle() // blocked while awaiting
        assertEquals(UpdateState.AwaitingConfirmation(release), c.state.value)
        c.startUpdate()
        assertTrue(ran)
        assertEquals(UpdateState.Installing(release), c.state.value)
    }

    @Test fun confirmActionThrowingFails() = runTest {
        val c = controller()
        installing(c)
        c.awaitConfirmation { throw IllegalStateException("blocked") }
        c.confirmInstall()
        assertEquals(UpdateState.Failed(release, "Couldn't open the installer"), c.state.value)
    }

    @Test fun dismissDuringDownloadCancels() = runTest {
        var installed = false
        val gate = CompletableDeferred<Unit>()
        val c = controller(download = { _, _ -> gate.await(); apk }, install = { installed = true })
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
        c.dismiss()
        gate.complete(Unit); advanceUntilIdle()
        assertFalse(installed)
        assertEquals(UpdateState.Idle, c.state.value)
    }

    @Test fun lateProgressAfterDismissIsIgnored() = runTest {
        var report: (Float) -> Unit = {}
        val gate = CompletableDeferred<Unit>()
        val c = controller(download = { _, p -> report = p; gate.await(); apk })
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
        c.dismiss()
        report(0.7f)
        assertEquals(UpdateState.Idle, c.state.value)
    }

    @Test fun installFailedFromIdleStaysIdle() = runTest {
        val c = controller()
        c.installFailed("late")
        assertEquals(UpdateState.Idle, c.state.value)
    }

    @Test fun awaitConfirmationWaitsForConfirm() = runTest {
        var ran = false
        val c = controller()
        installing(c)
        c.awaitConfirmation { ran = true }
        advanceUntilIdle()
        assertEquals(UpdateState.AwaitingConfirmation(release), c.state.value)
        assertFalse(ran)
        c.confirmInstall()
        assertTrue(ran)
        assertEquals(UpdateState.Installing(release), c.state.value)
    }
}
