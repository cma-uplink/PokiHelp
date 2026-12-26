package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Spacing

import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import androidx.compose.ui.graphics.vector.ImageVector


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.SectionLabel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.filterLabelWidth
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.components.PixelFilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.FilterOption
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * The Field section ([CalcSection]): its label row is the 48dp toggle, with the summary and the chevron in the label's trailing.
 * Shut, the presets show on one line ([OneRowChips]); the "+N" arrow opens the section, whose grouped rows hold every choice.
 */
@Composable
internal fun FieldPanel(inputs: CalcInputs, actions: CalcActions, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    val field = inputs.field
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val caps = "FIELD" // as SectionLabel draws it
    val labelStyle = MaterialTheme.pokiType.eyebrowNow(caps)
    CalcSection({
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // "FIELD" keeps its word; the summary takes the rest of the line, shrinks to the caption size, then ends in "…".
            val room = trailingRoomDp(maxWidth.value, measurer.widthDp(caps, labelStyle, density) + 2f, Spacing.sm.value)
            SectionLabel(
                "Field",
                Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Collapse field" else "Expand field") { open = !open }
                    .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
            ) {
                Row(Modifier.widthIn(max = room.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    FitText(fieldSummary(field, inputs.tailwind, inputs.trickRoom), MaterialTheme.pokiType.body, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // "Clear" (was a "Clear all" button under the rows) sits in the header while the open field has anything on.
                    if (open && clearField(inputs) != inputs) SheetClearAction("Clear", actions::onClearField, Modifier.semantics { contentDescription = CLEAR_FIELD })
                    PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
                }
            }
        }
    }, modifier) {
        // Presets show while the section is shut (spec 3); open, the grouped rows below hold the same choices, so they'd repeat.
        // One line, as many as fit, then "+N", which opens the section; terrains are in the open section, "Clear" in its header.
        if (!open) LabelGroup(COLLAPSED_PRESETS.map { it.label }) {
            OneRowChips(COLLAPSED_PRESETS.size, { hidden -> "Open Field: $hidden more presets" }, { open = true }) {
                COLLAPSED_PRESETS.forEach { p -> PixelFilterChip(p.label, presetOn(inputs, p), { actions.onPreset(p) }, leading = { FieldIcon(p.icon) }) }
            }
        }
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            // Owner rule (no wasted space): one labelled line of small chips per group, "+N" for the rest, never wrapped; "Clear"
            // is in the header. Weather and terrain: nothing picked is none, and a tap on the picked one clears it.
            Column {
                val w = filterLabelWidth(FIELD_ROWS)
                ChoiceChips(FIELD_ROWS[0], Weather.entries.filter { it != Weather.NONE }, field.weather, Weather.NONE, w, FieldIcons::of) { actions.onField(field.copy(weather = it)) }
                ChoiceChips(FIELD_ROWS[1], Terrain.entries.filter { it != Terrain.NONE }, field.terrain, Terrain.NONE, w, FieldIcons::of) { actions.onField(field.copy(terrain = it)) }
                LabelGroup(listOf("Reflect", "Light Screen", "Aurora Veil")) {
                    CompactFilterRow(
                        FIELD_ROWS[2],
                        listOf(
                            toggle("Reflect", FieldIcons.reflect, field.reflect) { actions.onField(field.copy(reflect = it)) },
                            toggle("Light Screen", FieldIcons.lightScreen, field.lightScreen) { actions.onField(field.copy(lightScreen = it)) },
                            toggle("Aurora Veil", FieldIcons.auroraVeil, field.auroraVeil) { actions.onField(field.copy(auroraVeil = it)) },
                        ),
                        labelWidth = w, onClear = { actions.onField(field.copy(reflect = false, lightScreen = false, auroraVeil = false)) },
                    )
                }
                // Doubles only: in Singles the only abilities in play are the two Pokémon's own, which already count.
                if (field.doubles) {
                    LabelGroup(listOf("Helping Hand") + ALLY_ABILITIES.map { it.second }) {
                        CompactFilterRow(
                            FIELD_ROWS[3],
                            listOf(toggle("Helping Hand", FieldIcons.helpingHand, field.helpingHand) { actions.onField(field.copy(helpingHand = it)) }) +
                                ALLY_ABILITIES.map { (id, name) -> toggle(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } },
                            labelWidth = w,
                            onClear = { actions.onField(ALLY_ABILITIES.fold(field.copy(helpingHand = false)) { f, (id, _) -> withFieldAbility(f, id, false) }) },
                        )
                    }
                    LabelGroup(listOf("Friend Guard", GUARD_ABILITIES.first().second)) {
                        val (guardId, guardName) = GUARD_ABILITIES.first()
                        CompactFilterRow(
                            FIELD_ROWS[4],
                            listOf(
                                toggle("Friend Guard", FieldIcons.friendGuard, field.friendGuard) { actions.onField(field.copy(friendGuard = it)) },
                                // Armor Tail: priority moves into the defender fail (the result says so).
                                toggle(guardName, null, guardId in field.fieldAbilities) { actions.onField(withFieldAbility(field, guardId, it)) },
                            ),
                            labelWidth = w, onClear = { actions.onField(withFieldAbility(field.copy(friendGuard = false), guardId, false)) },
                        )
                    }
                    LabelGroup(FIELD_WIDE_ABILITIES.map { it.second }) {
                        CompactFilterRow(
                            FIELD_ROWS[5],
                            FIELD_WIDE_ABILITIES.map { (id, name) -> toggle(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } },
                            labelWidth = w, onClear = { actions.onField(FIELD_WIDE_ABILITIES.fold(field) { f, (id, _) -> withFieldAbility(f, id, false) }) },
                        )
                    }
                }
                // Crit, Tailwind and Trick Room: on/off chips in one line (were three switch rows with always-open help).
                LabelGroup(listOf("Critical hit", "Tailwind", "Trick Room")) {
                    CompactFilterRow(
                        FIELD_ROWS[6],
                        listOf(
                            toggle("Critical hit", FieldIcons.crit, field.crit) { actions.onField(field.copy(crit = it)) },
                            toggle("Tailwind", FieldIcons.tailwind, inputs.tailwind, spoken = "Tailwind, attacker's side doubles its Speed", onToggle = actions::onTailwind),
                            toggle("Trick Room", FieldIcons.trickRoom, inputs.trickRoom, spoken = "Trick Room, slower Pokémon move first", onToggle = actions::onTrickRoom),
                        ),
                        labelWidth = w,
                    )
                }
            }
        }
    }
}

internal const val CLEAR_FIELD = "Clear all field conditions"

/** The open Field's row labels, in order (the three ally rows are Doubles only). */
internal val FIELD_ROWS = listOf("Weather", "Terrain", "Screens", "Attacker's ally", "Defender's ally", "On the field", "Also")

/** One choice of [options] in a labelled row; [none] is what nothing picked means (a tap on the picked chip goes back to it). */
@Composable
private fun <T : Enum<T>> ChoiceChips(title: String, options: List<T>, selected: T, none: T, labelWidth: Dp, icon: (T) -> ImageVector?, onSelect: (T) -> Unit) {
    LabelGroup(options.map { enumLabel(it) }) {
        CompactFilterRow(
            title, options.map { o -> FilterOption(enumLabel(o), o == selected, { onSelect(if (o == selected) none else o) }, leading = icon(o)?.let { { FieldIcon(it, size = SmallChipIcon) } }) },
            labelWidth = labelWidth, single = true,
        )
    }
}

/** An on/off option of a Field row: a tap flips it. */
private fun toggle(text: String, icon: ImageVector?, selected: Boolean, spoken: String? = null, onToggle: (Boolean) -> Unit) =
    FilterOption(text, selected, { onToggle(!selected) }, leading = icon?.let { { FieldIcon(it, size = SmallChipIcon) } }, spoken = spoken)
