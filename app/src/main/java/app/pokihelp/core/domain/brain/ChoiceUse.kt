package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTeamForm
import java.util.concurrent.ConcurrentHashMap

/*
 * Who really holds a Choice item (owner 2026-12-31: "see which mons normally use choice items rather than just throwing it on mons because
 * it picks up a KO"). A Choice item locks its holder into one move, which no damage count sees, so the app only brings one in where
 * players run it. One the user chose stays.
 */

/** A Choice item is normal on a Pokémon when at least this share of its sets, or of its tournament sets, holds it. */
const val CHOICE_SHARE_MIN = 0.10

/** One tournament team is one player's idea: it takes this many. */
private const val CHOICE_TEAMS_MIN = 2

/** Tournament sets of one Pokémon that are enough to read its moves from, and moves a usage list must hold. */
private const val MOVE_TEAMS_MIN = 4
private const val MOVE_LIST_MIN = 8

/** An item is usual on a Pokémon from this share of its ladder or tournament sets on. */
const val USUAL_ITEM_SHARE = 0.05

/** The Choice items [usage] shows as normal; none without usage. */
fun usualChoiceItems(usage: SlotUsage?): Set<String> =
    usage?.items.orEmpty().filter { (item, share) -> item.id in CHOICE_ITEMS && share >= CHOICE_SHARE_MIN }.mapTo(HashSet()) { it.first.id }

/** The items at least [USUAL_ITEM_SHARE] of the sets in [usage] hold; none without usage. */
fun usualItems(usage: SlotUsage?): Set<String> = usage?.items.orEmpty().filter { it.second >= USUAL_ITEM_SHARE }.mapTo(HashSet()) { it.first.id }

/** The Choice items that are normal per species in [context]: on the ladder, in the monthly file or on its tournament teams. */
internal class ChoiceUse(private val context: BrainContext) {
    private val known = ConcurrentHashMap<String, Set<String>>()
    private val sets by lazy { context.played.groupBy { it.speciesId!! } }
    private val onTeams by lazy { sets.mapValues { (_, l) -> l.map { it.item } } }
    private val usual = ConcurrentHashMap<String, Set<String>>()

    fun of(speciesId: String): Set<String> = known.getOrPut(speciesId) {
        val species = context.data.speciesById[speciesId]
        val id = if (species?.isMega == true) megaTeamForm(context.data, species) ?: speciesId else speciesId
        val items = onTeams[id].orEmpty()
        val teams = CHOICE_ITEMS.filter { c -> items.count { it == c }.let { it >= CHOICE_TEAMS_MIN && it >= CHOICE_SHARE_MIN * items.size } }
        usualChoiceItems(context.usageFor(id)) + usualChoiceItems((context.usageFor as? SlotUsageLookup)?.fromFile(id)) + teams
    }

    /** The items at least [USUAL_ITEM_SHARE] of the sets of battle form [formId] hold, on the ladder, in the monthly file or on tournament teams. */
    fun usualItems(formId: String): Set<String> = usual.getOrPut(formId) {
        val items = setsOf(formId).map { it.item }
        val teams = items.filterNotNull().groupingBy { it }.eachCount().filterValues { it >= CHOICE_TEAMS_MIN && it >= USUAL_ITEM_SHARE * items.size }.keys
        usualItems(context.usageFor(formId)) + usualItems((context.usageFor as? SlotUsageLookup)?.fromFile(formId)) + teams
    }

    /** How often each move is on a battle form, the highest of every source; [known]: some source lists enough to say a move is rare. */
    private class MoveUse(val shares: Map<String, Double>, val known: Boolean)
    private val moveUse = ConcurrentHashMap<String, MoveUse>()

    private fun movesOn(formId: String, speciesId: String): MoveUse = moveUse.getOrPut(formId) {
        val file = context.usageFor as? SlotUsageLookup
        val rows = listOfNotNull(context.usageFor(formId) ?: context.usageFor(speciesId), file?.let { it.fromFile(formId) ?: it.fromFile(speciesId) })
        val teams = setsOf(formId)
        val shares = HashMap<String, Double>()
        for (u in rows) for ((m, p) in u.moves) shares.merge(m.id, p, ::maxOf)
        if (teams.size >= MOVE_TEAMS_MIN) teams.flatMap { it.moves.filterNotNull().distinct() }.groupingBy { it }.eachCount().forEach { (id, n) -> shares.merge(id, n.toDouble() / teams.size, ::maxOf) }
        // A list that stops above the line says nothing about what is below it.
        MoveUse(shares, teams.size >= MOVE_TEAMS_MIN || rows.any { u -> u.moves.size >= MOVE_LIST_MIN && u.moves.minOf { it.second } < USUAL_ITEM_SHARE })
    }

    /** The share of [slot]'s battle form that runs [move], the highest on the ladder, in the monthly file or on tournament teams; null when nobody knows. */
    fun moveShare(slot: TeamSlot, move: String): Double? {
        val id = slot.speciesId ?: return null
        val use = movesOn(battleSpecies(context.data, slot)?.id ?: id, id)
        return use.shares[move] ?: if (use.known) 0.0 else null
    }

    /** True when every source has [move] on under [USUAL_ITEM_SHARE] of [slot]'s sets. */
    fun rareMove(slot: TeamSlot, move: String): Boolean = moveShare(slot, move)?.let { it < USUAL_ITEM_SHARE } == true

    /** The tournament sets that fight as [formId]: a Mega's hold its stone, a plain form's hold none. */
    private fun setsOf(formId: String): List<TeamSlot> {
        val form = context.data.speciesById[formId] ?: return emptyList()
        val id = if (form.isMega) megaTeamForm(context.data, form) ?: formId else formId
        return sets[id].orEmpty().filter { battleSpecies(context.data, it)?.id == formId }
    }

    /**
     * What tournament teams run on [formId], for a Pokémon neither the ladder nor the monthly file has a row for: a real set, however few
     * there are, comes before one worked out from its stats. Null when no team brought it.
     */
    fun fromTeams(formId: String): SlotUsage? {
        val l = setsOf(formId).ifEmpty { return null }
        val d = context.data
        fun <T : Any> shares(of: (TeamSlot) -> List<T>): List<Pair<T, Double>> =
            l.flatMap { of(it).distinct() }.groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first.toString() })).map { (x, n) -> x to n.toDouble() / l.size }
        val spreads = shares { listOf(it.nature to it.sp) }
        return SlotUsage(
            moves = shares { s -> s.moves.filterNotNull() }.mapNotNull { (id, p) -> d.movesById[id]?.let { it to p } },
            abilities = if (d.speciesById.getValue(formId).isMega) emptyList() else shares { listOfNotNull(it.ability) }.mapNotNull { (id, p) -> d.abilitiesById[id]?.let { it to p } },
            items = shares { listOfNotNull(it.item) }.mapNotNull { (id, p) -> d.itemsById[id]?.let { it to p } },
            natures = shares { listOf(it.nature) }, spreads = spreads.map { it.first }, live = false, source = "Tournament teams", pairingGuessed = false,
            spreadShares = spreads.map { it.second },
        )
    }

    /**
     * The ability [species] has before it Mega Evolves, as players run it: Chlorophyll on a Venusaur that holds its stone. A Mega's own row
     * only names the Mega's ability, and the first one of the dex is often not the one in use.
     */
    fun startAbility(species: Species): String {
        val legal = abilityIds(species)
        fun top(u: SlotUsage?) = u?.abilities?.map { it.first.id }?.firstOrNull { it in legal }
        return top(context.usageFor(species.id)) ?: top((context.usageFor as? SlotUsageLookup)?.fromFile(species.id))
            ?: sets[species.id].orEmpty().mapNotNull { it.ability }.filter { it in legal }.groupingBy { it }.eachCount().maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
            ?: species.abilities.slot0
    }

    /** [u], [speciesId]'s row, without the Choice items that few run on it: a free place in the list never makes one a suggestion. */
    fun filter(speciesId: String, u: SlotUsage): SlotUsage {
        if (u.items.none { it.first.id in CHOICE_ITEMS }) return u
        val normal = of(speciesId)
        return if (u.items.all { it.first.id !in CHOICE_ITEMS || it.first.id in normal }) u
        else u.copy(items = u.items.filter { it.first.id !in CHOICE_ITEMS || it.first.id in normal })
    }
}
