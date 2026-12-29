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

    /** Wave 3 item 3: a phone held sideways (wide, but under 480 dp tall) keeps one pane and the rail. */
    @Test fun shortWindowsKeepOnePane() {
        assertFalse(paneLayoutFor(WidthClass.Expanded, 720.dp, windowHeight = 360.dp).two) // 800 x 360 landscape phone, beside the rail
        assertFalse(paneLayoutFor(WidthClass.Expanded, 840.dp, windowHeight = 479.dp).two)
        assertTrue(paneLayoutFor(WidthClass.Expanded, 840.dp, windowHeight = 480.dp).two)
        assertFalse(mayShowPageBeside(WidthClass.Medium, 412.dp))
        assertTrue(mayShowPageBeside(WidthClass.Medium, 800.dp))
        assertFalse(mayShowPageBeside(WidthClass.Compact, 2000.dp))
        // With no height given (a caller outside the shell), only the width decides, as before.
        assertTrue(paneLayoutFor(WidthClass.Medium, 720.dp).two)
    }

    /** Two panes need the window's width; My Pokémon has its two on a wide window only, and an ordinary page keeps the reading width. */
    @Test fun onlyPagesWithTwoPanesFillTheWindow() {
        assertTrue(fillsWindow(Routes.COLLECTION, WidthClass.Expanded, 800.dp))
        assertFalse(fillsWindow(Routes.COLLECTION, WidthClass.Medium, 800.dp))
        assertTrue(fillsWindow(Routes.DEX, WidthClass.Medium, 800.dp)); assertTrue(fillsWindow(Routes.HOME, WidthClass.Expanded, 800.dp))
        assertFalse(fillsWindow(Routes.DEX, WidthClass.Expanded, 360.dp)); assertFalse(fillsWindow(Routes.COUNTERS, WidthClass.Expanded, 800.dp))
        assertFalse(fillsWindow(Routes.TEAM, WidthClass.Expanded, 412.dp)) // a phone held sideways
        assertTrue(fillsWindow(Routes.POKEMON, WidthClass.Compact, 800.dp))
        listOf(Routes.CALC, Routes.MASS_CALC).forEach { // Calc and Vs the meta have two panes, but not on a phone or in a low window
            assertTrue(it, fillsWindow(it, WidthClass.Expanded, 800.dp)); assertFalse(it, fillsWindow(it, WidthClass.Expanded, 400.dp)); assertFalse(it, fillsWindow(it, WidthClass.Compact, 800.dp))
        }
        assertFalse(fillsWindow(Routes.KO_ODDS, WidthClass.Expanded, 800.dp))
        assertTrue(fillsWindow(Routes.COMPARE, WidthClass.Medium, 800.dp)); assertFalse(fillsWindow(Routes.COMPARE, WidthClass.Compact, 800.dp))
        (Routes.SETTINGS_PAGES + listOf(Routes.TRACKER, Routes.MATCHES, Routes.SPEED, Routes.PRO, Routes.TEAM, Routes.PLANNER, Routes.BOARD)).forEach { assertTrue(it, fillsWindow(it, WidthClass.Medium, 800.dp)) }
        assertFalse(fillsWindow(Routes.TYPE_CHART, WidthClass.Expanded, 800.dp)) // a page of one column
    }

    /** The shell hands the window height down and the list tabs' Scaffold follows the same gate; the side page drops its arrow. */
    @Test fun theShellAndPagesAreWired() {
        val shell = java.io.File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()
        assertTrue("LocalWindowHeight provides maxHeight" in shell)
        assertTrue("fillsWindow(route, widthClass, LocalWindowHeight.current)" in shell)
        val header = java.io.File("src/main/java/app/pokihelp/feature/dex/DetailHeader.kt").readText()
        assertEquals(1, Regex("PixelIcons.back").findAll(header).count()) // only in PageBackArrow
        assertTrue("LocalPageBeside.current" in header)
        assertTrue("LocalWideDetail provides (beside" in java.io.File("src/main/java/app/pokihelp/feature/dex/DetailScreen.kt").readText())
        assertTrue("LocalPageBeside.current) null" in java.io.File("src/main/java/app/pokihelp/feature/teams/page/TeamPage.kt").readText())
        // The Dex row draws the open Pokémon itself, in the selection ink.
        assertTrue("chosen = LocalOpenBeside.current == s.id" in java.io.File("src/main/java/app/pokihelp/feature/dex/DexRows.kt").readText())
        assertTrue("openBesideMark(" in java.io.File("src/main/java/app/pokihelp/feature/meta/UsageTab.kt").readText())
        // The open team stands on a filled row, and says that it is selected.
        val teams = java.io.File("src/main/java/app/pokihelp/feature/teams/TeamsScreen.kt").readText()
        assertTrue("val open = LocalOpenBeside.current == t.id" in teams && "if (open) selected = true" in teams)
    }
}
