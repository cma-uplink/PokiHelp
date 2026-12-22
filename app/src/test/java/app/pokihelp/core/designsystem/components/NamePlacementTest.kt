package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NamePlacementTest {
    private val w = listOf(260, 190, 120)

    @Test fun biggestBesideWhenItFits() = assertEquals(NamePlacement(false, 0), pickNamePlacement(w, 300, 400))
    @Test fun stepsDownBeside() = assertEquals(NamePlacement(false, 1), pickNamePlacement(w, 200, 400))
    @Test fun exactBoundaryStillBeside() = assertEquals(NamePlacement(false, 2), pickNamePlacement(w, 120, 400))
    @Test fun oneBelowBoundaryDropsBelow() = assertEquals(NamePlacement(true, 2), pickNamePlacement(w, 119, 120))
    @Test fun belowUsesLargestThatFits() = assertEquals(NamePlacement(true, 0), pickNamePlacement(w, 100, 270))
    @Test fun belowSmallestWhenNothingFits() = assertEquals(NamePlacement(true, 2), pickNamePlacement(w, 50, 60))
    @Test fun firstFittingIsMinusOneWhenNone() = assertEquals(-1, firstFitting(w, 10))
    @Test fun firstFittingTakesBiggestThatFits() = assertEquals(1, firstFitting(w, 190))
    @Test fun nameWordsKeepTheHyphen() = assertEquals(listOf("Urshifu-", "Rapid-", "Strike"), nameWords("Urshifu-Rapid-Strike"))
    @Test fun nameWordsGlueShortTail() = assertEquals(listOf("Garchomp-", "Mega-Z"), nameWords("Garchomp-Mega-Z"))
    @Test fun nameWordsSplitOnSpaces() = assertEquals(listOf("Tapu", "Koko"), nameWords("Tapu Koko"))
    @Test fun nameWordsBlankNeverEmpty() {
        assertEquals(listOf(""), nameWords(""))
        assertEquals(listOf(""), nameWords("  "))
    }
}

class ShelfNameFitTest {
    @Test fun biggestStyleThatFits() = assertEquals(0 to 300, app.pokihelp.feature.search.shelfNameFit(listOf(250, 200), 300))
    @Test fun smallerStyleWhenNeeded() = assertEquals(1 to 300, app.pokihelp.feature.search.shelfNameFit(listOf(350, 280), 300))
    @Test fun widestAcrossNamesPerStyle() = assertEquals(listOf(400, 280), app.pokihelp.feature.search.shelfWidest(listOf(listOf(250, 280), listOf(400, 200))))
    @Test fun oneLongNameShrinksTheWholeShelf() = assertEquals(1 to 300, app.pokihelp.feature.search.shelfNameFit(app.pokihelp.feature.search.shelfWidest(listOf(listOf(200, 150), listOf(350, 280))), 300))
    @Test fun widensItemWhenNothingFits() = assertEquals(1 to 330, app.pokihelp.feature.search.shelfNameFit(listOf(400, 330), 300))
}
