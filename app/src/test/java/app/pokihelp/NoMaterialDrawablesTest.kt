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
     * The exceptions: a notification's status-bar icon must be a resource. Only these exact lines, each in its own file: the
     * season reminders' icon generated from Bitto (SeasonIconTest) and the alerts' hand-drawn lantern (Notifier).
     */
    private fun isStatusIcon(f: File, line: String) = STATUS_ICONS[f.name] == line.trim()

    @Test fun eachStatusIconExceptionIsUsedExactlyOnce() {
        val uses = sources.walkTopDown().filter { it.extension == "kt" }.sumOf { f -> f.readLines().count { l -> isStatusIcon(f, l) } }
        assertEquals(STATUS_ICONS.size, uses)
    }

    private companion object {
        val STATUS_ICONS = mapOf(
            "SeasonReminderReceiver.kt" to ".setSmallIcon(R.drawable.ic_stat_season)",
            "Notifier.kt" to ".setSmallIcon(R.drawable.ic_stat_wardeko)",
        )
    }
}
