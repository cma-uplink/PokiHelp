package app.pokihelp.core.data

import app.pokihelp.core.designsystem.mascot.MascotSetting
import kotlinx.coroutines.CoroutineDispatcher
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import app.pokihelp.core.audio.AudioChoices
import app.pokihelp.core.audio.audioChoicesOf
import app.pokihelp.core.audio.toJson
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import androidx.datastore.preferences.core.Preferences as Prefs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

enum class BattleFormat { DOUBLES, SINGLES }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The first-run questions that were answered. */
data class FirstRunAnswers(
    val format: Boolean = false, /** The Pokémon question was answered, or skipped. */ val pick: Boolean = false, val look: Boolean = false, val view: Boolean = false,
    /** Sounds, notifications and pictures: one page. */ val extras: Boolean = false, /** A Pokémon was picked, so a team is waited for. */ val team: Boolean = false,
    /** The first run is over. */ val done: Boolean = false,
)

val Context.settingsDataStore: DataStore<Prefs> by preferencesDataStore(name = "settings")

/** The alert switches, kept apart so Auto Backup can leave them out (res/xml/backup_rules.xml, data_extraction_rules.xml). */
val Context.alertsDataStore: DataStore<Prefs> by preferencesDataStore(name = "alerts")

/** What a backup takes from the settings file; [savedCalcs] as stored. */
data class SettingsBackup(val settings: Map<String, String>, val favorites: Set<String>, val savedCalcs: String?, val shinySpecies: Set<String> = emptySet())

enum class SettingsDamage { NONE, SAVED_CALCS, WHOLE_FILE }

/** See [Preferences.updatePrompt]; null until answered. */
/** [laterCode] is the version "Later" was tapped on: it holds back only that version, so a newer one still shows once. */
data class UpdatePromptPrefs(val lastPrompt: Long?, val skippedCode: Int?, val laterCode: Int? = null)

/** What a restore added to the settings file. */
data class SettingsAdded(val favorites: Int, val settings: Int, val shiny: Int = 0)

/** How many top Pokémon a team page can check against (Threats, Speed and Damage share it). */
val TEAM_FOE_COUNTS = listOf(10, 20, 30, 40, 50)

/** The team page's top list until the player picks another size. */
const val TEAM_FOE_COUNT_DEFAULT = 20

/** A stored team page count, or the default when none is stored or it is not one of [TEAM_FOE_COUNTS]. */
fun teamFoeCountOf(raw: Int?): Int = raw?.takeIf { it in TEAM_FOE_COUNTS } ?: TEAM_FOE_COUNT_DEFAULT

/** Settings keys no screen reads any more: [Preferences.dropRetiredKeys] removes them. */
internal val RETIRED_KEYS = listOf(stringPreferencesKey("showdown_name"), booleanPreferencesKey("vs_meta_guide_closed"))

class Preferences(
    private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: CoroutineDispatcher = Dispatchers.Default,
    /** The five alert switches live in a file of their own that Auto Backup leaves out (res/xml backup rules), so a restore on a new phone starts with them off. */
    alerts: DataStore<Prefs>? = null,
) {
    private val alertStore = alerts ?: store
    private val alertData: Flow<Prefs> = alertStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    /** A file that can't be read shows the defaults instead of crashing; nothing is written over it (edits fail the same way). */
    private val data: Flow<Prefs> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .let { file?.rereading(it) ?: it }

    private val formatKey = stringPreferencesKey("format")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val reducedMotionKey = booleanPreferencesKey("reduced_motion")
    private val hapticsKey = booleanPreferencesKey("haptics")
    private val soundsKey = booleanPreferencesKey("sounds")
    private val mascotKey = stringPreferencesKey("mascot")
    private val lastSeenMetaKey = stringPreferencesKey("last_seen_meta_stamp")
    private val regulationSeenKey = stringPreferencesKey("regulation_seen")
    private val whatsNewSeenKey = stringPreferencesKey("whats_new_seen")
    private val favoritesKey = stringSetPreferencesKey("favorite_species")
    private val shinyKey = stringSetPreferencesKey("shiny_species")
    private val recentKey = stringPreferencesKey("recent_species")
    private val lastCalcKey = stringPreferencesKey("last_calc")
    private val lastBoardKey = stringPreferencesKey("last_board")
    private val guidedDraftKey = stringPreferencesKey("guided_draft")
    private val buildDraftKey = stringPreferencesKey("build_draft")
    private val savedCalcsKey = stringPreferencesKey("saved_calcs")
    private val calcHistoryKey = stringPreferencesKey("calc_history")
    private val recentSearchesKey = stringPreferencesKey("recent_searches")
    private val recentThreatsKey = stringPreferencesKey("recent_threats")
    private val proModeKey = booleanPreferencesKey("pro_mode")
    private val teamTabsKey = stringPreferencesKey("team_tabs")
    private val detailTabKey = stringPreferencesKey("detail_tab")
    private val formatAskedKey = booleanPreferencesKey("format_asked")
    private val audioChoicesKey = stringPreferencesKey("audio_choices")
    private val picturesOfferedKey = booleanPreferencesKey("pictures_offered")
    private val viewAskedKey = booleanPreferencesKey("view_asked")
    private val lookAskedKey = booleanPreferencesKey("look_asked")
    private val soundsAskedKey = booleanPreferencesKey("sounds_asked")
    private val firstPickKey = stringPreferencesKey("first_pick")
    private val holdHintKey = booleanPreferencesKey("hold_hint_done")
    private val tourSeenKey = booleanPreferencesKey("tour_seen") // the guide's first lesson was offered; null: never decided
    private val guideFinishedKey = stringSetPreferencesKey("guide_finished") // ids of the lessons read to the end
    private val updateLastPromptKey = longPreferencesKey("update_last_prompt")
    private val updateSkippedKey = intPreferencesKey("update_skipped")
    private val updateLaterCodeKey = intPreferencesKey("update_later_code")
    // Alerts (0.18.0): all off until the person turns them on. Not in switchSettings, so a restored backup never switches one on without the permission.
    private val notifyUpdateKey = booleanPreferencesKey("notify_update")
    private val notifyRegulationKey = booleanPreferencesKey("notify_regulation")
    private val notifyWatchlistKey = booleanPreferencesKey("notify_watchlist")
    private val notifyTeamsKey = booleanPreferencesKey("notify_teams")
    private val notifyCodesKey = booleanPreferencesKey("notify_codes")
    private val notifyAskedKey = booleanPreferencesKey("notify_asked")
    private val lastSeenVersionKey = intPreferencesKey("last_seen_version_code")
    private val teamFoeCountKey = intPreferencesKey("team_foe_count")
    private val learnFromGamesKey = booleanPreferencesKey("learn_from_games")
    private val buildOwnedOnlyKey = booleanPreferencesKey("build_owned_only")

    val format: Flow<BattleFormat> = data.map { p -> enumOr(p[formatKey], BattleFormat.DOUBLES) }
    val themeMode: Flow<ThemeMode> = data.map { p -> enumOr(p[themeKey], ThemeMode.SYSTEM) }

    val reducedMotion: Flow<Boolean> = data.map { it[reducedMotionKey] ?: false }

    /** Short haptic taps on presses, switches and picks (spec §3.1); on by default. */
    val haptics: Flow<Boolean> = data.map { it[hapticsKey] ?: true }

    /** The main switch of sound effects and music; on by default, but the two themselves, in [audioChoices], start off, and they follow silent mode. Who switched the sounds off in an older version keeps them off. */
    val sounds: Flow<Boolean> = data.map { it[soundsKey] ?: true }.distinctUntilChanged()

    /** What the Sounds and music page sets besides that switch. Per phone, not backed up. */
    val audioChoices: Flow<AudioChoices> = data.map { it[audioChoicesKey] }.distinctUntilChanged().map(::audioChoicesOf)
    /** Read-change-write in one edit, so a fast slider never loses a step. */
    suspend fun updateAudioChoices(change: (AudioChoices) -> AudioChoices) = edit { it[audioChoicesKey] = change(audioChoicesOf(it[audioChoicesKey])).toJson() }

    /** How lively the mascot is: Lively by default. */
    val mascot: Flow<MascotSetting> = data.map { MascotSetting.parse(it[mascotKey]) }

    /** Favourite Pokémon by base-form id (spec 6.4: favourites are ID sets in DataStore). */
    val favoriteSpecies: Flow<Set<String>> = data.map { it[favoritesKey] ?: emptySet() }.distinctUntilChanged()

    /** Dex rows the user keeps shiny, by the id the row shows (a Mega's own row has its own mark). */
    val shinySpecies: Flow<Set<String>> = data.map { it[shinyKey] ?: emptySet() }.distinctUntilChanged()

    /** Recently opened Pokémon ids (form included), most recent first, at most 10. */
    val recentSpecies: Flow<List<String>> = data.map { splitIds(it[recentKey]) }.distinctUntilChanged()

    /** The last damage calc as JSON (see feature/calc/LastCalc.kt); null when none was saved. */
    val lastCalc: Flow<String?> = data.map { it[lastCalcKey] }.distinctUntilChanged()

    /** The Board as last left, as JSON (see feature/board/BoardSave.kt); null when none was saved. */
    val lastBoard: Flow<String?> = data.map { it[lastBoardKey] }.distinctUntilChanged()

    /** The unsaved build of the old Step by step, as JSON (see feature/teams/brainui/GuidedDraft.kt), which goes on in the new page; null or blank when none. */
    val guidedDraft: Flow<String?> = data.map { it[guidedDraftKey] }.distinctUntilChanged()

    /** The team being built around a Pokémon that is not saved yet, as JSON (see feature/builder/BuildDraft.kt); null: never one, blank: forgotten. */
    val buildDraft: Flow<String?> = data.map { it[buildDraftKey] }.distinctUntilChanged()

    /** Saved calcs and calc history as JSON arrays (see feature/calc/SavedCalcs.kt); null when none. */
    val savedCalcs: Flow<String?> = data.map { it[savedCalcsKey] }.distinctUntilChanged()
    val calcHistory: Flow<String?> = data.map { it[calcHistoryKey] }.distinctUntilChanged()

    /** Last searches typed into Home or the Dex, newest first, at most 8 (newline-separated: the field is one line). */
    val recentSearches: Flow<List<String>> = data.map { p -> p[recentSearchesKey]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty() }.distinctUntilChanged()

    suspend fun addRecentSearch(query: String) {
        val q = query.trim().replace(Regex("\\s+"), " ")
        if (q.isEmpty()) return
        edit { p ->
            val old = p[recentSearchesKey]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
            // "Garchomp" and "garchomp" are one search: the newest spelling wins.
            p[recentSearchesKey] = (listOf(q) + old.filter { !it.equals(q, ignoreCase = true) }).take(8).joinToString("\n")
        }
    }

    /** The Pokémon last tested in Counters by species id, newest first, at most [MAX_RECENT_THREATS]. Per phone, not backed up. */
    val recentThreats: Flow<List<String>> = data.map { splitLines(it[recentThreatsKey]) }.distinctUntilChanged()
    suspend fun addRecentThreat(id: String) = edit { p -> p[recentThreatsKey] = (listOf(id) + splitLines(p[recentThreatsKey]).filter { it != id }).take(MAX_RECENT_THREATS).joinToString("\n") }

    /** Pro tools' dense layout and switch bar (pro spec 4.2); off by default. */
    val proMode: Flow<Boolean> = data.map { it[proModeKey] ?: false }.distinctUntilChanged()
    suspend fun setProMode(v: Boolean) = edit { it[proModeKey] = v }

    /** How many top Pokémon the team page checks against, one of [TEAM_FOE_COUNTS]; Top 20 by default. Per phone, not backed up. */
    val teamFoeCount: Flow<Int> = data.map { teamFoeCountOf(it[teamFoeCountKey]) }.distinctUntilChanged()

    /** Saves [n] when it is one of [TEAM_FOE_COUNTS]; false when it is not, or nothing was saved. */
    suspend fun setTeamFoeCount(n: Int): Boolean = n in TEAM_FOE_COUNTS && edit { it[teamFoeCountKey] = n }

    /** Whether logged games raise the weight of the foes the user loses to (LearnedWeights); on by default. */
    val learnFromGames: Flow<Boolean> = data.map { it[learnFromGamesKey] ?: true }.distinctUntilChanged()
    suspend fun setLearnFromGames(v: Boolean) = edit { it[learnFromGamesKey] = v }

    /** Building a team starts with only the player's own Pokémon, as it was last set there. */
    val buildOwnedOnly: Flow<Boolean> = data.map { it[buildOwnedOnlyKey] ?: false }.distinctUntilChanged()
    suspend fun setBuildOwnedOnly(v: Boolean) = edit { it[buildOwnedOnlyKey] = v }

    /** The team page's open tab per team, as "id=TAB" lines, newest first. */
    suspend fun teamTab(teamId: String): String? = splitLines(data.first()[teamTabsKey]).firstOrNull { it.substringBeforeLast('=') == teamId }?.substringAfterLast('=')
    /** The teams by when their page was last opened, newest first, as far as the kept tabs reach back. */
    val recentTeamIds: Flow<List<String>> = data.map { p -> splitLines(p[teamTabsKey]).map { it.substringBeforeLast('=') } }.distinctUntilChanged()
    suspend fun setTeamTab(teamId: String, tab: String) = edit { p ->
        val others = splitLines(p[teamTabsKey]).filter { it.substringBeforeLast('=') != teamId }
        p[teamTabsKey] = (listOf("$teamId=$tab") + others).take(MAX_TEAM_TABS).joinToString("\n")
    }

    /**
     * The Pokémon page tab last picked (a DetailTab name), so the next page opens on it; per phone, not backed up. [detailTabNow] is
     * the value once read in this run, so pages after the first open on it without waiting for the file.
     */
    val detailTab: Flow<String?> = data.map { it[detailTabKey] }.distinctUntilChanged().onEach { detailTabMemo = it; detailTabRead = true }
    @Volatile private var detailTabMemo: String? = null
    @Volatile private var detailTabRead = false
    /** Null when not read yet in this run, or never picked. */
    fun detailTabNow(): String? = detailTabMemo.takeIf { detailTabRead }
    suspend fun setDetailTab(name: String) {
        detailTabMemo = name; detailTabRead = true // the next page opens on it even if the write fails
        edit { it[detailTabKey] = name }
    }

    suspend fun clearRecentSearches() = edit { it.remove(recentSearchesKey) }

    /** First-run screens already answered: the format question, then the offline-pictures offer. */
    val formatAsked: Flow<Boolean> = data.map { it[formatAskedKey] ?: false }.distinctUntilChanged()
    val picturesOffered: Flow<Boolean> = data.map { it[picturesOfferedKey] ?: false }.distinctUntilChanged()
    val viewAsked: Flow<Boolean> = data.map { it[viewAskedKey] ?: false }.distinctUntilChanged()
    /** The first-run view answer: writes the Pro mode preference and the flag in one edit. */
    suspend fun setViewChoice(pro: Boolean) = edit { it[proModeKey] = pro; it[viewAskedKey] = true }
    /** Which first-run questions have an answer. */
    val firstRunAnswers: Flow<FirstRunAnswers> = data.map { p ->
        fun on(k: Prefs.Key<Boolean>) = p[k] ?: false
        FirstRunAnswers(on(formatAskedKey), p[firstPickKey] != null, on(lookAskedKey), on(viewAskedKey), on(soundsAskedKey), !p[firstPickKey].isNullOrEmpty(), on(picturesOfferedKey))
    }.distinctUntilChanged()
    suspend fun setLookAsked() = edit { it[lookAskedKey] = true }
    /** The Pokémon the first team is built around: null until asked, "" when skipped. */
    val firstPick: Flow<String?> = data.map { it[firstPickKey] }.distinctUntilChanged()
    suspend fun setFirstPick(id: String?) = edit { it[firstPickKey] = id.orEmpty() }
    suspend fun setExtrasAsked() = edit { it[soundsAskedKey] = true }
    /** The first run is over; [tourSeen]: nobody asks about the tour any more. One edit, so the question never flashes up in between. */
    suspend fun setFirstRunDone(tourSeen: Boolean) = edit { it[picturesOfferedKey] = true; if (tourSeen) it[tourSeenKey] = true }
    suspend fun setFormatAsked() = edit { it[formatAskedKey] = true }
    suspend fun setPicturesOffered() = edit { it[picturesOfferedKey] = true }
    /** The first-run tour: null until it is shown or skipped (an upgrading user never gets it unasked), false after "Show tour again", true once seen. */
    val tourSeen: Flow<Boolean?> = data.map { it[tourSeenKey] }.distinctUntilChanged()
    suspend fun setTourSeen(v: Boolean) = edit { it[tourSeenKey] = v }
    /** The Dex list's hint that a Pokémon can be held is over: it was closed, or one was held. Per phone, not backed up. */
    val holdHintDone: Flow<Boolean> = data.map { it[holdHintKey] ?: false }.distinctUntilChanged()
    suspend fun setHoldHintDone() { if (data.first()[holdHintKey] != true) edit { it[holdHintKey] = true } }
    val finishedLessons: Flow<Set<String>> = data.map { it[guideFinishedKey].orEmpty() }.distinctUntilChanged()
    suspend fun addFinishedLesson(id: String) = edit { it[guideFinishedKey] = it[guideFinishedKey].orEmpty() + id }

    /** The update dialog's answers: when "Later" was last chosen (epoch ms) and the version code "Skip this version" chose. */
    val updatePrompt: Flow<UpdatePromptPrefs> = data.map { UpdatePromptPrefs(it[updateLastPromptKey], it[updateSkippedKey], it[updateLaterCodeKey]) }.distinctUntilChanged()
    suspend fun setUpdateLater(now: Long, versionCode: Int) = edit { it[updateLastPromptKey] = now; it[updateLaterCodeKey] = versionCode }
    suspend fun setUpdateSkipped(versionCode: Int) = edit { it[updateSkippedKey] = versionCode }

    /** The five alert switches (Settings > Alerts); off by default and kept out of backups. */
    val notifyUpdate: Flow<Boolean> = alertData.map { it[notifyUpdateKey] ?: false }.distinctUntilChanged()
    val notifyRegulation: Flow<Boolean> = alertData.map { it[notifyRegulationKey] ?: false }.distinctUntilChanged()
    val notifyWatchlist: Flow<Boolean> = alertData.map { it[notifyWatchlistKey] ?: false }.distinctUntilChanged()
    val notifyTeams: Flow<Boolean> = alertData.map { it[notifyTeamsKey] ?: false }.distinctUntilChanged()
    val notifyCodes: Flow<Boolean> = alertData.map { it[notifyCodesKey] ?: false }.distinctUntilChanged()
    /** The notification permission was asked for at "Update now" (once; never again after a denial). Kept with the alerts, out of backups. */
    suspend fun notifyAsked(): Boolean = alertData.first()[notifyAskedKey] ?: false
    suspend fun setNotifyAsked() = editAlert { it[notifyAskedKey] = true }

    /** The versionCode last run (null before the first record), for the after-update notice. */
    /** Stores [code] and returns what was stored before, in one edit. */
    suspend fun swapLastSeenVersion(code: Int): Int? {
        var before: Int? = null
        editAlert { before = it[lastSeenVersionKey]; it[lastSeenVersionKey] = code }
        return before
    }

    suspend fun setNotifyUpdate(v: Boolean) = editAlert { it[notifyUpdateKey] = v }
    suspend fun setNotifyRegulation(v: Boolean) = editAlert { it[notifyRegulationKey] = v }
    suspend fun setNotifyWatchlist(v: Boolean) = editAlert { it[notifyWatchlistKey] = v }
    suspend fun setNotifyTeams(v: Boolean) = editAlert { it[notifyTeamsKey] = v }
    suspend fun setNotifyCodes(v: Boolean) = editAlert { it[notifyCodesKey] = v }
    /** Whether any alert switch is on: the background job exists only then (or while a widget is placed). */
    suspend fun anyNotifyOn(): Boolean = alertData.first().let { p -> listOf(notifyUpdateKey, notifyRegulationKey, notifyWatchlistKey, notifyTeamsKey, notifyCodesKey).any { p[it] == true } }

    /** An updating user has used the app already: skips both first-run screens, but only when neither key exists yet. */
    suspend fun markFirstRunDoneForUpgrade() {
        val now = data.first()
        if (now[formatAskedKey] != null || now[picturesOfferedKey] != null) return // the usual launch: no write
        markFirstRunDoneForUpgradeEdit()
    }

    /**
     * Removes keys no screen reads any more: "showdown_name" (the Showdown name for the removed replay review) and
     * "vs_meta_guide_closed" (0.21's closed Vs the meta guide; 0.22 puts the guide behind a "?"). Reads first and writes
     * only when one is there, so the usual launch writes nothing. backup() lists its keys, so these never reached a backup anyway.
     */
    suspend fun dropRetiredKeys() {
        if (RETIRED_KEYS.none { it in data.first() }) return
        edit { p -> RETIRED_KEYS.forEach { p.remove(it) } }
    }

    private suspend fun markFirstRunDoneForUpgradeEdit() = edit { p ->
        if (p[formatAskedKey] == null && p[picturesOfferedKey] == null) { p[formatAskedKey] = true; p[viewAskedKey] = true; p[picturesOfferedKey] = true }
    }

    suspend fun setFormat(v: BattleFormat) = edit { it[formatKey] = v.name }
    suspend fun setThemeMode(v: ThemeMode) = edit { it[themeKey] = v.name }

    suspend fun setReducedMotion(v: Boolean) = edit { it[reducedMotionKey] = v }
    suspend fun setHaptics(v: Boolean) = edit { it[hapticsKey] = v }
    suspend fun setSounds(v: Boolean) = edit { it[soundsKey] = v }
    suspend fun setMascot(v: MascotSetting) = edit { it[mascotKey] = v.name }

    /** The usage file's stamp when Home last saw it, so the mascot can tell new meta data; per phone, not backed up. */
    val lastSeenMetaStamp: Flow<String?> = data.map { it[lastSeenMetaKey] }.distinctUntilChanged()
    suspend fun setLastSeenMetaStamp(v: String) = edit { it[lastSeenMetaKey] = v }

    /** The regulation whose start Home has told about, or the one played when the app first looked; per phone, not backed up. */
    val regulationSeen: Flow<String?> = data.map { it[regulationSeenKey] }.distinctUntilChanged()
    suspend fun setRegulationSeen(id: String) = edit { it[regulationSeenKey] = id }

    /** The last app version whose notes the what's-new sheet showed (see [whatsNewSeenAtStart] and [whatsNewDot]). */
    val whatsNewSeen: Flow<String?> = data.map { it[whatsNewSeenKey] }.distinctUntilChanged()
    suspend fun setWhatsNewSeen(v: String) = edit { it[whatsNewSeenKey] = v }

    suspend fun setShinySpecies(id: String, on: Boolean) = edit { p ->
        val now = p[shinyKey] ?: emptySet()
        p[shinyKey] = if (on) now + id else now - id
    }

    suspend fun setFavorite(id: String, on: Boolean) = edit { p ->
        val now = p[favoritesKey] ?: emptySet()
        p[favoritesKey] = if (on) now + id else now - id
    }

    suspend fun addRecent(id: String) = edit { p -> p[recentKey] = pushRecent(splitIds(p[recentKey]), id).joinToString(",") }

    suspend fun setLastCalc(json: String) = edit { it[lastCalcKey] = json }

    suspend fun setLastBoard(json: String) = edit { it[lastBoardKey] = json }

    /** The old Step by step's draft is read once ([guidedDraft]) and goes with the first new one. */
    suspend fun setBuildDraft(json: String) = edit { it[buildDraftKey] = json; it.remove(guidedDraftKey) }

    /** Read-change-write in one edit, so two quick saves never lose one. [change] returns null to leave the value alone. */
    suspend fun updateSavedCalcs(change: (String?) -> String?) { store.editFully { p -> change(p[savedCalcsKey])?.let { p[savedCalcsKey] = it } } }
    suspend fun updateCalcHistory(change: (String?) -> String?) { store.editFully { p -> change(p[calcHistoryKey])?.let { p[calcHistoryKey] = it } } }

    /** False when nothing was saved (a full disk, an unreadable file). */
    private suspend fun edit(change: (MutablePreferences) -> Unit): Boolean =
        try { store.editFully { change(it) }; true } catch (e: IOException) { false }

    private suspend fun editAlert(change: (MutablePreferences) -> Unit): Boolean =
        try { alertStore.editFully { change(it) }; true } catch (e: IOException) { false }

    /** Saved calcs are the one list in here; text that isn't a list can't be saved to. */
    private fun readable(savedCalcs: String?) = savedCalcs == null || runCatching { Json.parseToJsonElement(savedCalcs) as JsonArray }.isSuccess

    /** What can't be read: then nothing, or no calc, can be saved, and that is what Start fresh removes. */
    val damage: Flow<SettingsDamage> = store.data.map { if (readable(it[savedCalcsKey])) SettingsDamage.NONE else SettingsDamage.SAVED_CALCS }.flowOn(io)
        .catch { if (it is IOException) emit(SettingsDamage.WHOLE_FILE) else throw it }
        .let { file?.rereading(it) ?: it }.distinctUntilChanged()

    /** Whether the whole file can't be read: every answer in it then looks as if it was never given. */
    val unreadable: Flow<Boolean> = store.data.map { false }.catch { if (it is IOException) emit(true) else throw it }
        .let { file?.rereading(it) ?: it }.distinctUntilChanged()

    /** At the user's word only: keeps the damaged file aside and starts empty (saved calcs alone when the rest is fine). */
    suspend fun startFresh(): Boolean = file?.startFresh(store, savedCalcsKey, ::readable) ?: false

    /** The settings a backup carries, with the values each may have. */
    private val textSettings = mapOf(
        formatKey to BattleFormat.entries.map { it.name }, themeKey to ThemeMode.entries.map { it.name }, mascotKey to MascotSetting.entries.map { it.name },
    )
    private val switchSettings = listOf(reducedMotionKey, hapticsKey, soundsKey, proModeKey, learnFromGamesKey)

    /** Null when the file can't be read. Only settings the user changed. */
    suspend fun backup(): SettingsBackup? = try {
        val p = store.data.first()
        SettingsBackup((textSettings.keys + switchSettings).mapNotNull { k -> p[k]?.let { k.name to it.toString() } }.toMap(), p[favoritesKey].orEmpty(), p[savedCalcsKey], p[shinyKey].orEmpty())
    } catch (e: IOException) {
        null
    }

    /** Adds [favorites], and takes each of [settings] this phone hasn't set itself. Null when not saved. */
    suspend fun restore(favorites: Set<String>, settings: Map<String, String>, shinySpecies: Set<String> = emptySet()): SettingsAdded? {
        var n = 0
        var shiny = 0
        var set = 0
        val ok = edit { p ->
            val now = p[favoritesKey].orEmpty()
            n = (favorites - now).size
            if (n > 0) p[favoritesKey] = now + favorites
            val shinyNow = p[shinyKey].orEmpty()
            shiny = (shinySpecies - shinyNow).size
            if (shiny > 0) p[shinyKey] = shinyNow + shinySpecies
            textSettings.forEach { (k, values) -> settings[k.name]?.takeIf { it in values }?.let { if (p[k] == null) { p[k] = it; set++ } } }
            switchSettings.forEach { k -> settings[k.name]?.toBooleanStrictOrNull()?.let { if (p[k] == null) { p[k] = it; set++ } } }
        }
        return if (ok) SettingsAdded(n, set, shiny) else null
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}

/** [id] first, any older copy of it removed, at most [cap] ids. */
fun pushRecent(list: List<String>, id: String, cap: Int = 10): List<String> =
    (listOf(id) + list.filter { it != id }).take(cap)

// Showdown ids are lower-case letters and digits, so a comma can't occur inside one.
/** Deleted teams' lines drop off the end. */
private const val MAX_TEAM_TABS = 200

/** The threat picker lists the last three. */
private const val MAX_RECENT_THREATS = 3

private fun splitLines(raw: String?): List<String> = raw?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

private fun splitIds(raw: String?): List<String> = raw?.split(',')?.filter { it.isNotEmpty() }.orEmpty()
