package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText
import java.util.Locale

/** One column of the Compare card: who attacks with what, and what it does to the live defender. */
data class CompareColumn(
    val label: String, // "A" (pinned) or "B" (now)
    val species: Species,
    val move: Move,
    val itemId: String?,
    val itemName: String,
    val damage: MoveDamage,
    val ko: KoResult?,
    val range: String,
    val badge: String,
    val kind: VerdictKind,
)

/** Which side the verdict favours; SAME (equal, or one hits harder while the other is likelier to KO) draws a neutral icon. */
enum class CompareWinner { A, B, SAME }

data class CompareVerdict(val text: String, val winner: CompareWinner)

/** One table cell: its words plus the art that goes with them (a sprite, a move type, an item, a nature, a status). */
data class DiffCell(
    val text: String, val species: Species? = null, val moveType: String? = null, val itemId: String? = null,
    val nature: Nature? = null, val status: Status? = null,
    val megaTypes: List<String>? = null, // a Mega's own types colour its stone
)

/** One "What's different" row: only fields where A and B differ get one. */
data class DiffRow(val label: String, val a: DiffCell, val b: DiffCell)

data class CompareView(
    val defender: Species,
    val a: CompareColumn,
    val b: CompareColumn,
    val verdict: CompareVerdict,
    val rows: List<DiffRow>,
    val speed: String?, // only when A and B move at different times against the defender
)

/** How many difference rows show before "Show all differences". */
const val COMPARE_ROWS_SHOWN = 4

private fun one(x: Double) = String.format(Locale.ROOT, "%.1f", x)

/** "2HKO", "62.5% 2HKO", "no KO" (nothing within the calc's look-ahead or no effect). */
private fun koWords(ko: KoResult?) = if (ko == null) "no KO" else badgeText(ko)

/** Fewer hits wins, then the higher chance; null (no KO) is worst. Negative: [x] is the better KO. */
private fun koOrder(x: KoResult?, y: KoResult?): Int = when {
    x == null && y == null -> 0
    x == null -> 1
    y == null -> -1
    x.hits != y.hits -> x.hits.compareTo(y.hits)
    else -> -x.chance.compareTo(y.chance)
}

/** B's damage against A's: who does more, by how much, and whether that holds only [onAverage] (the ranges cross). */
private data class DamageGap(val winner: CompareWinner, val gap: String, val onAverage: Boolean)

private fun damageGap(a: MoveDamage, b: MoveDamage): DamageGap {
    val lo = b.minPercent - a.minPercent
    val hi = b.maxPercent - a.maxPercent
    val mean = (lo + hi) / 2
    // Two moves with different roll widths: B can be ahead at one end and behind at the other, so the average decides.
    val crossed = lo * hi < 0
    val same = if (crossed) Math.abs(mean) < 0.05 else Math.abs(lo) < 0.05 && Math.abs(hi) < 0.05 // under the 0.1% shown
    if (same) return DamageGap(CompareWinner.SAME, "", crossed)
    val (x, y) = listOf(Math.abs(lo), Math.abs(hi)).sorted()
    val gap = if (crossed) "${one(Math.abs(mean))}%" else if (one(x) == one(y)) "${one(x)}%" else "${one(x)}–${one(y)}%"
    return DamageGap(if (mean > 0) CompareWinner.B else CompareWinner.A, gap, crossed)
}

/**
 * The plain-words verdict. A different KO wins over damage: "A KOs faster: 2HKO vs 3HKO", "B is likelier to KO: 62.5% 2HKO
 * vs 7.8% 2HKO". Else damage: "B hits harder: 4.5–5.0% more damage" (the gap at the low and high roll), or "Same damage".
 * When one side hits harder and the other has the better KO, it says both, and why when the calc shows it ([conflictReason]).
 * [sitrus]: the defender holds a Sitrus Berry.
 */
fun compareVerdict(a: CompareColumn, b: CompareColumn, sitrus: Boolean = false): CompareVerdict {
    val damage = damageGap(a.damage, b.damage)
    val average = if (damage.onAverage) " on average" else ""
    val order = koOrder(a.ko, b.ko)
    if (order != 0 && koWords(a.ko) != koWords(b.ko)) {
        val (win, lose) = if (order < 0) a to b else b to a
        val winner = if (order < 0) CompareWinner.A else CompareWinner.B
        val ko = win.ko!! // the better KO always exists
        val sameHits = ko.hits == lose.ko?.hits
        if (damage.winner != CompareWinner.SAME && damage.winner != winner) {
            val better = if (sameHits) "is likelier to KO in ${ko.hits}" else "can KO in ${ko.hits}"
            val why = conflictReason(win, lose, sitrus)?.let { ": $it" }.orEmpty()
            return CompareVerdict("${lose.label} hits harder$average, but ${win.label} $better$why.", CompareWinner.SAME)
        }
        return CompareVerdict("${win.label} ${if (sameHits) "is likelier to KO" else "KOs faster"}: ${koWords(win.ko)} vs ${koWords(lose.ko)}", winner)
    }
    if (damage.winner == CompareWinner.SAME) return CompareVerdict("Same damage$average", CompareWinner.SAME)
    return CompareVerdict("${damage.winner.name} hits harder: ${damage.gap} more damage$average", damage.winner)
}

/** Chance that a one-hit move's first use leaves the target alive at half HP or less, where it eats its Sitrus Berry. */
private fun sitrusChance(d: MoveDamage): Double = d.rolls.count { d.startHp - it in 1..d.defenderHp / 2 } / d.rolls.size.toDouble()

/**
 * Why [ko] has the better KO though [harder] does more damage; null when the calc can't show it. A cause is named only when
 * taking it away also takes [ko]'s lead away: Sturdy or Focus Sash, the Sitrus Berry, or the extra hits of a 2–5 hit move.
 */
private fun conflictReason(ko: CompareColumn, harder: CompareColumn, sitrus: Boolean): String? {
    fun explains(k: MoveDamage, h: MoveDamage, berry: Boolean) = koOrder(koOf(k, berry), koOf(h, berry)) >= 0
    val k = ko.damage
    val h = harder.damage
    if (h.holdsOn && !k.holdsOn && explains(k.copy(sturdy = false, sash = false), h.copy(sturdy = false, sash = false), sitrus)) {
        val what = if (h.sturdy) "Sturdy" else "Focus Sash"
        return "$what survives ${harder.label}'s hit at 1 HP" + if (k.hits.size > 1) ", and ${ko.label} hits more than once" else ""
    }
    if (sitrus && k.hits.size == 1 && h.hits.size == 1 && explains(k, h, false)) {
        val mine = sitrusChance(k)
        val theirs = sitrusChance(h)
        if (theirs > mine) return when {
            mine == 0.0 -> "Sitrus Berry heals after ${harder.label}'s first hit, not after ${ko.label}'s"
            theirs == 1.0 -> "Sitrus Berry always heals after ${harder.label}'s first hit, but not always after ${ko.label}'s"
            else -> "Sitrus Berry heals more often after ${harder.label}'s first hit"
        }
    }
    val fewest = k.counts.keys.min()
    if (k.counts.size > 1 && explains(k.copy(counts = mapOf(fewest to 1.0)), h, sitrus)) return "${ko.label} can land up to ${k.hits.size} hits"
    return null
}

private fun natureCell(n: Nature) = DiffCell(n.displayName, nature = n)

/** The rows of "What's different", in reading order; identical fields are left out. */
fun compareRows(data: GameData, a: Side, b: Side): List<DiffRow> = buildList {
    fun row(label: String, x: DiffCell, y: DiffCell) { if (x != y) add(DiffRow(label, x, y)) }
    val sa = data.speciesById.getValue(a.speciesId)
    val sb = data.speciesById.getValue(b.speciesId)
    row("Pokémon", DiffCell(sa.name, species = sa), DiffCell(sb.name, species = sb))
    val ma = data.movesById[a.moveId]
    val mb = data.movesById[b.moveId]
    row("Move", DiffCell(ma?.name.orEmpty(), moveType = ma?.type), DiffCell(mb?.name.orEmpty(), moveType = mb?.type))
    fun item(s: Side, sp: Species) = DiffCell(itemName(data, s.item), itemId = s.item, megaTypes = sp.types.takeIf { sp.isMega })
    if (a.item != b.item) row("Item", item(a, sa), item(b, sb))
    row("Ability", DiffCell(abilityById(data, abilityOf(a, sa)).name), DiffCell(abilityById(data, abilityOf(b, sb)).name))
    row("Nature", natureCell(a.nature), natureCell(b.nature))
    Stat.entries.forEach { row("${it.short} SP", DiffCell("${a.sp[it]}"), DiffCell("${b.sp[it]}")) }
    fun signed(n: Int) = if (n > 0) "+$n" else "$n"
    row("Boost", DiffCell(signed(a.boost)), DiffCell(signed(b.boost)))
    val stA = a.effectiveStatus
    val stB = b.effectiveStatus
    row("Status", DiffCell(stA.label, status = stA), DiffCell(stB.label, status = stB))
    row("HP", DiffCell("${a.hpPercent}%"), DiffCell("${b.hpPercent}%"))
    fun hits(h: Int?) = h?.let { "$it hits" } ?: "Usual"
    row("Hits", DiffCell(hits(a.hits)), DiffCell(hits(b.hits)))
    fun on(x: Boolean) = if (x) "On" else "Off"
    row("Ability effect", DiffCell(on(a.abilityOn)), DiffCell(on(b.abilityOn)))
    Counter.entries.forEach { row(it.label, DiffCell("${counterValue(a, it)}"), DiffCell("${counterValue(b, it)}")) }
}

/** "A moves before Incineroar · B moves after it", only when that differs between A and B. */
fun compareSpeed(data: GameData, inputs: CalcInputs, a: Side, b: Side, defender: String): String? {
    val aLast = attackerMovesLast(inputs, data, a)
    val bLast = attackerMovesLast(inputs, data, b)
    if (aLast == bLast) return null
    val (first, second) = if (aLast) "B" to "A" else "A" to "B"
    return "$first moves before $defender · $second moves after it"
}

/** The whole Compare card for [inputs] (null when Compare is off): the same damage path as the result card. */
fun compareView(data: GameData, inputs: CalcInputs): CompareView? {
    val pinned = inputs.compare ?: return null
    val sitrus = inputs.defender.item == "sitrusberry"
    fun column(label: String, side: Side): CompareColumn {
        val r = damageOf(data, inputs, side)
        val k = koOf(r, sitrus)
        return CompareColumn(
            label, data.speciesById.getValue(side.speciesId), data.movesById.getValue(side.moveId!!), side.item, itemName(data, side.item),
            r, k, formatRange(r.minPercent, r.maxPercent), badgeText(k), verdictOf(k, r.effectiveness == 0.0).kind,
        )
    }
    val a = column("A", pinned)
    val b = column("B", inputs.attacker)
    val defender = data.speciesById.getValue(inputs.defender.speciesId)
    return CompareView(
        defender, a, b, compareVerdict(a, b, sitrus), compareRows(data, pinned, inputs.attacker),
        compareSpeed(data, inputs, pinned, inputs.attacker, defender.name),
    )
}

/** A column as one spoken sentence. */
fun compareSummary(c: CompareColumn, defender: String): String =
    "${c.label}, ${if (c.label == "A") "pinned" else "now"}: ${c.species.name}, ${c.move.name}, ${c.move.type} type, ${c.itemName}. " +
        "${c.range.replace("–", " to ")} damage to $defender, ${if (c.ko == null) "no KO" else c.badge}."

/** A difference row as one spoken sentence: "Nature. A: Adamant, raises Atk, lowers SpA. B: Jolly, ...". */
fun diffSpoken(r: DiffRow): String {
    fun cell(c: DiffCell): String {
        val n = c.nature ?: return c.text
        return if (n.plus == null || n.minus == null) "${c.text}, no change" else "${c.text}, raises ${n.plus.short}, lowers ${n.minus.short}"
    }
    return "${r.label}. A: ${cell(r.a)}. B: ${cell(r.b)}."
}
