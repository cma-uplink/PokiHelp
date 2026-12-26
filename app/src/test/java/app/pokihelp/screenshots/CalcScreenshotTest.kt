package app.pokihelp.screenshots

import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.CalcContent
import app.pokihelp.feature.calc.previewCalcState
import org.junit.Test

class CalcScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun calc() = snap("calc") { CalcContent(previewCalcState, object : CalcActions {}) }
}
