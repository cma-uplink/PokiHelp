package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.feature.teams.legalSp

/*
 * "Play it as" (0.49.0): how the anchor of Build around and Step by step is meant to be played. The role sets three things: the anchor's
 * own set ([anchorRoleSet]), what its partners bring ([rolePartners]) and where it starts in battle ([RoleHold]). It steers which team a
 * search takes ([roleValue]) and never changes a shown score. [AnchorRole.AUTO] adds nothing anywhere.
 */

/** A move this share of the species' sets runs is really played on it. */
const val ROLE_MOVE_SHARE = 0.05
/** Protect joins a sweeper's or a support's set from this share on. */
private const val ROLE_PROTECT_SHARE = 0.20
/** Score points a team whose partners do everything the role asks is worth over one that does nothing: about what one good member adds. */
private const val ROLE_PARTNERS = 6.0
/** From this much of [Member.uses] on, a partner is really picked for the weather (its STAB, its Speed ability, a charge move). */
private const val FIELD_USE_REAL = 0.5
/** Support jobs on a support's set at most: it still attacks. */
private const val ROLE_JOBS = 2
/** Speed drops, Fake Out and the like that help the partner on the first turn. */
private val OPENERS = setOf(Role.FAKE_OUT, Role.TAILWIND, Role.TRICK_ROOM, Role.SPEED_DROP)

/** The moves a support is brought for. Pivots, healing and plain Protect are not jobs of their own. */
private val ROLE_SUPPORT_MOVES: Set<String> = SCREEN_MOVES + REDIRECT_MOVES + DISRUPT_MOVES + ALLY_MOVES + SPEED_DROP_MOVES + MORE_SPEED_DROPS + PARALYSIS_MOVES +
    setOf(FAKE_OUT, "tailwind", "trickroom", "partingshot", "charm", "raindance", "sunnyday")

/** What players run on the anchor [id] (its Mega's own row first), and its team species' id and stone. [usageFor]: the brain's own leaves blocked moves and items out. */
private fun roleUsage(b: DefaultTeamBrain, id: String, usageFor: (String) -> SlotUsage?): Pair<AnchorTarget, SlotUsage>? {
    val t = anchorTarget(b.data, id) ?: return null
    val u = (usageFor(id)?.takeIf { it.moves.isNotEmpty() } ?: usageFor(t.speciesId)?.takeIf { it.moves.isNotEmpty() }) ?: return null
    return t to u
}

private fun attacks(m: Move) = m.category != "Status" && m.id != FAKE_OUT && (m.power > 0 || m.id in VARIABLE_POWER)

/** The boosting move players really run on it, or null. */
private fun setupOf(played: List<Pair<Move, Double>>): Move? = played.firstOrNull { it.first.id in SETUP_MOVES && it.second >= ROLE_MOVE_SHARE }?.first

/**
 * The anchor [id]'s set for [role], from what players run on it; null for [AnchorRole.AUTO] (the searches' own set) and for a species with
 * no usage. Sweep late: a boosting move when it is really played, with the attacks it boosts, or its most used attacks. Lead hard: its
 * usual set without the boosting move. Support: up to two support moves first, then its best attack. The spread and item fit the moves.
 * The user chose the anchor, so it may be blocked itself; its set still uses no blocked move or item.
 */
internal fun anchorRoleSet(b: DefaultTeamBrain, id: String, role: AnchorRole): TeamSlot? {
    if (role == AnchorRole.AUTO) return null
    val (t, u) = roleUsage(b, id, b.usageFor) ?: return null
    val species = b.data.speciesById[t.speciesId] ?: return null
    val played = u.moves.filter { it.first.id in species.learnset }.distinctBy { it.first.id }
    val protect = played.firstOrNull { it.first.id in PROTECT_MOVES && it.second >= ROLE_PROTECT_SHARE }?.first
    val setup = setupOf(played)
    val hits = played.map { it.first }.filter(::attacks)
    val moves = LinkedHashSet<Move>()
    when (role) {
        AnchorRole.SWEEP -> {
            setup?.let { moves += it }
            val boosted = when (setup?.id) { null -> hits; in PHYSICAL_SETUP -> hits.filter { it.category == "Physical" }; in SPECIAL_SETUP -> hits.filter { it.category == "Special" }; else -> hits }
            moves += boosted.take(if (protect == null) 4 - moves.size else 3 - moves.size)
            protect?.let { moves += it }
        }
        AnchorRole.LEAD -> moves += played.map { it.first }.filter { it.id !in SETUP_MOVES }.take(4)
        AnchorRole.SUPPORT -> {
            moves += played.filter { it.first.id in ROLE_SUPPORT_MOVES && it.second >= ROLE_MOVE_SHARE }.take(ROLE_JOBS).map { it.first }
            hits.firstOrNull { it.id !in ROLE_SUPPORT_MOVES }?.let { moves += it }
            protect?.let { moves += it }
        }
        AnchorRole.AUTO -> Unit
    }
    for ((m, _) in played) { if (moves.size >= 4) break; if (m.id !in SETUP_MOVES) moves += m }
    val main = if (moves.count { attacks(it) && it.category == "Physical" } >= moves.count { attacks(it) && it.category == "Special" }) Stat.ATK else Stat.SPA
    val usual = b.proposed(species).let { it.nature to it.sp }
    val spread = when (role) {
        AnchorRole.SUPPORT -> u.spreads.firstOrNull { (_, sp) -> sp.hp + sp.def + sp.spd >= b.data.rules.maxSpPerStat }
        else -> u.spreads.firstOrNull { (_, sp) -> sp[main] > 0 }
    } ?: u.spreads.firstOrNull() ?: usual
    val support = role == AnchorRole.SUPPORT
    val items = u.items.map { it.first.id }.filter { it !in b.megaStones && it in b.data.itemsById && it !in b.data.notInChampionsItems }
        .let { l -> if (support) l.filter { it != "lifeorb" && it !in CHOICE_ITEMS } else l }
    val ability = u.abilities.map { it.first.id }.firstOrNull { it in app.pokihelp.feature.teams.abilityIds(species) } ?: b.choice.startAbility(species)
    val ids = moves.map { it.id }
    val slot = b.refilled(TeamSlot(species.id, ability, t.megaStone ?: items.firstOrNull(), spread.first, legalSp(b.data, spread.second), ids + List(4 - ids.size) { null }))
    return repairSet(b.data, slot, SetContext(null, b.bans.items, items, keepItem = t.megaStone != null))
}

/** Why the anchor does not suit [role] ("Kingambit has no support moves"), or null. The choice stays open: the user may know better. */
fun roleWarning(brain: DefaultTeamBrain, speciesId: String, role: AnchorRole): String? {
    if (role == AnchorRole.AUTO) return null
    val (t, u) = roleUsage(brain, speciesId, brain.context.usageFor) ?: return "No sets on record for it, so its usual build is used"
    val usual = GuidedBuild(brain).liveSlot(brain.data.speciesById.getValue(t.speciesId), u, t.megaStone, emptySet())?.let(brain::member) ?: return null
    val played = u.moves.filter { it.second >= ROLE_MOVE_SHARE }
    return when (role) {
        AnchorRole.SWEEP -> when {
            played.none { attacks(it.first) } -> "${usual.name} has no attacks to sweep with"
            usual.support && setupOf(u.moves) == null -> "${usual.name} is played as support, rarely as a sweeper"
            else -> null
        }
        AnchorRole.LEAD -> "${usual.name} is slow and has no job on turn 1".takeIf { usual.slow && usual.roles.none { it in OPENERS || it == Role.INTIMIDATE || it == Role.REDIRECTION } }
        AnchorRole.SUPPORT -> "${usual.name} has no support moves".takeIf { played.none { it.first.id in ROLE_SUPPORT_MOVES } }
        AnchorRole.AUTO -> null
    }
}

/** Where a role starts the anchor ([anchorId], a team species id): in the back (Sweep late) or in the lead beside Fake Out or speed control (Lead hard). */
internal data class RoleHold(val anchorId: String, val role: AnchorRole) {
    private fun mine(m: Member) = m.id == anchorId
    private fun opener(m: Member) = m.roles.any { it in OPENERS }

    /** [sets] (four members each) the role allows: the anchor comes, with a partner that opens for it. A rule nothing keeps is dropped. */
    fun <T> sets(sets: List<T>, members: (T) -> List<Member>): List<T> {
        val with = sets.filter { s -> members(s).any(::mine) }.ifEmpty { return sets }
        return if (role != AnchorRole.LEAD) with else with.filter { s -> members(s).any { !mine(it) && opener(it) } }.ifEmpty { with }
    }

    /** [pairs] the role allows to lead. */
    fun pairs(pairs: List<List<Member>>): List<List<Member>> {
        if (role == AnchorRole.SWEEP) return pairs.filter { it.none(::mine) }.ifEmpty { pairs }
        val with = pairs.filter { it.any(::mine) }.ifEmpty { return pairs }
        return with.filter { p -> p.any { !mine(it) && opener(it) } }.ifEmpty { with }
    }

    companion object {
        /** Null when the role leaves the place free (Auto, Support). */
        fun of(anchorId: String, role: AnchorRole): RoleHold? = if (role == AnchorRole.SWEEP || role == AnchorRole.LEAD) RoleHold(anchorId, role) else null
    }
}

/**
 * 0..1: how well [partners] do what [role] asks of them for [anchor]. Sweep late: redirection or Fake Out (0.3), speed control that suits it
 * (0.3) and hits on the foes that stop it, by use (0.4). Lead hard: Fake Out or speed control beside it on turn 1 (0.7), both (1). Support:
 * three attackers beside it, and for a weather setter one that uses its weather.
 */
internal fun rolePartners(b: DefaultTeamBrain, anchor: Member, partners: List<Member>, role: AnchorRole): Double = when (role) {
    AnchorRole.AUTO -> 0.0
    AnchorRole.SWEEP -> {
        val shield = partners.any { Role.REDIRECTION in it.roles || Role.FAKE_OUT in it.roles }
        val speed = suitsSpeed(anchor, partners)
        val tr = (partners + anchor).any { Role.TRICK_ROOM in it.roles }
        val own = anchor.cellsIn(tr)
        val stops = b.threats.indices.filter { loses(own.getOrElse(it) { 1.0 }) && b.threats[it].id != anchor.id }
        val all = stops.sumOf { threatWeight(it) }
        val hit = stops.filter { k -> partners.any { beats(it.cellsIn(tr).getOrElse(k) { 0.0 }) } }.sumOf { threatWeight(it) }
        0.3 * (if (shield) 1 else 0) + 0.3 * (if (speed) 1 else 0) + 0.4 * if (all > 0) hit / all else 1.0
    }
    AnchorRole.LEAD -> {
        val fake = partners.any { Role.FAKE_OUT in it.roles }
        val speed = suitsSpeed(anchor, partners)
        if (fake && speed) 1.0 else if (fake || speed) 0.7 else 0.0
    }
    AnchorRole.SUPPORT -> {
        val attackers = minOf(3, partners.count { !it.support && Job.ATTACKER in jobsOf(it) }) / 3.0
        val weather = anchor.fitPart.sets
        if (weather == null) attackers else 0.6 * attackers + 0.4 * if (partners.any { (it.uses[weather] ?: 0.0) >= FIELD_USE_REAL }) 1 else 0
    }
}

/** A partner brings speed control that suits [anchor]'s own Speed; a Choice Scarf or the anchor's own move does not count. */
private fun suitsSpeed(anchor: Member, partners: List<Member>): Boolean = partners.any { p -> p.speedSources.any { !it.item && fitsSpeed(anchor, it) } }

/**
 * What a search adds to the score of a team built around [anchorId] played as [role]; 0 for Auto. Partners ([rolePartners]) always count; with
 * [deep], also what the role costs in Pair play: the best lead that keeps the anchor in its place against the best lead of all.
 */
internal fun roleValue(b: DefaultTeamBrain, ms: List<Member>, anchorId: String, role: AnchorRole, deep: Boolean, checkCancel: () -> Unit = {}): Double {
    if (role == AnchorRole.AUTO) return 0.0
    val anchor = ms.firstOrNull { it.id == anchorId } ?: return 0.0
    var v = ROLE_PARTNERS * rolePartners(b, anchor, ms.filter { it !== anchor }, role)
    val hold = RoleHold.of(anchorId, role)
    val play = b.pairs
    if (deep && hold != null && play != null) {
        fun points(x: Double) = b.scorer.max(Part.PAIR_PLAY) * minOf(1.0, x / PAIR_FULL)
        v += points(play.read(ms, checkCancel, hold).value) - points(play.value(ms, checkCancel))
    }
    return v
}
