package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** How far a message stands over the bottom of its window: over the bottom tabs or the keyboard, and at the edge on a page with neither. */
class MessageLiftTest {
    @Test fun noBarNoLift() = assertEquals(0, messageLiftPx(barPx = 0, keyboardPx = 0, systemBarPx = 48))
    @Test fun overTheBottomTabs() = assertEquals(128, messageLiftPx(barPx = 176, keyboardPx = 0, systemBarPx = 48))
    @Test fun overTheKeyboardWhenThatIsHigher() = assertEquals(552, messageLiftPx(barPx = 176, keyboardPx = 600, systemBarPx = 48))
}
