package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DividerTest {
    // Dashes mean a guess only (Q14); every divider is the solid PixelDivider.
    @Test fun noDashedDividersLeft() {
        val roots = listOf(File("src/main/java"), File("src/debug/java")) // the gallery is a caller too
        for (root in roots) assertTrue("scanned folder is missing: ${root.absolutePath}", root.isDirectory)
        val files = roots.flatMap { r -> r.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
        assertTrue("the walk found no sources", files.isNotEmpty())
        val left = files.filter { it.readText().contains("Dashed" + "Divider") }.map { it.path }
        assertTrue("still the old dashed divider in: $left", left.isEmpty())
    }
}
