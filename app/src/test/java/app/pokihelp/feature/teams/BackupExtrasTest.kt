package app.pokihelp.feature.teams

import app.pokihelp.feature.ranked.currentSeason
import app.pokihelp.feature.ranked.RatingPoint
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.HISTORY_UNNAMED_MAX
import app.pokihelp.core.data.HISTORY_NAMED_MAX
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences as Prefs
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.releaseMain
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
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
import app.pokihelp.feature.ranked.defaultSeason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import app.pokihelp.feature.backup.BackupService
import app.pokihelp.feature.backup.NOTHING_READ
import app.pokihelp.feature.backup.NOTHING_YET
import app.pokihelp.feature.backup.TOO_MUCH_SAVED
import app.pokihelp.feature.backup.backupMessage
import app.pokihelp.feature.backup.restoreSentence

/** The whole backup, from one phone's stores to another's (J7a). */
@OptIn(ExperimentalCoroutinesApi::class)
class BackupExtrasTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private class Phone(
        val settings: DataStore<Prefs> = MemoryPrefsStore(), val matchesDs: DataStore<Prefs> = MemoryPrefsStore(), teamsDs: DataStore<Prefs> = MemoryPrefsStore(),
        historyDs: DataStore<Prefs> = MemoryPrefsStore(), blocksDs: DataStore<Prefs> = MemoryPrefsStore(), work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Unconfined,
    ) {
        val scope = CoroutineScope(Dispatchers.Default)
        val teams = TeamsStore(teamsDs)
        val owned = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val prefs = Preferences(settings)
        val matches = MatchLogStore(matchesDs)
        val seasons = SeasonStore(MemoryPrefsStore())
        val drills = DrillScoreStore(MemoryPrefsStore())
        val history = TeamHistoryStore(historyDs, emptyFlow(), scope)
        val blocks = app.pokihelp.core.data.BlocksStore(blocksDs, io = Dispatchers.Unconfined)
        val backup = BackupService(teams, TeamSaver(teams, scope), owned, BackupStores(prefs, matches, seasons, drills, history, blocks), work)
        suspend fun restore(json: String): String = restoreSentence(backup.restore(json))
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
        prefs.setThemeMode(ThemeMode.DARK); prefs.setFormat(BattleFormat.SINGLES); prefs.setSounds(true)
        settings.edit { it[androidx.datastore.preferences.core.stringPreferencesKey("showdown_name")] = "me" } // a 0.18 leftover
        drills.record(DrillMode.SPEED, 8, day = 100, daily = true)
        history.merge(mapOf("a" to listOf(version)))
    }

    /** A restore ends with the clean-up of versions without a team. A match of an older app version that needs one of them learns it first. */
    @Test fun aRestoreNeverTakesAVersionAnOldMatchNeeds() = runBlocking<Unit> {
        fun six(item: String) = listOf(app.pokihelp.core.data.TeamSlot("garchomp", item = item)) + List(5) { app.pokihelp.core.data.TeamSlot() }
        fun old(id: String, item: String) = match(id, 1).copy(teamHash = app.pokihelp.core.data.pro.teamHash(six(item)))
        fun of(team: String, item: String) = mapOf(team to listOf(TeamVersion("v-$item", 1, Team(team, "Rain", six(item)))))
        val from = Phone().apply { teams.update { listOf(Team("a", "Rain")) }; matches.update { listOf(old("m2", "choicescarf")) }; history.merge(of("a", "choicescarf")) }
        val to = Phone().apply { matches.update { listOf(old("m1", "lifeorb"), old("m3", "choicescarf")) }; history.merge(of("gone", "lifeorb")) }
        to.restore(from.backup.backupJson().json)
        val keys = to.matches.state.first().matches.associate { it.id to it.versionKey }
        fun key(item: String) = app.pokihelp.core.data.pro.versionKey(six(item))
        assertEquals("m3 finds its version in the history the file brought", mapOf("m1" to key("lifeorb"), "m2" to key("choicescarf"), "m3" to key("choicescarf")), keys)
        assertEquals(setOf("a"), to.history.all(null).versions.keys)
    }

    @Test fun shinySpeciesRoundTrip() {
        val e = BackupExtras(shinySpecies = setOf("garchomp", "golurk"))
        assertEquals(e.shinySpecies, decodeExtras(kotlinx.serialization.json.JsonObject(encodeExtras(e))).extras.shinySpecies)
    }

    @Test fun backupsWithoutShinySpeciesStillRestore() =
        assertEquals(emptySet<String>(), decodeExtras(kotlinx.serialization.json.JsonObject(encodeExtras(BackupExtras(favorites = setOf("x"))))).extras.shinySpecies)

    @Test fun everythingTheUserSavesComesBackOnANewPhone() = runBlocking<Unit> {
        val b = full().backup.backupJson()
        assertEquals(emptyList<String>(), b.missing)
        assertFalse("a leftover Showdown name stays on the phone", "showdown_name" in b.json)
        val new = Phone()
        assertEquals(
            "Restored 1 team. Added 1 Pokémon to My Pokémon. Added 2 matches, 1 season, 1 saved calc, 1 favorite, settings, drill scores and 1 team version.", new.restore(b.json),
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
        val b = full().backup.backupJson()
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
        val b = full().backup.backupJson()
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
        val b = full().backup.backupJson()
        val broken = Phone(MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey("saved_calcs")] = "not json" } }, FlakyStore(failReads = true))
        broken.teams.update { listOf(Team("a", "Rain")) }
        assertEquals(listOf("matches", "saved calcs"), broken.backup.backupJson().missing)
        val target = Phone(MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey("saved_calcs")] = "not json" } }, FlakyStore(failWrites = 1))
        val message = target.restore(b.json)
        assertTrue(message, message.endsWith("Couldn't restore matches and saved calcs."))
        assertEquals("not json", target.prefs.savedCalcs.first())
    }

    @Test fun aBackupNeedsNoTeams() = runBlocking<Unit> {
        val phone = Phone()
        assertEquals(NOTHING_YET, phone.backup.backupJson().problem) // checked before the file picker opens, so no empty file is made
        phone.matches.update { listOf(match("m1", 1)) }
        assertEquals(null, phone.backup.backupJson().problem)
        assertEquals("No new teams. Added 1 match.", Phone().restore(phone.backup.backupJson().json))
    }

    private suspend fun textStore(key: String, value: String) = MemoryPrefsStore().also { ds -> ds.edit { it[stringPreferencesKey(key)] = value } }
    private val team = Team("a", "Rain")

    @Test fun versionsOnThePhoneStayAndOnlyThoseThatFitAreAdded() = runBlocking<Unit> {
        val phone = Phone()
        phone.teams.update { listOf(team) }
        phone.history.merge(mapOf("a" to List(40) { TeamVersion("mine$it", 1_000L + it, team.copy(name = "v$it")) }))
        val theirs = List(3) { TeamVersion("new$it", 9_000L + it, team.copy(name = "n$it")) } + TeamVersion("named", 1, team, label = "Keep")
        val json = encodeBackup(listOf(team), extras = BackupExtras(history = mapOf("a" to theirs)))
        assertEquals("No new teams. 1 was already here. Added 1 team version. No room for 3 more.", phone.restore(json))
        val ids = phone.history.versions("a").first().versions.map { it.id }
        assertTrue(ids.containsAll(List(40) { "mine$it" }))
        assertEquals(setOf("named"), ids.toSet() - List(40) { "mine$it" }.toSet())
        assertFalse("Added" in phone.restore(json))
    }

    @Test fun seasonsWithImpossibleDatesAreLeftOutAndCounted() = runBlocking<Unit> {
        fun s(id: String, start: String, end: String) = """{"id":"$id","name":"S","start":"$start","end":"$end"}"""
        val json = """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}],"seasons":[${listOf(
            s("far", "2026-01-01", "+999999999-12-31"), s("old", "1999-01-01", "2026-01-01"), s("back", "2026-02-01", "2026-01-01"), s("ok", "2026-12-01", "2026-12-31"),
        ).joinToString(",")}]}"""
        val phone = Phone()
        assertEquals("Restored 1 team. 3 couldn't be read. Added 1 season.", phone.restore(json))
        assertEquals(listOf("ok"), phone.seasons.state.first().seasons.map { it.id })
    }

    private val chomp = Block(BlockKind.POKEMON, "garchomp")
    private val noProtect = Block(BlockKind.MOVE, "protect", "a")

    @Test fun theDontSuggestListIsBackedUpAndRestoredOnce() = runBlocking<Unit> {
        val from = Phone()
        from.teams.update { listOf(Team("a", "A")) }
        from.blocks.update { listOf(chomp, noProtect) }
        val json = from.backup.backupJson().json
        val phone = Phone()
        assertTrue(phone.restore(json).contains("2 Don't suggest entries"))
        assertEquals(listOf(chomp, noProtect), phone.blocks.state.first().blocks)
        assertFalse("restored twice adds nothing", "Added" in phone.restore(json))
        assertEquals(listOf(chomp, noProtect), phone.blocks.state.first().blocks)
    }

    @Test fun aMergeKeepsThePhonesBlocksAndAnOldBackupChangesNothing() = runBlocking<Unit> {
        val phone = Phone()
        phone.teams.update { listOf(Team("a", "A")) }
        val mine = listOf(noProtect.copy(teamId = null), Block(BlockKind.ITEM, "lifeorb"))
        phone.blocks.update { mine }
        phone.restore(encodeBackup(listOf(Team("a", "A")), extras = BackupExtras(favorites = setOf("garchomp"))))
        assertEquals(mine, phone.blocks.state.first().blocks)
        // Theirs for one team is covered by the phone's for every team; a block of a team that isn't here is left out.
        phone.restore(encodeBackup(listOf(Team("a", "A")), extras = BackupExtras(blocks = listOf(noProtect, chomp, chomp.copy(id = "pelipper", teamId = "gone")))))
        assertEquals(mine + chomp, phone.blocks.state.first().blocks)
    }

    @Test fun aRestoreNeverReplacesASeason() = runBlocking<Unit> {
        val json = full().backup.backupJson().json
        val auto = defaultSeason(LocalDate.parse("2026-12-15"), "auto") // or one the user started on Dec 1: they look the same
        val phone = Phone()
        phone.seasons.update { listOf(auto) }
        phone.restore(json)
        assertEquals(listOf("auto", "s"), phone.seasons.state.first().seasons.map { it.id })
        assertEquals("s", currentSeason(phone.seasons.state.first().seasons, LocalDate.parse("2026-12-20"))?.id)
    }

    /** Remembers the thread of every edit and how many there were. */
    private class Recorder(private val real: DataStore<Prefs> = MemoryPrefsStore()) : DataStore<Prefs> by real {
        val threads = CopyOnWriteArrayList<String>()
        override suspend fun updateData(transform: suspend (t: Prefs) -> Prefs): Prefs = real.updateData { threads += Thread.currentThread().name; transform(it) }
    }

    @Test fun restoreWorksOffTheMainThreadAndWritesTheHistoryOnce() = runBlocking<Unit> {
        val teams = List(3) { Team("t$it", "T$it") }
        val json = encodeBackup(teams, extras = BackupExtras(listOf(match("m1", 1)), history = teams.associate { it.id to listOf(TeamVersion("v${it.id}", 1, it)) }))
        val main = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()
        Dispatchers.setMain(main)
        try {
            val stores = List(3) { Recorder() }
            val phone = Phone(matchesDs = stores[0], teamsDs = stores[1], historyDs = stores[2], work = Dispatchers.Default) // this test is about the real worker thread
            phone.restore(json)
            assertEquals(listOf(1, 1, 1), stores.map { it.threads.size })
            assertTrue(stores.toString(), stores.flatMap { it.threads }.none { "fake-main" in it })
        } finally {
            releaseMain()
            main.close()
        }
    }

    @Test fun aDamagedTeamsStoreNeverBlocksTheRest() = runBlocking<Unit> {
        val damaged = Phone(teamsDs = textStore("teams_json", "not json"))
        damaged.matches.update { listOf(match("m1", 1)) }
        damaged.history.merge(mapOf("a" to listOf(version)))
        val b = damaged.backup.backupJson()
        assertEquals(listOf("teams"), b.missing)
        val r = decodeBackup(b.json) as BackupRead.Ok
        assertEquals(listOf("m1"), r.extras.matches.map { it.id })
        assertEquals(setOf("a"), r.extras.history.keys)

        val target = Phone(teamsDs = textStore("teams_json", "not json"))
        assertEquals(
            "Added 1 Pokémon to My Pokémon. Added 2 matches, 1 season, 1 saved calc, 1 favorite, settings and drill scores. Couldn't restore teams and team versions.",
            target.restore(full().backup.backupJson().json),
        )
        assertEquals(2, target.matches.state.first().matches.size)
    }

    @Test fun hugeListsAreRefusedBeforeAnythingIsSaved() = runBlocking<Unit> {
        fun file(key: String, n: Int, entry: (Int) -> String) =
            """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}],"$key":[${(1..n).joinToString(",", transform = entry)}]}"""
        val phone = Phone()
        listOf(
            file("teams", 10_001) { """{"id":"$it","name":""}""" }, file("matches", MAX_MATCHES + 1) { "{}" }, file("seasons", 2_001) { "{}" },
            file("savedCalcs", 201) { "{}" }, file("owned", 5_001) { "{}" }, file("favorites", 5_001) { "\"a$it\"" },
            """{"format":"pokihelp-teams-backup","version":1,"teams":[],"history":{"a":[${(1..61).joinToString(",") { "{}" }}]}}""",
        ).forEach { assertEquals("This file has more in it than a ${app.pokihelp.AppIdentity.APP_NAME} backup can, so nothing was restored.", phone.restore(it)) }
        assertTrue(phone.teams.teams.first().teams.isEmpty())
    }

    @Test fun longTextIsCutToWhatTheEditorsAllow() = runBlocking<Unit> {
        val long = "x".repeat(5_000)
        val json = encodeBackup(emptyList(), extras = BackupExtras(
            listOf(match("m", 1).copy(note = long, oppName = long, teamName = long, oppPreview = List(50) { "garchomp" })),
            listOf(season.copy(name = long, goals = listOf(Goal("g", GoalKind.RANK, label = long)))),
            history = mapOf("a" to listOf(version.copy(label = long))),
        ))
        val e = (decodeBackup(json) as BackupRead.Ok).extras
        val m = e.matches.single()
        assertEquals(listOf(500, 40, 100, 6), listOf(m.note.length, m.oppName.length, m.teamName.length, m.oppPreview.size))
        assertEquals(40 to 30, e.seasons.single().let { it.name.length to it.goals.single().label.length })
        assertEquals(30, e.history.getValue("a").single().label!!.length)
    }

    @Test fun onlyRealDrillScoresComeBack() = runBlocking<Unit> {
        val json = """{"format":"pokihelp-teams-backup","version":1,"teams":[{"id":"a","name":"A"}],"drills":
            {"best_SPEED":2147483647,"best_OHKO":-1,"best_NEW":3,"daily_x_SPEED":4,"other":1,"best_LEAD":7,"daily_100_SPEED":10}}"""
        val phone = Phone()
        assertEquals("Restored 1 team. 5 couldn't be read. Added drill scores.", phone.restore(json))
        assertEquals(DrillScores(mapOf(DrillMode.LEAD to 7), mapOf(DrillMode.SPEED to 10)), phone.drills.scores(100).first())
    }

    @Test fun unreadableVersionsAndSettingsAreNamed() = runBlocking<Unit> {
        val phone = Phone(historyDs = textStore("h_a", "[7]"))
        phone.teams.update { listOf(team) }
        assertEquals(listOf("team versions"), phone.backup.backupJson().missing)
        val onlyDamaged = Phone(matchesDs = textStore("matches_json", "not json"))
        assertEquals("damaged data is not \"nothing\"", NOTHING_READ, onlyDamaged.backup.backupJson().problem)
        val json = encodeBackup(listOf(team), extras = BackupExtras(favorites = setOf("garchomp"), settings = mapOf("theme_mode" to "DARK")))
        assertEquals("Restored 1 team. Couldn't restore favorites and settings.", Phone(settings = FlakyStore(failWrites = 1)).restore(json))
        assertEquals("Restored 1 team. Added 1 favorite and settings.", Phone().restore(json))
    }

    @Test fun versionsAreLeftOutUnnamedFirstWhenTheFileWouldBeTooBig() = runBlocking<Unit> {
        val phone = Phone()
        phone.teams.update { listOf(team) }
        phone.history.merge(mapOf("a" to List(30) { TeamVersion("u$it", it.toLong(), team) } + version))
        val whole = phone.backup.backupJson()
        assertFalse(whole.versionsLeftOut)
        val trimmed = phone.backup.backupJson(maxBytes = whole.json.length - 1)
        assertTrue(trimmed.versionsLeftOut)
        assertEquals(emptyList<String>(), trimmed.missing) // they were readable: the message must not say otherwise
        assertEquals(listOf("v"), (decodeBackup(trimmed.json) as BackupRead.Ok).extras.history.getValue("a").map { it.id })
        assertEquals(TOO_MUCH_SAVED, phone.backup.backupJson(maxBytes = 10).problem)
        assertEquals("Backup saved. Some team versions were left out: the file would be too big to restore.", backupMessage(0, versionsLeftOut = true))
    }

    @Test fun nothingReadableMakesNoBackup() = runBlocking<Unit> {
        assertEquals(NOTHING_READ, Phone(teamsDs = textStore("teams_json", "not json")).backup.backupJson().problem)
    }

    @Test fun aTeamRestoredAsACopyKeepsItsOwnVersionsAndMatches() = runBlocking<Unit> {
        // The phone's "a" is another team: the backup's "a" comes back as a copy under a new id, and what was its stays its.
        val phone = Phone()
        phone.teams.update { listOf(Team("a", "Sun", note = "sun")) }
        phone.history.merge(mapOf("a" to listOf(TeamVersion("mine", 1, Team("a", "Sun v1")))))
        val json = encodeBackup(listOf(Team("a", "Rain")), extras = BackupExtras(matches = listOf(match("m1", 1)), history = mapOf("a" to listOf(version))))
        assertEquals("Restored 1 team. 1 was added as a copy. Added 1 match and 1 team version.", phone.restore(json))
        val copy = phone.teams.teams.first().teams.single { it.name == "Rain" }.id
        assertEquals(listOf("mine"), phone.history.versions("a").first().versions.map { it.id })
        assertEquals(listOf("v"), phone.history.versions(copy).first().versions.map { it.id })
        assertEquals(copy, phone.matches.state.first().matches.single().teamId)
    }

    @Test fun versionsOfATeamThatIsNotHereAreSaid() = runBlocking<Unit> {
        val json = encodeBackup(listOf(Team("b", "B")), extras = BackupExtras(history = mapOf("a" to listOf(version))))
        assertEquals("Restored 1 team. 1 team version was left out: the team isn't here.", Phone().restore(json))
    }

    /** The size the limit is based on: every list as full as a heavy user could make it. */
    @Test fun aFullRealBackupFitsTheLimitWithoutMuchToSpare() {
        val slots = List(6) { TeamSlot("charizard", "solarpower", "charizarditey", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), listOf("heatwave", "solarbeam", "weatherball", "protect")) }
        val note = "Lead Pelipper and Archaludon into sun. Bring Incineroar for Trick Room. ".repeat(2)
        fun full(id: String) = Team(id, "Rain offense $id", slots, note, "Regulation M-A")
        val uuid = "123e4567-e89b-12d3-a456-426614174000"
        val teams = List(60) { full("$uuid$it") }
        val six = List(6) { "charizardmegay" }
        val reveals = List(6) { Reveal("charizardmegay", "charizarditey", "drought", slots[0].moves.filterNotNull(), 152, 167) }
        val extras = BackupExtras(
            matches = List(MAX_MATCHES) { match("$uuid$it", 1_765_000_000_000 + it).copy(teamId = uuid, teamName = "Rain offense", teamHash = "0123456789ab", myBrought = six.take(4), myLeads = six.take(2),
                oppPreview = six, oppBrought = six.take(4), oppLeads = six.take(2), reveals = reveals, oppName = "A long opponent", rating = 1_850, note = note, replayId = "gen9championsvgc2026regma-2400000000") },
            seasons = List(24) { i -> season.copy(id = "$uuid$i", goals = List(5) { Goal("$uuid$it", GoalKind.WINS, 30) }, ratings = List(200) { RatingPoint(1_765_000_000_000, 1_850) }) },
            savedCalcs = List(MAX_SAVED_CALCS) { calc.copy(id = "$uuid$it") },
            favorites = List(300) { "charizardmegay$it" }.toSet(),
            history = teams.associate { t -> t.id to List(HISTORY_UNNAMED_MAX + HISTORY_NAMED_MAX) { TeamVersion("$uuid$it", 1_765_000_000_000 + it, t, label = if (it < HISTORY_NAMED_MAX) "Before the swap" else null) } },
        )
        val owned = List(300) { i -> OwnedEntry("charizard$i", List(2) { OwnedBuild("$uuid$it", "Rain set", slots[0].copy(speciesId = "charizard$i")) }, 1_765_000_000_000) }
        val json = encodeBackup(teams, owned, extras)
        val bytes = json.encodeToByteArray().size
        assertTrue("$bytes", bytes in BACKUP_MAX_BYTES / 2..BACKUP_MAX_BYTES)
        assertEquals(BackupRead.Ok(teams, 0, owned, extras), decodeBackup(json))
    }

    @Test fun bigButRealListsAreBackedUp() = runBlocking<Unit> {
        val phone = Phone()
        phone.teams.update { List(1_001) { Team("t$it", "T$it") } }
        phone.seasons.update { List(201) { season.copy(id = "s$it") } }
        val b = phone.backup.backupJson()
        assertEquals(null, b.problem)
        val r = decodeBackup(b.json) as BackupRead.Ok
        assertEquals(1_001 to 201, r.teams.size to r.extras.seasons.size)
    }

    @Test fun aFileRestoreWouldRefuseIsMadeSmallerNotDropped() = runBlocking<Unit> {
        val many = "[" + (0..60).joinToString(",") { """{"id":"u$it","at":$it,"team":{"id":"a","name":"A"}}""" } + "]"
        val phone = Phone(historyDs = textStore("h_a", many)) // more than a team may keep: only possible by hand
        phone.teams.update { listOf(team) }
        phone.matches.update { listOf(match("m1", 1)) }
        val b = phone.backup.backupJson()
        assertEquals(null, b.problem)
        assertTrue(b.versionsLeftOut)
        assertEquals(listOf("m1"), (decodeBackup(b.json) as BackupRead.Ok).extras.matches.map { it.id })
    }

    @Test fun teamsThatCantBeReadAreNamedAsAll() {
        assertEquals("Backup saved, but your teams couldn't be read and aren't in it.", backupMessage(0, listOf("teams")))
        assertEquals("Backup saved, but your teams and some matches couldn't be read and aren't in it.", backupMessage(0, listOf("teams", "matches")))
    }

    @Test fun aRestoreCleansUpVersionsOfTeamsThatDidNotComeBack() = runBlocking<Unit> {
        val phone = Phone()
        phone.history.merge(mapOf("gone" to listOf(version.copy(team = Team("gone", "Gone"))), "a" to listOf(version)))
        phone.restore(encodeBackup(listOf(team)))
        assertEquals(0, phone.history.versions("gone").first().versions.size)
        assertEquals(1, phone.history.versions("a").first().versions.size)
    }
}
