package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.MoveKind
import app.pokihelp.core.domain.brain.MoveKinds
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SlotRole
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.feature.teams.natureGroups
import app.pokihelp.feature.teams.natureHint
import app.pokihelp.feature.teams.statName

/** The group at the top of every slot picker (B29): what players run on this Pokémon, by share. */
internal const val FOR_THIS_SLOT = "For this slot"
internal const val NOT_IN_CHAMPIONS = "Not in Champions yet"

/** How many picks a pinned group shows after the current one (the move and Pokémon pickers). */
internal const val PINNED_TOP = 3

/** How many natures the nature picker's [FOR_THIS_SLOT] row offers. */
internal const val NATURES_FOR_SLOT = 4

/**
 * The item list's sections: [FOR_THIS_SLOT] (the Pokémon's own Mega Stones first, whatever their usage; [items] holds only its own;
 * then the [PINNED_TOP] items players run most on it), each category section ([itemCategory]) with the used items first, then what
 * Champions lacks. The [current] item is left out: it is pinned over the list with its × ([ChosenItem]). Every item shows once;
 * [filter] keeps the items under that chip ([inItemCategory]) in their sections; empty sections are left out.
 */
internal fun itemSectionsFor(
    items: List<Item>, top: List<Pair<Item, Double>>, stones: Set<String>, notInChampions: Set<String>, current: String? = null, filter: ItemCategory? = null,
): List<Pair<String, List<Item>>> {
    val byId = items.associateBy { it.id }
    val open = items.filter { it.id !in notInChampions && it.id != current }
    val own = open.filter { it.id in stones }
    val used = top.sortedByDescending { it.second }.map { it.first }
        .filter { it.id in byId && it.id !in notInChampions && it.id != current && it.id !in stones }.distinctBy { it.id }
    val slot = own + used.take(PINNED_TOP)
    val listed = slot.mapTo(HashSet()) { it.id }
    val rest = used.drop(PINNED_TOP) + open.filter { it.id !in listed && it !in used }
    val groups = ItemCategory.entries.filter { it != ItemCategory.POPULAR && it != ItemCategory.MEGA_STONE }
        .map { g -> g.label to rest.filter { itemCategory(it.id, stones) == g } }
    val popular = top.mapTo(HashSet()) { it.first.id }
    return (listOf(FOR_THIS_SLOT to slot) + groups + (NOT_IN_CHAMPIONS to items.filter { it.id in notInChampions && it.id != current }))
        .map { (h, l) -> h to l.filter { inItemCategory(it, filter, stones, popular) } }
        .filter { it.second.isNotEmpty() }
}

/** The header over a search's results. */
internal const val FOUND = "Found"

private val MEGA_INTO = Regex("^If held by an? .+?, this item allows it to Mega Evolve into (Mega .+?)( in battle)?\\.$")
private val MEGA_OF = Regex("^If held by an? (.+?)( \\(.+\\))?, this item allows it to Mega Evolve( in battle)?\\.$")
private val HALVES = Regex("^Halves damage taken from a supereffective (.+)-type attack\\. Single use\\.$")
private val LASTS = Regex("^Holder's use of (.+) lasts 8 turns instead of 5\\.$")

/**
 * An item's or ability's effect for one line of a list, in fewer words than the data's sentence and with nothing left out: "Turns it into Mega
 * Garchomp", "Speed is 1.5×, one move only". A long press shows the sentence.
 */
internal fun shortEffect(desc: String): String {
    MEGA_INTO.find(desc)?.let { return "Turns it into ${it.groupValues[1]}" }
    MEGA_OF.find(desc)?.let { return "Turns it into Mega ${it.groupValues[1]}" }
    HALVES.find(desc)?.let { return "Halves one super effective ${it.groupValues[1]} hit" }
    LASTS.find(desc)?.let { return "${it.groupValues[1]} lasts 8 turns, not 5" }
    val s = desc.trim().removeSuffix(".")
        .replace(", but it can only select the first move it executes", ", one move only")
        .replace(", but it can only select damaging moves", ", damaging moves only")
        .replace(". Single use", ", once")
        .replace(Regex("^Holder's "), "").replace(Regex("^Holder (is|has|gains|cures|wakes|cannot)"), "$1")
        .replace(Regex("^This Pokémon's "), "Its ").replace(Regex("^This Pokémon (?=[a-z])"), "")
        .replace("this Pokémon's", "its").replace("this Pokémon", "it")
    return s.replaceFirstChar { it.uppercase() }
}

/** The item search ([searchItems]) without the pinned [current] item. */
internal fun itemSearch(items: List<Item>, query: String, current: String?): List<Item> = searchItems(items, query).filter { it.id != current }

/**
 * The nature picker's sections while the search is empty: [FOR_THIS_SLOT] (the first [NATURES_FOR_SLOT] of [recommended]: what
 * players use, then what its role wants), then every nature by the stat it raises, the group of [first] (the current move's stat)
 * before the others, then "Neutral": Serious. The four Champions lacks get one line under it ([GREYED_NATURES_LINE]), not greyed
 * cells (owner rule: no wasted space); a search still finds them, greyed.
 */
internal fun natureGridSections(recommended: List<Nature>, first: Stat? = null): List<Pair<String, List<Nature>>> =
    (listOf(FOR_THIS_SLOT to recommended.filter { it.inChampions }.distinct().take(NATURES_FOR_SLOT)) + natureGroups(first).map { (h, l) -> h to l.filter { it.inChampions } })
        .filter { it.second.isNotEmpty() }

/** The line under the nature grid for the natures Champions lacks. */
internal val GREYED_NATURES_LINE: String =
    "Not in Champions: " + app.pokihelp.core.domain.NOT_IN_CHAMPIONS_NATURES.joinToString(", ") { it.displayName }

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

/** The display name of the first other slot that battles as a Mega (one can Mega Evolve per battle), or null. */
internal fun megaTeammate(data: GameData, slots: List<TeamSlot>, index: Int): String? =
    slots.withIndex().firstOrNull { (i, s) -> i != index && s.speciesId != null && battleSpecies(data, s)?.isMega == true }?.let { (_, s) -> displayName(data, s.speciesId!!) }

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
 * What [nature] does to this Pokémon (wave 4): its raised stat, then its lowered one, each from the neutral level-50 value with
 * these Stat Points to the value with [nature] ("Spe 154 → 169", "SpA 90 → 81"). Empty for a neutral nature.
 */
internal fun natureEffect(base: Stats, sp: Stats, nature: Nature, maxSpPerStat: Int): List<StatDelta> {
    val plus = nature.plus ?: return emptyList()
    val neutral = statsAt50(base, sp, null, null, maxSpPerStat)
    val with = statsAt50(base, sp, nature, maxSpPerStat)
    return listOf(plus, nature.minus!!).map { StatDelta(it, neutral[it], with[it]) }
}

/** The second line of a nature's effect: "Neutral" (no change), "Not in Champions yet", the numbers, or without them its hint. */
internal fun natureEffectLine(n: Nature, effect: List<StatDelta>?): String = when {
    !n.inChampions -> NOT_IN_CHAMPIONS
    n.plus == null -> NEUTRAL_NATURE
    effect.isNullOrEmpty() -> natureHint(n)
    else -> effect.joinToString(" · ", transform = ::deltaText)
}

/** A neutral nature's tile line and effect: Serious changes no stat. */
internal const val NEUTRAL_NATURE = "Neutral"

/**
 * A nature tile read aloud, one sentence: "Jolly, raises Speed to 169, lowers Sp. Atk to 81, 40% of its sets"; without numbers
 * "raises Speed, lowers Sp. Atk"; "Serious, neutral"; "Hardy, not in Champions yet". [suggested]: a top-row tile with no share ends
 * "suggested for this slot".
 */
internal fun natureTileSpoken(n: Nature, effect: List<StatDelta>?, share: Double?, suggested: Boolean = false): String {
    val head = when {
        !n.inChampions -> "${n.displayName}, not in Champions yet"
        n.plus == null -> "${n.displayName}, neutral"
        effect.isNullOrEmpty() -> "${n.displayName}, raises ${statName(n.plus)}, lowers ${statName(n.minus!!)}"
        else -> n.displayName + ", " + effect.joinToString(", ") { d -> (if (d.stat == n.plus) "raises " else "lowers ") + "${statName(d.stat)} to ${d.to}" }
    }
    return when {
        share != null && n.inChampions -> "$head, ${sharePercent(share)}% of its sets"
        suggested -> "$head, suggested for this slot" // the top row repeats a nature from its group: TalkBack tells the two apart
        else -> head
    }
}

internal fun deltaText(d: StatDelta): String = "${d.stat.short} ${d.from} → ${d.to}"
