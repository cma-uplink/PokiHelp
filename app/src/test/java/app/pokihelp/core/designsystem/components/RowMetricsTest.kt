package app.pokihelp.core.designsystem.components

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.20 item 4: one measurer and width cache for every row, and the row's own Row/Column rules in one layout. */
class RowMetricsTest {
    private val style = TextStyle(fontSize = 14.sp)

    @Test fun eachTextIsMeasuredOncePerStyleAndDensity() {
        val calls = mutableListOf<String>()
        val metrics = RowMetrics.of { text, _, d -> calls += text; (text.length * 7 * d.density).toInt() }
        val d = Density(2f)
        assertEquals(56, metrics.width("0000", style, d))
        assertEquals(56, metrics.width("0000", style, d))
        assertEquals(56, metrics.width("0000", style, Density(2f)))
        assertEquals(listOf("0000"), calls)
        metrics.width("0000", style, Density(2f, fontScale = 1.3f)) // larger text: a new answer
        metrics.width("0000", style.copy(fontSize = 13.sp), d)
        assertEquals(3, calls.size)
    }

    @Test fun theDexNumberCellComesFromTheSharedWidth() {
        val metrics = RowMetrics.of { _, _, _ -> 120 }
        assertEquals(60f, dexNumberCellWidth(metrics.width("0000", style, Density(2f)), Density(2f)).value, 0f)
        assertEquals(34f, dexNumberCellWidth(metrics.width("0000", style, Density(1f)), Density(4f)).value, 0f) // never under 34dp
    }

    @Test fun aRowDecidesOncePerWidth() {
        val asked = mutableListOf<Int>()
        val cache = RowFitCache { px -> asked += px; RowFit(stacked = px < 700, style = 0, symbolsBelow = false) }
        val first = cache.at(1000)
        assertTrue(first === cache.at(1000))
        assertTrue(cache.at(600).stacked)
        assertFalse(cache.at(1000).stacked)
        assertEquals(listOf(1000, 600, 1000), asked)
    }

    @Test fun spacedPositionsMatchSpacedBy() {
        assertArrayEquals(intArrayOf(0, 50, 260), spacedPositions(listOf(40, 200, 30), 10, 290))
        // Out of room, a child is pulled back so it ends at the edge, as Arrangement.spacedBy does.
        assertArrayEquals(intArrayOf(0, 50, 70), spacedPositions(listOf(40, 50, 30), 10, 100))
        assertArrayEquals(intArrayOf(), spacedPositions(emptyList(), 10, 100))
    }

    @Test fun aRunGivesEachChildTheRoomLeftAndShortensTheLastGap() {
        val run = SpacedRun(100, 10)
        assertEquals(100, run.room)
        run.add(40)
        assertEquals(50, run.fixed); assertEquals(50, run.room)
        run.add(45) // only 5 left after it: the gap after shrinks to 5
        assertEquals(100, run.fixed); assertEquals(0, run.room); assertEquals(95, run.length)
        val open = SpacedRun(Int.MAX_VALUE, 10).apply { add(40) } // unbounded: room stays unbounded
        assertEquals(Int.MAX_VALUE, open.room); assertEquals(40, open.length)
    }

    @Test fun centredRoundsHalfTheFreeSpace() {
        assertEquals(4, centred(40, 48))
        assertEquals(5, centred(39, 48)) // 4.5 rounds up, as Alignment.CenterVertically does
        assertEquals(0, centred(48, 48))
    }

    @Test fun rowsHaveNoSubcompositionOrOwnMeasurer() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/components/PokemonListRow.kt").readText()
        assertFalse("BoxWithConstraints(" in src)
        assertFalse("rememberTextMeasurer(" in src)
        val slot = File("src/main/java/app/pokihelp/core/designsystem/components/SpriteSlot.kt").readText()
        assertTrue("the shadow draws the loaded painter", "picture = it.painter" in slot)
    }
}
