package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.core.domain.damage.withAccuracy
import java.util.Locale

/**
 * One column of the Compare card: who attacks with what, and what it does to the live defender. [curve] is the chance to KO
 * within 1, 2 ... [MAX_HITS] uses when every use hits; [missCurve] is the same with misses counted.
 */
data class CompareColumn(
    val label: String, // "A" (pinned) or "B" (now)
    val species: Species,
    val ability: String,
    val move: Move,
    val itemId: String?,
    val itemName: String,
    val damage: MoveDamage,
    val curve: List<Double>,
    val missCurve: List<Double> = curve,
) {
    val immune: Boolean get() = damage.effectiveness == 0.0
    val ko: KoResult? get() = koResultOf(curve)
    val range: String get() = formatRange(damage.minPercent, damage.maxPercent)
    val badge: String get() = if (immune) "No effect" else badgeText(ko)
    val kind: VerdictKind get() = verdictOf(ko, immune).kind
}

/** Which side the verdict favours; SAME (equal, or each side is better at something) draws a neutral icon. */
enum class CompareWinner { A, B, SAME }

/** [text]: the banner, at most two lines at 411dp. [notes]: short lines under it (the cause, misses, the other side's KO). */
data class CompareVerdict(val text: String, val winner: CompareWinner, val notes: List<String> = emptyList())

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

/** "62.5%", "10%", and never a rounded 0% or 100% for a chance that is neither. */
private fun chance(p: Double): String = when {
    p <= 0.0 -> "0%"
    p >= SURE_KO -> "100%"
    else -> one((p * 100).coerceIn(0.1, 99.9)).removeSuffix(".0") + "%"
}

/** "2HKO", "62.5% 2HKO", "no KO" (nothing within the calc's look-ahead or no effect). */
private fun koWords(ko: KoResult?) = if (ko == null) "no KO" else badgeText(ko)

/** Average damage of one use, in % of max HP, from the calc's own rolls and hit odds; [misses] also counts accuracy. */
fun MoveDamage.expectedPercent(misses: Boolean = false): Double {
    if (effectiveness == 0.0) return 0.0
    val odds = if (misses) withAccuracy(counts, accuracy, multiAccuracy) else counts
    return odds.entries.sumOf { (k, p) -> p * hits.take(k).sumOf { it.rolls.average() } } / odds.values.sum() * 100 / defenderHp
}

/** KO chances closer than this read the same on screen (0.1%). */
private const val SAME_CHANCE = 0.0005

/** The first number of uses where [x]'s KO chance is ahead of [y]'s; null when it never is. */
private fun leadsAt(x: List<Double>, y: List<Double>): Int? = x.indices.firstOrNull { x[it] - y[it] > SAME_CHANCE }?.plus(1)

private val CompareColumn.missPercent: Int get() = if (immune) 0 else 100 - (damage.accuracy ?: 100)

/** "misses 30% of the time", or for moves that roll accuracy on every hit "can miss each hit (10%)". */
private fun missWords(c: CompareColumn) = if (c.damage.multiAccuracy) "can miss each hit (${c.missPercent}%)" else "misses ${c.missPercent}% of the time"

/** What [c] can do by [n] uses: "always KOs in 2", "KOs in 2 if it hits", or "is likelier to KO in 2". */
private fun laterKo(c: CompareColumn, n: Int) = when {
    c.curve[n - 1] < SURE_KO -> "is likelier to KO in $n"
    c.missPercent > 0 -> "KOs in $n if it hits"
    else -> "always KOs in $n"
}

/** "has a 7.8% chance to KO in 2", or [laterKo] when it is certain. */
private fun koFact(c: CompareColumn, n: Int) =
    if (c.curve[n - 1] < SURE_KO) "has a ${chance(c.curve[n - 1])} chance to KO in $n" else laterKo(c, n)

/**
 * The plain-words verdict, in this order:
 * - a move with no effect;
 * - a KO lead at every number of uses: "A KOs faster: 2HKO vs 3HKO", "B is likelier to KO in 2: 62.5% vs 7.8%". When the other
 *   side hits harder it says both, with the odds and, when the calc shows it, the cause ([conflictReason]). When counting misses
 *   ends that lead, no side wins: "B KOs faster when it hits, but misses 30% of the time";
 * - each side ahead at a different number of uses: "A has a 10% chance to KO in 2, but B always KOs in 3";
 * - the same KO: the average damage decides, as a share of [defender]'s HP.
 * [sitrus]: the defender holds a Sitrus Berry. [checkCancel] runs before every extra KO calc.
 */
fun compareVerdict(a: CompareColumn, b: CompareColumn, sitrus: Boolean, defender: String, checkCancel: () -> Unit = {}): CompareVerdict {
    if (a.immune && b.immune) return CompareVerdict("Neither move has any effect on $defender", CompareWinner.SAME)
    if (a.immune) return CompareVerdict("A has no effect on $defender", CompareWinner.B, missNotes(b))
    if (b.immune) return CompareVerdict("B has no effect on $defender", CompareWinner.A, missNotes(a))
    fun winner(c: CompareColumn) = if (c === a) CompareWinner.A else CompareWinner.B
    val gap = b.damage.expectedPercent() - a.damage.expectedPercent()
    val harder = if (Math.abs(gap) < 0.05) null else if (gap > 0) b else a // under the 0.1% shown: the same
    val aLeads = leadsAt(a.curve, b.curve)
    val bLeads = leadsAt(b.curve, a.curve)
    if (aLeads == null && bLeads == null) return damageVerdict(a, b, harder, defender)

    val win = if (bLeads == null || aLeads != null && aLeads < bLeads) a else b
    val lose = if (win === a) b else a
    val n = (if (win === a) aLeads else bLeads)!!
    val loseLeads = if (win === a) bLeads else aLeads
    val p = win.curve[n - 1]
    val q = lose.curve[n - 1]
    val odds = if (q > SAME_CHANCE) " (${lose.label}: ${chance(q)})" else ""
    if (loseLeads != null) { // the curves cross: each side is ahead at some point
        if (harder === lose) return CompareVerdict(
            "${lose.label} hits harder, but ${win.label} ${koFact(win, n)}$odds", CompareWinner.SAME, listOf("${lose.label} ${laterKo(lose, loseLeads)}.") + missNotes(a, b),
        )
        return CompareVerdict("${win.label} ${koFact(win, n)}, but ${lose.label} ${laterKo(lose, loseLeads)}", CompareWinner.SAME, missNotes(a, b))
    }
    val sure = p >= SURE_KO && q <= SAME_CHANCE
    val loseWithMisses = leadsAt(lose.missCurve, win.missCurve)
    if (loseWithMisses != null) { // only [win]'s misses can do this
        val text = "${win.label} ${if (sure) "KOs faster" else "is likelier to KO in $n"} when it hits, but ${missWords(win)}"
        val other = when {
            leadsAt(win.missCurve, lose.missCurve) == null -> "Counting misses, ${lose.label} is likelier to KO."
            lose.missCurve[loseWithMisses - 1] >= SURE_KO -> "${lose.label} always KOs in $loseWithMisses."
            else -> "Counting misses, ${lose.label} is likelier to KO in $loseWithMisses."
        }
        return CompareVerdict(text, CompareWinner.SAME, listOf(other) + missNotes(lose))
    }
    if (harder === lose) return CompareVerdict(
        "${lose.label} hits harder, but ${win.label} ${koFact(win, n)}$odds", CompareWinner.SAME,
        listOfNotNull(conflictReason(win, lose, sitrus, checkCancel)?.let { "$it." }) + missNotes(a, b),
    )
    val text = if (sure) "${win.label} KOs faster: ${koWords(win.ko)} vs ${koWords(lose.ko)}" else "${win.label} is likelier to KO in $n: ${chance(p)} vs ${chance(q)}"
    return CompareVerdict(text, winner(win), missNotes(a, b))
}

/** The same KO on both sides: who does more on average, by how much of [defender]'s HP, and whether misses undo it. */
private fun damageVerdict(a: CompareColumn, b: CompareColumn, harder: CompareColumn?, defender: String): CompareVerdict {
    if (harder == null) {
        val risky = listOf(a, b).maxBy { it.missPercent }.takeIf { a.missPercent != b.missPercent }
        if (risky != null) return CompareVerdict("Same damage, but ${risky.label} ${missWords(risky)}", if (risky === a) CompareWinner.B else CompareWinner.A)
        val alike = Math.abs(a.damage.minPercent - b.damage.minPercent) < 0.05 && Math.abs(a.damage.maxPercent - b.damage.maxPercent) < 0.05
        return CompareVerdict(if (alike) "Same damage" else "Same damage on average", CompareWinner.SAME, missNotes(a, b))
    }
    val other = if (harder === a) b else a
    val lo = harder.damage.minPercent - other.damage.minPercent
    val hi = harder.damage.maxPercent - other.damage.maxPercent
    // Ahead at both ends: the range. Else (roll widths or hit counts differ) the gap between the two averages.
    val both = lo >= 0.05 && hi >= 0.05
    val (x, y) = listOf(lo, hi).sorted()
    val mean = harder.damage.expectedPercent() - other.damage.expectedPercent()
    val more = "${if (!both) one(mean) else if (one(x) == one(y)) one(x) else "${one(x)}–${one(y)}"}% more of $defender's HP"
    val average = if (both) "" else " on average"
    val who = if (harder === a) CompareWinner.A else CompareWinner.B
    if (harder.missPercent > other.missPercent) {
        val stillAhead = harder.damage.expectedPercent(misses = true) > other.damage.expectedPercent(misses = true)
        return CompareVerdict(
            "${harder.label} hits harder$average, but ${missWords(harder)}", if (stillAhead) who else CompareWinner.SAME,
            listOf("When it hits: $more.") + missNotes(other),
        )
    }
    return CompareVerdict("${harder.label} hits harder$average: $more", who, missNotes(a, b))
}

/** "A misses 10% of the time, B misses 30% of the time." for the columns that can miss; empty when none can. */
private fun missNotes(vararg columns: CompareColumn): List<String> =
    columns.filter { it.missPercent > 0 }.joinToString(", ") { "${it.label} ${missWords(it)}" }.takeIf { it.isNotEmpty() }?.let { listOf("$it.") }.orEmpty()

/** Chance that a one-hit move's first use leaves the target alive at half HP or less, where it eats its Sitrus Berry. */
private fun sitrusChance(d: MoveDamage): Double = d.rolls.count { d.startHp - it in 1..d.defenderHp / 2 } / d.rolls.size.toDouble()

/**
 * Why [ko] has the better KO though [harder] does more damage; null when the calc can't show it. A cause is named only when
 * taking it away also takes [ko]'s lead away: Sturdy or Focus Sash, the Sitrus Berry, or the extra hits of a 2–5 hit move.
 */
private fun conflictReason(ko: CompareColumn, harder: CompareColumn, sitrus: Boolean, checkCancel: () -> Unit): String? {
    fun curve(d: MoveDamage, berry: Boolean): List<Double> { checkCancel(); return d.koByUse(MAX_HITS, berry) }
    fun explains(k: MoveDamage, h: MoveDamage, berry: Boolean) = curve(k, berry).let { x -> curve(h, berry).let { y -> leadsAt(x, y) == null || leadsAt(y, x) != null } }
    val k = ko.damage
    val h = harder.damage
    if (h.holdsOn && explains(k.copy(sturdy = false, sash = false), h.copy(sturdy = false, sash = false), sitrus)) {
        val what = "${if (h.sturdy) "Sturdy" else "Focus Sash"} survives ${harder.label}'s hit at 1 HP"
        return when {
            k.hits.size > 1 -> "$what, but ${ko.label} hits more than once"
            h.sturdy && !k.sturdy -> "$what, but ${ko.label}'s ${ko.ability} ignores it" // only Mold Breaker and its kin do
            else -> what
        }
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
    if (k.counts.size > 1 && explains(k.copy(counts = mapOf(k.counts.keys.min() to 1.0)), h, sitrus)) return "${ko.label} can land up to ${k.hits.size} hits"
    return null
}

private fun natureCell(n: Nature) = DiffCell(n.displayName, nature = n)

/** Everything switched on but the format (it is app-wide, so A and B always share it): "Sun · Reflect", or "Nothing on". */
private fun fieldWords(i: CalcInputs) = fieldSummary(i.field, i.tailwind, i.trickRoom).substringAfter(" · ", "Nothing on")

/**
 * The rows of "What's different" between [pinned] (A with its field) and [live] (B), in reading order; identical fields are left
 * out, and so are hits, switches and counters the move and ability don't use.
 */
fun compareRows(data: GameData, pinned: CalcInputs, live: CalcInputs): List<DiffRow> = buildList {
    val a = pinned.attacker
    val b = live.attacker
    fun row(label: String, x: DiffCell, y: DiffCell) { if (x != y) add(DiffRow(label, x, y)) }
    val sa = data.speciesById.getValue(a.speciesId)
    val sb = data.speciesById.getValue(b.speciesId)
    row("Pokémon", DiffCell(sa.name, species = sa), DiffCell(sb.name, species = sb))
    val ma = data.movesById[a.moveId]
    val mb = data.movesById[b.moveId]
    row("Move", DiffCell(ma?.name.orEmpty(), moveType = ma?.type), DiffCell(mb?.name.orEmpty(), moveType = mb?.type))
    fun item(s: Side, sp: Species) = DiffCell(itemName(data, s.item), itemId = s.item, megaTypes = sp.types.takeIf { sp.isMega })
    if (a.item != b.item) row("Item", item(a, sa), item(b, sb))
    row("Field", DiffCell(fieldWords(pinned)), DiffCell(fieldWords(live)))
    row("Ability", DiffCell(abilityById(data, abilityOf(a, sa)).name), DiffCell(abilityById(data, abilityOf(b, sb)).name))
    row("Nature", natureCell(a.nature), natureCell(b.nature))
    Stat.entries.forEach { row("${it.short} SP", DiffCell("${a.sp[it]}"), DiffCell("${b.sp[it]}")) }
    fun signed(n: Int) = if (n > 0) "+$n" else "$n"
    row("Boost", DiffCell(signed(a.boost)), DiffCell(signed(b.boost)))
    val stA = a.effectiveStatus
    val stB = b.effectiveStatus
    row("Status", DiffCell(stA.label, status = stA), DiffCell(stB.label, status = stB))
    row("Current HP", DiffCell("${a.hpPercent}%"), DiffCell("${b.hpPercent}%"))
    fun hits(x: Side) = x.hits?.takeIf { MULTI_HIT[x.moveId]?.let { r -> r.min < r.max } == true }?.let { "$it hits" } ?: "Usual"
    row("Hits", DiffCell(hits(a)), DiffCell(hits(b)))
    fun on(x: Side, sp: Species) = if (x.abilityOn && abilityToggle(abilityOf(x, sp)) != null) "On" else "Off"
    row("Ability effect", DiffCell(on(a, sa)), DiffCell(on(b, sb)))
    Counter.entries.forEach { k ->
        fun count(x: Side, sp: Species) = if (counterFor(x.moveId, abilityOf(x, sp)) == k) counterValue(x, k) else 0
        row(k.label, DiffCell("${count(a, sa)}"), DiffCell("${count(b, sb)}"))
    }
}

/** "A moves before Incineroar · B moves after it", only when that differs between A and B. Equal Speed is a tie, not "after". */
fun compareSpeed(data: GameData, pinned: CalcInputs, live: CalcInputs, defender: String): String? {
    fun order(i: CalcInputs): String {
        val priority = data.movesById[i.attacker.moveId]?.priority ?: 0
        val tie = priority == 0 && sideSpeed(data, i, i.attacker, i.tailwind) == sideSpeed(data, i, i.defender, false)
        return if (tie) "ties with" else if (attackerMovesLast(i, data)) "moves after" else "moves before"
    }
    val x = order(pinned)
    val y = order(live)
    return if (x == y) null else "A $x $defender · B $y it"
}

/** The inputs A is worked out with: its own side on the field it was pinned on ([CalcInputs.compareField]), else the live field. */
fun pinnedInputs(i: CalcInputs): CalcInputs? = i.compare?.let { a ->
    val f = i.compareField
    i.copy(
        attacker = a, compare = null, compareField = null, field = (f?.field ?: i.field).copy(doubles = i.field.doubles),
        tailwind = f?.tailwind ?: i.tailwind, trickRoom = f?.trickRoom ?: i.trickRoom,
    )
}

/** Compare on: the live attacker and the field it stands on become A. Off again when it was on. */
fun toggleCompare(i: CalcInputs): CalcInputs =
    if (i.compare != null) i.copy(compare = null, compareField = null)
    else i.copy(compare = i.attacker, compareField = PinnedField(i.field, i.tailwind, i.trickRoom))

/** A and B change places, each keeping its own field. */
fun swapCompare(i: CalcInputs): CalcInputs {
    val a = pinnedInputs(i) ?: return i
    return i.copy(
        attacker = a.attacker, field = a.field, tailwind = a.tailwind, trickRoom = a.trickRoom, compare = i.attacker,
        compareField = i.compareField?.let { PinnedField(i.field, i.tailwind, i.trickRoom) },
    )
}

/**
 * The whole Compare card for [inputs] (null when Compare is off): the same damage path as the result card. KO odds of a 10-hit
 * move take a while, so the view model runs this off the main thread; [checkCancel] runs before each KO calc.
 */
fun compareView(data: GameData, inputs: CalcInputs, checkCancel: () -> Unit = {}): CompareView? {
    val pinned = pinnedInputs(inputs) ?: return null
    val sitrus = inputs.defender.item == "sitrusberry"
    fun column(label: String, i: CalcInputs): CompareColumn {
        val side = i.attacker
        val species = data.speciesById.getValue(side.speciesId)
        val r = damageOf(data, i)
        fun curve(misses: Boolean): List<Double> {
            checkCancel()
            return if (r.effectiveness == 0.0) List(MAX_HITS) { 0.0 } else r.koByUse(MAX_HITS, sitrus, accuracy = misses)
        }
        val sure = curve(false)
        return CompareColumn(
            label, species, abilityById(data, abilityOf(side, species)).name, data.movesById.getValue(side.moveId!!), side.item, itemName(data, side.item),
            r, sure, if ((r.accuracy ?: 100) < 100) curve(true) else sure,
        )
    }
    val a = column("A", pinned)
    val b = column("B", inputs)
    val defender = data.speciesById.getValue(inputs.defender.speciesId)
    return CompareView(
        defender, a, b, compareVerdict(a, b, sitrus, defender.name, checkCancel), compareRows(data, pinned, inputs), compareSpeed(data, pinned, inputs, defender.name),
    )
}

/** KO shorthand as TalkBack should say it: "2HKO" is "knocks out in 2 hits", "7.8% 2HKO" a "7.8% chance to knock out in 2 hits". */
fun spokenKo(text: String): String {
    fun hits(n: String) = if (n == "O" || n == "1") "1 hit" else "$n hits"
    return text
        .replace(Regex("([\\d.]+%) ([O\\d])HKO")) { "${it.groupValues[1]} chance to knock out in ${hits(it.groupValues[2])}" }
        .replace(Regex("([O\\d])HKO")) { "knocks out in ${hits(it.groupValues[1])}" }
        .replace(Regex("KOs in (\\d)")) { "knocks out in ${hits(it.groupValues[1])}" }
        .replace(Regex("KO in (\\d)")) { "knock out in ${hits(it.groupValues[1])}" }
        .replace("KOs", "knocks out").replace("no KO", "no knockout").replace("KO", "knock out").replace(" vs ", " versus ").replace("–", " to ")
}

/** A column as one spoken sentence. */
fun compareSummary(c: CompareColumn, defender: String): String =
    "${c.label}, ${if (c.label == "A") "pinned" else "now"}: ${c.species.name}, ${c.move.name}, ${c.move.type} type, ${c.itemName}. " +
        if (c.immune) "No effect on $defender." else "${c.range.replace("–", " to ")} of $defender's HP, ${if (c.ko == null) "no knockout" else spokenKo(c.badge)}."

/** A difference row as one spoken sentence: "Nature. A: Adamant, raises Atk, lowers SpA. B: Jolly, ...". */
fun diffSpoken(r: DiffRow): String {
    fun cell(c: DiffCell): String {
        val n = c.nature ?: return c.text
        return if (n.plus == null || n.minus == null) "${c.text}, no change" else "${c.text}, raises ${n.plus.short}, lowers ${n.minus.short}"
    }
    return "${r.label}. A: ${cell(r.a)}. B: ${cell(r.b)}."
}

/** How much to shrink text whose widest word is [widestPx] so it fits [availablePx]; a little spare for rounding. */
fun wordScale(widestPx: Int, availablePx: Int): Float = if (widestPx <= availablePx) 1f else availablePx * 0.98f / widestPx

const val HEADER_SPRITE_DP = 32

/** Whether "Compare · vs [sprite] name" ([textDp] of text, the sprite and 16dp of gaps) fits in a [cardDp] wide card beside its three 48dp buttons. */
fun headerFitsBeside(textDp: Float, cardDp: Float): Boolean = textDp + HEADER_SPRITE_DP + 16 <= cardDp - 3 * 48
