package app.pokihelp.feature.export

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamSheetStillPlacedTest {
    // Code only: import lines and comment lines don't count as "placed".
    private val src = File("src/main/java/app/pokihelp/feature/export/TeamSheetScreen.kt").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

    @Test fun theSheetScreenKeepsEveryPart() {
        for (piece in listOf("Open sheet", "Full sheet", "Full sheet adds nature, SP and stats.", "Add cheat sheet page", "SampleTag(", "HelpInTopBar(TEAM_SHEET_HELP)",
            "No meta data yet, so the speed order lists your team only.", "Name on the sheet", "isn't saved with the team", "Couldn't make the sheet. Go back and try again.",
            "Save PDF", "Image of page 1", "Save image", "Share image", "SAVE_FAILED", "This phone has no file picker.", "No Pokémon yet", "BottomActionBar(", "Color.White",
            "LargePicture("))
            assertTrue("TeamSheetScreen lost $piece", piece in src)
    }
}
