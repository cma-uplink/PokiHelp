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
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The choosers as centred cards over the dimmed page (owner 2026-12-26), on a phone-sized window (360 × 740 dp) so the card's
 * cap and centring show. The set pickers draw their preview frame inline; the species and type pickers open their real window.
 */
@Config(qualifiers = "w360dp-h740dp-mdpi")
class PickerDialogScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun itemPicker() = snap("picker_item") { ItemPickerPreview(look.dark) }
    @Test fun movePicker() = snap("picker_move") { MovePickerPreview(look.dark) }
    @Test fun movePickerFilters() = snap("picker_move_filters") { MovePickerPreview(look.dark, filtersOpen = true, filters = MoveFilters(category = "Physical", marks = setOf(MoveMark.STAB))) }
    @Test fun naturePicker() = snap("picker_nature") { NaturePickerPreview(look.dark) }
    @Test fun abilityPicker() = snap("picker_ability") { AbilityPickerPreview(look.dark) }
    @Test fun speciesPicker() = snapScreen("picker_species") { SpeciesPickerSheet(calcRoster(RealData.data), {}, {}) }
    @Test fun typePicker() = snapScreen("picker_type") { TypePickerSheet(setOf("Fire", "Water"), 2) {} }
}
