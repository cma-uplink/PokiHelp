package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.RESIST_BERRY
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.isPriorityBlock
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.EndOfTurn
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.core.domain.pro.prep.OddsInput
import app.pokihelp.core.domain.pro.prep.OddsTurn
import app.pokihelp.core.domain.pro.prep.koOdds
import kotlin.math.roundToInt

/** S3: a near-miss hint costs at most this many Stat Points. */
const val NEAR_MISS_SP = 8

/** Who acts first in the trade (S1): the foe (so the hit must be lived), my Pokémon, or a Speed tie (lived to be safe). */
enum class TradeOrder { FOE_FIRST, ME_FIRST, TIE }

/** The turn order and its words: "Kingambit moves first: Sucker Punch has priority", "Incineroar moves first (112 vs 85): no need to survive". */
data class OrderCheck(val order: TradeOrder, val text: String)

/** One build in the trade: its nature and whole spread, how many of 16 rolls it lives the foe's hit, how many of 16 its hit KOs. */
data class TradePlan(val nature: Nature, val sp: Stats, val lives: Int, val kos: Int)

/**
 * S1 "Live it, then KO back" on the calc: the calc's attacker is the foe with its move; the defender is my Pokémon with its own move
 * ([Side.moveId]). [plan]: the cheapest nature and HP / defence / attack split that does both (only the KO when it moves first), Speed
 * and the other points kept; null when nothing in the budget does, then [closest] and [reason] say how near it gets and why, and
 * [options] what an item or a partner changes. [hint]: S3's one-line near miss for the build as it is.
 */
data class TradeResult(
    val order: OrderCheck, val defStat: Stat, val offStat: Stat?, val now: TradePlan, val plan: TradePlan?, val alreadyMet: Boolean,
    val closest: TradePlan?, val reason: String?, val options: List<String>, val hint: String?, val line: String, val multiHit: Boolean,
    val foeName: String, val foeMove: String, val myName: String, val myMove: String,
    /** The hit back as the set is now, "69.3–82.2%"; null when it has no effect. */
    val backRange: String? = null, val step: TradeStep? = null,
)

/** What gets the trade done or nearer, with its Use: a build ([plan]) or a held item ([item]). "Closest" · "Choice Band · 80.2–95.0%". */
data class TradeStep(val label: String, val title: String, val plan: SpPlan? = null, val item: String? = null)

private fun name(data: GameData, side: Side) = displayName(data.speciesById.getValue(side.speciesId))

/** Partner screens and support belong to one side of the calc: my own hit back on the foe gets none of them. */
private fun bareField(inputs: CalcInputs, helping: Boolean) =
    inputs.field.copy(reflect = false, lightScreen = false, auroraVeil = false, friendGuard = false, helpingHand = helping && inputs.field.doubles)

/** The calc turned round for my hit back: I attack with my move, the foe defends. [myTailwind]: my side's Tailwind. */
internal fun backInputs(data: GameData, inputs: CalcInputs, myTailwind: Boolean = false, helping: Boolean = false): CalcInputs = inputs.copy(
    attacker = asAttacker(data, inputs.defender), defender = asDefender(data, inputs.attacker), field = bareField(inputs, helping), tailwind = myTailwind, compare = null, foe2 = null, ally = null,
)

/**
 * Who moves first (S1): priority first (Prankster, Gale Wings, Triage, Grassy Glide counted), and a priority move stopped by Armor Tail,
 * Queenly Majesty, Dazzling (holder or ally) or Psychic Terrain does nothing; then Speed with both sides' Tailwind, Trick Room, Iron
 * Ball, Scarf, paralysis and weather speed abilities ([sideSpeed]).
 */
fun tradeOrder(data: GameData, inputs: CalcInputs, myTailwind: Boolean = false): OrderCheck {
    val foe = inputs.attacker
    val me = inputs.defender
    val foeMove = data.movesById.getValue(foe.moveId!!)
    val foeName = name(data, foe)
    val myName = name(data, me)
    val hit = damageOf(data, inputs)
    if (isPriorityBlock(hit.hits.firstOrNull()?.blockedBy)) {
        return OrderCheck(TradeOrder.ME_FIRST, "$foeName's ${foeMove.name} is blocked by ${blockedReason(data, hit)}: no need to survive")
    }
    val myMove = me.moveId?.let(data.movesById::get) ?: return OrderCheck(TradeOrder.FOE_FIRST, "$myName has no attack to hit back with")
    val fp = calcPriority(data, inputs, foe, foeMove)
    val mp = calcPriority(data, backInputs(data, inputs, myTailwind), me, myMove)
    if (fp > mp) return OrderCheck(TradeOrder.FOE_FIRST, "$foeName moves first: ${foeMove.name} has priority")
    if (mp > fp) return OrderCheck(TradeOrder.ME_FIRST, "$myName moves first: ${myMove.name} has priority, no need to survive")
    val fs = sideSpeed(data, inputs, foe, inputs.tailwind, foe)
    val ms = sideSpeed(data, inputs, me, myTailwind, foe)
    val room = if (inputs.trickRoom) ", Trick Room" else ""
    return when {
        fs == ms -> OrderCheck(TradeOrder.TIE, "Speed tie at $ms$room: survive to be safe")
        (ms > fs) != inputs.trickRoom -> OrderCheck(TradeOrder.ME_FIRST, "$myName moves first ($ms vs $fs$room): no need to survive")
        else -> OrderCheck(TradeOrder.FOE_FIRST, "$foeName moves first ($fs vs $ms$room)")
    }
}

/** Rolls of 16 from a chance: 0 or 16 only when exact, so a 1-in-16 risk never reads as safe. */
internal fun of16(p: Double): Int = when {
    p >= SURE_KO -> 16
    p <= 0.0 -> 0
    else -> (p * 16).roundToInt().coerceIn(1, 15)
}

private fun withNature(side: Side, n: Nature, sp: Stats) = side.copy(nature = n, sp = sp)

/** The natures S1 tries: the set's own, then +defence and +attack ones that lower the attacking stat it doesn't use; never one that moves Speed. */
internal fun tradeNatures(me: Side, base: Stats, defStat: Stat, offStat: Stat?): List<Nature> {
    if (me.nature.plus == Stat.SPE || me.nature.minus == Stat.SPE) return listOf(me.nature)
    val minus = when (offStat) {
        Stat.ATK -> Stat.SPA
        Stat.SPA -> Stat.ATK
        else -> if (base.atk <= base.spa) Stat.ATK else Stat.SPA
    }
    val boosted = listOfNotNull(defStat, offStat).filter { it != minus }.mapNotNull { plus -> Nature.entries.firstOrNull { it.plus == plus && it.minus == minus } }
    return (listOf(me.nature) + boosted).distinct()
}

/** The S1 search on one set of inputs (a partner or item trial is its own search). */
private class Search(val data: GameData, val inputs: CalcInputs, val myTailwind: Boolean, val helping: Boolean, val checkCancel: () -> Unit) {
    val r = data.rules
    val me = inputs.defender
    val foeMove = data.movesById.getValue(inputs.attacker.moveId!!)
    val myMove = data.movesById.getValue(me.moveId!!)
    val defStat = defenseStat(foeMove)
    val offStat: Stat? = if (myMove.id in TARGET_ATTACK) null else offenseStat(myMove)
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    fun liveP(n: Nature, sp: Stats): Double { checkCancel(); return koWithin(data, inputs.copy(defender = withNature(me, n, sp)), 1) }
    fun koP(n: Nature, sp: Stats): Double { checkCancel(); return koWithin(data, backInputs(data, inputs.copy(defender = withNature(me, n, sp)), myTailwind, helping), 1) }
    fun plan(n: Nature, sp: Stats) = TradePlan(n, sp, 16 - of16(liveP(n, sp)), of16(koP(n, sp)))

    /**
     * [sp] with the points the cheapest split freed spent again on bulk: HP, the hit's defence, then the other defence, each to the
     * cap (only more bulk, so it still lives and the hit back is unchanged). Nobody applies a spread that leaves points unused.
     */
    fun fill(sp: Stats): Stats {
        var out = sp
        val other = if (defStat == Stat.DEF) Stat.SPD else Stat.DEF
        for (st in listOf(Stat.HP, defStat, other)) out = set(out, st, minOf(r.maxSpPerStat, out[st] + (r.maxSpTotal - out.total)))
        return out
    }

    /** The cheapest build with [n] and its searched SP (HP + defence + attack), or null. [mustLive]: false when it moves first. */
    fun cheapest(n: Nature, mustLive: Boolean): Pair<Stats, Int>? {
        if (!mustLive) {
            if (offStat == null) return if (koP(n, me.sp) >= SURE_KO) me.sp to 0 else null
            val bare = set(me.sp, offStat, 0)
            val a = firstTrue(0, minOf(r.maxSpPerStat, r.maxSpTotal - bare.total)) { koP(n, set(bare, offStat, it)) >= SURE_KO } ?: return null
            return set(bare, offStat, a) to a
        }
        var base = set(set(me.sp, Stat.HP, 0), defStat, 0)
        val a = if (offStat == null) { if (koP(n, base) >= SURE_KO) 0 else return null }
        else firstTrue(0, minOf(r.maxSpPerStat, r.maxSpTotal - base.total)) { koP(n, set(base, offStat, it)) >= SURE_KO } ?: return null
        if (offStat != null) base = set(base, offStat, a)
        val bulk = bulkToSurvive(data, inputs.copy(defender = withNature(me, n, base)), 1, n, checkCancel = checkCancel) ?: return null
        return bulk to (bulk.hp + bulk[defStat] + a)
    }

    /** The nearest build with [n] when none does both: all-in on the hit back then the most bulk left, or the least bulk that lives then the most attack. */
    fun nearest(n: Nature): TradePlan {
        val base = set(set(me.sp, Stat.HP, 0), defStat, 0)
        val free = minOf(r.maxSpPerStat, r.maxSpTotal - base.total)
        val a = offStat?.let { st -> firstTrue(0, free) { koP(n, set(base, st, it)) >= SURE_KO } ?: free } ?: 0
        val withA = offStat?.let { set(base, it, a) } ?: base
        val room = r.maxSpTotal - withA.total
        val koFirst = (0..minOf(r.maxSpPerStat, room)).map { hp -> set(set(withA, Stat.HP, hp), defStat, minOf(r.maxSpPerStat, room - hp)) }
            .minBy { liveP(n, it) }.let { plan(n, it) }
        val zeroA = offStat?.let { set(base, it, 0) } ?: base
        val liveFirst = bulkToSurvive(data, inputs.copy(defender = withNature(me, n, zeroA)), 1, n, checkCancel = checkCancel)
            ?.let { bulk -> plan(n, offStat?.let { set(bulk, it, r.maxSpPerStat) } ?: bulk) }
        return listOfNotNull(koFirst, liveFirst).maxWith(compareBy({ it.lives + it.kos }, { if (it.lives == 16) 1 else 0 }))
    }
}

/** The best plan over [natures] (fewest searched SP; ties keep the earlier nature, the set's own first). */
private fun bestOf(s: Search, natures: List<Nature>, mustLive: Boolean): TradePlan? =
    natures.mapNotNull { n -> s.cheapest(n, mustLive)?.let { (sp, cost) -> Triple(n, sp, cost) } }.minByOrNull { it.third }
        ?.let { (n, sp, _) -> s.plan(n, s.fill(sp)) }

private fun pct(v: Double) = "${v.roundToInt()}%"

/**
 * S1 on the calc's live inputs (attacker = the foe, defender = my Pokémon with its move). Null when either side has no attack.
 * [checkCancel] runs before every trial calc.
 */
fun liveThenKo(data: GameData, inputs: CalcInputs, myTailwind: Boolean = false, checkCancel: () -> Unit = {}): TradeResult? {
    val me = inputs.defender
    if (me.moveId == null || inputs.attacker.moveId == null) return null
    val s = Search(data, inputs, myTailwind, false, checkCancel)
    val order = tradeOrder(data, inputs, myTailwind)
    val mustLive = order.order != TradeOrder.ME_FIRST
    val species = data.speciesById.getValue(me.speciesId)
    val natures = tradeNatures(me, species.baseStats, s.defStat, s.offStat)
    val now = s.plan(me.nature, me.sp)
    val met = (!mustLive || now.lives == 16) && now.kos == 16
    val plan = bestOf(s, natures, mustLive)
    val multi = damageOf(data, inputs).hits.size > 1 || damageOf(data, backInputs(data, inputs, myTailwind)).hits.size > 1
    var closest: TradePlan? = null
    var reason: String? = null
    var options = emptyList<String>()
    if (plan == null) {
        closest = if (mustLive) natures.map { s.nearest(it) }.maxWith(compareBy({ it.lives + it.kos }, { if (it.lives == 16) 1 else 0 }))
        else s.plan(natures.last(), s.offStat?.let { s.set(me.sp, it, data.rules.maxSpPerStat) } ?: me.sp)
        reason = tradeReason(data, s, natures, mustLive, myTailwind)
        options = tradeOptions(data, inputs, myTailwind, mustLive, checkCancel)
    }
    val hint = if (met) null else listOfNotNull(
        if (mustLive && now.lives < 16) nearMissSurvive(data, inputs, 1, checkCancel = checkCancel)?.let { "To live it: $it" } else null,
        if (now.kos < 16) nearMissKo(data, backInputs(data, inputs, myTailwind), 1, checkCancel = checkCancel)?.let { "To KO back: $it" } else null,
    ).joinToString(" · ").ifEmpty { null }
    val foeName = name(data, inputs.attacker)
    val back = damageOf(data, backInputs(data, inputs, myTailwind))
    return TradeResult(
        order, s.defStat, s.offStat, now, plan, met, closest, reason, options, hint,
        tradeLine(now, mustLive, s.foeMove.name, multi), multi, foeName, s.foeMove.name, name(data, me), s.myMove.name,
        if (back.effectiveness == 0.0) null else formatRange(back.minPercent, back.maxPercent), if (met) null else tradeStep(s, now, plan, closest, mustLive, back.maxPercent),
    )
}

/** The build that does both; else, while the hit back is short, the item that hits hardest and lives as often as now; else the closest build. */
private fun tradeStep(s: Search, now: TradePlan, plan: TradePlan?, closest: TradePlan?, mustLive: Boolean, backMax: Double): TradeStep? {
    val stats = listOfNotNull(Stat.HP, s.defStat, s.offStat)
    fun title(p: TradePlan) = "${p.nature.displayName} \u00b7 ${spNeeds(p.sp, stats)}"
    if (plan != null) return TradeStep("Does both", title(plan), SpPlan(plan.nature, plan.sp))
    val species = s.data.speciesById.getValue(s.me.speciesId)
    if (now.kos < 16 && backMax > 0.0 && !species.isMega && !isOwnMegaStone(s.data, s.me.item, species)) {
        listOf("lifeorb", if (s.myMove.category == "Physical") "choiceband" else "choicespecs").filter { it != s.me.item && it in s.data.itemsById }.mapNotNull { id ->
            val trial = s.inputs.copy(defender = s.me.copy(item = id))
            if (mustLive && 16 - of16(koWithin(s.data, trial, 1)) < now.lives) return@mapNotNull null
            damageOf(s.data, backInputs(s.data, trial, s.myTailwind)).takeIf { it.maxPercent > backMax }?.let { id to it }
        }.maxByOrNull { it.second.maxPercent }?.let { (id, d) -> return TradeStep("Closest", "${itemName(s.data, id)} \u00b7 ${formatRange(d.minPercent, d.maxPercent)}", item = id) }
    }
    return closest?.takeIf { it.nature != s.me.nature || it.sp != s.me.sp }?.let { TradeStep("Closest", title(it), SpPlan(it.nature, it.sp)) }
}

/** "Lives Kowtow Cleave (14 of 16 rolls), then OHKOs it (16 of 16)"; moving first: "Moves first, then never OHKOs it". */
fun tradeLine(p: TradePlan, mustLive: Boolean, foeMove: String, multi: Boolean): String {
    fun word(n: Int) = if (multi) "${(n * 100 / 16.0).roundToInt()}%" else "$n of 16"
    val hit = if (p.kos == 0) "never OHKOs it" else "OHKOs it (${word(p.kos)})"
    val live = if (!mustLive) "Moves first" else if (p.lives == 0) "Never lives $foeMove" else "Lives $foeMove (${word(p.lives)}${if (multi) "" else " rolls"})"
    return "$live, then $hit"
}

/**
 * When my Pokémon (the defender) moves against the attacker and [second], by priority then Speed: "Garchomp moves before both", "... after
 * both", or "... before Incineroar, after Basculegion-M". A Speed tie counts as after. Null when it has no attack.
 */
fun turnOrder(data: GameData, inputs: CalcInputs, second: Side, myTailwind: Boolean): String? {
    val me = inputs.defender
    val myMove = me.moveId?.let(data.movesById::get) ?: return null
    val foes = listOf(inputs.attacker, second)
    val first = foes.filter { foe ->
        val at = inputs.copy(attacker = foe)
        val fp = calcPriority(data, at, foe, data.movesById.getValue(foe.moveId!!))
        val mp = calcPriority(data, backInputs(data, at, myTailwind), me, myMove)
        val fs = sideSpeed(data, at, foe, inputs.tailwind, foe)
        val ms = sideSpeed(data, at, me, myTailwind, foe)
        if (mp != fp) mp > fp else ms != fs && (ms > fs) != inputs.trickRoom
    }
    val mine = name(data, me)
    return when (first.size) {
        0 -> "$mine moves after both"
        foes.size -> "$mine moves before both"
        else -> "$mine moves before ${name(data, first.single())}, after ${name(data, foes.first { it !== first.single() })}"
    }
}

/** Why no build does both: the hit back can't OHKO, no spread lives the hit, or the two need more points than the budget leaves. */
private fun tradeReason(data: GameData, s: Search, natures: List<Nature>, mustLive: Boolean, myTailwind: Boolean): String {
    val r = data.rules
    val me = s.me
    val foe = name(data, s.inputs.attacker)
    val back = backInputs(data, s.inputs, myTailwind)
    val strong = natures.firstOrNull { it.plus == s.offStat } ?: natures.first()
    val full = s.offStat?.let { s.set(me.sp, it, r.maxSpPerStat) } ?: me.sp
    val dmg = damageOf(data, back.copy(attacker = withNature(me, strong, full)))
    if (dmg.effectiveness == 0.0) return blockedReason(data, dmg)?.let { "${s.myMove.name} can't hit $foe: $it" } ?: "${s.myMove.name} has no effect on $foe"
    if (s.koP(strong, full) < SURE_KO) {
        val stat = s.offStat?.let { " at ${r.maxSpPerStat} ${it.short} SP (${strong.displayName})" }.orEmpty()
        return "${s.myMove.name} can't OHKO $foe every time: ${pct(dmg.minPercent)}–${pct(dmg.maxPercent)}$stat"
    }
    if (!mustLive) return "Not within ${r.maxSpPerStat} SP per stat and ${r.maxSpTotal} in total"
    val zero = s.offStat?.let { s.set(me.sp, it, 0) } ?: me.sp
    val bulky = natures.firstOrNull { it.plus == s.defStat } ?: natures.first()
    val live = bulkToSurvive(data, s.inputs.copy(defender = withNature(me, bulky, zero)), 1, bulky)
    if (live == null) {
        val max = s.set(s.set(zero, Stat.HP, r.maxSpPerStat), s.defStat, r.maxSpPerStat)
        val top = damageOf(data, s.inputs.copy(defender = withNature(me, bulky, max))).maxPercent
        return "No spread lives $foe's ${s.foeMove.name}: top roll ${pct(top)} at full bulk"
    }
    val a = s.offStat?.let { st -> val bare = s.set(me.sp, st, 0); firstTrue(0, r.maxSpPerStat) { s.koP(strong, s.set(bare, st, it)) >= SURE_KO } } ?: 0
    val others = Stat.entries.filter { it != Stat.HP && it != s.defStat && it != s.offStat }.sumOf { me.sp[it] }
    return "Living it needs ${live.hp + live[s.defStat]} SP and the OHKO $a; only ${r.maxSpTotal - others} are free beside its other stats"
}

/** Other ways when no spread does both (S1): an Intimidate partner, Helping Hand, a resist berry or Assault Vest, a stronger item. */
private fun tradeOptions(data: GameData, inputs: CalcInputs, myTailwind: Boolean, mustLive: Boolean, checkCancel: () -> Unit): List<String> {
    val me = inputs.defender
    val species = data.speciesById.getValue(me.speciesId)
    val foeMove = data.movesById.getValue(inputs.attacker.moveId!!)
    val myMove = data.movesById.getValue(me.moveId!!)
    val canItem = !species.isMega && !isOwnMegaStone(data, me.item, species)
    val trials = ArrayList<Triple<String, CalcInputs, Boolean>>()
    if (mustLive && foeMove.category == "Physical") trials += Triple(intimidateHint(data, inputs), inputs.copy(attacker = inputs.attacker.copy(intimidated = inputs.attacker.intimidated + 1)), false)
    if (inputs.field.doubles) trials += Triple("With Helping Hand", inputs, true)
    if (canItem) {
        val eff = damageOf(data, inputs).effectiveness
        RESIST_BERRY[foeMove.type]?.takeIf { mustLive && eff > 1.0 && it in data.itemsById && it != me.item }
            ?.let { trials += Triple("Holding ${itemName(data, it)}", inputs.copy(defender = me.copy(item = it)), false) }
        if (mustLive && foeMove.category == "Special" && me.item != "assaultvest") trials += Triple("Holding Assault Vest", inputs.copy(defender = me.copy(item = "assaultvest")), false)
        listOf("lifeorb", if (myMove.category == "Physical") "choiceband" else "choicespecs").filter { it != me.item && it in data.itemsById }
            .forEach { trials += Triple("Holding ${itemName(data, it)}", inputs.copy(defender = me.copy(item = it)), false) }
    }
    val out = ArrayList<String>()
    for ((label, trial, helping) in trials) {
        if (out.size >= 3) break
        val s = Search(data, trial, myTailwind, helping, checkCancel)
        val p = bestOf(s, tradeNatures(trial.defender, species.baseStats, s.defStat, s.offStat), mustLive) ?: continue
        out += "$label: ${p.nature.displayName} ${spWords(p.sp)} does both"
    }
    return out
}

/** "HP 12 · Def 4 · Atk 20" (zero stats left out). */
internal fun spWords(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "no SP" }

// --- S3: near misses --------------------------------------------------------------------------------------------------------------

/**
 * [sp] with [adds] added, kept legal: each stat at most [maxPer], the total at most [maxTotal] by taking the rest from the [donors] stat
 * that has the most points. Null when that can't be done. Second: the donor stat, when one gave points.
 */
internal fun addSp(sp: Stats, adds: Map<Stat, Int>, donors: List<Stat>, maxPer: Int, maxTotal: Int): Pair<Stats, Stat?>? {
    var out = sp
    for ((st, v) in adds) {
        val nv = out[st] + v
        if (nv > maxPer) return null
        out = statsWith(out, st, nv)
    }
    val over = out.total - maxTotal
    if (over <= 0) return out to null
    val donor = donors.filter { it !in adds.keys }.maxByOrNull { out[it] } ?: return null
    if (out[donor] < over) return null
    return statsWith(out, donor, out[donor] - over) to donor
}

internal fun statsWith(sp: Stats, st: Stat, v: Int): Stats = when (st) {
    Stat.HP -> sp.copy(hp = v); Stat.ATK -> sp.copy(atk = v); Stat.DEF -> sp.copy(def = v)
    Stat.SPA -> sp.copy(spa = v); Stat.SPD -> sp.copy(spd = v); Stat.SPE -> sp.copy(spe = v)
}

private fun hitsWord(hits: Int) = if (hits == 1) "survives" else "survives $hits hits"

/**
 * The near-miss label for one more Intimidate on [inputs]' attacker. None in force yet: "With a partner's Intimidate". Already one
 * (the defender's own, or drops the attacker took): "With a second Intimidate (−2 Atk)", the stage counted through the attacker's ability.
 */
internal fun intimidateHint(data: GameData, inputs: CalcInputs): String {
    val already = inputs.attacker.intimidated.coerceAtLeast(0) + if (intimidates(data, inputs.defender)) 1 else 0
    if (already == 0) return "With a partner's Intimidate"
    val nth = listOf("second", "third", "fourth", "fifth", "sixth").getOrElse(already - 1) { "another" }
    val atk = (dropBoosts(data, inputs.attacker.copy(intimidated = already + 1))[Stat.ATK] ?: 0).coerceIn(-6, 6)
    val stage = if (atk < 0) " (\u2212${-atk} Atk)" else ""
    return "With a $nth Intimidate$stage"
}
private fun koWord(hits: Int) = if (hits == 1) "OHKO" else "${hits}HKO"

/**
 * S3 for the defender of [inputs] against [hits] uses: the smallest change that makes it live every roll, in one line, or null when it
 * already does or nothing small fixes it. In order: at most [NEAR_MISS_SP] more HP and defence SP (taken from another stat when the
 * budget is full, which the line names; Speed is never touched), an item swap (Sitrus Berry over two hits, the move's resist berry,
 * Assault Vest) unless [takenItems] (Item Clause) holds it, then partner support (Intimidate, the screen for the hit).
 * "+3 HP SP → survives 16 of 16", "+2 HP, +1 Def SP (from Atk) → survives 16 of 16", "Sitrus Berry → survives 2 hits", "With a partner's Intimidate: survives".
 */
fun nearMissSurvive(data: GameData, inputs: CalcInputs, hits: Int, takenItems: Set<String> = emptySet(), checkCancel: () -> Unit = {}): String? {
    val me = inputs.defender
    val move = data.movesById[inputs.attacker.moveId] ?: return null
    fun p(i: CalcInputs): Double { checkCancel(); return koWithin(data, i, hits) }
    if (p(inputs) == 0.0) return null
    val r = data.rules
    val def = defenseStat(move)
    val donors = listOf(Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD).filter { it != def }
    for (k in 1..NEAR_MISS_SP) for (h in k downTo 0) {
        val adds = mapOf(Stat.HP to h, def to k - h).filterValues { it > 0 }
        val (sp, donor) = addSp(me.sp, adds, donors, r.maxSpPerStat, r.maxSpTotal) ?: continue
        if (p(inputs.copy(defender = me.copy(sp = sp))) == 0.0) {
            val words = adds.entries.joinToString(", ") { "+${it.value} ${it.key.short}" }
            return "$words SP${donor?.let { " (from ${it.short})" }.orEmpty()} → ${hitsWord(hits)}${if (hits == 1) " 16 of 16" else ""}"
        }
    }
    val species = data.speciesById.getValue(me.speciesId)
    if (!species.isMega && !isOwnMegaStone(data, me.item, species)) {
        val eff = damageOf(data, inputs).effectiveness
        val items = listOfNotNull("sitrusberry".takeIf { hits >= 2 }, RESIST_BERRY[move.type]?.takeIf { eff > 1.0 }, "assaultvest".takeIf { move.category == "Special" })
            .filter { it != me.item && it !in takenItems && it in data.itemsById }
        for (it in items) if (p(inputs.copy(defender = me.copy(item = it))) == 0.0) return "${itemName(data, it)} → ${hitsWord(hits)}"
    }
    if (move.category == "Physical" && p(inputs.copy(attacker = inputs.attacker.copy(intimidated = inputs.attacker.intimidated + 1))) == 0.0) return "${intimidateHint(data, inputs)}: ${hitsWord(hits)}"
    if (inputs.field.doubles) {
        val physical = move.category == "Physical"
        val already = if (physical) inputs.field.reflect else inputs.field.lightScreen
        val screen = if (physical) inputs.field.copy(reflect = true) else inputs.field.copy(lightScreen = true)
        if (!already && p(inputs.copy(field = screen)) == 0.0) return "With ${if (physical) "Reflect" else "Light Screen"}: ${hitsWord(hits)}"
    }
    return null
}

/**
 * S3 for the attacker of [inputs]: the smallest change that makes its move KO within [hits] uses every roll. At most [NEAR_MISS_SP]
 * more SP in the stat it attacks with (taken from another stat, never Speed, when the budget is full), then an item (Life Orb, the
 * Choice item) unless [takenItems] holds it, then Helping Hand. "+4 Atk SP → OHKO 16 of 16", "Life Orb → 2HKO 16 of 16", "With Helping Hand: OHKO 16 of 16".
 */
fun nearMissKo(data: GameData, inputs: CalcInputs, hits: Int, takenItems: Set<String> = emptySet(), checkCancel: () -> Unit = {}): String? {
    val me = inputs.attacker
    val move = data.movesById[me.moveId] ?: return null
    fun p(i: CalcInputs): Double { checkCancel(); return koWithin(data, i, hits) }
    if (p(inputs) >= SURE_KO || damageOf(data, inputs).effectiveness == 0.0) return null
    val r = data.rules
    val done = "${koWord(hits)} 16 of 16"
    if (move.id !in TARGET_ATTACK) {
        val st = offenseStat(move)
        val donors = listOf(Stat.HP, Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD).filter { it != st }
        for (k in 1..NEAR_MISS_SP) {
            val (sp, donor) = addSp(me.sp, mapOf(st to k), donors, r.maxSpPerStat, r.maxSpTotal) ?: break
            if (p(inputs.copy(attacker = me.copy(sp = sp))) >= SURE_KO) return "+$k ${st.short} SP${donor?.let { " (from ${it.short})" }.orEmpty()} → $done"
        }
    }
    val species = data.speciesById.getValue(me.speciesId)
    if (!species.isMega && !isOwnMegaStone(data, me.item, species)) {
        val items = listOf("lifeorb", if (move.category == "Physical") "choiceband" else "choicespecs").filter { it != me.item && it !in takenItems && it in data.itemsById }
        for (it in items) if (p(inputs.copy(attacker = me.copy(item = it))) >= SURE_KO) return "${itemName(data, it)} → $done"
    }
    return helpingHandHint(data, inputs, hits, checkCancel)
}

/**
 * Helping Hand's near miss, saying what it changes: the fewest uses (at most [hits]) it makes a sure KO, "With Helping Hand: OHKO 16 of 16"
 * on a 2HKO it turns into a sure OHKO, never a bare "2HKO" on a result that already reads 2HKO. Null in Singles, when Helping Hand is
 * already on, or when it makes nothing sure.
 */
internal fun helpingHandHint(data: GameData, inputs: CalcInputs, hits: Int, checkCancel: () -> Unit = {}): String? {
    if (!inputs.field.doubles || inputs.field.helpingHand) return null
    val helped = inputs.copy(field = inputs.field.copy(helpingHand = true))
    val fewest = (1..hits).firstOrNull { checkCancel(); koWithin(data, helped, it) >= SURE_KO } ?: return null
    return "With Helping Hand: ${koWord(fewest)} 16 of 16"
}

// --- S2: two hits in one turn -------------------------------------------------------------------------------------------------------

/**
 * S2: the chance [me] is KO'd when [a] and [b] (each with its move) both hit it this turn, over every pair of their 16 rolls (no crits
 * or misses: the calc's rolls), spread moves at ×0.75 in Doubles as the calc does. [field]: partner support (screens, Friend Guard);
 * [intimidate]: my partner's Intimidate on both foes.
 */
fun twoHitKo(data: GameData, me: Side, a: Side, b: Side, field: Field, intimidate: Boolean = false, checkCancel: () -> Unit = {}): Double {
    fun foe(s: Side) = if (intimidate) s.copy(intimidated = s.intimidated + 1) else s
    val hits = listOf(foe(a), foe(b)).map { OddsHit(it, field, 1.0, 0.0, false) }
    val input = OddsInput(me, 100.0, listOf(OddsTurn(hits, EndOfTurn(leftovers = false, grassyHeal = false, sandChip = false))), countCrits = false, countAccuracy = false)
    return koOdds(data, input, checkCancel).byTurn.first()
}

/** S2's answer: the set's own odds now (of 256 roll pairs), the fewest SP that live both every time ([sp] null when none), and its line. */
data class TwoHitResult(val nowLives: Int, val sp: Stats?, val closestLives: Int, val line: String, val hint: String? = null)

/** Lives out of 256 roll pairs, 0 or 256 only when exact. */
internal fun of256(p: Double): Int = when {
    p <= 0.0 -> 256
    p >= SURE_KO -> 0
    else -> (256 - (p * 256).roundToInt()).coerceIn(1, 255)
}

/**
 * S2 on [me]: the fewest HP + Def + Sp. Def SP (the other SP stay) to live [a]'s and [b]'s moves together every time; ties keep more HP.
 * "Lives Earthquake and Heat Wave together every time with 20 HP 6 Def 4 SpD".
 */
fun twoHitSurvive(data: GameData, me: Side, a: Side, b: Side, field: Field, intimidate: Boolean = false, checkCancel: () -> Unit = {}): TwoHitResult {
    val r = data.rules
    val ma = data.movesById.getValue(a.moveId!!)
    val mb = data.movesById.getValue(b.moveId!!)
    val stats = listOf(defenseStat(ma), defenseStat(mb)).distinct()
    fun ko(sp: Stats) = twoHitKo(data, me.copy(sp = sp), a, b, field, intimidate, checkCancel)
    val now = of256(ko(me.sp))
    var bare = statsWith(me.sp, Stat.HP, 0)
    stats.forEach { bare = statsWith(bare, it, 0) }
    val room = r.maxSpTotal - bare.total
    var best: Stats? = null
    var bestCost = Int.MAX_VALUE
    var closest = now
    if (now < 256) for (hp in 0..minOf(r.maxSpPerStat, room)) {
        val withHp = statsWith(bare, Stat.HP, hp)
        if (stats.size == 1) {
            val st = stats[0]
            val top = minOf(r.maxSpPerStat, room - hp)
            val v = firstTrue(0, top) { ko(statsWith(withHp, st, it)) == 0.0 }
            if (v == null) closest = maxOf(closest, of256(ko(statsWith(withHp, st, top))))
            else if (hp + v < bestCost) { bestCost = hp + v; best = statsWith(withHp, st, v) }
        } else for (d in 0..minOf(r.maxSpPerStat, room - hp)) {
            if (hp + d >= bestCost) break
            val sp1 = statsWith(withHp, Stat.DEF, d)
            val v = firstTrue(0, minOf(r.maxSpPerStat, room - hp - d)) { ko(statsWith(sp1, Stat.SPD, it)) == 0.0 } ?: continue
            if (hp + d + v < bestCost) { bestCost = hp + d + v; best = statsWith(sp1, Stat.SPD, v) }
        }
    }
    val names = "${ma.name} and ${mb.name} together"
    val found = best
    val line = when {
        now == 256 -> "Lives $names (256 of 256 roll pairs)"
        found != null -> "Lives $names every time with ${spNeeds(found, listOf(Stat.HP) + stats)}"
        else -> "No spread lives $names" + if (closest > now) ", at most $closest of 256 roll pairs" else ""
    }
    val hint = if (now == 256 || found != null) null else twoHitHint(data, me, a, b, field, intimidate, checkCancel)
    // The build to apply spends the freed points on bulk again (HP, then the defences), so nothing is left unused.
    val filled = found?.let { f ->
        var out = f
        for (st in listOf(Stat.HP) + stats + listOf(Stat.DEF, Stat.SPD)) out = statsWith(out, st, minOf(r.maxSpPerStat, out[st] + (r.maxSpTotal - out.total)))
        out
    }
    return TwoHitResult(now, filled, closest, line, hint)
}

/** S3 for S2: a partner's Intimidate (both foes physical or one), Reflect / Light Screen, or Friend Guard that makes it live both. */
private fun twoHitHint(data: GameData, me: Side, a: Side, b: Side, field: Field, intimidate: Boolean, checkCancel: () -> Unit): String? {
    val cats = listOf(a, b).map { data.movesById.getValue(it.moveId!!).category }
    fun lives(f: Field, i: Boolean) = twoHitKo(data, me, a, b, f, i, checkCancel) == 0.0
    if (!intimidate && "Physical" in cats && lives(field, true)) return "With a partner's Intimidate: lives both"
    if (field.doubles && !field.friendGuard && lives(field.copy(friendGuard = true), intimidate)) return "With Friend Guard: lives both"
    if ("Physical" in cats && !field.reflect && lives(field.copy(reflect = true), intimidate)) return "With Reflect: lives both"
    if ("Special" in cats && !field.lightScreen && lives(field.copy(lightScreen = true), intimidate)) return "With Light Screen: lives both"
    return null
}

/** The second foes S2 offers by default (the live top 4 moves at 40% or more count as moves it runs). */
const val SECOND_FOES = 20

/**
 * S2's second foes for the calc (live first, Smogon fallback): the top [n] of [format] with each one's strongest live move into the
 * defender, the attacker's most paired teammates first (the most used leads beside it), then by usage. Never the defender's or the
 * attacker's own species.
 */
fun secondFoes(data: GameData, inputs: CalcInputs, format: app.pokihelp.core.data.meta.UsageFormat?, n: Int = SECOND_FOES): List<Side> {
    val f = format ?: return emptyList()
    val sets = app.pokihelp.core.data.meta.threatSets(f, data, n)
    val mates = f.pokemon.firstOrNull { it.id == inputs.attacker.speciesId }?.teammates.orEmpty().map { it.id }
    val field = inputs.field.copy(spreadHitsMultiple = true)
    return sets.filter { it.mon.id != inputs.defender.speciesId && it.mon.id != inputs.attacker.speciesId }.mapNotNull { t ->
        val form = app.pokihelp.feature.teams.battleSpecies(data, t.slot) ?: return@mapNotNull null
        val side = app.pokihelp.feature.teams.memberSide(data, t.slot, form)
        val live = t.mon.moves.sortedByDescending { it.p }.take(4).filter { it.p >= app.pokihelp.core.domain.brain.LIVE_MOVE_SHARE }.map { it.id }
            .filter { id -> data.movesById[id]?.let { app.pokihelp.core.domain.damage.calcSupports(it) } == true }
        val move = live.maxByOrNull { id -> runCatching { damageOf(data, CalcInputs(side.copy(moveId = id), inputs.defender, field)).max }.getOrDefault(0) } ?: return@mapNotNull null
        Triple(side.copy(moveId = move), mates.indexOf(t.mon.id).let { if (it < 0) Int.MAX_VALUE else it }, t.mon.rank)
    }.sortedWith(compareBy({ it.second }, { it.third })).map { it.first }
}

/**
 * A second foe the player chose instead: [species] with its most used set in [format] (a plain one without data) and [moveId], or
 * without one the set's hardest hit into the defender. Null when it has no attack.
 */
fun chosenFoe(data: GameData, inputs: CalcInputs, format: app.pokihelp.core.data.meta.UsageFormat?, species: Species, moveId: String? = null): Side? {
    val plain = withSpecies(inputs.attacker, species, data).copy(boost = 0, stages = emptyMap(), status = Status.NONE, hpPercent = 100, intimidated = 0)
    val side = format?.let { metaSet(data, it, plain) } ?: plain
    if (moveId != null) return withMove(data, side, moveId)
    val all = moveOptions(data, data.speciesById.getValue(side.speciesId)).filter { it.supported }.map { it.move.id }
    val field = inputs.field.copy(spreadHitsMultiple = true)
    val best = all.filter { it in side.setMoves }.ifEmpty { all }.maxByOrNull { id -> runCatching { damageOf(data, CalcInputs(side.copy(moveId = id), inputs.defender, field)).max }.getOrDefault(0) }
    return best?.let { side.copy(moveId = it) }
}
