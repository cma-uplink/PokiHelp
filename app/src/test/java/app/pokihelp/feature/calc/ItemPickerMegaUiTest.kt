package app.pokihelp.feature.calc

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.ItemSheet
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Owner, 0.43: base Camerupt's item picker lists Cameruptite, picking it makes Mega Camerupt, and the category chips narrow the list. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-mdpi", application = TestApp::class)
class ItemPickerMegaUiTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val camerupt = data.speciesById.getValue("camerupt")

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private fun row(name: String) = hasContentDescription(name, substring = true) and hasClickAction()

    @Test fun theChipNarrowsTheList() {
        val items = calcMegaStones(data, camerupt) + calcItems(data)
        val types = mapOf("cameruptite" to data.speciesById.getValue("cameruptmega").types) // ItemSheet reads the stones from these keys
        compose.setContent { PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { ItemSheet(items, null, types, {}, {}) } } }
        compose.onAllNodes(row("Cameruptite")).onFirst().assertExists()
        compose.onAllNodes(row("Choice Scarf")).onFirst().assertExists()
        // The category stands behind "+N ▾" until it is picked.
        compose.onNode(hasContentDescription("more ", substring = true) and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Mega Stones") and hasClickAction()).performClick()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onAllNodes(row("Cameruptite")).onFirst().assertExists()
        compose.onAllNodes(row("Choice Scarf")).assertCountEquals(0)
        // A tap on the picked chip clears it: every item again.
        compose.onNode(hasText("Mega Stones") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onAllNodes(row("Choice Scarf")).onFirst().assertExists()
    }

    @Test fun pickingCameruptiteMakesMegaCamerupt() {
        val defender = Side("incineroar", Nature.SERIOUS, Stats.ZERO, null, "fakeout")
        var side by mutableStateOf(Side("camerupt", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "charcoal", "eruption"))
        compose.setContent {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) {
                    val view = buildState(CalcInputs(side, defender), data).attacker
                    ItemPicker(view, side.item, calcItems(data)) { id -> withItem(data, side, id)?.let { side = it } }
                }
            }
        }
        compose.onAllNodes(hasText("Charcoal", substring = true) and hasClickAction()).onFirst().performClick()
        compose.onAllNodes(row("Cameruptite")).onFirst().performClick()
        compose.waitForIdle()
        assertEquals("cameruptmega" to "cameruptite", side.speciesId to side.item)
        // Back again: the stone is the pinned item on the Mega; its × makes it base Camerupt.
        compose.onAllNodes(hasText("Cameruptite", substring = true) and hasClickAction()).onFirst().performClick()
        compose.onNode(hasContentDescription("Remove Cameruptite") and hasClickAction()).performClick()
        compose.waitForIdle()
        assertEquals("camerupt" to null, side.speciesId to side.item)
    }
}
