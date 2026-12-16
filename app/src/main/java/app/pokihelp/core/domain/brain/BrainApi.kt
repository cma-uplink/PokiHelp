package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.teams.Matchup

/** Champions VGC: bring 6, pick 4, lead 2 in Doubles; pick 3, lead 1 in Singles. Not in the data, so fixed here. */
const val PICK_DOUBLES = 4
const val LEAD_DOUBLES = 2
const val PICK_SINGLES = 3
const val LEAD_SINGLES = 1

/** Everything a brain is built from. [metaTeams] are SAMPLE teams; they decide the threats, never a usage weight. */
data class BrainContext(
    val data: GameData,
    val doubles: Boolean,
    val owned: List<OwnedEntry>,
    val metaTeams: List<MetaTeam>,
)

enum class Tone { GOOD, WARN, BAD, INFO }

/**
 * One explainable line. [key] is stable for the same fact ("weak:Ground", "role:fakeout", "threat:kingambit"), so two
 * scores can be compared line by line. [points]: this line's effect on the score (0 for INFO).
 */
data class Reason(val key: String, val text: String, val points: Double = 0.0, val tone: Tone = Tone.INFO)

enum class Part(val label: String) {
    TYPE_BALANCE("Type balance"), COVERAGE("Coverage"), THREATS("Meta threats"), SPEED_CONTROL("Speed control"),
    FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), PROTECT("Protect"),
    SPREAD("Spread moves"), FIELD("Weather and terrain"), POWER("Power"), MEGA("Mega Evolution"),
}

data class PartScore(val part: Part, val points: Double, val max: Double, val reasons: List<Reason>)

enum class Grade(val label: String, val min: Double) { S("S", 85.0), A("A", 75.0), B("B", 65.0), C("C", 50.0), D("D", 0.0) }

/** [grade] is null until all six slots are filled. [total] is 0..100. */
data class TeamScore(val total: Double, val parts: List<PartScore>, val grade: Grade?, val filled: Int)

enum class Role(val label: String) {
    FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), TAILWIND("Tailwind"),
    TRICK_ROOM("Trick Room"), SPEED_DROP("Speed drop"), PARALYSIS("Paralysis"), PRIORITY("Priority"),
    SPREAD("Spread moves"), PROTECT("Protect"), WEATHER("Weather"), TERRAIN("Terrain"),
    PHYSICAL("Physical attacker"), SPECIAL("Special attacker"), SUPPORT("Support"),
}

enum class BuildSource { OWNED_BUILD, TEAM_SLOT, PROPOSED }

/** A Pokémon with a concrete build. [buildLabel]: the owned build's label, or null. */
data class Candidate(val slot: TeamSlot, val owned: Boolean, val source: BuildSource, val buildLabel: String? = null) {
    val speciesId: String get() = slot.speciesId!!
}

/** [gain]: score points the team gains with [candidate] (may be negative). [reasons]: at most 3, biggest first. */
data class Suggestion(val candidate: Candidate, val gain: Double, val reasons: List<Reason>)

/** [owned] first in the UI; [notOwned] are shown with the "Not owned" tag. [ownedCount]: size of the collection. */
data class GapFill(val owned: List<Suggestion>, val notOwned: List<Suggestion>, val ownedCount: Int)

/** What Best 6 should be best at. [weather]: the weather the plan is built around. */
enum class TeamPlan(val label: String, val line: String, val weather: FieldKind? = null) {
    OVERALL("Best overall", "The strongest six for the current meta"),
    TRICK_ROOM("Trick Room", "Slow, hard hitters move first"),
    TAILWIND("Tailwind", "Double your team's Speed"),
    SUN("Sun", "Built around sun", FieldKind.SUN),
    RAIN("Rain", "Built around rain", FieldKind.RAIN),
    SAND("Sand", "Built around sand", FieldKind.SAND),
    SNOW("Snow", "Built around snow", FieldKind.SNOW),
    ATTACK("All-out attack", "Win before they can set up"),
    BULKY("Bulky", "Outlast the other team"),
    AROUND("Around a Pokémon", "Built to help the one you choose");

    /** The team must hold a Pokémon that sets the plan up. */
    val needsSetter: Boolean get() = this == TRICK_ROOM || this == TAILWIND || weather != null
}

data class BestSixOptions(
    val ownedOnly: Boolean = true,        // when fewer than 6 owned species exist, the rest is filled from all Pokémon
    val mustInclude: Set<String> = emptySet(), // species ids
    val exclude: Set<String> = emptySet(),     // species ids
    val budgetMs: Long = 1500,
    val plan: TeamPlan = TeamPlan.OVERALL,
    val around: String? = null,                // the chosen Pokémon of TeamPlan.AROUND, always kept
    val requiredJobs: Set<TeamJob> = emptySet(), // jobs the player insists on; one nobody in the pool can do ends up in PlanReport.unmet
    val teams: Int = 1,                        // how many good teams to return: the best one, then others at least two Pokémon apart
)

data class MemberPick(val slotIndex: Int, val candidate: Candidate, val reasons: List<Reason>)

/** How well a team does its plan, from its 0..100 fit. */
enum class FitLevel(val label: String, val min: Double) { STRONG("Strong", 75.0), GOOD("Good", 60.0), THIN("Thin", 0.0) }

enum class PlanJob(val label: String) {
    CHOSEN("Your pick"), SETTER("Setter"), BACKUP_SETTER("Backup setter"), PROTECTOR("Protects the setter"), ATTACKER("Attacker"),
    COVER("Covers a weakness"), INDEPENDENT("Works without it"), SPEED("Speed support"), SUPPORT("Support"),
}

/** A job of the blueprint (spec 9), in the order the result shows them. */
enum class TeamJob(val label: String) {
    SETTER("Sets it up"), GAINER("Gains from it"), FAKE_OUT("Fake Out"), SPEED("Speed control"), PIVOT("Pivot"), INTIMIDATE("Intimidate"),
    REDIRECTION("Redirection"), INDEPENDENT("Works without it"), MEGA("Mega Evolution"),
}

/** Who does [job] and how ("Incineroar" to "Parting Shot"); nobody: the team lacks it. */
data class JobLine(val job: TeamJob, val who: List<Pair<String, String>>)

/** The plan team next to the best overall six: at most 3 [lines], and the species ids swapped. */
data class PlanCompare(val lines: List<Reason>, val swappedIn: List<String>, val swappedOut: List<String>)

/**
 * Why these six suit [plan]. [fit] 0..100; [payoff]: what the plan wins them in matchups, null when it has no on and off; [notice]: what had to be added for the plan to work, said first; [jobs]: one
 * per slot; [compare]: null for the overall plan; [watch]: real weak points, at most 3; [checklist]: who does each blueprint job; [unmet]: required jobs nobody in the pool could fill.
 */
data class PlanReport(
    val plan: TeamPlan, val fit: Double, val fitReason: String, val notice: String?,
    val jobs: List<PlanJob>, val compare: PlanCompare?, val watch: List<Reason>, val setterName: String? = null, val payoff: String? = null, val checklist: List<JobLine> = emptyList(),
    val unmet: List<TeamJob> = emptyList(),
) {
    val level: FitLevel get() = fitLevel(fit)
}

fun fitLevel(fit: Double): FitLevel = FitLevel.entries.first { fit >= it.min }

enum class ReadyLevel { READY, THIN, NO_SETTER, UNAVAILABLE }

/** Whether the pool can play a plan; [text] starts with the level in words. */
data class PlanReadiness(val level: ReadyLevel, val text: String)

data class BestTeam(
    val slots: List<TeamSlot>,   // 6 slots, items assigned under Item Clause
    val score: TeamScore,
    val members: List<MemberPick>,
    val notOwnedCount: Int,
    val timedOut: Boolean,
    val evaluated: Int,          // teams scored, for the progress line
    val plan: PlanReport? = null, // null only from a brain without plans
    val others: List<BestTeam> = emptyList(), // the other good teams asked for, best first; fewer when the pool has no more
)

/** [takenBySlot]: another slot holds this item (Item Clause); such items are never in `suggested`. */
data class ItemSuggestion(val itemId: String, val value: Double, val reasons: List<Reason>, val takenBySlot: Int? = null)

/** Up to `limit` free items, best first; [betterButTaken]: a higher-valued item another slot holds, or null. */
data class ItemAdvice(val suggested: List<ItemSuggestion>, val betterButTaken: ItemSuggestion?)

/** [replaceIndex]: the move slot (0..3) to overwrite, or null when there is a free slot or it is already on the slot. */
data class MoveSuggestion(val moveId: String, val value: Double, val reasons: List<Reason>, val replaceIndex: Int? = null)

data class SpeedTarget(val threatId: String, val threatSpeed: Int, val mySpeed: Int, val spNeeded: Int)

data class BuildAdvice(
    val moves: List<MoveSuggestion>,     // the best 4, in pick order
    val changes: List<MoveSuggestion>,   // of [moves], those not on the slot now, each with replaceIndex
    val ability: String?, val abilityReasons: List<Reason>,
    val nature: Nature, val natureReasons: List<Reason>,
    val sp: Stats, val spReasons: List<Reason>,
    val speedTarget: SpeedTarget?,
    val items: ItemAdvice,
)

enum class CheckKind(val label: String) {
    SPEED_CONTROL("Speed control"), FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"),
    SPREAD("Spread moves"), PROTECT("Protect"), COVERAGE("Coverage"), WEAK_SPOTS("Weak spots"), THREATS("Meta threats"),
}
enum class CheckStatus(val label: String) { DONE("Done"), PARTIAL("Partly"), MISSING("Missing") }

sealed interface Fix {
    val reason: Reason
    data class AddMove(val slot: Int, val moveId: String, val replaceIndex: Int?, override val reason: Reason) : Fix
    data class SetAbility(val slot: Int, val abilityId: String, override val reason: Reason) : Fix
    data class SetItem(val slot: Int, val itemId: String, override val reason: Reason) : Fix
    /** [replaceSlot]: null puts it in the first empty slot. */
    data class AddPokemon(val suggestion: Suggestion, val replaceSlot: Int?, override val reason: Reason) : Fix
    data class OpenWeakness(val type: String, override val reason: Reason) : Fix
    data class OpenCounters(val threatId: String, override val reason: Reason) : Fix
}

data class CheckItem(val kind: CheckKind, val status: CheckStatus, val text: String, val fixes: List<Fix>)

/** [multiplier] counts the ability; [byAbility]: the ability's name when it changed the multiplier. */
data class MemberExposure(val slot: Int, val speciesId: String, val multiplier: Double, val byAbility: String?)

data class ThreatHit(val slot: Int, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val kind: VerdictKind, val text: String)

/** A sample threat that carries a move of the type, and what that move does to each member weak to it. */
data class ThreatUse(val threat: TeamSlot, val metaTeamName: String, val moveId: String, val hits: List<ThreatHit>)

data class Swap(val outSlot: Int, val incoming: Suggestion)

data class WeaknessFixes(
    val resisters: List<Suggestion>,          // owned first, then not owned; each resists or is immune
    val berries: List<Pair<Int, ItemSuggestion>>, // slot to resist berry
    val moves: List<Fix.AddMove>,
    val abilities: List<Fix.SetAbility>,
    val swaps: List<Swap>,
)

data class WeaknessDetail(
    val type: String,
    val teamWeakTypes: List<String>,   // the filter chips: only types the team is weak to (net > 0), grid order
    val members: List<MemberExposure>,
    val threats: List<ThreatUse>,
    val fixes: WeaknessFixes,
)

data class OpponentAnswer(val opponent: Int, val bestSlot: Int?, val outcome: Matchup?, val text: String)

/** Slot indices into the user's team: [bring] the picked members, [lead] the starters, [back] brought but not leading. */
data class BringPlan(
    val bring: List<Int>, val lead: List<Int>, val back: List<Int>, val value: Double,
    val reasons: List<Reason>, val answers: List<OpponentAnswer>, val alternatives: List<BringPlan>,
)

enum class MatchVerdict(val label: String) { GOOD("Good"), EVEN("Even"), BAD("Bad") }
data class MetaMatchup(val index: Int, val team: MetaTeam, val verdict: MatchVerdict, val value: Double, val reasons: List<Reason>, val plan: BringPlan)

/**
 * The team brain. Every function is CPU work: call it from Dispatchers.Default. Long ones take [checkCancel], called
 * between units of work (pass `{ ensureActive() }`). [slots] is always the team's 6 slots, empty ones included, so
 * slot indices match the editor.
 */
interface TeamBrain {
    val context: BrainContext
    fun score(slots: List<TeamSlot>): TeamScore
    fun checklist(slots: List<TeamSlot>): List<CheckItem>
    fun fillGaps(slots: List<TeamSlot>, role: Role? = null, limit: Int = 5, checkCancel: () -> Unit = {}): GapFill
    fun bestSix(options: BestSixOptions = BestSixOptions(), checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): BestTeam
    /** Every plan's readiness from the owned Pokémon, or from all of them when [ownedOnly] is off. */
    fun planReadiness(ownedOnly: Boolean = true, checkCancel: () -> Unit = {}): Map<TeamPlan, PlanReadiness>
    /** How well [slots] do [plan], 0..100 (Best 6's plan fit); 0 from a brain without plans. */
    fun planFit(slots: List<TeamSlot>, plan: TeamPlan): Double = 0.0
    fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int = 3): ItemAdvice
    fun buildFor(slots: List<TeamSlot>, slot: Int): BuildAdvice
    fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit = {}): WeaknessDetail
    /** [opponents]: up to 6 slots; a slot with no moves gets the sample build when the species is in a meta team, else a proposed build. */
    fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit = {}): BringPlan
    fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit = {}): List<MetaMatchup>
    /** Strong Pokémon for any team (not usage): for "Strong picks you don't have". Not-owned only. */
    fun strongPicks(limit: Int = 10, checkCancel: () -> Unit = {}): List<Suggestion>
}
