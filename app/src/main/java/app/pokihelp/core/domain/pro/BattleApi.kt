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

/** Speed conditions on the opposing Pokémon at the moment of an observation. */
data class TheirSpeedState(val stage: Int = 0, val tailwind: Boolean = false, val paralyzed: Boolean = false,
                           val itemGone: Boolean = false, val hpPercent: Double = 100.0, val mega: Boolean = false)
data class FieldState(
    val doubles: Boolean, val weather: Weather = Weather.NONE, val terrain: Terrain = Terrain.NONE,
    val trickRoom: Boolean = false, val myTailwind: Boolean = false, val theirTailwind: Boolean = false,
    val myReflect: Boolean = false, val myLightScreen: Boolean = false, val myAuroraVeil: Boolean = false,
    val theirReflect: Boolean = false, val theirLightScreen: Boolean = false, val theirAuroraVeil: Boolean = false,
)

/** My Pokémon exactly as built; [stage] is its Speed stage, [hp] its current HP (we see our own numbers).
 *  [itemGone]: its held item was used up or taken (Sitrus eaten, Sash broken, Knocked Off). */
data class MyMon(val slot: TeamSlot, val mega: Boolean, val hp: Int, val maxHp: Int, val speedStage: Int = 0,
                 val paralyzed: Boolean = false, val atkStage: Int = 0, val firstTurnOut: Boolean = false, val protectedLastTurn: Boolean = false,
                 val itemGone: Boolean = false)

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

/** Posterior over [sets] (sum 1) plus move guesses. [noUsage]: the species has no usage entry; only revealed facts and wide spreads. */
data class Belief(
    val speciesId: String,
    val sets: List<Weighted<SetGuess>>,
    val moves: List<MoveGuess>,
    val observations: List<Observation>,
    val noUsage: Boolean,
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
    /** How well [obs] fits [belief] before floors (0..1); below 1e-6 the logs fit no usual set (spec 10). Engines without it always fit. */
    fun evidence(belief: Belief, obs: Observation): Double = 1.0
    fun speed(belief: Belief, state: TheirSpeedState, field: FieldState): SpeedRange
}

/** One matchup's numbers. [likely]: the top set's range; [min]/[max]: across sets with p >= 0.02; [koChance]: this use, weighted. */
data class LiveHit(val moveId: String, val likelyMin: Double, val likelyMax: Double, val min: Double, val max: Double,
                   val koChance: Double, val accuracy: Double)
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
data class TurnIdea(val actions: List<Action>, val score: Double, val risk: Risk, val lossChance: Double, val reasons: List<Reason>)

interface BattleEngine {
    val inference: SetInference
    fun matchups(view: BattleView): List<LiveMatchup>
    /** Best first, at most [limit]; empty when nothing is active. */
    fun turnIdeas(view: BattleView, limit: Int = 3, checkCancel: () -> Unit = {}): List<TurnIdea>
}
