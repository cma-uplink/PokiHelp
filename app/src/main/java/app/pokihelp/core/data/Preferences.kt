package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.Preferences as Prefs

enum class BattleFormat { DOUBLES, SINGLES }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

val Context.settingsDataStore: DataStore<Prefs> by preferencesDataStore(name = "settings")

class Preferences(private val store: DataStore<Prefs>) {
    private val formatKey = stringPreferencesKey("format")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")
    private val reducedMotionKey = booleanPreferencesKey("reduced_motion")
    private val favoritesKey = stringSetPreferencesKey("favorite_species")

    val format: Flow<BattleFormat> = store.data.map { p -> enumOr(p[formatKey], BattleFormat.DOUBLES) }
    val themeMode: Flow<ThemeMode> = store.data.map { p -> enumOr(p[themeKey], ThemeMode.SYSTEM) }
    val dynamicColor: Flow<Boolean> = store.data.map { it[dynamicKey] ?: true }

    val reducedMotion: Flow<Boolean> = store.data.map { it[reducedMotionKey] ?: false }

    /** Favourite Pokémon by base-form id (spec 6.4: favourites are ID sets in DataStore). */
    val favoriteSpecies: Flow<Set<String>> = store.data.map { it[favoritesKey] ?: emptySet() }

    suspend fun setFormat(v: BattleFormat) { store.edit { it[formatKey] = v.name } }
    suspend fun setThemeMode(v: ThemeMode) { store.edit { it[themeKey] = v.name } }
    suspend fun setDynamicColor(v: Boolean) { store.edit { it[dynamicKey] = v } }

    suspend fun setReducedMotion(v: Boolean) { store.edit { it[reducedMotionKey] = v } }

    suspend fun setFavorite(id: String, on: Boolean) {
        store.edit { p ->
            val now = p[favoritesKey] ?: emptySet()
            p[favoritesKey] = if (on) now + id else now - id
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
