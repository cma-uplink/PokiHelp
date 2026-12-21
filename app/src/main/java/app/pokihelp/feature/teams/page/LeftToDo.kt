package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.learnableMoves
import app.pokihelp.feature.teams.validateTeam

/**
 * One thing to finish or put right in [slot]; a tap opens its [field], or the Pokémon itself when null. [value] is short ("2 of 4");
 * a rule break ([broken]) is a sentence in [label] with no value.
 */
data class Todo(val slot: Int, val field: SheetField?, val label: String, val value: String? = null, val broken: Boolean = false)

/** Everything that keeps the team from being ready: rule breaks first, then each slot's open choices in sheet order. */
fun leftToDo(data: GameData, rosterIds: Set<String>, slots: List<TeamSlot>): List<Todo> =
    ruleBreaks(data, rosterIds, slots) + slots.flatMapIndexed { i, s -> openChoices(data, i, s) }

/** [slot]'s rule breaks in [field], worded as the Summary lists them: the Pokémon sheet shows them where that part is changed. */
fun breaksIn(data: GameData, rosterIds: Set<String>, slots: List<TeamSlot>, slot: Int, field: SheetField): List<String> =
    ruleBreaks(data, rosterIds, slots).filter { it.slot == slot && it.field == field }.map { it.label }

private fun ruleBreaks(data: GameData, rosterIds: Set<String>, slots: List<TeamSlot>): List<Todo> =
    validateTeam(Team("", "", slots), data, rosterIds).mapNotNull { w ->
        val at = w.jump ?: return@mapNotNull null
        val slot = slots[at]
        // A part nobody chose yet is open, not broken: it is listed below.
        val open = slot.speciesId == null || w.field == SheetField.ABILITY && slot.ability == null || w.field == SheetField.MOVES && slot.moves.all { it == null }
        if (open) null else Todo(at, w.field, w.text, broken = true)
    }

private fun openChoices(data: GameData, i: Int, slot: TeamSlot): List<Todo> {
    if (slot.speciesId == null) return listOf(Todo(i, null, "Slot ${i + 1}", "Empty"))
    val species = data.speciesById[slot.speciesId] ?: return emptyList() // already a rule break
    val room = minOf(slot.moves.size, learnableMoves(data, species).size) // Ditto knows one move
    val moves = slot.moves.count { it != null }
    val left = data.rules.maxSpTotal - slot.sp.total
    return listOfNotNull(
        Todo(i, SheetField.ABILITY, "Ability", "Not chosen").takeIf { slot.ability == null },
        Todo(i, SheetField.ITEM, "Item", "Not chosen").takeIf { slot.item == null },
        // Hardy changes nothing; with no Stat Points either, nobody chose it (as in "Fill from most used").
        Todo(i, SheetField.NATURE, "Nature", "Not chosen").takeIf { slot.nature == Nature.HARDY && slot.sp == Stats.ZERO },
        Todo(i, SheetField.MOVES, "Moves", "$moves of $room").takeIf { moves < room },
        Todo(i, SheetField.STAT_POINTS, "Stat Points", "$left left").takeIf { left > 0 },
    )
}
