package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcFormatTest {
    @Test fun rangeHasOneDecimalAndAnEnDash() {
        assertEquals("46.5–55.4%", formatRange(94 * 100.0 / 202, 112 * 100.0 / 202))
        assertEquals("0.0–0.0%", formatRange(0.0, 0.0))
        assertEquals("123.8–145.5%", formatRange(123.76, 145.54))
    }

    @Test fun headlineIsUpperCase() {
        assertEquals("GARCHOMP EARTHQUAKE → INCINEROAR", headline("Garchomp", "Earthquake", "Incineroar"))
    }

    @Test fun hpSegmentsSplitTheBar() {
        val s = hpSegments(94, 112, 202)
        assertEquals(90.0 / 202, s.safe, 1e-12)
        assertEquals(108.0 / 202, s.rollEnd, 1e-12)
        assertEquals(HpSegments(0.0, 0.0), hpSegments(250, 300, 202)) // always a OHKO
        assertEquals(HpSegments(1.0, 1.0), hpSegments(0, 0, 202))     // immune
        assertEquals(HpSegments(0.0, 0.5), hpSegments(101, 300, 202))
    }

    @Test fun previewDataGivesTheSameCalcAsRealData() {
        assertEquals(
            buildState(defaultInputs(RealData.data), RealData.data).result.rolls,
            buildState(defaultInputs(previewCalcData), previewCalcData).result.rolls,
        )
    }
}
