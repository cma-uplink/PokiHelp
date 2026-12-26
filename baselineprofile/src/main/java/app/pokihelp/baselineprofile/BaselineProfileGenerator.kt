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

/**
 * Walks the paths a player uses most: start, Home, Dex (scroll), a Pokémon page (each tab), Calc, Teams, then the team tools:
 * Best 6 (build and save), every tab of the saved team, Check gaps, a member's Fit team and Choose Pokémon. Run it with
 * `./gradlew :app:generateReleaseBaselineProfile` on an API 28+ device (see README.md). A missing control is skipped, not a
 * failure: the profile only needs the code paths to run.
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
        device.waitFor(By.text("Venusaur"))?.click() ?: device.click(device.displayWidth / 2, device.displayHeight / 3)
        device.waitForIdle()
        listOf("Stats", "Usage", "Matchups", "Moves").forEach { tab ->
            device.waitFor(By.text(tab))?.click()
            device.waitForIdle()
        }
        device.pressBack()
        device.waitForIdle()

        device.tapTab("Calc")
        device.tapTab("Teams")
        device.teamTools()
        device.tapTab("Home")
    }

    /** Best 6 builds and saves a team (the brain's heaviest path), then the team page's tabs, Check gaps, Fit team and the picker. */
    private fun UiDevice.teamTools() {
        waitFor(By.descStartsWith("More"))?.click() ?: return
        waitForIdle()
        waitFor(By.text("Best 6"))?.click() ?: run { pressBack(); return }
        waitForIdle()
        waitFor(By.text("Build team"))?.click()
        waitFor(By.text("Save team"), 30_000)?.click() ?: run { pressBack(); return }
        waitForIdle()
        listOf("Defense", "Offense", "Threats", "Speed", "Damage", "Summary").forEach { tab ->
            waitFor(By.text(tab))?.click()
            waitForIdle()
        }
        waitFor(By.text("Check gaps"))?.let { gaps ->
            gaps.click()
            wait(Until.findObject(By.text("Apply")), 15_000)
            pressBack()
            waitForIdle()
        }
        waitFor(By.descStartsWith("Slot 1"))?.let { slot ->
            slot.click()
            waitForIdle()
            waitFor(By.text("Fit team"))?.let { it.click(); wait(Until.findObject(By.text("Fit team")), 10_000) }
            waitFor(By.text("Change"))?.let { change ->
                change.click()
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

    private fun UiDevice.waitFor(selector: BySelector, ms: Long = 3_000): UiObject2? = wait(Until.findObject(selector), ms)

    /** First launch asks for the format and the view, then offers pictures; an earlier answer skips them. */
    private fun UiDevice.passFirstRun() {
        repeat(2) { waitFor(By.text("Continue"), 2_000)?.click(); waitForIdle() }
        waitFor(By.textStartsWith("Later"), 2_000)?.click()
        waitForIdle()
    }

    private fun UiDevice.tapTab(label: String) {
        (waitFor(By.text(label)) ?: waitFor(By.desc(label), 1_000))?.click()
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
