package app.pokihelp.feature.calc

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CalcLayoutTest {
    // Hero ends at 600 px, switch starts at 700 px, pinned verdict is 160 px tall.
    @Test fun pinStateFollowsTheMeasuredEdges() {
        assertEquals(PinState(false, false), pinState(0, 600, 700, 160, pro = false))
        assertEquals(PinState(false, false), pinState(599, 600, 700, 160, pro = false))
        assertEquals(PinState(true, true), pinState(600, 600, 700, 160, pro = false))
        assertEquals(PinState(true, false), pinState(600, 600, 900, 160, pro = false)) // switch still below the pinned verdict
        assertEquals(PinState(true, true), pinState(740, 600, 900, 160, pro = false))
    }

    @Test fun proNeverPins() = assertEquals(PinState(false, false), pinState(5000, 600, 700, 160, pro = true))

    @Test fun oldCardsAreGoneAndNothingReadsTheLadderTag() {
        val calc = File("src/main/java/app/pokihelp/feature/calc")
        val all = calc.listFiles()!!.filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (gone in listOf("fun AttackerCard(", "fun DefenderCard(", "fun SwapButton(", "fun ItemStrip(", "fun MetaSpeedRow(", "fun AllSpSection(", "fun MoreConditions(")) assertFalse(gone, gone in all)
        assertFalse("usageTag" in all)
    }
}
