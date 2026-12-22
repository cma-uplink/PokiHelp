package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q22: control heights are minimums, so text that grows at 1.3x is never clipped. */
class ControlSizesTest {
    private val names = "chipTile|iconTile|buttonTile|buttonCompact|segmentTrack"
    private val fixed = Regex("""(Modifier\.height|\.height|\.size)\([^)]*\b($names)\b""")

    @Test fun controlSizesAreMinimums() {
        val dir = File("src/main/java/app/pokihelp/core/designsystem/components")
        val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("wrong working directory: $dir", files.isNotEmpty())
        val bad = files.filter { fixed.containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("fixed control size in $bad", bad.isEmpty())
    }
}
