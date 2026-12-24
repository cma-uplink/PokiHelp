package app.pokihelp.feature.calc

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather

/** One-tap field setups (spec 3). Weathers replace each other, as do terrains; Screens is Reflect plus Light Screen. */
enum class FieldPreset(val label: String) {
    SUN("Sun"), RAIN("Rain"), SAND("Sand"), SNOW("Snow"),
    ELECTRIC("Electric Terrain"), GRASSY("Grassy Terrain"), PSYCHIC("Psychic Terrain"), MISTY("Misty Terrain"),
    TAILWIND("Tailwind"), TRICK_ROOM("Trick Room"), SCREENS("Screens"),
}

/** What the closed Field card shows: no terrains (they sit in the open card, and the summary still names an active one). */
val COLLAPSED_PRESETS: List<FieldPreset> = FieldPreset.entries.filter { it !in setOf(FieldPreset.ELECTRIC, FieldPreset.GRASSY, FieldPreset.PSYCHIC, FieldPreset.MISTY) }

/** The preset's glyph, shown before its word. */
val FieldPreset.icon: ImageVector get() = when (this) {
    FieldPreset.TAILWIND -> FieldIcons.tailwind
    FieldPreset.TRICK_ROOM -> FieldIcons.trickRoom
    FieldPreset.SCREENS -> FieldIcons.screens
    else -> weatherOf(this)?.let(FieldIcons::of) ?: terrainOf(this)?.let(FieldIcons::of) ?: FieldIcons.screens
}

private fun weatherOf(p: FieldPreset): Weather? = when (p) {
    FieldPreset.SUN -> Weather.SUN
    FieldPreset.RAIN -> Weather.RAIN
    FieldPreset.SAND -> Weather.SAND
    FieldPreset.SNOW -> Weather.SNOW
    else -> null
}

private fun terrainOf(p: FieldPreset): Terrain? = when (p) {
    FieldPreset.ELECTRIC -> Terrain.ELECTRIC
    FieldPreset.GRASSY -> Terrain.GRASSY
    FieldPreset.PSYCHIC -> Terrain.PSYCHIC
    FieldPreset.MISTY -> Terrain.MISTY
    else -> null
}

/** The field already matches [p], so its chip shows as selected. */
fun presetOn(inputs: CalcInputs, p: FieldPreset): Boolean {
    val f = inputs.field
    return when (p) {
        FieldPreset.TAILWIND -> inputs.tailwind
        FieldPreset.TRICK_ROOM -> inputs.trickRoom
        FieldPreset.SCREENS -> f.reflect && f.lightScreen
        else -> weatherOf(p)?.let { it == f.weather } ?: (terrainOf(p) == f.terrain)
    }
}

/** Turns [p] on, or off when it is already on. */
fun togglePreset(inputs: CalcInputs, p: FieldPreset): CalcInputs {
    val on = presetOn(inputs, p)
    val f = inputs.field
    val weather = weatherOf(p)
    val terrain = terrainOf(p)
    return when {
        p == FieldPreset.TAILWIND -> inputs.copy(tailwind = !on)
        p == FieldPreset.TRICK_ROOM -> inputs.copy(trickRoom = !on)
        p == FieldPreset.SCREENS -> inputs.copy(field = f.copy(reflect = !on, lightScreen = !on))
        weather != null -> inputs.copy(field = f.copy(weather = if (on) Weather.NONE else weather))
        terrain != null -> inputs.copy(field = f.copy(terrain = if (on) Terrain.NONE else terrain))
        else -> inputs
    }
}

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
