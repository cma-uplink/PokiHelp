package app.pokihelp

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage-2 guard (spec §3.2): all icons are drawn in code; Material drawables must not come back. Unit tests run in the app module. */
class NoMaterialDrawablesTest {
    private val sources = File("src/main/java")
    private val forbidden = Regex("""R\.drawable\.|painterResource|vectorResource""")

    @Test fun scansTheRealSourceTree() = assertTrue("wrong working directory", File(sources, "app/pokihelp").isDirectory)

    @Test fun noDrawableIconReferences() {
        val offenders = sources.walkTopDown().filter { it.extension == "kt" }
            // A notification's status-bar icon must be a resource; it may use the code-generated ic_launcher_monochrome only.
            .filter { f -> f.readLines().any { l -> forbidden.containsMatchIn(l) && !l.contains("setSmallIcon(R.drawable.ic_launcher_monochrome)") } }
            .map { it.path }.toList()
        assertTrue("draw icons in code (PixelIcons / VoxelIcons / Bitto), not drawables: $offenders", offenders.isEmpty())
    }
}
