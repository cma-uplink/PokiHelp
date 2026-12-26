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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons

/**
 * The Field section ([CalcSection]): its label row is the 48dp toggle, with the summary and the chevron in the label's trailing.
 * Shut, the presets show on one line ([OneRowChips]); the "+N" arrow opens the section, whose grouped rows hold every choice.
 */
@OptIn(ExperimentalLayoutApi::class)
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
                    PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
                }
            }
        }
    }, modifier) {
        // Presets show while the section is shut (spec 3); open, the grouped rows below hold the same choices, so they'd repeat.
        // One line, as many as fit, then "+N", which opens the section; terrains and "Clear all" are in the open section.
        if (!open) LabelGroup(COLLAPSED_PRESETS.map { it.label }) {
            OneRowChips(COLLAPSED_PRESETS.size, { hidden -> "Open Field: $hidden more presets" }, { open = true }) {
                COLLAPSED_PRESETS.forEach { p -> PixelFilterChip(p.label, presetOn(inputs, p), { actions.onPreset(p) }, leading = { FieldIcon(p.icon) }) }
            }
        }
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            // Density pass: each label leads its own chip row (was a line of its own), so no blank band under the header.
            Column {
                ChoiceChips("Weather", Weather.entries, field.weather, FieldIcons::of) { actions.onField(field.copy(weather = it)) }
                ChoiceChips("Terrain", Terrain.entries, field.terrain, FieldIcons::of) { actions.onField(field.copy(terrain = it)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    ChipLabel("Screens")
                    LabelGroup(listOf("Reflect", "Light Screen", "Aurora Veil")) {
                        ToggleChip("Reflect", FieldIcons.reflect, field.reflect) { actions.onField(field.copy(reflect = it)) }
                        ToggleChip("Light Screen", FieldIcons.lightScreen, field.lightScreen) { actions.onField(field.copy(lightScreen = it)) }
                        ToggleChip("Aurora Veil", FieldIcons.auroraVeil, field.auroraVeil) { actions.onField(field.copy(auroraVeil = it)) }
                    }
                }
                // Doubles only: in Singles the only abilities in play are the two Pokémon's own, which already count.
                if (field.doubles) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        ChipLabel("Attacker's ally")
                        LabelGroup(listOf("Helping Hand") + ALLY_ABILITIES.map { it.second }) {
                            ToggleChip("Helping Hand", FieldIcons.helpingHand, field.helpingHand) { actions.onField(field.copy(helpingHand = it)) }
                            ALLY_ABILITIES.forEach { (id, name) -> ToggleChip(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        ChipLabel("Defender's ally")
                        LabelGroup(listOf("Friend Guard", GUARD_ABILITIES.first().second)) {
                            ToggleChip("Friend Guard", FieldIcons.friendGuard, field.friendGuard) { actions.onField(field.copy(friendGuard = it)) }
                            // Armor Tail: priority moves into the defender fail (the result says so).
                            GUARD_ABILITIES.first().let { (id, name) -> ToggleChip(name, null, id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        ChipLabel("On the field")
                        LabelGroup(FIELD_WIDE_ABILITIES.map { it.second }) {
                            FIELD_WIDE_ABILITIES.forEach { (id, name) -> ToggleChip(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } }
                        }
                    }
                }
                SwitchRow("Critical hit", null, field.crit, FieldIcons.crit) { actions.onField(field.copy(crit = it)) }
                SwitchRow("Tailwind", "Attacker's side doubles its Speed", inputs.tailwind, FieldIcons.tailwind, onChange = actions::onTailwind)
                SwitchRow("Trick Room", "Slower Pokémon move first", inputs.trickRoom, FieldIcons.trickRoom, onChange = actions::onTrickRoom)
                PixelButton("Clear all", actions::onClearField, style = PixelButtonStyle.Secondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> ChoiceChips(title: String, options: List<T>, selected: T, icon: (T) -> ImageVector?, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        ChipLabel(title)
        LabelGroup(options.map { enumLabel(it) }) { options.forEach { o -> ToggleChip(enumLabel(o), icon(o), o == selected) { onSelect(o) } } }
    }
}

@Composable
private fun ChipLabel(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) // form label: Inter (F3)

@Composable
private fun ToggleChip(text: String, icon: ImageVector?, selected: Boolean, onToggle: (Boolean) -> Unit) {
    PixelFilterChip(text, selected, { onToggle(!selected) }, leading = icon?.let { { FieldIcon(it) } })
}
