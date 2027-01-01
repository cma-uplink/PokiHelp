package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapSearch
import app.pokihelp.core.domain.brain.TypeMend
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.brain.usualSlot
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.LockGuard
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import kotlin.math.roundToInt

/*
 * How a shared weakness is fixed (owner 2027-01-01): which types stop it, and for a full team the swaps and set changes that do. Everything
 * is worked out on the phone from the type chart and the team's own grade.
 */

/** A type that takes an attack well: [times] is what it takes, [also] the team's other shared weaknesses it takes well too, [hurts] those it is weak to itself. */
internal data class TypeHelp(val type: String, val times: Double, val also: List<String>, val hurts: List<String>)

/** The types that resist [attack] or are immune to it, the one that helps this team most first; [open]: the team's shared weaknesses. */
internal fun typeHelp(attack: String, open: List<String>, chart: TypeChart): List<TypeHelp> = ALL_TYPES.mapNotNull { t ->
    val times = multiplier(chart, attack, listOf(t))
    if (times >= 1.0) return@mapNotNull null
    val others = open - attack
    TypeHelp(t, times, others.filter { multiplier(chart, it, listOf(t)) < 1.0 }, others.filter { multiplier(chart, it, listOf(t)) > 1.0 })
}.sortedWith(compareBy({ it.hurts.size - it.also.size }, { it.times }, { h -> ALL_TYPES.count { multiplier(chart, it, listOf(h.type)) > 1.0 } }))

/** "Also covers Water and Ground", "But weak to Water", or null when the other weaknesses don't come into it. */
internal fun helpNote(h: TypeHelp): String? = listOfNotNull(
    h.also.takeIf { it.isNotEmpty() }?.let { "also covers ${nameList(it)}" }, h.hurts.takeIf { it.isNotEmpty() }?.let { "but weak to ${nameList(it)}" },
).joinToString(", ").ifEmpty { null }?.replaceFirstChar { it.uppercase() }

/** Abilities in [roster] that stop [attack] whatever their holder's types, by name. */
internal fun stoppingAbilities(data: GameData, roster: List<Species>, attack: String): List<String> =
    roster.flatMap(::abilityIds).distinct().filter { it != "wonderguard" && (abilityTypeModifier(it, attack) ?: 1.0) < 1.0 }.mapNotNull { data.abilitiesById[it]?.name }.sorted()

/** Whether [s] can take [attack] well, by its types or by one of its abilities. */
internal fun stops(data: GameData, s: Species, attack: String): Boolean {
    val byType = multiplier(data.typeChart, attack, s.types)
    return byType < 1.0 || abilityIds(s).any { byType * (abilityTypeModifier(it, attack, byType) ?: 1.0) < 1.0 }
}

/** [id] for place [i] with its most used set. Whoever stands there is leaving, so nothing is built on it: no Grassy Seed for Rillaboom's own place. */
internal fun readyAgainst(brain: DefaultTeamBrain, id: String, slots: List<TeamSlot>, i: Int, attack: String): TeamSlot? =
    usualSlot(brain, id, slots.mapIndexed { at, s -> if (at == i) TeamSlot() else s }, i)?.let { stoppingSet(brain, it, attack) }

/** [s], with the ability that stops [attack] when its usual one doesn't and its types don't. */
internal fun stoppingSet(brain: DefaultTeamBrain, s: TeamSlot, attack: String): TeamSlot {
    val data = brain.data
    val species = s.speciesId?.let(data.speciesById::get) ?: return s
    val byType = multiplier(data.typeChart, attack, species.types)
    fun takes(ability: String?) = byType * (abilityTypeModifier(ability, attack, byType) ?: 1.0)
    if (takes(s.ability) < 1.0) return s
    return abilityIds(species).firstOrNull { takes(it) < 1.0 }?.let { s.copy(ability = it) } ?: s
}

/**
 * One change that solves a problem. For a weakness, [closes]: the team no longer shares it, and [weak]: how many are weak to the type after
 * it, of [wasWeak] before; any other problem has its own first line, [solved]. [also]: other shared weaknesses it closes; [opens]: new ones
 * it brings. [gains] and [costs] are the grade's own reasons, in words. [was], [now]: the score out of 100 before and after.
 */
internal data class Mend(
    val fix: GapFix, val closes: Boolean, val also: List<String>, val opens: List<String>, val gains: List<String>, val costs: List<String>, val weak: Int = 0, val wasWeak: Int = 0,
    val solved: String? = null, val was: Int? = null, val now: Int? = null,
    /** Types somebody can switch into again, and types nobody can any more; [bare]: what that costs ([bareCost]), below 0 when it helps. */
    val takes: List<String> = emptyList(), val bares: List<String> = emptyList(), val bare: Double = 0.0,
) {
    /** What the change is worth: the grade's gain less what it leaves nobody to take. */
    val worth: Double get() = fix.gain - bare * BARE_SHARE

    /** Worth a place on the team: it gains something, and never brings as many shared weaknesses as it closes. */
    val worthIt: Boolean get() = fix.gain >= MEND_WORTH && worth >= MEND_WORTH && (opens.isEmpty() || opens.size < also.size + if (closes && solved == null) 1 else 0)
}

/** [swaps] and [sets] (a move, an item or an ability) that are worth it, best first; [out]: who makes room first; [rejected]: the best swap when none is worth it. */
internal data class Mends(val swaps: List<Mend>, val sets: List<Mend>, val out: Int?, val rejected: Mend?)

internal const val MEND_BUDGET_MS = 9000L
private const val MEND_LINES = 2
internal const val MEND_SWAPS = 3

/** A swap that gains less than this is no reason to change a team. */
internal const val MEND_WORTH = 0.5

/** How much of [bareCost] counts beside the grade, which reads most of a weakness already. */
private const val BARE_SHARE = 0.5

/** The fixes for a full team's weakness to [type]. The main Pokémon, a locked one, the only Mega and the only speed setter stay. Heavy: not for the main thread. */
internal fun mends(brain: DefaultTeamBrain, slots: List<TeamSlot>, main: String?, type: String, checkCancel: () -> Unit): Mends {
    val found = fixSearch(brain, slots, main).weakness(type, MEND_BUDGET_MS, checkCancel)
    fun weakIn(part: DefensePart) = part.types.first { it.type == type }.counts.weak
    val wasWeak = weakIn(defenseOf(brain, slots))
    val order = compareBy<Mend>({ !it.closes }, { it.opens.size - it.also.size }, { -it.worth })
    val shared = defenseOf(brain, slots).open.any { it.type == type }
    return judged(brain, slots, found, order, checkCancel) { m, _, part -> m.copy(closes = shared && part.open.none { it.type == type }, also = m.also - type, takes = m.takes - type, weak = weakIn(part), wasWeak = wasWeak) }
}

internal fun fixSearch(brain: DefaultTeamBrain, slots: List<TeamSlot>, main: String?): GapSearch {
    val request = BuilderRequest(BuilderTask.FIX, slots, main = main?.takeIf { id -> slots.any { it.speciesId == id } })
    return GapSearch(brain, slots, request.main, LockGuard.of(brain.data, request))
}

private fun defenseOf(brain: DefaultTeamBrain, team: List<TeamSlot>): DefensePart = defensePart(AnalysisInput(brain.data, emptySet(), team, brain.doubles, null, Foes.Top(emptyList())))

/** [found] with what each change does to the grade and the shared weaknesses. [judge] adds what it does to the problem, read as its own tab reads it; null: it doesn't solve it. */
internal fun judged(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, found: TypeMend, order: Comparator<Mend>, checkCancel: () -> Unit,
    judge: (Mend, after: List<TeamSlot>, part: DefensePart) -> Mend?,
): Mends {
    val start = defenseOf(brain, slots)
    val before = start.open.map { it.type }
    val bare = start.bare.map { it.type }
    val now = brain.score(slots)
    fun mend(f: GapFix): Mend? {
        checkCancel()
        val after = applyChanges(slots, listOf(f.change))
        val part = defenseOf(brain, after)
        val open = part.open.map { it.type }
        val then = brain.score(after)
        // The weaknesses have lines of their own, so the grade's reasons about them would say it twice.
        val why = diffReasons(now, then, 12).filter { !it.key.startsWith("weak:") }
        val graded = now.grade != null && then.grade != null
        return judge(
            Mend(f, true, before.filter { it !in open }, open - before.toSet(), why.filter { it.points > 0 }.map { it.text }.take(MEND_LINES),
                why.filter { it.points < 0 }.map { it.text }.take(MEND_LINES), was = now.total.roundToInt().takeIf { graded }, now = then.total.roundToInt().takeIf { graded },
                takes = part.bare.map { it.type }.let { b -> bare.filter { it !in b && it !in before } }, bares = part.bare.map { it.type }.filter { it !in bare && it !in open },
                bare = part.bare.sumOf { bareCost(it.counts.weak) } - start.bare.sumOf { bareCost(it.counts.weak) }),
            after, part,
        )
    }
    val (good, bad) = found.swaps.mapNotNull(::mend).partition { it.worthIt }
    return Mends(good.sortedWith(order).distinctBy { look(brain, it) }.take(MEND_SWAPS), found.sets.mapNotNull(::mend).sortedWith(order), found.out, bad.maxByOrNull { it.fix.gain }.takeIf { good.isEmpty() })
}

/** Forms that battle alike (Maushold's two) are one swap. */
private fun look(brain: DefaultTeamBrain, m: Mend) = m.fix.swapIn?.speciesId?.let(brain.data.speciesById::get)?.let { it.num to it.types }

/** The message after a change: "Tinkaton is in for Rillaboom. Grade A, 81 to 83". */
internal fun mendMessage(m: Mend): String {
    val c = m.fix.change
    val what = if (m.fix.swapIn != null) "${c.to} is in for ${c.from}" else "${c.who} now has ${c.to}"
    val grade = m.fix.grade ?: return what
    return if (m.was == null || m.now == null) what else "$what. Grade $grade, " + if (m.was == m.now) "still ${m.now}" else "${m.was} to ${m.now}"
}

/** What the Defense tab can do about a weakness; null where the page has no data behind it. [free]: the first empty place. */
internal class WeaknessHost(
    val free: Int?, val roster: List<Species>, val data: GameData,
    /** Null while the grade's engine is not ready. */
    val find: ((type: String, checkCancel: () -> Unit) -> Mends)?,
    /** The list of Pokémon that stop [attack], all or those of one [type], for place [slot]. */
    val onPick: (slot: Int, attack: String, type: String?) -> Unit,
    /** Who never makes room by itself: the main Pokémon, the only speed setters and whoever is locked ([mustStay]). */
    val stay: Set<Int> = emptySet(),
    val onApply: (Mend) -> Unit,
) {
    /** The same, closing the opened type first. */
    fun closing(close: () -> Unit) = WeaknessHost(free, roster, data, find, { i, a, t -> close(); onPick(i, a, t) }, stay) { close(); onApply(it) }
}

/** The places of [slots] no change may empty, as the swaps see it. */
internal fun mustStay(data: GameData, slots: List<TeamSlot>, main: String?): Set<Int> =
    LockGuard.of(data, BuilderRequest(BuilderTask.FIX, slots, main = main?.takeIf { id -> slots.any { it.speciesId == id } })).frozen

/** A free place first; on a full team whoever leaves with the least harm, else the first that is weak and may leave, else anyone who may. */
internal fun roomFor(tile: DefenseTile, host: WeaknessHost, out: Int?): Int =
    host.free ?: out ?: tile.hits.firstOrNull { it.multiplier > 1.0 && it.slot !in host.stay }?.slot ?: (TEAM_SIZE - 1 downTo 0).firstOrNull { it !in host.stay } ?: (TEAM_SIZE - 1)
