package app.pokihelp.feature.dex

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MoveSheetTest {
    private val eq = RealData.data.movesById.getValue("earthquake")

    @Test fun factsAreBigNumbersWithLabels() {
        val f = moveFacts(eq)
        assertEquals(listOf("${eq.power}", "${eq.accuracy}", "${eq.pp}"), listOf(f.power, f.accuracy, f.pp))
        assertEquals("Power ${eq.power}, accuracy ${eq.accuracy}, ${eq.pp} PP", f.spoken)
        val protect = moveFacts(RealData.data.movesById.getValue("protect"))
        assertEquals("—", protect.power); assertEquals("—", protect.accuracy)
        assertTrue("Power none" in protect.spoken && "never misses" in protect.spoken)
    }

    @Test fun priorityAndTargetAreSmallLines() {
        assertEquals(listOf("Priority 0", "Target: ${targetLabel(eq.target)}"), moveSmallLines(eq))
        val quick = RealData.data.movesById.values.first { it.priority > 0 }
        assertEquals("Priority +${quick.priority}", moveSmallLines(quick)[0])
    }

    @Test fun bothSheetsDrawTheSameContent() {
        fun read(f: String) = File("src/main/java/app/pokihelp/feature/dex/$f").readText()
        assertTrue("MoveSheetContent(" in read("DexScreen.kt")); assertTrue("MoveSheetContent(" in read("DetailMoves.kt"))
        // DetailPreviewData keeps a real move description with the same words, so only the sheet files are read.
        val dir = File("src/main/java/app/pokihelp/feature/dex").listFiles()!!.filter { it.extension == "kt" }
        assertFalse("MoveSheetBody" in dir.joinToString("\n") { it.readText() })
        // DetailPreviewData keeps a real move description with the same words.
        assertFalse("No additional effect." in dir.filter { it.name != "DetailPreviewData.kt" }.joinToString("\n") { it.readText() })
    }
}
