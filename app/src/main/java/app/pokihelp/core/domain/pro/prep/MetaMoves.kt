package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.FitRules
import app.pokihelp.core.domain.brain.LIVE_MOVE_SHARE
import app.pokihelp.core.domain.brain.MoveKind
import app.pokihelp.core.domain.brain.MoveKinds
import app.pokihelp.core.domain.brain.NEVER_SUGGESTED
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.misplacedMove
import app.pokihelp.core.domain.brain.RECHARGE_MOVES
import app.pokihelp.core.domain.brain.SELF_KO_MOVES
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.teams.megaTeamForm

/**
 * One move Optimize vs meta changed (S4, owner 2026-12-27): [from] → [to] (either may be null when a place was empty or emptied) and
 * why, in battle terms: "adds an OHKO on Gholdengo, Kingambit", "speed control (on 62% of sets)".
 */
data class MoveChange(val from: String?, val to: String?, val reason: String)

/** The moveset a role picked: its four [moves] in place order, the [changes] from the set as it is, and what it gives up ([cost]). */
data class MetaMoveSet(val moves: List<String>, val changes: List<MoveChange>, val cost: String?, val score: Double, val nowScore: Double)

/** A foe as the move chooser reads it: its calc side and field, its Speed and priority, and its strongest hits on us. */
internal class MoveFoe(
    val name: String, val side: Side, val field: Field, val sitrus: Boolean, val speed: Int, val priority: Int, val moves: List<Move>,
)

/** Moves kept by default besides the role moves ([MoveKinds.isRoleMove]): Intimidate-style drops on both foes, weather and terrain. */
private val KEEP_EXTRA = setOf("snarl", "partingshot", "nobleroar")

/** Guards for both allies: the team loses them with the move. */
private val TEAM_GUARDS = setOf("wideguard", "quickguard")

/** A priority attack this strong finishes foes; a weaker one (Feint) is there for something else. */
private const val QUICK_POWER = 40

/** The share of sets from which a move is one most players run. */
private const val MOST_PLAYERS = 0.5

/** The foes more a new attack must KO (in one hit or two) to take the place of a move with a job. */
internal const val WORTH_A_JOB = 3

/** Screens: a support job that MoveKinds has no kind for. */
private val SCREENS = setOf("reflect", "lightscreen")

/** Status moves a bulky set spreads or chips with. */
private val CHIP_STATUS = setOf("willowisp", "toxic", "thunderwave", "leechseed", "yawn", "spore", "glare", "taunt", "encore")

/**
 * The moves a set keeps whatever the role (S4): Protect-type moves in Doubles, its speed-mode move (Tailwind, Trick Room), Fake Out,
 * redirection, Helping Hand, Imprison, Intimidate-style drops (Snarl, Parting Shot, Noble Roar) and a weather or terrain move.
 */
fun keptMoves(data: GameData, moves: List<String>, doubles: Boolean): Set<String> = moves.filterTo(LinkedHashSet()) { id ->
    val m = data.movesById[id] ?: return@filterTo false
    val kinds = MoveKinds.of(m)
    MoveKinds.isRoleMove(m, doubles) || id in KEEP_EXTRA || MoveKind.WEATHER in kinds || MoveKind.TERRAIN in kinds
}

/** The team species whose learnset a battle form uses (a Mega's base). */
private fun learnSpecies(data: GameData, form: Species): Species =
    if (form.isMega) data.speciesById[megaTeamForm(data, form)] ?: form else form

/** The speed plan the Fit rules read for a set optimized under [speed]. */
internal fun planFor(speed: MetaSpeed, plan: SpeedPlan?): SpeedPlan = plan ?: when (speed) {
    MetaSpeed.TRICK_ROOM -> SpeedPlan.TRICK_ROOM
    MetaSpeed.TAILWIND -> SpeedPlan.TAILWIND
    MetaSpeed.PLAIN -> SpeedPlan.NONE
}

private fun Stats.with(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

private fun plusNature(st: Stat): Nature = Nature.entries.first { it.plus == st && it.minus != null && it.minus != Stat.SPE }

/**
 * Picks four legal moves for [role] (S4) against [foes], keeping [keep]. Candidates are the learnset moves the Fit rules allow (its
 * side or justified by usage, no recharge, Tailwind never under Trick Room), the live top moves first on ties; locking moves only with
 * a Choice item. Attacks are chosen greedily by the foes they KO (OHKO 2 points, 2HKO 1, misses counted at the optimizer's
 * [META_KO_CHANCE], doubles spread moves ×1.2), never two of one type. Hyper offense fills every free place with attacks; Balanced
 * also counts a KO on a foe that can OHKO it first at half (it may not live to land it: S1) and keeps live status moves; Defensive
 * and Stall take a recovery move and status first; Support takes speed control, Fake Out, screens, redirection and disruption,
 * keeping one attack. The only same-type attack of a type, the only priority attack and a guard for both allies stay whatever the
 * count of KOs says; a move most players run, a status move and the only attack on both foes leave only for [WORTH_A_JOB] more KOs
 * (owner 2026-12-30). Deterministic.
 */
internal fun chooseMetaMoves(
    data: GameData, s: MetaSetup, me0: Side, foes: List<MoveFoe>, role: SpreadRole, checkCancel: () -> Unit = {},
): MetaMoveSet {
    val form = data.speciesById.getValue(me0.speciesId)
    val learn = learnSpecies(data, form)
    val ability = app.pokihelp.feature.calc.abilityOf(me0, form)
    val usage: SlotUsage? = s.usage
    val share: Map<String, Double> = usage?.moves?.associate { it.first.id to it.second }.orEmpty()
    val plan = planFor(s.speed, s.plan)
    val rules = FitRules(data, s.doubles, learn, form, ability, plan, null, usage)
    val now = s.moves.filter { it in data.movesById }.distinct().take(4)
    val keep = (s.keep ?: keptMoves(data, now, s.doubles)).filter { it in now }.take(4)
    val legal = learn.learnset.mapNotNull(data.movesById::get).filter { m ->
        m.id !in NEVER_SUGGESTED && (m.id !in s.bannedMoves || m.id in now) && rules.moveAllowed(m) && !misplacedMove(m.id, share[m.id] ?: 0.0, null, null)
    }
    val attacks = legal.filter { calcSupports(it) && it.id !in FIRST_TURN_MOVES && it.id != "fakeout" } +
        now.mapNotNull(data.movesById::get).filter { calcSupports(it) && it.id !in FIRST_TURN_MOVES && legal.none { l -> l.id == it.id } }

    // --- Each attack's tier on each foe at a reference build: +nature and full points in the stat it attacks with ------------------
    val stats = statsAt50(form.baseStats, me0.sp, me0.nature, data.rules.maxSpPerStat)
    val tiers = HashMap<String, IntArray>()
    fun tiersOf(m: Move): IntArray = tiers.getOrPut(m.id) {
        IntArray(foes.size) { fi ->
            checkCancel()
            val f = foes[fi]
            val st = offenseStat(m)
            val ref = if (m.id in TARGET_ATTACK) me0.copy(moveId = m.id) else me0.copy(moveId = m.id, nature = plusNature(st), sp = me0.sp.with(st, data.rules.maxSpPerStat))
            val d = runCatching { damageOf(data, CalcInputs(ref, f.side, f.field)) }.getOrNull() ?: return@IntArray 0
            if (d.effectiveness == 0.0) 0 else {
                val ko = d.koByUse(2, f.sitrus, accuracy = true)
                when { ko[0] >= META_KO_CHANCE -> 1; ko[1] >= META_KO_CHANCE -> 2; else -> 0 }
            }
        }
    }
    // Balanced (S1): a foe that OHKOs the set as it is and moves first may never take the hit back; its KO counts half.
    val first = BooleanArray(foes.size) { fi ->
        val f = foes[fi]
        val ohkos = f.moves.any { m -> runCatching { damageOf(data, CalcInputs(f.side.copy(moveId = m.id), me0, f.field)).max >= stats.hp }.getOrDefault(false) }
        ohkos && (f.priority > 0 || f.speed > stats.spe != (s.speed == MetaSpeed.TRICK_ROOM))
    }
    fun weight(fi: Int) = if (role == SpreadRole.BALANCED && first[fi]) 0.5 else 1.0
    fun points(tier: Int) = when (tier) { 1 -> 2.0; 2 -> 1.0; else -> 0.0 }
    fun spreadBonus(m: Move) = if (s.doubles && (m.target == "allAdjacentFoes" || m.target == "allAdjacent")) 1.2 else 1.0
    fun setScore(set: List<Move>): Double {
        val atk = set.filter { calcSupports(it) && it.id !in FIRST_TURN_MOVES }
        var sum = 0.0
        for (fi in foes.indices) sum += weight(fi) * (atk.maxOfOrNull { points(tiersOf(it)[fi]) * spreadBonus(it) } ?: 0.0)
        return sum + set.sumOf { share[it.id] ?: 0.0 }
    }

    // --- Role shapes the status part ---------------------------------------------------------------------------------------------
    val chosen = ArrayList<Move>()
    keep.mapNotNullTo(chosen, data.movesById::get)
    fun rank(pool: List<Move>, order: List<String>) = pool.filter { m -> chosen.none { it.id == m.id } }
        .sortedWith(compareBy<Move>({ -(share[it.id] ?: 0.0) }, { order.indexOf(it.id).let { i -> if (i < 0) 99 else i } }, { it.id }))
    fun addStatus(pool: List<Move>, order: List<String>, max: Int) {
        rank(pool, order).take(max).forEach { if (chosen.size < 4) chosen += it }
    }
    val status = legal.filter { it.category == "Status" }
    when (role) {
        SpreadRole.SUPPORT -> {
            val speedIds = if (plan == SpeedPlan.TRICK_ROOM) listOf("trickroom") else listOf("tailwind", "icywind", "electroweb", "thunderwave")
            val order = speedIds + listOf("fakeout", "reflect", "lightscreen", "followme", "ragepowder", "taunt", "encore", "spore", "willowisp", "helpinghand", "partingshot", "snarl", "wideguard")
            val jobs = (status + legal.filter { it.id == "fakeout" || it.id == "icywind" || it.id == "electroweb" || it.id == "snarl" }).distinctBy { it.id }
                .filter { m -> m.id in order || MoveKind.SPEED_CONTROL in MoveKinds.of(m) || m.id in SCREENS }
            addStatus(jobs, order, 3 - chosen.size)
        }
        SpreadRole.STALL, SpreadRole.DEFENSIVE -> {
            addStatus(status.filter { MoveKind.RECOVERY in MoveKinds.of(it) || it.id in RECOVERY_MOVES }, emptyList(), 1)
            val chip = status.filter { it.id in CHIP_STATUS }
            addStatus(chip, CHIP_STATUS.toList(), if (role == SpreadRole.STALL) 2 else 1)
            // Stall keeps one attack, Defensive two.
            val atkPlaces = if (role == SpreadRole.STALL) 1 else 2
            while (chosen.size > 4 - atkPlaces && chosen.size > keep.size) chosen.removeAt(chosen.size - 1)
        }
        SpreadRole.BALANCED -> now.mapNotNull(data.movesById::get).filter { it.category == "Status" && (share[it.id] ?: 0.0) >= LIVE_MOVE_SHARE }
            .forEach { if (chosen.size < 3 && chosen.none { c -> c.id == it.id }) chosen += it }
        SpreadRole.OFFENSE -> Unit
    }

    // --- Attacks, greedy by foes KO'd, never two of one type --------------------------------------------------------------------
    val usable = attacks.distinctBy { it.id }
    while (chosen.size < 4) {
        val types = chosen.filter { calcSupports(it) }.mapTo(HashSet()) { AbilityEffects.typeAfterAbility(ability, it) }
        val base = setScore(chosen)
        val best = usable.filter { m -> chosen.none { it.id == m.id } && AbilityEffects.typeAfterAbility(ability, m) !in types }
            .map { it to setScore(chosen + it) - base }
            .sortedWith(compareBy<Pair<Move, Double>>({ -it.second }, { -(share[it.first.id] ?: 0.0) }, { -(it.first.accuracy ?: 100) }, { -it.first.power }, { it.first.id }))
            .firstOrNull()?.takeIf { it.second > 0.0 || chosen.none { c -> calcSupports(c) } }?.first
        if (best == null) {
            // Nothing adds a KO: the live moves it runs now, then the strongest same-type attack.
            val fill = now.mapNotNull(data.movesById::get).firstOrNull { m -> chosen.none { it.id == m.id } }
                ?: usable.filter { m -> chosen.none { it.id == m.id } && AbilityEffects.typeAfterAbility(ability, m) in form.types && AbilityEffects.typeAfterAbility(ability, m) !in types }
                    .maxByOrNull { it.power } ?: break
            chosen += fill
        } else chosen += best
    }

    // --- What a KO count can't see (owner 2026-12-30) -----------------------------------------------------------------------------
    fun typeOf(m: Move) = AbilityEffects.typeAfterAbility(ability, m)
    fun attack(m: Move) = calcSupports(m) && m.id != "fakeout"
    fun steady(m: Move) = m.id !in FIRST_TURN_MOVES && m.id !in RECHARGE_MOVES && m.id !in SELF_KO_MOVES // it can attack turn after turn
    fun covers(set: List<Move>, old: Move, job: (Move) -> Boolean) = set.any { job(it) && (steady(it) || !steady(old)) }
    val terrain = TERRAIN_SETTERS[ability] ?: Terrain.NONE
    fun quick(m: Move) = attack(m) && m.power >= QUICK_POWER && (m.id == "grassyglide" || effectivePriority(m, ability, 100.0, terrain) > 0)
    // Jobs no count of KOs pays for: the only same-type attack of a type, the only priority attack, a guard for both allies.
    fun unmet(set: List<Move>, old: Move): Boolean = set.none { it.id == old.id } && (
        attack(old) && typeOf(old) in form.types && !covers(set, old) { attack(it) && typeOf(it) == typeOf(old) } ||
            quick(old) && !covers(set, old, ::quick) || old.id in TEAM_GUARDS)
    val nowMoves = now.mapNotNull(data.movesById::get).sortedByDescending(::steady)
    fun open(set: List<Move>) = nowMoves.count { unmet(set, it) }
    // Its place comes from what the set needs least: a new attack without the bonus, a new same-type one, a new status move, an old move.
    fun order(m: Move) = when {
        m.id in now -> 4
        !attack(m) -> if (m.id in RECOVERY_MOVES) 3 else 2
        typeOf(m) in form.types -> 1
        else -> 0
    }
    val jobRole = role == SpreadRole.SUPPORT || role == SpreadRole.STALL // their status moves are what the role is
    for (old in nowMoves) {
        if (!unmet(chosen, old)) continue
        val was = open(chosen)
        val at = chosen.indices.filter { i -> chosen[i].id !in keep && !(jobRole && chosen[i].category == "Status") && open(chosen.toMutableList().also { it[i] = old }) < was }
            .minWithOrNull(compareBy({ order(chosen[it]) }, { i -> tiersOf(chosen[i]).count { t -> t > 0 } })) ?: continue
        chosen[at] = old
    }
    // Moves that must be earned: one most players run, a status move, the only attack that hits both foes.
    fun beaten(set: List<Move>) = foes.indices.count { fi -> set.any { attack(it) && it.id !in FIRST_TURN_MOVES && tiersOf(it)[fi] > 0 } }
    fun earned(m: Move) = (share[m.id] ?: 0.0) >= MOST_PLAYERS || m.category == "Status" || spreadBonus(m) > 1.0 && chosen.none { attack(it) && spreadBonus(it) > 1.0 }
    for (old in nowMoves.sortedByDescending { share[it.id] ?: 0.0 }) {
        if (chosen.any { it.id == old.id } || !earned(old)) continue
        val back = chosen.indices.filter { chosen[it].id !in now && attack(chosen[it]) }.map { i -> chosen.toMutableList().also { it[i] = old } }
            .filter { open(it) <= open(chosen) }.maxByOrNull(::beaten) ?: continue
        if (beaten(chosen) - beaten(back) < WORTH_A_JOB) { chosen.clear(); chosen += back }
    }

    // --- In place order, with a reason for each change and what it gives up -----------------------------------------------------
    val newIds = chosen.map { it.id }
    val added = newIds.filter { it !in now }.toMutableList()
    val placed = now.map { id -> if (id in newIds) id else added.removeFirstOrNull() } + added
    val moves = (placed.filterNotNull() + newIds.filter { it !in placed }).distinct().take(4)
    val newSet = moves.mapNotNull(data.movesById::get)
    val oldSet = now.mapNotNull(data.movesById::get)
    fun bestTier(set: List<Move>, fi: Int): Int =
        set.filter { calcSupports(it) && it.id !in FIRST_TURN_MOVES }.map { tiersOf(it)[fi] }.filter { it > 0 }.minOrNull() ?: 0
    fun better(a: Int, b: Int) = a > 0 && (b == 0 || a < b)
    fun names(list: List<String>) = list.take(3).joinToString(", ") + if (list.size > 3) " +${list.size - 3}" else ""
    val removed = oldSet.filter { o -> newSet.none { it.id == o.id } }
    val adds = newSet.filter { n -> oldSet.none { it.id == n.id } }
    val changes = adds.mapIndexed { k, m ->
        val from = removed.getOrNull(k)?.name
        val reason = if (calcSupports(m) && m.id !in FIRST_TURN_MOVES) {
            val without = newSet - m
            val oh = foes.indices.filter { tiersOf(m)[it] == 1 && better(1, bestTier(without, it)) && better(1, bestTier(oldSet, it)) }.map { foes[it].name }
            val two = foes.indices.filter { tiersOf(m)[it] == 2 && better(2, bestTier(without, it)) && better(2, bestTier(oldSet, it)) }.map { foes[it].name }
            listOfNotNull(
                oh.takeIf { it.isNotEmpty() }?.let { "adds an OHKO on ${names(it)}" },
                two.takeIf { it.isNotEmpty() }?.let { (if (oh.isEmpty()) "adds " else "") + "a 2HKO on ${names(it)}" },
            ).joinToString("; ").ifEmpty { if (spreadBonus(m) > 1.0) "hits both foes" else "same-type damage on the top foes" }
        } else jobWord(m)
        val used = share[m.id]?.takeIf { it >= 0.05 }?.let { " (on ${Math.round(it * 100)}% of sets)" }.orEmpty()
        MoveChange(from, m.name, reason + used)
    } + removed.drop(adds.size).map { MoveChange(it.name, null, "dropped for the role") }
    val lost = ArrayList<String>()
    for (r in removed) {
        if (!calcSupports(r) || r.id in FIRST_TURN_MOVES) { lost += r.name; continue }
        for (fi in foes.indices) {
            val was = bestTier(oldSet, fi)
            val nowTier = bestTier(newSet, fi)
            if (tiersOf(r)[fi] == was && better(was, nowTier)) lost += "${if (was == 1) "OHKO" else "2HKO"} on ${foes[fi].name} (${r.name})"
        }
    }
    val cost = lost.distinct().takeIf { it.isNotEmpty() }?.let { l -> "Gives up: " + l.take(3).joinToString(" · ") + if (l.size > 3) " · ${l.size - 3} more" else "" }
    return MetaMoveSet(moves, changes, cost, setScore(newSet), setScore(oldSet))
}

/** A status move's job in a few words. */
private fun jobWord(m: Move): String {
    val k = MoveKinds.of(m)
    return when {
        MoveKind.TRICK_ROOM in k || MoveKind.TAILWIND in k || MoveKind.SPEED_CONTROL in k -> "speed control"
        MoveKind.FAKE_OUT in k -> "Fake Out pressure"
        m.id in SCREENS -> "screens"
        MoveKind.REDIRECT in k -> "redirection"
        MoveKind.RECOVERY in k || m.id in RECOVERY_MOVES -> "recovery"
        MoveKind.PROTECT in k -> "Protect"
        MoveKind.STATUS in k || m.id in CHIP_STATUS -> "status and chip"
        else -> "disruption"
    }
}

/** What players run on [mon] as the move chooser reads it (moves, abilities and items by share); natures and spreads are not needed. */
fun slotUsageFromMon(data: GameData, mon: app.pokihelp.core.data.meta.UsageMon, live: Boolean, source: String = ""): SlotUsage = SlotUsage(
    moves = mon.moves.mapNotNull { sh -> data.movesById[sh.id]?.let { it to sh.p } },
    abilities = mon.abilities.mapNotNull { sh -> data.abilitiesById[sh.id]?.let { it to sh.p } },
    items = mon.items.mapNotNull { sh -> data.itemsById[sh.id]?.let { it to sh.p } },
    natures = emptyList(), spreads = emptyList(), live = live, source = source, pairingGuessed = false,
)
