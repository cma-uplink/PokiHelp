package app.pokihelp.feature.update

import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateFailure
import app.pokihelp.core.data.update.UpdateRun
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import app.pokihelp.core.data.update.progressLine
import org.junit.Test

class UpdateDialogStateTest {
    private val release = AppRelease("0.18.0", 1800, "", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0")
    private val ready = UpdateRun.Ready(File("Wardeko-0.18.0.apk"), release)

    @Test fun idleOffersTheUpdate() {
        assertEquals(UpdateDialogState.Offer, updateDialogState(UpdateRun.Idle, canInstall = true))
        assertEquals(UpdateDialogState.Offer, updateDialogState(UpdateRun.Idle, canInstall = false))
    }

    @Test fun downloadingShowsPercentAndProgressLine() {
        val s = updateDialogState(UpdateRun.Downloading(12_400_000, 18_500_000, 768_000), canInstall = true)
        assertEquals(UpdateDialogState.Downloading(67, "67%", "12.4 of 18.5 MB · 8s left"), s)
    }

    @Test fun downloadingWithUnknownSizeHasNoPercent() {
        val s = updateDialogState(UpdateRun.Downloading(3_200_000, -1, 0), canInstall = false)
        assertEquals(UpdateDialogState.Downloading(null, "Downloading…", "3.2 MB"), s)
    }

    @Test fun downloadingStartsAtZero() {
        val s = updateDialogState(UpdateRun.Downloading(0, 18_500_000, 0), canInstall = true)
        assertEquals(UpdateDialogState.Downloading(0, "0%", "0.0 of 18.5 MB"), s)
    }

    @Test fun readyNeedsPermissionFirstWhenAndroidHasNotAllowedIt() {
        assertEquals(UpdateDialogState.NeedsPermission, updateDialogState(ready, canInstall = false))
        assertEquals(UpdateDialogState.Ready, updateDialogState(ready, canInstall = true))
    }

    @Test fun installingAndInstalledBothSayInstalling() {
        assertEquals(UpdateDialogState.Installing, updateDialogState(UpdateRun.Installing, canInstall = true))
        assertEquals(UpdateDialogState.Installing, updateDialogState(UpdateRun.Installed, canInstall = true))
    }

    @Test fun failedCarriesTheReasonAndWhetherTryAgainHelps() {
        assertEquals(
            UpdateDialogState.Failed("The download stopped. Check your connection and try again.", canRetry = true),
            updateDialogState(UpdateRun.Failed(UpdateFailure.Network), canInstall = true),
        )
        assertEquals(
            UpdateDialogState.Failed("This download isn't a genuine Wardeko update", canRetry = true),
            updateDialogState(UpdateRun.Failed(UpdateFailure.HashMismatch), canInstall = true),
        )
        assertEquals(true, (updateDialogState(UpdateRun.Failed(UpdateFailure.InstallFailed("x")), true) as UpdateDialogState.Failed).canRetry)
        // These can never work in the app: the release page is the only way.
        assertEquals(false, (updateDialogState(UpdateRun.Failed(UpdateFailure.NoDownload), true) as UpdateDialogState.Failed).canRetry)
        assertEquals(false, (updateDialogState(UpdateRun.Failed(UpdateFailure.NoChecksum), true) as UpdateDialogState.Failed).canRetry)
    }

    @Test fun oneGoldActionPerState() {
        assertEquals("Update now", goldAction(UpdateDialogState.Offer))
        assertNull(goldAction(UpdateDialogState.Downloading(50, "50%", "")))
        assertEquals("Allow updates", goldAction(UpdateDialogState.NeedsPermission))
        assertEquals("Restart & update", goldAction(UpdateDialogState.Ready))
        assertNull(goldAction(UpdateDialogState.Installing))
        assertEquals("Try again", goldAction(UpdateDialogState.Failed("x", canRetry = true)))
        assertEquals("Release page", goldAction(UpdateDialogState.Failed("x", canRetry = false)))
    }

    @Test fun closingRecordsLaterOnlyBeforeTheDownloadStarts() {
        assertEquals(true, closeRecordsLater(UpdateDialogState.Offer))
        assertEquals(true, closeRecordsLater(UpdateDialogState.Failed("x", true)))
        assertEquals(false, closeRecordsLater(UpdateDialogState.Downloading(5, "5%", "")))
        assertEquals(false, closeRecordsLater(UpdateDialogState.NeedsPermission))
        assertEquals(false, closeRecordsLater(UpdateDialogState.Ready))
        assertEquals(false, closeRecordsLater(UpdateDialogState.Installing))
    }

    @Test fun settledHidesOnlyTheMovingDownload() {
        assertNull(settledState(UpdateDialogState.Downloading(5, "5%", "")))
        assertEquals(UpdateDialogState.Ready, settledState(UpdateDialogState.Ready))
        assertEquals(UpdateDialogState.Offer, settledState(UpdateDialogState.Offer))
    }

    @Test fun progressSamplesAreTheWidestText() {
        // The fitted size holds for real updates (at most 200 MB, at least 1 KB/s): no line is longer than the sample.
        val lines = listOf(
            progressLine(0, 200_000_000, 1_000), progressLine(199_999_999, 200_000_000, 1), progressLine(150_500_000, 199_900_000, 1_000),
            progressLine(3_200_000, -1, 0), "Downloading… " + progressLine(199_900_000, -1, 0),
        )
        for (l in lines) assertTrue(l, l.length <= PROGRESS_SAMPLE.length)
        assertEquals("100%", (updateDialogState(UpdateRun.Downloading(10, 10, 0), true) as UpdateDialogState.Downloading).percentText)
        assertEquals(PERCENT_SAMPLE, "100%")
    }
}
