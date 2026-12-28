package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.teams.megaTeamForm
import kotlin.math.roundToInt

/** Games with a foe noted before the match log changes any weight. */
const val LEARN_MIN_GAMES = 10
/** Games a species must be seen in before it gets a factor. */
const val LEARN_MIN_SEEN = 3
/** Only games of the last this many days count: the meta moves on. */
const val LEARN_DAYS = 60
/** The most a foe's usage weight is multiplied by. */
const val LEARN_MAX = 2.0
/** From this factor on, a foe outside the Top N is scored too. */
const val LEARN_JOIN = 1.3
/** The most foes from outside the Top N that join the scored ones. */
const val LEARN_JOIN_MAX = 3
/** How many games of the overall loss rate each foe's own rate is smoothed with. */
private const val LEARN_SMOOTH = 5.0
private const val DAY_MS = 86_400_000L

/** The species ids noted on the other side in any way: preview, brought, leads or what they showed. */
private fun MatchRecord.foes(baseOf: (String) -> String): Set<String> =
    (oppPreview + oppBrought + oppLeads + reveals.map { it.speciesId }).filter { it.isNotBlank() }.mapTo(LinkedHashSet(), baseOf)

/** The games the weights learn from: [format], the last [LEARN_DAYS] days, and at least one foe noted. */
fun learnableGames(matches: List<MatchRecord>, format: BattleFormat, now: Long): List<MatchRecord> =
    matches.filter { it.format == format && now - it.at <= LEARN_DAYS * DAY_MS && it.foes { id -> id }.isNotEmpty() }

/**
 * Per foe species (base id), the factor on its usage weight, 1..[LEARN_MAX]; empty under [LEARN_MIN_GAMES] games ([learnableGames]).
 * A foe the user loses to more often than usual counts more: its loss rate, smoothed with [LEARN_SMOOTH] games of the overall rate,
 * over that overall rate. Ties count half a loss. A species with no rise is left out. [baseOf] gives a Mega form's species.
 */
fun learnedWeights(matches: List<MatchRecord>, format: BattleFormat, now: Long, baseOf: (String) -> String = { it }): Map<String, Double> {
    val games = learnableGames(matches, format, now)
    if (games.size < LEARN_MIN_GAMES) return emptyMap()
    fun lost(m: MatchRecord) = when (m.result) { MatchResult.LOSS -> 1.0; MatchResult.TIE -> 0.5; MatchResult.WIN -> 0.0 }
    val overall = games.sumOf(::lost) / games.size
    if (overall >= 1.0) return emptyMap() // every game lost: no foe stands out
    val seen = HashMap<String, Int>()
    val losses = HashMap<String, Double>()
    games.forEach { m -> m.foes(baseOf).forEach { id -> seen.merge(id, 1, Int::plus); losses.merge(id, lost(m), Double::plus) } }
    return seen.filterValues { it >= LEARN_MIN_SEEN }.keys.sorted().mapNotNull { id ->
        val rate = (losses.getValue(id) + LEARN_SMOOTH * overall) / (seen.getValue(id) + LEARN_SMOOTH)
        val factor = (1 + (rate - overall) / (1 - overall)).coerceIn(1.0, LEARN_MAX)
        ((factor * 10).roundToInt() / 10.0).takeIf { it > 1.0 }?.let { id to it }
    }.toMap()
}

/** The team species of a noted foe: a Mega or battle-only form's own species, any other id as it is. */
fun foeSpecies(data: GameData, id: String): String =
    data.speciesById[id]?.takeIf { it.isMega || it.battleOnly != null }?.let { megaTeamForm(data, it) } ?: id

/**
 * The foes from outside the Top N that the user's own games add to the scored ones: factor [LEARN_JOIN] or more, the highest first, at
 * most [LEARN_JOIN_MAX], each with a usable set (a later threat's own, else one of [BrainContext.learnedFoes]).
 */
fun BrainContext.joinedFoes(): List<TeamSlot> {
    if (learned.isEmpty()) return emptyList()
    val slots = baseThreats().slots.filter { it.speciesId in data.speciesById }
    val top = slots.take(topN).mapTo(HashSet()) { it.speciesId }
    if (top.isEmpty()) return emptyList()
    return (slots.drop(topN) + learnedFoes)
        .filter { it.speciesId !in top && it.speciesId in data.speciesById && (learned[it.speciesId] ?: 1.0) >= LEARN_JOIN }
        .distinctBy { it.speciesId }.sortedWith(compareBy({ -learned.getValue(it.speciesId!!) }, { it.speciesId })).take(LEARN_JOIN_MAX)
}

/** The scored foes whose weight the user's games raise, with their factors, the highest first. */
fun BrainContext.learnedShown(): List<Pair<String, Double>> {
    if (learned.isEmpty()) return emptyList()
    val scored = baseThreats().slots.filter { it.speciesId in data.speciesById }.take(topN) + joinedFoes()
    return scored.mapNotNull { s -> learned[s.speciesId]?.let { s.speciesId!! to it } }.distinct().sortedWith(compareBy({ -it.second }, { it.first }))
}
