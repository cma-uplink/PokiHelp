package app.pokihelp.feature.teams

import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.NOT_IN_CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

/** Mega Stone id to its Mega form's types, for the stone's icon colours. */
internal fun megaTypesByItem(species: List<Species>): Map<String, List<String>> =
    species.filter { it.megaItem != null }.associate { it.megaItem!! to it.types }

/** What a slot's item list offers: every item that is not a Mega Stone, the [own] stones, and the [held] item whatever it is. */
internal fun itemsForSlot(items: List<Item>, stones: Set<String>, own: Set<String>, held: String?): List<Item> =
    items.filter { it.id !in stones || it.id in own || it.id == held }

private val BOOST_SUFFIXES = listOf("orb", "gem", "seed", "herb", "rock")

private val POPULAR_EXTRAS = mapOf("choicespecs" to "lifeorb", "leftovers" to "sitrusberry")

/** The Popular order: the staples, with Life Orb after Choice Specs and Sitrus Berry after Leftovers. */
internal val POPULAR_IDS: List<String> = ItemIcons.STAPLE_IDS.flatMap { listOfNotNull(it, POPULAR_EXTRAS[it]) }

/**
 * The item picker's sections before a search (pickers spec §2): Popular in [POPULAR_IDS] order, then Berries, Boosts and orbs,
 * Mega Stones (the ids in [megaStones]) and Other, each in [items] order. Every item sits in one section; empty ones are left out.
 */
internal fun itemSections(items: List<Item>, megaStones: Set<String>): List<Pair<String, List<Item>>> {
    val byId = items.associateBy { it.id }
    val popular = POPULAR_IDS.mapNotNull(byId::get)
    val rest = items - popular.toSet()
    val (berries, a) = rest.partition { it.id.endsWith("berry") }
    val (boosts, b) = a.partition { it.id in ItemIcons.BOOSTER_IDS || BOOST_SUFFIXES.any(it.id::endsWith) }
    val (megas, other) = b.partition { it.id in megaStones }
    return listOf("Popular" to popular, "Berries" to berries, "Boosts and orbs" to boosts, "Mega Stones" to megas, "Other" to other)
        .filter { it.second.isNotEmpty() }
}

internal fun statName(stat: Stat): String = when (stat) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed"
}

private val GROUP_ORDER = listOf(Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD, Stat.SPE)

/** Every nature for the pickers: the 21 Champions has, then the four it lacks (listed greyed, can't be picked; [inChampions]). */
internal val PICKER_NATURES: List<Nature> = CHAMPIONS_NATURES + NOT_IN_CHAMPIONS_NATURES

/** Inside a group: what most sets give up first (an attack they do not use), then the defenses, then Speed; Timid ends the Speed group. */
private fun lowersOrder(n: Nature): Int = if (n == Nature.TIMID) 5 else listOf(Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD, Stat.SPE).indexOf(n.minus)

/** Natures grouped by the stat they raise, [first]'s group before the others, then "Neutral": Serious, then the greyed ones Champions lacks. */
internal fun natureGroups(first: Stat? = null): List<Pair<String, List<Nature>>> =
    GROUP_ORDER.sortedBy { it != first }.map { s -> statName(s) to PICKER_NATURES.filter { it.plus == s }.sortedBy(::lowersOrder) } + ("Neutral" to PICKER_NATURES.filter { it.plus == null })

/** What the raised stat is for. */
private val ROLE = mapOf(
    Stat.ATK to "Physical attacker", Stat.SPA to "Special attacker", Stat.SPE to "Moves first more often",
    Stat.DEF to "Takes physical hits better", Stat.SPD to "Takes special hits better",
)

/** What the lowered stat costs. */
private val COST = mapOf(
    Stat.ATK to "best with no physical moves", Stat.SPA to "best with no special moves", Stat.SPE to "best when slow is fine (Trick Room)",
    Stat.DEF to "takes physical hits worse", Stat.SPD to "takes special hits worse",
)

/** One plain line on when to pick [n]: the raised stat's role, then what the lowered stat costs. */
internal fun natureHint(n: Nature): String {
    val plus = n.plus ?: return "No stat change"
    return "${ROLE.getValue(plus)}; ${COST.getValue(n.minus!!)}"
}

/** The nature field read aloud: words for the arrows. */
internal fun natureSpoken(n: Nature): String =
    if (n.plus == null) "${n.displayName}, no stat change" else "${n.displayName}, raises ${statName(n.plus)}, lowers ${statName(n.minus!!)}"
