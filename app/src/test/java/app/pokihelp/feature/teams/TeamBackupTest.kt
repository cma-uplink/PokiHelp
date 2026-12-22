package app.pokihelp.feature.teams

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.collection.OwnedAdded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class TeamBackupTest {
    private val rain = Team(
        "a", "Rain",
        List(6) { if (it == 0) TeamSlot("pelipper", "drizzle", "damprock", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0), listOf("hurricane", null, null, null)) else TeamSlot() },
        note = "Lead Pelipper", folder = "VGC",
    )
    private val sun = Team("b", "Sun")

    private fun ok(text: String) = decodeBackup(text) as BackupRead.Ok
    private fun bad(text: String) = (decodeBackup(text) as BackupRead.Bad).message

    @Test fun roundTripKeepsEveryField() {
        val r = ok(encodeBackup(listOf(rain, sun)))
        assertEquals(listOf(rain, sun), r.teams)
        assertEquals(0, r.skipped)
    }

    @Test fun garbageAndOtherJsonAreRejectedWithAPlainMessage() {
        listOf("", "hello", "{not json", "[]", "[1,2]", "null", "42", """{"teams":[]}""", """{"format":"something-else","version":1,"teams":[]}""",
            """{"format":"pokihelp-teams-backup","teams":[]}""", """{"format":"pokihelp-teams-backup","version":"one","teams":[]}""",
            """{"format":"pokihelp-teams-backup","version":1,"teams":{}}""", """{"format":"pokihelp-teams-backup","version":0,"teams":[]}""",
        ).forEach { assertEquals(it, NOT_A_BACKUP, bad(it)) }
    }

    @Test fun newerVersionAsksForAnUpdate() {
        assertTrue("newer" in bad("""{"format":"pokihelp-teams-backup","version":2,"teams":[]}"""))
    }

    @Test fun emptyAndAllBadBackupsSaySo() {
        assertEquals("This backup is empty.", bad("""{"format":"pokihelp-teams-backup","version":1,"teams":[]}"""))
        assertEquals("Nothing in this backup could be read.", bad("""{"format":"pokihelp-teams-backup","version":1,"teams":[1,{"name":"no id"}]}"""))
    }

    @Test fun badTeamsAreSkippedAndCounted() {
        val r = ok("""{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"Ok"},{"id":"b","name":"x","slots":[{"nature":"SPICY"}]},{"id":"","name":"blank id"},"str"]}""")
        assertEquals(listOf("Ok"), r.teams.map { it.name })
        assertEquals(3, r.skipped)
    }

    @Test fun handEditedTeamsAreNormalised() {
        val r = ok("""{"format":"pokihelp-teams-backup","version":1,"extra":true,"teams":[{"id":"a","name":"Odd","folder":"   ","note":"${"n".repeat(2000)}",
            "slots":[{"speciesId":"garchomp","moves":["earthquake"]},{},{},{},{},{},{},{}]}]}""")
        val t = r.teams.single()
        assertEquals(6, t.slots.size)
        assertEquals(listOf("earthquake", null, null, null), t.slots[0].moves)
        assertEquals(NOTE_MAX_CHARS, t.note.length)
        assertEquals(null, t.folder)
    }

    @Test fun tooBigIsRejected() {
        assertTrue("too big" in bad(" ".repeat(BACKUP_MAX_BYTES + 1)))
    }

    @Test fun mergeAddsNewSkipsIdenticalAndCopiesClashes() {
        var n = 0
        val changedRain = rain.copy(note = "Changed")
        val m = mergeRestored(listOf(rain, sun), listOf(sun, changedRain, Team("c", "Sand")), newId = { "new${n++}" })
        assertEquals(listOf("a", "b", "new0", "c"), m.teams.map { it.id })
        assertEquals("Rain copy", m.teams[2].name)
        assertEquals("Changed", m.teams[2].note)
        assertEquals(rain, m.teams[0]) // the existing team is never changed
        assertEquals(1, m.added); assertEquals(1, m.copies); assertEquals(1, m.alreadyHere)
    }

    @Test fun restoringAgainAfterAnEditAddsNoSecondCopy() {
        var n = 0
        val edited = listOf(rain.copy(note = "Edited"), sun)
        val once = mergeRestored(edited, listOf(rain, sun)) { "new${n++}" }
        assertEquals(1, once.copies)
        val twice = mergeRestored(once.teams, listOf(rain, sun)) { "new${n++}" }
        assertEquals(once.teams, twice.teams)
        assertEquals(2, twice.alreadyHere)
    }

    @Test fun duplicatesTheUserKeptAreAllRestored() {
        val dup = rain.copy(id = "a2", name = "Rain copy")
        assertEquals(listOf(rain, dup), mergeRestored(emptyList(), listOf(rain, dup)) { "x" }.teams)
    }

    @Test fun backupMessageCountsUnreadableTeams() {
        assertEquals("Backup saved.", backupMessage(0))
        assertEquals("Backup saved, but 2 teams couldn't be read and aren't in it.", backupMessage(2))
        assertEquals("Backup saved, but 1 team, some matches and some seasons couldn't be read and aren't in it.", backupMessage(1, listOf("matches", "seasons")))
    }

    @Test fun mergeNeverDropsExistingTeams() {
        val existing = listOf(rain, sun)
        assertEquals(existing, mergeRestored(existing, emptyList()) { "x" }.teams)
        assertEquals(existing, mergeRestored(existing, existing) { "x" }.teams.take(2))
    }

    @Test fun clashWithAFreeNameKeepsTheName() {
        val m = mergeRestored(listOf(rain), listOf(rain.copy(name = "Rain v2", note = "Changed"))) { "z" }
        assertEquals("Rain v2", m.teams[1].name)
    }

    @Test fun restoreMessages() {
        assertEquals("Restored 2 teams. 1 was added as a copy. 3 were already here. 1 couldn't be read.", restoreMessage(MergeResult(emptyList(), 1, 1, 3), 1))
        assertEquals("Nothing new to restore. 1 was already here.", restoreMessage(MergeResult(emptyList(), 0, 0, 1), 0))
        assertEquals("Restored 1 team.", restoreMessage(MergeResult(emptyList(), 1, 0, 0), 0))
    }

    @Test fun ownedRoundTripAndOlderBackupsHaveNone() {
        val b = OwnedBuild("b1", "Rain set", rain.slots[0])
        val owned = listOf(OwnedEntry("pelipper", listOf(b), 4), OwnedEntry("incineroar"))
        assertEquals(owned, ok(encodeBackup(listOf(rain), owned)).owned)
        assertEquals(emptyList<OwnedEntry>(), ok(encodeBackup(listOf(rain))).owned)
        assertTrue("\"owned\"" !in encodeBackup(listOf(rain)))
    }

    @Test fun ownedShinySurvivesBackup() {
        val b = OwnedBuild("b1", "Shiny set", rain.slots[0].copy(shiny = true))
        val owned = listOf(OwnedEntry("pelipper", listOf(b), 4, shiny = true))
        assertEquals(owned, ok(encodeBackup(listOf(rain), owned)).owned)
    }

    @Test fun ownedFromAHandEditedFileIsCleaned() {
        val text = """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}],"owned":[
            {"speciesId":"garchomp","builds":[{"id":"1","label":"${"x".repeat(40)}","slot":{"speciesId":"garchomp","moves":["earthquake"]}},
              {"id":"2","slot":{"speciesId":"pelipper"}}]},
            {"speciesId":""},{"speciesId":"bad","builds":[{"id":"1","slot":{"nature":"SPICY"}}]},{"speciesId":"garchomp"}]}"""
        val o = ok(text).owned.single()
        assertEquals("garchomp", o.speciesId)
        assertEquals(listOf("1"), o.builds.map { it.id })
        assertEquals(30, o.builds[0].label.length)
        assertEquals(listOf("earthquake", null, null, null), o.builds[0].slot.moves)
    }

    @Test fun restoreMessageSaysWhatMyPokemonGained() {
        assertEquals("Restored 1 team. Added 5 Pokémon and 2 builds to My Pokémon.", restoreMessage(MergeResult(emptyList(), 1, 0, 0), 0, OwnedAdded(emptyList(), 5, 2)))
        assertEquals("No new teams. 1 was already here. Added 1 build to My Pokémon.", restoreMessage(MergeResult(emptyList(), 0, 0, 1), 0, OwnedAdded(emptyList(), 0, 1)))
        assertEquals("Nothing new to restore. 1 was already here.", restoreMessage(MergeResult(emptyList(), 0, 0, 1), 0, OwnedAdded(emptyList(), 0, 0)))
        assertEquals("Restored 1 team. My Pokémon couldn't be restored.", restoreMessage(MergeResult(emptyList(), 1, 0, 0), 0, null, ownedFailed = true))
        assertEquals("No new teams. My Pokémon couldn't be restored.", restoreMessage(MergeResult(emptyList(), 0, 0, 0), 0, null, ownedFailed = true))
    }

    @Test fun restoreMessageSaysWhatElseCameBack() {
        val none = MergeResult(emptyList(), 0, 0, 0)
        assertEquals("Restored 1 team. Added 3 matches, 1 season and 2 favorites.", restoreMessage(none.copy(added = 1), 0, extras = ExtrasRestored(listOf("3 matches", "1 season", "2 favorites"))))
        assertEquals("No new teams. No room for 4 more. Couldn't restore seasons.", restoreMessage(none, 0, extras = ExtrasRestored(failed = listOf("seasons"), noRoom = 4)))
    }

    @Test fun badExtrasAreLeftOutAloneAndOldBackupsHaveNone() {
        assertTrue(ok("""{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}]}""").extras.isEmpty)
        val e = ok("""{"format":"pokihelp-teams-backup","version":1,"teams":[],"settings":7,"drills":{"best_SPEED":8,"best_OHKO":"x"},"favorites":["garchomp",{}],
            "matches":[{"id":"m","at":1,"format":"DOUBLES","result":"WIN"},{"id":"n","at":1,"format":"TRIPLES","result":"WIN"},3],
            "seasons":[{"id":"s","name":"S","start":"2026-12-01","end":"2026-12-31"},{"id":"t","name":"T","start":"soon","end":"later"}],
            "history":{"a":[{"id":"v","at":1,"team":{"id":"a","name":"A","slots":[]}},{"id":"w"}],"b":[]}}""").extras
        assertEquals(listOf("m"), e.matches.map { it.id })
        assertEquals(listOf("s"), e.seasons.map { it.id })
        assertEquals(mapOf("best_SPEED" to 8), e.drills)
        assertEquals(setOf("garchomp"), e.favorites)
        assertEquals(emptyMap<String, String>(), e.settings)
        assertEquals(6, e.history.getValue("a").single().team.slots.size) // versions are cleaned like teams
    }

    @Test fun aMyPokemonOnlyBackupRestores() {
        val r = ok("""{"format":"pokihelp-teams-backup","version":1,"teams":[],"owned":[{"speciesId":"garchomp"}]}""")
        assertEquals(emptyList<Any>(), r.teams)
        assertEquals(listOf("garchomp"), r.owned.map { it.speciesId })
        assertEquals("This backup is empty.", bad("""{"format":"pokihelp-teams-backup","version":1,"teams":[],"owned":[]}"""))
    }

    @Test fun shinyAndKeepSurviveBackup() {
        val t = rain.copy(slots = rain.slots.mapIndexed { i, s -> if (i == 0) s.copy(shiny = true, keep = setOf(1)) else s })
        assertEquals(listOf(t), ok(encodeBackup(listOf(t))).teams)
    }

    @Test fun backupsMadeBeforeShinyStillLoad() {
        val old = encodeBackup(listOf(rain)).replace(",\"shiny\":false,\"keep\":[]", "")
        assertFalse("shiny" in old)
        assertEquals(listOf(rain), ok(old).teams)
    }

    @Test fun handEditedKeepIsCleaned() {
        val text = encodeBackup(listOf(rain.copy(slots = rain.slots.mapIndexed { i, s -> if (i == 0) s.copy(keep = setOf(0, 7, -1)) else s })))
        assertEquals(setOf(0), ok(text).teams.single().slots[0].keep)
    }
}
