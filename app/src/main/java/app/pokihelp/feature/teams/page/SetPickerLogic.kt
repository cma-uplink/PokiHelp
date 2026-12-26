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

internal const val TOP_ITEMS = "Top for this Pokémon"
internal const val NOT_IN_CHAMPIONS = "Not in Champions yet"
internal const val RECOMMENDED = "Recommended for this Pokémon"

/** The item list's sections: this Pokémon's top items, each group, then what Champions lacks. Empty sections are left out. */
internal fun itemSectionsFor(items: List<Item>, top: List<Pair<Item, Double>>, stones: Set<String>, notInChampions: Set<String>): List<Pair<String, List<Item>>> {
    val ids = items.mapTo(HashSet()) { it.id }
    val topItems = top.map { it.first }.filter { it.id in ids && it.id !in notInChampions }.distinctBy { it.id }
    val topIds = topItems.mapTo(HashSet()) { it.id }
    val rest = items.filter { it.id !in topIds && it.id !in notInChampions }
    val groups = ItemGroup.entries.map { g -> g.label to rest.filter { itemGroup(it, stones) == g } }
    return (listOf(TOP_ITEMS to topItems) + groups + (NOT_IN_CHAMPIONS to items.filter { it.id in notInChampions })).filter { it.second.isNotEmpty() }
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
