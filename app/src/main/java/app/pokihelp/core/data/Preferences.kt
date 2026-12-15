package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.Preferences as Prefs

enum class BattleFormat { DOUBLES, SINGLES }

/** Showdown's limit on user names. */
const val SHOWDOWN_NAME_MAX = 18
enum class ThemeMode { SYSTEM, LIGHT, DARK }

val Context.settingsDataStore: DataStore<Prefs> by preferencesDataStore(name = "settings")

class Preferences(private val store: DataStore<Prefs>) {
    private val formatKey = stringPreferencesKey("format")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val reducedMotionKey = booleanPreferencesKey("reduced_motion")
    private val hapticsKey = booleanPreferencesKey("haptics")
    private val soundsKey = booleanPreferencesKey("sounds")
    private val favoritesKey = stringSetPreferencesKey("favorite_species")
    private val recentKey = stringPreferencesKey("recent_species")
    private val lastCalcKey = stringPreferencesKey("last_calc")
    private val savedCalcsKey = stringPreferencesKey("saved_calcs")
    private val calcHistoryKey = stringPreferencesKey("calc_history")
    private val recentSearchesKey = stringPreferencesKey("recent_searches")
    private val proModeKey = booleanPreferencesKey("pro_mode")
    private val bestSixPlanKey = stringPreferencesKey("best_six_plan")
    private val showdownNameKey = stringPreferencesKey("showdown_name")

    val format: Flow<BattleFormat> = store.data.map { p -> enumOr(p[formatKey], BattleFormat.DOUBLES) }
    val themeMode: Flow<ThemeMode> = store.data.map { p -> enumOr(p[themeKey], ThemeMode.SYSTEM) }

    val reducedMotion: Flow<Boolean> = store.data.map { it[reducedMotionKey] ?: false }

    /** Short haptic taps on presses, switches and picks (spec §3.1); on by default. */
    val haptics: Flow<Boolean> = store.data.map { it[hapticsKey] ?: true }

    /** 8-bit blips made in code (spec §3.1); off by default, and they follow silent mode. */
    val sounds: Flow<Boolean> = store.data.map { it[soundsKey] ?: false }

    /** Favourite Pokémon by base-form id (spec 6.4: favourites are ID sets in DataStore). */
    val favoriteSpecies: Flow<Set<String>> = store.data.map { it[favoritesKey] ?: emptySet() }.distinctUntilChanged()

    /** Recently opened Pokémon ids (form included), most recent first, at most 10. */
    val recentSpecies: Flow<List<String>> = store.data.map { splitIds(it[recentKey]) }.distinctUntilChanged()

    /** The last damage calc as JSON (see feature/calc/LastCalc.kt); null when none was saved. */
    val lastCalc: Flow<String?> = store.data.map { it[lastCalcKey] }.distinctUntilChanged()

    /** Saved calcs and calc history as JSON arrays (see feature/calc/SavedCalcs.kt); null when none. */
    val savedCalcs: Flow<String?> = store.data.map { it[savedCalcsKey] }.distinctUntilChanged()
    val calcHistory: Flow<String?> = store.data.map { it[calcHistoryKey] }.distinctUntilChanged()

    /** Last searches typed into Home or the Dex, newest first, at most 8 (newline-separated: the field is one line). */
    val recentSearches: Flow<List<String>> = store.data.map { p -> p[recentSearchesKey]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty() }.distinctUntilChanged()

    suspend fun addRecentSearch(query: String) {
        val q = query.trim().replace(Regex("\\s+"), " ")
        if (q.isEmpty()) return
        store.edit { p ->
            val old = p[recentSearchesKey]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
            // "Garchomp" and "garchomp" are one search: the newest spelling wins.
            p[recentSearchesKey] = (listOf(q) + old.filter { !it.equals(q, ignoreCase = true) }).take(8).joinToString("\n")
        }
    }

    /** Pro tools' dense layout and switch bar (pro spec 4.2); off by default. */
    val proMode: Flow<Boolean> = store.data.map { it[proModeKey] ?: false }.distinctUntilChanged()
    suspend fun setProMode(v: Boolean) { store.edit { it[proModeKey] = v } }

    /** The user's Showdown name, to find their side in replays; stays on the phone. "" when not set. */
    val showdownName: Flow<String> = store.data.map { it[showdownNameKey] ?: "" }.distinctUntilChanged()
    suspend fun setShowdownName(v: String) { store.edit { it[showdownNameKey] = v.trim().take(SHOWDOWN_NAME_MAX) } }

    /** The last Best 6 plan (see PlanChoice in feature/teams/brainui); null when none was built yet. */
    val bestSixPlan: Flow<String?> = store.data.map { it[bestSixPlanKey] }.distinctUntilChanged()
    suspend fun setBestSixPlan(v: String) { store.edit { it[bestSixPlanKey] = v } }

    suspend fun clearRecentSearches() { store.edit { it.remove(recentSearchesKey) } }

    suspend fun setFormat(v: BattleFormat) { store.edit { it[formatKey] = v.name } }
    suspend fun setThemeMode(v: ThemeMode) { store.edit { it[themeKey] = v.name } }

    suspend fun setReducedMotion(v: Boolean) { store.edit { it[reducedMotionKey] = v } }
    suspend fun setHaptics(v: Boolean) { store.edit { it[hapticsKey] = v } }
    suspend fun setSounds(v: Boolean) { store.edit { it[soundsKey] = v } }

    suspend fun setFavorite(id: String, on: Boolean) {
        store.edit { p ->
            val now = p[favoritesKey] ?: emptySet()
            p[favoritesKey] = if (on) now + id else now - id
        }
    }

    suspend fun addRecent(id: String) {
        store.edit { p -> p[recentKey] = pushRecent(splitIds(p[recentKey]), id).joinToString(",") }
    }

    suspend fun setLastCalc(json: String) { store.edit { it[lastCalcKey] = json } }

    /** Read-change-write in one edit, so two quick saves never lose one. [change] returns null to leave the value alone. */
    suspend fun updateSavedCalcs(change: (String?) -> String?) { store.edit { p -> change(p[savedCalcsKey])?.let { p[savedCalcsKey] = it } } }
    suspend fun updateCalcHistory(change: (String?) -> String?) { store.edit { p -> change(p[calcHistoryKey])?.let { p[calcHistoryKey] = it } } }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}

/** [id] first, any older copy of it removed, at most [cap] ids. */
fun pushRecent(list: List<String>, id: String, cap: Int = 10): List<String> =
    (listOf(id) + list.filter { it != id }).take(cap)

// Showdown ids are lower-case letters and digits, so a comma can't occur inside one.
private fun splitIds(raw: String?): List<String> = raw?.split(',')?.filter { it.isNotEmpty() }.orEmpty()
