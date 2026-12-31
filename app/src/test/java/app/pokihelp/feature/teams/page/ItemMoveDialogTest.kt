package app.pokihelp.feature.teams.page

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PixelDialogSurface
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

/** The Item Clause move's confirm: the suggestion, "Other item", "Move item" and Cancel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
class ItemMoveDialogTest {
    @get:Rule val compose = createComposeRule()

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private val picks = listOf(
        ReplacementPick("choicespecs", "Choice Specs", "On 21% of its sets", true),
        ReplacementPick("focussash", "Focus Sash", "Survives one hit from full HP", false),
    )
    private val moved = mutableListOf<String?>()
    private var cancelled = 0

    private fun show(list: List<ReplacementPick>?) = compose.setContent {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) {
                    PixelDialogSurface { ItemMoveBody("Life Orb", ItemHolder("Clawitzer", null, "Water", "Life Orb"), ItemHolder("Garchomp", null, "Dragon", "Choice Scarf"), list, emptyMap(), true to "Battle data", { moved += it }, { cancelled++ }) }
                }
            }
        }
    }

    @Test fun titleBodyAndTheSuggestionShow() {
        show(picks)
        compose.onNodeWithText("Move Life Orb?").assertExists()
        compose.onNodeWithText(ITEM_CLAUSE_LINE).assertExists()
        compose.onNodeWithContentDescription("Garchomp: Choice Scarf, then Life Orb").assertExists()
        compose.onNodeWithContentDescription("Clawitzer: Life Orb, then Choice Specs").assertExists()
    }

    @Test fun theOtherItemsSayThatTheyAreStillComing() {
        show(null)
        compose.onNodeWithText("Choose another item for Clawitzer").performClick()
        compose.onNodeWithText(FINDING_REPLACEMENT).assertExists()
    }

    /** On a small screen the open list scrolls inside the pop-up, down to its buttons. */
    @Test @Config(qualifiers = "w320dp-h400dp-mdpi") fun theOpenListScrollsOnASmallScreen() {
        show(picks + listOf("Expert Belt", "Sitrus Berry", "Lum Berry", "Mental Herb", "Leftovers").map { ReplacementPick(it.lowercase().replace(" ", ""), it, "Free", false) })
        compose.onNodeWithText("Choose another item for Clawitzer").performClick()
        compose.onNodeWithText("Leaves the slot empty", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
    }

    @Test fun moveItemHandsOverTheSuggestion() {
        show(picks)
        compose.onNode(hasContentDescription("Move Life Orb to Garchomp, Clawitzer gets Choice Specs")).performClick()
        assertEquals(listOf<String?>("choicespecs"), moved)
        assertEquals(0, cancelled)
    }

    @Test fun cancelMovesNothing() {
        show(picks)
        compose.onNode(hasContentDescription("Cancel, keep Life Orb on Clawitzer")).performClick()
        assertEquals(emptyList<String?>(), moved)
        assertEquals(1, cancelled)
    }

    @Test fun otherItemCanChooseAnotherPickOrNoItem() {
        show(picks)
        compose.onNodeWithText("Choose another item for Clawitzer").performClick()
        compose.onNodeWithText("Survives one hit from full HP").assertExists()
        compose.onNodeWithText("Focus Sash").performClick()
        compose.onNodeWithContentDescription("Clawitzer: Life Orb, then Focus Sash").assertExists()
        compose.onNodeWithText(LEAVES_EMPTY).performClick()
        compose.onNode(hasContentDescription("Move Life Orb to Garchomp, Clawitzer gets no item")).performClick()
        assertEquals(listOf<String?>(null), moved)
    }

    @Test fun nothingFreeOffersNoItem() {
        show(emptyList())
        compose.onNodeWithText("No free item suits Clawitzer").assertExists()
        compose.onNode(hasContentDescription("Move Life Orb to Garchomp, Clawitzer gets no item")).performClick()
        assertEquals(listOf<String?>(null), moved)
    }

    @Test fun moveWaitsForTheSuggestion() {
        show(null)
        compose.onNodeWithContentDescription("Clawitzer: Life Orb, then $FINDING_REPLACEMENT").assertExists()
        compose.onNode(hasContentDescription("Move Life Orb to Garchomp, Clawitzer gets no item")).assertIsNotEnabled()
    }
}
