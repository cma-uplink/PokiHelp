package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.art.ItemIcons

/**
 * The item picker's categories (owner, 0.43: "filters so you don't have to scroll through everything"). Each is a chip in the
 * picker's one-line filter row; every one but [POPULAR] is also a section of the list ([itemCategory] puts each item in one).
 * [POPULAR] is the live or Smogon top items for this Pokémon, by rank.
 */
internal enum class ItemCategory(val label: String) {
    POPULAR("Popular"), MEGA_STONE("Mega Stone"), CHOICE("Choice"), BERRIES("Berries"), BOOSTING("Boosting"), DEFENSIVE("Defensive"),
    SPEED("Speed"), FIELD("Weather/Terrain"), OTHER("Other"),
}

/** The section that lists the top items when there are no shares to show (the calc): the [ItemCategory.POPULAR] chip's own name. */
internal val POPULAR_SECTION = ItemCategory.POPULAR.label

/** Items that raise damage: the 18 type boosters, the plain boosts, and the accuracy and critical-hit items. */
internal val BOOST_ITEMS: Set<String> = ItemIcons.BOOSTER_IDS + setOf(
    "lifeorb", "expertbelt", "muscleband", "wiseglasses", "normalgem", "metronome", "scopelens", "widelens", "zoomlens", "lightball", "leek",
    "weaknesspolicy", "kingsrock",
)

/** Items that help a Pokémon take or avoid hits, or keep its screens up. */
internal val DEFENSIVE_ITEMS: Set<String> = setOf(
    "assaultvest", "focussash", "focusband", "rockyhelmet", "leftovers", "airballoon", "brightpowder", "shellbell", "covertcloak", "eviolite",
    "lightclay", "safetygoggles",
)

/** Items that decide turn order: Iron Ball for Trick Room, Quick Claw, Adrenaline Orb (+1 Speed when Intimidated). */
internal val SPEED_ITEMS: Set<String> = setOf("ironball", "quickclaw", "adrenalineorb", "laggingtail", "fullincense", "salacberry")

/** The weather rocks, the terrain seeds and Terrain Extender. */
internal val FIELD_ITEMS: Set<String> = setOf(
    "damprock", "heatrock", "icyrock", "smoothrock", "electricseed", "grassyseed", "mistyseed", "psychicseed", "terrainextender",
)

/** The 18 berries that halve a super-effective hit (and Chilan, Normal): defensive as well as berries. */
private val RESIST_BERRIES: Set<String> = setOf(
    "occa", "passho", "wacan", "rindo", "yache", "chople", "kebia", "shuca", "coba", "payapa", "tanga", "charti", "kasib", "haban",
    "colbur", "babiri", "chilan", "roseli",
).mapTo(HashSet()) { it + "berry" }

/** The chips an item answers to besides its own section: Scarf is Speed too, Band and Specs boost, Sitrus and the seeds defend. */
private val ALSO: Map<String, Set<ItemCategory>> = mapOf(
    "choicescarf" to setOf(ItemCategory.SPEED),
    "choiceband" to setOf(ItemCategory.BOOSTING),
    "choicespecs" to setOf(ItemCategory.BOOSTING),
    "sitrusberry" to setOf(ItemCategory.DEFENSIVE),
    "salacberry" to setOf(ItemCategory.SPEED),
    "electricseed" to setOf(ItemCategory.DEFENSIVE),
    "grassyseed" to setOf(ItemCategory.DEFENSIVE),
    "mistyseed" to setOf(ItemCategory.DEFENSIVE),
    "psychicseed" to setOf(ItemCategory.DEFENSIVE),
)

/** The one section [id] sits in ([stones]: the Mega Stone ids). Never [ItemCategory.POPULAR]: that depends on the Pokémon. */
internal fun itemCategory(id: String, stones: Set<String>): ItemCategory = when {
    id in stones -> ItemCategory.MEGA_STONE
    id.startsWith("choice") -> ItemCategory.CHOICE
    id.endsWith("berry") -> ItemCategory.BERRIES
    id in SPEED_ITEMS -> ItemCategory.SPEED
    id in FIELD_ITEMS -> ItemCategory.FIELD
    id in BOOST_ITEMS -> ItemCategory.BOOSTING
    id in DEFENSIVE_ITEMS -> ItemCategory.DEFENSIVE
    else -> ItemCategory.OTHER
}

/** Every chip [id] answers to: its section ([itemCategory]) and the [ALSO] ones; a resist berry is Defensive too. */
internal fun itemCategories(id: String, stones: Set<String>): Set<ItemCategory> =
    setOf(itemCategory(id, stones)) + ALSO[id].orEmpty() + (if (id in RESIST_BERRIES) setOf(ItemCategory.DEFENSIVE) else emptySet())

/** Whether [item] shows under the [filter] chip (null: none picked, every item); [popular] is the [ItemCategory.POPULAR] ids. */
internal fun inItemCategory(item: Item, filter: ItemCategory?, stones: Set<String>, popular: Set<String>): Boolean = when (filter) {
    null -> true
    ItemCategory.POPULAR -> item.id in popular
    else -> filter in itemCategories(item.id, stones)
}

/** The chips worth a place on the row: each category at least one of [items] answers to, in [ItemCategory] order. */
internal fun itemFilterChips(items: List<Item>, stones: Set<String>, popular: Set<String>): List<ItemCategory> {
    val present = items.flatMapTo(HashSet()) { itemCategories(it.id, stones) }
    return ItemCategory.entries.filter { if (it == ItemCategory.POPULAR) items.any { i -> i.id in popular } else it in present }
}
