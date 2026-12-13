package app.pokihelp.core.domain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import kotlin.random.Random

data class QuizQuestion(
    val attackType: String,
    val defender: Species,
    val answer: Double,
    val options: List<Double>,
    val explanation: String,
)

/** "½×" style, used in explanations. */
fun multiplierText(m: Double): String = when (m) {
    0.0 -> "0×"; 0.25 -> "¼×"; 0.5 -> "½×"; 1.0 -> "1×"; 2.0 -> "2×"; 4.0 -> "4×"
    else -> "$m×"
}

fun dailyQuiz(data: GameData, epochDay: Long): QuizQuestion {
    val rnd = Random(epochDay)
    val pool = data.species.filter { !it.isUpcoming && !it.isMega && !it.isBattleOnly }.sortedBy { it.id }
    val defender = pool[rnd.nextInt(pool.size)]
    val matchups = defensiveMatchups(data.typeChart, defender.types)
    val wantInteresting = rnd.nextInt(3) != 0
    val candidates = ALL_TYPES.filter { !wantInteresting || matchups.getValue(it) != 1.0 }.ifEmpty { ALL_TYPES }
    val attack = candidates[rnd.nextInt(candidates.size)]
    val answer = matchups.getValue(attack)
    val options = if (defender.types.size == 1) listOf(0.0, 0.5, 1.0, 2.0) else listOf(0.0, 0.25, 0.5, 1.0, 2.0, 4.0)
    val clauses = defender.types.joinToString(", and ") {
        "$attack is ${multiplierText(multiplier(data.typeChart, attack, listOf(it)))} against $it"
    }
    return QuizQuestion(attack, defender, answer, options, "$clauses, so ${multiplierText(answer)} total.")
}
