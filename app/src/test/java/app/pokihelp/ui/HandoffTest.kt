package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoffTest {
    private val tabs = tabRoutes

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

    @Test fun realTabSet() {
        assertEquals(setOf(Routes.HOME, Routes.DEX, Routes.CALC, Routes.TEAMS, Routes.META), tabs)
    }

    @Test fun noCopies() {
        assertEquals(0, pushedTabCopiesOnTop(listOf(Routes.HOME), tabs))
        assertEquals(0, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.DEX), tabs))
        assertEquals(0, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.DEX, Routes.POKEMON), tabs))
    }

    @Test fun oneCopy() {
        assertEquals(1, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.DEX, Routes.POKEMON, Routes.CALC), tabs))
        assertEquals(1, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.SEARCH, Routes.DEX), tabs))
    }

    @Test fun twoStackedCopies() {
        assertEquals(2, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.DEX, Routes.POKEMON, Routes.CALC, Routes.DEX), tabs))
    }

    @Test fun copyBelowASubScreenIsLeftAlone() {
        assertEquals(0, pushedTabCopiesOnTop(listOf(Routes.HOME, Routes.DEX, Routes.POKEMON, Routes.CALC, Routes.POKEMON), tabs))
    }

    @Test fun pairCheckUsedByGoTop() {
        assertEquals(false, isPushedTabCopy(Routes.DEX, Routes.HOME, tabs)) // a tab's own root
        assertEquals(true, isPushedTabCopy(Routes.CALC, Routes.POKEMON, tabs)) // pushed by a handoff
        assertEquals(true, isPushedTabCopy(Routes.DEX, Routes.CALC, tabs)) // stacked copies
        assertEquals(false, isPushedTabCopy(Routes.POKEMON, Routes.CALC, tabs)) // not a tab
        assertEquals(false, isPushedTabCopy(Routes.HOME, null, tabs)) // the start, nothing below
        assertEquals(false, isPushedTabCopy(null, Routes.HOME, tabs))
    }
}
