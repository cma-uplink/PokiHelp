package app.pokihelp.ui

import app.pokihelp.core.designsystem.BackdropScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackdropRoutesTest {
    @Test fun eachTabHasItsScene() {
        assertEquals(BackdropScene.Meadow, backdropFor(Routes.HOME))
        assertEquals(BackdropScene.Lab, backdropFor(Routes.DEX))
        assertEquals(BackdropScene.Arena, backdropFor(Routes.CALC))
        assertEquals(BackdropScene.Camp, backdropFor(Routes.TEAMS))
        assertEquals(BackdropScene.Stadium, backdropFor(Routes.META))
    }

    /** Spec §1: sub-screens and Pokémon detail keep the plain background. */
    @Test fun subScreensAndDetailStayPlain() {
        for (r in listOf(Routes.SETTINGS, Routes.REGULATION, Routes.SPEED, Routes.TYPE_CHART, Routes.TEAM, Routes.POKEMON, null)) {
            assertNull("$r", backdropFor(r))
        }
    }
}
