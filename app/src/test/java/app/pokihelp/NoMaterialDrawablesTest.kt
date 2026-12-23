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
     * The exceptions: a notification's status-bar icon must be a resource, and so must a Glance widget's images (it renders through
     * RemoteViews, which show only resources or bitmaps). Only these exact lines: the season reminders' icon generated from Bitto
     * (SeasonIconTest), the alerts' hand-drawn lantern (Notifier), and the Meta now widget's plain card shape and grey placeholder
     * square (both our own XML shapes).
     */
    private fun isStatusIcon(f: File, line: String) = line.trim() in STATUS_ICONS[f.name].orEmpty()

    @Test fun eachStatusIconExceptionIsUsedExactlyOnce() {
        val uses = sources.walkTopDown().filter { it.extension == "kt" }.sumOf { f -> f.readLines().count { l -> isStatusIcon(f, l) } }
        assertEquals(STATUS_ICONS.values.sumOf { it.size }, uses)
    }

    private companion object {
        val STATUS_ICONS = mapOf(
            "SeasonReminderReceiver.kt" to listOf(".setSmallIcon(R.drawable.ic_stat_season)"),
            "Notifier.kt" to listOf(".setSmallIcon(R.drawable.ic_stat_wardeko)"),
            "MetaNowWidget.kt" to listOf(
                "Column(root.background(ImageProvider(R.drawable.widget_bg)).padding(horizontal = WIDGET_PAD_H.dp, vertical = WIDGET_PAD_V.dp).clickable(meta)) {",
                "provider = if (bitmap != null) ImageProvider(bitmap) else ImageProvider(R.drawable.widget_sprite_missing),",
            ),
        )
    }
}
