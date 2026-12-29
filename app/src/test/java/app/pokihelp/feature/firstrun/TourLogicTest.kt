package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import app.pokihelp.core.designsystem.TourSpot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertEquals(listOf("Build a team", "Improve this team", "Calc"), TOUR_CARDS.map { it.title })
        assertEquals(listOf("1 of 3", "2 of 3", "3 of 3"), TOUR_CARDS.indices.map { tourStepText(it) })
        assertEquals(listOf("Next", "Next", "Done"), TOUR_CARDS.indices.map { tourNextLabel(it) })
    }

    /** Short cards: a body of one sentence (at most 110 characters). */
    @Test fun cardsAreShort() {
        TOUR_CARDS.forEach { assertTrue(it.body, it.body.length <= 110) }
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

    /** Each card points at its own spot: Build a team on Home (with a team saved: All tools), Improve this team on a team (without one: the Teams tab), the Calc tab. */
    @Test fun eachCardHasItsSpot() {
        assertEquals(listOf(TourSpot.BestSix, TourSpot.Improve, TourSpot.Calc), TOUR_CARDS.map { it.spot })
        assertEquals(listOf(TourSpot.AllTools, TourSpot.Teams, null), TOUR_CARDS.map { it.instead })
        assertTrue("TourSpot.Improve" in java.io.File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText())
        // The nav bar and rail mark their Teams and Calc keys; Home's first-team card marks its Build a team button.
        assertEquals(TourSpot.Teams, app.pokihelp.core.designsystem.components.navTourSpot(app.pokihelp.core.designsystem.art.IconMeaning.Teams))
        assertEquals(TourSpot.Calc, app.pokihelp.core.designsystem.components.navTourSpot(app.pokihelp.core.designsystem.art.IconMeaning.Calc))
        assertNull(app.pokihelp.core.designsystem.components.navTourSpot(app.pokihelp.core.designsystem.art.IconMeaning.Home))
        assertTrue("TourSpot.BestSix" in java.io.File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText())
    }

    // A 360 x 800 phone, 24 px status bar and 48 px nav bar; a 300 x 200 card.
    private fun place(hole: IntArray?) = tourPlacement(hole, 360, 800, safeTop = 24, safeBottom = 752, cardW = 300, cardH = 200, gap = 0, margin = 24, inset = 24)

    @Test fun noTargetCentresTheCard() {
        val p = place(null)
        assertEquals(30, p.cardX)
        assertEquals(24 + (728 - 200) / 2, p.cardY)
        assertNull(p.pointerX)
    }

    @Test fun aTargetHighUpGetsTheCardBelowIt() {
        val p = place(intArrayOf(20, 100, 180, 148)) // Home's Build a team button
        assertTrue(p.below)
        assertEquals(148, p.cardY)
        assertEquals(100, p.pointerX) // the button's centre
        assertEquals(24, p.cardX) // centred on the button, kept the margin from the left
    }

    @Test fun aNavTabGetsTheCardAboveIt() {
        val p = place(intArrayOf(144, 690, 216, 752)) // the Calc tab, middle of the bar
        assertFalse(p.below)
        assertEquals(690 - 200, p.cardY)
        assertEquals(180, p.pointerX)
        assertEquals(30, p.cardX)
    }

    @Test fun thePointerStaysOnTheCard() {
        val p = place(intArrayOf(330, 690, 360, 752)) // a tab at the far end
        assertEquals(36, p.cardX) // pushed in from the right edge
        assertEquals(36 + 300 - 24, p.pointerX)
    }

    @Test fun noRoomEitherSidePicksTheLarger() {
        // 300 px above and 200 below, neither fits 320: the larger side, clamped to the top.
        val p = tourPlacement(intArrayOf(0, 300, 100, 400), 360, 600, 0, 600, 300, 320, 0, 24, 24)
        assertFalse(p.below)
        assertEquals(0, p.cardY)
    }
}
