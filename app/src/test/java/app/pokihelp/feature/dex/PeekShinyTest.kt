package app.pokihelp.feature.dex

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.pokihelp.FAKE_SPRITE_COLOURS
import app.pokihelp.FakeShiny
import app.pokihelp.RealData
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PICKER_DIALOG_TAG
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SHOW_NORMAL
import app.pokihelp.core.designsystem.components.SHOW_SHINY
import app.pokihelp.core.designsystem.components.SlotPicture
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.shinyNote
import app.pokihelp.core.domain.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.page.PickTile
import app.pokihelp.installFakeSprites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The long-press peek's shiny toggle and its big picture, with and without a shiny sprite to show. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-mdpi", application = Application::class)
class PeekShinyTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private var open by mutableStateOf(true)

    /** The 404s a slot remembers are shared by the whole process. */
    @After fun forgetMissingPictures() {
        for (id in listOf("garchomp", "garchompmega", "garchomp-mega")) for (shiny in listOf(false, true)) {
            Sprites.clearGen5Missing(Sprites.gen5(id, shiny)); Sprites.clearGen5Missing(Sprites.animated(id, shiny))
        }
    }

    private fun show(shiny: FakeShiny = FakeShiny.THERE, normalThere: Boolean = true) {
        installFakeSprites(shiny, normalThere)
        val card = peekCard(data.speciesById.getValue("garchomp"), data, null, null, doubles = true)
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides false) {
                PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { if (open) PokemonPeekSheet(data, card, {}, { open = false }) } }
            }
        }
        compose.waitForIdle()
    }

    private val big = hasAnyAncestor(hasTestTag(PICKER_DIALOG_TAG))
    private fun described(text: String) = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription, listOf(text))
    private fun peek(text: String) = compose.onNode(described(text) and !big)
    private fun big(text: String) = compose.onNode(described(text) and big)

    @Test fun theToggleSwitchesThePictureAndSaysWhatItDoesNext() {
        show()
        peek("Garchomp").assertIsDisplayed()
        peek(SHOW_SHINY).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        peek("Garchomp, shiny").assertIsDisplayed()
        peek(SHOW_SHINY).assertDoesNotExist()
        peek(SHOW_NORMAL).performClick()
        peek("Garchomp").assertIsDisplayed()
        peek(SHOW_SHINY).assertIsDisplayed()
    }

    @Test fun aTapOnThePictureOpensItBigInTheSameColours() {
        show()
        peek(SHOW_SHINY).performClick()
        peek("Garchomp, shiny").performClick()
        big("Garchomp, shiny").assertIsDisplayed().assertWidthIsAtLeast(240.dp)
        big(SHOW_NORMAL).performClick()
        big("Garchomp").assertIsDisplayed()
        // Close leaves the peek as it was.
        big("Close").performClick()
        compose.waitForIdle()
        compose.onNode(hasTestTag(PICKER_DIALOG_TAG)).assertDoesNotExist()
        peek("Garchomp, shiny").assertIsDisplayed()
        assertEquals(true, open)
    }

    /** Whole-number scale and no filtering: the big picture has the creature's own flat colours and no blends between them. */
    @Test fun theBigPictureIsCrisp() {
        show()
        peek("Garchomp").performClick()
        compose.waitForIdle()
        val px = big("Garchomp").captureToImage().toPixelMap()
        // Down the middle of the creature, chest to belly: only its own colours may show there.
        val seen = (px.width * 45 / 100..px.width * 55 / 100).flatMap { x -> (px.height * 50 / 100..px.height * 85 / 100).map { y -> px[x, y].toArgb() } }.toSet()
        assertEquals(FAKE_SPRITE_COLOURS, seen)
    }

    @Test fun noShinySpriteKeepsTheNormalOneAndSaysSo() {
        show(FakeShiny.MISSING)
        peek(SHOW_SHINY).performClick()
        peek("Garchomp").assertIsDisplayed()
        compose.onNodeWithText("No shiny picture yet").assertIsDisplayed()
        peek("Garchomp").performClick()
        big("Garchomp").assertIsDisplayed()
        compose.onNode(androidx.compose.ui.test.hasText("No shiny picture yet") and big).assertIsDisplayed()
        big(SHOW_NORMAL).performClick()
        compose.onNode(androidx.compose.ui.test.hasText("No shiny picture yet") and big).assertDoesNotExist()
    }

    @Test fun noNetworkForTheShinyKeepsTheNormalOneAndSaysSo() {
        show(FakeShiny.OFFLINE)
        peek(SHOW_SHINY).performClick()
        peek("Garchomp").assertIsDisplayed()
        compose.onNodeWithText("Couldn't load the shiny picture").assertIsDisplayed()
    }

    @Test fun withNoPictureAtAllATapStillOpensTheBigView() {
        show(FakeShiny.OFFLINE, normalThere = false)
        compose.onNode(hasClickAction() and hasContentDescription("Garchomp") and !big).performClick()
        big("Garchomp").assertIsDisplayed()
        big("Close").assertIsDisplayed()
    }

    /** A screen of rows under the app's own peek host, as the Dex, the pickers and the team tabs are. */
    private fun showRows(content: @Composable () -> Unit) {
        installFakeSprites()
        compose.setContent {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) {
                    ProvidePokemonPeek(data, true, { flowOf(ShownUsage(null, live = false, updated = null)) }, MutableStateFlow(null), {}) { Column { content() } }
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Row(id: String, shiny: Boolean) = data.speciesById.getValue(id).let { s ->
        PokemonListRow(s.num, displayName(s), s.types, s.spriteId, Modifier.testTag("$id-$shiny"), onClick = {}, shiny = shiny)
    }

    private fun hold(tag: String, x: Float) {
        compose.onNode(hasTestTag(tag)).performTouchInput { longClick(Offset(width * x, height / 2f)) }
        compose.waitForIdle()
    }

    private fun closePeek() {
        peek("Close").performClick()
        compose.waitForIdle()
        peek("Close").assertDoesNotExist()
    }

    @Test fun aShinyRowOpensShinyAndSoDoesTheBigPicture() {
        showRows { Row("garchomp", shiny = true) }
        for (x in listOf(0.7f, 0.05f)) { // on the row, then on its sprite tile
            hold("garchomp-true", x)
            peek("Garchomp, shiny").assertIsDisplayed()
            peek(SHOW_NORMAL).assertIsDisplayed()
            peek("Garchomp, shiny").performClick()
            big("Garchomp, shiny").assertIsDisplayed()
            big(SHOW_NORMAL).assertIsDisplayed()
            big("Close").performClick()
            compose.waitForIdle()
            closePeek()
        }
    }

    @Test fun aNormalRowOpensNormal() {
        showRows { Row("garchomp", shiny = false) }
        hold("garchomp-false", 0.7f)
        peek("Garchomp").assertIsDisplayed()
        peek(SHOW_SHINY).assertIsDisplayed()
    }

    @Test fun theColoursDoNotCarryOverToTheNextPeek() {
        showRows { Row("garchomp", shiny = true); Row("garchomp", shiny = false); Row("kingambit", shiny = false) }
        hold("garchomp-true", 0.7f)
        peek("Garchomp, shiny").assertIsDisplayed()
        closePeek()
        hold("kingambit-false", 0.7f)
        peek("Kingambit").assertIsDisplayed()
        peek(SHOW_SHINY).performClick() // switched by hand, then closed
        peek("Kingambit, shiny").assertIsDisplayed()
        closePeek()
        hold("garchomp-false", 0.7f) // the same Pokémon as the first, from a normal row
        peek("Garchomp").assertIsDisplayed()
        closePeek()
        hold("kingambit-false", 0.7f)
        peek("Kingambit").assertIsDisplayed()
        closePeek()
        hold("garchomp-true", 0.7f)
        peek("Garchomp, shiny").assertIsDisplayed()
    }

    /** A row whose shiny mark changes while it is on screen: the next hold opens what it shows then. */
    @Test fun aRowThatTurnsShinyOpensShiny() {
        var shiny by mutableStateOf(false)
        showRows { data.speciesById.getValue("garchomp").let { s -> PokemonListRow(s.num, displayName(s), s.types, s.spriteId, Modifier.testTag("row"), onClick = {}, shiny = shiny) } }
        shiny = true
        compose.waitForIdle()
        hold("row", 0.7f)
        peek("Garchomp, shiny").assertIsDisplayed()
    }

    /** Team slots and matchup rows peek from the sprite tile itself; the Damage tab's pick tiles from a layer over it. */
    @Test fun spriteTilesOpenInTheirOwnColours() {
        val chomp = data.speciesById.getValue("garchomp")
        var pickShiny by mutableStateOf(false)
        showRows {
            SpriteSlot(chomp.spriteId, "Dragon", 40.dp, Modifier.testTag("shiny"), shiny = true, contentDescription = null)
            SpriteSlot(chomp.spriteId, "Dragon", 40.dp, Modifier.testTag("normal"), contentDescription = null)
            Box(Modifier.testTag("pick")) { PickTile(chomp, pickShiny, selected = false, spoken = "Pick", onClick = {}) }
        }
        hold("shiny", 0.5f); peek("Garchomp, shiny").assertIsDisplayed(); closePeek()
        hold("normal", 0.5f); peek("Garchomp").assertIsDisplayed(); closePeek()
        hold("pick", 0.5f); peek("Garchomp").assertIsDisplayed(); closePeek()
        pickShiny = true
        compose.waitForIdle()
        hold("pick", 0.5f); peek("Garchomp, shiny").assertIsDisplayed()
    }

    @Test fun theNoteIsOnlyForAShinyThatDidNotCome() {
        SlotPicture.entries.forEach { assertNull(shinyNote(false, it)) }
        assertNull(shinyNote(true, SlotPicture.Loading))
        assertNull(shinyNote(true, SlotPicture.Shown))
    }
}
