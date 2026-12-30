package app.pokihelp.screenshots

import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.guide.GuideAskBody
import org.junit.Test

/** The question after first run, and where the guide is for who says no. */
class GuideAskScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun ask() = snap("guide_ask") { PixelDialogSurface { GuideAskBody(false, {}, {}, {}) } }
    @Test fun where() = snap("guide_where") { PixelDialogSurface { GuideAskBody(true, {}, {}, {}) } }
}
