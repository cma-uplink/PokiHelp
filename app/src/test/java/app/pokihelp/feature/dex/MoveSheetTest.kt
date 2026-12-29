package app.pokihelp.feature.dex

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MoveSheetTest {
    private val eq = RealData.data.movesById.getValue("earthquake")

    @Test fun factsAreFiveColumnsWithLabels() {
        val f = moveFacts(eq)
        assertEquals(listOf("${eq.power}" to "Power", "${eq.accuracy}%" to "Accuracy", "${eq.pp}" to "PP", "0" to "Priority", "All others" to "Target"), f.columns)
        assertEquals("Power ${eq.power}, accuracy ${eq.accuracy} percent, ${eq.pp} PP, priority 0, target: ${targetLabel(eq.target)}", f.spoken)
        val protect = moveFacts(RealData.data.movesById.getValue("protect"))
        assertEquals(listOf("–", "–"), protect.columns.take(2).map { it.first })
        assertTrue("Power none" in protect.spoken && "never misses" in protect.spoken)
        val quick = RealData.data.movesById.values.first { it.priority > 0 }
        assertEquals("+${quick.priority}" to "Priority", moveFacts(quick).columns[3])
    }

    /** The column is a fifth of a phone: every target the game has gets a word or two, and no raw id shows. */
    @Test fun everyTargetHasAShortName() = RealData.data.moves.map { it.target }.distinct().forEach { assertTrue(it, targetShort(it).length <= 12 && targetShort(it)[0].isUpperCase()) }

    @Test fun bothSheetsDrawTheSameContent() {
        fun read(f: String) = File("src/main/java/app/pokihelp/feature/dex/$f").readText()
        assertTrue("MoveSheetContent(" in read("DexScreen.kt")); assertTrue("MoveHalfSheet(" in read("DetailMoves.kt"))
        // The page and the half sheet count the same learners: Champions Pokémon only.
        assertTrue("legalLearners(" in read("DexScreen.kt")); assertTrue("legalLearners(" in read("MoveSheetContent.kt")); assertFalse("moveLearners(" in read("DetailMoves.kt"))
        // DetailPreviewData keeps a real move description with the same words, so only the sheet files are read.
        val dir = File("src/main/java/app/pokihelp/feature/dex").listFiles()!!.filter { it.extension == "kt" }
        assertFalse("MoveSheetBody" in dir.joinToString("\n") { it.readText() })
        // DetailPreviewData keeps a real move description with the same words.
        assertFalse("No additional effect." in dir.filter { it.name != "DetailPreviewData.kt" }.joinToString("\n") { it.readText() })
    }
}
