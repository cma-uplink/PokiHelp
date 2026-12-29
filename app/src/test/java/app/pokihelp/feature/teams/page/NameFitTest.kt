package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave C fix round: at 360dp and 1.3x text a name stays on one line, shrinks to a floor, and only then ends in an ellipsis. */
class NameFitTest {
    private val scale = 1.3f
    private val row360 = (360 - 32 - 48).dp // the picker row at 360dp less the 48dp details button

    @Test fun theMoveRowStacksWhenTheNameWouldGetLessThanItsFloor() {
        assertTrue(moveRowStacked(row360, scale)) // 280 - 196 = 84 < 72 x 1.3
        assertFalse(moveRowStacked(row360, 1f)) // 84 >= 72
        assertFalse(moveRowStacked(600.dp, scale))
    }

    @Test fun longMoveNamesAreNeverSplitOnceStacked() {
        listOf("Flamethrower", "Thunderbolt", "Earthquake", "Crabhammer").forEach { name ->
            val room = moveNameRoom(row360, moveRowStacked(row360, scale)).value
            assertEquals(name, NameFit.AT_SIZE, nameFit(name.length, room, 15f, 12f, scale))
        }
        // Beside the numbers at the same width, the same name would not have fitted.
        assertEquals(NameFit.ELLIPSIS, nameFit("Flamethrower".length, moveNameRoom(row360, stacked = false).value, 15f, 12f, scale))
    }

    // Gate finding: the editor's moves card split "Flamethrow/er" at 360 dp x 1.3 (296 dp rows, Keep below, 14/11 sp).
    @Test fun editorMovesStackWhenOneNameWouldBeCut() {
        val names = listOf("Flamethrower", "Air Slash", "Heat Wave", "Protect")
        assertTrue(moveListStacked(296.dp, scale, names, 14f, 11f))
        assertFalse(moveListStacked(296.dp, 1f, names, 14f, 11f)) // it shrinks a little instead
        assertFalse(moveListStacked(296.dp, scale, listOf("Fake Out", "Protect"), 14f, 11f)) // short names stay beside the numbers
    }

    @Test fun aMoveNameIsOneLineThatShrinksThenEnds() {
        val src = java.io.File("src/main/java/app/pokihelp/core/designsystem/components/MoveRow.kt").readText()
        assertTrue("maxLines = if (twoLines) 2 else 1, softWrap = twoLines, overflow = TextOverflow.Ellipsis" in src)
        assertTrue("TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.cardTitle.fontSize" in src)
    }

    @Test fun theCompactHeaderNameDropsTheSpriteBeforeItIsCut() {
        val row = 336f // 360dp less the sheet's padding
        val charizard = compactName("Charizard".length, row, targets = 4, startSp = 15f, floorSp = 12f, fontScale = scale)
        assertEquals(CompactName(sprite = false, fit = NameFit.AT_SIZE), charizard) // with the sprite it would be cut; the sprite steps aside and the name keeps its size
        val long = compactName("Mega Charizard X".length, row, targets = 4, startSp = 15f, floorSp = 12f, fontScale = scale)
        assertEquals(NameFit.ELLIPSIS, long.fit) // the last resort
        val short = compactName("Incineroar".length, row, targets = 1, startSp = 15f, floorSp = 12f, fontScale = 1f)
        assertEquals(CompactName(sprite = true, fit = NameFit.AT_SIZE), short)
    }

    @Test fun theEditorHeaderSavesItsEstimateBeforeItIsMeasured() {
        val estimate = 56
        assertEquals(44, savedHeight(fullPx = 100, compactPx = 0, estimatePx = estimate)) // unmeasured: never 0
        assertEquals(60, savedHeight(fullPx = 100, compactPx = 40, estimatePx = estimate)) // measured wins
    }
}
