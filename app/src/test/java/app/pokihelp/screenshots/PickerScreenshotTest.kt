package app.pokihelp.screenshots

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.feature.teams.page.GapsSheet
import app.pokihelp.feature.teams.page.GapsUi
import app.pokihelp.feature.teams.page.AbilityPickerPreview
import app.pokihelp.feature.teams.page.ItemPickerPreview
import app.pokihelp.feature.teams.page.MovePickerPreview
import app.pokihelp.feature.teams.page.MoveFilters
import app.pokihelp.feature.teams.page.MoveMark
import app.pokihelp.feature.teams.page.NaturePickerPreview
import org.junit.Test

/** The set pickers (their preview bodies) and the Check gaps sheet with two gaps and their fixes. */
class PickerScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun itemPicker() = snap("picker_item") { ItemPickerPreview(look.dark) }
    @Test fun movePicker() = snap("picker_move") { MovePickerPreview(look.dark) }
    @Test fun movePickerFilters() = snap("picker_move_filters") { MovePickerPreview(look.dark, filtersOpen = true, filters = MoveFilters(category = "Physical", marks = setOf(MoveMark.STAB))) }
    @Test fun naturePicker() = snap("picker_nature") { NaturePickerPreview(look.dark) }
    @Test fun abilityPicker() = snap("picker_ability") { AbilityPickerPreview(look.dark) }

    @Test fun checkGaps() {
        val slots: List<TeamSlot> = BrainFixtures.sun
        val name = { i: Int -> BrainFixtures.data.speciesById.getValue(slots[i].speciesId!!).name }
        fun fix(i: Int, from: String, to: String, why: String, gain: Double) =
            GapFix(FixKind.MOVE, "${name(i)}: $from → $to", why, gain, Change(i, ChangeKind.SET, name(i), from, to, why) { it })
        val report = GapReport(
            72.0,
            listOf(
                TeamGap("fakeout", "No Fake Out", 4.0, listOf(fix(1, "Protect", "Fake Out", "adds Fake Out", 3.2)), GapStage.DONE),
                TeamGap("weak-Ground", "Weak to Ground", 3.0, listOf(fix(0, "Protect", "Tailwind", "moves first against Ground attackers", 1.4)), GapStage.DONE),
            ),
        )
        snapScreen("check_gaps") { GapsSheet(GapsUi.Done(report, running = false), BrainFixtures.brain(), BrainFixtures.data, slots, {}, {}, {}) }
    }
}
