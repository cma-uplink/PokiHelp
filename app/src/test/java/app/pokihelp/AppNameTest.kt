package app.pokihelp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app is called Bitto. Its old names (PokiHelp, 14bit Arena) may stay only where changing them would break something. */
class AppNameTest {
    private val oldName = Regex("""pokihelp|14bit[ _-]?arena""", RegexOption.IGNORE_CASE)
    private val allowed = listOf(
        """app[./]pokihelp\b""", // package id, and folders named after it
        """cma-uplink/PokiHelp\b""", """"cma-uplink", "PokiHelp"""", // the repository and its URLs
        "pokihelp-teams-backup", // backup format id: old backups must still open
        """\bPokiHelp(App|AppUi|Theme)\b""", """Theme\.PokiHelp\b""", // class and theme names, never shown
        """Formerly PokiHelp and 14bit Arena\.""", // README
    ).map(::Regex)

    private fun leftovers(text: String) = allowed.fold(text) { t, ok -> ok.replace(t, "") }.lines().filter(oldName::containsMatchIn)

    @Test fun nothingAUserSeesSaysAnOldName() {
        val files = listOf("src/main", "src/debug").flatMap { File(it).walkTopDown().filter { f -> f.extension in setOf("kt", "xml") } } +
            File("../.github/workflows/release.yml") + File("../README.md")
        assertTrue("wrong working directory", files.size > 100 && files.all { it.isFile })
        val offenders = files.flatMap { f -> leftovers(f.readText()).map { "${f.path}: ${it.trim()}" } }
        assertTrue("the app is called Bitto:\n${offenders.joinToString("\n")}", offenders.isEmpty())
    }

    @Test fun theCheckCatchesOldNamesNextToAllowedOnes() {
        for (s in listOf("Made with PokiHelp", "Close 14bit Arena", "14bit-Arena-1.apk", "pokihelp-backup-1.json", "app.pokihelp PokiHelp")) {
            assertEquals(listOf(s), leftovers(s).map { s })
        }
        assertEquals(emptyList<String>(), leftovers("Bitto by 14bit, https://github.com/cma-uplink/PokiHelp/releases, app.pokihelp.ui"))
    }

    @Test fun theLauncherLabelIsBitto() = assertTrue(File("src/main/res/values/strings.xml").readText().contains("<string name=\"app_name\">Bitto</string>"))
}
