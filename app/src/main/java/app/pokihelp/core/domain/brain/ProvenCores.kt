package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam

/**
 * A core: 2 or 3 species that appear together in [count] of [of] top tournament teams of one style (coach item 5). [ids] are team
 * species ids; [megas] the ones that held their Mega Stone in most of those teams.
 */
data class Core(val ids: List<String>, val count: Int, val of: Int, val megas: Set<String> = emptySet(), val megaForms: Map<String, String> = emptyMap())

/** Cores shown per style at most. */
const val CORES_SHOWN = 6

/** A core must appear in at least this many teams: one team is a pick, two is a pattern. */
const val CORE_MIN = 2

/**
 * The cores of [style] among [teams] (real tournament teams only; no player is named), most teams first, trios before pairs at the same
 * count. Only real counts: a pair or trio counts each team of that style that holds all of it. A core must carry its style's engine: a
 * Trick Room setter in a Trick Room core, a Tailwind setter in a Tailwind core, one of the two in a core of both modes, the
 * weather setter in a weather core, the singer or the one that keeps foes in for Perish Song. A pair is left out when a trio holding it has the
 * same count (the trio says more).
 */
fun provenCores(data: GameData, teams: List<MetaTeam>, style: TeamStyle, limit: Int = CORES_SHOWN): List<Core> {
    val ofStyle = teams.filter { style in stylesOf(data, it.slots) }
    if (ofStyle.isEmpty()) return emptyList()
    val counts = HashMap<List<String>, Int>()
    val megaCounts = HashMap<String, Int>()
    val speciesCounts = HashMap<String, Int>()
    val formCounts = HashMap<String, HashMap<String, Int>>() // species id to its Mega forms' counts (Charizard: X or Y)
    for (t in ofStyle) {
        val filled = t.slots.filter { it.speciesId != null }
        val engines = filled.filter { engineOf(data, it, style) }.mapTo(HashSet()) { it.speciesId!! }
        val ids = filled.map { it.speciesId!! }.distinct().sorted()
        ids.forEach { speciesCounts.merge(it, 1, Int::plus) }
        for (s in filled) {
            val mega = data.species.firstOrNull { it.isMega && it.megaItem == s.item && it.baseSpecies == s.speciesId } ?: continue
            megaCounts.merge(s.speciesId!!, 1, Int::plus)
            formCounts.getOrPut(s.speciesId) { HashMap() }.merge(mega.id, 1, Int::plus)
        }
        for (k in 2..3) for (c in combinations(ids, k)) {
            if (style in ENGINE_STYLES && c.none { it in engines }) continue
            counts.merge(c, 1, Int::plus)
        }
    }
    val kept = counts.filter { it.value >= CORE_MIN }
    val shown = kept.entries.filter { (c, n) -> c.size == 3 || kept.none { (t, m) -> t.size == 3 && t.containsAll(c) && m == n } }
        .sortedWith(compareBy({ -it.value }, { -it.key.size }, { it.key.joinToString() }))
        .take(limit)
    val megas = megaCounts.filter { (id, n) -> n * 2 > (speciesCounts[id] ?: 0) }.keys
    val forms = megas.associateWith { id -> formCounts.getValue(id).maxBy { it.value }.key }
    return shown.map { (c, n) -> Core(c, n, ofStyle.size, c.filterTo(HashSet()) { it in megas }, c.filter { it in megas }.associateWith { forms.getValue(it) }) }
}

/** Styles whose cores must hold their engine: the setter of the mode or weather. */
private val ENGINE_STYLES = setOf(TeamStyle.TRICK_ROOM, TeamStyle.TAILWIND, TeamStyle.SUN, TeamStyle.RAIN, TeamStyle.SAND, TeamStyle.SNOW, TeamStyle.BOTH, TeamStyle.PERISH_SONG)

/** True when [slot] runs [style]'s engine: Trick Room, or the sun or rain by ability or move. */
private fun engineOf(data: GameData, slot: TeamSlot, style: TeamStyle): Boolean {
    val m = memberFacts(data, slot) ?: return false
    return when (style) {
        TeamStyle.TRICK_ROOM -> Role.TRICK_ROOM in m.roles
        TeamStyle.SUN -> FieldKind.SUN in m.sets
        TeamStyle.RAIN -> FieldKind.RAIN in m.sets
        TeamStyle.TAILWIND -> Role.TAILWIND in m.roles
        TeamStyle.SAND -> FieldKind.SAND in m.sets
        TeamStyle.SNOW -> FieldKind.SNOW in m.sets
        TeamStyle.BOTH -> Role.TRICK_ROOM in m.roles || Role.TAILWIND in m.roles
        TeamStyle.PERISH_SONG -> Role.PERISH_SONG in m.roles || Role.TRAP in m.roles
        TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE -> true
    }
}

/**
 * [core] as the first slots of a new team, each with its most used set ([usualSlot]: live top moves, item under Item Clause, one Mega);
 * a member that held its Mega Stone in most of the core's teams keeps it when usage gives none. The other slots stay empty for Autofill
 * or Fit team.
 */
fun coreTeam(b: DefaultTeamBrain, core: Core, size: Int = 6): List<TeamSlot> {
    val team = MutableList(size) { TeamSlot() }
    core.ids.forEachIndexed { i, id -> team[i] = usualSlot(b, id, team, i) ?: TeamSlot(speciesId = id) }
    return team
}
