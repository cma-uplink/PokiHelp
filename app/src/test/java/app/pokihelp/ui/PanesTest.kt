package app.pokihelp.ui

import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.widthClassFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 2 item 12: when a list tab shows its page beside it, and the pane's own view models. */
class PanesTest {
    @Test fun phonesNeverGetTwoPanes() {
        // Compact is every phone held upright, whatever the width handed in.
        for (w in listOf(320, 360, 411, 599, 900)) assertEquals(PaneLayout.Single, paneLayoutFor(WidthClass.Compact, w.dp))
        assertEquals(WidthClass.Compact, widthClassFor(599.dp))
    }

    @Test fun twoPanesOnlyWhenBothFit360() {
        assertFalse(paneLayoutFor(WidthClass.Medium, 719.dp).two) // a small tablet upright, beside the rail: one pane, as now
        assertTrue(paneLayoutFor(WidthClass.Medium, 720.dp).two)
        assertEquals(360.dp, paneLayoutFor(WidthClass.Medium, 720.dp).listWidth)
    }

    @Test fun theListTakes40PercentWithinItsLimits() {
        assertEquals(400.dp, paneLayoutFor(WidthClass.Expanded, 1000.dp).listWidth)
        assertEquals(LIST_PANE_MAX_WIDTH, paneLayoutFor(WidthClass.Expanded, 1800.dp).listWidth)
        assertEquals(PANE_MIN_WIDTH, paneLayoutFor(WidthClass.Expanded, 760.dp).listWidth)
        // The page beside always keeps at least 360 dp.
        for (w in 720..2000 step 7) paneLayoutFor(WidthClass.Expanded, w.dp).let { assertTrue("$w", w.dp - it.listWidth >= PANE_MIN_WIDTH) }
    }

    @Test fun onlyTheListTabsOpenBeside() {
        assertEquals(setOf(Routes.DEX, Routes.TEAMS, Routes.META), tabRoutes.filter(::opensBeside).toSet())
        assertFalse(opensBeside(Routes.POKEMON))
        assertFalse(opensBeside(null))
    }

    private class Probe : ViewModel() { var cleared = false; override fun onCleared() { cleared = true } }

    private fun probeIn(store: androidx.lifecycle.ViewModelStore): Probe =
        ViewModelProvider(object : ViewModelStoreOwner { override val viewModelStore = store }, viewModelFactory { initializer { Probe() } })[Probe::class.java]

    @Test fun anotherKeyClearsTheLastPanesViewModels() {
        val stores = PaneStores()
        val first = stores.storeFor("garchomp")
        assertSame(first, stores.storeFor("garchomp")) // the same key keeps its view models (recomposition, rotation)
        val probe = probeIn(first)
        val second = stores.storeFor("incineroar")
        assertNotSame(first, second)
        assertTrue(probe.cleared)
        val next = probeIn(second)
        assertFalse(next.cleared)
        // Back to an earlier key: a fresh store, never the cleared one.
        assertNotSame(first, stores.storeFor("garchomp"))
        assertTrue(next.cleared)
    }
}
