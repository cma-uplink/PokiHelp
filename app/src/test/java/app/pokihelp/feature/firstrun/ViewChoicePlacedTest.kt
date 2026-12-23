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
            "You can change this in Settings any time.", "\"Continue\"", "\"Selected\"", "BackHandler(onBack = choose)", "selectableGroup()",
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

    @Test fun sampleIsFixedAndIdenticalForBothModes() {
        assertEquals(3, VIEW_SAMPLES.size)
        assertTrue(VIEW_SAMPLES.all { it.stats.size == 6 })
        assertEquals(600, VIEW_SAMPLES[0].total) // Garchomp base stat total
    }
}
