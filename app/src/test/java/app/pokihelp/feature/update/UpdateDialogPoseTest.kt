package app.pokihelp.feature.update

import app.pokihelp.core.designsystem.art.BittoPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** One mascot at a time: while the scout walks the download bar, or stands at its end, the header draws none. */
class UpdateDialogPoseTest {
    @Test fun noHeaderMascotWhileTheWalkerShows() {
        assertNull(poseFor(null))
        assertNull(poseFor(UpdateDialogState.Downloading(40, "40%", "2.0 of 5.0 MB")))
        assertNull(poseFor(UpdateDialogState.Ready))
    }

    @Test fun otherStatesKeepTheirPose() {
        assertEquals(BittoPose.Wave, poseFor(UpdateDialogState.Offer))
        assertEquals(BittoPose.Determined, poseFor(UpdateDialogState.Installing))
    }
}
