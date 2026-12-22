package app.pokihelp.core.domain.pro

import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather

/** One full guess at an opposing Pokémon's set. [formId]: the battle form (a Mega entry's id, or the species). */
data class SetGuess(val formId: String, val item: String?, val ability: String, val nature: Nature, val sp: Stats, val synthetic: Boolean)
data class Weighted<T>(val value: T, val p: Double)

/**
 * Speed conditions on the opposing Pokémon at the moment of an observation. [intimidated]: Intimidate drops it took since it came
 * in (each one is Atk -1 unless its ability blocks or turns it, see intimidateBoosts).
 */
data class TheirSpeedState(val stage: Int = 0, val tailwind: Boolean = false, val paralyzed: Boolean = false,
                           val itemGone: Boolean = false, val hpPercent: Double = 100.0, val mega: Boolean = false, val intimidated: Int = 0)
data class FieldState(
    val doubles: Boolean, val weather: Weather = Weather.NONE, val terrain: Terrain = Terrain.NONE,
    val trickRoom: Boolean = false, val myTailwind: Boolean = false, val theirTailwind: Boolean = false,
    val myReflect: Boolean = false, val myLightScreen: Boolean = false, val myAuroraVeil: Boolean = false,
    val theirReflect: Boolean = false, val theirLightScreen: Boolean = false, val theirAuroraVeil: Boolean = false,
)

/** My Pokémon exactly as built; [stage] is its Speed stage, [hp] its current HP (we see our own numbers).
 *  [itemGone]: its held item was used up or taken (Sitrus eaten, Sash broken, Knocked Off).
 *  [intimidated]: their Intimidate drops it took since it came in (as [TheirSpeedState.intimidated]). */
data class MyMon(val slot: TeamSlot, val mega: Boolean, val hp: Int, val maxHp: Int, val speedStage: Int = 0,
                 val paralyzed: Boolean = false, val atkStage: Int = 0, val firstTurnOut: Boolean = false, val protectedLastTurn: Boolean = false,
                 val itemGone: Boolean = false, val intimidated: Int = 0)

sealed interface Observation {
    data class MoveSeen(val moveId: String) : Observation
    data class ItemSeen(val itemId: String?) : Observation            // null = it holds nothing
    data class AbilitySeen(val abilityId: String) : Observation
    data class MegaEvolved(val formId: String) : Observation
    data object NotChoiceLocked : Observation                          // used two different moves without switching out
    data class ItemTaken(val itemId: String) : Observation             // another opposing Pokémon holds it (Item Clause)
    data object MegaElsewhere : Observation                            // another opposing Pokémon Mega Evolved
    /** My attack hit it: its HP went from [before] to [after] percent (0 = fainted). */
    data class TookHit(val attacker: MyMon, val moveId: String, val field: FieldState, val crit: Boolean, val spread: Boolean,
                       val before: Double, val after: Double, val state: TheirSpeedState) : Observation
    /** Its attack hit my Pokémon for [hpLost] HP (exact). [defender] is my Pokémon as it was before the hit: its hp is the HP before. */
    data class DealtHit(val defender: MyMon, val moveId: String, val field: FieldState, val crit: Boolean, val spread: Boolean,
                        val hpLost: Int, val state: TheirSpeedState) : Observation
    /** In one turn, my [mine] and this Pokémon both used a move; [theyFirst] = it moved first. */
    data class Order(val mine: MyMon, val myMoveId: String, val theirMoveId: String, val theyFirst: Boolean,
                     val field: FieldState, val state: TheirSpeedState) : Observation
}

data class SpeedRange(val min: Int, val max: Int, val likely: Int, val likelyP: Double)
data class MoveGuess(val moveId: String, val p: Double, val revealed: Boolean)

/**
 * Posterior over [sets] (sum 1) plus move guesses. [noUsage]: the species has no usage entry; only revealed facts and wide spreads.
 * [fits]: per set, whether it explains every log since the last misfit without floors; empty when all do. [misfitAt]: indexes into
 * [observations] of the logs that no such set explained (spec 10: "These logs don't fit any usual set"); the guesses after one
 * came only from floors. Engines without floors leave both empty.
 */
data class Belief(
    val speciesId: String,
    val sets: List<Weighted<SetGuess>>,
    val moves: List<MoveGuess>,
    val observations: List<Observation>,
    val noUsage: Boolean,
    val fits: List<Boolean> = emptyList(),
    val misfitAt: List<Int> = emptyList(),
)
/** Marginals, biggest first, and the most likely set (PT0 implements these three; pure). */
fun Belief.itemShares(): List<Weighted<String?>> = marginal { it.item }
fun Belief.abilityShares(): List<Weighted<String>> = marginal { it.ability }
/** The heaviest set; ties go to the first. A belief always holds at least one set. */
fun Belief.topGuess(): SetGuess = sets.maxBy { it.p }.value

/** Summed weight per value, biggest first; ties by value text (no item last). */
private fun <K> Belief.marginal(key: (SetGuess) -> K): List<Weighted<K>> =
    sets.groupBy { key(it.value) }.map { (k, ws) -> Weighted(k, ws.sumOf { it.p }) }
        .sortedWith(compareBy({ -it.p }, { it.value == null }, { it.value.toString() }))

interface SetInference {
    /** Team-preview prior for [speciesId] (a team species; its Mega entries are folded in). */
    fun prior(speciesId: String): Belief
    fun update(belief: Belief, obs: Observation): Belief
    /**
     * How well [obs] fits [belief] before floors (0..1), counting only the sets that fit the earlier logs; below 1e-6 the logs fit
     * no usual set (spec 10). Engines without it always fit.
     */
    fun evidence(belief: Belief, obs: Observation): Double = 1.0
    fun speed(belief: Belief, state: TheirSpeedState, field: FieldState): SpeedRange
}

/**
 * One matchup's numbers. [likelyMin]/[likelyMax]: the top set's range; [min]/[max]: across the sets used; [koChance]: this use,
 * weighted over those sets. [share]: how much of the belief the sets used cover (1 = all of it); see [cappedChance].
 * [fewestHits]..[mostHits]: uses that KO the top set from its HP now, later uses counted as they land (no Multiscale, a resist
 * berry eaten, Sitrus healed), misses not; [MANY_HITS] means that many or more. [charges]: it spends this turn charging.
 */
data class LiveHit(val moveId: String, val likelyMin: Double, val likelyMax: Double, val min: Double, val max: Double,
                   val koChance: Double, val accuracy: Double, val share: Double = 1.0,
                   val fewestHits: Int = MANY_HITS, val mostHits: Int = MANY_HITS, val charges: Boolean = false)
/** Hits to a KO are counted up to here. */
const val MANY_HITS = 5

/** Sets that cover at least this much of the belief stand for all of it. */
private const val ALL_SETS = 0.95
/** From this chance on, a percent reads as certain. */
private const val NEAR_SURE = 0.9

/**
 * Damage odds come from a foe's likeliest sets only. While those cover clearly less than all ([share]), a near-certain [p] must not
 * read as certain: ">90%" when it holds even if every other set survives, else "likely". Null: say the percent itself.
 * The one rule for the live calcs and the turn ideas.
 */
fun cappedChance(p: Double, share: Double): String? = when {
    share >= ALL_SETS || pct100(p) < NEAR_SURE -> null
    // The rest of the belief may all survive: p * share is what is sure.
    p * share >= NEAR_SURE -> ">90%"
    else -> "likely"
}

/** [p] as the screen rounds it, so 0.895 counts as 90%. */
private fun pct100(p: Double) = Math.round(p * 100) / 100.0
data class LiveMatchup(val mine: Int, val theirs: Int, val myBest: LiveHit?, val theirBest: LiveHit?, val theyFirstChance: Double)

data class TheirMon(val speciesId: String, val belief: Belief, val hpPercent: Double, val state: TheirSpeedState,
                    val firstTurnOut: Boolean = false, val protectedLastTurn: Boolean = false)
/** Active slots by position (index 0, 1 in Doubles; 0 in Singles); null = empty. [bench]: my Pokémon not active and not fainted. */
data class BattleView(val mine: List<MyMon?>, val theirs: List<TheirMon?>, val bench: List<MyMon>, val field: FieldState, val turn: Int)

sealed interface Action {
    val user: Int
    data class UseMove(override val user: Int, val moveId: String, val target: Int?) : Action // target: their position; null = no target choice
    data class Switch(override val user: Int, val benchIndex: Int) : Action
}
enum class Risk(val label: String) { LOW("Low risk"), MEDIUM("Medium risk"), HIGH("High risk") }
/** [lossChance]: chance one of mine faints before acting this turn, under the foe model (Section 6.4). */
data class TurnIdea(val actions: List<Action>, val score: Double, val risk: Risk, val lossChance: Double, val reasons: List<Reason>,
                    /** How much of the foes' beliefs the sets behind the odds cover; see [cappedChance]. */ val share: Double = 1.0)

interface BattleEngine {
    val inference: SetInference
    fun matchups(view: BattleView): List<LiveMatchup>
    /** Best first, at most [limit]; empty when nothing is active. */
    fun turnIdeas(view: BattleView, limit: Int = 3, checkCancel: () -> Unit = {}): List<TurnIdea>
}
