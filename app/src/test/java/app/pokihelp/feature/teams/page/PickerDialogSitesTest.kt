package app.pokihelp.feature.teams.page

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Owner 2026-12-26: every "pick one thing from a list" opens as the centred card, never a bottom sheet. The choosers that need too
 * much set-up to open in a JVM test (the team slot's Pokémon picker, the Pro hub's team, My Pokémon's build, the Pokémon page's
 * nature, the Speed pin) are checked in their source; the rest open in PickerDialogsOpenTest.
 */
class PickerDialogSitesTest {
    private val root = "src/main/java/app/pokihelp/"

    /** The code of the function [name] in [path]: from its `fun` to the next top-level declaration. */
    private fun body(path: String, name: String): String {
        val src = File(root + path).readText().replace("\r\n", "\n")
        val at = src.indexOf("fun $name(").also { assertTrue("$name not in $path", it >= 0) }
        val end = Regex("\n(internal |private |)(fun|val|class|object|@Composable|@OptIn|@Preview) ").find(src, at + 1)?.range?.first ?: src.length
        return src.substring(at, end)
    }

    private val choosers = listOf(
        "feature/teams/page/PokemonPicker.kt" to "PokemonPicker",
        "feature/teams/page/MovePicker.kt" to "SetMoveSheet",
        "feature/teams/page/PickerSheet.kt" to "<T> SetPickerSheet", // the item picker's frame
        "feature/teams/page/NaturePicker.kt" to "SetNatureSheet",
        "feature/teams/page/AbilityChooser.kt" to "AbilityPickSheet",
        "feature/teams/TeamSheets.kt" to "<T> PickSheet",
        "feature/calc/CalcPickers.kt" to "SpeciesPickerSheet",
        "feature/calc/CalcPickers.kt" to "MovePickerSheet",
        "feature/calc/CalcExtrasUi.kt" to "CalcAbilitySheet",
        "core/designsystem/components/TypePickerSheet.kt" to "TypePickerSheet",
        "feature/teams/brainui/BuildAroundParts.kt" to "ChoicePickerSheet",
        "feature/collection/OwnedBuildActions.kt" to "BuildPickSheet",
        "feature/speed/SpeedSheets.kt" to "ChoosePokemon",
    )

    @Test fun everyChooserIsTheCentredCard() = choosers.forEach { (path, name) ->
        val code = body(path, name)
        // Its own window is the card; a bottom sheet it opens on top (the Pokémon picker's "?" and "Why") may follow it.
        val dialog = code.indexOf("PickerDialog(")
        val sheet = code.indexOf("PixelBottomSheet(")
        assertTrue("$name should open a PickerDialog", dialog >= 0)
        assertTrue("$name still opens a bottom sheet", sheet < 0 || sheet > dialog)
    }

    @Test fun thePokemonPageNatureAndTheProHubTeamAreCentredCards() {
        assertTrue("PickerDialog(\"Nature\"" in File(root + "feature/dex/DetailTabs.kt").readText())
        assertTrue("PickerDialog(title = \"Team sheet for\"" in File(root + "feature/pro/ProHubScreen.kt").readText())
    }

    @Test fun pickersNeverOpenWithTheKeyboard() {
        // 0.35.0: the search focuses only when tapped. The Calc species picker used to ask for focus at once (item 29).
        val species = body("feature/calc/CalcPickers.kt", "SpeciesPickerSheet")
        assertFalse("requestFocus" in species)
    }
}
