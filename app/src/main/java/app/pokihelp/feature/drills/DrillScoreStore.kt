package app.pokihelp.feature.drills

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.editFully
import app.pokihelp.core.domain.drills.DrillMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

// Scores are cheap to lose: a corrupt file starts over empty instead of failing every read and write.
val Context.drillsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "drills", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Daily scores older than this many days are deleted on the next save. */
const val DAILY_KEEP_DAYS = 30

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

    /** Every score by key, for a backup; none when the file can't be read. */
    suspend fun all(): Map<String, Int> = try {
        store.data.first().asMap().mapNotNull { (k, v) -> (v as? Int)?.let { k.name to it } }.toMap()
    } catch (e: IOException) {
        emptyMap()
    }

    /** Adds the scores of a backup: the higher best wins, and a day already played here keeps its score. */
    suspend fun restore(scores: Map<String, Int>): Boolean = try {
        store.editFully { p ->
            scores.forEach { (name, v) ->
                val k = intPreferencesKey(name)
                if (name.startsWith("best_")) p[k] = maxOf(v, p[k] ?: 0) else if (name.startsWith("daily_") && p[k] == null) p[k] = v
            }
        }
        true
    } catch (e: IOException) {
        false
    }

    /**
     * Raises the best score; [daily]: the score of [day]'s daily drill, where the day's first score is kept (a replay doesn't
     * change it). Daily keys more than [DAILY_KEEP_DAYS] before [day] are deleted.
     */
    suspend fun record(mode: DrillMode, score: Int, day: Long, daily: Boolean): Boolean = try {
        store.editFully { p ->
            p[bestKey(mode)] = maxOf(score, p[bestKey(mode)] ?: 0)
            if (daily) dailyKey(day, mode).let { k -> if (p[k] == null) p[k] = score }
            p.asMap().keys.filter { k -> k.name.startsWith("daily_") && (k.name.split('_').getOrNull(1)?.toLongOrNull() ?: day) < day - DAILY_KEEP_DAYS }
                .forEach { p.remove(it) }
        }
        true
    } catch (e: IOException) {
        false
    }
}
