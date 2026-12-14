package app.pokihelp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DissolveRoutesTest {
    @Test fun tabsAndSubScreensDissolve() {
        assertTrue(dissolveBetween(Routes.HOME, Routes.DEX))
        assertTrue(dissolveBetween(Routes.CALC, Routes.SPEED))
        assertTrue(dissolveBetween(Routes.HOME, Routes.TYPE_CHART))
        assertTrue(dissolveBetween(Routes.SETTINGS, Routes.TEAMS))
        assertTrue(dissolveBetween(Routes.TEAMS, Routes.TEAM))
        assertTrue(dissolveBetween(Routes.REGULATION, Routes.HOME))
    }

    @Test fun pokemonDetailKeepsItsOwnTransitionBothWays() {
        assertFalse(dissolveBetween(Routes.DEX, Routes.POKEMON))
        assertFalse(dissolveBetween(Routes.POKEMON, Routes.HOME))
        assertFalse(dissolveBetween(Routes.POKEMON, Routes.CALC))
    }
}
