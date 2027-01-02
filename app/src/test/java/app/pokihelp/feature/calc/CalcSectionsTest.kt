package app.pokihelp.feature.calc

import app.pokihelp.TestApp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.installFakeSprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Damage tab on one and two panes: what is open stays open, and one column is never wider than a page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h900dp-xhdpi", application = TestApp::class)
class CalcSectionsTest {
    @get:Rule val compose = createComposeRule()
    private val state = buildState(defaultInputs(RealData.data), RealData.data)
    private var room by mutableStateOf(700.dp)

    @Before fun sprites() = installFakeSprites()

    private fun row(title: String): SemanticsMatcher = hasText(title) and hasClickAction()
    private fun open(title: String) = compose.onNode(row(title)).performSemanticsAction(SemanticsActions.OnClick)
    private fun assertOpen(title: String) = compose.onNode(row(title) and hasStateDescription("Expanded")).assertExists(title)

    @Test fun openSectionsStayOpenWhenThePhoneTurns() {
        val restore = StateRestorationTester(compose)
        restore.setContent { PokiHelpTheme { Box(Modifier.width(room)) { CalcContent(state, object : CalcActions {}, initialSide = CalcSide.ATTACKER) } } }
        val opened = listOf("All SP", "More conditions", "Weather and field")
        opened.forEach(::open)
        opened.forEach(::assertOpen)
        for (width in listOf(1100.dp, 700.dp)) {
            room = width
            restore.emulateSavedInstanceStateRestore()
            opened.forEach(::assertOpen)
        }
        open("Weather and field")
        room = 1100.dp
        restore.emulateSavedInstanceStateRestore()
        compose.onNode(row("Weather and field") and hasStateDescription("Collapsed")).assertExists()
    }

    /** Wider than a page but too narrow for two panes: the tools and the result stand in the same centred column. */
    @Test fun onePaneIsNeverWiderThanAPage() {
        compose.setContent { PokiHelpTheme { Box(Modifier.width(room)) { CalcContent(state, object : CalcActions {}) } } }
        fun left(m: SemanticsMatcher): Dp = compose.onAllNodes(m)[0].getBoundsInRoot().left
        val tab = SemanticsMatcher("the Damage tab") { n -> hasText("Damage").matches(n) }
        val inset = left(tab)
        room = 940.dp
        compose.waitForIdle()
        assertEquals(((940.dp - MaxContentWidth) / 2 + inset).value, left(tab).value, 1f)
        val field = compose.onNode(row("Weather and field")).getBoundsInRoot()
        assertTrue("$field", field.right - field.left <= MaxContentWidth)
    }

    @Test fun theClosedCardHasOneNearMiss() {
        val both = "Near miss: +4 Atk SP \u2192 OHKO 16 of 16 \u00b7 Incineroar: +3 HP SP \u2192 survives 16 of 16"
        assertEquals("Near miss: +4 Atk SP \u2192 OHKO 16 of 16", firstNearMiss(both, "Incineroar"))
        val one = "Near miss: Incineroar: +3 HP SP \u2192 survives 16 of 16"
        assertEquals(one, firstNearMiss(one, "Incineroar"))
    }

    @Test fun theDifferenceIsNotSaidTwice() {
        val text = "B hits harder: 7.1\u20138.4% more of Incineroar's HP"
        assertEquals("B hits harder", verdictShort(text))
        assertEquals("7.1\u20138.4% more of Incineroar's HP", verdictBy(text))
        assertNull(verdictBy("Same damage"))
    }

    @Test fun theCheckCountsTheRealFoes() {
        val doubles = app.pokihelp.core.data.meta.parseUsageFile(java.io.File("src/test/resources/meta/usage-2026-11.json").readText())!!.doubles!!
        assertEquals(20, foesToCheck(doubles, 20))
        assertEquals(7, foesToCheck(doubles.copy(pokemon = doubles.pokemon.take(7)), 20))
        assertEquals(20, foesToCheck(null, 20))
    }
}
