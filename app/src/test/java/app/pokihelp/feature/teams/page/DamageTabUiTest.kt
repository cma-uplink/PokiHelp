package app.pokihelp.feature.teams.page

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.OPTIONS_DIALOG_TAG
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.teams.previewEditorState
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Damage tab on screen: the two sprite rows pick, "+" opens the species search, a move row opens Calc, a chip changes the conditions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h2400dp-mdpi", application = TestApp::class)
class DamageTabUiTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private val fast = Stats(2, 32, 0, 0, 0, 32)
    private val garchomp = TeamSlot("garchomp", "roughskin", null, Nature.ADAMANT, fast, listOf("earthquake", "dragonclaw", "protect", null))
    private val incineroar = TeamSlot("incineroar", "intimidate", null, Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("flareblitz", "knockoff", "fakeout", null))

    private class Seen {
        val mine = mutableListOf<Int>(); val foes = mutableListOf<String>(); val conditions = mutableListOf<Conditions>(); val calc = mutableListOf<CalcInputs>()
    }

    private fun show(pair: DamagePair = DamagePair(), seen: Seen = Seen()): Seen {
        val input = AnalysisInput(data, emptySet(), listOf(garchomp, incineroar), true, null, Foes.Top(listOf("garchomp", "incineroar", "sneasler")), pair)
        val part = damagePart(input) {}
        compose.setContent {
            var asked by androidx.compose.runtime.remember { mutableStateOf(pair) }
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DamageTab(
                            part, false, data, TeamPageNav(onOpenMatchup = { seen.calc += it }),
                            DamageActions(
                                onMine = { seen.mine += it; asked = asked.copy(mine = it) }, onFoe = { seen.foes += it; asked = asked.copy(foe = it) },
                                onConditions = { seen.conditions += it },
                            ),
                            {}, requested = asked,
                        )
                    }
                }
            }
        }
        return seen
    }

    @Test fun theSpriteRowsPickAndShowTheChoiceAtOnce() {
        val seen = show()
        compose.onNodeWithContentDescription("Garchomp, yours").assertIsSelected()
        compose.onNodeWithContentDescription("Incineroar, yours").assertIsNotSelected().performClick()
        assertEquals(listOf(1), seen.mine)
        compose.onNodeWithContentDescription("Incineroar, yours").assertIsSelected() // shown before the numbers come back
        compose.onNodeWithContentDescription("Garchomp, foe").assertIsSelected() // nobody picked: the first of the list
        compose.onNodeWithContentDescription("Sneasler, foe").performClick()
        assertEquals(listOf("sneasler"), seen.foes)
        compose.onNodeWithContentDescription("Sneasler, foe").assertIsSelected()
    }

    @Test fun thePlusTileOpensTheSpeciesSearchAndPicksAnyPokemon() {
        val seen = show()
        compose.onNodeWithContentDescription("Any other Pokémon").performScrollTo().performClick() // the last tile: here all three foes fit, so only the search is behind it
        compose.waitForIdle()
        compose.onNodeWithText("Any other Pokémon").performClick() // the list of foes leads on to the search
        compose.waitForIdle()
        compose.onNodeWithText("Choose Pokémon").assertExists()
        compose.onNodeWithTag(app.pokihelp.core.designsystem.components.PICKER_DIALOG_TAG).assertExists() // the centred card, not a sheet
        compose.onNode(hasSetTextAction()).performTextInput("Corviknight")
        compose.waitForIdle()
        compose.onAllNodes(hasText("Corviknight")).onLast().performClick()
        assertEquals(listOf("corviknight"), seen.foes)
    }

    @Test fun aMoveRowOpensCalcWithThatMoveAndAChipChangesTheConditions() {
        val seen = show()
        compose.onNode(hasContentDescription("Dragon Claw, Dragon, Physical", substring = true)).performScrollTo().performClick()
        assertEquals("dragonclaw", seen.calc.single().attacker.moveId)
        assertEquals("garchomp", seen.calc.single().defender.speciesId)
        compose.onNode(hasText("Critical hit")).performScrollTo().performClick()
        assertTrue(seen.conditions.single().crit)
        // Rain is a chip of its own; it goes on over what the abilities set, and off again.
        compose.onNode(hasText("Rain")).performClick()
        assertEquals(app.pokihelp.core.domain.damage.Weather.RAIN, seen.conditions.last().weather)
        // Trick Room is past the end of the Conditions line: "+N ▾" opens all of them in a pop-up.
        compose.onNode(hasContentDescription("more Conditions options", substring = true)).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Trick Room") and hasAnyAncestor(hasTestTag(OPTIONS_DIALOG_TAG))).performClick()
        assertTrue(seen.conditions.last().trickRoom)
        // No gold "Open calc" button and no Sample tag on this tab.
        compose.onNodeWithText("Open calc").assertDoesNotExist()
        compose.onNodeWithText("Sample").assertDoesNotExist()
        compose.onNode(hasText("Sample sets, not real usage")).assertExists()
        // A long press on an attack says what else there is to know about it.
        compose.onNode(hasContentDescription("Dragon Claw, Dragon, Physical", substring = true)).performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnLongClick)
        compose.waitForIdle()
        compose.onNodeWithText("Open in Calc").assertExists()
    }
}
