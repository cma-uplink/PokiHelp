package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourLogicTest {
    /** A new install sees the tour once first run is over, and never during it. */
    @Test fun newInstallSeesItAfterFirstRun() {
        assertFalse(shouldShowTour(firstRunDone = false, tourSeen = null, upgrade = false))
        assertTrue(shouldShowTour(firstRunDone = true, tourSeen = null, upgrade = false))
    }

    /** Seen or skipped once: never again, upgrade or not. */
    @Test fun shownOnceNeverAgain() {
        assertFalse(shouldShowTour(true, tourSeen = true, upgrade = false))
        assertFalse(shouldShowTour(true, tourSeen = true, upgrade = true))
    }

    /** An update over an older install skips it, like the first-run screens. */
    @Test fun upgradeSkipsIt() = assertFalse(shouldShowTour(true, tourSeen = null, upgrade = true))

    /** Settings › Show tour again brings it back for anyone, but still not over first run. */
    @Test fun showAgainBringsItBack() {
        assertTrue(shouldShowTour(true, tourSeen = false, upgrade = true))
        assertTrue(shouldShowTour(true, tourSeen = false, upgrade = false))
        assertFalse(shouldShowTour(false, tourSeen = false, upgrade = false))
    }

    @Test fun threeCardsInOrder() {
        assertEquals(listOf("Best 6", "Check gaps", "Calc"), TOUR_CARDS.map { it.title })
        assertEquals(listOf("1 of 3", "2 of 3", "3 of 3"), TOUR_CARDS.indices.map { tourStepText(it) })
        assertEquals(listOf("Next", "Next", "Done"), TOUR_CARDS.indices.map { tourNextLabel(it) })
    }

    /** Short cards: a body of one sentence (at most 110 characters), the place line one short line. */
    @Test fun cardsAreShort() {
        TOUR_CARDS.forEach {
            assertTrue(it.body, it.body.length <= 110)
            assertTrue(it.where, it.where.length <= 28)
            assertTrue("pixel font has no chevron", '›' !in it.where)
        }
    }

    /** The host and the Settings row are wired: shown once, a row to show it again. */
    @Test fun hostAndSettingsRowArePlaced() {
        val host = java.io.File("src/main/java/app/pokihelp/feature/firstrun/FirstRunTour.kt").readText()
        assertTrue("prefs.setTourSeen(true)" in host)
        assertTrue("shouldShowTour(" in host)
        val settings = java.io.File("src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt").readText()
        assertTrue("SHOW_TOUR_AGAIN" in settings)
        assertTrue("prefs.setTourSeen(false)" in java.io.File("src/main/java/app/pokihelp/feature/settings/SettingsViewModel.kt").readText())
    }
}
