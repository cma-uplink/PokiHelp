package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PokiMotion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Item 15: sheets step in and out over the PokiMotion times; dialogs pop open in three frames.
class SheetDialogMotionTest {
    @Test fun sheetsStepEveryFiftyMs() {
        assertEquals(5, sheetSteps(PokiMotion.sheetInMs))
        assertEquals(4, sheetSteps(PokiMotion.sheetOutMs))
        assertEquals(2, sheetSteps(40))
    }

    @Test fun anOpeningSheetStartsBelowItsPlace() {
        assertEquals(600f, sheetShift(enter = 0f, exit = 0f, heightPx = 600f, dragPx = 0f))
        assertEquals(240f, sheetShift(enter = 0.6f, exit = 0f, heightPx = 600f, dragPx = 0f))
        assertEquals(0f, sheetShift(enter = 1f, exit = 0f, heightPx = 600f, dragPx = 0f))
    }

    @Test fun aClosingSheetKeepsGoingDownWhileTheSheetSpringsBack() {
        // Dragged 100 px down and let go: M3 springs the sheet back up 40 px so far; the content still sits 40 px lower.
        assertEquals(40f, sheetShift(enter = 1f, exit = 0f, heightPx = 600f, dragPx = 40f))
        assertEquals(640f, sheetShift(enter = 1f, exit = 1f, heightPx = 600f, dragPx = 40f))
    }

    @Test fun aDragOfAQuarterOfWhatIsVisibleCloses() {
        // Picker with the keyboard up: 2400 px sheet, 880 px of it behind the keyboard, so 1520 px seen; a quarter is 380.
        assertTrue(sheetDragCloses(startPx = 0f, endPx = 380f, sheetHeightPx = 2400f, hiddenBelowPx = 880f))
        assertFalse(sheetDragCloses(startPx = 0f, endPx = 379f, sheetHeightPx = 2400f, hiddenBelowPx = 880f))
        // Keyboard down: the whole 2400 px is seen, so 600 px (M3 alone wanted 1200).
        assertTrue(sheetDragCloses(startPx = 0f, endPx = 600f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
        assertFalse(sheetDragCloses(startPx = 0f, endPx = 599f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
        // Measured from where the drag began, not from the top.
        assertFalse(sheetDragCloses(startPx = 900f, endPx = 1000f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
    }

    @Test fun upDragsTapsAndUnmeasuredSheetsNeverClose() {
        assertFalse(sheetDragCloses(startPx = 500f, endPx = 0f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
        assertFalse(sheetDragCloses(startPx = 0f, endPx = 0f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
        assertFalse(sheetDragCloses(startPx = 0f, endPx = 50f, sheetHeightPx = 0f, hiddenBelowPx = 0f))
        assertFalse(sheetDragCloses(startPx = 0f, endPx = 50f, sheetHeightPx = 800f, hiddenBelowPx = 900f))
        assertFalse(sheetDragCloses(startPx = Float.NaN, endPx = 900f, sheetHeightPx = 2400f, hiddenBelowPx = 0f))
    }

    @Test fun sheetShiftsAreWholePixels() = assertEquals(200f, sheetShift(2f / 3f, 0f, 600.4f, 0f))

    @Test fun dialogsPopInThreeFrames() {
        val frames = listOf(0f, 0.2f, 0.5f, 0.9f, 1f).map(::dialogPopFrame)
        listOf(0.88f, 0.92f, 0.96f, 1f, 1f).zip(frames) { want, f -> assertEquals(want, f.scale, 1e-4f) }
        listOf(0.4f, 0.6f, 0.8f, 1f, 1f).zip(frames) { want, f -> assertEquals(want, f.alpha, 1e-4f) }
    }

    @Test fun theSheetNoLongerUsesMaterialsSlide() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/components/PixelBottomSheet.kt").readText()
        assertFalse("rememberModalBottomSheetState" in src)
        assertTrue("PokiMotion.sheetInMs" in src && "PokiMotion.sheetOutMs" in src)
        assertTrue("if (reduced) dismissOnce" in src) // reduced motion: no slide, dismissed at once
    }
}
