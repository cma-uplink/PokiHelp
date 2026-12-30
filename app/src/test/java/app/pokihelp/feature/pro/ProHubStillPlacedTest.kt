package app.pokihelp.feature.pro

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 9: the All tools list keeps every row and its words. */
class ProHubStillPlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/pro/ProHubScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun everyToolRowIsStillPlaced() {
        for (piece in listOf("proHubSections()", "SectionLabel(", "ToolTileWide(tool.meaning, tool.title", "tool.line")) // the tile draws the icon itself
            assertTrue("ProHubScreen lost $piece", piece in src)
    }
}
