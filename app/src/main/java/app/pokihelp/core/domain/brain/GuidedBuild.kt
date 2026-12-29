package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.legalSp

/*
 * "Build like a player" (guided spec G1, owner 2026-12-27): the owner's own way to build, one step at a time.
 *  1. Anchor: the Mega or main Pokémon, with its own stone and its live top set.
 *  2. What it covers: its attacking types, which Top N foes it OHKOs, 2HKOs or hits super effectively, and who walls it (the calc, live sets).
 *  3. Weak spots: its weaknesses ranked by how many Top N foes really carry such an attack (live top 4 at 40% or more), with the attack and
 *     its damage; then two lanes: partners that pull those attacks away (Follow Me, Rage Powder, Storm Drain, Lightning Rod: single-target
 *     moves only) and switch-ins that take them safely (35% or less, or immune), ranked by how many weak spots they cover, then whether they
 *     beat the attacker, then a switch loop back to the anchor ([switchLoops]), then the speed plan.
 *  4. Mode setter and support: a Trick Room or Tailwind setter that suits the anchor's speed, or Fake Out, Intimidate, Parting Shot, screens.
 *  5. Fill the rest: what the team still lacks (attacks with no switch-in, foes with no super-effective hit), then the grade.
 * Every pick comes from the gap filler (owned builds, the live sets of the Pokémon people use, the existing pick-fit rules) with TeamSearch's
 * partners for the slot added; every reason is a calc, a duel or a job.
 */

enum class GuidedStep(val label: String) { ANCHOR("Anchor"), COVERS("Covers"), WEAK("Weak spots"), MODE("Mode"), FILL("Fill") }

enum class GuidedLane(val label: String) {
    PULL_AWAY("Pull it away"), SWITCH_IN("Switch in"), SPEED("Speed mode"), SUPPORT("Support"), FILL("Fill the rest"),
}

/** The anchor's best attack into one foe: [percent] mean damage in % of HP (0 when immune), [hits] expected uses to KO (null above the calc's limit); [low] to [top]: its rolls in %. */
data class AnchorHit(val foe: Member, val move: Move, val percent: Double, val hits: Int?, val effectiveness: Double, val low: Double = percent, val top: Double = percent)

/** Step 2. [attacks]: each attacking type with its moves; [hits]: its best attack into each Top N foe, most used foe first. */
data class AnchorCover(val attacks: List<Pair<String, List<Move>>>, val hits: List<AnchorHit>) {
    val ohko: List<AnchorHit> get() = hits.filter { it.hits == 1 }
    val twoHko: List<AnchorHit> get() = hits.filter { it.hits == 2 }
    /** Super effective but not a 2HKO. */
    val superEffective: List<AnchorHit> get() = hits.filter { it.effectiveness > 1.0 && (it.hits ?: Int.MAX_VALUE) > 2 }
    /** Foes it barely scratches: under [WALL_PERCENT] with its best attack. */
    val walls: List<AnchorHit> get() = hits.filter { it.percent < WALL_PERCENT }
}

/** A foe's live attack into the anchor of a type it is weak to. [type]: after the foe's ability; [spread]: hits both (redirection can't pull it); [low] to [top]: its rolls in %. */
data class WeakHit(val threat: SwitchThreat, val attack: Move, val type: String, val percent: Double, val hits: Int?, val spread: Boolean, val low: Double = percent, val top: Double = percent, val effectiveness: Double = 2.0) {
    /** It OHKOs or 2HKOs the anchor: the attacks a switch-in or a redirector is for. */
    val threatens: Boolean get() = (hits ?: Int.MAX_VALUE) <= 2
}

/** Step 3. One weak type, [multiplier] ability counted, with the foes that carry such an attack (their heaviest one each), most used first. */
data class WeakSpot(val type: String, val multiplier: Double, val hits: List<WeakHit>) {
    val weight: Double get() = hits.sumOf { it.threat.weight }
}

/**
 * One pick for an empty place: its [candidate] (the build it comes with), the [lane] it answers, battle-term [reasons] (three at most), the
 * team score [gain] (the cost when negative). [key]: the lane's order, biggest first, for the tests.
 */
data class GuidedPick(val candidate: Candidate, val lane: GuidedLane, val reasons: List<Reason>, val gain: Double, val key: List<Double> = emptyList())

/** Step 5. What the team still lacks: attacks with no switch-in or cover, foes with no super-effective hit or 2HKO. */
data class GuidedNeeds(val switchHoles: List<SwitchCase>, val answerGaps: List<AnswerGap>)

/** Picks per lane. */
const val GUIDED_PICKS = 3
/** The anchor's best attack under this % of a foe's HP: that foe walls it. */
const val WALL_PERCENT = 25.0
/** Suggestions per group the gap filler ranks before a lane's own order. */
private const val LANE_POOL = 10
/** TeamSearch partners added to a lane's pool. */
private const val LANE_SEARCH = 8
/** Half of HP, in %. */
private const val HALF = 50.0
/** Abilities that pull single-target moves of their type and absorb them. */
private val PULL_ABILITIES = mapOf("stormdrain" to "Water", "lightningrod" to "Electric")
private const val PARTING_SHOT = "partingshot"

/** The speed plan the anchor asks for: its own setter's, Trick Room when slow, Tailwind when fast, else either ([SpeedPlan.NONE]). */
fun guidedPlan(anchor: Member): SpeedPlan = when {
    Role.TRICK_ROOM in anchor.roles -> SpeedPlan.TRICK_ROOM
    Role.TAILWIND in anchor.roles -> SpeedPlan.TAILWIND
    anchor.planSpeed <= SLOW_BASE_SPEED -> SpeedPlan.TRICK_ROOM
    anchor.planSpeed >= TRICK_ROOM_TOO_FAST -> SpeedPlan.TAILWIND
    else -> SpeedPlan.NONE
}

/**
 * [move]'s type as [att] uses it into [def]: its ability's change (Pixilate), and Weather Ball in the weather the two bring (Pelipper's
 * Drizzle makes it a Water attack, as the calc reads it).
 */
internal fun attackType(att: Member, def: Member, move: Move): String {
    if (move.id != "weatherball") return AbilityEffects.typeAfterAbility(att.ability, move)
    if (att.ability == "megasol") return "Fire"
    return when (duelWeather(att, def)) {
        app.pokihelp.core.domain.damage.Weather.SUN -> "Fire"
        app.pokihelp.core.domain.damage.Weather.RAIN -> "Water"
        app.pokihelp.core.domain.damage.Weather.SAND -> "Rock"
        app.pokihelp.core.domain.damage.Weather.SNOW -> "Ice"
        app.pokihelp.core.domain.damage.Weather.NONE -> move.type
    }
}

/** [m] fits [plan]: under Trick Room slower than [TRICK_ROOM_TOO_FAST], in Tailwind not slow, otherwise any. */
internal fun keepsGuidedPlan(m: Member, plan: SpeedPlan): Boolean = when (plan) {
    SpeedPlan.TRICK_ROOM -> m.planSpeed < TRICK_ROOM_TOO_FAST || Role.TRICK_ROOM in m.roles
    SpeedPlan.TAILWIND, SpeedPlan.FAST -> !m.slow
    else -> true
}

/**
 * [m]'s set works against [plan] (owner 2026-12-27): under Trick Room a Pokémon above [SLOW_BASE_SPEED] (Iron Ball counted) that is not a
 * setter and lacks a −Speed nature with 0 Speed points (Jolly Gyarados); in Tailwind or a fast plan a −Speed nature. Every lane ranks such
 * a pick below the ones that fit, with [guidedSpeedLine] as its reason.
 */
internal fun guidedSpeedMisfit(m: Member, plan: SpeedPlan): Boolean = when (plan) {
    SpeedPlan.TRICK_ROOM -> Role.TRICK_ROOM !in m.roles && m.planSpeed > SLOW_BASE_SPEED && !(m.slot.nature.minus == Stat.SPE && m.slot.sp.spe == 0)
    SpeedPlan.TAILWIND, SpeedPlan.FAST -> Role.TAILWIND !in m.roles && m.slot.nature.minus == Stat.SPE
    else -> false
}

/** Why a [guidedSpeedMisfit] pick still shows: "Fast: for after Trick Room ends", "Slow: under Tailwind it moves last". */
internal fun guidedSpeedLine(plan: SpeedPlan): String =
    if (plan == SpeedPlan.TRICK_ROOM) "Fast: for after Trick Room ends" else "Slow: under Tailwind it moves last"

/**
 * The guided build's engine over one brain (its Top N, its switch-in model, its usage). CPU work: call it off the main thread. Every list
 * reads the team as six places with the anchor in place 0; a pick fills the first empty place.
 */
class GuidedBuild(val b: DefaultTeamBrain) {
    val data = b.data
    private val model = switchInModel(b)
    /** The scored Top N with usage weights and live attacks, as the Switch-ins part reads them. */
    val threats: List<SwitchThreat> get() = b.switches.threats

    /** Step 1: the anchor's set. The user's own saved build first; else its live top set ([liveSlot]) with its own stone; else the proposed build. A [role] brings its own set. */
    fun anchorSlot(id: String, role: AnchorRole = AnchorRole.AUTO): TeamSlot? {
        val t = anchorTarget(data, id) ?: return null
        val species = data.speciesById[t.speciesId]?.takeIf { s -> b.roster.any { it.id == s.id } } ?: return null
        anchorRoleSet(b, id, role)?.let { return it }
        val saved = b.ownedPool.filter { it.candidate.speciesId == species.id && it.candidate.source == BuildSource.OWNED_BUILD }
            .mapNotNull { e -> b.member(e.candidate.slot.let { s -> if (t.megaStone != null) s.copy(item = t.megaStone) else s })?.let { e.candidate.slot to b.soloValue(it) } }
            .maxByOrNull { it.second }?.first
        if (saved != null) return if (t.megaStone != null) saved.copy(item = t.megaStone) else saved
        // A Mega without usage of its own borrows the plain form's only when that one is played as this Mega.
        val usage = b.usageFor(id)?.takeIf { it.moves.isNotEmpty() }
            ?: b.usageFor(species.id)?.takeIf { it.moves.isNotEmpty() && (t.megaStone == null || it.items.isEmpty() || it.items.first().first.id == t.megaStone) }
        val live = usage?.let { liveSlot(species, it, t.megaStone, emptySet()) }
        return live ?: b.proposed(species, t.megaStone)
    }

    /**
     * [species]' live top set: the top four moves it can learn, its top legal ability, its top spread, and [stone] or the most used legal item
     * none of [held] (Item Clause); a Mega Stone only as [stone]. A mix that makes no sense together is repaired ([repairSet]). Null when it has no move.
     */
    internal fun liveSlot(species: Species, u: SlotUsage, stone: String?, held: Set<String>, ability: String? = null): TeamSlot? {
        val moves = u.moves.map { it.first.id }.filter { it in species.learnset }.distinct().take(4)
        if (moves.isEmpty()) return null
        val legal = abilityIds(species)
        val ab = ability?.takeIf { it in legal } ?: u.abilities.map { it.first.id }.firstOrNull { it in legal } ?: species.abilities.slot0
        val (nature, sp) = u.spreads.firstOrNull() ?: ((u.natures.firstOrNull()?.first ?: Nature.SERIOUS) to b.proposed(species).sp)
        val item = stone ?: u.items.map { it.first.id }.firstOrNull { it !in held && it !in b.megaStones && it in data.itemsById && it !in data.notInChampionsItems }
        return repairSet(data, b.refilled(TeamSlot(species.id, ab, item, nature, legalSp(data, sp), moves + List(4 - moves.size) { null })), SetContext(null, held + b.bans.items, u.items.map { it.first.id }, moves = u.moveShares, bannedMoves = b.bans.moves))
    }

    /** Step 2: the anchor's attacking types and its best attack into each Top N foe. */
    fun cover(anchor: Member): AnchorCover {
        val moves = anchor.damaging.filter { it.id !in FIRST_TURN_MOVES }
        val attacks = moves.groupBy { AbilityEffects.typeAfterAbility(anchor.ability, it) }.map { (t, ms) -> t to ms }
        val hits = threats.mapNotNull { th ->
            if (moves.isEmpty()) return@mapNotNull null
            moves.map { mv ->
                val h = model.hit(anchor, th.member, mv)
                AnchorHit(th.member, mv, if (h.immunity != null) 0.0 else h.mean, h.uses, h.effectiveness, h.low, h.top)
            }.minWithOrNull(compareBy({ it.hits ?: Int.MAX_VALUE }, { -it.percent }))
        }
        return AnchorCover(attacks, hits)
    }

    /** Step 3: the anchor's weak types with the Top N foes that carry such a live attack, the most carried weakness first. */
    fun weakSpots(anchor: Member): List<WeakSpot> {
        val weak = anchorWeakTypes(anchor)
        if (weak.isEmpty()) return emptyList()
        val hits = ArrayList<WeakHit>()
        for (th in threats) for (atk in model.usableAttacks(th.attacks)) {
            val type = attackType(th.member, anchor, atk)
            if (type !in weak) continue
            val h = model.hit(th.member, anchor, atk)
            if (h.immunity != null || h.effectiveness <= 1.0) continue
            hits += WeakHit(th, atk, type, h.mean, h.uses, atk.target in SPREAD_TARGETS, h.low, h.top, h.effectiveness)
        }
        return weak.map { t ->
            val each = hits.filter { it.type == t }.groupBy { it.threat }.map { (_, l) -> l.maxBy { it.percent } }.sortedByDescending { it.threat.weight }
            WeakSpot(t, anchor.takesFrom(t), each)
        }.sortedWith(compareBy({ -it.hits.size }, { -it.multiplier }, { -it.weight }))
    }

    /** True when players use [id] only as its Mega: a Mega form has a usage row and it has none of its own. */
    private fun megaOnly(id: String): Boolean = b.context.usageFor(id) == null &&
        data.species.any { it.isMega && it.megaItem != null && app.pokihelp.feature.teams.megaTeamForm(data, it) == id && b.context.usageFor(it.id) != null }

    /** Every weak-spot attack of every carrier (not only each foe's heaviest), the ones that threaten the anchor; all of them when none does. */
    private fun weakAttacks(anchor: Member): List<WeakHit> {
        val weak = anchorWeakTypes(anchor).toSet()
        val all = threats.flatMap { th ->
            model.usableAttacks(th.attacks).mapNotNull { atk ->
                val type = attackType(th.member, anchor, atk)
                if (type !in weak) return@mapNotNull null
                val h = model.hit(th.member, anchor, atk)
                if (h.immunity != null || h.effectiveness <= 1.0) null else WeakHit(th, atk, type, h.mean, h.uses, atk.target in SPREAD_TARGETS, h.low, h.top)
            }
        }
        return all.filter { it.threatens }.ifEmpty { all }
    }

    /** [th]'s usable live attacks into [m] that do anything, whatever their type. */
    internal fun attacksInto(th: SwitchThreat, m: Member): List<WeakHit> = model.usableAttacks(th.attacks).mapNotNull { atk ->
        val h = model.hit(th.member, m, atk)
        if (h.immunity != null || h.mean <= 0.0) null
        else WeakHit(th, atk, attackType(th.member, m, atk), h.mean, h.uses, atk.target in SPREAD_TARGETS, h.low, h.top, h.effectiveness)
    }

    /** Step 5: attacks on the team with no switch-in or cover, and foes nothing on it answers. */
    fun needs(team: List<TeamSlot>): GuidedNeeds {
        val ms = b.membersOf(team)
        if (ms.isEmpty()) return GuidedNeeds(emptyList(), emptyList())
        val holes = model.report(ms, threats, duels = false).cases.filter { !it.covered }
        return GuidedNeeds(holes, answerGaps(b, ms))
    }

    /**
     * Up to [limit] picks for [lane] in the first empty place of [team] (the anchor in place 0), the lane's own order first, each with its
     * battle-term reasons. Empty with no empty place or no anchor. [asPlan]: the speed plan to pick for, the anchor's own by default.
     */
    fun picks(
        team: List<TeamSlot>, lane: GuidedLane, limit: Int = GUIDED_PICKS, role: AnchorRole = AnchorRole.AUTO, checkCancel: () -> Unit = {}, asPlan: SpeedPlan? = null,
    ): List<GuidedPick> {
        val slots = (team + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
        val target = slots.indexOfFirst { it.speciesId == null }
        if (target < 0) return emptyList()
        val anchor = b.member(slots[0]) ?: return emptyList()
        val others = b.membersOf(slots.filterIndexed { i, s -> i != target && s.speciesId != null })
        val plan = asPlan ?: guidedPlan(anchor)
        val lanes = Lanes(anchor, others, plan)
        val keep: (Member) -> Boolean = when (lane) {
            GuidedLane.SWITCH_IN -> lanes::switchesIn
            GuidedLane.PULL_AWAY -> lanes::pullsAway
            GuidedLane.SPEED -> lanes::setsMode
            GuidedLane.SUPPORT -> lanes::supports
            GuidedLane.FILL -> { _ -> true }
        }
        val pool = pool(slots, target, checkCancel)
        val (owned, other) = GapFiller(b).rank(slots, target, { m -> lanes.allowed(m) && keep(m) }, LANE_POOL, checkCancel = checkCancel,
            swapPoolOnly = b.swapPool != null, extra = pool)
        val ranked = (owned + other).mapIndexedNotNull { order, found ->
            checkCancel()
            val fast = b.member(found.candidate.slot) ?: return@mapIndexedNotNull null
            // The plan follows the anchor: a pick that can fit by its set comes with that set (Brave Gyarados, 0 Speed, under Trick Room).
            val slow = trickRoomSet(fast, plan)?.takeIf { lanes.allowed(it) && keep(it) }
            val m = slow ?: fast
            val s = if (slow == null) found else found.copy(candidate = found.candidate.copy(slot = slow.slot),
                gain = found.gain + b.scorer.score(others + slow, explain = false).total - b.scorer.score(others + fast, explain = false).total) // both full, as found.gain
            if (!lanes.allowed(m)) return@mapIndexedNotNull null
            // Fits the plan first: a fast pick on a Trick Room team ranks below every pick that fits.
            // Then, on the support and fill steps, what the anchor's role gains from it ("Play it as").
            val asked = if (lane == GuidedLane.SUPPORT || lane == GuidedLane.FILL) rolePartners(b, anchor, others.filter { it.slot != anchor.slot } + m, role) else 0.0
            val key = listOf(if (guidedSpeedMisfit(m, plan)) 0.0 else 1.0, asked) + lanes.key(lane, m) + listOf(-order.toDouble())
            Triple(s, m, key)
        }.sortedWith { x, y -> compareKeys(y.third, x.third) }.distinctBy { it.first.candidate.speciesId }
        // A teammate's weather never works against the anchor (redesign's weatherClash, as Best 6): rain beside Mega Camerupt halves its
        // Heat Wave and powers the Water moves it is 4× weak to. Only the switch-in lane shows one, last, with that cost as its own line.
        val (clashing, fine) = ranked.partition { lanes.weatherCost(it.second) != null }
        val shown = fine.take(limit) + if (lane == GuidedLane.SWITCH_IN) clashing.take(1) else emptyList()
        return shown.map { (s, m, key) -> GuidedPick(s.candidate, lane, lanes.reasons(lane, m), s.gain, key) }
    }

    /**
     * [m] with the Trick Room set that keeps its job when it is a [guidedSpeedMisfit] under [plan]: its −Speed nature ([trickRoomNature]:
     * Brave, Quiet, Relaxed or Sassy) and its Speed points moved to its bulk. Null when it fits already, is too fast for Trick Room
     * anyway, or holds a Choice Scarf (its job is speed).
     */
    private fun trickRoomSet(m: Member, plan: SpeedPlan): Member? {
        if (plan != SpeedPlan.TRICK_ROOM || !guidedSpeedMisfit(m, plan) || m.scarf || m.planSpeed >= TRICK_ROOM_TOO_FAST) return null
        val slow = m.slot.copy(nature = trickRoomNature(m), sp = speedToBulk(m.slot.sp, 0, data.rules.maxSpPerStat))
        return b.member(repairSet(data, slow, SetContext(plan, keepItem = true)))
    }

    /** The pool beside the gap filler's own: the live sets of the Pokémon people use (with a redirecting ability where one fits) and TeamSearch's partners. */
    private fun pool(slots: List<TeamSlot>, target: Int, checkCancel: () -> Unit): List<PoolEntry> {
        val held = slots.mapNotNullTo(HashSet()) { it.item }
        val anchor = b.member(slots[0])
        val ids = b.swapPool?.sortedBy { b.usageRank(it) ?: Int.MAX_VALUE }.orEmpty()
        val rosterIds = b.roster.mapTo(HashSet()) { it.id }
        val live = ids.flatMap { id ->
            val species = data.speciesById[id]?.takeIf { it.id in rosterIds && !it.isMega } ?: return@flatMap emptyList()
            val u = b.usageFor(id)?.takeIf { it.moves.isNotEmpty() } ?: return@flatMap emptyList()
            val main = liveSlot(species, u, null, held) ?: return@flatMap emptyList()
            val redirect = abilityIds(species).firstOrNull { it in PULL_ABILITIES && it != main.ability }?.let { liveSlot(species, u, null, held, it) }
            // Its weather would work against the anchor (Pelipper's Drizzle beside Mega Camerupt): the same Pokémon with a legal
            // ability that sets none (Keen Eye Pelipper, Water Absorb Politoed) competes as well.
            val calm = if (anchor == null || !weatherClash(b, listOf(slots[0], main), anchor)) null
            else abilityIds(species).firstOrNull { it != main.ability && it !in FIELD_SETTER_ABILITIES && it !in data.notInChampionsAbilities }?.let { liveSlot(species, u, null, held, it) }
            listOfNotNull(main, redirect, calm).map { PoolEntry(Candidate(it, id in b.ownedIds, BuildSource.TEAM_SLOT), emptyList()) }
        }
        checkCancel()
        val searched = runCatching { TeamSearch(b).rankSlot(slots, target, LANE_SEARCH) }.getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; emptyList() }
            .filter { (s, _) -> s.item !in b.megaStones && s.speciesId !in b.ownedIds }
            .map { (s, _) -> PoolEntry(Candidate(s, false, BuildSource.TEAM_SLOT), emptyList()) }
        return live + searched
    }

    /**
     * Auto the rest: TeamSearch with every pick so far kept as it is. The team's places stay where they are; the new members fill the empty
     * ones. Null when the search finds nothing.
     */
    fun autoRest(team: List<TeamSlot>, role: AnchorRole = AnchorRole.AUTO, checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): List<TeamSlot>? {
        val slots = (team + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
        val kept = slots.filter { it.speciesId != null }
        val r = TeamSearch(b).run(SearchConstraints(locked = kept, role = role), checkCancel = checkCancel, onProgress = onProgress)
        // The best team whose weather never works against the anchor ([weatherClash], as Best 6).
        val anchor = b.member(slots[0])
        val best = r.teams.firstOrNull { t -> !weatherClash(b, listOf(slots[0]) + t.slots.filter { it.speciesId != null && it.speciesId != slots[0].speciesId }, anchor) }
            ?: return null
        val incoming = ArrayDeque(best.slots.filter { s -> s.speciesId != null && kept.none { it.speciesId == s.speciesId } })
        // The search may give a kept member another item (Item Clause polish): the kept place keeps the search's set for it.
        return slots.map { s -> if (s.speciesId == null) incoming.removeFirstOrNull() ?: TeamSlot() else best.slots.firstOrNull { it.speciesId == s.speciesId } ?: s }
    }

    /** One lane's filter, order and reasons for the anchor with the team so far ([others], anchor included) under [plan]. */
    private inner class Lanes(val anchor: Member, val others: List<Member>, val plan: SpeedPlan) {
        val attacks: List<WeakHit> by lazy { weakAttacks(anchor) }
        val weakTypes: List<String> by lazy { attacks.map { it.type }.distinct() }
        val holes: List<SwitchCase> by lazy { model.report(others, threats, duels = false).cases.filter { !it.covered } }
        val gaps: List<AnswerGap> by lazy { answerGaps(b, others) }

        /** The team rules every lane keeps: one redirector, one Tailwind setter, two Trick Room setters at most, no clash with the plan. */
        fun allowed(m: Member): Boolean {
            // People use its Mega, not it: without the stone (the team already has its Mega) it is not the Pokémon players bring.
            if (megaOnly(m.id) && !m.isMega) return false
            if (Role.REDIRECTION in m.roles && others.any { Role.REDIRECTION in it.roles }) return false
            if (Role.TAILWIND in m.roles && others.any { Role.TAILWIND in it.roles }) return false
            if (Role.TRICK_ROOM in m.roles && others.count { Role.TRICK_ROOM in it.roles } >= 2) return false
            if (plan == SpeedPlan.TRICK_ROOM && Role.TAILWIND in m.roles) return false
            if (plan == SpeedPlan.TAILWIND && Role.TRICK_ROOM in m.roles) return false
            return !pickFit(data, others, m, if (plan == SpeedPlan.NONE) pickPlan(others) else plan).clashes
        }

        private fun terrain(m: Member) = switchTerrain(others + m)

        /**
         * The cost of [m]'s weather beside the anchor when it works against it ([weatherClash]): "Drizzle: rain halves Camerupt's Heat
         * Wave and powers Water moves into it". Null when its weather (or none) does not.
         */
        fun weatherCost(m: Member): String? {
            if (!weatherClash(b, listOf(anchor.slot, m.slot), anchor)) return null
            val rain = FIELD_SETTER_ABILITIES[m.ability] == FieldKind.RAIN
            val (halved, powered) = if (rain) "Fire" to "Water" else "Water" to "Fire"
            val own = anchor.moves.firstOrNull { it.type == halved && it.category != "Status" && halved in anchor.types }
            val parts = listOfNotNull(own?.let { "halves ${anchor.name}'s ${it.name}" }, "powers $powered moves into it".takeIf { anchor.takesFrom(powered) >= 2.0 })
            return "${abilityName(m)}: ${if (rain) "rain" else "sun"} ${parts.joinToString(" and ")}"
        }

        fun switchesIn(m: Member): Boolean {
            val t = terrain(m)
            return attacks.any { h -> m.takesFrom(h.type) <= 1.0 && model.safety(h.threat, h.attack, m, t) != SwitchSafety.UNSAFE }
        }

        fun pullsAway(m: Member): Boolean {
            val t = terrain(m)
            return attacks.any { h -> !h.spread && model.redirects(h.threat.member, h.attack, m, t) }
        }

        fun setsMode(m: Member): Boolean = when (plan) {
            SpeedPlan.TRICK_ROOM -> Role.TRICK_ROOM in m.roles
            SpeedPlan.TAILWIND, SpeedPlan.FAST -> Role.TAILWIND in m.roles
            else -> Role.TRICK_ROOM in m.roles || Role.TAILWIND in m.roles
        }

        fun supports(m: Member): Boolean = supportJobs(m).isNotEmpty()

        /** Support jobs [m] brings that the team has none of yet: Fake Out, Intimidate, Parting Shot, screens, redirection. */
        fun supportJobs(m: Member): List<String> = buildList {
            if (Role.FAKE_OUT in m.roles && others.none { Role.FAKE_OUT in it.roles }) add("Fake Out")
            if (Role.INTIMIDATE in m.roles && others.none { Role.INTIMIDATE in it.roles }) add("Intimidate")
            if (PARTING_SHOT in m.moveIds && others.none { PARTING_SHOT in it.moveIds }) add("Parting Shot")
            if (m.moveIds.any { it in SCREEN_MOVES } && others.none { o -> o.moveIds.any { it in SCREEN_MOVES } }) add("screens")
            if (Role.REDIRECTION in m.roles && others.none { Role.REDIRECTION in it.roles }) add("redirection")
        }

        /** The report for the team with [m], with duels, cached per pick. */
        private val reports = HashMap<TeamSlot, SwitchInReport>()
        fun report(m: Member): SwitchInReport = reports.getOrPut(m.slot) { model.report(others + m, threats) }

        /** The anchor's weak-spot cases in the team with [m]: the attacks of its weak types that 2HKO it. */
        fun weakCases(m: Member): List<SwitchCase> =
            report(m).cases.filter { it.threatened.slot == anchor.slot && typeOf(it) in weakTypes }

        fun pivotOf(c: SwitchCase, m: Member): Pivot? = c.pivots.firstOrNull { it.member.slot == m.slot }

        fun loop(m: Member): SwitchLoop? = switchLoops(report(m)).firstOrNull { l ->
            (l.a.slot == anchor.slot && l.b.slot == m.slot) || (l.b.slot == anchor.slot && l.a.slot == m.slot)
        }

        /** The lane's order, biggest first, compared element by element. */
        fun key(lane: GuidedLane, m: Member): List<Double> = when (lane) {
            GuidedLane.SWITCH_IN -> {
                val cs = weakCases(m)
                val total = cs.sumOf { it.threat.weight }.takeIf { it > 0 } ?: 1.0
                val types = weakTypes.count { t -> cs.filter { typeOf(it) == t }.let { l -> l.isNotEmpty() && l.all { pivotOf(it, m) != null } } }
                val share = cs.sumOf { c -> pivotOf(c, m)?.let { p -> c.threat.weight * if (p.safety == SwitchSafety.SAFE) CASE_SAFE else CASE_ONCE } ?: 0.0 } / total
                val beats = cs.count { c -> pivotOf(c, m)?.beats != null }
                listOf(types.toDouble(), bucket(share), minOf(beats, 3).toDouble(), if (loop(m) != null) 1.0 else 0.0, if (keepsGuidedPlan(m, plan)) 1.0 else 0.0)
            }
            GuidedLane.PULL_AWAY -> {
                val t = terrain(m)
                val drawn = attacks.filter { h -> !h.spread && model.redirects(h.threat.member, h.attack, m, t) }
                // A redirector that takes more than half from what it draws lasts one turn: it counts half.
                val value = drawn.distinctBy { it.threat }.sumOf { h -> h.threat.weight * if (model.hit(h.threat.member, m, h.attack).top > HALF) 0.5 else 1.0 }
                listOf(bucket(value), if (keepsGuidedPlan(m, plan)) 1.0 else 0.0)
            }
            GuidedLane.SPEED -> listOf(if (guard(m) != null) 1.0 else 0.0, if (keepsGuidedPlan(m, plan)) 1.0 else 0.0)
            GuidedLane.SUPPORT -> listOf(supportJobs(m).size.toDouble(), if (keepsGuidedPlan(m, plan)) 1.0 else 0.0)
            GuidedLane.FILL -> {
                val t = terrain(m)
                val answered = gaps.filter { answerHit(model, m, it.foe) != null }.sumOf { it.weight }
                val pivots = holes.filter { c -> c.threatened.slot != m.slot && model.safety(c.threat, c.attack, m, t) != SwitchSafety.UNSAFE }.distinctBy { it.threat to it.attack.id }.sumOf { it.threat.weight }
                listOf(bucket(answered * 2 + pivots), if (keepsGuidedPlan(m, plan)) 1.0 else 0.0)
            }
        }

        private fun typeOf(c: SwitchCase) = attackType(c.threat.member, c.threatened, c.attack)

        /** What keeps [m]'s mode move from being stopped: a priority blocker, Psychic Terrain, or its own Follow Me / Rage Powder. */
        fun guard(m: Member): String? = when {
            m.ability in PRIORITY_BLOCKERS -> "${abilityName(m)}: Fake Out and priority can't stop its ${modeName(m)}"
            m.ability == "psychicsurge" -> "Psychic Surge: Psychic Terrain stops Fake Out and priority on grounded partners"
            m.ability == "prankster" && Role.TAILWIND in m.roles -> "Prankster: its Tailwind goes first"
            else -> null
        }

        private fun abilityName(m: Member) = m.ability?.let { data.abilitiesById[it]?.name } ?: ""
        private fun modeName(m: Member) = if (Role.TRICK_ROOM in m.roles) "Trick Room" else "Tailwind"

        /** Three battle-term lines at most, never a type count. */
        fun reasons(lane: GuidedLane, m: Member): List<Reason> {
            val ms = others + m
            val i = ms.lastIndex
            val base = pickReasons(b, ms, i, report(m))
            val job = base.firstOrNull { it.key == "pick:job" }
            val lines = when (lane) {
                GuidedLane.SWITCH_IN -> {
                    val cs = weakCases(m)
                    val best = weakTypes.mapNotNull { t ->
                        cs.filter { typeOf(it) == t }.mapNotNull { c -> pivotOf(c, m)?.let { c to it } }
                            .maxWithOrNull(compareBy<Pair<SwitchCase, Pivot>>({ if (it.second.safety == SwitchSafety.SAFE) 1 else 0 }, { if (it.second.beats != null) 1 else 0 }, { it.first.threat.weight }))
                    }.map { (c, p) -> Reason("guided:switch:${c.threat.member.id}:${c.attack.id}", "Switches into ${switchAttackName(c)}: ${pivotPhrase(data, p).removePrefix(m.name).trimStart()}", 0.0, Tone.GOOD) }
                    val loopLine = loop(m)?.let { Reason("guided:loop", switchLoopLine(it) + ": " + loopBack(it, m), 0.0, Tone.GOOD) }
                    val cost = weatherCost(m)?.let { Reason("guided:weather", it, 0.0, Tone.WARN) }
                    listOfNotNull(best.firstOrNull(), cost, loopLine) + best.drop(1) + listOfNotNull(job)
                }
                GuidedLane.PULL_AWAY -> {
                    val t = terrain(m)
                    val drawn = attacks.filter { h -> !h.spread && model.redirects(h.threat.member, h.attack, m, t) }.sortedByDescending { it.threat.weight }
                    val how = m.moves.firstOrNull { it.id in REDIRECT_MOVES }?.name ?: m.ability?.let { data.abilitiesById[it]?.name } ?: "redirection"
                    val head = drawn.take(2).joinToString(" and ") { "${it.threat.member.name}'s ${typedMoveName(it.threat.member.ability, it.attack)}" }
                    val taken = drawn.firstOrNull()?.let { h -> model.hit(h.threat.member, m, h.attack).let { if (it.immunity != null) "immune" else "takes ${it.top.toInt()}%" } }
                    val draw = Reason("guided:draw", "Draws $head away from ${anchor.name} with $how" + (taken?.let { " ($it)" } ?: ""), 0.0, Tone.GOOD)
                    val spread = attacks.filter { it.spread }.maxByOrNull { it.threat.weight }?.let { h ->
                        val wide = "wideguard" in m.moveIds
                        Reason("guided:spread", if (wide) "Wide Guard stops spread hits like ${h.threat.member.name}'s ${typedMoveName(h.threat.member.ability, h.attack)}"
                        else "Spread hits still land: ${h.threat.member.name}'s ${typedMoveName(h.threat.member.ability, h.attack)} can't be redirected", 0.0, if (wide) Tone.GOOD else Tone.WARN)
                    }
                    listOfNotNull(draw, spread, job)
                }
                GuidedLane.SPEED -> listOfNotNull(job, guard(m)?.let { Reason("guided:guard", it, 0.0, Tone.GOOD) }) + base.filter { it.key != "pick:job" }
                GuidedLane.SUPPORT -> listOfNotNull(job, supportLine(m)) + base.filter { it.key != "pick:job" }
                GuidedLane.FILL -> {
                    val answered = gaps.mapNotNull { g -> answerHit(model, m, g.foe)?.let { g.foe to it } }.take(2)
                    val adds = answered.takeIf { it.isNotEmpty() }?.let { l ->
                        Reason("guided:answer", "Adds a hit on " + l.joinToString("; ") { (foe, h) -> "${foe.name}: ${answerWith(h)}" }, 0.0, Tone.GOOD)
                    }
                    listOfNotNull(adds, job) + base.filter { it.key != "pick:job" }
                }
            }
            val clean = lines.filterNot { isChecklistReason(it.text) }.distinctBy { it.text }
            // A pick against the plan always says why it is still here.
            if (!guidedSpeedMisfit(m, plan)) return clean.take(PICK_LINES)
            return clean.take(PICK_LINES - 1) + Reason("guided:speed", guidedSpeedLine(plan), 0.0, Tone.INFO)
        }

        /** "Camerupt takes Raichu's Thunderbolt: immune (Ground)": the way back to the anchor. */
        private fun loopBack(l: SwitchLoop, m: Member): String {
            val back = if (l.a.slot == anchor.slot) l.intoB else l.intoA
            val p = back.pivots.first { it.member.slot == anchor.slot }
            val what = if (p.immunity != null) "immune (${immunityName(data, p.immunity)})" else "takes ${p.taken.toInt()}%"
            return "${anchor.name} comes back on ${switchAttackName(back)}, $what"
        }

        private fun supportLine(m: Member): Reason? {
            val jobs = supportJobs(m)
            val tr = plan == SpeedPlan.TRICK_ROOM
            val text = when {
                "Fake Out" in jobs && tr -> "Fake Out buys the turn Trick Room goes up"
                "Fake Out" in jobs -> "Fake Out buys a free turn for ${anchor.name}"
                "Intimidate" in jobs && physicalFeared -> "Intimidate softens the physical hits ${anchor.name} fears"
                "Intimidate" in jobs -> "Intimidate cuts physical attackers on switch-in"
                "Parting Shot" in jobs -> "Parting Shot lowers a foe's attacks and brings ${anchor.name} in safely"
                "screens" in jobs -> "${m.moves.filter { it.id in SCREEN_MOVES }.joinToString(" and ") { it.name }} cut the hits on ${anchor.name}"
                "redirection" in jobs -> "Its redirection keeps attacks off ${anchor.name}"
                else -> return null
            }
            return Reason("guided:support", text, 0.0, Tone.GOOD)
        }

        /** The anchor's heaviest weak-spot attack is physical. */
        private val physicalFeared: Boolean get() = attacks.maxByOrNull { it.threat.weight }?.attack?.category == "Physical"
    }
}

/** [x] rounded to tenths, so close shares tie and the next key decides. */
private fun bucket(x: Double): Double = Math.round(x * 10) / 10.0

/** Element-by-element order of two keys (a missing element counts as 0). */
private fun compareKeys(a: List<Double>, b: List<Double>): Int {
    for (i in 0 until maxOf(a.size, b.size)) {
        val c = (a.getOrElse(i) { 0.0 }).compareTo(b.getOrElse(i) { 0.0 })
        if (c != 0) return c
    }
    return 0
}
