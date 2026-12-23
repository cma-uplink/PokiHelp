package app.pokihelp.feature.pro

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 9: the All tools list keeps every row, the team picker and its words. */
class ProHubStillPlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/pro/ProHubScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun everyToolRowAndTheTeamPickerAreStillPlaced() {
        for (piece in listOf("proHubSections()", "SectionHeader(", "ProToolRow(", "tool.line", "ActionSheet(\"Team sheet for\"",
            "Make a team first", "Team sheets print a saved team.", "breakAfterHyphen(", "PixelDivider()", "AppIconSize.header"))
            assertTrue("ProHubScreen lost $piece", piece in src)
    }
}
