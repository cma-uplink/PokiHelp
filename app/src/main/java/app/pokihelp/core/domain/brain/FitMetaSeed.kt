package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.MetaSetup
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.applyPlan
import app.pokihelp.core.domain.pro.prep.autoRole
import app.pokihelp.core.domain.pro.prep.keptMoves
import app.pokihelp.core.domain.pro.prep.metaSetupFor
import app.pokihelp.core.domain.pro.prep.optimizeVsMeta
import app.pokihelp.feature.teams.battleSpecies

/**
 * The brain's own top N as the optimizer's foes: the same sets the team score duels (live first, Smogon fallback, as the brain read
 * them). Used when the caller has no list of its own (the Calc has its own).
 */
internal fun brainMetaThreats(b: DefaultTeamBrain, top: Int = b.context.topN): List<ThreatSet> =
    b.allThreats.take(top).mapIndexed { i, s ->
        val label = battleSpecies(b.data, s)?.let(::displayName) ?: s.speciesId.orEmpty()
        ThreatSet(UsageMon(s.speciesId.orEmpty(), i + 1, 0.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList()), s, label)
    }

/** One Optimize vs meta run, as far as its answer goes: the member's setup, the foes' sets and the roles asked for. */
private data class SeedKey(val setup: MetaSetup, val foes: List<TeamSlot>, val roles: List<SpreadRole>)

/** Optimize vs meta answers already worked out (polish47 P1: warm once per member, then Fit reads it for free). LRU, a few teams' worth. */
private val seedCache = object : LinkedHashMap<SeedKey, List<TeamSlot>>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SeedKey, List<TeamSlot>>) = size > SEED_CACHE
}
private const val SEED_CACHE = 48

/**
 * One judge for "best" (owner 2026-12-27, polish47 P1): the sets Calc and team Optimize vs meta make for slot [index] of [team] at the
 * brain's Top N, as whole slots: the Balanced set and Auto's role set, moves picked ("Keep my moves" off) around the slot's job moves
 * and kept move places, Item Clause against the teammates, the Mega Stone kept. Fit team starts from these too and never ends on a set
 * that scores the team lower than one of them. [threats]: the Calc's foes (null reads the brain's own). Cached by the optimizer's
 * whole input, so a second call (or a member whose setup did not change) costs nothing. CPU work: call it off the main thread.
 */
fun fitMetaSeeds(brain: TeamBrain, team: List<TeamSlot>, index: Int, threats: List<ThreatSet>? = null, checkCancel: () -> Unit = {}): List<TeamSlot> {
    val b = brain as? DefaultTeamBrain ?: return emptyList()
    val slot = team.getOrNull(index)?.takeIf { it.speciesId != null } ?: return emptyList()
    val foes = threats ?: brainMetaThreats(b)
    if (foes.isEmpty() || slot.moves.none { it != null }) return emptyList()
    val members = team.map { s -> s.speciesId?.let { memberFacts(b.data, s) } }
    val m = members[index] ?: return emptyList()
    val plan = speedPlan(members.filterNotNull())
    val roles = listOf(SpreadRole.BALANCED, autoRole(m, plan).role).distinct()
    val ids = slot.moves.filterNotNull()
    val keep = keptMoves(b.data, ids, b.doubles) + slot.keep.mapNotNull { slot.moves.getOrNull(it) }
    val setup = metaSetupFor(b.data, team, index, plan, b.doubles, chooseMoves = true, usage = b.builds.usageOf(slot), bans = b.bans)?.copy(keep = keep, choiceItems = b.choice.of(slot.speciesId!!), usualItems = b.usualItems(slot)) ?: return emptyList()
    val key = SeedKey(setup, foes.map { it.slot }, roles)
    // The cached sets may have been made for another team's copy of this Pokémon: what is the player's own (locks, shiny) is this slot's.
    fun own(sets: List<TeamSlot>) = sets.map { it.copy(shiny = slot.shiny, keep = slot.keep, locks = slot.locks) }
    synchronized(seedCache) { seedCache[key] }?.let { return own(it) }
    val r = optimizeVsMeta(b.data, setup, foes, roles, checkCancel) ?: return emptyList()
    val out = roles.mapNotNull { r.plans[it] }.map { applyPlan(slot, it) }.distinct()
    synchronized(seedCache) { seedCache[key] = out }
    return out
}

/** [fitMetaSeeds] for every member of [team], so Fit team and Fit whole team read them at once (owner: Fit stays inside its budget). */
fun warmFitMetaSeeds(brain: TeamBrain, team: List<TeamSlot>, threats: List<ThreatSet>? = null, checkCancel: () -> Unit = {}) {
    if (team.count { it.speciesId != null } < 2) return
    team.indices.forEach { i -> checkCancel(); fitMetaSeeds(brain, team, i, threats, checkCancel) }
}
