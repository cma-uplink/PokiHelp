package app.pokihelp.screenshots

import app.pokihelp.feature.settings.CreditsPage
import app.pokihelp.feature.settings.SOFTWARE_ROW
import app.pokihelp.feature.settings.parseNotices
import org.junit.Test
import java.io.File

class CreditsScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val notices = parseNotices(File("src/main/assets/licenses/notices.json").readText())
    @Test fun credits() = snap("credits") { CreditsPage(notices, {}) }
    @Test fun software() = snap("credits-software") { CreditsPage(notices, {}, startOpen = SOFTWARE_ROW) }
}
