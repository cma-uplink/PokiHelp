package app.pokihelp.feature.export

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamSheetStillPlacedTest {
    // Code only: import lines and comment lines don't count as "placed".
    private val src = File("src/main/java/app/pokihelp/feature/export/TeamSheetScreen.kt").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

    @Test fun theSheetScreenKeepsEveryPart() {
        for (piece in listOf("Open sheet", "Full sheet", "Adds nature and Stat Points to each Pokémon.", "Species, item, ability and moves: what an open team sheet shows.",
            "Add cheat sheet page", "Speed tiers and key calcs against the most used Pokémon.", "SampleTag(", "No meta data yet, so the speed tiers list your team only.",
            "calcNote(", "Name on sheet (optional)", "Printed on the sheet only. It isn't saved.", "Couldn't make the sheet. Go back and try again.",
            "The cheat sheet pages come after this one in the PDF.", "Save PDF", "Image of page 1", "Save image", "Share image", "SAVE_FAILED",
            "This phone has no file picker.", "No Pokémon yet", "BottomActionBar(", "Color.White"))
            assertTrue("TeamSheetScreen lost $piece", piece in src)
    }
}
