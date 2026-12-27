package app.pokihelp.screenshots

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.teams.page.AbilityPickerPreview
import app.pokihelp.feature.teams.page.ItemPickerPreview
import app.pokihelp.feature.teams.page.MoveFilters
import app.pokihelp.feature.teams.page.MoveMark
import app.pokihelp.feature.teams.page.MovePickerPreview
import app.pokihelp.feature.teams.page.NaturePickerPreview
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import app.pokihelp.feature.calc.calcItems
import app.pokihelp.feature.calc.calcMegaStones
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.page.ITEM_FILTER_TITLE
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The choosers as centred cards over the dimmed page (owner 2026-12-26), on a phone-sized window (360 × 740 dp) so the card's
 * cap and centring show. The set pickers draw their preview frame inline; the species and type pickers open their real window.
 */
@Config(qualifiers = "w360dp-h740dp-mdpi")
class PickerDialogScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun itemPicker() = snap("picker_item") { ItemPickerPreview(look.dark) }

    /** Owner, 0.43: base Camerupt in the calc: Cameruptite heads the list, the category chips under the search. */
    @Test fun itemPickerCamerupt() = snapScreen("picker_item_camerupt") { CameruptItemSheet() }

    /** The chips' "+N ▾" open: every category in the centred pop-up. */
    @Test fun itemPickerCategories() {
        show { CameruptItemSheet() }
        compose.onNode(hasContentDescription("more $ITEM_FILTER_TITLE options", substring = true)).performClick()
        compose.waitForIdle()
        captureScreenRoboImage("$GOLDENS/picker_item_categories-${look.tag}.png")
    }

    @Composable
    private fun CameruptItemSheet() {
        val data = RealData.data
        val camerupt = data.speciesById.getValue("camerupt")
        val stones = calcMegaStones(data, camerupt)
        ItemSheet(
            stones + calcItems(data), "charcoal", mapOf("cameruptite" to data.speciesById.getValue("cameruptmega").types), {}, {},
            popular = listOf("cameruptite", "charcoal", "sitrusberry", "lifeorb"), // a fixed sample, so the golden never changes with the data
        )
    }
    @Test fun movePicker() = snap("picker_move") { MovePickerPreview(look.dark) }
    @Test fun movePickerFilters() = snap("picker_move_filters") { MovePickerPreview(look.dark, filtersOpen = true, filters = MoveFilters(category = "Physical", marks = setOf(MoveMark.STAB))) }
    @Test fun naturePicker() = snap("picker_nature") { NaturePickerPreview(look.dark) }
    @Test fun abilityPicker() = snap("picker_ability") { AbilityPickerPreview(look.dark) }
    @Test fun speciesPicker() = snapScreen("picker_species") { SpeciesPickerSheet(calcRoster(RealData.data), {}, {}) }
    @Test fun typePicker() = snapScreen("picker_type") { TypePickerSheet(setOf("Fire", "Water"), 2) {} }
}
