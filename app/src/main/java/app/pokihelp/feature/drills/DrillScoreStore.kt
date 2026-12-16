package app.pokihelp.feature.drills

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.editFully
import app.pokihelp.core.domain.drills.DRILL_COUNT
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

/** The daily quiz: the last [day] answered (local epoch day), the [answer] given and how many days in a row were answered. */
data class QuizRecord(val day: Long, val answer: Double, val streak: Int)

/**
 * [last] after answering [answer] on [day]: one answer a day, and a streak goes on only from the day before. With the phone's clock
 * set back ([last] is from a later day) nothing changes.
 * shortcut: after a clock set forward by mistake the streak stands still until that day comes; drop [last] if that ever matters.
 */
fun quizAnswered(last: QuizRecord?, day: Long, answer: Double): QuizRecord =
    if (last != null && last.day >= day) last else QuizRecord(day, answer, if (last?.day == day - 1) last.streak + 1 else 1)

/** Days in a row as of [today]: an answer from yesterday or later keeps it alive. */
fun QuizRecord.streakOn(today: Long): Int = if (day >= today - 1) streak else 0

/** Best score per mode, and today's daily score per mode (absent = not played). */
data class DrillScores(val best: Map<DrillMode, Int> = emptyMap(), val today: Map<DrillMode, Int> = emptyMap())

/** A key this store writes, with a score a drill can give: a made-up best score could never be beaten or cleared. */
fun isDrillScore(key: String, score: Int): Boolean {
    val parts = key.split('_')
    val known = parts.size == 2 && parts[0] == "best" || parts.size == 3 && parts[0] == "daily" && parts[1].toLongOrNull()?.let { it in 0..100_000 } == true
    return known && DrillMode.entries.any { it.name == parts.last() } && score in 0..DRILL_COUNT
}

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

    // The answer is kept as a whole number of quarters (×¼ is 1, ×4 is 16): this file holds ints only.
    private val quizDay = intPreferencesKey("quiz_day")
    private val quizAnswer = intPreferencesKey("quiz_answer")
    private val quizStreak = intPreferencesKey("quiz_streak")
    private fun quizOf(p: Preferences): QuizRecord? =
        p[quizDay]?.let { day -> QuizRecord(day.toLong(), (p[quizAnswer] ?: return null) / 4.0, p[quizStreak] ?: 1) }

    /** The daily quiz's last answer; null when there is none or the file can't be read. */
    val quiz: Flow<QuizRecord?> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map(::quizOf)

    /** Keeps the first answer of [day] and moves the streak on. False when not saved. */
    suspend fun answerQuiz(day: Long, answer: Double): Boolean = try {
        store.editFully { p ->
            val r = quizAnswered(quizOf(p), day, answer)
            p[quizDay] = r.day.toInt(); p[quizAnswer] = (r.answer * 4).toInt(); p[quizStreak] = r.streak
        }
        true
    } catch (e: IOException) {
        false
    }

    /** Every score by key, for a backup (the quiz's own keys stay on the phone). Null when the file can't be read. */
    suspend fun all(): Map<String, Int>? = try {
        store.data.first().asMap().mapNotNull { (k, v) -> (v as? Int)?.takeIf { isDrillScore(k.name, it) }?.let { k.name to it } }.toMap()
    } catch (e: IOException) {
        null
    }

    /**
     * Adds the scores of a backup (checked by [isDrillScore]): the higher best wins, and a day already played here keeps its
     * score. How many changed, or null when not saved.
     */
    suspend fun restore(scores: Map<String, Int>): Int? {
        var n = 0
        return try {
            store.editFully { p ->
                scores.forEach { (name, v) ->
                    val k = intPreferencesKey(name)
                    val old = p[k]
                    if (old == null || name.startsWith("best_") && v > old) { p[k] = v; n++ }
                }
            }
            n
        } catch (e: IOException) {
            null
        }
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
