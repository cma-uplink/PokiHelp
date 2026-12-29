package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather

/** The summary the closed Field row ends with: what is on, without the format, which the top bar says ("Rain · Helping Hand"). */
internal fun fieldOnSummary(inputs: CalcInputs): String =
    fieldSummary(inputs.field, inputs.tailwind, inputs.trickRoom).split(" · ").drop(1).joinToString(" · ")

/**
 * Field (C2): one row that opens a line of chips per group. "Clear" is in the row while anything is on. KO odds shows it as
 * "Conditions" ([title]) without the last row ([also]: critical hit, Tailwind, Trick Room), with rows of its own ([more]) and what
 * they add to the closed row's summary ([moreSummary]).
 */
@Composable
internal fun FieldPanel(
    inputs: CalcInputs, actions: CalcActions, modifier: Modifier = Modifier, initiallyOpen: Boolean = false, title: String = "Field", also: Boolean = true,
    moreSummary: List<String> = emptyList(), more: (@Composable () -> Unit)? = null,
) {
    val field = inputs.field
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val any = clearField(inputs) != inputs
    Column(modifier.fillMaxWidth()) {
        ExpandRow(
            title, open, { open = !open }, title.lowercase(), trailing = if (open) null else (listOf(fieldOnSummary(inputs)) + moreSummary).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { null },
            action = if (open && any) ({ TextLink("Clear", actions::onClearField, Modifier.padding(horizontal = 12.dp), spoken = CLEAR_FIELD) }) else null,
        )
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            Column {
                val w = FIELD_LABEL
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
                        labelWidth = w, chipPad = FIELD_CHIP_PAD, pickedFirst = true, onClear = { actions.onField(field.copy(reflect = false, lightScreen = false, auroraVeil = false)) },
                    )
                }
                // Doubles only: in Singles the only abilities in play are the two Pokémon's own, which already count.
                if (field.doubles) {
                    LabelGroup(listOf("Helping Hand") + ALLY_ABILITIES.map { it.second }) {
                        CompactFilterRow(
                            FIELD_ROWS[3],
                            listOf(toggle("Helping Hand", FieldIcons.helpingHand, field.helpingHand) { actions.onField(field.copy(helpingHand = it)) }) +
                                ALLY_ABILITIES.map { (id, name) -> toggle(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } },
                            labelWidth = w, chipPad = FIELD_CHIP_PAD, pickedFirst = true,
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
                            labelWidth = w, chipPad = FIELD_CHIP_PAD, pickedFirst = true, onClear = { actions.onField(withFieldAbility(field.copy(friendGuard = false), guardId, false)) },
                        )
                    }
                    LabelGroup(FIELD_WIDE_ABILITIES.map { it.second }) {
                        CompactFilterRow(
                            FIELD_ROWS[5],
                            FIELD_WIDE_ABILITIES.map { (id, name) -> toggle(name, FieldIcons.ability(id), id in field.fieldAbilities) { actions.onField(withFieldAbility(field, id, it)) } },
                            labelWidth = w, chipPad = FIELD_CHIP_PAD, pickedFirst = true, onClear = { actions.onField(FIELD_WIDE_ABILITIES.fold(field) { f, (id, _) -> withFieldAbility(f, id, false) }) },
                        )
                    }
                }
                // Crit, Tailwind and Trick Room: on/off chips in one line (were three switch rows with always-open help).
                if (also) LabelGroup(listOf("Critical hit", "Tailwind", "Trick Room")) {
                    CompactFilterRow(
                        FIELD_ROWS[6],
                        listOf(
                            toggle("Critical hit", FieldIcons.crit, field.crit) { actions.onField(field.copy(crit = it)) },
                            toggle("Tailwind", FieldIcons.tailwind, inputs.tailwind, spoken = "Tailwind, attacker's side doubles its Speed", onToggle = actions::onTailwind),
                            toggle("Trick Room", FieldIcons.trickRoom, inputs.trickRoom, spoken = "Trick Room, slower Pokémon move first", onToggle = actions::onTrickRoom),
                        ),
                        labelWidth = w, chipPad = FIELD_CHIP_PAD, pickedFirst = true,
                    )
                }
                more?.invoke()
            }
        }
    }
}

/** The group's word and the 8dp after it: 72 + 8. */
private val FIELD_LABEL = 80.dp
private val FIELD_CHIP_PAD = 8.dp

internal const val CLEAR_FIELD = "Clear all field conditions"

/** The open Field's row labels, in order (the three ally rows are Doubles only). */
internal val FIELD_ROWS = listOf("Weather", "Terrain", "Screens", "Attacker's ally", "Defender's ally", "On the field", "Also")

/** One choice of [options] in a labelled row; [none] is what nothing picked means (a tap on the picked chip goes back to it). */
@Composable
private fun <T : Enum<T>> ChoiceChips(title: String, options: List<T>, selected: T, none: T, labelWidth: Dp, icon: (T) -> ImageVector?, onSelect: (T) -> Unit) {
    LabelGroup(options.map { enumLabel(it) }) {
        CompactFilterRow(
            title, options.map { o -> FilterOption(enumLabel(o), o == selected, { onSelect(if (o == selected) none else o) }, leading = icon(o)?.let { { FieldIcon(it) } }) },
            labelWidth = labelWidth, single = true, chipPad = FIELD_CHIP_PAD, pickedFirst = true, onClear = { onSelect(none) },
        )
    }
}

/** An on/off option of a Field row: a tap flips it. */
private fun toggle(text: String, icon: ImageVector?, selected: Boolean, spoken: String? = null, onToggle: (Boolean) -> Unit) =
    FilterOption(text, selected, { onToggle(!selected) }, leading = icon?.let { { FieldIcon(it) } }, spoken = spoken)
