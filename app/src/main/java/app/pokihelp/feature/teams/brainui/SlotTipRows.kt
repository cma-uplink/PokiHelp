package app.pokihelp.feature.teams.brainui

import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.page.scoreGain

/** One suggested change as a row: the [part] ("Move 4", "Ability", "Nature", "Spread"), what stands there now (null: nothing) and what would. [move] for a move. */
internal data class TipLine(val key: String, val part: String, val before: String?, val after: String, val move: MoveSuggestion? = null)

private fun moveKey(id: String) = "move:$id"
private const val ABILITY = "ability"
private const val NATURE = "nature"
private const val SPREAD = "spread"

/** The rows of "Suggested", in the design's order: moves, ability, nature, spread. */
internal fun tipRows(tips: SlotTips, slot: TeamSlot, data: GameData): List<TipLine> {
    fun move(id: String) = data.movesById[id]?.name ?: id
    fun ability(id: String) = data.abilitiesById[id]?.name ?: id
    return tips.moves.filter { it.moveId in data.movesById }.map { m ->
        val at = moveTarget(slot, m.moveId, m.replaceIndex)
        TipLine(moveKey(m.moveId), at?.let { "Move ${it + 1}" } ?: "Move", at?.let { slot.moves.getOrNull(it) }?.let(::move), move(m.moveId), m)
    } + listOfNotNull(
        tips.ability?.let { TipLine(ABILITY, "Ability", slot.ability?.let(::ability), ability(it)) },
        tips.nature?.let { TipLine(NATURE, "Nature", slot.nature.displayName, it.displayName) },
        tips.sp?.let { TipLine(SPREAD, "Spread", if (slot.sp.total == 0) null else spreadText(slot.sp), spreadText(it)) },
    )
}

/** [slot] with the one tip [key] taken; a move goes to its own place when it has one. */
internal fun withTip(slot: TeamSlot, tips: SlotTips, key: String, data: GameData): TeamSlot = when (key) {
    ABILITY -> slot.copy(ability = tips.ability ?: slot.ability)
    NATURE -> slot.copy(nature = tips.nature ?: slot.nature)
    SPREAD -> tips.sp?.let { slot.copy(sp = legalSp(data, it)) } ?: slot
    else -> tips.moves.firstOrNull { moveKey(it.moveId) == key }?.let { m ->
        moveTarget(slot, m.moveId, m.replaceIndex)?.let { at -> slot.copy(moves = useAll(slot.moves, listOf(m.copy(replaceIndex = at)), slot.keep)) }
    } ?: slot
}

/** [slot] with every tip taken at once; locked moves stay ([useAll]). */
internal fun withAllTips(slot: TeamSlot, tips: SlotTips, species: Species, data: GameData): TeamSlot {
    val moves = useAll(slot.moves, tips.moves.filter { it.moveId in species.learnset }, keep = slot.keep)
    return slot.copy(moves = moves, ability = tips.ability ?: slot.ability, nature = tips.nature ?: slot.nature, sp = tips.sp?.let { legalSp(data, it) } ?: slot.sp)
}

/** The key of what all gaining tips bring together ([tipGains]). */
internal const val ALL_TIPS = "all"

/** The tips worth offering: only those that raise the team's score by themselves, the moves with the biggest gain first. */
internal fun gainingTips(tips: SlotTips, gains: Map<String, Double>): SlotTips = SlotTips(
    tips.moves.filter { moveKey(it.moveId) in gains }.sortedByDescending { gains.getValue(moveKey(it.moveId)) },
    tips.ability?.takeIf { ABILITY in gains }, tips.nature?.takeIf { NATURE in gains }, tips.sp?.takeIf { SPREAD in gains },
)

/** What each tip alone is worth to the team's score, by [TipLine.key], and [ALL_TIPS] together; a tip that gains nothing by itself has no number. */
internal fun tipGains(brain: TeamBrain, slots: List<TeamSlot>, index: Int, tips: SlotTips, data: GameData, checkCancel: () -> Unit = {}): Map<String, Double> {
    val slot = slots[index]
    val now = brain.score(slots, checkCancel).total
    val alone = tipRows(tips, slot, data).mapNotNull { r ->
        val next = withTip(slot, tips, r.key, data).takeIf { it != slot } ?: return@mapNotNull null
        scoreGain(brain, slots, index, next, now, checkCancel)?.let { r.key to it }
    }.toMap()
    val species = data.speciesById[slot.speciesId]
    if (alone.size < 2 || species == null) return alone
    val all = withAllTips(slot, gainingTips(tips, alone), species, data)
    return alone + listOfNotNull(scoreGain(brain, slots, index, all, now, checkCancel)?.let { ALL_TIPS to it })
}

/** One line of "Your set vs popular". */
internal data class PopularLine(val part: String, val mine: String, val popular: String)

/**
 * [slot] beside what players run: the item always, then only what differs. Each popular move the set lacks stands beside one of the set's
 * moves that is not popular (or an empty place), in the order of the places.
 */
internal fun setVsPopular(slot: TeamSlot, p: PopularSet, data: GameData): List<PopularLine> = buildList {
    p.item?.let { (i, s) -> add(PopularLine("Item", slot.item?.let { data.itemsById[it]?.name ?: it } ?: "None", "${i.name} ${shareText(s)}")) }
    p.ability?.takeIf { it.first.id != slot.ability }?.let { (a, s) -> add(PopularLine("Ability", slot.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "None", "${a.name} ${shareText(s)}")) }
    p.nature?.takeIf { it.first != slot.nature }?.let { (n, s) -> add(PopularLine("Nature", slot.nature.displayName, "${n.displayName} ${shareText(s)}")) }
    val top = p.moves.mapTo(HashSet()) { it.move.id }
    val places = slot.moves.indices.filter { slot.moves[it] !in top }
    p.moves.filter { it.move.id !in slot.moves }.zip(places) { m, at ->
        add(PopularLine("Move ${at + 1}", slot.moves[at]?.let { data.movesById[it]?.name ?: it } ?: "None", "${m.move.name} ${shareText(m.share)}"))
    }
}
