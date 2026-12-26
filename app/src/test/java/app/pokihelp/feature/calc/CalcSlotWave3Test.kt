package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.page.NATURE_ARROW_DP
import app.pokihelp.feature.teams.page.NATURE_ARROW_GAP_DP
import app.pokihelp.feature.teams.page.NATURE_GAP_DP
import app.pokihelp.feature.teams.page.filtersLabel
import app.pokihelp.feature.teams.page.MegaToggle
import app.pokihelp.feature.teams.page.megaMenuRow
import app.pokihelp.feature.teams.page.shinyMenuLabel
import app.pokihelp.feature.teams.page.natureChangeDp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 3 (calcslot): the visual review's fixes on Calc, the slot editor, the foe set page and the pickers. */
class CalcSlotWave3Test {
    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()

    // Item 1: each arrow has its own 12 dp slot and 2 dp gap, and 6 dp sits before each stat, so no arrow lands on a letter.
    @Test fun theNatureChangeIsMeasuredWithItsArrowSlots() {
        assertEquals(12f, NATURE_ARROW_DP, 0f)
        assertEquals(2f, NATURE_ARROW_GAP_DP, 0f)
        assertEquals(6f, NATURE_GAP_DP, 0f)
        assertEquals(2 * (6f + 12f + 2f) + 20f + 25f, natureChangeDp(20f, 25f), 0.01f)
    }

    // Item 1: the calc field, the slot editor's field and Compare draw the nature picker's own row, never their own arrows.
    @Test fun everyNatureFieldUsesThePickersRendering() {
        val fields = src("feature/calc/CalcFields.kt")
        val sheets = src("feature/teams/TeamSheets.kt")
        val compare = src("feature/calc/CompareCard.kt")
        assertTrue("NatureChange(nature, style)" in fields)
        assertTrue("NatureChange(nature, style)" in sheets)
        assertTrue("NatureChange(n, MaterialTheme.pokiType.body)" in compare)
        for (s in listOf(fields, sheets)) assertFalse("PixelIcon(PixelIcons.arrowUp" in s)
    }

    // Item 2: the preview calc (and so the goldens) names its abilities: "Sand Veil", never the id "Sandveil".
    @Test fun thePreviewCalcShowsAbilityNames() {
        assertEquals("Sand Veil", abilityById(previewCalcData, "sandveil").name)
        assertEquals("Sand Veil", previewCalcState.attacker.ability.name)
    }

    // Item 4: the pinned strip ends in a 1 dp ink rule.
    @Test fun thePinnedStripHasABottomEdge() {
        val screen = src("feature/calc/CalcScreen.kt")
        val pinned = screen.substringAfter("if (showPin && pin.verdict) Column(")
        assertTrue("PixelDivider(color = MaterialTheme.colorScheme.outline)" in pinned.substringBefore("if (proOpen)"))
    }

    // Item 6: the Spread hit section's explanations sit behind its "?".
    @Test fun spreadHitHelpIsBehindTheQuestionMark() {
        assertTrue(SPREAD_HELP.lines.any { "75%" in it })
        assertTrue(SPREAD_HELP.lines.any { "fainted, protects or is immune" in it })
        val ui = src("feature/calc/CalcExtrasUi.kt")
        assertFalse("Text(\"Spread moves do 75% to each target.\"" in ui)
        assertTrue("SwitchRow(ONE_TARGET_LABEL, null, oneTarget" in ui)
    }

    // Item 7: one status vocabulary. "Not yet" in Reverse is the amber "!", and no screen of ours draws the old ⚠ or ⓘ glyphs.
    @Test fun theStatusGlyphsAreTheStatusSystemsOwn() {
        assertEquals(StatusTone.WARN, ReverseBadge.NOT_YET.tone)
        val files = File("src/main/java/app/pokihelp/feature/calc").listFiles()!!.filter { it.extension == "kt" }.map { it.readText() } +
            listOf("ItemPicker", "PokemonPicker", "PokemonSheet", "NaturePicker", "MovePicker", "PickerSheet", "SheetHeader", "SlotStatBlock", "SlotEditorParts", "AbilityCards", "AbilityChooser")
                .map { src("feature/teams/page/$it.kt") }
        for (f in files) {
            assertFalse("PixelIcon(PixelIcons.warn" in f)
            assertFalse("PixelIcon(PixelIcons.info" in f)
        }
    }

    // Item 9: an active filter is a selection (ink fill and notch), not a gold button.
    @Test fun anActiveFilterIsInkNotGold() {
        assertEquals("Filters", filtersLabel(0))
        assertEquals("Filters: 2", filtersLabel(2))
        val sheet = src("feature/teams/page/PickerSheet.kt")
        assertFalse("else PixelButtonStyle.Primary" in sheet)
        assertTrue("if (on) SelectedNotch(pick.notch)" in sheet)
    }

    // Items 9 and 17a: the open side tile is the selection look; the tags that hung on the border (and hit the eyebrow) are gone.
    @Test fun theOpenSideTileIsTheSelectionLook() {
        val sw = src("feature/calc/SideSwitch.kt")
        assertTrue("if (selected) SelectedNotch(pick.notch)" in sw)
        assertFalse("Modifier.border(3.dp" in sw)
        assertFalse("SideTag(" in sw)
        assertEquals("Editing", SIDE_EDITING)
        // Follow-up: the other tile says "Tap to edit" under its name, one line in the body face; the open one says nothing.
        assertEquals("Tap to edit", SIDE_HINT)
        // At 2x text the swap word would spill onto the defender tile: the glyph stands alone.
        assertTrue(swapWordShown(1.3f))
        assertFalse(swapWordShown(2f))
        assertTrue("if (!selected) FitText(SIDE_HINT, MaterialTheme.pokiType.body, color = hintInk)" in sw)
    }

    // Follow-up: scrolled, the slot editor's ⋯ menu starts with Mega (when it has one) and Shiny.
    @Test fun theCompactHeadersTogglesAreInTheMenu() {
        val stone = { id: String -> if (id == "garchompite") "Garchompite" else "Garchompite Z" }
        assertEquals("Mega Evolve" to "Gives it Garchompite", megaMenuRow(MegaToggle(false, listOf("garchompite")), "garchompite", stone))
        assertEquals("Mega Evolve" to "Choose a Mega Stone", megaMenuRow(MegaToggle(false, listOf("garchompite", "garchompitez")), "garchompite", stone))
        assertEquals("Undo Mega Evolution" to "Takes off Garchompite Z", megaMenuRow(MegaToggle(true, listOf("garchompite", "garchompitez")), "garchompitez", stone))
        assertEquals("Turn shiny on", shinyMenuLabel(false))
        assertEquals("Turn shiny off", shinyMenuLabel(true))
        val sheet = src("feature/teams/page/PokemonSheet.kt")
        assertTrue("(if (compact && own) headerToggleActions(view, stoneName" in sheet)
        assertTrue("Picker.MEGA -> ActionSheet(\"Which Mega?\"" in sheet)
    }

    // Item 10: the expanded header's actions are one scrolling row of chips; the compact row keeps only Undo and More.
    @Test fun theSlotHeaderActionsAreOneRowOfChips() {
        val header = src("feature/teams/page/SheetHeader.kt")
        assertTrue("horizontalScroll(rememberScrollState())" in header)
        assertTrue("HeaderChipButton(\"Calc\"" in header)
        assertFalse("FlowRow(" in header.substringAfter("} else {"))
        assertFalse("CompactToggle(" in header)
    }

    // Item 12: the calc draws the app's one HP bar (the team Damage tab already does).
    @Test fun theCalcUsesTheSharedHpBar() {
        assertTrue("HpBar(seg.safe.toFloat(), seg.rollEnd.toFloat(), sitrus" in src("feature/calc/CalcResultCard.kt"))
        assertTrue("HpBar(seg.safe.toFloat(), seg.rollEnd.toFloat(), sitrusTick = false" in src("feature/calc/CompareCard.kt"))
        assertTrue("HpBar(it.safe.toFloat(), it.rollEnd.toFloat()" in src("feature/teams/page/DamageTab.kt"))
    }
}
