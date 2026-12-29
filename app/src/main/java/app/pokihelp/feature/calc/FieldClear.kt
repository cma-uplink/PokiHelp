package app.pokihelp.feature.calc

import app.pokihelp.core.domain.damage.Field

/**
 * "Clear all": a fresh field in the same format, no Tailwind, no Trick Room. The spread card's "hits one target" switch stays:
 * it is not on the field card, so clearing the field must not flip it out of sight.
 */
fun clearField(inputs: CalcInputs): CalcInputs = inputs.copy(
    field = Field(doubles = inputs.field.doubles, spreadHitsMultiple = inputs.field.spreadHitsMultiple), tailwind = false, trickRoom = false,
)

/**
 * Undo of [clearField] (item 31): [before]'s field, Tailwind and Trick Room back on [now]. What "Clear all" leaves alone stays
 * [now]'s: the format, the spread card's switch, and both Pokémon.
 */
fun restoreField(now: CalcInputs, before: CalcInputs): CalcInputs = now.copy(
    field = before.field.copy(doubles = now.field.doubles, spreadHitsMultiple = now.field.spreadHitsMultiple),
    tailwind = before.tailwind, trickRoom = before.trickRoom,
)
