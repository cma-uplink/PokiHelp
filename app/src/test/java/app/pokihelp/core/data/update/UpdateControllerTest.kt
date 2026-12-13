package app.pokihelp.core.data.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    ) = UpdateController(
        enabled, { onCheck(); result }, download, install, TestScope(StandardTestDispatcher(testScheduler)),
    )

    @Test fun disabledNeverChecks() = runTest {
        var called = false
        val c = controller(enabled = false, onCheck = { called = true })
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        assertTrue(!called)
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

    @Test fun downloadFailureThenRetry() = runTest {
        var fail = true
        val c = controller(download = { _, _ -> if (fail) throw IOException("disk full") else apk })
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
        assertEquals(UpdateState.Failed(release, "Download failed: disk full"), c.state.value)
        fail = false
        c.startUpdate(); advanceUntilIdle()
        assertEquals(UpdateState.Installing(release), c.state.value)
    }

    @Test fun failedCheckOnlyShownWhenForced() = runTest {
        val c = controller(result = AppUpdateResult.Failed)
        c.check(force = false); advanceUntilIdle()
        assertEquals(UpdateState.Idle, c.state.value)
        c.check(force = true); advanceUntilIdle()
        assertEquals(UpdateState.Failed(null, "Couldn't check for updates"), c.state.value)
    }

    @Test fun installFailedKeepsRelease() = runTest {
        val c = controller()
        c.check(); advanceUntilIdle(); c.startUpdate(); advanceUntilIdle()
        c.installFailed("Install blocked")
        assertEquals(UpdateState.Failed(release, "Install blocked"), c.state.value)
    }
}
