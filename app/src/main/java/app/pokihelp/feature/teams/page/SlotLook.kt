package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Ability
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.SlotView

/** What the team page draws for one slot: the form its held stone makes. */
data class SlotLook(val name: String, val spriteId: String, val types: List<String>, val shiny: Boolean = false)

/** Null for an empty slot. [own] is for Task 5's shiny; the form never depends on it. */
@Suppress("UNUSED_PARAMETER")
fun slotLook(view: SlotView, own: Boolean = true): SlotLook? {
    val s = view.form ?: view.species ?: return null
    return SlotLook(displayName(s), s.spriteId, s.types)
}

fun megaAbilityLabel(ability: Ability): String = "${ability.name} (Mega)"
