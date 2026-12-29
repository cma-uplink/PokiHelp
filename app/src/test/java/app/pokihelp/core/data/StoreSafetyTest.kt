package app.pokihelp.core.data

import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.coroutineScope
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.SlowStore
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.tempPrefsFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import androidx.datastore.preferences.core.Preferences as Prefs

/** What every store of user data must survive (J7a): the app killed mid-write, a damaged file, and the screen going away mid-save. */
class StoreSafetyTest {
    /** One store under test: [save] adds an entry, [ids] lists what is stored, [error] is "couldn't read". */
    private class Case(val name: String, val save: suspend (String) -> Boolean, val ids: suspend () -> List<String>, val error: suspend () -> Boolean)

    private fun cases(ds: () -> DataStore<Prefs>): List<Case> {
        val teams = TeamsStore(ds())
        val owned = CollectionStore(ds())
        val matches = MatchLogStore(ds())
        val seasons = SeasonStore(ds())
        return listOf(
            Case("teams", { id -> teams.update { it + Team(id, id) } }, { teams.teams.first().teams.map { it.id } }, { teams.teams.first().error }),
            Case("owned", { id -> owned.update { it + OwnedEntry(id) } }, { owned.state.first().entries.map { it.speciesId } }, { owned.state.first().error }),
            Case("matches", { id -> matches.update { it + MatchRecord(id, 1, BattleFormat.DOUBLES, MatchResult.WIN) } }, { matches.state.first().matches.map { it.id } }, { matches.state.first().error }),
            Case("seasons", { id -> seasons.update { it + Season(id, id, "2026-12-01", "2026-12-31") } }, { seasons.state.first().seasons.map { it.id } }, { seasons.state.first().error }),
        )
    }

    /** Runs [block] with a file-backed store that is closed after, so the next one can open the same file (a new app process). */
    private suspend fun <T> process(file: File, block: suspend (DataStore<Prefs>) -> T): T {
        val job = Job()
        try { return block(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }) } finally { job.cancelAndJoin() }
    }

    @Test fun aWriteCutOffByAKillLeavesTheLastGoodSave() = runBlocking {
        for (i in 0..3) {
            val file = tempPrefsFile()
            process(file) { ds -> assertTrue(cases { ds }[i].save("a")) }
            // DataStore writes "<name>.tmp", syncs it, then renames: a kill leaves half a tmp beside the untouched file.
            File(file.path + ".tmp").writeBytes(file.readBytes().let { it.copyOf(it.size / 2) })
            // Read only: File.renameTo can't replace an existing file on a Windows test machine (it can on Android).
            process(file) { ds -> cases { ds }[i].let { c -> assertEquals(c.name, listOf("a"), c.ids()) } }
        }
    }

    @Test fun aHalfWrittenTmpLeftByAKillNeverBlocksTheNextSave() = runBlocking {
        val file = tempPrefsFile()
        File(file.path + ".tmp").writeBytes(ByteArray(40) { 9 })
        process(file) { ds -> val c = cases { ds }[0]; assertTrue(c.save("a")); assertEquals(listOf("a"), c.ids()) }
    }

    @Test fun aDamagedFileIsReportedAndNeverReplaced() = runBlocking {
        for (i in 0..3) {
            val file = tempPrefsFile()
            process(file) { ds -> cases { ds }[i].save("a") }
            val damaged = file.readBytes().let { it.copyOf(it.size / 2) }
            file.writeBytes(damaged)
            process(file) { ds ->
                val c = cases { ds }[i]
                assertTrue(c.name, c.error())
                assertFalse(c.name, c.save("b"))
            }
            assertArrayEquals(damaged, file.readBytes())
        }
    }

    private fun asideDir() = File(tempPrefsFile().path + ".aside").also { it.mkdirs(); it.deleteOnExit() }

    @Test fun startFreshKeepsTheDamagedFileAndOpenScreensRecover() = runBlocking {
        val file = tempPrefsFile()
        val dir = asideDir()
        process(file) { ds -> TeamsStore(ds).update { listOf(Team("a", "A")) } }
        val damaged = file.readBytes().let { it.copyOf(it.size / 2) }
        file.writeBytes(damaged)
        val older = File(dir, "${file.name}-5.copy").apply { writeText("an older damaged copy") }
        process(file) { ds ->
            val store = TeamsStore(ds, StoreFile(file, dir) { 7L })
            val seen = MutableStateFlow<TeamsState?>(null)
            val screen = launch(Dispatchers.Default) { store.teams.collect { seen.value = it } }
            withTimeout(5_000) { seen.first { it?.error == true } }
            assertTrue(store.startFresh())
            withTimeout(5_000) { seen.first { it == TeamsState(emptyList()) } }
            val copy = File(dir, "${file.name}-7.copy")
            assertArrayEquals("the newest damaged file is kept", damaged, copy.readBytes())
            assertEquals("an older copy is never overwritten", "an older damaged copy", older.readText())
            assertTrue(store.update { it + Team("b", "B") })
            withTimeout(5_000) { seen.first { s -> s?.teams?.map { it.id } == listOf("b") } }
            assertTrue("a healthy store is left alone", store.startFresh())
            assertEquals(listOf("b"), store.teams.first().teams.map { it.id })
            assertEquals(2, dir.listFiles()!!.size)
            screen.cancelAndJoin()
        }
    }

    @Test fun startFreshClearsOnlyTheDamagedListOfAGoodFile() = runBlocking {
        val ds = MemoryPrefsStore()
        val file = tempPrefsFile().also { it.writeText("the file") }
        val dir = asideDir()
        val p = Preferences(ds, StoreFile(file, dir) { 1L })
        assertEquals(SettingsDamage.NONE, p.damage.first())
        p.setFavorite("garchomp", true)
        p.updateSavedCalcs { "not json" }
        assertEquals(SettingsDamage.SAVED_CALCS, p.damage.first())
        assertTrue(p.startFresh())
        assertEquals(SettingsDamage.NONE, p.damage.first())
        assertEquals(null, p.savedCalcs.first())
        assertEquals(setOf("garchomp"), p.favoriteSpecies.first())
        assertEquals("the file", File(dir, "${file.name}-1.copy").readText())
        assertEquals(SettingsDamage.WHOLE_FILE, Preferences(FlakyStore(failReads = true)).damage.first())
    }

    @Test fun startFreshChangesNothingWhenTheCopyFails() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("teams_json")] = "not json" }
        val store = TeamsStore(ds, StoreFile(tempPrefsFile(), asideDir())) // no file there to copy
        assertFalse(store.startFresh())
        assertEquals("not json", ds.data.first()[stringPreferencesKey("teams_json")])
    }

    @Test fun atMostThreeDamagedCopiesAreKeptTheOldestGoFirst() = runBlocking {
        val file = tempPrefsFile()
        val dir = asideDir()
        var now = 0L
        val ds = MemoryPrefsStore()
        val store = TeamsStore(ds, StoreFile(file, dir) { now })
        for (t in 1L..4L) {
            now = t * 1_000
            file.writeText("damaged $t")
            ds.edit { it[stringPreferencesKey("teams_json")] = "not json" }
            assertTrue(store.startFresh())
        }
        assertEquals(listOf("damaged 2", "damaged 3", "damaged 4"), dir.listFiles()!!.sortedBy { it.name.substringAfterLast('-').removeSuffix(".copy").toLong() }.map { it.readText() })
    }

    @Test fun versionsOfLostTeamsAreKeptForThirtyDaysAfterStartFresh() = runBlocking {
        val dir = asideDir()
        val day = 24 * 60 * 60 * 1000L
        var now = 0L
        val file = StoreFile(tempPrefsFile().also { it.writeText("x") }, dir) { now }
        assertFalse(file.keepLostVersions())
        file.startFresh(MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey("k")] = "bad" } }, stringPreferencesKey("k")) { it == null }
        now = 29 * day
        assertTrue(file.keepLostVersions())
        now = 31 * day
        assertFalse(file.keepLostVersions())
    }

    @Test fun versionsStayAfterTheTeamsStartFresh() = runBlocking {
        val ds = MemoryPrefsStore()
        TeamHistoryStore(ds, emptyFlow(), this).merge(mapOf("a" to listOf(TeamVersion("v", 1, Team("a", "A")))))
        coroutineScope { TeamHistoryStore(ds, flowOf(TeamsState(emptyList())), this, keepOrphans = { true }) }
        assertEquals(1, TeamHistoryStore(ds, emptyFlow(), this).versions("a").first().versions.size)
        coroutineScope { TeamHistoryStore(ds, flowOf(TeamsState(emptyList())), this) } // the usual clean-up of deleted teams
        assertEquals(0, TeamHistoryStore(ds, emptyFlow(), this).versions("a").first().versions.size)
    }

    /** The clean-up can wait for the match log. A team made meanwhile, or brought back by a restore, keeps its versions. */
    @Test fun aTeamMadeWhileTheCleanUpWaitsKeepsItsVersions() = runBlocking {
        val ds = MemoryPrefsStore()
        val teams = MutableStateFlow(TeamsState(emptyList()))
        coroutineScope {
            TeamHistoryStore(ds, teams, this, keepOrphans = {
                TeamHistoryStore(ds, emptyFlow(), this).merge(mapOf("a" to listOf(TeamVersion("v", 1, Team("a", "A")))))
                teams.value = TeamsState(listOf(Team("a", "A")))
                false
            })
        }
        assertEquals(1, TeamHistoryStore(ds, emptyFlow(), this).versions("a").first().versions.size)
    }

    @Test fun leavingTheScreenMidSaveStillSaves() = runBlocking {
        for (i in 0..3) {
            val slow = SlowStore()
            val c = cases { slow }[i]
            val screen = launch(start = CoroutineStart.UNDISPATCHED) { c.save("a") }
            screen.cancel()
            slow.gate.complete(Unit)
            screen.join()
            assertEquals(c.name, listOf("a"), c.ids())
        }
    }

    @Test fun quickEditsFromTwoScreensAreBothKept() = runBlocking {
        for (c in cases { MemoryPrefsStore() }) {
            (1..50).map { n -> launch(Dispatchers.Default) { c.save("e$n") } }.forEach { it.join() }
            assertEquals(c.name, 50, c.ids().size)
        }
    }

    @Test fun settingsSurviveLeavingTheScreenMidSave() = runBlocking {
        val slow = SlowStore()
        val p = Preferences(slow)
        val screen = launch(start = CoroutineStart.UNDISPATCHED) { p.setFavorite("garchomp", true) }
        val calc = launch(start = CoroutineStart.UNDISPATCHED) { p.updateSavedCalcs { "[]" } }
        screen.cancel(); calc.cancel()
        slow.gate.complete(Unit)
        screen.join(); calc.join()
        assertEquals(setOf("garchomp"), p.favoriteSpecies.first())
        assertEquals("[]", p.savedCalcs.first())
    }

    @Test fun unreadableSettingsShowDefaultsAndAFailedSaveIsReportedNotThrown() = runBlocking {
        val bad = Preferences(FlakyStore(failReads = true))
        assertEquals(BattleFormat.DOUBLES, bad.format.first())
        assertEquals(ThemeMode.SYSTEM, bad.themeMode.first())
        assertEquals(emptySet<String>(), bad.favoriteSpecies.first())
        val full = Preferences(FlakyStore(failWrites = 2))
        assertFalse(full.setThemeMode(ThemeMode.DARK))
        assertFalse(full.setFavorite("garchomp", true))
        assertTrue(full.setFavorite("garchomp", true))
        assertEquals(setOf("garchomp"), full.favoriteSpecies.first())
    }

    @Test fun idsTheDataNoLongerHasAreKeptAsTheyAre() = runBlocking {
        val teams = TeamsStore(MemoryPrefsStore())
        val old = Team("a", "Old", List(TEAM_SIZE) { if (it == 0) TeamSlot("gonemon", "goneability", "goneitem", moves = listOf("gonemove", null, null, null)) else TeamSlot() })
        teams.update { listOf(old) }
        teams.update { it + Team("b", "New") }
        assertEquals(old, teams.teams.first().teams.first())
    }
}
