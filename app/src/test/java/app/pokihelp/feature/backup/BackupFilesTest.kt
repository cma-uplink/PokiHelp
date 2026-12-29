package app.pokihelp.feature.backup

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.feature.teams.BackupRead
import app.pokihelp.feature.teams.NOT_A_BACKUP
import app.pokihelp.feature.teams.decodeBackup
import app.pokihelp.feature.teams.encodeBackup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import app.pokihelp.core.data.StoreFile
import app.pokihelp.tempPrefsFile
import java.io.File

/** Files of this version and of older ones, and data on the phone that can't be read. */
class BackupFilesTest {
    private fun teams() = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
    /** A teams store whose saved text can't be read; its copy goes to a temp folder. */
    private suspend fun brokenTeams(): TeamsStore {
        val file = tempPrefsFile().apply { writeText("not json") }
        val aside = File(file.path + ".aside").apply { deleteOnExit() }
        return TeamsStore(MemoryPrefsStore().apply { edit { it[stringPreferencesKey("teams_json")] = "not json" } }, StoreFile(file, aside), io = Dispatchers.Unconfined)
    }
    private fun service(store: TeamsStore) = BackupService(store, TeamSaver(store, CoroutineScope(Dispatchers.Default)), work = Dispatchers.Unconfined, today = { LocalDate.of(2026, 12, 28) })

    @Test fun aBackupKeepsTheDayItWasMade() = runBlocking<Unit> {
        val store = teams().apply { update { listOf(Team("a", "Rain")) } }
        val json = service(store).backupJson().json
        assertEquals(LocalDate.of(2026, 12, 28), (decodeBackup(json) as BackupRead.Ok).savedAt)
        assertEquals(LocalDate.of(2026, 12, 28), (service(teams()).restore(json) as RestoreOutcome.Done).report.savedAt)
    }

    /** Word for word what 0.51.0 and 0.12.0 wrote: without a day, the oldest without My Pokémon and the rest. */
    @Test fun filesOfOlderVersionsStillRestore() = runBlocking<Unit> {
        for (json in listOf(
            """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"Rain","folder":"VGC","note":"n"}]}""",
            """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"Rain","folder":"VGC","note":"n"}],"owned":[],"favorites":["garchomp"],"settings":{"theme":"DARK"}}""",
        )) {
            val store = teams()
            val r = (service(store).restore(json) as RestoreOutcome.Done).report
            assertNull(r.savedAt)
            assertEquals(1, r.teams?.added)
            assertEquals(listOf(Team("a", "Rain", folder = "VGC", note = "n")), store.teams.first().teams)
        }
    }

    @Test fun aDayThatIsNoneIsLeftOut() {
        val r = decodeBackup("""{"format":"pokihelp-teams-backup","version":1,"savedAt":"soon","teams":[{"id":"a","name":"A"}]}""") as BackupRead.Ok
        assertNull(r.savedAt)
        assertEquals(1, r.teams.size)
    }

    @Test fun aWrongFileChangesNothing() = runBlocking<Unit> {
        val store = teams().apply { update { listOf(Team("a", "Rain")) } }
        var emptied = false
        assertEquals(RestoreOutcome.Bad(NOT_A_BACKUP), service(store).restore("garbage") { emptied = true })
        assertFalse("the damaged data goes only once the file is good", emptied)
        assertEquals(1, store.teams.first().teams.size)
    }

    @Test fun startFreshRunsBeforeAGoodFileIsRestored() = runBlocking<Unit> {
        val store = brokenTeams()
        assertTrue(store.teams.first().error)
        val r = service(store).restore(encodeBackup(listOf(Team("a", "Rain")))) { store.startFresh() }
        assertEquals(1, (r as RestoreOutcome.Done).report.teams?.added)
        assertEquals(listOf("Rain"), store.teams.first().teams.map { it.name })
    }

    private fun check(teams: TeamsStore, matches: MatchLogStore) = DamageCheck(
        teams, matches, CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), SeasonStore(MemoryPrefsStore()),
        BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), Preferences(MemoryPrefsStore()),
    )

    @Test fun onlyWhatIsDamagedIsNamedAndEmptied() = runBlocking<Unit> {
        val broken = brokenTeams()
        val matches = MatchLogStore(MemoryPrefsStore())
        val damage = check(broken, matches)
        assertEquals(listOf(DamagedPart.Teams), damage.find())
        assertEquals("nothing left over", emptyList<DamagedPart>(), damage.startFresh(damage.find()))
        assertEquals(emptyList<DamagedPart>(), damage.find())
        assertEquals("healthy data is never named", emptyList<DamagedPart>(), check(teams(), matches).find())
    }

    @Test fun theDamagedPartsInWords() {
        assertEquals("Teams and matches could not be read.", damageText(listOf(DamagedPart.Teams, DamagedPart.Matches)))
        assertEquals("The Don't suggest list could not be read.", damageText(listOf(DamagedPart.Blocks)))
        assertEquals("teams, matches and Don't suggest list", startFreshWords(listOf(DamagedPart.Teams, DamagedPart.Matches, DamagedPart.Blocks)))
    }
}
