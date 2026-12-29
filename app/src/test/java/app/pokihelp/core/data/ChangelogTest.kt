package app.pokihelp.core.data

import app.pokihelp.BuildConfig
import app.pokihelp.MemoryPrefsStore
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {
    private val sample = """
        |# Changelog
        |
        |Some intro text that is not a release.
        |
        |## 0.29.0
        |
        |- Team Speed tab: a new Speed line.
        |- Improve team: tries swaps.
        |
        |## 0.28.1 (fix)
        |* A star bullet counts too.
        |- A bullet that wraps
        |  onto a second line.
        |Stray text under a release is ignored.
        |
        |## Unreleased ideas
        |- Not a version: dropped.
        |
        |## 0.27.0
        |
        |-
        |- Last one.
    """.trimMargin()

    @Test fun sectionsComeInFileOrderWithTheirBullets() {
        val r = parseChangelog(sample)
        assertEquals(listOf("0.29.0", "0.28.1", "0.27.0"), r.map { it.version })
        assertEquals(listOf("Team Speed tab: a new Speed line.", "Improve team: tries swaps."), r[0].lines)
        assertEquals(listOf("A star bullet counts too.", "A bullet that wraps onto a second line."), r[1].lines)
        assertEquals(listOf("Last one."), r[2].lines) // an empty bullet is dropped
    }

    @Test fun windowsLineEndsAndEmptyTextParse() {
        assertEquals(listOf(Release("1.0.0", listOf(NoteGroup(null, listOf("A", "B"))))), parseChangelog("## 1.0.0\r\n\r\n- A\r\n- B\r\n"))
        assertEquals(emptyList<Release>(), parseChangelog(""))
        assertEquals(emptyList<Release>(), parseChangelog("just words\n- a bullet with no release"))
    }

    @Test fun theBundledChangelogHasNotesForThisVersion() {
        val releases = parseChangelog(File("../CHANGELOG.md").readText())
        assertTrue(releases.size > 10)
        assertTrue(releases.all { it.lines.isNotEmpty() })
        assertEquals(BuildConfig.VERSION_NAME, releases.first().version)
        val (current, older) = notesFor(releases, BuildConfig.VERSION_NAME)
        assertEquals(BuildConfig.VERSION_NAME, current?.version)
        assertEquals(releases.drop(1), older)
    }

    @Test fun notesForPicksTheVersionAndTheOlderOnes() {
        val r = parseChangelog(sample)
        assertEquals("0.28.1" to listOf("0.27.0"), notesFor(r, "0.28.1").let { (c, o) -> c?.version to o.map { it.version } })
        assertEquals(null to listOf("0.29.0", "0.28.1", "0.27.0"), notesFor(r, "9.9.9").let { (c, o) -> c?.version to o.map { it.version } })
        assertEquals(null to listOf("0.28.1", "0.27.0"), notesFor(r, "0.28.5").let { (c, o) -> c?.version to o.map { it.version } }) // no notes: never another version's as its own
        assertEquals(null to emptyList<Release>(), notesFor(emptyList(), "1.0.0"))
    }

    @Test fun aReleaseCanHaveADayAndGroups() {
        val r = parseChangelog("## 0.51.0 (2026-12-28)\n- Loose note.\n### New\n- A\n### Empty\n### Fixed\n- B\n  goes on\n## 0.50.0\n- C")
        assertEquals(listOf("0.51.0" to "2026-12-28", "0.50.0" to null), r.map { it.version to it.date })
        assertEquals(listOf(NoteGroup(null, listOf("Loose note.")), NoteGroup("New", listOf("A")), NoteGroup("Fixed", listOf("B goes on"))), r[0].groups)
        assertEquals(listOf("Loose note.", "A", "B goes on"), r[0].lines)
    }

    /** The workflow's check takes only the bare version after "## ", so the day has its own heading; older app versions skip "#" lines. */
    @Test fun theDayCanBeAHeadingOfItsOwn() {
        val r = parseChangelog("## 0.51.0\n### 2026-12-28\n### New\n- A\n## 0.50.0\n- C")
        assertEquals(listOf(Release("0.51.0", listOf(NoteGroup("New", listOf("A"))), "2026-12-28"), Release("0.50.0", listOf(NoteGroup(null, listOf("C"))))), r)
        assertEquals("2026-12-28", parseReleaseNotes("0.51.0", "### 2026-12-28\n### New\n- A").date)
    }

    @Test fun aReleaseSurvivesARotation() {
        val r = Release("0.51.0", listOf(NoteGroup(null, listOf("Loose.")), NoteGroup("New", listOf("A", "B")), NoteGroup("Fixed", listOf("C"))), "2026-12-28")
        assertEquals(r, parseReleaseNotes(r.version, changelogText(r)))
        assertEquals(r.copy(date = null), parseReleaseNotes(r.version, changelogText(r.copy(date = null))))
    }

    /** The release workflow greps for "## <version>" alone on its line and cuts the notes there. */
    @Test fun theNewestReleasesHaveTheirDayAndGroups() {
        val text = File("../CHANGELOG.md").readText()
        assertTrue(Regex("(?m)^## ${Regex.escape(BuildConfig.VERSION_NAME)}\\r?$").containsMatchIn(text))
        for (r in parseChangelog(text).filter { !isNewerVersion("0.48.0", it.version) }) {
            assertTrue(r.version, r.date != null)
            assertTrue(r.version, r.groups.all { it.title in listOf("New", "Better", "Fixed") })
        }
    }

    @Test fun aNewerVersionsNotesReadTheSameWay() {
        assertEquals(Release("0.52.0", listOf(NoteGroup("New", listOf("A")), NoteGroup("Fixed", listOf("B")))), parseReleaseNotes("0.52.0", "## New\r\n- A\r\n\r\n### Fixed\r\n- B"))
        assertEquals(Release("0.52.0", emptyList()), parseReleaseNotes("0.52.0", ""))
    }

    @Test fun versionsCompareByNumberNotText() {
        assertTrue(isNewerVersion("0.30.0", "0.29.0"))
        assertTrue(isNewerVersion("0.10.0", "0.9.5"))
        assertTrue(isNewerVersion("1.0.0", "0.99.99"))
        assertFalse(isNewerVersion("0.29.0", "0.29.0"))
        assertFalse(isNewerVersion("0.28.0", "0.29.0"))
        assertFalse(isNewerVersion("junk", "0.29.0"))
        assertFalse(isNewerVersion("0.29.0", "junk"))
        assertEquals("0.29.0", versionNameOf(2900))
        assertEquals("1.2.3", versionNameOf(10203))
    }

    @Test fun firstInstallIsSeenAndAnUpdateLeavesTheDot() {
        // First install: no record of any earlier run, so this version counts as seen.
        assertEquals("0.30.0", whatsNewSeenAtStart(seen = null, current = "0.30.0", previousCode = null))
        // An update from a version before the bell: the earlier version is the one last seen, so the dot shows.
        assertEquals("0.29.0", whatsNewSeenAtStart(seen = null, current = "0.30.0", previousCode = 2900))
        // A downgrade or the same version again: nothing new to show.
        assertEquals("0.30.0", whatsNewSeenAtStart(seen = null, current = "0.30.0", previousCode = 3000))
        assertEquals("0.30.0", whatsNewSeenAtStart(seen = null, current = "0.30.0", previousCode = 3100))
        // Already recorded: left alone, opened or not.
        assertNull(whatsNewSeenAtStart(seen = "0.29.0", current = "0.30.0", previousCode = 2900))
    }

    @Test fun theDotShowsOnlyWhenThisVersionIsNewerThanTheSeenOne() {
        assertTrue(whatsNewDot(current = "0.30.0", seen = "0.29.0"))
        assertFalse(whatsNewDot(current = "0.30.0", seen = "0.30.0"))
        assertFalse(whatsNewDot(current = "0.29.0", seen = "0.30.0"))
        assertFalse(whatsNewDot(current = "0.30.0", seen = null)) // not read yet: no flash of a dot
    }

    @Test fun openingTheSheetMarksThisVersionSeen() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.whatsNewSeen.first())
        p.setWhatsNewSeen("0.29.0")
        assertTrue(whatsNewDot("0.30.0", p.whatsNewSeen.first()))
        p.setWhatsNewSeen("0.30.0")
        assertFalse(whatsNewDot("0.30.0", p.whatsNewSeen.first()))
    }
}
