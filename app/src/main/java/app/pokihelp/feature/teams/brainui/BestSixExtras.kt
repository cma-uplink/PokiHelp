package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FIELD_USER_ABILITIES
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamJob
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import java.util.Locale

/** At most this many Pokémon a player can insist on: the search needs room for one more. */
const val MAX_MUST = 5

/** What the player insists on for Best 6, kept for next time. */
data class BestSixRules(val must: List<String> = emptyList(), val never: Set<String> = emptySet(), val jobs: Set<TeamJob> = emptySet()) {
    val empty: Boolean get() = must.isEmpty() && never.isEmpty() && jobs.isEmpty()

    /** Adding to one list takes it out of the other; a sixth must-have is refused. */
    fun withMust(id: String): BestSixRules = if (id in must || must.size >= MAX_MUST) this else copy(must = must + id, never = never - id)
    fun withNever(id: String): BestSixRules = copy(never = never + id, must = must - id)
    fun without(id: String): BestSixRules = copy(must = must - id, never = never - id)
    fun toggled(job: TeamJob): BestSixRules = copy(jobs = if (job in jobs) jobs - job else jobs + job)

    /** "must=a,b;never=c;jobs=FAKE_OUT,PIVOT". */
    fun saved(): String = "must=${must.joinToString(",")};never=${never.sorted().joinToString(",")};jobs=${jobs.map { it.name }.sorted().joinToString(",")}"

    companion object {
        fun of(saved: String?): BestSixRules {
            val parts = saved.orEmpty().split(';').associate { it.substringBefore('=') to it.substringAfter('=', "").split(',').filter(String::isNotBlank) }
            return BestSixRules(
                parts["must"].orEmpty().distinct().take(MAX_MUST), parts["never"].orEmpty().toSet(),
                parts["jobs"].orEmpty().mapNotNull { n -> TeamJob.entries.firstOrNull { it.name == n } }.toSet(),
            ).let { r -> r.copy(never = r.never - r.must.toSet()) }
        }
    }
}

/**
 * The rules this result could not keep, each with the smallest change that would. [nameOf] gives a species' name; [ownedOnly] is
 * the "Only my Pokémon" switch, which is often the change.
 */
fun ruleProblems(rules: BestSixRules, team: BestTeam, ownedOnly: Boolean, nameOf: (String) -> String): List<String> {
    val ids = team.slots.mapNotNull { it.speciesId }.toSet()
    val out = mutableListOf<String>()
    rules.must.filter { it !in ids && team.slots.none { s -> s.speciesId?.let(nameOf) == nameOf(it) } }.forEach {
        out += "${nameOf(it)} could not be kept: it clashes with another must-have (one Mega a team, one of each Pokémon). Take one of them off Must have."
    }
    team.plan?.unmet?.forEach { job ->
        out += "Nobody can do ${job.label.lowercase(Locale.ROOT)} here. " +
            if (ownedOnly) "Turn off Only my Pokémon, or take it off Required jobs." else "Take it off Required jobs, or take a Pokémon that does it off Never use."
    }
    val plan = team.plan
    if (plan != null && plan.plan.needsSetter && plan.setterName == null) {
        out += "No ${plan.plan.label} setter is left. Take one off Never use" + if (ownedOnly) ", or turn off Only my Pokémon." else "."
    }
    return out
}

/** Two Pokémon that help each other by a rule; [missing] is the species id still to get, for a "one away" pair. */
data class StrongPair(val a: String, val b: String, val text: String, val missing: String? = null)

private val SPEED_ABILITIES = setOf("chlorophyll", "swiftswim", "sandrush", "slushrush")
/** Moves that hit the user's partner too, worth having only beside one that takes nothing from them. */
private val ALLY_HITTERS = listOf("earthquake", "surf", "discharge", "lavaplume", "bulldoze", "sludgewave")

/**
 * Pairs that help each other by rule, never by popularity: a weather setter with a Speed ability that doubles in it, redirection
 * beside a Trick Room or Tailwind setter, and a move that hits its own partner beside one that is immune to it. [roster]: the legal
 * Pokémon; [owned] the player's. Pairs of two owned come first; then up to [oneAway] pairs where one half is missing.
 */
fun strongPairs(data: GameData, roster: List<Species>, owned: Set<String>, limit: Int = 8, oneAway: Int = 3): List<StrongPair> {
    val mine = roster.filter { it.id in owned }
    fun learns(s: Species, move: String) = move in s.learnset
    fun pairsOf(a: Species, b: Species): StrongPair? {
        // An ability counts only when it is one the Pokémon can have; the pair line names it.
        FIELD_SETTER_ABILITIES.forEach { (setter, kind) ->
            if (!kind.weather || setter !in abilityIds(a)) return@forEach
            val user = abilityIds(b).firstOrNull { it in SPEED_ABILITIES && FIELD_USER_ABILITIES[it]?.first == kind } ?: return@forEach
            return StrongPair(a.id, b.id, "${a.name} and ${b.name}: ${abilityName(data, setter)} brings ${weatherWord(kind)}, and ${abilityName(data, user)} doubles ${b.name}'s Speed in it.")
        }
        val setterMove = listOf("trickroom", "tailwind").firstOrNull { learns(a, it) }
        val redirect = REDIRECT_MOVES.firstOrNull { learns(b, it) }
        if (setterMove != null && redirect != null && a.num != b.num) {
            return StrongPair(a.id, b.id, "${a.name} and ${b.name}: ${moveName(data, redirect)} draws attacks away while ${a.name} sets up ${moveName(data, setterMove)}.")
        }
        ALLY_HITTERS.firstOrNull { id ->
            val m = data.movesById[id] ?: return@firstOrNull false
            learns(a, id) && m.type in a.types && immune(data, b, m.type)
        }?.let { id -> return StrongPair(a.id, b.id, "${a.name} and ${b.name}: ${moveName(data, id)} hits both foes and does nothing to ${b.name}.") }
        return null
    }
    fun all(left: List<Species>, right: List<Species>) = left.flatMap { x -> right.mapNotNull { y -> if (x.num == y.num) null else pairsOf(x, y) } }
    val both = all(mine, mine).distinctBy { setOf(it.a, it.b) }.take(limit)
    val others = roster.filter { it.id !in owned }
    // One away: an owned half and the other half that would complete the most pairs with the box; ties by Dex number.
    val half = (all(mine, others) + all(others, mine).map { it }).map { p -> p.copy(missing = if (p.a in owned) p.b else p.a) }
    val best = half.groupBy { it.missing!! }.entries.sortedWith(compareBy({ -it.value.size }, { data.speciesById[it.key]?.num ?: 0 }))
        .take(oneAway).map { it.value.first() }
    return both + best
}

private fun immune(data: GameData, s: Species, type: String): Boolean =
    multiplier(data.typeChart, type, s.types) == 0.0 || abilityIds(s).singleOrNull()?.let { abilityTypeModifier(it, type) } == 0.0

private fun weatherWord(k: FieldKind) = k.name.lowercase(Locale.ROOT)
private fun abilityName(data: GameData, id: String) = data.abilitiesById[id]?.name ?: id
private fun moveName(data: GameData, id: String) = data.movesById[id]?.name ?: id

/** A Pokémon not owned that would lift this team: [gain] in team score points, [inPlaceOf] the member it replaces, [why] its top reason. */
data class NextPick(val speciesId: String, val inPlaceOf: String, val gain: Double, val why: String?)

/**
 * The not-owned Pokémon that lift [team] most, each in place of the member whose loss costs least: the brain's own gap filler,
 * one slot freed at a time. At most [limit], each species once, only real gains.
 */
fun nextPicks(brain: TeamBrain, team: BestTeam, limit: Int = 3, checkCancel: () -> Unit = {}): List<NextPick> {
    val slots = (team.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val full = brain.score(slots).total
    val picks = slots.indices.filter { slots[it].speciesId != null }.flatMap { i ->
        checkCancel()
        val freed = slots.toMutableList().also { it[i] = TeamSlot() }
        val loss = full - brain.score(freed).total
        brain.fillGaps(freed, limit = 3, checkCancel = checkCancel).notOwned.map { s ->
            NextPick(s.candidate.speciesId, slots[i].speciesId!!, s.gain - loss, s.reasons.firstOrNull()?.text)
        }
    }
    return picks.filter { it.gain > 0.05 }.sortedByDescending { it.gain }.distinctBy { it.speciesId }.take(limit)
}

/** "Team score up 4.2 points: Covers Ground." */
fun nextPickLine(p: NextPick, nameOf: (String) -> String): String =
    "In place of ${nameOf(p.inPlaceOf)}, team score up ${String.format(Locale.ROOT, "%.1f", p.gain)} points" + p.why?.let { ": $it" }.orEmpty()

/** A plan's must-have job is its setter: asking for it again changes nothing. */
fun ruleJobs(plan: TeamPlan): List<TeamJob> = TeamJob.entries.filter { it != TeamJob.SETTER && it != TeamJob.GAINER || plan.needsSetter }

/** One of the result's teams in short: its Pokémon, grade, the blueprint jobs nobody does, and the types three or more fear. */
data class TeamGlance(val species: List<Species>, val grade: String, val missing: List<String>, val weak: List<String>)

fun glance(data: GameData, team: BestTeam): TeamGlance = TeamGlance(
    team.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get) },
    team.score.grade?.label ?: "–",
    team.plan?.checklist.orEmpty().filter { it.who.isEmpty() }.map { it.job.label },
    app.pokihelp.feature.teams.teamDefense(data.typeChart, app.pokihelp.feature.teams.teamDefenders(data, team.slots)).filter { it.weakSpot }.map { it.type },
)

/** Three teams side by side when each column keeps about 110dp of text, else one under the other. */
fun glanceColumns(widthDp: Float, fontScale: Float): Int = if (widthDp / fontScale >= 330f) 3 else 1
