package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.ignoresRedirection
import app.pokihelp.core.domain.damage.powderBlock
import app.pokihelp.core.domain.damage.redirectMiss
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import kotlin.math.roundToInt

/** What the rest of the team has and lacks, from the other filled slots (spec 5.6). */
class TeamNeeds(val others: List<Member>, threats: List<Member>, private val chartTypes: (String, List<String>) -> Double) {
    /** The first other member a [type] move can't hurt: the type chart gives 0, or its ability takes nothing (Telepathy: every type). */
    fun immuneAlly(type: String): Member? = others.firstOrNull { chartTypes(type, it.types) == 0.0 || AbilityEffects.partnerImmuneTo(it.ability, type) }

    val speedControl = others.any { m -> m.speedSources.any { !it.item } }
    val trSetter = others.any { Role.TRICK_ROOM in it.roles }
    val tailwindOrTrSetter = others.any { Role.TRICK_ROOM in it.roles || Role.TAILWIND in it.roles }
    val slowOthers = others.count { it.slow }
    val fakeOut = others.any { Role.FAKE_OUT in it.roles }
    val redirection = others.any { Role.REDIRECTION in it.roles }
    val intimidate = others.any { Role.INTIMIDATE in it.roles }
    /** A teammate held back by its ability (Slow Start, Truant) that no other teammate lifts yet ([ENABLER_MOVES]), or null. */
    val liftFor: Member? = others.firstOrNull { it.drawback?.liftable == true }?.takeIf { others.none { o -> o.enabler != null } }
    val setters: Set<FieldKind> = others.flatMapTo(HashSet()) { it.sets.keys }
    val abilitySetters: Set<FieldKind> = others.mapNotNullTo(HashSet()) { FIELD_SETTER_ABILITIES[it.ability] }
    val fieldUsers: Map<FieldKind, List<Member>> = FieldKind.entries.associateWith { f -> others.filter { (it.uses[f] ?: 0.0) > 0 } }
    /** Types nothing on the rest of the team hits super-effectively (all types when nobody attacks yet). */
    val gapTypes: List<String> = ALL_TYPES.filter { t -> others.none { m -> m.coverage.any { chartTypes(it.type, listOf(t)) > 1.0 } } }
    val gapMask: Int = gapTypes.fold(0) { m, t -> m or (1 shl ALL_TYPES.indexOf(t)) }
    val frailAttackers = others.count { it.frail && !it.support }
    val physicalThreats = threats.count { it.physical }
    val spreadThreats = threats.count { it.spreadMoves.isNotEmpty() }
}

/** One chosen move with its utility (0-100) and why; [parts]: the points each piece added (filled when explained). */
data class Pick(val move: Move, val value: Double, val reasons: List<Reason>, val parts: List<ScorePart> = emptyList())

/** A full proposed build: the slot (item untouched) and the reasons behind each piece. */
data class Proposal(
    val slot: TeamSlot,
    val picks: List<Pick>,
    val abilityReasons: List<Reason>,
    val natureReasons: List<Reason>,
    val spReasons: List<Reason>,
    val speedTarget: SpeedTarget?,
)

/**
 * Proposed builds (spec 5.6): greedy moves by utility, then ability, nature and Stat Points for the team's needs. [usageFor]:
 * what players run on a species; a move players run scores higher.
 */
class BuildAdvisor(
    private val data: GameData, private val doubles: Boolean, private val threats: List<Member>, private val threatTag: String = "Sample",
    private val usageFor: (String) -> SlotUsage? = NoUsage,
    /** Moves never proposed. */
    private val bans: Bans = Bans.NONE,
) {
    private val chart = data.typeChart
    private fun mult(type: String, defending: List<String>) = multiplier(chart, type, defending)
    private val typeIdx = ALL_TYPES.withIndex().associate { it.value to it.index }
    /** Single-type chart and each threat's multipliers by attacking type index: move choice checks these thousands of times. */
    private val single = Array(ALL_TYPES.size) { a -> DoubleArray(ALL_TYPES.size) { d -> mult(ALL_TYPES[a], listOf(ALL_TYPES[d])) } }
    private val threatTakes = threats.map { t -> DoubleArray(ALL_TYPES.size) { a -> mult(ALL_TYPES[a], t.types) } }
    /** Bit masks by attacking type: defending single types (bit d) and scored threats (bit k) it hits super-effectively. */
    private val typeSe = IntArray(ALL_TYPES.size) { a -> (0 until ALL_TYPES.size).fold(0) { m, d -> if (single[a][d] > 1.0) m or (1 shl d) else m } }
    private val threatSe = IntArray(ALL_TYPES.size) { a -> threats.indices.fold(0) { m, k -> if (threatTakes[k][a] > 1.0) m or (1 shl k) else m } }
    private fun typeSeOf(type: String) = typeIdx[type]?.let { typeSe[it] } ?: 0
    private fun threatSeOf(type: String) = typeIdx[type]?.let { threatSe[it] } ?: 0
    /** Damaging moves that the status table also values (5.6): the higher of the two counts. */
    private val tableDamaging = setOf(FAKE_OUT, "icywind", "electroweb", "nuzzle", "snarl", "clearsmog", "pollenpuff")
    fun needs(others: List<Member>) = TeamNeeds(others, threats, ::mult)

    private fun Move.isAttack() = category != "Status" && id != FAKE_OUT && (power > 0 || id in VARIABLE_POWER)

    /**
     * What players run on [slot]: its battle form's own row (a Mega's), else its species' row; null with neither. A Mega read
     * from its base row loses the row's abilities: they are the base form's, not the Mega's, so they can't gate its moves.
     */
    internal fun usageOf(slot: TeamSlot): SlotUsage? {
        val form = battleSpecies(data, slot)
        form?.let { usageFor(it.id) }?.let { return it }
        val base = usageFor(slot.speciesId!!) ?: return null
        return if (form?.isMega == true && form.id != slot.speciesId) base.copy(abilities = emptyList()) else base
    }

    /**
     * Moves worth considering: learnable, in the data, never recharge, one-hit KO or fixed-damage moves, nor a move that locks its user in
     * unless half its players run it ([misplacedMove]), nor one that often fails ([UNRELIABLE_MOVES]) unless players run it, nor one the user blocked.
     */
    fun learnable(species: Species): List<Move> = species.learnset.mapNotNull(data.movesById::get).filter {
        it.id !in NEVER_SUGGESTED && it.id !in bans.moves && (it.category == "Status" || it.power > 0 || it.id in VARIABLE_POWER) &&
            (it.id !in LOCK_MOVES || !misplacedMove(it.id, playedShare(species, it.id), null, null)) &&
            (it.id !in UNRELIABLE_MOVES || playedShare(species, it.id) >= USAGE_JUSTIFIES)
    }.sortedBy { it.id }

    /** The highest share of sets [moveId] is on, over [species]' own usage row and its Megas'. */
    private fun playedShare(species: Species, moveId: String): Double =
        (listOf(species) + data.species.filter { it.isMega && it.baseSpecies == species.id }).maxOf { usageFor(it.id).moveShares[moveId] ?: 0.0 }

    /** Proposes moves, ability, nature and SP for [slot]'s species among [others]; the item stays as it is. */
    fun propose(slot: TeamSlot, others: List<Member>, needs: TeamNeeds = needs(others)): Proposal {
        val species = data.speciesById.getValue(slot.speciesId!!)
        val form = battleSpecies(data, slot)!!
        val moves = learnable(species)
        val firstAbility = chooseAbility(species, form, moves.mapTo(HashSet()) { it.id }, needs, slot).first
        val trTeam = trTeam(form, needs)
        // A Mega holder battles with the Mega's ability, not the one chooseAbility keeps on the slot.
        val picks = pickMoves(form, battleAbility(slot.copy(ability = firstAbility), form), moves, needs, trTeam, current = slot.moves.filterNotNullTo(HashSet()), usage = usageOf(slot))
        return completeBuild(slot, picks.map { it.move }, needs).copy(picks = picks)
    }

    /**
     * Ability, nature and SP for exactly [moves] on [slot] (the set the user ends up with, not the raw proposal), by the slot's
     * roles ([realRoles]). A slow member is a Trick Room member only when someone sets Trick Room: a teammate, or this slot.
     */
    fun completeBuild(slot: TeamSlot, moves: List<Move>, needs: TeamNeeds): Proposal {
        val species = data.speciesById.getValue(slot.speciesId!!)
        val form = battleSpecies(data, slot)!!
        val (ability, abilityReasons) = chooseAbility(species, form, moves.mapTo(HashSet()) { it.id }, needs, slot)
        val attacks = moves.filter { it.isAttack() }
        val usage = usageOf(slot)
        val roles = realRoles(moves, form, usage)
        val trMember = trTeamBy(roles, needs) && form.baseStats.spe <= SLOW_BASE_SPEED
        val (nature, natureReasons) = chooseNature(form, moves, attacks, roles, trMember, needs, usage)
        val (sp, spReasons, target) = chooseSp(form, nature, attacks, roles, trMember, needs, usage)
        val built = slot.copy(ability = ability, nature = nature, sp = sp, moves = List(4) { moves.getOrNull(it)?.id })
        // The set-sense check has the last word (SetSense.kt); a part it changes says why in place of its old reasons.
        val sound = repairSet(data, built, SetContext(keepItem = true))
        val natureLines = if (sound.nature == nature) natureReasons else listOf(Reason("nature", "${sound.nature.displayName}: matches the attacks it runs", 0.0, Tone.GOOD))
        val spLines = if (sound.sp == sp) spReasons else listOf(Reason("sp:sense", "Stat Points go where its moves use them", 0.0, Tone.GOOD)) + spReasons.filter { it.key == "sp:speed" && sound.sp.spe == sp.spe }
        return Proposal(sound, moves.map { Pick(it, 0.0, emptyList()) }, abilityReasons, natureLines, spLines, target?.takeIf { sound.sp.spe == sp.spe && (sound.nature.plus == Stat.SPE) == (nature.plus == Stat.SPE) })
    }

    /** A team that sets Trick Room: a teammate, or this slot ([roles] read from its moves). Slow teammates alone set nothing. */
    private fun trTeamBy(roles: Set<SlotRole>, needs: TeamNeeds) = needs.trSetter || SlotRole.TRICK_ROOM_SETTER in roles

    /**
     * [roleOf] read from the slot's own [moves]. Usage fills the set only when it has none: a short set that lacks Trick Room is
     * no setter just because most players run it there.
     */
    private fun realRoles(moves: List<Move>, form: Species, usage: SlotUsage?) = roleOf(moves, form, usage.takeIf { moves.isEmpty() }, doubles)

    /**
     * The slot sets Trick Room with one of its own [moves]; usage never counts. Move scoring reads this, so an empty set does not
     * borrow Trick Room while Trick Room and Tailwind are scored for it (0.18.0 B3); only [completeBuild] borrows, for nature and SP.
     */
    private fun setsTrickRoom(moves: List<Move>, form: Species) = SlotRole.TRICK_ROOM_SETTER in roleOf(moves, form, null, doubles)

    /** A team that plays under Trick Room: a teammate sets it, or two or more slow members with this one. */
    private fun trTeam(form: Species, needs: TeamNeeds) = needs.trSetter || needs.slowOthers + (if (form.baseStats.spe <= SLOW_BASE_SPEED) 1 else 0) >= 2

    /** Most threats outspeed this form even at full Speed SP: priority is worth more. */
    private fun slowerThanThreats(form: Species): Boolean {
        val speed32 = statsAt50(form.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.SERIOUS, data.rules.maxSpPerStat).spe
        return threats.count { it.speed > speed32 } * 2 > threats.size
    }

    /**
     * [slot] with the move places in [places] filled around the moves it keeps, by the same greedy picks as [propose]: an owned
     * build that lost a move it can't learn gets a fourth move again. Its other choices stay as they are.
     */
    fun fillMoves(slot: TeamSlot, places: List<Int>, others: List<Member> = emptyList()): TeamSlot {
        if (places.isEmpty()) return slot
        val species = data.speciesById.getValue(slot.speciesId!!)
        val form = battleSpecies(data, slot)!!
        val kept = slot.moves.mapNotNull { it?.let(data.movesById::get) }
        val needs = needs(others)
        val usage = usageOf(slot)
        // Move value keeps propose's slow-team reading of Trick Room; the slot's own Trick Room counts too.
        val trTeam = trTeam(form, needs) || setsTrickRoom(kept, form)
        val added = pickMoves(form, battleAbility(slot, form), learnable(species), needs, trTeam, kept, usage = usage).drop(kept.size).map { it.move.id }
        val moves = slot.moves.toMutableList()
        places.zip(added).forEach { (i, id) -> moves[i] = id }
        return slot.copy(moves = moves)
    }

    /**
     * Greedy: four picks, each re-scored against the picks so far; at least 2 attacks (1 for a support). [start]: moves already
     * chosen. [current]: the move ids on the slot now (its own Trick Room is worth keeping). [usage]: what players run on it.
     */
    fun pickMoves(form: Species, ability: String?, moves: List<Move>, needs: TeamNeeds, trTeam: Boolean, start: List<Move> = emptyList(), current: Set<String> = emptySet(), usage: SlotUsage? = null): List<Pick> {
        val picks = ArrayList<Pick>(4)
        val speed32 = statsAt50(form.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.SERIOUS, data.rules.maxSpPerStat).spe
        val slower = threats.count { it.speed > speed32 } * 2 > threats.size
        // Electro Shot beside a full team without rain is out ([misplacedMove]); with places still open the rain may come.
        val rain = when {
            FieldKind.RAIN in needs.setters || FIELD_SETTER_ABILITIES[ability] == FieldKind.RAIN -> true
            needs.others.size >= TEAM_SIZE - 1 -> false
            else -> null
        }
        start.forEach { picks += utility(it, picks, form, ability, needs, trTeam, slower, current = current, usage = usage) }
        repeat(4 - picks.size) {
            val support = roleOf(picks.map { it.move }, form, usage, doubles).any { it in BULKY_ROLES }
            val mustAttack = (if (support) 1 else 2) - picks.count { it.move.isAttack() } >= 4 - picks.size
            val best = moves.asSequence().filter { m -> picks.none { it.move.id == m.id } && (!mustAttack || m.isAttack()) && !misplacedMove(m.id, 1.0, rain, null) }
                .map { utility(it, picks, form, ability, needs, trTeam, slower, explain = false, current, usage) }.filter { it.value > 0 }
                .minWithOrNull(compareBy<Pick>({ -it.value }, { it.move.id })) ?: return picks
            picks += utility(best.move, picks, form, ability, needs, trTeam, slower, current = current, usage = usage)
        }
        return picks
    }

    /**
     * A move's utility against [picks] (spec 5.6); status moves from the table, damaging ones from power and team fit. With
     * [usage] listing the move, its share of sets adds [USAGE_WEIGHT] points; a status move the table doesn't list takes its
     * whole value from that share. Without, or when [ability] is not one players run ([usageFits]), this is the fixed scorer.
     */
    fun utility(move: Move, picks: List<Pick>, form: Species, ability: String?, needs: TeamNeeds, trTeam: Boolean, slower: Boolean, explain: Boolean = true, current: Set<String> = emptySet(), usage: SlotUsage? = null): Pick {
        val share = usage?.takeIf { usageFits(it, ability) }?.moves?.firstOrNull { it.first.id == move.id }?.second
        val table = if (move.category == "Status" || move.id in tableDamaging) statusValue(move, picks, form, needs, trTeam, current, ability) else null
        if (move.category == "Status" || move.id == FAKE_OUT) {
            if (table == null) {
                // Protect moves are always in the table: null there means a second one, a clash like a 0, so usage can't lift it.
                if (share == null || move.id in PROTECT_MOVES) return Pick(move, 5.0, listOf(reason(move, "Support move")), if (explain) listOf(ScorePart(ScoreKind.ROLE, 5.0, "Support move")) else emptyList())
                val points = UNLISTED_STATUS_FROM_USAGE * share
                return Pick(move, points, listOf(usageReason(move, share, points)), if (explain) listOf(usagePart(share, points)) else emptyList())
            }
            // A table value of 0 is a clash (Tailwind under Trick Room, setup with nothing to boost): usage never lifts it.
            val picked = if (table.value == 0.0) table.asRole(explain) else withUsage(table.asRole(explain), share, explain)
            return if (explain) picked.copy(reasons = picked.reasons + mechanicWarnings(move, ability)) else picked
        }
        val dmg = damageUtility(move, picks, form, ability, needs, slower, explain)
        return withUsage(if (table != null && table.value > dmg.value) table.asRole(explain) else dmg, share, explain)
    }

    /** A status-table pick's one score part: its job, worth the whole table value. */
    private fun Pick.asRole(explain: Boolean): Pick {
        val text = reasons.firstOrNull()?.text?.takeIf { it.isNotBlank() }
        return if (!explain || text == null) this else copy(parts = listOf(ScorePart(ScoreKind.ROLE, value, text)))
    }

    /**
     * The row's moves fit a slot whose battle [ability] players run on at least [USAGE_MIN_ABILITY_SHARE] of sets, or any slot
     * when the row has no ability data. Weather Ball on 89% of Pelipper sets is Drizzle's move, not Keen Eye's.
     */
    private fun usageFits(usage: SlotUsage, ability: String?): Boolean =
        usage.abilities.isEmpty() || usage.abilities.any { it.first.id == ability && it.second >= USAGE_MIN_ABILITY_SHARE }

    /** [pick] plus [USAGE_WEIGHT] points per share of sets, or [pick] as it is when the usage doesn't list the move. */
    private fun withUsage(pick: Pick, share: Double?, explain: Boolean): Pick {
        if (share == null) return pick
        val points = USAGE_WEIGHT * share
        if (!explain) return Pick(pick.move, pick.value + points, pick.reasons)
        return Pick(pick.move, pick.value + points, pick.reasons + usageReason(pick.move, share, points), pick.parts + usagePart(share, points))
    }

    private fun usageReason(move: Move, share: Double, points: Double) =
        Reason("usage:${move.id}", "On ${Math.round(share * 100)}% of sets", points, Tone.GOOD)

    private fun usagePart(share: Double, points: Double) = ScorePart(ScoreKind.USAGE, points, "On ${Math.round(share * 100)}% of sets")

    private fun reason(move: Move, text: String) = Reason("move:${move.id}", text, 0.0, Tone.GOOD)

    /** Mean base Attack of the scored threats: the Attack Foul Play borrows (spec A 3). */
    private val threatAtk: Double = if (threats.isEmpty()) FOUL_PLAY_TYPICAL_ATK.toDouble() else threats.map { it.form.baseStats.atk }.average()

    /**
     * A damaging move's utility. The type after the ability (-ate, Normalize, Liquid Voice) drives STAB, coverage and the
     * same-type check; the ability's power rule from [AbilityEffects] multiplies the power. Huge Power and Pure Power double
     * Foul Play and Body Press too, as in the calc (Damage.kt: the Attack modifiers follow the move's category).
     */
    fun damageUtility(move: Move, picks: List<Pick>, form: Species, ability: String?, needs: TeamNeeds, slower: Boolean, explain: Boolean = true): Pick {
        val b = form.baseStats
        val type = AbilityEffects.typeAfterAbility(ability, move)
        val abilityMult = AbilityEffects.powerMultiplier(ability, move, form)
        val power = (if (move.power <= 0) VARIABLE_POWER_VALUE else if (move.id in MULTI_HIT) defaultHitsPower(move) else move.power) * abilityMult
        val stab = type in form.types
        val stabMod = if (stab) 1.5 else 1.0
        val best = maxOf(b.atk, b.spa, 1)
        val fit = when {
            move.id in TARGET_ATTACK -> minOf(1.0, threatAtk / best)
            move.id in DEF_AS_ATTACK -> b.def.toDouble() / best
            move.category == "Physical" -> b.atk.toDouble() / best
            else -> b.spa.toDouble() / best
        }
        val grounded = "Flying" !in form.types && ability != "levitate"
        // Checked only for the terrain moves: move choice calls this thousands of times.
        val terrain = if (move.id !in TERRAIN_MOVES) null
        else terrainBoost(move, needs.setters + (FIELD_SETTER_ABILITIES[ability]?.let(::setOf) ?: emptySet()), grounded)
        val immune = if (doubles && move.target == "allAdjacent") needs.immuneAlly(type) else null
        val spreadText = when {
            !doubles -> ""
            move.target == "allAdjacentFoes" -> ", hits both foes"
            move.target == "allAdjacent" -> if (immune != null) ", hits both foes; ${immune.name} is immune" else ", also hits your partner"
            else -> ""
        }
        val spreadMod = when {
            !doubles -> 1.0
            move.target == "allAdjacentFoes" || immune != null || terrain?.second == true -> 1.15
            move.target == "allAdjacent" -> ALLY_HIT_FACTOR
            else -> 1.0
        }
        val recoil = move.recoil && ability != "rockhead"
        val eff = power * stabMod * (move.accuracy ?: 100) / 100.0 * fit * spreadMod *
            (if (recoil) RECOIL_FACTOR else 1.0) * (terrain?.first ?: 1.0)
        var u = minOf(90.0, 0.45 * eff)
        val texts = if (explain) mutableListOf((if (stab) "STAB $type" else "$type coverage") + spreadText) else null
        val parts = if (explain) mutableListOf<ScorePart>() else null
        if (parts != null) {
            // The base value without the ability's boost; the boost is its own part.
            val plain = if (abilityMult > 0) minOf(90.0, 0.45 * eff / abilityMult) else u
            parts += ScorePart(if (stab) ScoreKind.STAB else ScoreKind.COVERAGE, plain, if (stab) "STAB" else "$type coverage")
            if (u - plain >= 0.5) parts += ScorePart(ScoreKind.ABILITY, u - plain, AbilityEffects.boostLabel(ability, move) ?: (data.abilitiesById[ability]?.name ?: ability.orEmpty()))
        }
        if (texts != null) {
            AbilityEffects.boostLabel(ability, move)?.let(texts::add)
            if (recoil) texts.add("Recoil: hurts itself")
            if (terrain != null) {
                val effect = if (terrain.first == 2.0) "double power" else "×${terrain.first}"
                val both = if (terrain.second && doubles) ", hits both foes" else ""
                texts.add("Your team's ${TERRAIN_MOVES.getValue(move.id).label}: $effect$both")
            }
        }
        var earlierTypes = 0
        var earlierThreats = 0
        var sameType = false
        for (p in picks) if (p.move.category != "Status") {
            val pType = AbilityEffects.typeAfterAbility(ability, p.move)
            earlierTypes = earlierTypes or typeSeOf(pType)
            earlierThreats = earlierThreats or threatSeOf(pType)
            if (pType == type) sameType = true
        }
        val gaps = typeSeOf(type) and needs.gapMask and earlierTypes.inv()
        if (gaps != 0) {
            val points = minOf(18.0, 6.0 * Integer.bitCount(gaps))
            u += points
            if (texts != null) {
                val covers = "Covers ${ALL_TYPES.indices.filter { gaps and (1 shl it) != 0 }.take(3).joinToString(" and ") { ALL_TYPES[it] }}"
                texts.add("$covers, your team's gaps")
                parts?.add(ScorePart(ScoreKind.COVERAGE, points, covers))
            }
        }
        val hit = threatSeOf(type) and earlierThreats.inv()
        if (hit != 0) {
            val points = minOf(12.0, 4.0 * Integer.bitCount(hit))
            u += points
            if (texts != null) {
                val names = threats.indices.filter { hit and (1 shl it) != 0 }.take(2).joinToString(" and ") { threats[it].name }
                texts.add("Hits $names ($threatTag) super-effectively")
                parts?.add(ScorePart(ScoreKind.COVERAGE, points, "Hits $names"))
            }
        }
        val warns = ArrayList<Reason>()
        if (effectivePriority(move, ability, 100.0, Terrain.NONE) > 0 && slower) {
            // Your own Psychic Terrain stops priority on grounded foes; a common foe's Armor Tail and the like is said, not scored.
            if (ownPsychicTerrain(needs, ability)) { if (explain) warns += warn(move, "Your Psychic Terrain stops it on grounded foes") }
            else { u += 8; texts?.add("Priority: hits before faster foes"); parts?.add(ScorePart(ScoreKind.ROLE, 8.0, "Priority")) }
            if (explain) guardWarning(move, ability)?.let { warns += it }
        }
        if (explain && move.id in NEEDS_FOE_ATTACK) warns += warn(move, "Fails if the foe uses a status move or Protect")
        if (move.id in PIVOT_MOVES) { u += 10; texts?.add("Switches out after the hit"); parts?.add(ScorePart(ScoreKind.ROLE, 10.0, "Switches out")) }
        if (sameType) u -= 35
        val charged = WEATHER_CHARGE_MOVES[move.id]?.let { it in needs.setters || FIELD_SETTER_ABILITIES[ability] == it } == true
        if ((move.id in AWKWARD_MOVES && !charged) || move.priority < 0) u -= AWKWARD_PENALTY
        return Pick(move, u, (texts?.map { reason(move, it) } ?: emptyList()) + warns, parts ?: emptyList())
    }

    /** Psychic Surge on a teammate or on [ability] itself: Psychic Terrain is up on turn 1. */
    private fun ownPsychicTerrain(needs: TeamNeeds, ability: String?) =
        FieldKind.PSYCHIC in needs.abilitySetters || FIELD_SETTER_ABILITIES[ability] == FieldKind.PSYCHIC

    /** The first scored foe whose Armor Tail, Queenly Majesty or Dazzling blocks priority (none for a Mold Breaker [ability]). */
    private val guardFoe: Member? = threats.firstOrNull { it.ability in PRIORITY_BLOCKERS }

    /** "Farigiraf's Armor Tail blocks it" and the threat list's tag: a priority [move] a common foe stops; null when none does. */
    private fun guardWarning(move: Move, ability: String?): Reason? = guardFoe?.takeIf { ability !in MOLD_BREAKERS }?.let { g ->
        warn(move, "${g.name}'s ${data.abilitiesById[g.ability]?.name ?: g.ability} blocks it ($threatTag)")
    }

    private fun warn(move: Move, text: String) = Reason("move:${move.id}", text, 0.0, Tone.WARN)

    /**
     * Common foes a status [move] from an [ability] user does nothing to, said and not scored: Good as Gold ([goodAsGoldBlocks]),
     * powder and spore moves on Grass types, Overcoat and Safety Goggles ([powderBlock]), and Follow Me or Rage Powder that
     * Stalwart, Propeller Tail and Snipe Shot ignore ([redirectMiss], [ignoresRedirection]).
     */
    private fun mechanicWarnings(move: Move, ability: String?): List<Reason> = buildList {
        fun names(ms: List<Member>) = ms.take(2).joinToString(" and ") { it.name }
        threats.firstOrNull { goodAsGoldBlocks(move, it.ability, ability) }?.let { add(warn(move, "${it.name}'s Good as Gold blocks it ($threatTag)")) }
        if (move.id in REDIRECT_MOVES) {
            val miss = threats.filter { t -> redirectMiss(move, t.types, t.ability, t.slot.item) != null || t.moves.any { ignoresRedirection(it, null) } }
            if (miss.isNotEmpty()) add(warn(move, "${names(miss)} can't be pulled by it ($threatTag)"))
        } else if (move.category == "Status") {
            val immune = threats.filter { powderBlock(move, it.types, it.ability, it.slot.item, ability) != null }
            if (immune.isNotEmpty()) add(warn(move, "Does nothing to ${names(immune)} ($threatTag): Grass types, Overcoat and Safety Goggles ignore powder"))
        }
    }

    /** Spec 5.6 status table, Doubles / Singles; null for moves it does not list. */
    private fun statusValue(move: Move, picks: List<Pick>, form: Species, needs: TeamNeeds, trTeam: Boolean, current: Set<String>, ability: String? = null): Pick? {
        val ids = picks.map { it.move.id }
        fun v(d: Double, s: Double, text: String) = Pick(move, if (doubles) d else s, listOf(reason(move, text)))
        fun v(both: Double, text: String) = v(both, both, text)
        return when (val id = move.id) {
            in PROTECT_MOVES -> if (ids.any { it in PROTECT_MOVES }) null else v(62.0, 20.0, if (doubles) "Blocks a turn of double attacks" else "Scouts a turn safely")
            FAKE_OUT -> when {
                // Psychic Terrain from a teammate's (or its own) Psychic Surge is up on turn 1: Fake Out fails on grounded foes.
                ownPsychicTerrain(needs, ability) -> v(30.0, 10.0, "Your Psychic Terrain stops Fake Out on grounded foes")
                needs.fakeOut -> v(40.0, 10.0, "A second Fake Out for turn 1")
                else -> v(70.0, 10.0, "Your team has no Fake Out")
            }.let { p -> guardWarning(move, ability)?.let { p.copy(reasons = p.reasons + it) } ?: p }
            "tailwind" -> when {
                !doubles -> v(30.0, "Doubles your side's Speed")
                trTeam -> v(0.0, "Clashes with Trick Room")
                !needs.speedControl -> v(66.0, "Your team has no speed control")
                else -> v(35.0, "Backs up your speed control")
            }
            "trickroom" -> when {
                "trickroom" in current -> v(OWN_TRICK_ROOM_DOUBLES, OWN_TRICK_ROOM_SINGLES, "Its own Trick Room: keep it")
                !doubles -> v(25.0, "Slower Pokémon move first")
                trTeam && !needs.trSetter -> v(66.0, "Sets Trick Room for your slow team")
                needs.trSetter -> v(40.0, "A second Trick Room setter")
                else -> v(10.0, "Slower Pokémon move first")
            }
            "icywind", "electroweb" -> v(if (needs.speedControl) 30.0 else 45.0, if (needs.speedControl) "Slows both foes" else "Your team has no speed control")
            in PARALYSIS_MOVES -> v(30.0, "Paralysis halves a foe's Speed")
            in REDIRECT_MOVES -> when {
                !doubles -> v(0.0, "")
                !needs.redirection && needs.tailwindOrTrSetter -> v(60.0, "Keeps attacks off your setter")
                !needs.redirection && needs.frailAttackers >= 2 -> v(60.0, "Keeps attacks off your frail attackers")
                else -> v(35.0, "Pulls attacks away from a partner")
            }
            "helpinghand" -> v(30.0, 0.0, "Boosts a partner's attack")
            "wideguard" -> v(if (needs.spreadThreats >= 3) 40.0 else 15.0, 0.0, "Blocks spread moves")
            "quickguard" -> v(15.0, "Blocks priority moves")
            "spore" -> v(55.0, "Puts a foe to sleep")
            "sleeppowder" -> v(40.0, "Puts a foe to sleep")
            "yawn" -> v(25.0, "Makes a foe fall asleep next turn")
            "willowisp" -> v(35.0 + if (needs.physicalThreats >= 3) 10.0 else 0.0, "Burns physical attackers")
            "snarl" -> v(35.0, "Lowers both foes' Sp. Atk")
            "partingshot" -> v(35.0, "Weakens a foe and switches out")
            "taunt" -> v(30.0, "Stops foe setup and Trick Room")
            "encore" -> v(25.0, "Locks a foe into its last move")
            "haze", "clearsmog" -> v(20.0, "Removes foe stat boosts")
            "recover", "roost", "strengthsap" -> v(30.0, 45.0, "Heals itself")
            in SETUP_MOVES -> {
                val physical = picks.count { it.move.category == "Physical" && it.move.id != FAKE_OUT }
                val special = picks.count { it.move.category == "Special" }
                val ready = when (id) { in PHYSICAL_SETUP -> physical >= 2; in SPECIAL_SETUP -> special >= 2; else -> physical >= 2 || special >= 2 }
                if (ready && ids.none { it in SETUP_MOVES }) v(30.0, 45.0, "Boosts its attacks") else v(0.0, "")
            }
            in FIELD_SETTER_MOVES -> {
                val f = FIELD_SETTER_MOVES.getValue(id)
                val users = needs.fieldUsers.getValue(f)
                if (users.isNotEmpty() && f !in needs.abilitySetters) v(40.0, "Sets ${f.label} for ${users.joinToString(", ") { it.name }}") else v(5.0, "Sets ${f.label}")
            }
            "reflect", "lightscreen" -> v(30.0, "Halves one kind of hit for five turns")
            "auroraveil" -> if (FieldKind.SNOW in needs.setters) v(50.0, "Snow team: halves hits for five turns") else v(0.0, "")
            "pollenpuff", "allyswitch" -> v(20.0, "Flexible support")
            in ENABLER_MOVES -> {
                val mate = needs.liftFor
                if (doubles && mate != null && ids.none { it in ENABLER_MOVES }) v(ENABLER_VALUE, "Removes ${mate.name}'s ${mate.drawback!!.label}") else null
            }
            else -> null
        }
    }

    /**
     * The best ability by the 5.6 value table plus [USAGE_ABILITY_WEIGHT] × its share of sets (at least
     * [USAGE_MIN_ABILITY_SHARE]), so the ability players run wins unless the team gives another a clear job; Megas keep the
     * Mega's ability. A proposal reads its moves' usage ([usageFits]). Ties go to the current one, then slot order.
     */
    fun chooseAbility(species: Species, form: Species, moveIds: Set<String>, needs: TeamNeeds, slot: TeamSlot): Pair<String?, List<Reason>> {
        if (form.isMega) {
            val mega = data.abilitiesById[form.abilities.slot0]?.name ?: form.abilities.slot0
            return (slot.ability ?: species.abilities.slot0) to listOf(Reason("ability:mega", "Mega Evolves: its ability becomes $mega", 0.0, Tone.INFO))
        }
        val options = abilityIds(species).filter { it in data.abilitiesById || it == species.abilities.slot0 }
        val scored = options.map { it to abilityValue(it, moveIds, needs, form) }
        val shares = usageOf(slot)?.abilities?.associate { it.first.id to it.second }.orEmpty()
        fun share(id: String) = shares[id]?.takeIf { it >= USAGE_MIN_ABILITY_SHARE } ?: 0.0
        fun total(s: Pair<String, Pair<Double, String>>) = s.second.first + USAGE_ABILITY_WEIGHT * share(s.first)
        val best = scored.minWithOrNull(compareBy({ -total(it) }, { -share(it.first) }, { if (it.first == slot.ability) 0 else 1 }, { options.indexOf(it.first) }))!!
        val name = data.abilitiesById[best.first]?.name ?: best.first
        // The share is the reason when the table has nothing to say (a bare name), or when usage beat a higher table value.
        val tableBest = scored.maxOf { it.second.first }
        val byUsage = share(best.first) > 0.0 && (best.second.second == name || best.second.first < tableBest)
        val text = if (byUsage) "$name: on ${Math.round(share(best.first) * 100)}% of sets" else best.second.second
        return best.first to listOf(Reason("ability:${best.first}", text, 0.0, Tone.GOOD))
    }

    private fun abilityValue(id: String, moveIds: Set<String>, needs: TeamNeeds, form: Species): Pair<Double, String> {
        val name = data.abilitiesById[id]?.name ?: id
        // Cloud Nine and Air Lock cancel the team's own weather; a second weather fights it (owner 2026-12-25).
        val weathers = needs.setters.filter { it.weather }
        if (id in WEATHER_NEGATE && weathers.isNotEmpty()) return -10.0 to "$name would cancel your ${weathers.first().label}"
        FIELD_SETTER_ABILITIES[id]?.let { f ->
            if (!f.weather) return 8.0 to "$name: sets ${f.label} on entry"
            if (needs.abilitySetters.any { it.weather && it != f }) return -10.0 to "$name would fight your weather"
            val users = needs.fieldUsers.getValue(f)
            return if (users.isNotEmpty()) 9.0 to "$name: sets ${f.label} for ${users.joinToString(", ") { it.name }}" else 5.0 to "$name: sets ${f.label} on entry"
        }
        FIELD_USER_ABILITIES[id]?.let { (f, _) ->
            return if (f in needs.setters) 6.0 to "$name: your team sets ${f.label}" else 1.0 to name
        }
        return when (id) {
            INTIMIDATE -> (if (doubles) 10.0 else 6.0) to if (needs.intimidate) "Intimidate: weakens physical attackers" else "Intimidate: your team has none"
            "levitate" -> 6.0 to "Levitate: immune to Ground"
            "prankster" -> if (moveIds.any { it in setOf("tailwind", "thunderwave", "trickroom", "glare", "scaryface") }) 7.0 to "Prankster: speed control moves go first" else 1.0 to name
            "multiscale" -> 5.0 to "Multiscale: halves the first hit"
            "regenerator" -> 4.0 to "Regenerator: heals when it switches out"
            "defiant", "competitive" -> 4.0 to "$name: punishes Intimidate"
            "friendguard" -> (if (doubles) 3.0 else 1.0) to "Friend Guard: softens hits on its partner"
            "innerfocus" -> 3.0 to "Inner Focus: no flinch, no Intimidate"
            else -> {
                AbilityEffects.partnerEffect(id)?.let { job ->
                    return (if (doubles) 6.0 else 3.0) to "$name: ${job.replaceFirstChar { it.lowercase() }}"
                }
                // 3 per boosted move, capped at 10: one boosted move is a small edge, four make the ability the set's engine.
                val boosted = moveIds.count { m -> data.movesById[m]?.let { AbilityEffects.powerMultiplier(id, it, form) > 1.0 } == true }
                if (boosted > 0) minOf(10.0, 3.0 * boosted) to "$name boosts $boosted of ${moveIds.size} moves" else 1.0 to name
            }
        }
    }

    private fun nature(plus: Stat?, minus: Stat?) = CHAMPIONS_NATURES.first { it.plus == plus && it.minus == minus } // never one Champions lacks

    /** The old entry point: [support] reads as the Support role, with no usage. */
    fun chooseNature(form: Species, moves: List<Move>, attacks: List<Move>, support: Boolean, trMember: Boolean, needs: TeamNeeds): Pair<Nature, List<Reason>> =
        chooseNature(form, moves, attacks, if (support) setOf(SlotRole.SUPPORT) else emptySet(), trMember, needs, null)

    /**
     * Nature by role (spec 12); [attacks] excludes Fake Out, [moves] is every pick. In order: the most used nature with a usage
     * spread that fits ([usageSpread]),
     * Trick Room's −Speed natures, bulk for [BULKY_ROLES], then attackers. A Trick Room setter never takes +Speed.
     */
    fun chooseNature(form: Species, moves: List<Move>, attacks: List<Move>, roles: Set<SlotRole>, trMember: Boolean, needs: TeamNeeds, usage: SlotUsage?): Pair<Nature, List<Reason>> {
        usageSpread(usage, roles, trMember, attacks)?.let { (spread, _, at) ->
            // Nature and Stat Points each say their own part of the spread, so the same line is not shown twice.
            val own = natureOfSpreadReason(usage!!, at)
            val trLine = Reason("nature", "Trick Room: slower moves first", 0.0, Tone.GOOD).takeIf { (trMember || SlotRole.TRICK_ROOM_SETTER in roles) && spread.first.minus == Stat.SPE }
            return spread.first to listOfNotNull(own, trLine)
        }
        val b = form.baseStats
        val phys = attacks.count(::usesAtk)
        val spec = attacks.count { it.category == "Special" }
        val mixed = phys >= 2 && spec >= 2
        val physical = if (phys != spec) phys > spec else b.atk >= b.spa
        val bulky = buildsBulk(roles, attacks)
        fun r(text: String, tone: Tone = Tone.GOOD) = Reason("nature", text, 0.0, tone)
        if (trMember) {
            val n = when {
                bulky -> if (b.def <= b.spd) Nature.RELAXED else Nature.SASSY
                physical -> Nature.BRAVE
                else -> Nature.QUIET
            }
            return n to listOf(r("Trick Room: slower moves first"))
        }
        if (bulky) {
            val plus = bulkStat(form, needs)
            val n = nature(plus, if (moves.none(::usesAtk)) Stat.ATK else Stat.SPA)
            val why = when {
                needs.physicalThreats * 2 > threats.size -> "most threats ($threatTag) hit physically"
                needs.physicalThreats * 2 < threats.size -> "most threats ($threatTag) hit specially"
                else -> "its weaker side"
            }
            return n to listOf(r("Support: more ${label(plus)}, $why"))
        }
        if (mixed) {
            val n = if (b.atk >= b.spa) Nature.LONELY else Nature.MILD
            return n to listOf(r("Mixed attacker: raises its better attack, lowers Defense"))
        }
        val plusN = if (physical) Nature.JOLLY else Nature.TIMID
        val neutralN = if (physical) Nature.ADAMANT else Nature.MODEST
        val max = Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat)
        val fast = statsAt50(b, max, plusN, data.rules.maxSpPerStat).spe
        val plain = statsAt50(b, max, neutralN, data.rules.maxSpPerStat).spe
        val gained = threats.filter { it.speed in plain until fast }.sortedByDescending { it.speed }
        val tailwind = r("Speed targets are without Tailwind", Tone.INFO)
        return if (gained.isNotEmpty()) {
            plusN to listOf(r("${plusN.displayName} reaches $fast Speed: outspeeds ${gained.take(2).joinToString(" and ") { it.name }} ($threatTag), which ${neutralN.displayName} can't"), tailwind)
        } else {
            neutralN to listOf(r("Nothing extra to outspeed with ${plusN.displayName}, so take the power"), tailwind)
        }
    }

    /** The old entry point: [support] reads as the Support role, with no usage. */
    fun chooseSp(form: Species, nature: Nature, attacks: List<Move>, support: Boolean, trMember: Boolean, needs: TeamNeeds): Triple<Stats, List<Reason>, SpeedTarget?> =
        chooseSp(form, nature, attacks, if (support) setOf(SlotRole.SUPPORT) else emptySet(), trMember, needs, null)

    /**
     * SP by role (spec 12): the usage spread's own SP when [nature] came from it; else Speed only to outspeed a named threat
     * (0 for Trick Room and its setter), 32 in the main attack unless bulky, the rest to HP and the defences.
     */
    fun chooseSp(form: Species, nature: Nature, attacks: List<Move>, roles: Set<SlotRole>, trMember: Boolean, needs: TeamNeeds, usage: SlotUsage?): Triple<Stats, List<Reason>, SpeedTarget?> {
        usageSpread(usage, roles, trMember, attacks)?.takeIf { it.first.first == nature }?.let { (spread, why, _) ->
            // The spread is the usage's, but a Trick Room set still says why its Speed is what it is, and flags a spread that fights it.
            val speed = when {
                trMember -> Reason("sp:speed", "Trick Room: no Speed SP", 0.0, Tone.GOOD)
                SlotRole.TRICK_ROOM_SETTER in roles ->
                    if (spread.second.spe == 0) Reason("sp:speed", "Sets Trick Room: no Speed SP", 0.0, Tone.GOOD)
                    else Reason("sp:speed", "Sets Trick Room, but this spread puts ${spread.second.spe} SP in Speed", 0.0, Tone.WARN)
                else -> null
            }
            return Triple(spread.second, listOfNotNull(why, speed), null)
        }
        val per = data.rules.maxSpPerStat
        val total = data.rules.maxSpTotal
        val b = form.baseStats
        val bulky = buildsBulk(roles, attacks)
        fun speedAt(sp: Int) = statsAt50(b, Stats(0, 0, 0, 0, 0, sp), nature, per).spe
        val reasons = mutableListOf<Reason>()
        var target: SpeedTarget? = null
        var spe = 0
        if (trMember) {
            reasons += Reason("sp:speed", "Trick Room: no Speed SP", 0.0, Tone.GOOD)
        } else if (SlotRole.TRICK_ROOM_SETTER in roles) {
            reasons += Reason("sp:speed", "Sets Trick Room: no Speed SP", 0.0, Tone.GOOD)
        } else {
            val faster = threats.filter { it.speed > speedAt(0) }.sortedBy { it.speed }
            val reach = faster.filter { it.speed < speedAt(per) }
            val t = reach.maxByOrNull { it.speed }
            if (t != null) {
                spe = (0..per).first { speedAt(it) > t.speed }
                target = SpeedTarget(t.id, t.speed, speedAt(spe), spe)
                reasons += Reason("sp:speed", "Speed $spe SP: ${speedAt(spe)} Speed, outspeeds ${t.name} (${t.speed})", 0.0, Tone.GOOD)
            } else {
                // No named Pokémon to reach: Speed SP would buy nothing the tips can name, so they go to bulk.
                val wall = faster.firstOrNull()
                reasons += Reason("sp:speed", if (wall != null) "Can't outspeed ${wall.name} even at $per SP: SP go to bulk" else "Already outspeeds every threat ($threatTag): SP go to bulk", 0.0, Tone.INFO)
            }
        }
        var sp = withSp(Stats.ZERO, Stat.SPE, spe, per, total)
        if (!bulky) {
            val phys = attacks.count(::usesAtk)
            val spec = attacks.count { it.category == "Special" }
            val main = if (phys > spec || phys == spec && b.atk >= b.spa) Stat.ATK else Stat.SPA
            sp = withSp(sp, main, per, per, total)
        }
        // Bulk follows the nature's defence (the threats' side, or Trick Room's lower base defence); attackers keep the old rule.
        val defStat = when {
            bulky && (nature.plus == Stat.DEF || nature.plus == Stat.SPD) -> nature.plus
            bulky -> bulkStat(form, needs)
            needs.physicalThreats >= 3 || b.def <= b.spd -> Stat.DEF
            else -> Stat.SPD
        }
        val other = if (defStat == Stat.DEF) Stat.SPD else Stat.DEF
        for (st in listOf(Stat.HP, defStat, other)) sp = withSp(sp, st, per, per, total)
        // A bulk stat that got less than a full share only took what was left: it is named as such, not as a bulk choice.
        val bulk = listOf(Stat.HP, defStat, other).filter { sp[it] >= per }.joinToString(", ") { "${label(it)} ${sp[it]} SP" }
        if (bulk.isNotEmpty()) {
            val why = if (defStat == Stat.DEF) "takes physical hits better" else "takes special hits better"
            reasons += Reason("sp:bulk", "$bulk: $why", 0.0, Tone.GOOD)
        }
        listOf(Stat.HP, defStat, other).filter { sp[it] in 1 until per }.forEach { reasons += Reason("sp:left", "${sp[it]} left over (${label(it)})", 0.0, Tone.INFO) }
        return Triple(sp, reasons, target)
    }

    /** Context-free utility of [move] on [slot] among the team behind [needs]: ranks which current move to give up. */
    fun valueOnSlot(slot: TeamSlot, move: Move, needs: TeamNeeds): Double {
        val form = battleSpecies(data, slot) ?: return 0.0
        val usage = usageOf(slot)
        val trTeam = slotTrTeam(slot, form, needs)
        val speed32 = statsAt50(form.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.SERIOUS, data.rules.maxSpPerStat).spe
        val slower = threats.count { it.speed > speed32 } * 2 > threats.size
        return utility(move, emptyList(), form, battleAbility(slot, form), needs, trTeam, slower, usage = usage).value
    }

    /**
     * As in fillMoves: propose's slow-team reading, plus the slot's own Trick Room from its real moves ([setsTrickRoom]).
     * [valueOnSlot] and [swapGain] share it, and so do the options rows ([placeOptions]).
     */
    private fun slotTrTeam(slot: TeamSlot, form: Species, needs: TeamNeeds) =
        trTeam(form, needs) || setsTrickRoom(slot.moves.mapNotNull { it?.let(data.movesById::get) }, form)

    /**
     * A place a fill may take: empty, a move the data lacks, or one the species can't learn (an old import). Such a place is
     * never a swap, so it is not counted against [MAX_SWAPS].
     */
    fun isOpenPlace(slot: TeamSlot, place: Int): Boolean {
        val id = slot.moves.getOrNull(place) ?: return true
        return data.movesById[id] == null || data.speciesById[slot.speciesId]?.learnset?.contains(id) != true
    }

    /**
     * The usage spread a build can take, with its reason: of the most used nature that has one that fits, its first. Never +Speed for a Trick Room setter or member, never −Speed
     * unless [trMember]. A Trick Room member also skips spreads with Speed SP: they would undo Trick Room. A set that mainly
     * uses one attack ([attacks], as [chooseSp] counts them) skips spreads that lower it, and unless bulky (0 attack SP by role)
     * spreads with no SP in it: usage never overrides what the set really hits with.
     */
    private fun usageSpread(usage: SlotUsage?, roles: Set<SlotRole>, trMember: Boolean, attacks: List<Move>): Triple<Pair<Nature, Stats>, Reason, Int>? {
        if (usage == null) return null
        val tr = trMember || SlotRole.TRICK_ROOM_SETTER in roles
        val bulky = buildsBulk(roles, attacks)
        val phys = attacks.count(::usesAtk)
        val spec = attacks.count { it.category == "Special" }
        val main = when { phys > spec -> Stat.ATK; spec > phys -> Stat.SPA; else -> null }
        fun fits(s: Pair<Nature, Stats>): Boolean {
            val (n, sp) = s
            return !(tr && n.plus == Stat.SPE) && (trMember || n.minus != Stat.SPE) && (!trMember || sp.spe == 0) &&
                (main == null || (n.minus != main && (bulky || sp[main] > 0)))
        }
        // The nature by its own share of sets first (summed over spreads on Smogon, the ladder's share live), then that nature's
        // spreads in list order: on Smogon one Calm spread can top the list while Bold spreads together are run twice as often.
        val natureRank = usage.natures.withIndex().associate { (k, n) -> n.first to k }
        val i = usage.spreads.indices.sortedWith(compareBy({ natureRank[usage.spreads[it].first] ?: Int.MAX_VALUE }, { it }))
            .firstOrNull { fits(usage.spreads[it]) } ?: return null
        return Triple(usage.spreads[i], spreadReason(usage, i), i)
    }

    /** [usage]'s share of sets for [nature], when it lists one. */
    private fun natureShare(usage: SlotUsage, nature: Nature): Double? = usage.natures.firstOrNull { it.first == nature }?.second

    /**
     * A usage spread's reason: its share of sets ("Bold's most used spread: 3% of sets" when the nature was picked by its own
     * share), or for the live ladder's nature + SP pairing, the app's guess.
     */
    private fun spreadReason(usage: SlotUsage, i: Int): Reason {
        if (usage.pairingGuessed) return Reason("guess:spread", "Most common nature with the most common Stat Points (paired by the app)", tone = Tone.INFO)
        val nature = usage.spreads[i].first
        val head = if (natureShare(usage, nature) != null) "${nature.displayName}'s most used spread" else "Most used spread"
        return usage.spreadShares.getOrNull(i)?.let { Reason("usage:spread", "$head: ${Math.round(it * 100)}% of sets", 0.0, Tone.GOOD) }
            ?: Reason("usage:spread", head, 0.0, Tone.GOOD)
    }

    /** The nature's own line for a usage spread: the spread's reason says what it is, this says what it means for the nature. */
    private fun natureOfSpreadReason(usage: SlotUsage, i: Int): Reason {
        if (usage.pairingGuessed) return Reason("guess:spread", "Most common nature (the app pairs it with the most common Stat Points)", tone = Tone.INFO)
        val nature = usage.spreads[i].first
        natureShare(usage, nature)?.let { share ->
            val head = if (usage.natures.first().first == nature) "Most used nature" else "Most used nature that fits"
            return Reason("usage:nature", "$head: ${nature.displayName}, ${Math.round(share * 100)}% of sets", 0.0, Tone.GOOD)
        }
        return usage.spreadShares.getOrNull(i)?.let { Reason("usage:spread", "Nature of the most used spread: ${Math.round(it * 100)}% of sets", 0.0, Tone.GOOD) }
            ?: Reason("usage:spread", "Nature of the most used spread", 0.0, Tone.GOOD)
    }

    /** The defence bulk raises: Defense when more than half the threats hit physically, Sp. Def when fewer; on a tie the lower base defence. */
    private fun bulkStat(form: Species, needs: TeamNeeds): Stat = when {
        needs.physicalThreats * 2 > threats.size -> Stat.DEF
        needs.physicalThreats * 2 < threats.size -> Stat.SPD
        form.baseStats.def <= form.baseStats.spd -> Stat.DEF
        else -> Stat.SPD
    }

    /**
     * Where each of [incoming] (move ids not on the slot) goes: a free move slot ([isOpenPlace]) first, else the current move with the
     * lowest utility that is not being kept. Moves already on the slot are not in the map. Places in [locked] and role
     * moves with no [roleClash] are never offered, so a move with nowhere to go is not in the map either.
     */
    fun replaceIndices(slot: TeamSlot, incoming: List<String>, keep: Set<String>, needs: TeamNeeds, locked: Set<Int> = emptySet()): Map<String, Int> {
        // Empty places first, then moves the species can't learn: a Teach fix never overwrites even a dead move while a place is empty.
        val free = slot.moves.indices.filter { i -> i !in locked && isOpenPlace(slot, i) }.sortedBy { slot.moves[it]?.let(data.movesById::get) != null }.toMutableList()
        val replaceable = slot.moves.indices.filter { i ->
            i !in locked && !isOpenPlace(slot, i) &&
                data.movesById.getValue(slot.moves[i]!!).let { it.id !in keep && !(MoveKinds.isRoleMove(it, doubles) && roleClash(it, needs) == null) }
        }
            .sortedWith(compareBy({ valueOnSlot(slot, data.movesById.getValue(slot.moves[it]!!), needs) }, { it })).toMutableList()
        val out = LinkedHashMap<String, Int>()
        for (id in incoming) {
            if (slot.moves.contains(id)) continue
            out[id] = free.removeFirstOrNull() ?: replaceable.removeFirstOrNull() ?: break
        }
        return out
    }

    /** Why a role move may give up its place on this team, or null: then the tips keep it. */
    fun roleClash(move: Move, needs: TeamNeeds): String? = if (move.id == "tailwind" && needs.trSetter) "clashes with your Trick Room" else null

    /**
     * What swapping [incoming] into [place] gains: both moves scored against the slot's other moves, so a second move of a
     * type the slot already covers gains nothing for its coverage. Usage and the slot's own Trick Room count as in
     * [valueOnSlot], so the place [replaceIndices] picks and the gain shown for it come from the same score.
     */
    fun swapGain(slot: TeamSlot, incoming: Move, place: Int, needs: TeamNeeds): Double {
        val u = placeScorer(slot, place, needs) ?: return 0.0
        return u(incoming, false).value - (placedMove(slot, place)?.let { u(it, false).value } ?: 0.0)
    }

    /** The move in [place] when it is a real one; null for an open place ([isOpenPlace]). */
    private fun placedMove(slot: TeamSlot, place: Int): Move? = if (isOpenPlace(slot, place)) null else data.movesById[slot.moves[place]]

    /**
     * Scores a move (explained or not) for [place] of [slot], against the slot's other real moves; null without a battle form.
     * [context] false scores it alone (as [valueOnSlot] does), with the slot's usage and Trick Room reading all the same.
     */
    internal fun placeScorer(slot: TeamSlot, place: Int, needs: TeamNeeds, context: Boolean = true): ((Move, Boolean) -> Pick)? {
        val form = battleSpecies(data, slot) ?: return null
        val ctx = if (!context) emptyList() else slot.moves.indices.filter { it != place }.mapNotNull { placedMove(slot, it) }.map { Pick(it, 0.0, emptyList()) }
        val ability = battleAbility(slot, form)
        val usage = usageOf(slot)
        val trTeam = slotTrTeam(slot, form, needs)
        val slower = slowerThanThreats(form)
        val current = slot.moves.filterNotNullTo(HashSet())
        return { m, explain -> utility(m, ctx, form, ability, needs, trTeam, slower, explain, current, usage) }
    }

    /**
     * The [PLACE_OPTIONS] best moves for each place 0..3 of [slot], by [swapGain]: never a move already on the slot. Each has its
     * gain (it may be negative), its reasons and its score parts. The pool is scored unexplained; only the shown ones explain.
     * Only the [pool] best moves are scored per place, so options cost less than a second proposal. The pool ranks each move alone,
     * never against the set: next to the set a same-type upgrade (High Horsepower for Earthquake's place) loses 35 for the very
     * move it would replace. A status move also counts its value next to the whole set, since setup needs the set's attacks.
     */
    fun placeOptions(slot: TeamSlot, needs: TeamNeeds, pool: Int = OPTION_POOL): List<PlaceOptions> {
        val species = data.speciesById[slot.speciesId] ?: return emptyList()
        val alone = placeScorer(slot, -1, needs, context = false) ?: return emptyList()
        val whole = placeScorer(slot, -1, needs) ?: return emptyList()
        fun rank(m: Move) = if (m.category == "Status") maxOf(alone(m, false).value, whole(m, false).value) else alone(m, false).value
        val candidates = learnable(species).filter { it.id !in slot.moves }
        // Setup moves skip the cut: next to the set's own Swords Dance each ranks 0, yet in that very place it scores.
        val shortlist = if (candidates.size <= pool) candidates
        else candidates.map { it to rank(it) }.sortedWith(compareBy({ -it.second }, { it.first.id })).take(pool).map { it.first }
            .let { top -> top + candidates.filter { MoveKind.SETUP in MoveKinds.of(it) && it !in top } }
        return (0 until MOVES_PER_SLOT).map { place ->
            val u = placeScorer(slot, place, needs) ?: return emptyList()
            val old = placedMove(slot, place)?.let { u(it, false).value } ?: 0.0
            val top = shortlist.map { it to u(it, false).value }.sortedWith(compareBy({ -it.second }, { it.first.id })).take(PLACE_OPTIONS)
            PlaceOptions(place, slot.moves.getOrNull(place), top.map { (m, _) ->
                val p = u(m, true)
                MoveSuggestion(m.id, p.value, p.reasons, place, p.value - old, p.parts)
            })
        }
    }

    /** The label of the piece [incoming] wins most by against [old] (a label on both counts the difference), for "+18: Mega Launcher ×1.5". */
    internal fun gainLabel(incoming: Pick, old: Pick?): String {
        val before = old?.parts.orEmpty().groupBy { it.label }.mapValues { e -> e.value.sumOf { it.points } }
        return incoming.parts.maxByOrNull { it.points - (before[it.label] ?: 0.0) }?.label ?: "Better fit"
    }

    private fun label(s: Stat) = when (s) { Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed" }
}

/**
 * Spec 5.6 build advice for [index]: the proposed build in this team, edited into the set the user has (spec B 11). Proposed
 * moves first fill open places ([BuildAdvisor.isOpenPlace]); then at most [MAX_SWAPS] swaps of filled places, best gain first,
 * each worth [SWAP_MIN_GAIN] (twice that to drop a move on [POPULAR_SHARE] of sets). A set with at most 1 real move takes the
 * whole proposal. Places in [keep] and role moves stay. Ability, nature, SP and items are for the set the user ends up with.
 */
internal fun DefaultTeamBrain.adviseBuild(slots: List<TeamSlot>, index: Int, keep: Set<Int> = emptySet()): BuildAdvice {
    val s = slots.getOrNull(index)
    if (s?.speciesId == null || s.speciesId !in data.speciesById) return NO_BUILD
    val others = membersOf(slots.filterIndexed { i, _ -> i != index })
    val needs = builds.needs(others)
    val p = builds.propose(s, others, needs)
    val ids = p.picks.mapTo(HashSet()) { it.move.id }
    val work = s.moves.toMutableList()
    val placed = HashMap<String, MoveSuggestion>()
    val full = s.moves.indices.count { !builds.isOpenPlace(s, it) } <= 1
    val swaps = ArrayList<Pick>()
    for (pick in p.picks) {
        val id = pick.move.id
        if (id in work) continue
        val place = builds.replaceIndices(s.copy(moves = work), listOf(id), ids, needs, locked = keep)[id] ?: continue
        if (full || builds.isOpenPlace(s.copy(moves = work), place)) {
            // A fill over an old import's dead move says why that move goes.
            val dead = work[place]?.takeIf { builds.isOpenPlace(s.copy(moves = work), place) }?.let { old ->
                val why = if (old in data.movesById) "${displayName(data, s.speciesId)} can't learn it" else "not a move in the game data"
                Reason("move:$id", "Replaces ${data.movesById[old]?.name ?: old}: $why", 0.0, Tone.INFO)
            }
            work[place] = id
            placed[id] = MoveSuggestion(id, pick.value, listOfNotNull(dead) + pick.reasons, place, parts = pick.parts)
        } else swaps += pick
    }
    val shares = rawBuilds.usageOf(s)?.moves?.associate { it.first.id to it.second }.orEmpty()
    var made = 0
    // Each round rechecks every candidate against the set as it now stands and applies the best.
    while (made < MAX_SWAPS && swaps.isNotEmpty()) {
        val now = s.copy(moves = work)
        val best = swaps.mapNotNull { pick ->
            val place = builds.replaceIndices(now, listOf(pick.move.id), ids, needs, locked = keep)[pick.move.id] ?: return@mapNotNull null
            val old = work[place]?.let(data.movesById::get) ?: return@mapNotNull null
            val gain = builds.swapGain(now, pick.move, place, needs)
            val popular = (shares[old.id] ?: 0.0) >= POPULAR_SHARE
            if (gain < if (popular) 2 * SWAP_MIN_GAIN else SWAP_MIN_GAIN) null else SwapCandidate(pick, place, old, gain, popular)
        }.minWithOrNull(compareBy<SwapCandidate>({ -it.gain }, { p.picks.indexOf(it.pick) })) ?: break
        swaps -= best.pick
        placed[best.pick.move.id] = swapSuggestion(best, now, needs, shares)
        work[best.place] = best.pick.move.id
        made++
    }
    return finishBuild(builds, slots, index, s, needs, p, placed, work, builds.placeOptions(s, needs), full)
}

/** A proposed move that would replace a filled place, with what it gains. [popular]: the old move is on [POPULAR_SHARE] of sets. */
private class SwapCandidate(val pick: Pick, val place: Int, val old: Move, val gain: Double, val popular: Boolean)

/** A swap's suggestion: plan 1's role-clash lead, then "+18: Mega Launcher ×1.5", then the dropped move's share when popular. */
private fun DefaultTeamBrain.swapSuggestion(c: SwapCandidate, now: TeamSlot, needs: TeamNeeds, shares: Map<String, Double>): MoveSuggestion {
    val id = c.pick.move.id
    val score = builds.placeScorer(now, c.place, needs)!!
    val incoming = score(c.pick.move, true)
    val lead = builds.roleClash(c.old, needs)?.let { Reason("move:$id", "Replaces ${c.old.name}: $it", 0.0, Tone.GOOD) }
    val label = builds.gainLabel(incoming, score(c.old, true))
    val gain = Reason("gain:$id", "+${c.gain.roundToInt()}: $label", c.gain, Tone.GOOD)
    val popular = if (c.popular) Reason("usage:${c.old.id}", "${c.old.name} is on ${Math.round(shares.getValue(c.old.id) * 100)}% of sets", 0.0, Tone.INFO) else null
    // The gain line already names its label ("+70: On 68% of sets"), so the same reason isn't listed twice.
    return MoveSuggestion(id, c.pick.value, listOfNotNull(lead, gain, popular) + c.pick.reasons.filter { it.text != label }, c.place, c.gain, incoming.parts)
}

/**
 * "Rebuild from scratch" (spec B 11): today's full rebuild on the fixed scorer ([DefaultTeamBrain.fixedBuilds], no usage).
 * Every proposed move not on the slot takes the place [BuildAdvisor.replaceIndices] gives it, with no gain filter and no cap;
 * places in [keep] and role moves stay.
 */
internal fun DefaultTeamBrain.adviseRebuild(slots: List<TeamSlot>, index: Int, keep: Set<Int> = emptySet()): BuildAdvice {
    val s = slots.getOrNull(index)
    if (s?.speciesId == null || s.speciesId !in data.speciesById) return NO_BUILD
    val others = membersOf(slots.filterIndexed { i, _ -> i != index })
    val needs = fixedBuilds.needs(others)
    val p = fixedBuilds.propose(s, others, needs)
    val ids = p.picks.mapTo(HashSet()) { it.move.id }
    val work = s.moves.toMutableList()
    val placed = HashMap<String, MoveSuggestion>()
    for (pick in p.picks) {
        val id = pick.move.id
        if (id in work) continue
        val place = fixedBuilds.replaceIndices(s.copy(moves = work), listOf(id), ids, needs, locked = keep)[id] ?: continue
        work[place] = id
        placed[id] = MoveSuggestion(id, pick.value, pick.reasons, place, parts = pick.parts)
    }
    return finishBuild(fixedBuilds, slots, index, s, needs, p, placed, work, emptyList(), full = true)
}

/** Ability, nature and SP from [advisor]'s completeBuild on the final set [work], its items, and the moves in pick order. */
private fun DefaultTeamBrain.finishBuild(
    advisor: BuildAdvisor, slots: List<TeamSlot>, index: Int, s: TeamSlot, needs: TeamNeeds, p: Proposal,
    placed: Map<String, MoveSuggestion>, work: List<String?>, options: List<PlaceOptions>, full: Boolean,
): BuildAdvice {
    // A placed move is the same object in moves and changes: one suggestion, one set of reasons.
    val moves = p.picks.map { placed[it.move.id] ?: MoveSuggestion(it.move.id, it.value, it.reasons, null, parts = it.parts) }
    val changes = p.picks.mapNotNull { placed[it.move.id] }
    val final = advisor.completeBuild(s.copy(moves = work), work.mapNotNull { it?.let(data.movesById::get) }, needs)
    val finalSlot = final.slot.copy(moves = work)
    val finalSlots = slots.toMutableList().also { it[index] = finalSlot }
    return BuildAdvice(
        moves = moves, changes = changes,
        ability = final.slot.ability, abilityReasons = final.abilityReasons,
        nature = final.slot.nature, natureReasons = final.natureReasons,
        sp = final.slot.sp, spReasons = final.spReasons,
        speedTarget = final.speedTarget, items = itemsFor(finalSlots, index),
        sources = listOf("Threats: ${threatSource.line}"),
        options = options, fullProposal = full, usage = (if (advisor === builds) rawBuilds else advisor).usageOf(s),
    )
}

private val NO_BUILD = BuildAdvice(emptyList(), emptyList(), null, emptyList(), Nature.SERIOUS, emptyList(), Stats.ZERO, emptyList(), null, ItemAdvice(emptyList(), null))

/** Roles that build for bulk: HP and a defence, no attack SP. */
private val BULKY_ROLES = setOf(SlotRole.SUPPORT, SlotRole.TRICK_ROOM_SETTER, SlotRole.TAILWIND_SETTER, SlotRole.REDIRECT)

/**
 * A bulk build: a [BULKY_ROLES] job, unless the set has three attacks of its own. Setting Tailwind beside three attacks is an attacker's
 * job, and an attacker needs its attack stat (owner 2026-12-27: a Careful, 0 Attack Salamence with Outrage, Dual Wingbeat, Rock Slide).
 */
private fun buildsBulk(roles: Set<SlotRole>, attacks: List<Move>): Boolean =
    roles.any { it in BULKY_ROLES } && attacks.count { usesAtk(it) || it.category == "Special" } < 3

/**
 * A proposed move replaces a filled place only when it beats the old move by this much, both scored against the slot's
 * other moves. 10 blocks sideways swaps like Ice Beam for Dragon Pulse on Clawitzer (+3.1). Plan 2 owns the value: kept at 10
 * with usage on, where the [MAX_SWAPS] cap and the [POPULAR_SHARE] doubling, not a higher bar, keep a good set as it is.
 */
const val SWAP_MIN_GAIN = 10.0
/** At most 2 swaps of filled places per tip (spec B 11): tips edit the set; "Rebuild from scratch" replaces it. Fills don't count. */
const val MAX_SWAPS = 2
/** Options shown per move place (spec B 14). */
const val PLACE_OPTIONS = 3
/** Moves scored per place for the options: the 30 best, each ranked alone (Task 10's speed limit), plus every setup move; the shown 3 are picked from them. */
const val OPTION_POOL = 30
/**
 * A move on every set gains 120 (started at 40). Under about 105, Farigiraf's real set loses Helping Hand (62% of sets, table
 * value 30) to Thunderbolt (29%, 64.5) and Trick Room (97%, 10 without a slow team) to Hyper Voice; at 120 the top sets of
 * Incineroar, Rillaboom, Garchomp, Kingambit, Pelipper and Sneasler come out as players run them. A share near zero adds nothing.
 */
const val USAGE_WEIGHT = 120.0
/**
 * A row's move shares count for a slot only when players run its ability on at least 5% of sets: under that the row's moves
 * belong to another ability (Keen Eye Pelipper 0.07%, Cute Charm Sylveon 0.1%), while a real second ability still counts.
 */
const val USAGE_MIN_ABILITY_SHARE = 0.05
/**
 * An ability on every set gains 10 on the 5.6 value table (0.18.0). Kingambit: Singles players run Supreme Overlord on 76.5%
 * of sets (Battle Data, 23 Dec 2026), so it scores 1 + 7.65 against Defiant's 4 + 2.32; in Doubles Defiant (94.7%) still wins.
 * A team-specific job (a weather setter with users 9, Intimidate 10 in Doubles) still beats a rival ability on few sets.
 */
const val USAGE_ABILITY_WEIGHT = 10.0
/** A status move the table doesn't list is worth 70 on every set (as much as the team's only Fake Out): Imprison on 15% of Farigiraf sets gets 10.5 instead of 5. */
const val UNLISTED_STATUS_FROM_USAGE = 70.0
/** The slot's own Trick Room: as much as a Doubles team's only setter (66); in Singles as much as healing itself (45). */
const val OWN_TRICK_ROOM_DOUBLES = 66.0
const val OWN_TRICK_ROOM_SINGLES = 45.0

/** Utility of a move that removes a teammate's ability drawback (Slow Start, Truant; spec 2026-12-25 §12): as high as a missing Fake Out. */
const val ENABLER_VALUE = 70.0
/** A Doubles move that also hits the partner loses 30%: the partner takes the hit, but it still hits both foes. */
const val ALLY_HIT_FACTOR = 0.7
/** Recoil costs 15%: the user loses HP it needs later. Rock Head takes no recoil, so it pays nothing. */
const val RECOIL_FACTOR = 0.85
/** Foul Play's borrowed Attack with no threats to average: a typical attacker's base Attack. */
const val FOUL_PLAY_TYPICAL_ATK = 100

/** Moves a terrain changes, and the terrain each needs. */
private val TERRAIN_MOVES = mapOf("expandingforce" to FieldKind.PSYCHIC, "risingvoltage" to FieldKind.ELECTRIC)

/**
 * What the team's [terrain] does to [move]: (power factor, now hits both foes), or null. Expanding Force needs a grounded user;
 * Rising Voltage needs a grounded target, so most foes count and the user's own footing doesn't matter.
 */
internal fun terrainBoost(move: Move, terrain: Set<FieldKind>, userGrounded: Boolean): Pair<Double, Boolean>? {
    if (TERRAIN_MOVES[move.id]?.let { it in terrain } != true) return null
    return when (move.id) {
        "expandingforce" -> if (userGrounded) 1.5 to true else null
        else -> 2.0 to false
    }
}

/** An attack that runs on the user's Attack: Foul Play (the foe's Attack) and Body Press (Defense) count as neither kind. */
private fun usesAtk(move: Move) = move.category == "Physical" && move.id !in TARGET_ATTACK && move.id !in DEF_AS_ATTACK

/** Total base power of a multi-hit move at its default hit count; Triple Axel climbs 20, 40, 60 (Showdown: 20 * hit). */
private fun defaultHitsPower(move: Move): Int {
    val n = MULTI_HIT[move.id]?.default ?: 1
    return (1..n).sumOf { if (move.id == "tripleaxel") move.power * it else move.power }
}
