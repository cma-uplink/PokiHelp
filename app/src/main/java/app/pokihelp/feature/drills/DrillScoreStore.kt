package app.pokihelp.feature.drills

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.domain.drills.DrillMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.drillsDataStore: DataStore<Preferences> by preferencesDataStore(name = "drills")

/** Best score per mode, and today's daily score per mode (absent = not played). */
data class DrillScores(val best: Map<DrillMode, Int> = emptyMap(), val today: Map<DrillMode, Int> = emptyMap())

/** Spec 9: DataStore `drills`, keys `best_<MODE>` and `daily_<epochDay>_<MODE>` (ints). */
class DrillScoreStore(private val store: DataStore<Preferences>) {
    private fun bestKey(mode: DrillMode) = intPreferencesKey("best_${mode.name}")
    private fun dailyKey(epochDay: Long, mode: DrillMode) = intPreferencesKey("daily_${epochDay}_${mode.name}")

    fun scores(epochDay: Long): Flow<DrillScores> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            DrillScores(
                DrillMode.entries.mapNotNull { m -> p[bestKey(m)]?.let { m to it } }.toMap(),
                DrillMode.entries.mapNotNull { m -> p[dailyKey(epochDay, m)]?.let { m to it } }.toMap(),
            )
        }

    /** Raises the best score; [dailyEpochDay] set: the day's first daily score is kept (a replay doesn't change it). */
    suspend fun record(mode: DrillMode, score: Int, dailyEpochDay: Long? = null): Boolean = try {
        store.edit { p ->
            p[bestKey(mode)] = maxOf(score, p[bestKey(mode)] ?: 0)
            if (dailyEpochDay != null) dailyKey(dailyEpochDay, mode).let { k -> if (p[k] == null) p[k] = score }
        }
        true
    } catch (e: IOException) {
        false
    }
}
