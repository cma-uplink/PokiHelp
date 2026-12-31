package app.pokihelp.screenshots

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.crash.CrashLogStore
import app.pokihelp.core.crash.CrashNoticeHost
import app.pokihelp.core.crash.CrashNoticeState
import app.pokihelp.core.crash.crashDir
import app.pokihelp.core.crash.updateDialogMayOpen
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The crash pop-up host on Robolectric (with the screenshot tests, which bring Robolectric in): it reports Checking, then
 * Showing while the pop-up is open, and Done once it closes, so the update dialog (which waits for Done) never opens over it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApp::class)
class CrashNoticeOrderTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val states = mutableListOf<CrashNoticeState>()

    @Before fun noLogs() = CrashLogStore(crashDir(context)).clear()

    private fun host() = compose.setContent { PokiHelpTheme { CrashNoticeHost({}) { states += it } } }

    @Test fun withACrashLogTheUpdateDialogWaitsUntilThePopUpCloses() {
        CrashLogStore(crashDir(context)).write("Crash log\n\njava.lang.IllegalStateException: boom\n", 1_000L)
        host()
        compose.waitUntil(10_000) { states.lastOrNull() == CrashNoticeState.SHOWING }
        assertFalse(updateDialogMayOpen(states.last()))
        compose.onNodeWithText("Not now").performClick()
        compose.waitUntil(10_000) { states.lastOrNull() == CrashNoticeState.DONE }
        assertTrue(updateDialogMayOpen(states.last()))
        assertEquals(listOf(CrashNoticeState.SHOWING, CrashNoticeState.DONE), states)
    }

    @Test fun withNoCrashLogTheUpdateDialogMayOpenRightAway() {
        host()
        compose.waitUntil(10_000) { states.isNotEmpty() }
        assertEquals(listOf(CrashNoticeState.DONE), states)
    }
}
