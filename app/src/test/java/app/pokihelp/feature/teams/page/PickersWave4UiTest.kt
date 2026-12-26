package app.pokihelp.feature.teams.page

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.Nature
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/** Wave 4 pickers on screen: the pinned choice and its ×, the nature tiles, the long presses and the ability chooser. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = Application::class)
class PickersWave4UiTest {
    @get:Rule val compose = createComposeRule()

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalInspectionMode provides true) { PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { content() } } }
    }

    private val base = Stats(108, 130, 95, 80, 85, 102)
    private val sp = Stats(2, 32, 0, 0, 0, 32)

    @Test fun thePinnedItemClearsWithItsCross() {
        val picked = mutableListOf<String?>()
        show { ChosenItem(Item("lifeorb", "Life Orb", "Boosts attacks."), null, 0.63, { picked += null }) }
        compose.onNodeWithContentDescription("Chosen: Life Orb, 63% of its sets: Boosts attacks.").assertExists()
        compose.onNodeWithContentDescription("Remove Life Orb").performClick()
        assertEquals(listOf<String?>(null), picked)
    }

    @Test fun aLongPressOpensTheWholeItemEffect() {
        val long = "If holder's HP is full, will survive an attack that would KO it with 1 HP. Single use, and then it is gone for the battle."
        var open by mutableStateOf(false)
        var picks = 0
        show { ItemRow(Item("focussash", "Focus Sash", long), null, null, true, null, open, { picks++ }, { open = !open }) }
        val row = compose.onNodeWithContentDescription("Focus Sash: $long")
        row.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        assertEquals(true, open)
        assertEquals(0, picks) // a long press is no pick
        row.performClick()
        assertEquals(1, picks)
    }

    @Test fun naturesShowTheirRealEffectAndResetToSerious() {
        val picked = mutableListOf<Nature>()
        show { Column(Modifier.height(1500.dp)) { SetNatureBody(Nature.JOLLY, listOf(Nature.JOLLY, Nature.ADAMANT), null, { natureEffect(base, sp, it, 32) }, { picked += it }) } }
        // The pinned block says what Jolly does to this Pokémon.
        compose.onNodeWithText("Spe 154 → 169 · SpA 100 → 90").assertExists()
        // Each tile is one sentence with its own numbers; the selected one is selected in both places it shows.
        compose.onAllNodesWithContentDescription("Jolly, raises Speed to 169, lowers Sp. Atk to 90")[0].assertIsSelected()
        compose.onAllNodesWithContentDescription("Adamant, raises Attack to 200, lowers Sp. Atk to 90")[0].assertIsNotSelected()
        compose.onNodeWithText(GREYED_NATURES_LINE).assertExists()
        // A long press shows the effect under its row, and picks nothing.
        compose.onAllNodesWithContentDescription("Adamant, raises Attack to 200, lowers Sp. Atk to 90")[0].performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Adamant: Atk 182 → 200 · SpA 100 → 90").assertExists()
        assertEquals(emptyList<Nature>(), picked)
        compose.onAllNodesWithContentDescription("Adamant, raises Attack to 200, lowers Sp. Atk to 90")[0].performClick()
        compose.onNodeWithContentDescription("Reset to Serious, no stat change").performClick()
        assertEquals(listOf(Nature.ADAMANT, Nature.SERIOUS), picked)
    }

    @Test fun seriousHasNoCross() {
        show { Column(Modifier.height(1500.dp)) { SetNatureBody(Nature.SERIOUS, emptyList(), null, null, {}) } }
        compose.onNodeWithContentDescription("Reset to Serious, no stat change").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Serious, neutral")[0].assertExists()
        // A search still finds the four Champions lacks, greyed and not pickable.
        compose.onNode(hasSetTextAction()).performTextInput("hardy")
        compose.onNodeWithContentDescription("Hardy, not in Champions yet").assertIsNotEnabled()
    }

    private val two = listOf(
        Ability("sandveil", "Sand Veil", "Evasion up in sand."),
        Ability("roughskin", "Rough Skin", "Contact attackers lose 1/8 of their max HP."),
    )

    @Test fun abilityChipsSayWhatTheChosenOneDoes() {
        val picked = mutableListOf<String>()
        show { AbilityChooser(two, "roughskin", mapOf("roughskin" to 0.92), "roughskin", { picked += it }) }
        compose.onNodeWithContentDescription("Rough Skin: Contact attackers lose 1/8 of their max HP. 92% of its sets.").assertExists()
        compose.onNodeWithText("Sand Veil").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Sand Veil: Evasion up in sand.").assertExists()
        assertEquals(emptyList<String>(), picked)
        compose.onNodeWithText("Sand Veil").performClick()
        assertEquals(listOf("sandveil"), picked)
    }

    @Test fun fourAbilitiesOpenASheetRow() {
        val four = two + listOf(Ability("a", "Inner Focus", "x"), Ability("b", "Steadfast", "y"))
        show { AbilityChooser(four, "roughskin", emptyMap(), null, {}) }
        compose.onNodeWithContentDescription("Ability: Rough Skin. Choose ability").assertExists()
        compose.onNodeWithText("Sand Veil").assertDoesNotExist()
    }
}
