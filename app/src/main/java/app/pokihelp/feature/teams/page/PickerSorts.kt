package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.matchSpecies
import app.pokihelp.feature.teams.brainui.gainText
import java.util.Locale

/** The picker's orders (team page spec 5). The last three are facts about what others play, never advice. */
enum class PickSort(val label: String, val detail: String) {
    FITS("Fits my team", "What your team still needs"),
    USED("Most used", "Share of ladder teams"),
    WITH_THESE("Most used with these", "Tournament teams that share Pokémon with yours"),
    WIN_RATE("Win rate", "Tournament teams that hold it"),
}

/** What one row shows in an order: the [value] column and a [note] under the types. */
data class PickNumber(val value: String, val note: Reason? = null)

/** The Pokémon a slot may take: none that shares a dex number with one on the team, this slot's own included (Species Clause). */
fun pickable(roster: List<Species>, slots: List<TeamSlot>): List<Species> {
    val onTeam = slots.mapNotNullTo(HashSet()) { it.speciesId }
    val nums = roster.filter { it.id in onTeam }.mapTo(HashSet()) { it.num }
    return roster.filter { it.num !in nums }
}

/**
 * [pool] in the order of [numbers] (its keys, best first), then the ones it has nothing on, in their own order. [parsed] and
 * [mine] narrow it; a name that only matches as a typo comes last.
 */
fun pickRows(pool: List<Species>, numbers: Map<String, PickNumber>, parsed: ParsedQuery, types: Set<String>, mine: Set<String>?): List<Species> {
    val rank = numbers.keys.withIndex().associate { (i, id) -> id to i }
    val narrowed = pool.filter { it.types.containsAll(types) && (mine == null || it.id in mine) }.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    return matchSpecies(narrowed, parsed).sortedBy { (_, r) -> if (isDirect(r)) 0 else r }.map { it.first }
}

/**
 * Every Pokémon that can fill slot [index], the one the team needs most first, with the points its grade gains and the top
 * reason for it. [limit] works out only that many of My Pokémon and of the others, the likely best ones: about a tenth of the
 * time. CPU work: call it off the main thread.
 */
fun fitNumbers(brain: TeamBrain, slots: List<TeamSlot>, index: Int, limit: Int = Int.MAX_VALUE, checkCancel: () -> Unit): Map<String, PickNumber> {
    val open = slots.mapIndexed { i, s -> if (i == index) TeamSlot() else s } // a swap is judged by what the other five need
    val fill = brain.fillGaps(open, limit = limit, checkCancel = checkCancel)
    val before = brain.score(open)
    // A suggestion carries its three biggest reasons, and all three may be costs: the row wants what it brings.
    fun reasonFor(s: Suggestion) = s.reasons.firstOrNull { it.points > 0 }
        ?: diffReasons(before, brain.score(open.mapIndexed { i, o -> if (i == index) s.candidate.slot else o }), Int.MAX_VALUE).firstOrNull { it.points > 0 }
    return (fill.owned + fill.notOwned).sortedWith(compareBy({ -it.gain }, { it.candidate.speciesId })).associate { s ->
        s.candidate.speciesId to PickNumber(gainText(s.gain), (reasonFor(s) ?: s.reasons.firstOrNull())?.let { needMet(it, s.candidate.slot, brain.context.data) })
    }
}

private const val FIXED = " → fixed"

/** The grade's "No Fake Out → fixed" as what the Pokémon does for the team: "Brings Fake Out". Other reasons stay as they are. */
internal fun needMet(r: Reason, slot: TeamSlot, data: GameData): Reason {
    val fixed = r.text.endsWith(FIXED)
    if (!fixed && !(r.points > 0 && r.key.startsWith("speed:"))) return r // a better speed control move reads "light → light"
    val subject = r.key.split(':').getOrElse(1) { "" }
    fun move(ids: Collection<String>) = ids.firstOrNull { it in slot.moves }?.let { data.movesById[it]?.name }
    val text = when (r.key.substringBefore(':')) {
        "speed" -> (move(SPEED_CONTROL.keys) ?: slot.item?.takeIf { it == "choicescarf" }?.let { data.itemsById[it]?.name })?.let { "Brings speed control: $it" }
        "fakeout" -> "Brings Fake Out"
        "intimidate" -> "Brings Intimidate"
        "redirect" -> move(REDIRECT_MOVES)?.let { "Brings redirection: $it" }
        "spread" -> "Brings a spread move"
        "threat" -> data.speciesById[subject]?.let { "Answers ${it.name}" }
        "weak" -> "Covers your $subject weakness"
        "gap" -> subject.takeIf { it in ALL_TYPES }?.let { "Hits $it super effectively" }
        else -> null
    }
    return r.copy(text = text ?: if (fixed) "Solves: ${r.text.removeSuffix(FIXED)}" else r.text)
}

/** Ladder usage per team Pokémon, most used first. A Mega is counted with the Pokémon that holds its stone: no team has both. */
fun usedNumbers(format: UsageFormat?): Map<String, PickNumber> =
    format?.pokemon.orEmpty().groupBy { it.base ?: it.id }.mapValues { (_, forms) -> forms.sumOf { it.usage } }
        .entries.sortedWith(compareBy({ -it.value }, { it.key })).associate { (id, share) -> id to PickNumber(percent(share)) }

internal fun percent(share: Double): String = String.format(Locale.ROOT, "%.1f%%", share * 100)
