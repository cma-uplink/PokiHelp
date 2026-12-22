package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DividerTest {
    // Dashes mean a guess only (Q14); every divider is the solid PixelDivider.
    @Test fun noDashedDividersLeft() {
        val left = File("src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.readText().contains("Dashed" + "Divider") }
            .map { it.path }.toList()
        assertTrue("still the old dashed divider in: $left", left.isEmpty())
    }
}
