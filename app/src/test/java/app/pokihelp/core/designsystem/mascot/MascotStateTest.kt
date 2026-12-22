package app.pokihelp.core.designsystem.mascot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MascotStateTest {
    private fun dizzy(): MascotState {
        val s = MascotState(MascotScreen.CALC)
        for (i in 0 until 7) s.tap(i * 100L, reduced = false)
        assertEquals(MascotAct.DIZZY, s.act)
        return s
    }

    @Test fun tapsDuringDizzyDoNotCutItShort() {
        val s = dizzy()
        s.close()
        s.tap(700, reduced = false)
        assertEquals("still dizzy", MascotAct.DIZZY, s.act)
        assertNotNull("the tip still shows", s.bubble)
    }

    @Test fun aTapAfterDizzyFlashesAgain() {
        val s = dizzy()
        s.tap(600 + MascotAct.DIZZY.durationMs, reduced = false)
        assertEquals(MascotAct.FLASH, s.act)
    }

    @Test fun aPlainTapFlashes() {
        val s = MascotState(MascotScreen.CALC)
        s.tap(0, reduced = false)
        assertEquals(MascotAct.FLASH, s.act)
        assertNull(MascotState(MascotScreen.CALC).bubble)
    }
}
