package app.pokihelp

import app.pokihelp.feature.teams.BACKUP_FORMAT
import app.pokihelp.feature.teams.BackupRead
import app.pokihelp.feature.teams.decodeBackup
import app.pokihelp.feature.teams.share.decodeTeamCode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIdentityTest {
    // Possessive, so a long line cannot overflow the stack.
    private val string = Regex(""""(?:[^"\\]++|\\.)*+"""")
    private val name = Regex("(?<![A-Za-z])Wardeko(?![A-Za-z])")

    @Test fun noHardcodedAppName() {
        val hits = File("src/main/java").walkTopDown().filter { it.extension == "kt" && it.name != "AppIdentity.kt" }
            .flatMap { f -> f.readLines().withIndex().filter { (_, l) -> string.findAll(l.substringBefore(" //")).any { name.containsMatchIn(it.value) } && !l.trimStart().startsWith("*") }
                .map { (i, l) -> "${f.path}:${i + 1}: ${l.trim()}" } }.toList()
        assertTrue("hardcoded name:\n${hits.joinToString("\n")}", hits.isEmpty())
        val xml = File("src/main/res/values/strings.xml").readText()
        assertEquals(AppIdentity.APP_NAME, Regex("""<string name="app_name">([^<]*)</string>""").find(xml)!!.groupValues[1])
    }

    @Test fun appNameIsTheChosenOne() {
        val decision = File("../docs/superpowers/specs/2026-12-21-naming-decision.md").readText()
        fun value(key: String) = Regex("^$key=(.+)$", RegexOption.MULTILINE).find(decision)!!.groupValues[1].trim()
        assertEquals(value("APP_NAME"), AppIdentity.APP_NAME)
        assertEquals(value("MASCOT_NAME"), AppIdentity.MASCOT_NAME)
    }

    @Test fun oldFormatsStillOpen() {
        assertEquals("pokihelp-teams-backup", BACKUP_FORMAT)
        val r = decodeBackup("""{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}]}""")
        assertTrue(r.toString(), r !is BackupRead.Bad)
        // A code written by an older version (prefix "PKH1:") unpacks to its Showdown text.
        assertEquals("=== [] Old ===\n\nGarchomp\n", decodeTeamCode("PKH1:s7W1VYiOVfDPSVGwtbXl4nJPLErOyM8t4AIA"))
    }
}
