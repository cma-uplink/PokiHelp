package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.megaTeamForm
import kotlin.math.roundToInt

/*
 * More than one set per foe (pair judge, idea 3). Usage gives each item's share on its own, never which moves or spread go with it, so
 * a foe's other sets are its top set with another item. A duel cell is then the share-weighted mean over those sets, and what used to
 * ask "is it 1" or "is it 0" asks [beats] and [loses]. A foe with one set gives exactly the cell it always gave.
 */

/** An item makes a set of its own from this share of the foe's sets. */
const val VARIANT_MIN_SHARE = 0.15

/** Sets per foe at most, the top one included. */
internal const val MAX_FOE_SETS = 3

/** Items that change how a duel goes, so a set with one is another set. A Mega Stone of the species counts too. */
private val PLAY_ITEMS = CHOICE_ITEMS + setOf("focussash", ASSAULT_VEST, "lifeorb", "covertcloak", "mentalherb") + RESIST_BERRY.values

/** Moves that belong on a Choice set although they are no attacks: they hand the item over. */
private val ITEM_SWAPS = setOf("trick", "switcheroo")

/**
 * One of a foe's sets as a build. [share]: its weight; a foe's shares sum to 1. [usage]: the share of sets that hold its item, as the
 * text says it. The two differ only for the set that also stands for the items too rare to be a set.
 */
data class FoeSet(val slot: TeamSlot, val share: Double, val usage: Double)

/** [FoeSet] with its battle facts. [itemId]: what it holds, or null. */
data class FoeVariant(val member: Member, val share: Double, val itemId: String?, val usage: Double = share) {
    val asSet: FoeSet get() = FoeSet(member.slot, share, usage)
}

/**
 * [top] and, from its usage row's [items] (id to share), up to two more sets: the most used other items held by at least
 * [VARIANT_MIN_SHARE] that change play. When [top] itself holds one (Kommo-o: Life Orb 44%, Leftovers 43%), its most used plain item
 * counts too: those sets don't have the Orb. The rest, too rare to be a set, goes to the plain set when there is one, else to [top].
 * [moves]: the row's moves, most used first, to replace what the item rules out. A set that makes no sense ([setProblems]) is left out.
 */
fun foeSets(data: GameData, top: TeamSlot, items: List<Pair<String, Double>>, moves: List<String>): List<FoeSet> {
    val species = top.speciesId?.let(data.speciesById::get) ?: return listOf(FoeSet(top, 1.0, 1.0))
    val stones by lazy { data.species.filter { it.isMega && it.megaItem != null && megaTeamForm(data, it) == species.id }.mapTo(HashSet()) { it.megaItem!! } }
    val allStones by lazy { data.species.mapNotNullTo(HashSet()) { it.megaItem } }
    fun changesPlay(item: String) = item in PLAY_ITEMS || item in stones
    val topPlays = top.item?.let(::changesPlay) == true
    val sorted = items.filter { (id, p) -> id != top.item && p >= VARIANT_MIN_SHARE - 1e-9 && id in data.itemsById && id !in data.notInChampionsItems }
        .sortedWith(compareBy({ -it.second }, { it.first })).distinctBy { it.first }
    var plain: String? = null
    val others = ArrayList<FoeSet>(MAX_FOE_SETS - 1)
    for ((id, p) in sorted) {
        if (others.size == MAX_FOE_SETS - 1) break
        val plays = changesPlay(id)
        if (!plays && (!topPlays || plain != null || id in allStones)) continue
        // The least repair the new moves need (an Assault Vest support has to invest in the attacks it now carries).
        val slot = repairSet(data, withItem(data, top, id, moves), SetContext(keepItem = true))
        if (setProblems(data, slot).isNotEmpty()) continue
        if (!plays) plain = id
        others += FoeSet(slot, p, p)
    }
    if (others.isEmpty()) return listOf(FoeSet(top, 1.0, 1.0))
    val sum = others.sumOf { it.share }
    val own = (items.firstOrNull { it.first == top.item }?.second ?: (1.0 - sum)).coerceIn(0.0, 1.0)
    val all = listOf(FoeSet(top, own, own)) + others
    // Shares that add up to more than the whole are scaled; what is missing goes to the set that plays most like it.
    val total = own + sum
    if (total >= 1.0) return all.map { it.copy(share = it.share / total) }
    val rest = if (plain != null) plain else top.item
    return all.map { if (it.slot.item == rest) it.copy(share = it.share + 1.0 - total) else it }.filter { it.share > 0.0 }
}

/** [top] holding [item]: no status moves under Assault Vest or a Choice item (Trick aside), its next most used attacks in their place. */
private fun withItem(data: GameData, top: TeamSlot, item: String, usual: List<String>): TeamSlot {
    val slot = top.copy(item = item)
    if (item != ASSAULT_VEST && item !in CHOICE_ITEMS) return slot
    fun out(id: String) = data.movesById[id]?.category == "Status" && !(item in CHOICE_ITEMS && id in ITEM_SWAPS)
    if (slot.moves.none { it != null && out(it) }) return slot
    val learnset = data.speciesById.getValue(top.speciesId!!).learnset
    val next = usual.filter { it !in slot.moves && it in learnset && data.movesById[it]?.let { m -> m.category != "Status" && m.power > 0 } == true }.distinct().iterator()
    return slot.copy(moves = slot.moves.map { id -> if (id != null && out(id)) (if (next.hasNext()) next.next() else null) else id })
}

/** [top]'s sets by [usage] ([foeSets]) with their battle facts, the top set first; only [top] without usage. */
fun foeVariants(data: GameData, top: TeamSlot, usage: SlotUsage?): List<FoeVariant> {
    val sets = if (usage == null) listOf(FoeSet(top, 1.0, 1.0)) else foeSets(data, top, usage.items.map { it.first.id to it.second }, usage.moves.map { it.first.id })
    val members = sets.mapNotNull { s -> memberFacts(data, s.slot)?.let { FoeVariant(it, s.share, s.slot.item, s.usage) } }
    if (members.size > 1) members.forEach { it.member.itemOnce = true }
    return members
}

/** The share-weighted mean of [cells], one per set of [variants]: how much of the foe's play a member beats. */
fun beatsShare(cells: DoubleArray, variants: List<FoeVariant>): Double {
    if (variants.size == 1) return cells[0]
    var sum = 0.0
    for (i in variants.indices) sum += cells[i] * variants[i].share
    return sum
}

/** [foeCells]' pairs as one pair: the value and the Trick Room value, each weighted over [foe]'s sets. */
internal fun weighted(raw: DoubleArray, foe: Member): DoubleArray {
    val sets = foe.foeSets
    if (sets.size < 2) return raw
    return doubleArrayOf(beatsShare(DoubleArray(sets.size) { raw[2 * it] }, sets), beatsShare(DoubleArray(sets.size) { raw[2 * it + 1] }, sets))
}

/** A cell that counts as a win: the member beats at least three quarters of the foe's sets. */
fun beats(cell: Double): Boolean = cell >= 0.75

/** A cell that counts as a loss: the member beats at most a quarter of them. */
fun loses(cell: Double): Boolean = cell <= 0.25

/** What a cell adds to a team's answers: 1 when it [beats], 0 when it [loses], else half, as a speed tie always did. */
fun answerOf(cell: Double): Double = if (beats(cell)) 1.0 else if (loses(cell)) 0.0 else 0.5

/**
 * [a]'s duels with every set of [foe]: value then Trick Room value per set, in [Member.foeSets] order (one pair for a foe with one
 * set). Sets of one foe differ by an item, and most items change only one side's hits or the Speed, so a hit already worked out for an
 * earlier set is used again when the item can't change it (FoeVariantsTest checks the answer against the full duel).
 */
internal fun foeCells(data: GameData, a: Member, foe: Member, doubles: Boolean, hamper: Boolean = false, weather: Weather? = null): DoubleArray {
    val sets = foe.foeSets
    if (sets.size < 2) return duel(data, a, foe, doubles, hamperA = hamper, teamWeather = weather).let { doubleArrayOf(it.value, it.trValue) }
    val share = a.damaging.none { it.id in SPEED_POWER }
    val mine = arrayOfNulls<DuelHit>(sets.size)
    val theirs = arrayOfNulls<DuelHit>(sets.size)
    val out = DoubleArray(sets.size * 2)
    for (i in sets.indices) {
        val b = sets[i].member
        val m = if (share) (0 until i).firstOrNull { sameTarget(sets[it].member, b) } else null
        val t = if (share) (0 until i).firstOrNull { sameAttacks(sets[it].member, b) } else null
        mine[i] = if (m != null) mine[m] else bestDuelHit(data, a, b, doubles, hamper, weather)
        theirs[i] = if (t != null) theirs[t] else bestDuelHit(data, b, a, doubles, false, weather)
        val d = duelOf(a, b, mine[i], theirs[i], hamperA = hamper, teamWeather = weather)
        out[2 * i] = d.value
        out[2 * i + 1] = d.trValue
    }
    return out
}

/** Attacks whose power reads a Speed, which a Choice Scarf or an Iron Ball changes. */
private val SPEED_POWER = setOf("gyroball", "electroball")

/** Items that change neither what their holder takes nor how often it can be hit. */
private val NO_GUARD = CHOICE_ITEMS + setOf("lifeorb", "covertcloak", "mentalherb", "leftovers", "rockyhelmet", "whiteherb") + TYPE_BOOSTERS.keys

/** Items that change nothing about their holder's hits (the Speed they may change is read in the duel). */
private val NO_POWER = setOf("choicescarf", "focussash", "covertcloak", "mentalherb", "leftovers", "rockyhelmet", "whiteherb", "sitrusberry") + RESIST_BERRY.values

/** Two sets that differ by their item alone; a weather setter's Speed also decides whose weather stays ([duelWeather]). */
private fun sameButItem(x: Member, y: Member): Boolean = x.form.id == y.form.id && x.stats == y.stats && x.ability == y.ability &&
    x.moveIds == y.moveIds && (x.speed == y.speed || x.ability !in FIELD_SETTER_ABILITIES)

private fun sameTarget(x: Member, y: Member): Boolean =
    sameButItem(x, y) && (x.slot.item == y.slot.item || x.slot.item in NO_GUARD && y.slot.item in NO_GUARD)

private fun sameAttacks(x: Member, y: Member): Boolean = sameButItem(x, y) && x.damaging.none { it.id in SPEED_POWER } &&
    (x.slot.item == y.slot.item || x.slot.item in NO_POWER && y.slot.item in NO_POWER)

/** "Choice Scarf (22% of sets)". */
private fun itemShare(data: GameData, s: FoeSet): String =
    "${s.slot.item?.let { data.itemsById[it]?.name ?: it } ?: "no item"} (${(s.usage * 100).roundToInt()}% of sets)"

/**
 * What [values] (1 beats, 0.5 speed tie, 0 loses; one per set of [sets]) say when the sets disagree: "Beats 78% of its sets · Loses to
 * Choice Scarf (22% of sets)". Null when every set gives the same result. An item is named by its own share, never as a whole set.
 * [even]: what a 0.5 means where the values come from.
 */
fun setsLine(data: GameData, values: List<Double>, sets: List<FoeSet>, even: String = "Speed tie with"): String? {
    if (values.size < 2 || values.distinct().size == 1) return null
    fun named(v: Double) = inWords(sets.indices.filter { values[it] == v }.map { itemShare(data, sets[it]) })
    val won = sets.indices.filter { values[it] >= 1.0 }.sumOf { sets[it].share }
    val tie = if (values.any { it == 0.5 }) "$even ${named(0.5)}" else null
    if (won <= 0.0) return "$tie · Loses to the rest"
    return listOfNotNull("Beats ${(won * 100).roundToInt()}% of its sets", tie, if (values.any { it <= 0.0 }) "Loses to ${named(0.0)}" else null).joinToString(" · ")
}

/** [m]'s result against each of [foe]'s sets, under Trick Room when [trickRoom]; one value for a foe with one set. */
internal fun setValues(data: GameData, m: Member, foe: Member, doubles: Boolean, trickRoom: Boolean, weather: Weather? = null): List<Double> {
    val raw = foeCells(data, m, foe, doubles, weather = weather)
    return raw.indices.filter { it % 2 == if (trickRoom) 1 else 0 }.map { raw[it] }
}

/** What a win already had against the top set adds: "; now also if it holds Focus Sash (17% of sets)"; empty when the top set itself is the gain. */
internal fun alsoNote(data: GameData, old: Member, new: Member, foe: Member, doubles: Boolean, tr0: Boolean, tr1: Boolean): String {
    if (foe.foeSets.size < 2) return ""
    val v0 = setValues(data, old, foe, doubles, tr0)
    if (v0[0] < 1.0) return ""
    val v1 = setValues(data, new, foe, doubles, tr1)
    val also = foe.foeSets.indices.filter { v1[it] >= 1.0 && v0[it] < 1.0 }.map { itemShare(data, foe.foeSets[it].asSet) }
    return if (also.isEmpty()) "" else "; now also if it holds ${inWords(also)}"
}

/** The sets of [foe] that [new] does worse against than [old] did, in words; empty with one set or when none got worse. */
internal fun worseSets(data: GameData, old: Member, new: Member, foe: Member, doubles: Boolean, tr0: Boolean, tr1: Boolean): String {
    if (foe.foeSets.size < 2) return ""
    val v0 = setValues(data, old, foe, doubles, tr0)
    val v1 = setValues(data, new, foe, doubles, tr1)
    return inWords(foe.foeSets.indices.filter { v1[it] < v0[it] }.map { itemShare(data, foe.foeSets[it].asSet) })
}

/** The sets of [foe] that [m] does not beat, for the end of a "Beats their …" line: "; not if it holds Choice Scarf (22% of sets)"; else empty. */
internal fun exceptNote(data: GameData, m: Member, foe: Member, doubles: Boolean, trickRoom: Boolean, weather: Weather? = null): String {
    if (foe.foeSets.size < 2) return ""
    val values = setValues(data, m, foe, doubles, trickRoom, weather)
    val not = foe.foeSets.indices.filter { values[it] < 1.0 }.map { foe.foeSets[it].asSet }
    if (not.isEmpty()) return ""
    return "; not if it holds ${inWords(not.map { itemShare(data, it) })}"
}
