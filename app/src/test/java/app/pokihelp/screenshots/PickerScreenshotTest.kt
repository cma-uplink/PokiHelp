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
import app.pokihelp.core.domain.brain.gradeOf
import app.pokihelp.feature.teams.page.GapsSheet
import app.pokihelp.feature.teams.page.GapsUi
import org.junit.Test

/** The Check gaps sheet with two gaps and their fixes. The set pickers are centred cards now: PickerDialogScreenshotTest. */
class PickerScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun checkGaps() {
        val slots: List<TeamSlot> = BrainFixtures.sun
        val name = { i: Int -> BrainFixtures.data.speciesById.getValue(slots[i].speciesId!!).name }
        fun fix(i: Int, from: String, to: String, why: String, gain: Double) =
            GapFix(FixKind.MOVE, "${name(i)}: $from → $to", why, gain, Change(i, ChangeKind.SET, name(i), from, to, why) { it }, grade = gradeOf(72.0 + gain, 6, null))
        val report = GapReport(
            72.0,
            listOf(
                TeamGap("fakeout", "No Fake Out", 4.0, listOf(fix(1, "Protect", "Fake Out", "adds Fake Out", 3.2)), GapStage.DONE),
                TeamGap("weak-Ground", "Weak to Ground", 3.0, listOf(fix(0, "Protect", "Tailwind", "moves first against Ground attackers", 1.4)), GapStage.DONE),
            ),
            beforeGrade = gradeOf(72.0, 6, null),
        )
        snapScreen("check_gaps") { GapsSheet(GapsUi.Done(report, running = false), null, BrainFixtures.brain(), BrainFixtures.data, slots, {}, { true }, {}, {}, startOpen = report.gaps.first().key) }
    }
}
