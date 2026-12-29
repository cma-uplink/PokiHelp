package app.pokihelp.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.debug.A9_PARTS
import app.pokihelp.debug.GalleryPart
import app.pokihelp.debug.PartBox
import app.pokihelp.debug.SMALL_PARTS
import app.pokihelp.debug.STATE_PARTS
import app.pokihelp.debug.teamActions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The shared parts of the design, one golden each, from the debug gallery: the 21 parts of A9, the small parts of the hand-off and
 * the shared states Z. At two pixels to a dp, as the drawings are, so the two can be laid side by side.
 */
@Config(qualifiers = "w360dp-h1600dp-xhdpi", application = Application::class)
class DesignPartsScreenshotTest(look: Look) : ScreenshotTest(look) {
    private fun part(list: List<GalleryPart>, id: String) {
        val part = list.single { it.id.startsWith(id) }
        show { Box(Modifier.fillMaxSize()) { PartBox(part, Modifier.testTag("part")) } }
        compose.onNodeWithTag("part").captureRoboImage("$GOLDENS/parts/${part.id}-${look.tag}.png")
    }

    @Test fun a9_01() = part(A9_PARTS, "a9-01")
    @Test fun a9_02() = part(A9_PARTS, "a9-02")
    @Test fun a9_03() = part(A9_PARTS, "a9-03")
    @Test fun a9_04() = part(A9_PARTS, "a9-04")
    @Test fun a9_05() = part(A9_PARTS, "a9-05")
    @Test fun a9_06() = part(A9_PARTS, "a9-06")
    @Test fun a9_07() = part(A9_PARTS, "a9-07")
    @Test fun a9_08() = part(A9_PARTS, "a9-08")
    @Test fun a9_09() = part(A9_PARTS, "a9-09")
    @Test fun a9_10() = part(A9_PARTS, "a9-10")
    @Test fun a9_11() = part(A9_PARTS, "a9-11")
    @Test fun a9_12() = part(A9_PARTS, "a9-12")
    @Test fun a9_13() = part(A9_PARTS, "a9-13")
    @Test fun a9_14() = part(A9_PARTS, "a9-14")
    @Test fun a9_15() = part(A9_PARTS, "a9-15")
    @Test fun a9_17() = part(A9_PARTS, "a9-17")
    @Test fun a9_18() = part(A9_PARTS, "a9-18")
    @Test fun a9_19() = part(A9_PARTS, "a9-19")
    @Test fun a9_20() = part(A9_PARTS, "a9-20")
    @Test fun a9_21() = part(A9_PARTS, "a9-21")

    /** The sheet is a window of its own: the real one, over an empty page. */
    @Test fun a9_16() {
        show { ActionSheet("Rain Balance", teamActions()) {} }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$GOLDENS/parts/a9-16-bottom-sheet-${look.tag}.png")
    }

    @Test fun small_1() = part(SMALL_PARTS, "small-1")
    @Test fun small_2() = part(SMALL_PARTS, "small-2")
    @Test fun small_3() = part(SMALL_PARTS, "small-3")
    @Test fun small_4() = part(SMALL_PARTS, "small-4")
    @Test fun small_5() = part(SMALL_PARTS, "small-5")
    @Test fun z01a() = part(STATE_PARTS, "z01a-")
    @Test fun z01b() = part(STATE_PARTS, "z01b-")
    @Test fun z01c() = part(STATE_PARTS, "z01c-")
    @Test fun z02() = part(STATE_PARTS, "z02-")
    @Test fun z03() = part(STATE_PARTS, "z03-")
    @Test fun z04() = part(STATE_PARTS, "z04-")
    @Test fun z05() = part(STATE_PARTS, "z05-")
    @Test fun z06() = part(STATE_PARTS, "z06-")
    @Test fun z07() = part(STATE_PARTS, "z07-")
    @Test fun z08() = part(STATE_PARTS, "z08-")
    @Test fun z09() = part(STATE_PARTS, "z09-")
    @Test fun z10a() = part(STATE_PARTS, "z10a-")
    @Test fun z10b() = part(STATE_PARTS, "z10b-")
    @Test fun z11() = part(STATE_PARTS, "z11-")
    /** A phone on its side. */
    @Test @Config(qualifiers = "w800dp-h400dp-land-xhdpi") fun z12() = part(STATE_PARTS, "z12-")
    @Test fun z13() = part(STATE_PARTS, "z13-")
    @Test fun z14() = part(STATE_PARTS, "z14-")
}
