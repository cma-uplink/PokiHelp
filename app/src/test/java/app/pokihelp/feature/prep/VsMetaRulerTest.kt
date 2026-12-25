package app.pokihelp.feature.prep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wisp ideas, Task 1: the damage ruler on Vs the meta. */
class VsMetaRulerTest {
    private val src = File("src/main/java/app/pokihelp/feature/prep/MassCalcScreen.kt").readText()
    private val body = src.substringAfter("fun MassCalcScreen(").substringBefore("internal fun setLineNeeded(")

    @Test fun theRulerSitsAboveTheRowsAndSwitchesSides() {
        for (piece in listOf("DamageRuler(", "\"What you deal\"", "\"What you take\"", "SegmentedControl(RULER_SIDES", "var rulerTake by rememberSaveable { mutableStateOf(false) }"))
            assertTrue("MassCalcScreen lacks $piece", piece in src)
        val settings = body.indexOf("TestAgainstRow(")
        val ruler = body.indexOf("DamageRuler(")
        val rows = body.indexOf("items(rowPairs")
        assertTrue(settings in 0 until ruler && ruler < rows)
    }

    @Test fun tappingASpriteScrollsToItsRow() {
        assertTrue("state = listState" in body)
        assertTrue("animateScrollToItem(" in body)
        assertTrue("rememberReducedMotion()" in body) // a still jump when motion is reduced
    }

    // The ruler's tap scrolls to ROWS_FIRST_ITEM + its pair: exactly three items (answer, ruler, order) come before the rows.
    @Test fun threeItemsComeBeforeTheRows() {
        val head = body.substringAfter("LazyColumn(").substringBefore("when {")
        assertEquals(3, Regex("""\bitem(\s*\{|\()""").findAll(head).count())
        assertTrue("ROWS_FIRST_ITEM = 3" in src)
    }

    @Test fun eachSidePicksItsOwnCell() {
        assertTrue("if (take) row.theirHit else row.myHit" in src)
    }

    @Test fun aRowIsFoundInItsPair() {
        val pairs = listOf(listOf(1, 2), listOf(3, 4), listOf(5))
        assertEquals(3, chunkItemIndex(pairs, first = 3) { it == 1 })
        assertEquals(4, chunkItemIndex(pairs, first = 3) { it == 4 })
        assertEquals(5, chunkItemIndex(pairs, first = 3) { it == 5 })
        assertNull(chunkItemIndex(pairs, first = 3) { it == 9 })
    }
}
