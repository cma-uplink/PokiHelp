package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure logic "given these widths" tests: the widths are invented, so nothing here claims a real 320/360/411dp outcome (verified on a device). */
class TopBarFitTest {
    // Approximate dp widths: Silkscreen Bold 24sp ~ 17dp per char, 16sp ~ 11dp per char, plus 32dp padding.
    private fun fit(width: Float, title: String, chip: Boolean = true): TopBarFit {
        val core = 116f + (if (chip) 58f else 0f) + 10f + 44f + 16f + 4f
        return topBarFit(width, core, 58f, 32f + 17f * title.length, 32f + 11f * title.length)
    }

    @Test fun wideKeepsEverything() = assertEquals(TopBarFit(true, true), fit(600f, "STAT TIERS"))
    @Test fun teamsAt411DropsSearchKeepsTitle() = assertEquals(TopBarFit(false, true), fit(411f, "TEAMS"))
    @Test fun homeAt411KeepsAll() = assertEquals(TopBarFit(true, true), fit(411f, "HOME", chip = false))
    @Test fun at360ShortTitlesShowWithoutSearch() {
        for (t in listOf("HOME", "DEX", "CALC", "TEAMS", "META")) assertEquals(t, TopBarFit(false, true), fit(360f, t))
    }
    @Test fun statTiersAt360HidesTitleAndSearchReturns() = assertEquals(TopBarFit(true, false), fit(360f, "STAT TIERS"))
    @Test fun at320WithoutChipTitlesSurvive() {
        for (t in listOf("HOME", "DEX", "CALC", "TEAMS", "META")) assertEquals(t, TopBarFit(false, true), fit(320f, t, chip = false))
    }
    @Test fun at320WithChipTitleHidesLast() = assertEquals(TopBarFit(true, false), fit(320f, "HOME"))

    // Boundaries with explicit numbers: core 100, search 50, title rooms 120 (24sp) and 60 (16sp).
    private fun b(w: Float) = topBarFit(w, 100f, 50f, 120f, 60f)
    @Test fun everythingBoundary() { assertEquals(TopBarFit(true, true), b(270f)); assertEquals(TopBarFit(false, true), b(269f)) }
    @Test fun smallTitleBoundary() { assertEquals(TopBarFit(false, true), b(160f)); assertEquals(TopBarFit(true, false), b(159f)) }
    @Test fun searchBoundaryOnceTitleGone() { assertEquals(TopBarFit(true, false), b(150f)); assertEquals(TopBarFit(false, false), b(149f)) }
}
