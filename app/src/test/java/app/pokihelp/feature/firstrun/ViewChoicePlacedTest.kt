package app.pokihelp.feature.firstrun

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Placement at 360 dp x 1.3: the screen scrolls, every label is on one line or a full sentence, targets are 48 dp, the miniature is inert. */
class ViewChoicePlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/firstrun/ViewChoiceScreen.kt").readText()
    private val frame = File("src/main/java/app/pokihelp/feature/firstrun/FirstRunScreens.kt").readText()

    @Test fun everyTextAndPieceIsThere() {
        for (s in listOf(
            "How much detail do you want?", "\"Default\"", "Clean screens, the key numbers.", "\"Pro\"", "Denser screens with more numbers.",
            "You can change this in Settings any time.", "\"Continue\"", "SelectedNotch(pick.notch)", "BackHandler(onBack = choose)", "selectableGroup()",
            "Role.RadioButton", "heightIn(min = 48.dp)", "graphicsLayer", "clearAndSetSemantics", "LocalProMode provides pro", "LocalDenseTokens provides",
        )) assertTrue(s, s in src)
    }

    /** Default is pre-selected, and the pick leaves through onPick (which writes Pro mode). */
    @Test fun defaultIsPreselected() = assertTrue("mutableStateOf(false)" in src && "onPick(pro)" in src)

    /** The column scrolls, so two tall choices and the button stay reachable at 1.3x text. */
    @Test fun frameScrolls() = assertTrue("verticalScroll(rememberScrollState())" in frame)

    /** Labels are short single words; the sentences may wrap at word breaks. No gold on the choices (Continue is the one gold action). */
    @Test fun noGoldAndNoClickOnTheMiniature() {
        assertTrue("PixelButtonStyle" !in src)
        val mini = src.substringAfter("internal fun ViewMiniature").substringBefore("private fun ViewSampleBlock")
        assertTrue("clickable" !in mini && "onClick" !in mini)
    }

    /** The layout reserves the scaled content height (rounded up) and measures wide enough to fill the tile after scaling. */
    @Test fun miniatureSizeIsTheScaledContentRoundedUp() {
        assertEquals(75, miniatureSize(100, 0.75f))
        assertEquals(76, miniatureSize(101, 0.75f))
        assertEquals(0, miniatureSize(0, 0.75f))
        assertEquals(480, wideWidthPx(360, 0.75f))
        assertEquals(360, (wideWidthPx(360, 0.75f) * 0.75f).toInt())
    }

    /** The miniature is placed by a layout from the top-left, never centred, and the old fixed height is gone. */
    @Test fun layoutScalesFromTopLeftAndSharesTheTallerHeight() {
        assertTrue("TransformOrigin(0f, 0f)" in src && "SubcomposeLayout" in src && "maxOf" in src)
        assertTrue("requiredWidth" !in src && "MINIATURE_HEIGHT" !in src)
        assertTrue("@Preview" in src && "fontScale = 1.3f" in src && "widthDp = 360" in src)
    }

    /** Header and numbers read one width list, so each header sits exactly over its column of numbers. */
    @Test fun headerAndCellsShareColumnPositions() {
        val w = gridColumnWidths(STAT_CELL_SP, TOTAL_CELL_SP)
        assertEquals(7, w.size)
        assertEquals(listOf(0f, 32f, 64f, 96f, 128f, 160f, 192f), gridColumnLefts(w))
        assertEquals(238f, w.sum(), 0.001f)
        // every right edge: left + width, identical for the header row and each number row because both call gridColumnWidths once
        assertTrue("GridCells(cells, widths" in src && "fontFeatureSettings = \"tnum\"" in src)
    }

    @Test fun sampleIsFixedAndIdenticalForBothModes() {
        assertEquals(2, VIEW_SAMPLES.size)
        assertTrue(VIEW_SAMPLES.all { it.stats.size == 6 })
        assertEquals(600, VIEW_SAMPLES[0].total) // Garchomp base stat total
    }
}
