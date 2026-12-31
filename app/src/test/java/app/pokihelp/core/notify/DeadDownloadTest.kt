package app.pokihelp.core.notify

import android.Manifest
import android.app.Application
import app.pokihelp.TestApp
import android.app.NotificationManager
import android.content.Context
import app.pokihelp.core.data.update.DownloadNote
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The download notification an app that was closed left behind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApp::class)
class DeadDownloadTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val shown get() = app.getSystemService(NotificationManager::class.java).activeNotifications.size
    private fun post(running: Boolean) = Notifier.postDownload(app as Context, DownloadNote("Downloading 0.51.0", "2.9 MB", 63, running), Notifier.tapIntent(app, null))

    @Before fun allow() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun aRunningOneGoesAtAppStart() {
        post(running = true); assertEquals(1, shown)
        Notifier.dropDeadDownload(app); assertEquals(0, shown)
    }

    @Test fun oneThatSaysHowItEndedStays() {
        post(running = false)
        Notifier.dropDeadDownload(app); assertEquals(1, shown)
    }
}
