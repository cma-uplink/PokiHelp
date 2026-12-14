package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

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
}
