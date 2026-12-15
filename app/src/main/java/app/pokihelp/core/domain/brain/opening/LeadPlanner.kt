package app.pokihelp.core.domain.brain.opening

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.combinations
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.WEATHER_SETTERS

/** A foe four: leads first, then the back two, and the team it comes from. */
class FoeFour(val members: List<Member>, val team: String)

/** One lead of mine against every foe lead: [score] is what it is worth when things go as they usually do and when they go badly. */
class LeadResult(val four: List<Member>, val lines: List<Line>, val score: Double) {
    val lead: List<Member> get() = four.take(2)
    val back: List<Member> get() = four.drop(2)
}

/** Leads that are ranked by a first look before the best are played out, and how many foes that look takes in. */
private const val PLAYED_LEADS = 3
private const val GLANCE_FOES = 3
/** Share of a lead's score that is its bad quarter: a plan that folds to one common lead is no plan. */
private const val BAD_SHARE = 0.35

/** [values]' average mixed with the average of their worst quarter. */
fun robust(values: List<Double>): Double {
    if (values.isEmpty()) return 0.0
    val bad = values.sorted().take((values.size + 3) / 4)
    return (1 - BAD_SHARE) * values.average() + BAD_SHARE * bad.average()
}

/**
 * What [m] is likely to be sent out first for. Tournament data has no leads, so a foe team's are chosen by role: what only works
 * or works best on turn 1 (Fake Out, speed control, redirection, weather and terrain, Intimidate) leads.
 */
private fun leadsFor(m: Member): Double {
    var v = m.effectiveBst / 400.0
    if (Role.FAKE_OUT in m.roles) v += 2.0
    if (Role.TAILWIND in m.roles || Role.TRICK_ROOM in m.roles) v += 2.0
    if (Role.REDIRECTION in m.roles) v += 1.5
    if (m.ability in WEATHER_SETTERS || m.ability in TERRAIN_SETTERS) v += 1.5
    if (Role.INTIMIDATE in m.roles) v += 1.0
    if (m.spreadMoves.isNotEmpty()) v += 0.5
    return v
}

/** The four a foe team sends: its two best openers and its two strongest others. */
fun foeFour(team: String, six: List<Member>): FoeFour {
    val lead = six.sortedWith(compareBy({ -leadsFor(it) }, { it.id })).take(2)
    val back = (six - lead.toSet()).sortedWith(compareBy({ -it.effectiveBst }, { it.id })).take(2)
    return FoeFour(lead + back, team)
}

/** Finds how a team opens best: which two lead, which two wait, and how it goes against each foe lead. */
class LeadPlanner(data: GameData, private val foes: List<FoeFour>) {
    private val search = OpeningSearch(data)

    /**
     * The leads of [six] that were played out, best first. [usable]: which fours count (a plan keeps its setter among them).
     * [worth]: how good a Pokémon is to have in the back.
     */
    fun plan(six: List<Member>, usable: (List<Member>) -> Boolean = { true }, worth: (Member) -> Double = { it.effectiveBst.toDouble() }, checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): List<LeadResult> {
        if (six.size < 2 || foes.isEmpty()) return emptyList()
        val fours = combinations(six, 2).mapNotNull { lead ->
            val rest = (six - lead.toSet()).sortedWith(compareBy({ -worth(it) }, { it.id }))
            val backs = combinations(rest, minOf(2, rest.size)).map { lead + it }
            backs.firstOrNull(usable)
        }.ifEmpty { listOf(six.take(FOUR)) }
        val first = foes.take(GLANCE_FOES)
        val ranked = fours.mapIndexed { i, four ->
            checkCancel()
            onProgress(0.4f * i / fours.size)
            four to first.sumOf { search.glance(four, it.members) }
        }.sortedWith(compareBy({ -it.second }, { f -> f.first.joinToString { it.id } })).take(PLAYED_LEADS).map { it.first }
        return ranked.mapIndexed { i, four -> result(four, checkCancel) { onProgress(0.4f + 0.6f * (i + it) / ranked.size) } }.sortedByDescending { it.score }
    }

    /** [four] (leads first) played against every foe lead. */
    fun result(four: List<Member>, checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): LeadResult {
        val lines = foes.mapIndexed { i, f -> onProgress(i.toFloat() / foes.size); search.play(four, f.members, checkCancel = checkCancel) }
        return LeadResult(four, lines, robust(lines.map { it.value }))
    }
}
