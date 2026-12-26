package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.brain.MoveKind
import app.pokihelp.core.domain.brain.MoveKinds
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SlotRole
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.feature.teams.natureGroups

internal enum class ItemGroup(val label: String) {
    CHOICE("Choice"), BERRIES("Berries"), BOOSTS("Boosts"), STONES("Stones"), DEFENSIVE("Defensive"), UTILITY("Utility"),
}

/** Items that raise damage. */
internal val BOOST_ITEMS: Set<String> = ItemIcons.BOOSTER_IDS + setOf(
    "lifeorb", "expertbelt", "muscleband", "wiseglasses", "normalgem", "metronome", "scopelens", "widelens", "zoomlens", "lightball", "leek",
    "weaknesspolicy", "kingsrock",
)

/** Items that help a Pokémon take or avoid hits. */
internal val DEFENSIVE_ITEMS = setOf(
    "assaultvest", "focussash", "focusband", "rockyhelmet", "leftovers", "airballoon", "brightpowder", "electricseed", "grassyseed",
    "mistyseed", "psychicseed", "shellbell",
)

internal fun itemGroup(item: Item, stones: Set<String>): ItemGroup = when {
    item.id.startsWith("choice") -> ItemGroup.CHOICE
    item.id.endsWith("berry") -> ItemGroup.BERRIES
    item.id in stones -> ItemGroup.STONES
    item.id in BOOST_ITEMS -> ItemGroup.BOOSTS
    item.id in DEFENSIVE_ITEMS -> ItemGroup.DEFENSIVE
    else -> ItemGroup.UTILITY
}

/** The pinned group at the top of every slot picker (B29): what this slot has now, then the top three for it. */
internal const val FOR_THIS_SLOT = "For this slot"
/** The rest of what players run on it, after the pinned group, before the groups. */
internal const val ALSO_USED = "Also used on it"
internal const val NOT_IN_CHAMPIONS = "Not in Champions yet"

/** How many picks the pinned group shows after the current one. */
internal const val PINNED_TOP = 3

/**
 * The item list's sections: [FOR_THIS_SLOT] (the [current] item, then this Pokémon's top three by share), [ALSO_USED] (its other
 * used items, by share), each group, then what Champions lacks. Every item shows once; empty sections are left out.
 */
internal fun itemSectionsFor(
    items: List<Item>, top: List<Pair<Item, Double>>, stones: Set<String>, notInChampions: Set<String>, current: String? = null,
): List<Pair<String, List<Item>>> {
    val byId = items.associateBy { it.id }
    val used = top.map { it.first }.filter { it.id in byId && it.id !in notInChampions }.distinctBy { it.id }
    val now = current?.takeIf { it !in notInChampions }?.let(byId::get)
    val pinned = listOfNotNull(now) + used.filter { it.id != current }.take(PINNED_TOP)
    val pinnedIds = pinned.mapTo(HashSet()) { it.id }
    val also = used.filter { it.id !in pinnedIds }
    val listed = pinnedIds + also.map { it.id }
    val rest = items.filter { it.id !in listed && it.id !in notInChampions }
    val groups = ItemGroup.entries.map { g -> g.label to rest.filter { itemGroup(it, stones) == g } }
    return (listOf(FOR_THIS_SLOT to pinned, ALSO_USED to also) + groups + (NOT_IN_CHAMPIONS to items.filter { it.id in notInChampions })).filter { it.second.isNotEmpty() }
}

/**
 * The nature list's sections while the search is empty: [FOR_THIS_SLOT] (the [current] nature, then the first three of
 * [recommended]: what players use, then what its role wants), then the stat groups without them.
 */
internal fun natureSections(current: Nature, recommended: List<Nature>): List<Pair<String, List<Nature>>> {
    val pinned = (listOf(current).filter { it.inChampions } + recommended.filter { it != current }.take(PINNED_TOP)).distinct()
    return (listOf(FOR_THIS_SLOT to pinned) + natureGroups().map { (h, l) -> h to l.filter { it !in pinned } }).filter { it.second.isNotEmpty() }
}

/** The words a nature search reads as a stat; "spd" is Sp. Def, as the app's stat names have it. */
private val STAT_WORDS: Map<String, Stat> = mapOf(
    "atk" to Stat.ATK, "attack" to Stat.ATK, "att" to Stat.ATK,
    "def" to Stat.DEF, "defense" to Stat.DEF, "defence" to Stat.DEF,
    "spa" to Stat.SPA, "spatk" to Stat.SPA, "spatt" to Stat.SPA, "spattack" to Stat.SPA, "specialattack" to Stat.SPA,
    "spd" to Stat.SPD, "spdef" to Stat.SPD, "spdefense" to Stat.SPD, "specialdefense" to Stat.SPD,
    "spe" to Stat.SPE, "speed" to Stat.SPE,
)

/** A stat a nature search names: [raise] true for "+spe" or "spe+", false for "-atk", null for a bare "spe" (either way). */
internal data class StatWord(val stat: Stat, val raise: Boolean?)

/**
 * The query as stat words ("+spe", "-atk", "speed", "+spe -atk", "sp. atk"), or null when any part is not a stat word, so the
 * search reads names instead. ▲ and ▼ count as + and −.
 */
internal fun statWords(query: String): List<StatWord>? {
    val q = query.lowercase().replace('▲', '+').replace('▼', '-').replace('−', '-').replace('.', ' ').trim()
    if (q.isEmpty()) return null
    // "sp atk" is one stat: words after "sp" join it; signs stay with their word.
    val parts = q.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
    val joined = mutableListOf<String>()
    for (p in parts) if (joined.isNotEmpty() && joined.last().trimStart('+', '-') in setOf("sp", "special")) joined[joined.lastIndex] = joined.last() + p else joined += p
    return joined.map { w ->
        val raise = when {
            w.startsWith("+") || w.endsWith("+") -> true
            w.startsWith("-") || w.endsWith("-") -> false
            else -> null
        }
        StatWord(STAT_WORDS[w.trim('+', '-')] ?: return null, raise)
    }
}

/**
 * The nature search (B29): stat words ([statWords]) keep the natures that raise ("+spe") or lower ("-atk") them, a bare stat both
 * (raisers first); any other query reads names. Natures Champions lacks go last.
 */
internal fun searchNatures(natures: List<Nature>, query: String): List<Nature> {
    val words = statWords(query) ?: return filterByName(natures, query) { it.displayName }.sortedBy { !it.inChampions }
    val hits = natures.filter { n ->
        words.all { w -> when (w.raise) { true -> n.plus == w.stat; false -> n.minus == w.stat; null -> n.plus == w.stat || n.minus == w.stat } }
    }
    return hits.sortedWith(compareBy({ !it.inChampions }, { n -> if (words.any { it.raise == null && n.plus != it.stat }) 1 else 0 }))
}

/** The attacking stat a set never uses (its damaging moves are all of the other kind); null with none, or with both kinds. */
internal fun unusedAttackStat(moves: List<app.pokihelp.core.data.Move>): Stat? {
    val damaging = moves.filter { it.category != "Status" }
    val physical = damaging.any { it.category == "Physical" }
    val special = damaging.any { it.category == "Special" }
    return when {
        physical && !special -> Stat.SPA
        special && !physical -> Stat.ATK
        else -> null
    }
}

/**
 * The one change a nature row's second line shows (B29): the stat [candidate] raises, unless the set never uses it ([unused]),
 * and then the stat it lowers; the first change for a nature with neither. Null when nothing changes.
 */
internal fun keyDelta(deltas: List<StatDelta>, candidate: Nature, unused: Stat?): StatDelta? {
    val plus = candidate.plus ?: return deltas.firstOrNull()
    val wanted = if (plus == unused) candidate.minus else plus
    return deltas.firstOrNull { it.stat == wanted } ?: deltas.firstOrNull()
}

/** The display name of the first other slot that holds [itemId] (the Item Clause), or null. */
internal fun heldBy(itemId: String, slots: List<TeamSlot>, index: Int, data: GameData): String? =
    slots.withIndex().firstOrNull { (i, s) -> i != index && s.item == itemId && s.speciesId != null }?.let { (_, s) -> displayName(data, s.speciesId!!) }

/** Names first, then descriptions, as [searchMoves]. */
internal fun searchItems(items: List<Item>, query: String): List<Item> {
    val byName = filterByName(items, query) { it.name }
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return byName
    val seen = byName.mapTo(HashSet()) { it.id }
    return byName + items.filter { it.id !in seen && q in normalizeForSearch(it.desc) }
}

/**
 * Up to four natures to try first: those players use (by share), then the attacker natures for its role, then the bulky ones.
 * On a Trick Room team ([trMember]) a slow attacker wants Brave or Quiet, a support Relaxed or Sassy; a Trick Room setter never gets a +Speed nature.
 */
internal fun natureOrder(usage: SlotUsage?, roles: Set<SlotRole>, trMember: Boolean): List<Nature> {
    val out = LinkedHashSet<Nature>()
    usage?.natures?.sortedByDescending { it.second }?.forEach { out += it.first }
    val noSpeed = SlotRole.TRICK_ROOM_SETTER in roles
    if (SlotRole.PHYSICAL in roles) out += if (trMember) listOf(Nature.BRAVE) else listOf(Nature.ADAMANT, Nature.JOLLY)
    if (SlotRole.SPECIAL in roles) out += if (trMember) listOf(Nature.QUIET) else listOf(Nature.MODEST, Nature.TIMID)
    if (noSpeed) out.removeAll { it.plus == Stat.SPE && usage?.natures?.any { u -> u.first == it } != true }
    if (roles.any { it == SlotRole.SUPPORT || it == SlotRole.TRICK_ROOM_SETTER || it == SlotRole.TAILWIND_SETTER || it == SlotRole.REDIRECT }) {
        out += if (trMember) listOf(Nature.RELAXED, Nature.SASSY) else if (SlotRole.PHYSICAL in roles) listOf(Nature.IMPISH, Nature.CAREFUL) else listOf(Nature.BOLD, Nature.CALM)
    }
    return out.filter { it.inChampions }.take(4) // never one of the four Champions lacks
}

/** A slow [form] on a team where some slot has Trick Room (set builder plan 2's rule). */
internal fun trickRoomMember(slots: List<TeamSlot>, form: Species, data: GameData): Boolean =
    form.baseStats.spe <= SLOW_BASE_SPEED &&
        slots.any { s -> s.moves.any { id -> id != null && data.movesById[id]?.let { MoveKind.TRICK_ROOM in MoveKinds.of(it) } == true } }

internal data class StatDelta(val stat: Stat, val from: Int, val to: Int)

/**
 * The stats whose level-50 value changes when [current] becomes [candidate]: the candidate's raised stat first, then its lowered
 * one, then the rest in stat order, so a line cut short by the row's width still shows what the new nature is for.
 */
internal fun natureDeltas(base: Stats, sp: Stats, current: Nature, candidate: Nature, maxSpPerStat: Int): List<StatDelta> {
    val a = statsAt50(base, sp, current, maxSpPerStat)
    val b = statsAt50(base, sp, candidate, maxSpPerStat)
    val order = listOfNotNull(candidate.plus, candidate.minus) + Stat.entries
    return order.distinct().filter { a[it] != b[it] }.map { StatDelta(it, a[it], b[it]) }
}

internal fun deltaText(d: StatDelta): String = "${d.stat.short} ${d.from} → ${d.to}"
