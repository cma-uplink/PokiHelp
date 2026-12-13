package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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

    val format: Flow<BattleFormat> = store.data.map { p -> enumOr(p[formatKey], BattleFormat.DOUBLES) }
    val themeMode: Flow<ThemeMode> = store.data.map { p -> enumOr(p[themeKey], ThemeMode.SYSTEM) }
    val dynamicColor: Flow<Boolean> = store.data.map { it[dynamicKey] ?: true }

    suspend fun setFormat(v: BattleFormat) { store.edit { it[formatKey] = v.name } }
    suspend fun setThemeMode(v: ThemeMode) { store.edit { it[themeKey] = v.name } }
    suspend fun setDynamicColor(v: Boolean) { store.edit { it[dynamicKey] = v } }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
