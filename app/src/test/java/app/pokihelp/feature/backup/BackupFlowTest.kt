package app.pokihelp.feature.backup

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.StoreFile
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.feature.teams.BackupExtras
import app.pokihelp.feature.teams.BackupRead
import app.pokihelp.feature.teams.encodeBackup
import app.pokihelp.tempPrefsFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

/** Damaged data and what the user can do about it: nothing is emptied that is not filled again or asked for, and every damaged file can be saved. */
class BackupFlowTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    @After fun stop() = scope.cancel()

    private val aside = File(tempPrefsFile().path + ".aside").also { it.mkdirs() }
    private val teamsFile = tempPrefsFile().apply { writeText("damaged teams") }
    private val matchesFile = tempPrefsFile().apply { writeText("damaged matches") }
    private suspend fun damagedStore(key: String) = MemoryPrefsStore().apply { edit { it[stringPreferencesKey(key)] = "not json" } }

    private inner class Phone(val teams: TeamsStore, val matches: MatchLogStore) {
        val collection = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        private val damage = DamageCheck(teams, matches, collection, SeasonStore(MemoryPrefsStore()), BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), Preferences(MemoryPrefsStore()))
        val flow = BackupFlow(
            BackupService(teams, TeamSaver(teams, scope), collection, work = Dispatchers.Unconfined), damage,
            DamagedFiles(aside, mapOf(DamagedPart.Teams to teamsFile, DamagedPart.Matches to matchesFile)), scope, Dispatchers.Unconfined,
        )
        /** Start fresh works on a real I/O thread: waits until the flow has settled. */
        suspend fun settled(until: () -> Boolean) = withTimeout(10_000) { while (!until()) delay(10) }
        val message get() = flow.snackbar.currentSnackbarData?.visuals?.message
    }

    /** Teams and matches both damaged. */
    private suspend fun phone() = Phone(
        TeamsStore(damagedStore("teams_json"), StoreFile(teamsFile, aside), io = Dispatchers.Unconfined), MatchLogStore(damagedStore(MATCHES_KEY), StoreFile(matchesFile, aside)),
    ).also { p -> assertTrue(p.matches.state.first().error); p.flow.checkDamage(); p.settled { p.flow.damaged.size == 2 } }

    private val onlyTeams = encodeBackup(listOf(Team("a", "Rain")))

    @Test fun aRestoreEmptiesOnlyWhatTheFileFillsAgain() = runBlocking<Unit> {
        val p = phone()
        p.flow.restore(onlyTeams)
        p.settled { p.flow.sheet != null && !p.flow.restoring }
        assertEquals(listOf("Rain"), p.teams.teams.first().teams.map { it.name })
        assertTrue("the file has no matches, so they stay as they are", p.matches.state.first().error)
        assertEquals("damaged matches", matchesFile.readText())
        assertEquals("the question comes back for them", listOf(DamagedPart.Matches), p.flow.damaged)
        assertEquals(listOf("damaged teams"), aside.listFiles()!!.map { it.readText() })
    }

    @Test fun aRestoreAfterLaterWorksTheSame() = runBlocking<Unit> {
        val p = phone()
        p.flow.damaged = emptyList() // Later
        p.flow.restore(onlyTeams)
        p.settled { p.flow.sheet != null && !p.flow.restoring }
        assertEquals(1, (p.flow.sheet as BackupSheet.Restored).report.teams?.added)
        assertEquals(listOf("Rain"), p.teams.teams.first().teams.map { it.name })
    }

    @Test fun aWrongFileEmptiesNothing() = runBlocking<Unit> {
        val p = phone()
        p.flow.restore("garbage")
        p.settled { p.flow.sheet != null && !p.flow.restoring }
        assertTrue(p.flow.sheet is BackupSheet.BadFile)
        assertEquals(listOf(DamagedPart.Teams, DamagedPart.Matches), p.flow.damaged)
        assertEquals(0, aside.listFiles()!!.size)
    }

    @Test fun theQuestionComesOncePerStart() = runBlocking<Unit> {
        val p = phone()
        p.flow.damaged = emptyList() // Later
        p.flow.checkDamage() // a rotation draws the host again
        delay(100)
        assertEquals(emptyList<DamagedPart>(), p.flow.damaged)
    }

    @Test fun startFreshNamesThePartsItCouldNotEmpty() = runBlocking<Unit> {
        val p = phone()
        matchesFile.delete() // no copy can be made, so nothing is removed
        p.flow.startFresh()
        p.settled { p.message != null }
        assertEquals("Could not start fresh with matches. Nothing was changed there.", p.message)
        assertEquals(listOf(DamagedPart.Matches), p.flow.damaged)
        assertFalse(p.teams.teams.first().error)
    }

    @Test fun theDamagedFilesCanBeSavedBeforeAndAfterStartFresh() = runBlocking<Unit> {
        fun content(files: List<File>): List<String> {
            val out = ByteArrayOutputStream().also { zipFiles(files, it) }
            return ZipInputStream(out.toByteArray().inputStream()).use { zip -> generateSequence { zip.nextEntry }.map { zip.readBytes().decodeToString() }.toList() }
        }
        val p = phone()
        assertEquals(listOf("damaged teams", "damaged matches"), content(p.flow.damagedFiles()))
        p.flow.startFresh()
        p.settled { p.flow.damaged.isEmpty() }
        assertEquals(setOf("damaged teams", "damaged matches"), content(p.flow.damagedFiles()).toSet())
        p.flow.open()
        p.settled { p.flow.hasDamagedFiles }
        val healthy = Phone(TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), MatchLogStore(MemoryPrefsStore()))
        aside.listFiles()!!.forEach { it.delete() }
        healthy.flow.open()
        delay(200)
        assertFalse("no row without a damaged file", healthy.flow.hasDamagedFiles)
    }

    @Test fun whatAFileCanFillAgain() {
        fun parts(owned: List<OwnedEntry> = emptyList(), extras: BackupExtras = BackupExtras()) = BackupRead.Ok(emptyList(), 0, owned, extras).parts()
        assertEquals(emptySet<DamagedPart>(), parts())
        assertEquals(setOf(DamagedPart.MyPokemon), parts(owned = listOf(OwnedEntry("garchomp"))))
        assertEquals(setOf(DamagedPart.Matches), parts(extras = BackupExtras(matches = listOf(MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN)))))
        assertEquals(setOf(DamagedPart.Settings), parts(extras = BackupExtras(favorites = setOf("garchomp"))))
        assertEquals("drill scores mend themselves", emptySet<DamagedPart>(), parts(extras = BackupExtras(drills = mapOf("best_SPEED" to 1))))
    }

    private companion object { const val MATCHES_KEY = "matches_json" }
}
