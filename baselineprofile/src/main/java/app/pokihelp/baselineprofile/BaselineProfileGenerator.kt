package app.pokihelp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the paths a player uses most: start, Home, Dex (scroll), a Pokémon page (each tab), Calc, Teams. Run it with
 * `./gradlew :app:generateReleaseBaselineProfile` on an API 28+ device (see README.md). A missing control is skipped, not a
 * failure: the profile only needs the code paths to run.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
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
        device.tapTab("Home")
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

    private fun UiDevice.scrollList() {
        val list = waitFor(By.scrollable(true)) ?: return
        list.setGestureMargin(displayWidth / 10)
        repeat(3) { list.fling(Direction.DOWN); waitForIdle() }
        repeat(3) { list.fling(Direction.UP); waitForIdle() }
    }

    private companion object {
        const val PACKAGE = "app.pokihelp"
    }
}
