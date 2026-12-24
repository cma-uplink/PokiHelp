package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.loadProblemPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Spec item 21: Offline with no network, Error with one, Searching while a retry runs; the button says Try again. */
class LoadProblemTest {
    @Test fun poseFollowsTheNetworkAndTheRetry() {
        assertEquals(BittoPose.Offline, loadProblemPose(online = false, checking = false))
        assertEquals(BittoPose.Error, loadProblemPose(online = true, checking = false))
        assertEquals(BittoPose.Searching, loadProblemPose(online = false, checking = true))
        assertEquals(BittoPose.Searching, loadProblemPose(online = true, checking = true))
    }

    @Test fun wordsMatchThePose() {
        assertEquals(LoadProblemView(BittoPose.Offline, OFFLINE_TITLE, OFFLINE_BODY), loadProblemView(online = false, checking = false))
        assertEquals(LoadProblemView(BittoPose.Error, LOAD_TITLE, LOAD_BODY), loadProblemView(online = true, checking = false))
        assertEquals(BittoPose.Searching, loadProblemView(online = true, checking = true).pose)
        assertEquals(CHECKING_TITLE, loadProblemView(online = false, checking = true).title)
    }

    @Test fun bodiesPointAtTheRightButton() {
        assertTrue(TRY_AGAIN in OFFLINE_BODY)
        assertFalse("Check now" in LOAD_BODY || "Check now" in OFFLINE_BODY)
    }

    @Test fun everyMetaLoadProblemGoesThroughTheOneBlock() {
        val dir = File("src/main/java/app/pokihelp/feature/meta")
        val raw = dir.walkTopDown().filter { it.extension == "kt" }.filter { "BittoPose.Error, LOAD_TITLE" in it.readText() }.map { it.name }.toList()
        assertTrue("use MetaLoadProblem: $raw", raw.isEmpty())
        val screen = File(dir, "MetaScreen.kt").readText()
        assertTrue("PixelButton(TRY_AGAIN, onCheck" in screen)
        assertTrue("PixelProgressBar(null" in screen)
    }
}
