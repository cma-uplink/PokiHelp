package app.pokihelp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * Walks the paths a player uses most: start, Home, Dex (scroll), a Pokémon page (each tab), Calc, Teams, then the team tools:
 * Build a team (a strong one, saved), every tab of the saved team, Improve this team, a member's Tune this set and Choose Pokémon. Run it with
 * `./gradlew :app:generateReleaseBaselineProfile` on an API 28+ device (see README.md). Most missing controls
 * are skipped; the way to a saved team is not, or the profile would leave out the page used most without anyone noticing.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun startupAndCommonScreens() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.passFirstRun()

        device.tapTab("Dex")
        device.scrollList()
        // The first Pokémon in the list opens its page; then every tab of it.
        if (!device.tap(By.text("Venusaur"))) device.click(device.displayWidth / 2, device.displayHeight / 3)
        device.waitForIdle()
        listOf("Stats", "Usage", "Matchups", "Moves").forEach { tab ->
            device.tap(By.text(tab))
            device.waitForIdle()
        }
        device.pressBack()
        device.waitForIdle()

        device.tapTab("Calc")
        device.tapTab("Teams")
        device.teamTools()
        device.tapTab("Home")
    }

    /** The builder finds a strong team and saves it (the brain's heaviest path), then the team page's tabs, Improve this team, Tune this set and the picker. */
    private fun UiDevice.teamTools() {
        check(tap(By.desc("Build a team"))) { "No Build a team button on Teams: the walk no longer fits the app" }
        waitForIdle()
        check(tap(By.text(Pattern.compile("Build me a strong team|Strong team")))) { "The builder has no strong team to offer" }
        // Saving opens the team at once.
        check(tap(By.text(Pattern.compile("Save( team)?")), 180_000)) { "The builder gave no team to save" }
        waitForIdle()
        check(waitFor(By.text("Threats"), 5_000) != null) { "The saved team can't be opened" }
        waitForIdle()
        listOf("Defense", "Offense", "Threats", "Speed", "Damage", "Summary").forEach { tab ->
            tap(By.text(tab))
            waitForIdle()
        }
        if (tap(By.text("Improve this team"))) {
            waitForIdle()
            if (tap(By.text("Start"))) wait(Until.findObject(By.text("Apply")), 30_000)
            pressBack()
            waitForIdle()
        }
        if (tap(By.descStartsWith("Slot 1"))) {
            waitForIdle()
            if (tap(By.text("Tune this set"))) {
                waitForIdle()
                pressBack()
                waitForIdle()
            }
            if (tap(By.text("Change"))) {
                waitForIdle()
                scrollList()
                pressBack()
                waitForIdle()
            }
            pressBack()
            waitForIdle()
        }
        pressBack()
        waitForIdle()
    }

    /** Taps what [selector] finds; false when it isn't there. Compose may redraw it between finding and tapping, so it is found again then. */
    private fun UiDevice.tap(selector: BySelector, ms: Long = 3_000): Boolean {
        repeat(5) {
            try {
                (waitFor(selector, ms) ?: return false).click()
                return true
            } catch (_: StaleObjectException) {
                waitForIdle()
            }
        }
        return false
    }

    private fun UiDevice.waitFor(selector: BySelector, ms: Long = 3_000): UiObject2? = wait(Until.findObject(selector), ms)

    /** First launch asks for the format and the view, then offers pictures and shows the tour; an earlier answer skips them. */
    private fun UiDevice.passFirstRun() {
        repeat(2) { tap(By.text("Next"), 2_000); waitForIdle() }
        tap(By.textStartsWith("Later"), 2_000)
        waitForIdle()
        tap(By.desc("Skip the tour"), 2_000)
        waitForIdle()
    }

    private fun UiDevice.tapTab(label: String) {
        if (!tap(By.text(label))) tap(By.desc(label), 1_000)
        waitForIdle()
    }

    /** Flings the screen's list down and back. Compose rebuilds the node as it scrolls, so it is found again before each fling. */
    private fun UiDevice.scrollList() {
        fun fling(direction: Direction) {
            try {
                val list = waitFor(By.scrollable(true), 1_000) ?: return
                list.setGestureMargin(displayWidth / 10)
                list.fling(direction)
            } catch (_: StaleObjectException) {
                // The list moved under us: the next fling finds it again.
            }
            waitForIdle()
        }
        repeat(3) { fling(Direction.DOWN) }
        repeat(3) { fling(Direction.UP) }
    }

    private companion object {
        const val PACKAGE = "app.pokihelp"
    }
}
