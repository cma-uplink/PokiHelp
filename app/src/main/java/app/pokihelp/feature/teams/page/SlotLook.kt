package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import androidx.compose.runtime.compositionLocalOf
import app.pokihelp.core.data.Ability
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.SlotView

/** What the team page draws for one slot: the form its held stone makes. */
data class SlotLook(val name: String, val spriteId: String, val types: List<String>, val shiny: Boolean = false)

/** Null for an empty slot. Shiny shows only for our own Pokémon ([own]); the form never depends on it. */
fun slotLook(view: SlotView, own: Boolean = true): SlotLook? {
    val s = view.form ?: view.species ?: return null
    return SlotLook(displayName(s), s.spriteId, s.types, shiny = own && view.slot.shiny)
}

/** Whether slot i of the open team is shiny, for the team page's sprites that only know a slot number. Foes pass null: never shiny. */
val LocalSlotShiny = compositionLocalOf<(Int?) -> Boolean> { { false } }

/** Slot i of the open team, for the peek card of the same sprites. Foes pass null: never the player's own set. */
val LocalSlotSet = compositionLocalOf<(Int?) -> TeamSlot?> { { null } }

/** The Mega form's fixed ability, as one plain line over the base abilities' rows: "After Mega Evolving: Mega Sol". */
fun megaAbilityLabel(ability: Ability): String = "$MEGA_ABILITY_LEAD${ability.name}"

/** The line's lead-in, kept apart so the ability's name can be set in its own weight. */
const val MEGA_ABILITY_LEAD = "After Mega Evolving: "
