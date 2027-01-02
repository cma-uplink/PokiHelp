package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TeamScore

/*
 * The one builder (docs/superpowers/specs/2026-12-29-one-builder-design.md). Screens talk to [TeamBuilder] only; the engines behind it are
 * the brain's tested ones. Every score here is the full TeamBrain.score, never an estimate and never a predicted win percentage.
 */

/** "What do you want to do?" */
enum class BuilderTask { BETTER, META, AROUND, FIX, TUNE }

/** "How much may I change?": a hard limit. [members]: Pokémon that may be swapped out; filling an empty place never counts. */
enum class ChangeLimit(val label: String, val members: Int) { SETS("Sets only", 0), FEW("1-2 Pokémon", 2), ANY("Anything", TEAM_SIZE) }

/** A wish, not a permission. [BOTH]: Tailwind and Trick Room in one team. */
enum class BuilderStyle(val label: String) {
    ANY("Any"), TRICK_ROOM("Trick Room"), TAILWIND("Tailwind"), BOTH("Both"), HYPER_OFFENSE("Hyper offense"), BALANCE("Balance"),
    WEATHER("Weather"), PERISH_SONG("Perish Song"),
}

/** What "Fix a weakness" is about. [Foe.set]: its known set (a lost match, the Threats tab), else its usual one. */
sealed interface BuilderProblem {
    data class Foe(val speciesId: String, val set: TeamSlot? = null) : BuilderProblem
    data class Type(val type: String) : BuilderProblem
    /** "I keep losing to Trick Room": [style] is never ANY or BALANCE. */
    data class Style(val style: BuilderStyle) : BuilderProblem
    /** A lost match: the foes that were brought, their sets where known. */
    data class LostMatch(val foes: List<Foe>) : BuilderProblem
}

/**
 * One request. [slots]: the team's six places, the locks on them ([TeamSlot.keep], [TeamSlot.locks]). [main]: the main Pokémon's team species,
 * null for the Mega. [foes]: Pokémon picked by hand for "Beat the meta", on top of the [top] ones. [ownedOnly]: only the player's own.
 * [exclude]: species left out for this run only.
 */
data class BuilderRequest(
    val task: BuilderTask, val slots: List<TeamSlot>, val main: String? = null, val limit: ChangeLimit = ChangeLimit.FEW,
    val style: BuilderStyle = BuilderStyle.ANY, val problem: BuilderProblem? = null, val foes: Set<String> = emptySet(),
    val ownedOnly: Boolean = false, val exclude: Set<String> = emptySet(),
    /** "Only tune the sets" for one Pokémon (the slot editor); null tunes all six. */
    val onlySlot: Int? = null,
    /** Protected places (the main Pokémon, the only speed setter) the player allowed to go: "Allow it" on a [StyleNeed]. Their locks still hold. */
    val release: Set<Int> = emptySet(),
    /** How many of the top Pokémon "Beat the meta" goes after, besides [foes]; null: the app-wide Top N. */
    val top: Int? = null,
)

/** Two locks that can't both hold, or a lock the game doesn't allow; [text] is the whole line the player reads. */
data class LockConflict(val slots: Set<Int>, val text: String)

/**
 * The style needs more than the request allows; said before any search. [text]: what it needs. [swaps]: the least Pokémon to change;
 * [protectedSlots]: protected members (the main Pokémon, the only speed setter) that would have to go. The two ways out are "allow it"
 * ([allowed]) and "keep the style the team has" ([kept]).
 */
data class StyleNeed(val text: String, val swaps: Int, val protectedSlots: Set<Int>, val allowed: BuilderRequest, val kept: BuilderRequest)

/** What must be settled before a search; both empty or null: go. */
data class BuilderCheck(val conflicts: List<LockConflict> = emptyList(), val style: StyleNeed? = null)

/** How a partner helps. Each alternative shows its own. */
enum class HelpKind(val label: String) {
    SAFE("Takes it safely"), HITS_BACK("Takes it and hits back"), THREATENS("Threatens the attacker"), BLOCKS("Pulls or blocks it"), FILLS("Fills a gap"),
}

/**
 * One Pokémon for a place, with the set it comes with. [good] and [catches]: both sides, plain words, calc-backed. [gain]: the real score
 * with it minus the team's before (negative: a cost). [betterWhen]: "the better choice when …" (null on the best pick). [betterAt] and
 * [worseAt]: compared with the best pick, empty on the best pick itself. [slots]: the whole team with it.
 */
data class BuilderPick(
    val speciesId: String, val place: Int, val set: TeamSlot, val kind: HelpKind, val good: List<Reason>, val catches: List<Reason>, val gain: Double,
    val slots: List<TeamSlot>, val owned: Boolean = false, val betterWhen: String? = null, val betterAt: List<String> = emptyList(), val worseAt: List<String> = emptyList(),
)

/**
 * The choice for one place: never one answer. From three members on the most points come first; before that, or with a problem to solve, who helps best and then the other ways to help; the screen shows [SHOWN] and
 * "Show more". [shortBecause]: said when only a few make sense. [alreadyFine]: nothing needs fixing here, in one line.
 */
data class BuilderChoice(
    val title: String, val best: BuilderPick?, val alsoGood: List<BuilderPick>, val shortBecause: String? = null, val alreadyFine: String? = null, val timedOut: Boolean = false,
) {
    companion object { const val SHOWN = 4 }
}

enum class OwnFit(val label: String) { GREAT("Great fit"), CATCH("Works, with a catch"), RISKY("Risky") }

/** "Choose my own": an honest verdict that never blocks. [slots] null only when no team can hold it ([impossible] says why: already on the team). */
data class OwnVerdict(
    val speciesId: String, val fit: OwnFit, val good: List<Reason>, val catches: List<Reason>, val place: Int?, val slots: List<TeamSlot>?, val gain: Double?, val impossible: String? = null,
)

/**
 * The answer of BETTER, META, FIX and TUNE. [changes] can be ticked one by one; [TeamBuilder.scoreOf] gives the real score of exactly the
 * ticked ones. [gains], [costs]: what the team now beats and what it gives up, with all of them. [lockCost]: one line when a lock cost
 * something. [more]: changes that fix a gap but don't raise the score, each with its cost. [choice]: FIX's three-part choice.
 * [beaten]: for META with changes, how many of the chosen foes the team then beats, and how many there are.
 */
data class BuilderResult(
    val request: BuilderRequest, val before: TeamScore, val after: TeamScore, val changes: List<Change>, val gains: List<String>, val costs: List<String>,
    val more: List<Change> = emptyList(), val lockCost: String? = null, val choice: BuilderChoice? = null, val beaten: Pair<Int, Int>? = null,
    /** Honest words when nothing scored higher: what the team does well and the risk left. */
    val verdict: String? = null, val timedOut: Boolean = false,
)

/** The steps of building around a Pokémon, in order. The player can go back, skip, or finish at any of them. */
enum class BuildStep(val label: String) {
    SET("Its set and its job"), SPEED("Its speed plan"), STOPS("What stops it"), HELP("Who helps"), SUPPORT("Support"), GAPS("Fill the gaps"), FINISH("Finish the sets"),
}

/** One speed plan against the real speeds of the meta. [good] and [bad]: what it wins and loses; [advised]: the builder's pick. */
data class SpeedChoice(val style: BuilderStyle, val plan: SpeedPlan, val good: List<String>, val bad: List<String>, val advised: Boolean, val firstBefore: Int, val firstAfter: Int, val of: Int)

/** One thing that stops the main Pokémon, only when top Pokémon really carry it. [damage]: "Rock Slide: 82 to 98%". */
data class Stopper(val type: String, val multiplier: Double, val foes: List<String>, val damage: List<String>)

/** What a step says about the team so far. Lines are empty where the step has none; [choices] are the places to fill. */
data class StepView(
    val step: BuildStep, val slots: List<TeamSlot>, val lines: List<Reason> = emptyList(), val speeds: List<SpeedChoice> = emptyList(), val stoppers: List<Stopper> = emptyList(),
    val choices: List<BuilderChoice> = emptyList(), /** Mega form the numbers are for: "Numbers after Mega Evolving". */ val formNote: String? = null,
)

/** One finished team. [plays]: how it plays, one line; [differs]: how it differs from the first. [surprise]: the plan of the Surprise team. */
data class FinishedTeam(val slots: List<TeamSlot>, val score: TeamScore, val plays: String, val differs: String? = null, val beats: List<String> = emptyList(), val risks: List<String> = emptyList(), val surprise: SurprisePlan? = null)

/** Up to three teams that play differently, best first, then a Surprise team when there is a good one; [fewer] says why there are not three. */
data class FinishedTeams(val teams: List<FinishedTeam>, val fewer: String? = null, val timedOut: Boolean = false) {
    /** How many are safe teams. */
    val safe: Int get() = teams.count { it.surprise == null }
}

/** 0..1, and what is tried right now ("Trying Swampert"). */
data class BuilderProgress(val share: Float, val trying: String? = null)

/**
 * The builder. Every function is CPU work: call it off the main thread; [cancel] throws to stop. No answer ever changes a locked thing, breaks
 * the change limit, or removes the main Pokémon or the only speed setter: [LockGuard] holds for all of them.
 */
interface TeamBuilder {
    /** The species the player marked as theirs. */
    val ownedIds: Set<String> get() = emptySet()
    fun check(request: BuilderRequest): BuilderCheck
    /** BETTER, META, FIX and TUNE on a team with at least one Pokémon. */
    fun improve(request: BuilderRequest, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}): BuilderResult
    /** The real score of [slots] with exactly [changes]. */
    fun scoreOf(slots: List<TeamSlot>, changes: List<Change>, cancel: () -> Unit = {}): TeamScore
    /** The three-part choice for [place] (null: the first empty one, else the place that gains most within the limit). */
    fun choose(request: BuilderRequest, place: Int? = null, cancel: () -> Unit = {}): BuilderChoice
    fun ownChoice(request: BuilderRequest, speciesId: String, place: Int? = null, cancel: () -> Unit = {}): OwnVerdict
    /** One step of building around [BuilderRequest.main]; the team so far is [BuilderRequest.slots]. */
    fun step(request: BuilderRequest, step: BuildStep, cancel: () -> Unit = {}): StepView
    /** Fills what is empty and finishes every set: "Build me a strong team" and "Finish it for me". */
    fun finish(request: BuilderRequest, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}): FinishedTeams
}
