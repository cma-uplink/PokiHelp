package app.pokihelp.feature.teams

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences as Prefs
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.calc.MAX_SAVED_CALCS
import app.pokihelp.feature.calc.SavedCalc
import app.pokihelp.feature.calc.SavedCalcList
import app.pokihelp.feature.calc.decodeSavedCalcs
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.encodeSavedCalcs
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.feature.drills.DrillScoreStore
import app.pokihelp.feature.drills.DrillScores
import app.pokihelp.feature.ranked.Goal
import app.pokihelp.feature.ranked.GoalKind
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The whole backup, from one phone's stores to another's (J7a). */
@OptIn(ExperimentalCoroutinesApi::class)
class BackupExtrasTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Phone(val settings: DataStore<Prefs> = MemoryPrefsStore(), val matchesDs: DataStore<Prefs> = MemoryPrefsStore()) {
        val scope = CoroutineScope(Dispatchers.Default)
        val teams = TeamsStore(MemoryPrefsStore())
        val owned = CollectionStore(MemoryPrefsStore())
        val prefs = Preferences(settings)
        val matches = MatchLogStore(matchesDs)
        val seasons = SeasonStore(MemoryPrefsStore())
        val drills = DrillScoreStore(MemoryPrefsStore())
        val history = TeamHistoryStore(MemoryPrefsStore(), emptyFlow(), scope)
        val vm = TeamsViewModel(RealData.data, teams, TeamSaver(teams, scope), owned, BackupStores(prefs, matches, seasons, drills, history))
        suspend fun restore(json: String): String { vm.restoreBackup(json); return withTimeout(10_000) { vm.messages.first() } }
    }

    private fun match(id: String, at: Long) = MatchRecord(id, at, BattleFormat.DOUBLES, MatchResult.WIN, teamId = "a", note = "gg")
    private val season = Season("s", "Dec", "2026-12-01", "2026-12-31", listOf(Goal("g", GoalKind.WINS, 30)))
    private val calc = SavedCalc("c", 5, defaultInputs(RealData.data))
    private val version = TeamVersion("v", 3, Team("a", "Rain v1"), label = "Before")

    private suspend fun full() = Phone().apply {
        teams.update { listOf(Team("a", "Rain", folder = "VGC", note = "n")) }
        owned.update { listOf(OwnedEntry("garchomp", addedAt = 1)) }
        matches.update { listOf(match("m1", 1), match("m2", 2)) }
        seasons.update { listOf(season) }
        prefs.updateSavedCalcs { encodeSavedCalcs(SavedCalcList(listOf(calc))) }
        prefs.setFavorite("garchomp", true)
        prefs.setThemeMode(ThemeMode.DARK); prefs.setFormat(BattleFormat.SINGLES); prefs.setSounds(true); prefs.setShowdownName("me")
        drills.record(DrillMode.SPEED, 8, day = 100, daily = true)
        history.merge("a", listOf(version))
    }

    @Test fun everythingTheUserSavesComesBackOnANewPhone() = runBlocking<Unit> {
        val b = full().vm.backupJson()!!
        assertEquals(emptyList<String>(), b.missing)
        assertFalse("the Showdown name stays on the phone", "showdown_name" in b.json)
        val new = Phone()
        assertEquals(
            "Restored 1 team. Added 1 Pokémon to My Pokémon. Added 2 matches, 1 season, 1 saved calc, 1 favorite and 1 team version.", new.restore(b.json),
        )
        assertEquals(listOf(Team("a", "Rain", folder = "VGC", note = "n")), new.teams.teams.first().teams)
        assertEquals(listOf(match("m2", 2), match("m1", 1)), new.matches.state.first().matches)
        assertEquals(listOf(season), new.seasons.state.first().seasons)
        assertEquals(listOf(calc), decodeSavedCalcs(new.prefs.savedCalcs.first())!!.entries)
        assertEquals(setOf("garchomp"), new.prefs.favoriteSpecies.first())
        assertEquals(ThemeMode.DARK, new.prefs.themeMode.first())
        assertEquals(BattleFormat.SINGLES, new.prefs.format.first())
        assertTrue(new.prefs.sounds.first())
        assertEquals(DrillScores(mapOf(DrillMode.SPEED to 8), mapOf(DrillMode.SPEED to 8)), new.drills.scores(100).first())
        assertEquals(listOf("v" to "Before"), new.history.versions("a").first().versions.map { it.id to it.label })

        new.restore(b.json) // again: nothing twice
        assertEquals(2, new.matches.state.first().matches.size)
        assertEquals(1, new.seasons.state.first().seasons.size)
        assertEquals(1, new.history.versions("a").first().versions.size)
    }

    @Test fun aRestoreNeverChangesWhatThisPhoneHas() = runBlocking<Unit> {
        val b = full().vm.backupJson()!!
        val mine = Phone()
        val myMatch = match("m1", 9).copy(note = "mine")
        mine.matches.update { listOf(myMatch) }
        mine.seasons.update { listOf(season.copy(name = "Mine")) }
        mine.prefs.setThemeMode(ThemeMode.LIGHT); mine.prefs.setSounds(false); mine.prefs.setFavorite("pikachu", true)
        mine.drills.record(DrillMode.SPEED, 9, day = 100, daily = true)
        mine.restore(b.json)
        assertEquals(listOf(myMatch, match("m2", 2)), mine.matches.state.first().matches)
        assertEquals("Mine", mine.seasons.state.first().seasons.single().name)
        assertEquals(ThemeMode.LIGHT, mine.prefs.themeMode.first())
        assertFalse(mine.prefs.sounds.first())
        assertEquals(setOf("pikachu", "garchomp"), mine.prefs.favoriteSpecies.first())
        assertEquals(DrillScores(mapOf(DrillMode.SPEED to 9), mapOf(DrillMode.SPEED to 9)), mine.drills.scores(100).first())
    }

    @Test fun fullListsKeepTheirOwnEntries() = runBlocking<Unit> {
        val b = full().vm.backupJson()!!
        val phone = Phone()
        val own = List(MAX_MATCHES - 1) { match("own$it", 1_000L + it) }
        phone.matches.update { own }
        val calcs = List(MAX_SAVED_CALCS) { calc.copy(id = "own$it", inputs = calc.inputs.copy(attacker = calc.inputs.attacker.copy(hpPercent = it + 1))) }
        phone.prefs.updateSavedCalcs { encodeSavedCalcs(SavedCalcList(calcs)) }
        val message = phone.restore(b.json)
        val now = phone.matches.state.first().matches
        assertEquals(MAX_MATCHES, now.size)
        assertTrue(now.map { it.id }.containsAll(own.map { it.id }))
        assertTrue("the newest of the backup got the free place", now.any { it.id == "m2" })
        assertEquals(calcs, decodeSavedCalcs(phone.prefs.savedCalcs.first())!!.entries)
        assertTrue(message, "No room for " in message)
    }

    @Test fun partsThatCantBeReadOrSavedAreNamed() = runBlocking<Unit> {
        val b = full().vm.backupJson()!!
        val broken = Phone(MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey("saved_calcs")] = "not json" } }, FlakyStore(failReads = true))
        broken.teams.update { listOf(Team("a", "Rain")) }
        assertEquals(listOf("matches", "saved calcs"), broken.vm.backupJson()!!.missing)
        val target = Phone(MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey("saved_calcs")] = "not json" } }, FlakyStore(failWrites = 1))
        val message = target.restore(b.json)
        assertTrue(message, message.endsWith("Couldn't restore matches and saved calcs."))
        assertEquals("not json", target.prefs.savedCalcs.first())
    }

    @Test fun aBackupNeedsNoTeams() = runBlocking<Unit> {
        val phone = Phone()
        assertFalse(phone.vm.hasSomething())
        phone.matches.update { listOf(match("m1", 1)) }
        assertTrue(phone.vm.hasSomething())
        assertEquals("No new teams. Added 1 match.", Phone().restore(phone.vm.backupJson()!!.json))
    }
}
