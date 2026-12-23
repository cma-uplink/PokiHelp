package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Test

class StatLegendTest {
    private fun row(stat: Stat, value: Int, zero: Int, withSp: Int) = StatRow(stat, value, zero, 100, withSp)

    @Test fun neutralZeroSpShowsNoLegend() {
        assertEquals(emptyList<BarSegmentKind>(), statLegendKinds(listOf(row(Stat.ATK, 120, 120, 120))))
    }

    @Test fun onlyTheAppliedPartsAreListedInOrder() {
        val rows = listOf(row(Stat.ATK, 203, 150, 184), row(Stat.SPE, 85, 100, 95))
        assertEquals(listOf(BarSegmentKind.SP, BarSegmentKind.NATURE_UP, BarSegmentKind.NATURE_DOWN), statLegendKinds(rows))
        assertEquals(listOf(BarSegmentKind.NATURE_DOWN), statLegendKinds(listOf(row(Stat.SPE, 90, 100, 100))))
    }

    @Test fun braveLowersSpeedWhereNaughtyDoesNot() {
        val spe = row(Stat.SPE, 85, 95, 95)
        assertEquals(listOf(BarSegmentKind.BASE, BarSegmentKind.NATURE_DOWN), spe.segments().map { it.kind })
    }
}
