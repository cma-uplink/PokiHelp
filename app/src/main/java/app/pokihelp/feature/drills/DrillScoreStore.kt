package app.pokihelp.feature.drills

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.editFully
import app.pokihelp.core.domain.drills.DRILL_COUNT
import app.pokihelp.core.domain.drills.DrillMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import app.pokihelp.core.data.startsOverWhenDamaged

// Scores never stop the user: a damaged file starts over by itself.
val Context.drillsDataStore: DataStore<Preferences> by startsOverWhenDamaged("drills")

/** Daily scores older than this many days are deleted on the next save. */
const val DAILY_KEEP_DAYS = 30

/**
 * The daily quiz: the last [day] played (local epoch day), the [score] and how many days in a row were played. [score] is null for a day kept
 * by an older version, whose quiz had one question: its day still counts for the streak, and the ten questions can be played that day.
 */
data class QuizRecord(val day: Long, val score: Int?, val streak: Int)

/**
 * [last] with [score] on [day], sent after every answer: the score of a day only rises, and a streak goes on only from the day before.
 * With the phone's clock set back ([last] is from a later day) nothing changes.
 * shortcut: after a clock set forward by mistake the streak stands still until that day comes; drop [last] if that ever matters.
 */
fun quizScored(last: QuizRecord?, day: Long, score: Int): QuizRecord = when {
    last == null || last.day < day -> QuizRecord(day, score, if (last?.day == day - 1) last.streak + 1 else 1)
    last.day == day -> last.copy(score = maxOf(score, last.score ?: 0))
    else -> last
}

/** The score of [day]'s quiz once it was played (one try a day); null before. With the phone's clock set back a later day's quiz counts, too. */
fun QuizRecord.scoreOn(day: Long): Int? = score.takeIf { this.day >= day }

/** What the store holds of the daily quiz: the last day played, and the run of that day while questions are left. */
data class QuizState(val record: QuizRecord? = null, val run: DrillRun? = null) {
    /** The run to go on with on [day]: its one try began with the first answer. The questions answered so far stay answered. */
    fun unfinished(day: Long): DrillRun? = run?.takeIf { it.day >= day && it.picks.isNotEmpty() && it.picks.size < it.drills.size }?.let { it.copy(at = it.picks.size) }
}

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

    private val quizDay = intPreferencesKey("quiz_day")
    private val quizScore = intPreferencesKey("quiz_score")
    private val quizStreak = intPreferencesKey("quiz_streak")
    private val quizAnswer = intPreferencesKey("quiz_answer") // of the one-question quiz before 0.51: its day and streak are read, the answer is dropped on the next save
    private fun quizOf(p: Preferences): QuizRecord? = p[quizDay]?.let { day -> QuizRecord(day.toLong(), p[quizScore], p[quizStreak] ?: 1) }

    /** The daily quiz's last day; null when there is none or the file can't be read. */
    val quiz: Flow<QuizRecord?> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map(::quizOf)

    private val quizRun = stringPreferencesKey("quiz_run") // the daily quiz that is being played, as JSON; text, so no backup takes it for a score

    /** [quiz] with the run that is being played. An unreadable run counts as none. */
    val quizState: Flow<QuizState> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { p ->
        QuizState(quizOf(p), p[quizRun]?.let { runCatching { GameJson.decodeFromString(DrillRun.serializer(), it) }.getOrNull() })
    }

    /** Keeps the [score] of [day]'s quiz so far and moves the streak on; [run] is kept to go on with, null when the quiz is over. False when not saved. */
    suspend fun saveQuiz(day: Long, score: Int, run: DrillRun? = null): Boolean = try {
        store.editFully { p ->
            val r = quizScored(quizOf(p), day, score)
            p[quizDay] = r.day.toInt(); p[quizStreak] = r.streak
            r.score?.let { p[quizScore] = it } ?: p.remove(quizScore)
            p.remove(quizAnswer)
            if (run == null) p.remove(quizRun) else p[quizRun] = GameJson.encodeToString(DrillRun.serializer(), run)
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
