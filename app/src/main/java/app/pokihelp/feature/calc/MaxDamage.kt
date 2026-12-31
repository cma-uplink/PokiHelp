package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.hitChance
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.feature.teams.megaTeamForm

/** One build the Max damage card offers: what to apply to the attacker and what it does to the defender. */
data class DamageBuild(
    val speciesId: String, val nature: Nature, val sp: Stats, val item: String?,
    val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val spLeft: Int,
    /** S4: Optimize vs meta's new moveset; null keeps the set's moves. */
    val moves: List<String>? = null,
)

/**
 * The Max damage card (owner 2026-12-27): for the live attacker, move and defender, the nature, Stat Points and item that do the most
 * ([best]), the fewest points that keep its sure KO ([fewest], [fewestHits] 1 or 2), and a base form's own Mega when that does more
 * ([mega]). [stat]: the attacking stat searched (null when points can't change it: Foul Play). [lockedStone]: a Mega's stone, so the
 * item stays. [accuracy]: the move's chance to hit. [bothFoes]: a Doubles spread move hitting both foes (×0.75 each).
 */
data class MaxDamage(
    val stat: Stat?, val now: DamageBuild, val best: DamageBuild?, val alreadyBest: Boolean, val fewest: DamageBuild?, val fewestHits: Int?,
    val mega: DamageBuild?, val lockedStone: String?, val accuracy: Double, val bothFoes: Boolean, val immune: Boolean, val notes: List<String>,
)

private fun Stats.with(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

/**
 * The nature that raises [stat] and keeps the side's own lowered stat (Quiet stays −Speed, so a Trick Room build stays slow); a side
 * that lowers nothing, or lowers [stat], lowers its weaker attacking stat instead ([boostingNature]).
 */
fun damageNature(current: Nature, stat: Stat, base: Stats): Nature = when {
    current.plus == stat -> current
    current.minus != null && current.minus != stat -> Nature.entries.first { it.plus == stat && it.minus == current.minus }
    else -> boostingNature(base, stat)
}

/**
 * [sp] with [v] in [stat], cut back to the rules' total: first the other attacking stat, then the bigger defence, the other defence,
 * HP, and Speed last (it decides who moves first).
 */
fun spWithin(sp: Stats, stat: Stat, v: Int, base: Stats, total: Int): Stats {
    var s = sp.with(stat, v)
    var over = s.total - total
    val defs = if (s.def >= s.spd) listOf(Stat.DEF, Stat.SPD) else listOf(Stat.SPD, Stat.DEF)
    val order = (listOf(if (stat == Stat.ATK) Stat.SPA else Stat.ATK) + (if (stat == Stat.DEF) listOf(Stat.SPA) else emptyList()) + defs + listOf(Stat.HP, Stat.SPE))
        .filter { it != stat }.distinct()
    for (st in order) {
        if (over <= 0) break
        val cut = minOf(s[st], over)
        s = s.with(st, s[st] - cut)
        over -= cut
    }
    return s
}

/** Better first: the fewest hits to KO, then the higher chance, then more damage. */
private fun koRank(ko: KoResult?): Double = if (ko == null) 99.0 else ko.hits - ko.chance * 0.999

/** A way to the fewest-points KO: item, nature and points in the attacking stat. */
private class Way(val item: String?, val nature: Nature, val v: Int)

/**
 * The Max damage card for [inputs]. Every legal item the calc can work out is tried (Mega Stones only as a base form's own Mega);
 * Choice items only when the set (when known) has no status move and players run them on it ([choiceItems]). Weather, terrain, abilities and spread damage come from the calc's own
 * field. Deterministic; [checkCancel] runs before each trial calc.
 */
fun maxDamage(data: GameData, inputs: CalcInputs, choiceItems: Set<String> = CHOICE_ITEMS, checkCancel: () -> Unit = {}): MaxDamage {
    val a = inputs.attacker
    val species = data.speciesById.getValue(a.speciesId)
    val move = data.movesById.getValue(requireNotNull(a.moveId) { "the attacker always has a move" })
    val rules = data.rules
    val sitrus = inputs.defender.item == "sitrusberry"
    fun eval(side: Side): DamageBuild {
        checkCancel()
        val d = damageOf(data, inputs.copy(attacker = side), side)
        return DamageBuild(side.speciesId, side.nature, side.sp, side.item, d.minPercent, d.maxPercent, koOf(d, sitrus), rules.maxSpTotal - side.sp.total)
    }
    val now = eval(a)
    val accuracy = hitChance(move, abilityOf(a, species))
    val bothFoes = inputs.field.doubles && move.target in SPREAD_TARGETS && inputs.field.spreadHitsMultiple
    val immune = damageOf(data, inputs).effectiveness == 0.0
    val locked = species.megaItem?.takeIf { species.isMega }
    val notes = ArrayList<String>()
    if (immune) return MaxDamage(null, now, null, false, null, null, null, locked, accuracy, bothFoes, true, notes)
    val stat = offenseStat(move).takeIf { move.id !in TARGET_ATTACK }
    val base = species.baseStats
    val nature = stat?.let { damageNature(a.nature, it, base) } ?: a.nature
    val sp = stat?.let { spWithin(a.sp, it, rules.maxSpPerStat, base, rules.maxSpTotal) } ?: a.sp
    val status = a.setMoves.mapNotNull(data.movesById::get).firstOrNull { it.category == "Status" }
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val items: List<String?> = if (locked != null) listOf(locked) else (listOf(a.item, null) + calcItems(data).map { it.id })
        .filter { it == null || it !in data.notInChampionsItems && it !in stones }
        .filter { it == a.item || it !in CHOICE_ITEMS || status == null && it in choiceItems }
        .distinct()
    if (locked != null) notes += "Mega: item stays ${itemName(data, locked)}"
    else if (status != null) notes += "Choice items left out: it runs ${status.name}"
    else (if (move.category == "Physical") "choiceband" else "choicespecs").takeIf { it !in choiceItems && it != a.item }
        ?.let { notes += "${itemName(data, it)} left out: few players run it on ${app.pokihelp.core.domain.displayName(species)}" }
    fun cost(item: String?) = when (item) { a.item -> 0; null -> 1; "lifeorb" -> 2; in CHOICE_ITEMS -> 3; else -> 1 }
    val order = compareBy<DamageBuild>({ koRank(it.ko) }, { -(it.minPercent + it.maxPercent) }, { cost(it.item) }, { it.item.orEmpty() })
    val tried = items.map { eval(a.copy(nature = nature, sp = sp, item = it)) }.sortedWith(order)
    var best = tried.first()
    val alreadyBest = order.compare(now, best) <= 0
    if (alreadyBest) best = now // never worse than the build it has
    if (best.item in CHOICE_ITEMS && a.setMoves.isEmpty()) notes += "${itemName(data, best.item)} locks it into one move"

    // Fewest points that keep a sure KO in the fewest hits the best build is sure of (OHKO, else 2HKO).
    val bestSide = a.copy(speciesId = best.speciesId, nature = best.nature, sp = best.sp, item = best.item)
    val hits = (1..2).firstOrNull { h -> koWithin(data, inputs.copy(attacker = bestSide), h) >= SURE_KO }
    var fewest: DamageBuild? = null
    if (hits != null && stat != null) {
        val reach = tried.filter { b -> koWithin(data, inputs.copy(attacker = a.copy(nature = nature, sp = sp, item = b.item)), hits) >= SURE_KO }.take(8)
        val ways = reach.flatMap { b -> listOf(nature, a.nature).distinct().mapNotNull { n ->
            firstTrue(0, rules.maxSpPerStat) { v ->
                checkCancel()
                koWithin(data, inputs.copy(attacker = a.copy(nature = n, sp = spWithin(a.sp, stat, v, base, rules.maxSpTotal), item = b.item)), hits) >= SURE_KO
            }?.let { Way(b.item, n, it) }
        } }
        val pick = ways.minWithOrNull(compareBy<Way>({ it.v }, { it.nature != a.nature }, { it.item != best.item }, { cost(it.item) }, { it.item.orEmpty() }))
        if (pick != null && (pick.v < best.sp[stat] || pick.item != best.item || pick.nature != best.nature)) {
            fewest = eval(a.copy(nature = pick.nature, sp = spWithin(a.sp, stat, pick.v, base, rules.maxSpTotal), item = pick.item))
        }
    }

    // A base form's own Mega, when it does more than the best item.
    val mega = if (locked != null || stat == null) null else data.species
        .filter { m -> m.isMega && m.megaItem != null && m.megaItem !in data.notInChampionsItems && megaTeamForm(data, m) == species.id }
        .filter { m -> moveOptions(data, m).any { it.supported && it.move.id == move.id } }
        .map { m -> eval(a.copy(speciesId = m.id, item = m.megaItem, ability = null, nature = damageNature(a.nature, stat, m.baseStats), sp = sp)) }
        .minWithOrNull(order)?.takeIf { order.compare(it, best) < 0 }
    return MaxDamage(stat, now, best, alreadyBest, fewest, hits, mega, locked, accuracy, bothFoes, false, notes)
}

/** "Modest · 32 SpA · Choice Specs" (the searched stat's points; "Mega Camerupt" first for a Mega build). */
fun damageBuildLine(data: GameData, b: DamageBuild, stat: Stat?, mega: Boolean = false): String {
    val who = if (mega) app.pokihelp.core.domain.displayName(data.speciesById.getValue(b.speciesId)) + " · " else ""
    val points = stat?.let { " · ${b.sp[it]} ${it.short}" }.orEmpty()
    val item = if (mega) "" else " · ${itemName(data, b.item)}"
    return "$who${b.nature.displayName}$points$item"
}

/** "85–101% · 12.5% OHKO", "52–61% · 2HKO". */
fun damageBuildResult(b: DamageBuild): String = "${formatRange(b.minPercent, b.maxPercent)} · ${app.pokihelp.core.domain.damage.badgeText(b.ko)}"
