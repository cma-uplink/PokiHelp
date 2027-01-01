package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.megaTeamForm

/** A partner from real pairing data: its set and where it comes from ("Often paired with Farigiraf (live teammates #2)"). */
class Paired(val slot: TeamSlot, val source: String, val points: Double)

/** Tournament teams are named "1st · <event>" ([app.pokihelp.core.data.meta.brainMetaTeams]); sample teams are not. */
private val TOURNAMENT_TEAM = Regex("^\\d+(st|nd|rd|th) · .+")

/**
 * Partners for slot [i] from what top players pair with the rest of the team (owner 2026-12-26), best first, [limit] at most: each
 * teammate's usage teammate list by rank (live ladder ranks, else Smogon; 10 points for #1 down to 1 for #10, ranks only, no made-up
 * shares) and the top tournament teams that hold it with one of them (6 points each). Each comes with that species' most used set
 * ([usualSlot]) under Item Clause and one Mega, and a source line. Species Clause holds; the slot's own species is never offered.
 */
fun pairedPartners(brain: DefaultTeamBrain, team: List<TeamSlot>, i: Int, limit: Int): List<Paired> {
    val data = brain.data
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }
    val nums = team.mapNotNullTo(HashSet()) { s -> s.speciesId?.let { data.speciesById[it]?.num } }
    val points = HashMap<String, Double>()
    val ranks = HashMap<String, MutableList<Pair<String, Int>>>()
    var live = false
    for (s in others) {
        val u = battleSpecies(data, s)?.let { brain.context.usageFor(it.id) } ?: brain.context.usageFor(s.speciesId!!) ?: continue
        live = live || u.live
        u.teammates.take(10).forEachIndexed { r, id ->
            points[id] = (points[id] ?: 0.0) + (10 - r)
            ranks.getOrPut(id) { ArrayList() } += battleName(data, s) to r + 1
        }
    }
    val tournament = brain.context.metaTeams.filter { TOURNAMENT_TEAM.matches(it.name) }
    val otherIds = others.mapNotNullTo(HashSet()) { it.speciesId }
    val together = HashMap<String, Int>()
    val with = HashMap<String, MutableSet<String>>()
    for (t in tournament) {
        val ids = t.slots.mapNotNull { it.speciesId }.toSet()
        val core = ids.intersect(otherIds)
        if (core.isEmpty()) continue
        for (c in ids - otherIds) {
            together[c] = (together[c] ?: 0) + 1
            with.getOrPut(c) { LinkedHashSet() } += core.map { displayName(data, it) }
        }
    }
    together.forEach { (id, n) -> points[id] = (points[id] ?: 0.0) + 6.0 * n }
    val roster = brain.roster.mapTo(HashSet()) { it.id }
    return points.entries.filter { (id, _) -> id in roster && id !in brain.bans.pokemon && data.speciesById[id]?.num !in nums }
        .sortedWith(compareBy({ -it.value }, { it.key })).take(limit).mapNotNull { (id, p) ->
            val slot = usualSlot(brain, id, team, i) ?: return@mapNotNull null
            val lines = listOfNotNull(
                ranks[id]?.sortedBy { it.second }?.take(2)?.let { r ->
                    "Often paired with ${inWords(r.map { it.first })} (${if (live) "live" else "Smogon"} teammates ${r.joinToString(", ") { "#${it.second}" }})"
                },
                together[id]?.let { n -> "In $n of ${tournament.size} top tournament teams with ${inWords(with.getValue(id).take(2))}" },
            )
            Paired(slot, lines.joinToString(" · "), p)
        }
}

/**
 * [speciesId]'s most used set for slot [i] of [team] (owner 2026-12-26: a swapped-in Pokémon brings its live top set): the top moves it
 * can learn, the top ability, the top spread, and the top item no teammate holds; its Mega Stone only when no teammate Mega Evolves.
 * A species with no usage row (or only a Mega row) uses its Mega's row; with none, the proposed build with the best free item.
 */
fun usualSlot(brain: DefaultTeamBrain, speciesId: String, team: List<TeamSlot>, i: Int): TeamSlot? {
    val data = brain.data
    val species = data.speciesById[speciesId] ?: return null
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }
    val held = others.mapNotNullTo(HashSet()) { it.item }
    val otherMega = others.any { battleSpecies(data, it)?.isMega == true }
    val megas = data.species.filter { it.isMega && megaTeamForm(data, it) == speciesId }
    val usage = brain.usageFor(speciesId)?.takeIf { it.moves.isNotEmpty() }
        ?: megas.firstNotNullOfOrNull { m -> brain.usageFor(m.id)?.takeIf { it.moves.isNotEmpty() } }
    if (usage == null) {
        val base = brain.proposed(species)
        val othersM = brain.membersOf(others)
        return GapFiller(brain).withBestItem(base, othersM, brain.builds.needs(othersM), held, otherMega)
    }
    val moves = usage.moves.map { it.first.id }.filter { it in species.learnset }.distinct().take(4)
    val ability = usage.abilities.map { it.first.id }.firstOrNull { it in abilityIds(species) } ?: brain.choice.startAbility(species)
    val (nature, sp) = usage.spreads.firstOrNull() ?: ((usage.natures.firstOrNull()?.first ?: Nature.SERIOUS) to brain.proposed(species).sp)
    val stones = brain.megaStones
    val ownStones = megas.mapNotNullTo(HashSet()) { it.megaItem }
    // A terrain seed does nothing unless the team sets that terrain. Alone (a foe read by itself) a set keeps what most of its users hold.
    val terrains = (others.flatMap { s -> listOf(FIELD_SETTER_ABILITIES[s.ability]) + s.moves.map { FIELD_SETTER_MOVES[it] } } +
        FIELD_SETTER_ABILITIES[ability] + moves.map { FIELD_SETTER_MOVES[it] }).toSet()
    fun idle(id: String) = others.isNotEmpty() && TERRAIN_SEEDS[id]?.let { it !in terrains } == true
    val item = usage.items.map { it.first.id }.firstOrNull { it !in held && !idle(it) && (it !in stones || it in ownStones && !otherMega) }
    val slot = brain.refilled(TeamSlot(speciesId, ability, item, nature, legalSp(data, sp), moves + List(4 - moves.size) { null }))
    // Read with the whole team: its rain, its terrain and its speed plan.
    val at = if (i in team.indices) i else team.size // a place after the last one: a sixth for a team of five
    return brain.sensible(team.take(at) + slot + team.drop(at + 1), at, readPlan = true)
}

/**
 * Swap candidates for slot [i]: partners from real pairing data first ([pairedPartners]), then the score search's own ([partners]),
 * one per species, none that clashes with the team's plan ([pickFit]). Each one's source goes in [sources]: its pairing line, and
 * "Not owned" when a collection is marked and it isn't in it.
 */
internal fun swapCandidates(brain: TeamBrain, team: List<TeamSlot>, i: Int, tick: () -> Unit, sources: MutableMap<TeamSlot, String>): List<TeamSlot> {
    val data = brain.context.data
    val owned = brain.context.owned.mapTo(HashSet()) { it.speciesId }
    // A collection that holds only the team itself tracks nothing: then every row would say "Not owned", so none does.
    val tracked = owned.size > TEAM_SIZE
    fun tag(s: TeamSlot, line: String?) {
        val not = if (tracked && s.speciesId !in owned) "Not owned" else null
        listOfNotNull(not, line).takeIf { it.isNotEmpty() }?.let { sources[s] = it.joinToString(" · ") }
    }
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull { memberFacts(data, it) }
    val plan = pickPlan(others)
    val paired = if (brain is DefaultTeamBrain) pairedPartners(brain, team, i, PAIRED_LIMIT).filter { p ->
        tick()
        memberFacts(data, p.slot)?.let { !pickFit(data, others, it, plan).clashes } ?: false
    } else emptyList()
    paired.forEach { tag(it.slot, it.source) }
    val search = partners(brain, team, i, tick)
    search.forEach { s -> if (s !in sources) tag(s, null) }
    return (paired.map { it.slot } + search).distinctBy { it.speciesId }
}

/** Partners from pairing data tried per slot. */
private const val PAIRED_LIMIT = 4

/** The team's plan (owner 2026-12-26 videos): suggestions strengthen it, never turn it into another. */
enum class Archetype(val label: String) { TRICK_ROOM("Trick Room"), HYPER_OFFENSE("Hyper offense"), BALANCE("Balance") }

/**
 * [slots]' plan: Trick Room when it sets Trick Room with 2 slow members ([speedPlan]); hyper offense with Tailwind or 3 fast members
 * (base Speed [TAILWIND_FAST] and up) and 4 attackers; else balance. Fewer than 4 members: balance.
 */
fun archetypeOf(data: app.pokihelp.core.data.GameData, slots: List<TeamSlot>): Archetype {
    val ms = slots.mapNotNull { s -> s.speciesId?.let { memberFacts(data, s) } }
    if (ms.size < 4) return Archetype.BALANCE
    val plan = speedPlan(ms)
    if (plan == SpeedPlan.TRICK_ROOM) return Archetype.TRICK_ROOM
    val attackers = ms.count { !it.support }
    val fast = ms.count { it.planSpeed >= TAILWIND_FAST }
    return if ((plan == SpeedPlan.TAILWIND || fast >= 3) && attackers >= 4) Archetype.HYPER_OFFENSE else Archetype.BALANCE
}

/**
 * [next] (a rebuilt set for [was]'s Pokémon) with its nature and Stat Points put back when they cross no benchmark ([benchmarks]):
 * a point that changes nothing in battle is noise (owner 2026-12-26), unless the old ones make no sense for the new moves ([setProblems]). A set with no Stat Points yet keeps the new ones.
 */
internal fun quiet(brain: TeamBrain, was: TeamSlot, next: TeamSlot, trickRoom: Boolean): TeamSlot {
    val b = brain as? DefaultTeamBrain ?: return next
    if (was.speciesId != next.speciesId || was.sp.total == 0 || (was.nature == next.nature && was.sp == next.sp)) return next
    val back = next.copy(nature = was.nature, sp = was.sp)
    return if (setProblems(b.data, back).isEmpty() && benchmarks(b, back, next, trickRoom).isEmpty()) back else next
}
