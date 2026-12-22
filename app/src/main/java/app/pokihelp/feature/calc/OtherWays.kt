package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat

/** What one Other ways row changes on the searched side (spec 2026-12-22, reverse calc other ways). */
sealed interface WayChange {
    /** "Choice Band", "Multiscale (ability)", "After Swords Dance (+2 Atk)", "Choice Band + Tough Claws (ability)". */
    val label: String

    /** [id] null: "No item", standing for every item that only takes the current one away (none of them does anything itself). */
    data class HeldItem(val id: String?, val name: String) : WayChange {
        override val label: String get() = name
    }

    data class NewAbility(val id: String, val name: String) : WayChange {
        override val label: String get() = "$name (ability)"
    }

    /** [stages] of [stat] from using [moveId] once (Simple already doubled). */
    data class Setup(val moveId: String, val moveName: String, val stat: Stat, val stages: Int) : WayChange {
        override val label: String get() = "After $moveName (+$stages ${stat.short})"
    }

    data class ItemAndAbility(val item: HeldItem, val ability: NewAbility) : WayChange {
        override val label: String get() = "${item.name} + ${ability.label}"
    }
}

/** One row: the [change], the fewest-SP [plan] that reaches the goal with it, that plan's searched SP ([cost]) and a trade-off [note]. */
data class OtherWay(val change: WayChange, val plan: SpPlan, val cost: Int, val note: String?)

/**
 * The Other ways card for one Reverse answer. [side] is the searched side and [stat] its searched stat. [rows] all reach the goal and
 * beat the current setup, in [WAY_ORDER]. [nearMiss] is set only when neither the current setup nor any row reaches it: the change
 * that comes closest, in the Closest wording ("Choice Band · Closest: 32 Atk SP (Adamant): OHKO 87% of the time.").
 */
data class OtherWays(val side: CalcSide, val goal: ReverseGoal, val stat: Stat, val rows: List<OtherWay>, val nearMiss: String?)

/** Rows the card shows before "Show all". */
const val OTHER_WAYS_SHOWN = 5

/** At most two item-plus-ability pairs are shown. */
const val OTHER_WAYS_PAIRS = 2

/**
 * Stage changes of the setup moves Other ways tries, each used once; the move data has no boost fields. Belly Drum, Fillet Away
 * and Clangorous Soul cost HP and Geomancy takes two turns, so "needs a turn" would not be their whole cost: they are left out.
 * Order breaks ties between moves with the same stage (Swords Dance before Shell Smash, which lowers both defences).
 */
internal val SETUP_MOVES: Map<String, Map<Stat, Int>> = linkedMapOf(
    "swordsdance" to mapOf(Stat.ATK to 2),
    "nastyplot" to mapOf(Stat.SPA to 2),
    "tailglow" to mapOf(Stat.SPA to 3),
    "irondefense" to mapOf(Stat.DEF to 2),
    "acidarmor" to mapOf(Stat.DEF to 2),
    "barrier" to mapOf(Stat.DEF to 2),
    "cottonguard" to mapOf(Stat.DEF to 3),
    "amnesia" to mapOf(Stat.SPD to 2),
    "dragondance" to mapOf(Stat.ATK to 1, Stat.SPE to 1),
    "bulkup" to mapOf(Stat.ATK to 1, Stat.DEF to 1),
    "calmmind" to mapOf(Stat.SPA to 1, Stat.SPD to 1),
    "quiverdance" to mapOf(Stat.SPA to 1, Stat.SPD to 1, Stat.SPE to 1),
    "coil" to mapOf(Stat.ATK to 1, Stat.DEF to 1),
    "victorydance" to mapOf(Stat.ATK to 1, Stat.DEF to 1, Stat.SPE to 1),
    "takeheart" to mapOf(Stat.SPA to 1, Stat.SPD to 1),
    "cosmicpower" to mapOf(Stat.DEF to 1, Stat.SPD to 1),
    "defendorder" to mapOf(Stat.DEF to 1, Stat.SPD to 1),
    "stockpile" to mapOf(Stat.DEF to 1, Stat.SPD to 1),
    "noretreat" to mapOf(Stat.ATK to 1, Stat.DEF to 1, Stat.SPA to 1, Stat.SPD to 1, Stat.SPE to 1),
    "shiftgear" to mapOf(Stat.ATK to 1, Stat.SPE to 2),
    "tidyup" to mapOf(Stat.ATK to 1, Stat.SPE to 1),
    "howl" to mapOf(Stat.ATK to 1),
    "honeclaws" to mapOf(Stat.ATK to 1),
    "meditate" to mapOf(Stat.ATK to 1),
    "sharpen" to mapOf(Stat.ATK to 1),
    "workup" to mapOf(Stat.ATK to 1, Stat.SPA to 1),
    "growth" to mapOf(Stat.ATK to 1, Stat.SPA to 1), // +2 each in Sun (setupStage)
    "harden" to mapOf(Stat.DEF to 1),
    "withdraw" to mapOf(Stat.DEF to 1),
    "defensecurl" to mapOf(Stat.DEF to 1),
    "charge" to mapOf(Stat.SPD to 1),
    "shellsmash" to mapOf(Stat.ATK to 2, Stat.SPA to 2, Stat.SPE to 2, Stat.DEF to -1, Stat.SPD to -1),
)

/** Stages [moveId] gives [stat] once, in [weather]; 0 when it gives none. */
internal fun setupStage(moveId: String, stat: Stat, weather: Weather): Int {
    val n = SETUP_MOVES[moveId]?.get(stat) ?: return 0
    return if (moveId == "growth" && weather == Weather.SUN) 2 * n else n
}

/** The trade-off notes the spec lists, and only those. */
internal fun itemNote(id: String?): String? = when {
    id == null -> null
    id == "choiceband" || id == "choicespecs" || id == "choicescarf" -> "locks you into one move"
    id == "assaultvest" -> "no status moves"
    id == "lifeorb" -> "loses 10% HP per attack"
    id == "focussash" -> "only from full HP; breaks after"
    id.endsWith("berry") || id.endsWith("gem") -> "one use"
    else -> null
}

/** Sturdy works like a Focus Sash that never breaks, so it gets the same "from full HP" warning as Multiscale's. */
internal fun abilityNote(id: String): String? = when (id) {
    "multiscale", "shadowshield" -> "only at full HP"
    "sturdy" -> "only from full HP"
    else -> null
}

internal fun wayNote(change: WayChange): String? = when (change) {
    is WayChange.HeldItem -> itemNote(change.id)
    is WayChange.NewAbility -> abilityNote(change.id)
    is WayChange.Setup -> "needs a turn"
    is WayChange.ItemAndAbility -> listOfNotNull(itemNote(change.item.id), abilityNote(change.ability.id)).joinToString("; ").ifEmpty { null }
}

private fun kindRank(change: WayChange): Int = when (change) {
    is WayChange.HeldItem -> 0
    is WayChange.NewAbility -> 1
    is WayChange.Setup -> 2
    is WayChange.ItemAndAbility -> 3
}

/** "No item" before a named item that does no better: dropping the current item is the plainer reading. */
private fun namedItem(change: WayChange): Boolean = change is WayChange.HeldItem && change.id != null

/** Fewest SP first; ties go to single changes, items before abilities before setup, then by name. */
internal val WAY_ORDER: Comparator<OtherWay> = compareBy({ it.cost }, { kindRank(it.change) }, { namedItem(it.change) }, { it.change.label })

/** The rows on screen: the first [OTHER_WAYS_SHOWN], or all of them once "Show all" is tapped. */
fun shownWays(rows: List<OtherWay>, all: Boolean): List<OtherWay> = if (all) rows else rows.take(OTHER_WAYS_SHOWN)

/** "Show all (7)", or null when every row already shows. */
fun showAllLabel(rows: List<OtherWay>): String? = if (rows.size > OTHER_WAYS_SHOWN) "Show all (${rows.size})" else null

/** The row's second line: the plan line Reverse uses, then the note. "Adamant: 4 Atk SP → 177 Atk · locks you into one move". */
fun wayPlanLine(way: OtherWay, ways: OtherWays, base: Stats, maxSpPerStat: Int): String =
    listOfNotNull(planLine(way.plan, ways.stat, ways.goal, base, maxSpPerStat), way.note).joinToString(" · ")

/** The whole row as one line (content description, Use's spoken text): "Choice Band · Adamant: 4 Atk SP → 177 Atk · locks you into one move". */
fun wayLine(way: OtherWay, ways: OtherWays, base: Stats, maxSpPerStat: Int): String =
    "${way.change.label} · ${wayPlanLine(way, ways, base, maxSpPerStat)}"

private fun sideOf(inputs: CalcInputs, which: CalcSide): Side = if (which == CalcSide.ATTACKER) inputs.attacker else inputs.defender

private fun withSide(inputs: CalcInputs, which: CalcSide, change: (Side) -> Side): CalcInputs =
    if (which == CalcSide.ATTACKER) inputs.copy(attacker = change(inputs.attacker)) else inputs.copy(defender = change(inputs.defender))

/** The calc after [change] on [which], and the defender stages it raises (the calc has no defender stage control). */
internal data class Trial(val inputs: CalcInputs, val defenderBoosts: Map<Stat, Int> = emptyMap())

/**
 * [inputs] with [change] made on [which] the way the calc's own controls make it: an ability as the ability picker sets it
 * (condition switch off, Intimidate on only for Intimidate, a weather or terrain setter sets the field), an attacker's setup
 * onto the boost stepper. Statuses the new ability blocks are cleared, as the screen does.
 */
internal fun withChange(data: GameData, inputs: CalcInputs, which: CalcSide, change: WayChange): Trial = when (change) {
    is WayChange.HeldItem -> Trial(withLegalStatuses(withSide(inputs, which) { it.copy(item = change.id) }, data))
    is WayChange.NewAbility -> Trial(withLegalStatuses(withAbility(inputs, data, which, change.id), data))
    is WayChange.Setup ->
        if (which == CalcSide.ATTACKER) Trial(withSide(inputs, which) { it.copy(boost = (it.boost + change.stages).coerceIn(-6, 6)) })
        else Trial(inputs, mapOf(change.stat to change.stages))
    is WayChange.ItemAndAbility -> {
        val withItem = withChange(data, inputs, which, change.item).inputs
        withChange(data, withItem, which, change.ability)
    }
}

/** Why Use is off on [way], or null when it can be used: the calc has no defender stage, so a defender's setup can't be applied. */
fun wayUseBlocked(ways: OtherWays, way: OtherWay): String? =
    if (way.change is WayChange.Setup && ways.side == CalcSide.DEFENDER) "The calc has no defender stages" else null

/**
 * What one row shows and says. The Use button never gets a disabled reason: PixelButton would then turn into a full-width
 * column and leave the change label no width. A row whose Use is off says why on its own line ([offNote]) and out loud instead.
 */
data class WayRowParts(
    val label: String, val plan: String, val offNote: String?, val useEnabled: Boolean, val useSpoken: String, val description: String,
)

fun wayRowParts(ways: OtherWays, way: OtherWay, base: Stats, maxSpPerStat: Int): WayRowParts {
    val why = wayUseBlocked(ways, way)?.replaceFirstChar(Char::lowercaseChar)
    val label = way.change.label
    val off = why?.let { "Use off: $it" }
    return WayRowParts(
        label = label, plan = wayPlanLine(way, ways, base, maxSpPerStat), offNote = off, useEnabled = why == null,
        useSpoken = if (why == null) "Use $label" else "Use $label, off: $why",
        description = wayLine(way, ways, base, maxSpPerStat) + (off?.let { ". $it" } ?: ""),
    )
}

/** What Use does for [way]: its change on the searched side, then its nature and SP. Nothing for a row whose Use is off ([wayUseBlocked]). */
fun applyWay(data: GameData, inputs: CalcInputs, ways: OtherWays, way: OtherWay): CalcInputs =
    if (wayUseBlocked(ways, way) != null) inputs
    else withSide(withChange(data, inputs, ways.side, way.change).inputs, ways.side) { it.copy(nature = way.plan.nature, sp = way.plan.sp) }

/**
 * Whether Other ways has anything to try for this answer: not when SP can't matter (Foul Play's KO, which uses the target's
 * Attack) or when the goal is met with no SP to save (an immune target).
 */
fun otherWaysApply(goal: ReverseGoal, moveId: String, base: ReverseResult): Boolean =
    !(goal == ReverseGoal.KO && moveId in TARGET_ATTACK) && !(base.alreadyMet && base.plans.isEmpty())

/** The result as the KO program reads it, minus the notes and accuracy (which it ignores): equal means the change did nothing. */
private fun MoveDamage.bare(): MoveDamage = copy(
    hits = hits.map { it.copy(effects = emptyList(), accuracy = null) },
    later = later.map { it.copy(effects = emptyList(), accuracy = null) },
    struck = struck.map { it.copy(effects = emptyList(), accuracy = null) },
    accuracy = null, multiAccuracy = false,
)

/**
 * Other ways to reach [goal] (spec 2026-12-22): every item ([calcItems]; none for a Mega or the holder of its stone), the side's
 * other legal abilities, and its best setup move are each tried alone with the existing search, current and boosting nature, as
 * Reverse does. Item plus ability pairs are tried only when no single change reaches the goal. The engine decides: a change that
 * leaves the damage as it is skips the search, and only rows that beat the current setup ([base]) are kept. [checkCancel] runs
 * before every trial calc. Null when SP can't matter (Foul Play's KO) or the goal is met with no SP to save (an immune target).
 */
fun otherWays(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int, base: ReverseResult, checkCancel: () -> Unit = {}): OtherWays? {
    val move = data.movesById.getValue(inputs.attacker.moveId!!)
    if (!otherWaysApply(goal, move.id, base)) return null
    val stat = if (goal == ReverseGoal.SURVIVE) defenseStat(move) else offenseStat(move)
    val which = if (goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val side = sideOf(inputs, which)
    val species = data.speciesById.getValue(side.speciesId)
    val boosting = boostingNature(species.baseStats, stat)
    fun cost(sp: Stats) = if (goal == ReverseGoal.SURVIVE) sp.hp + sp[stat] else sp[stat]
    val toBeat = base.plans.minOfOrNull { cost(it.sp) }

    fun print(t: Trial): Pair<MoveDamage, Boolean> {
        checkCancel()
        return damageOf(data, t.inputs, defenderBoosts = t.defenderBoosts).bare() to (t.inputs.defender.item == "sitrusberry")
    }
    val basePrint = print(Trial(inputs))
    // Items that leave the same damage behind search alike (on a Sitrus holder nearly every other item only loses the
    // berry), so items, and pairs with the same ability, share one search per result; abilities and setup search alone.
    val prints = HashMap<WayChange, Pair<MoveDamage, Boolean>>()
    fun shareKey(c: WayChange, t: Trial): Any = when (c) {
        is WayChange.HeldItem -> Triple(prints.getValue(c), t.defenderBoosts, null)
        is WayChange.ItemAndAbility -> Triple(prints.getValue(c), t.defenderBoosts, c.ability.id)
        else -> c
    }
    // Only plans that beat the current setup are kept, so none that cost as much is searched for; the boosting nature must save SP.
    fun search(t: Trial): SpPlan? {
        val nature = sideOf(t.inputs, which).nature
        fun run(n: Nature, below: Int) = if (goal == ReverseGoal.SURVIVE) bulkToSurvive(data, t.inputs, hits, n, t.defenderBoosts, below, checkCancel)
        else powerToKo(data, t.inputs, hits, n, below, checkCancel)
        val limit = toBeat ?: Int.MAX_VALUE
        val keep = run(nature, limit)?.let { SpPlan(nature, it) }
        val other = if (nature.plus == stat) null else run(boosting, keep?.let { cost(it.sp) } ?: limit)?.let { SpPlan(boosting, it) }
        return other ?: keep
    }

    val items = if (species.isMega || isOwnMegaStone(data, side.item, species)) emptyList<WayChange.HeldItem>() else calcItems(data)
        .filter { it.id != side.item && (it.id != "focussash" || goal == ReverseGoal.SURVIVE && hits == 1) }
        .map { WayChange.HeldItem(it.id, it.name) }
    val current = abilityOf(side, species)
    val abilities = speciesAbilities(species).filter { it != current && it !in data.notInChampionsAbilities }
        .map { WayChange.NewAbility(it, abilityById(data, it).name) }
    val setup = setupFor(data, inputs, which, side, species.learnset, stat, current)

    // (change, trial) for every change the engine says does something.
    fun printOf(c: WayChange, t: Trial) = prints.getOrPut(c) { print(t) }
    fun tryAll(changes: List<WayChange>) = changes.mapNotNull { c ->
        val t = withChange(data, inputs, which, c)
        (c to t).takeIf { printOf(c, t) != basePrint }
    }
    // An item that leaves the same result as holding nothing does nothing itself: it only drops the current item (a harmful
    // Iron Ball, a Scarf before a Gyro Ball). Those collapse into one "No item" row instead of a row per item.
    val noItem = WayChange.HeldItem(null, "No item").takeIf { items.isNotEmpty() && side.item != null }
    val bareItems = noItem?.let { n -> printOf(n, withChange(data, inputs, which, n)) }
    val ownItems = items.filter { c -> bareItems == null || printOf(c, withChange(data, inputs, which, c)) != bareItems }
    val changed = tryAll(listOfNotNull(noItem) + ownItems + abilities + listOfNotNull(setup))
    val searched = HashMap<Any, SpPlan?>()
    fun rowsOf(tried: List<Pair<WayChange, Trial>>): List<OtherWay> {
        if (toBeat == 0) return emptyList() // nothing costs less than no SP
        return tried.mapNotNull { (c, t) ->
            val plan = searched.getOrPut(shareKey(c, t)) { search(t) } ?: return@mapNotNull null
            val n = cost(plan.sp)
            if (toBeat != null && n >= toBeat) null else OtherWay(c, plan, n, wayNote(c))
        }
    }
    // A named item must beat "No item": one that only matches it (a Focus Sash on a Pokémon Earthquake can't touch once its Iron
    // Ball is gone) works by dropping the current item, not by its own effect.
    val singles = rowsOf(changed).let { found ->
        val dropOnly = found.firstOrNull { it.change == noItem }?.cost
        found.filter { dropOnly == null || !namedItem(it.change) || it.cost < dropOnly }
    }.sortedWith(WAY_ORDER)
    var pairsTried = emptyList<Pair<WayChange, Trial>>()
    // Pairs only when nothing reaches the goal now: then any single change that reached it would have beaten the current setup.
    val rows = if (singles.isNotEmpty() || toBeat != null) singles else {
        val heldItems = changed.map { it.first }.filterIsInstance<WayChange.HeldItem>()
        pairsTried = tryAll(heldItems.flatMap { item -> abilities.map { WayChange.ItemAndAbility(item, it) } })
        rowsOf(pairsTried).sortedWith(WAY_ORDER).take(OTHER_WAYS_PAIRS)
    }
    val nearMiss = if (rows.isNotEmpty() || toBeat != null) null else {
        val here = closestOf(data, inputs, goal, hits, stat, boosting, checkCancel = checkCancel).rank
        val near = HashMap<Any, Closest>()
        (changed + pairsTried).map { (c, t) -> c to near.getOrPut(shareKey(c, t)) { closestOf(data, t.inputs, goal, hits, stat, boosting, t.defenderBoosts, checkCancel) } }
            .filter { it.second.rank < here }
            .minWithOrNull(compareBy({ it.second.rank }, { kindRank(it.first) }, { namedItem(it.first) }, { it.first.label }))
            ?.let { (c, closest) -> "${c.label} · ${closest.text}" }
    }
    return OtherWays(which, goal, stat, rows, nearMiss)
}

/**
 * The side's best setup move for [stat] from its learnset: the most stages, ties to [SETUP_MOVES] order. Simple doubles the
 * stages; Contrary would lower the stat, so none. An attacker's stages stop at +6. Null when no move raises [stat] or nothing is left to add.
 */
internal fun setupFor(data: GameData, inputs: CalcInputs, which: CalcSide, side: Side, learnset: List<String>, stat: Stat, ability: String): WayChange.Setup? {
    if (ability == "contrary") return null
    val weather = battleField(data, inputs).weather
    val (id, n) = SETUP_MOVES.keys.filter { it in learnset && it in data.movesById }
        .map { it to setupStage(it, stat, weather) }.filter { it.second > 0 }
        .maxByOrNull { it.second } ?: return null // maxBy keeps the first of equals: table order
    val raw = if (ability == "simple") 2 * n else n
    // The attacker's stepper stops at +6: the label says what the move really adds from here.
    val stages = if (which == CalcSide.ATTACKER) minOf(raw, 6 - side.boost) else raw
    if (stages <= 0) return null
    return WayChange.Setup(id, data.movesById.getValue(id).name, stat, stages)
}
