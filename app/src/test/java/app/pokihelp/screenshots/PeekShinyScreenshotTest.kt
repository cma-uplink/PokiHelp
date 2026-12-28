package app.pokihelp.screenshots

import android.app.Application
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.pokihelp.FakeShiny
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.PICKER_DIALOG_TAG
import app.pokihelp.core.designsystem.components.SHOW_SHINY
import app.pokihelp.core.domain.Sprites
import app.pokihelp.feature.dex.PeekRank
import app.pokihelp.feature.dex.PokemonPeekSheet
import app.pokihelp.feature.dex.SpriteViewer
import app.pokihelp.feature.dex.peekCard
import app.pokihelp.installFakeSprites
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Test
import org.robolectric.annotation.Config

/** The long-press peek with its shiny toggle off and on, and the big picture it opens. A made-up creature stands in for the sprite. */
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi", application = Application::class)
class PeekShinyScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = RealData.data

    @After fun forgetMissingPictures() = Sprites.clearGen5Missing(Sprites.gen5("garchomp", true))

    private fun showPeek(shiny: FakeShiny = FakeShiny.THERE) {
        installFakeSprites(shiny)
        val card = peekCard(data.speciesById.getValue("garchomp"), data, null, null, doubles = true)
            .copy(rank = PeekRank(4, doubles = true, live = false, source = "Smogon Nov 2026"))
        show(inspection = false) { PokemonPeekSheet(data, card, {}, {}, onAddToTeam = {}, onCompare = {}) }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("$GOLDENS/$name-${look.tag}.png")
    }

    @Test fun peekNormal() { showPeek(); capture("peek_shiny_off") }

    @Test fun peekShiny() {
        showPeek()
        compose.onNodeWithContentDescription(SHOW_SHINY).performClick()
        capture("peek_shiny_on")
    }

    @Test fun peekWithoutAShinyPicture() {
        showPeek(FakeShiny.MISSING)
        compose.onNodeWithContentDescription(SHOW_SHINY).performClick()
        capture("peek_shiny_missing")
    }

    @Test fun bigPictureFromThePeek() {
        showPeek()
        compose.onNodeWithContentDescription("Garchomp").performClick()
        compose.waitForIdle()
        capture("peek_big_normal")
        compose.onNode(hasContentDescription(SHOW_SHINY) and hasAnyAncestor(hasTestTag(PICKER_DIALOG_TAG))).performClick()
        capture("peek_big_shiny")
    }

    /** The longest kind of name beside the two buttons, with every form chip. */
    @Test fun bigPictureOfALongFormName() {
        installFakeSprites()
        val species = data.species.filter { it.baseSpecies == "Tauros" }.maxByOrNull { it.name.length } ?: data.species.maxBy { it.name.length }
        show(inspection = false) { SpriteViewer(data, species, true) {} }
        capture("sprite_viewer_long")
    }
}
