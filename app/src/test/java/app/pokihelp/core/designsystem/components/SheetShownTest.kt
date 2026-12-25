package app.pokihelp.core.designsystem.components

import androidx.lifecycle.Lifecycle.State
import org.junit.Assert.assertEquals
import org.junit.Test

/** A sheet on a screen that predictive Back is only revealing must not show: its window took the gesture and Back was cancelled. */
class SheetShownTest {
    @Test fun showsOnlyOnceItsScreenIsResumedAndStaysThroughAPause() {
        // Vs the meta opened from a slot sheet: the team page is covered, then Back starts revealing it.
        assertEquals(false, sheetShown(State.CREATED, wasShown = true)) // covered: the sheet goes
        assertEquals(false, sheetShown(State.STARTED, wasShown = false)) // being revealed: still hidden, Back can finish
        assertEquals(true, sheetShown(State.RESUMED, wasShown = false)) // back in front: it shows again
        assertEquals(true, sheetShown(State.STARTED, wasShown = true)) // a pause (system dialog) keeps it
        assertEquals(false, sheetShown(State.DESTROYED, wasShown = true))
    }
}
