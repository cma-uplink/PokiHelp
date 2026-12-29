package app.pokihelp.feature.teams.page

import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.Saver
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.feature.teams.TeamEditorActions
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Item Clause by hand (owner, 2026-12-26): slot [to] picked [itemId], which slot [from] holds now. The item moves; [from] gets a
 * replacement the player confirms first, so the team never holds two of one item. [set]: the whole set [to] takes with it (a saved
 * build from My Pokémon), or null when only the item changes.
 */
@Serializable
internal data class ItemMove(val itemId: String, val to: Int, val from: Int, val set: TeamSlot? = null)

/** Keeps an open "Move this item?" question through a rotation. */
internal val itemMoveSaver: Saver<ItemMove?, String> = Saver({ m -> m?.let { Json.encodeToString(ItemMove.serializer(), it) } }, { Json.decodeFromString(ItemMove.serializer(), it) })

/**
 * The move a pick of [itemId] for slot [to] needs, or null when no other filled slot holds it (then the pick applies as it is).
 * [set]: a whole set for [to] that holds [itemId] (a saved build).
 */
internal fun itemMoveFor(itemId: String?, slots: List<TeamSlot>, to: Int, set: TeamSlot? = null): ItemMove? {
    if (itemId == null || (set == null && slots.getOrNull(to)?.item == itemId)) return null
    val from = slots.indices.firstOrNull { it != to && slots[it].item == itemId && slots[it].speciesId != null } ?: return null
    return ItemMove(itemId, to, from, set)
}

/** The team the replacement is chosen on: [ItemMove.to] holds the item, [ItemMove.from] holds nothing. */
internal fun itemMoveTrial(slots: List<TeamSlot>, move: ItemMove): List<TeamSlot> = slots.mapIndexed { i, s ->
    when (i) {
        move.to -> (move.set ?: s).copy(item = move.itemId)
        move.from -> s.copy(item = null)
        else -> s
    }
}

/** The team after "Move item": the new holder has the item, the previous one [replacement] (null: no item). */
internal fun applyItemMove(slots: List<TeamSlot>, move: ItemMove, replacement: String?): List<TeamSlot> =
    itemMoveTrial(slots, move).mapIndexed { i, s -> if (i == move.from) s.copy(item = replacement?.takeUnless { it == move.itemId }) else s }

/** "Move item" as one edit, so one Undo puts both Pokémon back. */
internal fun moveItem(actions: TeamEditorActions, team: Team, move: ItemMove, replacement: String?) =
    actions.onReplaceTeam(team.copy(slots = applyItemMove(team.slots, move, replacement)))

/** One replacement for the previous holder: the item, its name, and the one-line why. [fromUsage]: the why reads usage numbers. */
internal data class ReplacementPick(val itemId: String, val name: String, val reason: String, val fromUsage: Boolean)

/** How many replacements the dialog offers: the suggestion, then up to three under "Other item". */
internal const val REPLACEMENT_PICKS = 4

/**
 * True when slot [from] of [trial] can take [itemId]: an item in the data and in Champions that no other member holds (the moved
 * item and the new holder's included), and a Mega Stone only for its own species while no other member holds a stone. [stones]
 * maps each Mega Stone to the species that use it ([app.pokihelp.feature.teams.brainui.megaStoneUsers]).
 */
internal fun freeForHolder(itemId: String, trial: List<TeamSlot>, from: Int, data: GameData, stones: Map<String, Set<String>>): Boolean {
    if (itemId !in data.itemsById || itemId in data.notInChampionsItems) return false
    if (trial.withIndex().any { (i, s) -> i != from && s.item == itemId }) return false
    val users = stones[itemId] ?: return true
    return trial.getOrNull(from)?.speciesId in users && trial.withIndex().none { (i, s) -> i != from && s.item in stones }
}

/**
 * The previous holder's replacements, best first (at most [limit]). The item advisor's free picks for it on the [trial] team come
 * first ([advice]: usage, then its rules, which know Trick Room, Iron Ball and the rest of the set); then its most used items not
 * listed yet ([used], live numbers first, Smogon as the fallback). Every pick passes [freeForHolder] and is not [blocked] by the user. Empty: it is left with no item.
 * The why is the usage line when [used] lists the item, else the advisor's first reason.
 */
internal fun replacementPicks(
    trial: List<TeamSlot>, move: ItemMove, data: GameData, advice: ItemAdvice?, used: MostUsed?, stones: Map<String, Set<String>>,
    limit: Int = REPLACEMENT_PICKS, blocked: Set<String> = emptySet(),
): List<ReplacementPick> {
    if (trial.getOrNull(move.from)?.speciesId == null) return emptyList()
    val usedItems = used?.items.orEmpty().map { it.first.id to it.second }
    fun free(id: String) = id != move.itemId && id !in blocked && freeForHolder(id, trial, move.from, data, stones)
    fun usageReason(id: String): String? {
        val at = usedItems.indexOfFirst { it.first == id }.takeIf { it >= 0 } ?: return null
        return "On ${(usedItems[at].second * 100).roundToInt()}% of its sets"
    }
    val out = LinkedHashMap<String, ReplacementPick>()
    fun add(id: String, fallback: String?) {
        if (id in out || !free(id)) return
        val usage = usageReason(id)
        val reason = usage ?: fallback ?: return
        out[id] = ReplacementPick(id, data.itemsById.getValue(id).name, reason, usage != null)
    }
    advice?.suggested?.filter { it.takenBySlot == null }?.forEach { s ->
        val rule = s.reasons.firstOrNull { it.key != "usage:item" }?.text
        add(s.itemId, rule ?: s.usage?.let { "On ${(it * 100).roundToInt()}% of its sets" })
    }
    usedItems.forEach { (id, _) -> add(id, null) }
    return out.values.take(limit)
}
