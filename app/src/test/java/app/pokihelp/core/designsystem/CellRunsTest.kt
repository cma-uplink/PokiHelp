package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class CellRunsTest {
    @Test fun mergesEqualNeighboursAndCoversEveryCell() {
        val idx = intArrayOf(0, 0, 1, 1, 1, -1, 0)
        assertEquals(
            listOf(CellRun(0, 0, 2), CellRun(1, 2, 5), CellRun(-1, 5, 6), CellRun(0, 6, 7)),
            cellRuns(idx.size) { idx[it] },
        )
    }

    @Test fun oneColourIsOneRun() = assertEquals(listOf(CellRun(3, 0, 40)), cellRuns(40) { 3 })

    @Test fun noCellsNoRuns() = assertEquals(emptyList<CellRun>(), cellRuns(0) { 0 })
}
