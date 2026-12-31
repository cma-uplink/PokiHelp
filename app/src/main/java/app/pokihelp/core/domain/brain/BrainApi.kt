package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.metaThreats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.teams.Matchup
import kotlinx.serialization.Serializable

/** Champions VGC: bring 6, pick 4, lead 2 in Doubles; pick 3, lead 1 in Singles. Not in the data, so fixed here. */
const val PICK_DOUBLES = 4
const val LEAD_DOUBLES = 2
const val PICK_SINGLES = 3
const val LEAD_SINGLES = 1

/**
 * Everything a brain is built from. [metaTeams] are the meta teams (tournament or sample); they decide the Meta check, never a
 * usage weight. [threats]: the format's threats with their source; null means the sample teams ([threatSource]). [usageFor]: what
 * players run on one species (Battle Data, else Smogon), the brain's one usage input; null means no usage for that species.
 * [topN]: the user's Top N (Preferences.teamFoeCount, 10 to 50), the same list the Threats tab checks: every brain feature scores
 * against the first [topN] threats.
 */
data class BrainContext(
    val data: GameData,
    val doubles: Boolean,
    val owned: List<OwnedEntry>,
    val metaTeams: List<MetaTeam>,
    val threats: BrainThreats? = null,
    val usageFor: (speciesId: String) -> SlotUsage? = NoUsage,
    val topN: Int = SCORED_THREATS,
    /** From the match log ([learnedWeights]): per foe species, the factor on its usage weight. Empty: every score is the plain one. */
    val learned: Map<String, Double> = emptyMap(),
    /** Sets for [learned] foes that may lie outside the Top N ([joinedFoes] picks the ones that are scored too). */
    val learnedFoes: List<TeamSlot> = emptyList(),
    /** The "Don't suggest" list, every team's. No suggestion of [TeamBrain] holds a blocked thing; scores and foes never read it. */
    val blocks: Set<Block> = emptySet(),
    /** The team whose own [blocks] hold too ([TeamBrain.forTeam]); null: only those for every team. */
    val teamId: String? = null,
    /** The top tournament teams [invites] reads, more than [metaTeams] holds; empty with no tournament file. They never change a score. */
    val library: List<MetaTeam> = emptyList(),
    /** Every member of every team in the tournament file, one entry per team: what the Set check calls a played set ([playedOn]). */
    val played: List<TeamSlot> = emptyList(),
)

/** [baseThreats], its labels saying so when the user's own games add foes to them ([joinedFoes]). */
fun BrainContext.threatSource(): BrainThreats = baseThreats().let { t ->
    if (joinedFoes().isEmpty()) t else t.copy(short = "${t.short} + your games", line = "${t.line} + your games")
}

/** The threats the brain uses and their source: [BrainContext.threats], else the species of the meta teams, labelled Sample. */
internal fun BrainContext.baseThreats(): BrainThreats =
    threats ?: BrainThreats(metaThreats(metaTeams), "Sample", "Sample teams, not real usage", isSample = true, fromTeams = true)

enum class Tone { GOOD, WARN, BAD, INFO }

/**
 * One explainable line. [key] is stable for the same fact ("weak:Ground", "role:fakeout", "threat:kingambit"), so two
 * scores can be compared line by line. [points]: this line's effect on the score (0 for INFO).
 */
@Serializable
data class Reason(val key: String, val text: String, val points: Double = 0.0, val tone: Tone = Tone.INFO)

enum class Part(val label: String) {
    TYPE_BALANCE("Type balance"), COVERAGE("Coverage"), THREATS("Meta threats"), SPEED_CONTROL("Speed control"),
    FAKE_OUT("Turn-1 support"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), PROTECT("Protect"),
    SPREAD("Spread moves"), FIELD("Weather and terrain"), POWER("Power"), MEGA("Mega Evolution"),
    META_TEAMS("Top teams"), DISRUPTION("Disruption"), WIN_CONDITION("Win condition"), SWITCH_INS("Switch-ins"),
    PAIR_PLAY("Pair play"),
}

@Serializable
data class PartScore(val part: Part, val points: Double, val max: Double, val reasons: List<Reason>)

enum class Grade(val label: String, val min: Double) { S("S", 85.0), A("A", 75.0), B("B", 65.0), C("C", 50.0), D("D", 0.0) }

/** [grade] is null until all six slots are filled. [total] is 0..100. */
@Serializable
data class TeamScore(val total: Double, val parts: List<PartScore>, val grade: Grade?, val filled: Int)

enum class Role(val label: String) {
    FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), TAILWIND("Tailwind"),
    TRICK_ROOM("Trick Room"), SPEED_DROP("Speed drop"), PARALYSIS("Paralysis"), PRIORITY("Priority"),
    SPREAD("Spread moves"), PROTECT("Protect"), WEATHER("Weather"), TERRAIN("Terrain"),
    PHYSICAL("Physical attacker"), SPECIAL("Special attacker"), SUPPORT("Support"),
    PERISH_SONG("Perish Song"), /** Its ability or a move of its set stops foes from switching ([TRAP_ABILITIES], [TRAP_MOVES]). */ TRAP("Keeps foes in"),
}

/** The label inside a sentence ("Brings spread moves"): move and ability names keep their capitals, plain words do not. */
val Role.inSentence: String get() = when (this) {
    Role.FAKE_OUT, Role.INTIMIDATE, Role.TAILWIND, Role.TRICK_ROOM, Role.PERISH_SONG -> label
    else -> label.lowercase()
}

enum class BuildSource {
    OWNED_BUILD, TEAM_SLOT, PROPOSED,
    /** The anchor's set for its chosen role ([AnchorRole]): kept as it is. */
    PLAYED_AS,
}

/** A Pokémon with a concrete build. [buildLabel]: the owned build's label, or null. */
data class Candidate(val slot: TeamSlot, val owned: Boolean, val source: BuildSource, val buildLabel: String? = null) {
    val speciesId: String get() = slot.speciesId!!
}

/** [gain]: score points the team gains with [candidate] (may be negative). [reasons]: at most 3, biggest first. */
data class Suggestion(val candidate: Candidate, val gain: Double, val reasons: List<Reason>)

/** How Build around's anchor is meant to be played ("Play it as"). Auto leaves it to the search. */
enum class AnchorRole(val label: String) { AUTO("Auto"), SWEEP("Sweep late"), LEAD("Lead hard"), SUPPORT("Support") }

/** [owned] first in the UI; [notOwned] are shown with the "Not owned" tag. [ownedCount]: size of the collection. */
data class GapFill(val owned: List<Suggestion>, val notOwned: List<Suggestion>, val ownedCount: Int)

data class BestSixOptions(
    val ownedOnly: Boolean = true,        // when fewer than 6 owned species exist, the rest is filled from all Pokémon
    val mustInclude: Set<String> = emptySet(), // species ids
    val exclude: Set<String> = emptySet(),     // species ids
    val budgetMs: Long = 1500,
    /** Build around this species id (base or Mega form): it is always in, at slot 0, and partners are pulled toward supporting it. */
    val anchor: String? = null,
    /** How [anchor] is played: its set, its partners and its place in battle; Auto gives the teams as without it. */
    val anchorRole: AnchorRole = AnchorRole.AUTO,
)

/** [anchorReasons]: why this partner was picked with the anchor, at most 2, GOOD; empty for the anchor itself and with no anchor. */
data class MemberPick(val slotIndex: Int, val candidate: Candidate, val reasons: List<Reason>, val anchorReasons: List<Reason> = emptyList())

/**
 * One Pokémon as the centre of a team (spec 2026-12-25): [strengths] (GOOD, at most 4) what it brings, [limits] (WARN, at most 4)
 * what to watch out for, [needs] role words for partners in priority order ("Trick Room", "Fake Out", "Covers Ice").
 * [speciesId] is the team species; [megaStone] the stone it must hold when a Mega form was chosen.
 */
data class AnchorProfile(
    val speciesId: String,
    val megaStone: String?,
    val strengths: List<Reason>,
    val limits: List<Reason>,
    val needs: List<String>,
)

data class BestTeam(
    val slots: List<TeamSlot>,   // 6 slots, items assigned under Item Clause
    val score: TeamScore,
    val members: List<MemberPick>,
    val notOwnedCount: Int,
    val timedOut: Boolean,
    val evaluated: Int,          // teams scored, for the progress line
    /** The honest line when the anchor limits every team ("Best found with X: B (71.2) — its weakness to …"), else null. */
    val note: String? = null,
    /** How to play it, when the user chose a role for the anchor ([BestSixOptions.anchorRole]): its lead or back holds the anchor. */
    val plan: GamePlan? = null,
    /** Which of the three teams this is, and its worst matchup among the top foes; [worst] is null when it answers them all. */
    val kind: BestKind = BestKind.STRONGEST,
    val worst: FoeMatchup? = null,
    /** The other teams of the three ([BestKind]), at most two; any two share at most three members. */
    val alternatives: List<BestTeam> = emptyList(),
)

/**
 * [takenBySlot]: another slot holds this item (Item Clause); such items are never in `suggested`. [usage]: its share of sets when
 * it came from usage; null means the app's pick.
 */
data class ItemSuggestion(val itemId: String, val value: Double, val reasons: List<Reason>, val takenBySlot: Int? = null, val usage: Double? = null)

/** Up to `limit` free items, best first; [betterButTaken]: a higher-valued item another slot holds, or null. */
data class ItemAdvice(val suggested: List<ItemSuggestion>, val betterButTaken: ItemSuggestion?)

/** What a piece of a move's score is: same-type attack, ability boost, usage share, coverage, or a job (the status table). */
enum class ScoreKind { STAB, ABILITY, USAGE, COVERAGE, ROLE }

/** The points one piece added to a move's score, with a short label ("STAB", "Mega Launcher ×1.5", "On 62% of sets"). */
data class ScorePart(val kind: ScoreKind, val points: Double, val label: String)

/**
 * [replaceIndex]: the move slot (0..3) to overwrite, or null when there is a free slot or it is already on the slot. [gain]: what
 * a swap of a filled place gains ([BuildAdvisor.swapGain]); null for a fill. [parts]: the pieces of its score.
 */
data class MoveSuggestion(
    val moveId: String, val value: Double, val reasons: List<Reason>, val replaceIndex: Int? = null,
    val gain: Double? = null, val parts: List<ScorePart> = emptyList(),
)

/** The 3 best moves for move place [place] other than [current] and the moves in the other places, best gain first. */
data class PlaceOptions(val place: Int, val current: String?, val options: List<MoveSuggestion>)

data class SpeedTarget(val threatId: String, val threatSpeed: Int, val mySpeed: Int, val spNeeded: Int)

data class BuildAdvice(
    val moves: List<MoveSuggestion>,     // the best 4, in pick order
    val changes: List<MoveSuggestion>,   // of [moves], those not on the slot now, each with replaceIndex
    val ability: String?, val abilityReasons: List<Reason>,
    val nature: Nature, val natureReasons: List<Reason>,
    val sp: Stats, val spReasons: List<Reason>,
    val speedTarget: SpeedTarget?,
    val items: ItemAdvice,
    val sources: List<String> = emptyList(), // where the numbers behind the advice come from, e.g. "Threats: Smogon · Reg M-C · Nov 2026"
    val options: List<PlaceOptions> = emptyList(), // top 3 per move place 0..3
    val fullProposal: Boolean = false, // the set had at most 1 move: the whole proposal went in around the kept places
    val usage: SlotUsage? = null, // the usage the advice read (null on the fixed scorer): the footer names it even before the popular set loads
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

/** A threat that carries a move of the type, and what that move does to each member weak to it. [from]: where the threat comes from (a team name, or the source's short name). */
data class ThreatUse(val threat: TeamSlot, val metaTeamName: String, val moveId: String, val hits: List<ThreatHit>, val from: String = metaTeamName)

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
    /** Every duel behind the plan, for the matchup grid; null on [alternatives]. */
    val board: DuelBoard? = null,
    /** The bring set is built for Trick Room ([speedPlan] of its members): the matchup grid opens under Trick Room. */
    val trickRoom: Boolean = false,
    /** Their likely leads ([PairPlay.likelyLeads], the likeliest pair) as opponent indices; empty in Singles, with under three known or on [alternatives]. */
    val foeLead: List<Int> = emptyList(),
    /** What that pair does on turn 1: "Tailwind", "sun", "Fake Out"; empty when it only fights well. */
    val foeLeadJobs: List<String> = emptyList(),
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
    /** This brain with the blocks of team [teamId] as well ([BrainContext.blocks]); the same brain when that team has none of its own. */
    fun forTeam(teamId: String?): TeamBrain = this
    fun score(slots: List<TeamSlot>): TeamScore
    /** [score] that stops when [checkCancel] throws: for a screen whose team can change while it runs. */
    fun score(slots: List<TeamSlot>, checkCancel: () -> Unit): TeamScore = score(slots)
    /**
     * [score] without the battles behind Pair play and Plan B: many times faster, for ranking candidates. Compare estimates only with
     * estimates, and never show one: what the user sees comes from [score].
     */
    fun estimate(slots: List<TeamSlot>): TeamScore = score(slots)
    fun checklist(slots: List<TeamSlot>): List<CheckItem>
    fun fillGaps(slots: List<TeamSlot>, role: Role? = null, limit: Int = 5, checkCancel: () -> Unit = {}): GapFill
    fun bestSix(options: BestSixOptions = BestSixOptions(), checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): BestTeam
    fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int = 3): ItemAdvice
    /** [keep]: move places (0-3) the user locked; tips never change them. */
    fun buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int> = emptySet()): BuildAdvice
    /** "Rebuild from scratch": the whole proposal (fixed scorer, no usage) placed around [keep], with no gain filter and no cap. */
    fun rebuildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int> = emptySet()): BuildAdvice = buildFor(slots, slot, keep)
    /** What players run on [slot]'s Pokémon (its battle form's row first) next to its set; null with no usage. */
    fun popularFor(slots: List<TeamSlot>, slot: Int): PopularSet? = null
    fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit = {}): WeaknessDetail
    /** [opponents]: up to 6 slots; a slot with no moves gets the sample build when the species is in a meta team, else a proposed build. */
    fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit = {}): BringPlan
    fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit = {}): List<MetaMatchup>
    /** Strong Pokémon for any team (not usage): for "Strong picks you don't have". Not-owned only. */
    fun strongPicks(limit: Int = 10, checkCancel: () -> Unit = {}): List<Suggestion>
    /** [speciesId] (base or Mega form) as the centre of a team: what it brings, its limits and its needs; null when unknown. */
    fun anchorProfile(speciesId: String): AnchorProfile? = null
}
