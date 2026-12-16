package app.pokihelp.feature.teams.page

import org.junit.Assert.assertEquals
import org.junit.Test

class StatGridFitTest {
    @Test fun sixColumnsBiggestStyleWhenWide() = assertEquals(StatGridFit(6, 0), statGridFit(listOf(60, 50, 40), 400, 4))
    @Test fun sixColumnsSmallerStyleBeforeGrid() = assertEquals(StatGridFit(6, 2), statGridFit(listOf(80, 60, 40), 260, 4))
    @Test fun threePlusThreeWhenSixNeverFit() = assertEquals(StatGridFit(3, 0), statGridFit(listOf(80, 70, 60), 300, 4))
    @Test fun smallestStyleWhenNothingFits() = assertEquals(StatGridFit(3, 2), statGridFit(listOf(80, 70, 60), 100, 4))
}
