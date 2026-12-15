package app.pokihelp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage-2 guard (spec §3.2): all icons are drawn in code; Material drawables must not come back. Unit tests run in the app module. */
class NoMaterialDrawablesTest {
    private val sources = File("src/main/java")
    private val forbidden = Regex("""R\.drawable\.|painterResource|vectorResource""")

    @Test fun scansTheRealSourceTree() = assertTrue("wrong working directory", File(sources, "app/pokihelp").isDirectory)

    @Test fun noDrawableIconReferences() {
        val offenders = sources.walkTopDown().filter { it.extension == "kt" }
            .filter { f -> f.readLines().any { l -> forbidden.containsMatchIn(l) && !isStatusIcon(f, l) } }
            .map { it.path }.toList()
        assertTrue("draw icons in code (PixelIcons / VoxelIcons / Bitto), not drawables: $offenders", offenders.isEmpty())
    }

    /**
     * The one exception: a notification's status-bar icon must be a resource. Only this exact line, only in the season
     * reminder file, and only the icon generated from Bitto (SeasonIconTest).
     */
    private fun isStatusIcon(f: File, line: String) = f.name == STATUS_ICON_FILE && line.trim() == STATUS_ICON_LINE

    @Test fun theStatusIconExceptionIsUsedExactlyOnce() {
        val uses = sources.walkTopDown().filter { it.extension == "kt" }.sumOf { f -> f.readLines().count { l -> isStatusIcon(f, l) } }
        assertEquals(1, uses)
    }

    private companion object {
        const val STATUS_ICON_FILE = "SeasonReminderReceiver.kt"
        const val STATUS_ICON_LINE = ".setSmallIcon(R.drawable.ic_stat_season)"
    }
}
