package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AFTER_YOU
import app.pokihelp.core.domain.brain.BEAT_UP
import app.pokihelp.core.domain.brain.DECORATE
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.FOE_DROPS
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.brain.HandUp
import app.pokihelp.core.domain.brain.IRON_BALL
import app.pokihelp.core.domain.brain.MENTAL_HERB
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.teamSetsOwnWeather
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SKILL_SWAP
import app.pokihelp.core.domain.brain.SPEED_SWAP
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.TeamSearch
import app.pokihelp.core.domain.brain.WEAKNESS_POLICY
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.activeDrawback
import app.pokihelp.core.domain.brain.cellsIn
import app.pokihelp.core.domain.brain.commanderBreak
import app.pokihelp.core.domain.brain.handUp
import app.pokihelp.core.domain.brain.handUpText
import app.pokihelp.core.domain.brain.keyMove
import app.pokihelp.core.domain.brain.raisable
import app.pokihelp.core.domain.brain.stapleMove
import app.pokihelp.core.domain.brain.tauntShield
import app.pokihelp.feature.teams.abilityIds
import kotlin.math.roundToInt

/*
 * The Surprise team (plan-first grading, 0.66.0): beside the safe teams, the best team with a plan few expect. Both halves of a combo go in
 * together (one that hands a raise over and one that sweeps with it), and so do slow hard hitters and Iron Ball sets, whatever their usage.
 */

/** What to do with a Surprise team: its [turns] in order, what it [costs] and what [stops] it. */
data class SurprisePlan(val turns: List<String>, val costs: List<String>, val stops: List<String>)

/** Teams ranked before the best few are scored in full; the clock is only a safety stop for a slow phone. */
private const val SURPRISE_FULL = 6
internal const val SURPRISE_MS = 20_000L
private const val TAKERS = 14
private const val SLOW_PICKS = 24
/** Above this place in use a Pokémon is no surprise under Trick Room. */
private const val COMMON_RANK = 40
private const val HARD_HITTER = 100
/** Foes of the Top N a raise has to add before it counts as a plan, as a share. */
private const val MIN_GAIN = 0.15

/** Moves worth teaching a teammate to set a partner off: light hits, and drops a Contrary, Defiant or Competitive partner turns round. */
private val TRIGGERS: List<String> = listOf(BEAT_UP, "bulldoze", "lowsweep", "surf", "discharge", "frostbreath", "feint", "earthquake", SPEED_SWAP, SKILL_SWAP, DECORATE) + FOE_DROPS.keys.filter { it != "memento" }.sorted()

/** [team] with the plan's halves locked, so tuning the sets keeps them. */
internal class Surprise(val team: List<TeamSlot>)

/**
 * The best unusual team near one of [bases]. [stays]: species the player chose, never swapped out. [only]: the species that may come in.
 * Null when none has a plan worth the name.
 */
internal fun surpriseTeam(b: DefaultTeamBrain, search: TeamSearch, bases: List<List<TeamSlot>>, stays: Set<String>, only: Set<String>?, exclude: Set<String>, clockMs: Long = SURPRISE_MS, cancel: () -> Unit): Surprise? {
    if (!b.doubles) return null
    val end = System.nanoTime() + clockMs * 1_000_000
    class Found(val base: List<TeamSlot>, val team: List<TeamSlot>, val rank: Double)
    val ranked = ArrayList<Found>()
    val seen = HashSet<List<TeamSlot>>()
    fun offer(base: List<TeamSlot>, t: List<TeamSlot>) {
        cancel()
        val items = t.mapNotNull { it.item }
        if (items.size != items.distinct().size || !seen.add(t.map { it.copy(keep = emptySet(), locks = SlotLocks.NONE) })) return
        ranked += Found(base, t, b.scorer.rank(b.membersOf(t)))
    }
    for (base in bases) {
        if (base.count { it.speciesId != null } < TEAM_SIZE || System.nanoTime() > end) continue
        Around(b, search, base, stays, only, exclude, { cancel(); System.nanoTime() > end }).offer { offer(base, it) }
    }
    // One newcomer alone is no other team: the best of them come together.
    val one = ranked.filter { f -> f.team.indices.count { f.team[it].speciesId != f.base[it].speciesId } == 1 }.sortedByDescending { it.rank }.take(SURPRISE_PAIRS)
    for (x in one) for (y in one) {
        if (x === y || x.base !== y.base) continue
        val theirs = y.team.indices.filter { y.team[it] != y.base[it] }
        if (theirs.any { x.team[it] != x.base[it] }) continue
        val both = x.team.toMutableList().also { t -> theirs.forEach { t[it] = y.team[it] } }
        if (both.mapNotNull { b.data.speciesById[it.speciesId]?.num }.distinct().size == both.size) offer(x.base, both)
    }
    /** Archaludon without rain, Staraptor without its stone or Dondozo without Tatsugiri is no plan, however odd. */
    fun whole(t: List<TeamSlot>): Boolean = b.membersOf(t).let { ms -> ms.all { m -> m.slot.speciesId in stays || (m.ownWeather == null || teamSetsOwnWeather(m, ms)) && (m.isMega || b.usualMega(m.id) == null) && commanderBreak(null, m, ms) == null && activeDrawback(m, ms, true) == null } }
    return ranked.filter { freshTeam(it.team, bases) && whole(it.team) }.sortedByDescending { it.rank }.asSequence().map { it.team }
        .filter { cancel(); surprisePlan(b, it, bases) != null }.take(SURPRISE_FULL).toList().maxByOrNull { b.score(it, cancel).total }?.let(::Surprise)
}

/** A Surprise team has at least this many Pokémon that none of the teams beside it has ([freshTeam]; owner 2027-01-02: the same six is no surprise). */
internal const val SURPRISE_NEW = 2
private const val SURPRISE_PAIRS = 12

internal fun freshTeam(t: List<TeamSlot>, others: List<List<TeamSlot>>): Boolean = others.all { o -> t.count { s -> o.none { it.speciesId == s.speciesId } } >= SURPRISE_NEW }

private class Around(
    val b: DefaultTeamBrain, val search: TeamSearch, val base: List<TeamSlot>, val stays: Set<String>, val only: Set<String>?, val exclude: Set<String>, val stop: () -> Boolean,
) {
    private val data = b.data
    private val members = base.map { b.member(it) }
    private val setters = speedSetters(base)
    /** Places a newcomer may take: not the player's own, not the Mega, not the only speed setter. */
    private val open = base.indices.filter { base[it].speciesId !in stays && members[it]?.isMega != true && it !in setters }
    private val room = members.any { it != null && Role.TRICK_ROOM in it.roles }
    private val nums = base.mapTo(HashSet()) { data.speciesById[it.speciesId]?.num }
    private val hasMega = members.any { it?.isMega == true }

    private fun allowed(s: Species) = s.num !in nums && s.id !in exclude && s.id !in b.bans.pokemon && (only == null || s.id in only)
    private val there = members.filterNotNull()
    /** A newcomer that lacks its weather, its Mega Stone or its partner here would only take a better one's place among the few tried. */
    private fun fits(m: Member) = (m.ownWeather == null || teamSetsOwnWeather(m, there + m)) && (m.isMega || b.usualMega(m.id) == null) && commanderBreak(null, m, there + m) == null
    private fun free(item: String, i: Int) = item !in b.bans.items && base.withIndex().none { it.index != i && it.value.item == item }
    private fun put(vararg at: Pair<Int, TeamSlot>): List<TeamSlot> = base.toMutableList().also { t -> at.forEach { (i, s) -> t[i] = s } }

    fun offer(out: (List<TeamSlot>) -> Unit) {
        combos(out)
        if (room) slowOnes(out)
    }

    // --- Combos

    private inner class Taker(val place: Int?, val slot: TeamSlot, val m: Member)

    private fun takers(): List<Taker> {
        val here = base.indices.flatMap { i ->
            val m = members[i] ?: return@flatMap emptyList()
            val s = base[i]
            val policy = s.copy(item = WEAKNESS_POLICY).takeIf { !m.isMega && sweeps(m) && !m.frail && !s.locks.item && s.item != WEAKNESS_POLICY && free(WEAKNESS_POLICY, i) }
            listOfNotNull(Taker(i, s, m).takeIf { m.raisable || sweeps(m) }, policy?.let { p -> b.member(p)?.let { Taker(i, p, it) } })
        }
        val news = b.roster.filter(::allowed).mapNotNull { s ->
            if (stop()) return@mapNotNull null
            val slot = search.setsFor(s.id, base).firstOrNull { it.item !in b.megaStones } ?: return@mapNotNull null
            val by = abilityIds(s).firstNotNullOfOrNull { a -> memberOf(slot.copy(ability = a))?.takeIf { it.raisable && !it.support } }
            if (by != null) by.slot else if (hard(s) && memberOf(slot)?.let(::sweeps) == true && free(WEAKNESS_POLICY, -1)) slot.copy(item = WEAKNESS_POLICY) else null
        }
        // A Contrary Mega (Staraptor, Malamar) only on a team without another.
        val megas = if (hasMega) emptyList() else data.species.filter { it.isMega && it.abilities.slot0 == "contrary" }.mapNotNull { f -> search.setsFor(f.id, base).firstOrNull()?.takeIf { s -> allowed(data.speciesById.getValue(s.speciesId!!)) } }
        val strong = (news + megas).mapNotNull { s -> memberOf(s)?.let { it to power(it) } }.filter { !it.first.support && fits(it.first) }.sortedWith(compareBy({ -it.second }, { it.first.id })).take(2 * TAKERS)
        return here + strong.mapNotNull { (m, _) -> b.member(m.slot)?.let { Taker(null, m.slot, it) } }
    }

    private fun memberOf(s: TeamSlot): Member? = app.pokihelp.core.domain.brain.memberFacts(data, s)
    /** It stays in and attacks: nobody who is there for Fake Out, Parting Shot or another support move takes the raise. */
    private fun sweeps(m: Member) = !m.support && FAKE_OUT !in m.moveIds && m.status.all { it.id in PROTECT_MOVES || it.id in SETUP_MOVES || it.id == "trickroom" }
    private fun power(m: Member) = maxOf(m.stats.atk, m.stats.spa) + m.bulk * 3
    private fun hard(s: Species) = maxOf(s.baseStats.atk, s.baseStats.spa) >= HARD_HITTER && s.baseStats.hp * (s.baseStats.def + s.baseStats.spd) >= 13_000

    /** How many of the Top N [up] adds to what its taker beats, as a share. */
    private fun gain(up: HandUp): Double {
        val at = if (room && up.taker.slow) 1 else 0
        val after = up.taker.cellsRaised(up.stages)?.get(at) ?: return 0.0
        return (after.count(::beats) - up.taker.cellsIn(room).count(::beats)).toDouble() / after.size.coerceAtLeast(1)
    }

    /** [slot] as it is, or with one trigger in the place of the move it needs least, that hands [t] a raise worth a turn. */
    private fun givers(slot: TeamSlot, t: Member): List<TeamSlot> {
        val species = data.speciesById[slot.speciesId] ?: return emptyList()
        val now = memberOf(slot) ?: return emptyList()
        if (now.scarf || now.slot.item?.startsWith("choice") == true) return emptyList()
        handUp(now, t)?.let { up -> return if (gain(up) >= MIN_GAIN) listOf(marked(slot, up.move.id)) else emptyList() }
        // Never a kept move, a job, a staple, nor its only attack of one of its own types.
        val free = slot.moves.indices.filter { p -> p !in slot.keep && !stapleMove(b, there, slot, now, p) && slot.moves[p] !in SPEED_JOBS && (slot.moves[p] in IDLE_STATUS || !keyMove(data, now, slot, p)) }
        if (free.isEmpty()) return emptyList()
        val shares = b.builds.usageOf(slot)?.moves.orEmpty().associate { it.first.id to it.second }
        // A second attack of the trigger's own type goes first, then the move players run least.
        fun place(mv: String) = free.firstOrNull { p -> slot.moves[p]?.let(data.movesById::get)?.let { it.category != "Status" && it.type == data.movesById[mv]?.type } == true }
            ?: free.minByOrNull { p -> slot.moves[p]?.let { shares[it] ?: 0.0 } ?: -1.0 }!!
        return TRIGGERS.filter { it in species.learnset && it !in slot.moves && it !in b.bans.moves }.mapNotNull { mv ->
            val next = slot.copy(moves = slot.moves.toMutableList().also { it[place(mv)] = mv })
            handUp(memberOf(next)!!, t)?.takeIf { it.move.id == mv }?.let { up -> Triple(next, mv, gain(up) - up.cost * 0.3) }
        }.filter { it.third >= MIN_GAIN }.sortedByDescending { it.third }.take(1).map { (s, mv, _) -> marked(s, mv) }
    }
    private fun marked(s: TeamSlot, move: String) = s.copy(keep = s.keep + s.moves.indexOf(move))
    private fun marked(t: Taker) = t.slot.copy(locks = t.slot.locks.copy(item = true, ability = true))

    private fun combos(out: (List<TeamSlot>) -> Unit) {
        val outside = b.roster.filter(::allowed).filter { s -> TRIGGERS.any { it in s.learnset } }.sortedWith(compareBy({ b.usageRank(it.id) ?: Int.MAX_VALUE }, { it.id })).filter { b.usualMega(it.id) == null }.take(TAKERS)
            .mapNotNull { s -> if (stop()) null else search.setsFor(s.id, base).firstOrNull { it.item !in b.megaStones } }.filter { memberOf(it)?.let(::fits) == true }
        var worked = 0
        for (t in takers()) {
            if (stop() || worked >= TAKERS) return
            var any = false
            for (i in if (t.place != null) listOf(t.place) else open) {
                for (j in base.indices) if (j != i) for (g in givers(base[j], t.m)) { any = true; out(put(i to marked(t), j to g)) }
            }
            if (!any) for (g0 in outside) {
                if (stop()) return
                if (data.speciesById[g0.speciesId]?.num == t.m.species.num) continue
                for (g in givers(g0, t.m)) for (i in if (t.place != null) listOf(t.place) else open) for (j in open) if (j != i) { any = true; out(put(i to marked(t), j to g)) }
            }
            if (any) worked++
        }
    }

    // --- Slow ones for Trick Room

    /** [s] built for Trick Room: a Speed-lowering nature, its Speed points in bulk. */
    private fun slowSet(s: TeamSlot, item: String? = s.item): TeamSlot? {
        val m = memberOf(s) ?: return null
        val cap = data.rules.maxSpPerStat
        var left = s.sp.spe
        val hp = minOf(left, cap - s.sp.hp).also { left -= it }
        val def = minOf(left, cap - s.sp.def).also { left -= it }
        val spd = minOf(left, cap - s.sp.spd)
        return s.copy(item = item, nature = if (m.physical) Nature.BRAVE else Nature.QUIET, sp = Stats(s.sp.hp + hp, s.sp.atk, s.sp.def + def, s.sp.spa, s.sp.spd + spd, 0))
    }

    private fun slowOnes(out: (List<TeamSlot>) -> Unit) {
        val lock = SlotLocks(item = true, nature = true)
        // A member too quick for its own Trick Room gets the ball.
        if (free(IRON_BALL, -1)) for (i in base.indices) {
            val m = members[i] ?: continue
            if (m.isMega || m.support || m.slow || base[i].locks != SlotLocks.NONE || m.moveIds.any { it == "tailwind" }) continue
            slowSet(base[i], IRON_BALL)?.let { out(put(i to it.copy(locks = lock))) }
        }
        val rare = b.roster.filter { s -> allowed(s) && maxOf(s.baseStats.atk, s.baseStats.spa) >= HARD_HITTER && s.baseStats.spe < TRICK_ROOM_TOO_FAST && (b.usageRank(s.id) ?: Int.MAX_VALUE) > COMMON_RANK }
            .sortedWith(compareBy({ -maxOf(it.baseStats.atk, it.baseStats.spa) - it.baseStats.hp / 2 + it.baseStats.spe }, { it.id })).filter { b.usualMega(it.id) == null }.take(SLOW_PICKS)
        for (s in rare) {
            if (stop()) return
            val set = search.setsFor(s.id, base).firstOrNull { it.item !in b.megaStones } ?.takeIf { memberOf(it)?.let(::fits) == true } ?: continue
            val ball = s.baseStats.spe > SLOW_BASE_SPEED
            if (ball && !free(IRON_BALL, -1)) continue
            val slot = slowSet(set, if (ball) IRON_BALL else set.item) ?: continue
            for (i in open) out(put(i to slot.copy(locks = if (ball) lock else SlotLocks(nature = true))))
        }
    }

    private companion object {
        val SPEED_JOBS = setOf("trickroom", "tailwind", "protect", "fakeout")
        /** Status moves a trigger may take the place of: they help only their user. */
        val IDLE_STATUS = setOf("nastyplot", "swordsdance", "calmmind", "dragondance", "bulkup", "recover", "rest", "substitute", "agility", "irondefense")
    }
}

/** The plan of a finished Surprise team in the order it is played; null when tuning left nothing unusual in it, or only what one of the [safe] teams beside it does too. */
internal fun surprisePlan(b: DefaultTeamBrain, slots: List<TeamSlot>, safe: List<List<TeamSlot>> = emptyList()): SurprisePlan? {
    val ms = b.membersOf(slots)
    val others = safe.map(b::membersOf)
    fun known(up: HandUp) = others.any { o -> o.any { t -> t.id == up.taker.id && o.any { g -> g.id == up.giver.id && handUp(g, t)?.move?.id == up.move.id } } }
    fun known(m: Member) = others.any { o -> o.any { it.id == m.id && it.ironBall == m.ironBall } }
    val setter = ms.filter { Role.TRICK_ROOM in it.roles }.maxByOrNull { if (it.ability == "prankster") 1 else 0 }
    val n = b.threats.size
    fun won(m: Member, raised: HandUp?) = (raised?.let { m.cellsRaised(it.stages)?.get(if (setter != null && m.slow) 1 else 0) } ?: m.cellsIn(setter != null)).count(::beats)
    val up = ms.filter { !it.support }.flatMap { t -> ms.filter { it !== t }.mapNotNull { g -> handUp(g, t) } }.filterNot(::known)
        .maxByOrNull { won(it.taker, it) - won(it.taker, null) }?.takeIf { won(it.taker, it) > won(it.taker, null) }
    val slow = if (setter == null) null else ms.filter { it !== setter && !it.support && !known(it) && (it.ironBall || it.slow && (b.usageRank(it.id) ?: Int.MAX_VALUE) > COMMON_RANK) }.maxByOrNull { won(it, null) }
    val star = up?.taker ?: slow ?: return null
    val roomy = setter != null && star.slow && star !== setter
    val turns = ArrayList<String>()
    if (roomy) turns += "${setter!!.name} sets Trick Room"
    if (up != null) turns += handUpText(up) + if (up.said) "" else " (${raiseText(up)})"
    turns += "${star.name} sweeps: it beats ${won(star, up)} of the top $n" + when {
        up != null -> ", not ${won(star, null)}"
        else -> " under Trick Room, and ${star.cells.count(::beats)} without it"
    }
    val costs = listOfNotNull(
        up?.takeIf { it.cost > 0 }?.let { "${star.name} loses about ${(it.cost * 100).roundToInt()}% of its HP to its own partner" },
        up?.let { "It takes ${it.giver.name}'s turn" },
        if (star.ironBall) "The Iron Ball makes ${star.name} slow when Trick Room is down" else null,
    )
    val guarded = setter != null && (setter.slot.item == MENTAL_HERB || tauntShield(setter, ms.firstOrNull { it === up?.giver }))
    val stops = listOfNotNull(
        if (roomy && !guarded) "A Taunt on ${setter!!.name}" + (if (setter.ability == "armortail") ", though not a Prankster one" else "") else null,
        "A knockout on ${star.name} before it moves",
        when {
            up == null -> null
            // No stages to take away: the swap itself has to be stopped.
            up.move.id in setOf(SPEED_SWAP, AFTER_YOU, SKILL_SWAP) -> "A Taunt on ${up.giver.name} before it moves"
            star.slot.item == WEAKNESS_POLICY && !up.said -> "Knock Off, which takes its Weakness Policy, and Haze"
            else -> "Haze or Clear Smog, which take the raise away"
        },
        if (roomy) "Their own Trick Room, or Protect until it ends" else null,
    )
    return SurprisePlan(turns, costs, stops)
}

private fun raiseText(up: HandUp): String {
    val names = listOf(Stat.ATK to "Attack", Stat.SPA to "Sp. Atk", Stat.DEF to "Defense", Stat.SPD to "Sp. Def", Stat.SPE to "Speed")
    return names.mapNotNull { (s, n) -> up.stages.of(s).takeIf { it != 0 }?.let { "${if (it > 0) "+" else "−"}${kotlin.math.abs(it)} $n" } }.joinToString(", ")
}
