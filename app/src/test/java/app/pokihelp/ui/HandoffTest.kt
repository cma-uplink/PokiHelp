package app.pokihelp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoffTest {
    private val tabs = setOf(Routes.HOME, Routes.DEX, Routes.CALC, Routes.TEAMS, Routes.META)

    @Test fun tabRootSwitchesTabs() {
        for (t in tabs) assertFalse(handoffPushes(t, tabs))
    }

    @Test fun pushedSubScreenPushesTheTab() {
        assertTrue(handoffPushes(Routes.SEARCH, tabs))
        assertTrue(handoffPushes(Routes.SPEED, tabs))
        assertTrue(handoffPushes(Routes.POKEMON, tabs))
        assertTrue(handoffPushes(Routes.TEAM, tabs))
        assertTrue(handoffPushes(Routes.COUNTERS, tabs))
    }

    @Test fun unknownRouteSwitchesTabs() {
        assertFalse(handoffPushes(null, tabs))
    }
}
