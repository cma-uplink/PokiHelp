package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.feature.teams.battleSpecies

/** Attacks that use whichever of the user's Attack and Sp. Atk is higher. */
private val FLEXIBLE_ATTACKS = setOf("photongeyser", "terablast", "terastarstorm")

/** Attacks on their way out (U-turn, Volt Switch, Flip Turn): chip that alone does not decide which stat a set invests in. */
private const val PIVOT_WEIGHT = 0.5

/** From this weight on, a second attacking stat is really used: a nature must not lower it. */
private const val REAL_USE = 2.0

/** Status moves an attacker runs: with any other one, a set with two attacks is a support that may skip attack Stat Points. */
private val ATTACKER_STATUS = PROTECT_MOVES.toSet() + SETUP_MOVES + setOf("substitute", "endure")

/** Moves a Choice item must never lock its holder into: Fake Out fails after the first turn, so its holder is stuck until it switches. */
private val NEVER_LOCKED = PROTECT_MOVES.toSet() + setOf("trickroom", "tailwind", FAKE_OUT)

/** Tried in order when nothing players run on the species fits. */
private val PLAIN_ITEMS = listOf("sitrusberry", "leftovers", "lumberry", "focussash", "lifeorb", "rockyhelmet", "mentalherb", "covertcloak", "clearamulet", "safetygoggles", "shellbell", "whiteherb")

/** What a set's moves say about it: how much it hits with each stat, and its jobs. */
private class SetRead(data: GameData, val slot: TeamSlot) {
    private val form = battleSpecies(data, slot)
    val moves: List<Move> = slot.moves.mapNotNull { it?.let(data.movesById::get) }.distinctBy { it.id }
    val status = moves.filter { it.category == "Status" }
    val attacks = moves.filter { it.category != "Status" && it.id != FAKE_OUT }
    private val hits = attacks.filter { it.power > 0 || it.id in VARIABLE_POWER }
    private val base = form?.baseStats
    private val higher = if ((base?.atk ?: 0) + slot.sp.atk >= (base?.spa ?: 0) + slot.sp.spa) Stat.ATK else Stat.SPA

    /** The user's own stat [m] hits with; null for Foul Play, which uses the foe's Attack. */
    private fun statOf(m: Move): Stat? = when {
        m.id in TARGET_ATTACK -> null
        m.id in DEF_AS_ATTACK -> Stat.DEF
        m.id in FLEXIBLE_ATTACKS -> higher
        m.category == "Physical" -> Stat.ATK
        else -> Stat.SPA
    }

    private val weight: Map<Stat, Double> = hits.mapNotNull { m -> statOf(m)?.let { it to if (m.id in PIVOT_MOVES) PIVOT_WEIGHT else 1.0 } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    fun use(st: Stat): Double = weight[st] ?: 0.0

    /** The stat most of its attacks use: on a tie the one with more Stat Points, then the nature's, then the higher base. */
    val main: Stat? = ATTACK_STATS.filter { use(it) > 0 }.maxWithOrNull(
        compareBy({ use(it) }, { slot.sp[it] }, { if (slot.nature.plus == it) 1 else 0 }, { if (it == higher) 1 else 0 }),
    )
    private val own = hits.count { statOf(it) in ATTACK_STATS }
    /** Three attacks on its own Attack or Sp. Atk, or two and nothing but Protect or setup beside them. */
    val attacker = own >= 3 || own == 2 && moves.none { it.id == FAKE_OUT } && status.all { it.id in ATTACKER_STATUS }
    val trickRoom = moves.any { it.id == "trickroom" }
    val tailwind = moves.any { it.id == "tailwind" }
    val slow = (base?.spe ?: Int.MAX_VALUE) <= SLOW_BASE_SPEED

    /** [slot]'s nature lowers a stat its attacks really use. Speed is judged by the speed plan instead. */
    fun lowersUse(n: Nature): Boolean = n.minus?.let { st ->
        // One attack of each kind and no points in either is chip: a support's nature may lower one of them.
        st != Stat.SPE && use(st) > 0 && (use(st) >= REAL_USE || st == main && (slot.sp[st] > 0 || ATTACK_STATS.none { it != st && use(it) >= use(st) }) || st == Stat.DEF && use(st) >= use(main ?: st))
    } == true

    private companion object { val ATTACK_STATS = listOf(Stat.ATK, Stat.SPA) }
}

private fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed"
}

private fun kindName(s: Stat) = if (s == Stat.ATK) "physical" else "special"

/** Share of a species' sets from which a move that locks its user in ([LOCK_MOVES]) is what players run, so a proposal may run it too. */
internal const val LOCK_SHARE = 0.5
private const val ELECTRO_SHOT = "electroshot"
private const val POWER_HERB = "powerherb"

/**
 * True for a move a proposed set should not run. Outrage and its kind ([LOCK_MOVES]) lock the user in, hit a target it can't choose and
 * leave it confused: only when at least [LOCK_SHARE] of the species' sets run it ([share]). Electro Shot charges a turn without rain
 * ([rain] false) or a Power Herb; [rain] null: the rest of the team is not known yet, so it stays.
 */
internal fun misplacedMove(id: String, share: Double, rain: Boolean?, item: String?): Boolean =
    id in LOCK_MOVES && share < LOCK_SHARE || id == ELECTRO_SHOT && rain == false && item != POWER_HERB

/** The kind of attack [item] raises while it locks its holder in: "Physical" for a Choice Band, "Special" for Choice Specs, else null. */
private fun boostedKind(item: String?): String? = when (item) { "choiceband" -> "Physical"; "choicespecs" -> "Special"; else -> null }

/** An attack of the kind [item] does not raise, on a set the item locks in: a Choice Band Shadow Ball. Moves that switch out are fine. */
internal fun unboostedMove(m: Move, item: String?): Boolean =
    boostedKind(item).let { it != null && m.category != "Status" && m.category != it && m.id !in PIVOT_MOVES }

/** Whether a team of [members] brings rain; null while it has none and is not full, as a later pick may bring it. */
internal fun rainOf(members: List<Member>): Boolean? = when {
    members.any { FIELD_SETTER_ABILITIES[it.ability] == FieldKind.RAIN || it.moveIds.any { m -> FIELD_SETTER_MOVES[m] == FieldKind.RAIN } } -> true
    members.size >= TEAM_SIZE -> false
    else -> null
}

/**
 * [slot] with each [misplacedMove] and each move the app never suggests ([NEVER_SUGGESTED]) replaced, and each [unboostedMove] of a set that has two attacks its item does raise: by the most used move of the same type and category, else by the next most used one, else by
 * the strongest attack of that type and category it learns. Kept places and the user's own moves ([SetContext.ownMoves]) stay. A
 * replacement never makes the item senseless while another one doesn't.
 */
private fun repairedMoves(data: GameData, slot: TeamSlot, c: SetContext): TeamSlot {
    val shares = c.moves ?: return slot
    val learnset = slot.speciesId?.let(data.speciesById::get)?.learnset ?: return slot
    var out = slot
    val raised = boostedKind(slot.item)
    // With fewer than two attacks the item raises, the item is what does not fit.
    val itemFits = raised != null && slot.moves.count { id -> id != null && data.movesById[id]?.let { it.category == raised && it.power > 0 } == true } >= 2
    for (p in slot.moves.indices) {
        val id = slot.moves[p] ?: continue
        val old = data.movesById[id] ?: continue
        val unboosted = itemFits && unboostedMove(old, slot.item)
        if (p in slot.keep || id in c.ownMoves || !unboosted && id !in c.idleMoves && id !in NEVER_SUGGESTED && !misplacedMove(id, shares[id] ?: 0.0, c.rain, slot.item)) continue
        val covered = out.moves.mapNotNullTo(HashSet()) { m -> m?.let(data.movesById::get)?.takeIf { it.category == raised }?.type }
        fun with(m: Move) = out.copy(moves = out.moves.toMutableList().also { it[p] = m.id })
        fun usable(m: Move) = m.id in learnset && m.id !in NEVER_SUGGESTED && m.id !in c.bannedMoves && m.id !in c.idleMoves && m.id !in out.moves && !misplacedMove(m.id, shares[m.id] ?: 0.0, c.rain, slot.item) &&
            (!unboosted || m.category == raised && m.power > 0 && m.id != FAKE_OUT)
        fun alike(m: Move) = if (unboosted) m.type !in covered else m.type == old.type && m.category == old.category
        val used = shares.entries.sortedByDescending { it.value }.mapNotNull { data.movesById[it.key] }.filter(::usable)
        val learned = learnset.mapNotNull(data.movesById::get).filter { usable(it) && alike(it) && it.power > 0 && it.id !in AWKWARD_MOVES }
            .sortedWith(compareBy({ -it.power * (it.accuracy ?: 100) }, { it.id }))
        val order = used.filter { alike(it) && (shares[it.id] ?: 0.0) >= RARE_SHARE } + used + learned
        val next = order.firstOrNull { m -> with(m).let { itemProblem(data, SetRead(data, it), it.item) == null } } ?: order.firstOrNull() ?: continue
        out = with(next)
    }
    return out
}

/** Moves that make use of an Iron Ball on a fast set: they throw it or hand it over. */
private val BALL_MOVES = setOf("fling", "trick", "switcheroo")

/** Why [item] makes no sense on the set, or null. With the team's [plan], an Iron Ball on a set built for Speed needs Trick Room. */
private fun itemProblem(data: GameData, r: SetRead, item: String?, plan: SpeedPlan? = null): String? {
    if (item == null) return null
    val name = data.itemsById[item]?.name ?: item
    val physical = r.attacks.any { it.category == "Physical" }
    val special = r.attacks.any { it.category == "Special" }
    return when {
        item == ASSAULT_VEST && r.status.isNotEmpty() -> "$name blocks ${r.status.first().name}"
        item in setOf("choicespecs", "wiseglasses") && !special -> "$name with no special attack"
        item in setOf("choiceband", "muscleband") && !physical -> "$name with no physical attack"
        item in CHOICE_ITEMS && r.moves.any { it.id in NEVER_LOCKED } -> "$name locks it into ${r.moves.first { it.id in NEVER_LOCKED }.name}"
        item == IRON_BALL && plan != null && plan != SpeedPlan.TRICK_ROOM && plan != SpeedPlan.DUAL && !r.trickRoom &&
            (r.slot.sp.spe > 0 || r.slot.nature.plus == Stat.SPE) && r.moves.none { it.id in BALL_MOVES } -> "$name halves the Speed the set is built for"
        item in setOf("lifeorb", "expertbelt") && r.attacks.isEmpty() -> "$name with no attacks"
        else -> null
    }
}

private fun wasted(r: SetRead, st: Stat): Boolean = r.moves.isNotEmpty() && r.use(st) == 0.0 && (r.slot.sp[st] > 0 || r.slot.nature.plus == st)

/** Min-Speed natures suit no attacker in Tailwind; Gyro Ball wants the low Speed. */
private fun slowInTailwind(r: SetRead, plan: SpeedPlan?): Boolean =
    r.slot.nature.minus == Stat.SPE && r.attacker && !r.trickRoom && (r.tailwind || plan == SpeedPlan.TAILWIND) &&
        plan != SpeedPlan.TRICK_ROOM && plan != SpeedPlan.DUAL && r.moves.none { it.id == "gyroball" }

private fun noPower(r: SetRead): Boolean = r.attacker && r.main != null && r.slot.sp.total > 0 && r.slot.sp[r.main] == 0

private fun fastForNothing(r: SetRead): Boolean = r.trickRoom && r.slot.sp.total > 0 && r.slot.nature.plus == Stat.SPE && r.slot.sp.spe == 0

/** Speed Stat Points, or a Speed nature, beside the Iron Ball that is there to make it slow under its team's Trick Room; or a Speed nature on a Pokémon that is slow anyway. */
private fun fastBall(r: SetRead, plan: SpeedPlan?): Boolean =
    plan == SpeedPlan.TRICK_ROOM && (r.slot.item == IRON_BALL && (r.slot.sp.spe > 0 || r.slot.nature.plus == Stat.SPE) || r.slow && r.slot.nature.plus == Stat.SPE)

/**
 * What makes [slot]'s set senseless, one line each; empty for a set that holds together. It reads the moves' categories (Body Press
 * uses Defense, Foul Play the foe's Attack, Photon Geyser the higher stat) against nature, Stat Points and item. With the team's
 * [plan], a min-Speed attacker on a Tailwind team counts too; without it only the set's own Tailwind does. [bulkRole]: the user asked
 * for a role that puts nothing in attack (Optimize vs meta's Defensive, Stall and Support), so 0 there is no problem.
 */
fun setProblems(data: GameData, slot: TeamSlot, plan: SpeedPlan? = null, bulkRole: Boolean = false): List<String> {
    if (slot.speciesId == null) return emptyList()
    val r = SetRead(data, slot)
    if (r.moves.isEmpty()) return emptyList()
    return buildList {
        for (st in listOf(Stat.ATK, Stat.SPA)) if (wasted(r, st)) {
            if (slot.sp[st] > 0) add("${slot.sp[st]} Stat Points in ${statName(st)} with no ${kindName(st)} attack")
            if (slot.nature.plus == st) add("${slot.nature.displayName} raises ${statName(st)} with no ${kindName(st)} attack")
        }
        if (r.lowersUse(slot.nature)) add("${slot.nature.displayName} lowers ${statName(slot.nature.minus!!)}, which its attacks use")
        val main = r.main
        // A set with no Stat Points at all is unfinished, not senseless.
        if (!bulkRole && noPower(r)) add("No Stat Points in ${statName(main!!)}, which its attacks use")
        itemProblem(data, r, slot.item, plan)?.let(::add)
        if (fastForNothing(r)) add("${slot.nature.displayName} raises Speed with no Speed Stat Points on a Trick Room set")
        if (fastBall(r, plan)) add(if (slot.item == IRON_BALL) "Speed raised beside an Iron Ball on a Trick Room team" else "${slot.nature.displayName} raises Speed on a slow Pokémon of a Trick Room team")
        if (slowInTailwind(r, plan)) add("${slot.nature.displayName} lowers Speed on a Tailwind attacker")
    }
}

/**
 * What a repair may use: the team's speed [plan], the items teammates hold ([taken], Item Clause) and the items players run on the
 * species, most used first ([usual]). Items that may not be suggested go in [taken] too. [keepItem]: the item is not the engine's to change (the user's own, or one locked in place). [bulkRole]: as in [setProblems].
 * [moves]: the share of the species' sets each move is on; with it [misplacedMove]s are replaced ([rain]: the team's, [ownMoves]: the
 * user's own moves, which stay; [bannedMoves]: never the replacement, as the user blocked them). Null leaves every move alone: a foe's
 * set, or the user's. [idleMoves]: replaced too, as the team does nothing for them ([idleTerrainMoves]).
 */
class SetContext(
    val plan: SpeedPlan? = null,
    val taken: Set<String> = emptySet(),
    val usual: List<String> = emptyList(),
    val keepItem: Boolean = false,
    val bulkRole: Boolean = false,
    val moves: Map<String, Double>? = null,
    val rain: Boolean? = null,
    val ownMoves: Set<String> = emptySet(),
    val bannedMoves: Set<String> = emptySet(),
    val idleMoves: Set<String> = emptySet(),
)

/** What players usually put on [slot]'s battle form. */
internal fun DefaultTeamBrain.usualItems(slot: TeamSlot): Set<String> = battleSpecies(data, slot)?.let { choice.usualItems(it.id) }.orEmpty()

/**
 * The ones of [items] that are usual on [slot]'s battle form ([ChoiceUse.usualItems]). With none among them, the usual ones still free
 * (not in [held]), most used first; [items] as they are only when teammates hold every usual one or nobody knows what is usual.
 */
internal fun DefaultTeamBrain.usualFirst(slot: TeamSlot, items: List<String>, held: Set<String>): List<String> {
    val usual = usualItems(slot)
    return items.filter { it in usual }.ifEmpty {
        val shares = usageRowOf(slot)?.items.orEmpty().associate { it.first.id to it.second }
        usual.filter { it !in held && it !in megaStones && it !in bans.items && it in data.itemsById && it !in data.notInChampionsItems && itemMakesSense(data, slot, it) }
            .sortedWith(compareBy({ -(shares[it] ?: 0.0) }, { it }))
    }.ifEmpty { items }
}

/** Attacks that are weak without a terrain, and the terrain each needs. */
private val TERRAIN_ATTACKS = mapOf("expandingforce" to FieldKind.PSYCHIC, "risingvoltage" to FieldKind.ELECTRIC, "grassyglide" to FieldKind.GRASSY)

/** The moves of [slot] that wait for a terrain nobody on the full team [members] sets; none while a place is open. */
internal fun idleTerrainMoves(slot: TeamSlot, members: List<Member>): Set<String> {
    if (members.size < TEAM_SIZE) return emptySet()
    val set = members.flatMapTo(HashSet()) { m -> listOfNotNull(FIELD_SETTER_ABILITIES[m.ability]) + m.moveIds.mapNotNull { FIELD_SETTER_MOVES[it] } }
    return TERRAIN_ATTACKS.filter { (id, f) -> id in slot.moves && f !in set }.keys
}

/** True when [item] is a terrain seed and nobody on the full team [members] sets its terrain: it would never do anything. */
internal fun idleSeed(item: String?, members: List<Member>): Boolean {
    val field = TERRAIN_SEEDS[item] ?: return false
    return members.size == TEAM_SIZE && members.none { m -> FIELD_SETTER_ABILITIES[m.ability] == field || m.moveIds.any { FIELD_SETTER_MOVES[it] == field } }
}

/** Each move's share of sets, for [SetContext.moves]. */
internal val SlotUsage?.moveShares: Map<String, Double> get() = this?.moves.orEmpty().associate { it.first.id to it.second }

/**
 * [slot] with its [setProblems] fixed by the least change, or [slot] itself when it has none. Only a move out of place
 * ([misplacedMove], with [SetContext.moves]) changes, and first. Attack Stat Points
 * no attack uses go to the stat its attacks do use, else to bulk; an attacker with none there takes them from its defences, then HP,
 * so its Speed benchmark stays (a Trick Room set gives up Speed first). The nature follows, and a min-Speed nature stays min-Speed.
 */
fun repairSet(data: GameData, proposed: TeamSlot, context: SetContext = SetContext()): TeamSlot {
    val slot = repairedMoves(data, proposed, context)
    if (setProblems(data, slot, context.plan, context.bulkRole).isEmpty()) return slot
    val r = SetRead(data, slot)
    val sp = repairedSp(r, data.rules.maxSpPerStat, context.bulkRole, fastBall(r, context.plan))
    val fixed = slot.copy(sp = sp, nature = repairedNature(r, sp, context.plan, context.bulkRole))
    if (context.keepItem || itemProblem(data, r, slot.item, context.plan) == null) return fixed
    return fixed.copy(item = repairedItem(data, r, context))
}

private fun repairedSp(r: SetRead, per: Int, bulkRole: Boolean, ball: Boolean): Stats {
    val v = Stat.entries.associateWithTo(LinkedHashMap()) { r.slot.sp[it] }
    var spare = 0
    for (st in listOf(Stat.ATK, Stat.SPA)) if (r.use(st) == 0.0) { spare += v.getValue(st); v[st] = 0 }
    if (ball) { spare += v.getValue(Stat.SPE); v[Stat.SPE] = 0 }
    fun give(st: Stat) { val d = minOf(spare, per - v.getValue(st)); v[st] = v.getValue(st) + d; spare -= d }
    val main = r.main
    val bigger = if (v.getValue(Stat.DEF) >= v.getValue(Stat.SPD)) Stat.DEF else Stat.SPD
    val smaller = if (bigger == Stat.DEF) Stat.SPD else Stat.DEF
    // Wasted attack points go to a stat two attacks use, on a support too; only an attacker takes points off its bulk for them.
    if (!bulkRole && main != null && (r.attacker || r.use(main) >= REAL_USE)) {
        if (r.attacker && v.getValue(main) == 0 && spare == 0) {
            val other = if (main == Stat.ATK) Stat.SPA else Stat.ATK
            val slow = r.trickRoom || r.slot.nature.minus == Stat.SPE
            for (st in listOfNotNull(other, Stat.SPE.takeIf { slow }, smaller, bigger, Stat.HP)) {
                val d = minOf(per - spare, v.getValue(st))
                v[st] = v.getValue(st) - d; spare += d
            }
        }
        give(main)
    }
    for (st in listOf(Stat.HP, bigger, smaller)) give(st)
    if (!ball && !r.trickRoom && r.slot.nature.minus != Stat.SPE) give(Stat.SPE)
    return Stats(v.getValue(Stat.HP), v.getValue(Stat.ATK), v.getValue(Stat.DEF), v.getValue(Stat.SPA), v.getValue(Stat.SPD), v.getValue(Stat.SPE))
}

private fun repairedNature(r: SetRead, sp: Stats, plan: SpeedPlan?, bulkRole: Boolean): Nature {
    val now = r.slot.nature
    val main = r.main
    val attackStats = listOf(Stat.ATK, Stat.SPA)
    val ball = fastBall(r, plan)
    val badPlus = now.plus in attackStats && r.use(now.plus!!) == 0.0 || fastForNothing(r) || ball && now.plus == Stat.SPE || !bulkRole && noPower(r) && now.plus != Stat.SPE && now.plus != main
    val badMinus = r.lowersUse(now) || slowInTailwind(r, plan)
    val slow = now.minus == Stat.SPE && !slowInTailwind(r, plan) || fastForNothing(r) || ball
    if (!badPlus && !badMinus && (now.minus == Stat.SPE) == slow) return now
    val bulk = if (sp.def >= sp.spd) Stat.DEF else Stat.SPD
    // A nature that raises one attacking stat and lowers the one the set hits with is turned round.
    val turned = !bulkRole && badMinus && now.plus in attackStats && now.plus != main && main != null
    val plus = when {
        turned -> main!!
        !badPlus -> now.plus!!
        main != null && !bulkRole && (r.attacker || sp[main] > 0 || now.plus in attackStats) -> main
        else -> bulk
    }
    val minus = if (slow) Stat.SPE else {
        val idle = attackStats.filter { it != plus && r.use(it) < REAL_USE && it != main }.minByOrNull { r.use(it) }
        idle ?: (if (plus == Stat.DEF) Stat.SPD else if (plus == Stat.SPD) Stat.DEF else if (sp.def <= sp.spd && r.use(Stat.DEF) == 0.0) Stat.DEF else Stat.SPD)
    }
    return CHAMPIONS_NATURES.first { it.plus == plus && it.minus == minus }
}

private fun repairedItem(data: GameData, r: SetRead, c: SetContext): String? {
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val mirror = mapOf("choicespecs" to "choiceband", "choiceband" to "choicespecs", "wiseglasses" to "muscleband", "muscleband" to "wiseglasses")[r.slot.item]
        ?.takeIf { it !in CHOICE_ITEMS || it in c.usual }
    return (listOfNotNull(mirror) + c.usual + PLAIN_ITEMS).firstOrNull {
        it !in c.taken && it !in stones && it != r.slot.item && it in data.itemsById && it !in data.notInChampionsItems && itemProblem(data, r, it, c.plan) == null
    }
}

/** Whether [item] would make sense on [slot]: a suggested item must. */
fun itemMakesSense(data: GameData, slot: TeamSlot, item: String): Boolean = itemProblem(data, SetRead(data, slot), item) == null

/** [next] in [was]'s place has no problem ([setProblems]) that [was] did not have already; another Pokémon must have none. */
internal fun noNewProblem(data: GameData, was: TeamSlot, next: TeamSlot): Boolean {
    if (next == was) return true
    val now = setProblems(data, next)
    return now.isEmpty() || was.speciesId == next.speciesId && setProblems(data, was).containsAll(now)
}

/**
 * Member [i] of [team] repaired with what the brain knows: teammates' items and rain, the species' usage and, with [readPlan], the team's
 * speed plan. [ownMoves]: the user's own moves, which stay.
 */
internal fun DefaultTeamBrain.sensible(team: List<TeamSlot>, i: Int, keepItem: Boolean = false, readPlan: Boolean = false, ownMoves: Set<String> = emptySet()): TeamSlot {
    val slot = team[i]
    if (slot.speciesId == null) return slot
    val plan = if (readPlan) pickPlan(membersOf(team.filterIndexed { j, _ -> j != i })) else null
    val taken = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNullTo(HashSet()) { it.item }
    val usage = builds.usageOf(slot)
    // Rain matters only to an Electro Shot user: member facts are read for no other set.
    val rain = if (ELECTRO_SHOT in slot.moves) rainOf(membersOf(team)) else null
    val idle = if (slot.moves.any { it in TERRAIN_ATTACKS }) idleTerrainMoves(slot, membersOf(team)) else emptySet()
    return repairSet(data, slot, SetContext(plan, taken + bans.items, usage?.items?.map { it.first.id }.orEmpty(), keepItem, moves = usage.moveShares, rain = rain, ownMoves = ownMoves, bannedMoves = bans.moves, idleMoves = idle))
}

/** Every member of [team] in [which] repaired in turn, so two repairs never pick the same item. */
internal fun DefaultTeamBrain.sensibleTeam(team: List<TeamSlot>, which: Collection<Int> = team.indices.toList(), readPlan: Boolean = false): List<TeamSlot> {
    var out = team
    for (i in which) { val s = sensible(out, i, readPlan = readPlan); if (s !== out[i]) out = out.toMutableList().also { it[i] = s } }
    return out
}
