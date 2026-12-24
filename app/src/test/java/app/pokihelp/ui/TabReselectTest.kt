package app.pokihelp.ui

import app.pokihelp.core.designsystem.components.atTop
import app.pokihelp.core.designsystem.components.isFingerDrag
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 24: a tap on the open tab reaches that tab's screen only; item 25's drag check. */
@OptIn(ExperimentalCoroutinesApi::class)
class TabReselectTest {
    @Test fun aTapReachesOnlyItsOwnTab() = runTest(UnconfinedTestDispatcher()) {
        val r = TabReselects()
        val dex = mutableListOf<Unit>()
        val calc = mutableListOf<Unit>()
        val a = launch { r.of(Routes.DEX).toList(dex) }
        val b = launch { r.of(Routes.CALC).toList(calc) }
        r.tap(Routes.DEX)
        r.tap(Routes.DEX)
        r.tap(Routes.TEAMS)
        assertEquals(2, dex.size)
        assertEquals(0, calc.size)
        a.cancel(); b.cancel()
    }

    @Test fun aTapNobodyHearsIsNotReplayedLater() = runTest(UnconfinedTestDispatcher()) {
        val r = TabReselects()
        r.tap(Routes.HOME)
        val got = mutableListOf<Unit>()
        val job = launch { r.of(Routes.HOME).toList(got) }
        assertTrue(got.isEmpty())
        job.cancel()
    }

    @Test fun theOpenTabRootReselects() {
        assertTrue(reselectsTab(Routes.DEX, Routes.HOME, Routes.DEX, tabRoutes))
        assertTrue(reselectsTab(Routes.HOME, null, Routes.HOME, tabRoutes))
    }

    @Test fun anotherTabSwitches() = assertFalse(reselectsTab(Routes.DEX, Routes.HOME, Routes.CALC, tabRoutes))

    @Test fun aPushedTabCopySwitchesTheStandardWay() =
        assertFalse(reselectsTab(Routes.CALC, Routes.TEAM, Routes.CALC, tabRoutes))

    @Test fun topMeansFirstItemUnscrolled() {
        assertTrue(atTop(0, 0))
        assertFalse(atTop(0, 12))
        assertFalse(atTop(3, 0))
    }

    @Test fun onlyAFingerDragHidesTheKeyboard() {
        assertTrue(isFingerDrag(-8f, NestedScrollSource.UserInput))
        assertFalse(isFingerDrag(-8f, NestedScrollSource.SideEffect))
        assertFalse(isFingerDrag(0f, NestedScrollSource.UserInput))
    }
}
