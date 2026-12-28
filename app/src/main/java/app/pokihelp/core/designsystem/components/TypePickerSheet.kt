package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.ALL_TYPES

/**
 * Pure picking rule of [TypePickerSheet]: tapping [type] with [max] 1 selects only it (or clears it); otherwise it toggles,
 * and a new type is ignored once [max] are picked. Types use [ALL_TYPES] spelling ("Fire").
 */
fun toggleType(selected: Set<String>, type: String, max: Int): Set<String> = when {
    type in selected -> selected - type
    max == 1 -> setOf(type)
    selected.size >= max -> selected
    else -> selected + type
}

/** "Types: Fire, Water" in chart order, or "All types" when nothing is picked: the [TypeFilterButton] label. */
fun typeFilterLabel(selected: Set<String>): String =
    if (selected.isEmpty()) "All types" else "Types: " + ALL_TYPES.filter { it in selected }.joinToString(", ")

/**
 * A centred picker ([PickerDialog]) with a grid of the 18 types (3 columns, 2 on narrow screens with large text) (type-coloured tiles with their symbols and names), multi-select up to [max] (with [max]
 * 1 a tap swaps the pick), and "Clear" and "Done" buttons. [onDone] gets the new set; dismissing the picker returns
 * [selected] unchanged. The caller shows the sheet while its own flag is set and clears that flag in [onDone].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypePickerSheet(selected: Set<String>, max: Int, onDone: (Set<String>) -> Unit) = PickerDialog(if (max == 1) "Pick a type" else "Pick up to $max types", { onDone(selected) }) {
    var picked by rememberSaveable { mutableStateOf(selected.toList()) }
    val set = picked.toSet()
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    // The grid scrolls inside the card when it must (large text); Clear and Done stay in view under it.
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text("${set.size} of $max picked", style = t.body, color = c.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ALL_TYPES.chunked(typeTileColumns()).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { type ->
                        val on = type in set
                        TypePickTile(type, on, { picked = toggleType(set, type, max).toList() }, Modifier.weight(1f), enabled = on || max == 1 || set.size < max)
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = Spacing.sm + Spacing.xs, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Clear", { picked = emptyList() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = set.isNotEmpty())
        PixelButton("Done", { onDone(set) }, Modifier.weight(1f), icon = PixelIcons.check)
    }
}

/** Type tiles in a row: six, or three with large text. */
@Composable
fun typeTileColumns(): Int = if (isLargeText()) 3 else 6

/**
 * One compact chip reading [typeFilterLabel] ("Types: Fire, Water" or "All types") with a chevron; [onClick] opens a
 * [TypePickerSheet]. Highlighted while a filter is set.
 */
@Composable
fun TypeFilterButton(selected: Set<String>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val on = selected.isNotEmpty()
    // UI audit A1: a set filter is the selection ink with its notch, not gold.
    PixelSurface(
        modifier, shape = PixelShapes.c2, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (on) pick.content else c.onSurface, shadow = 2.dp, onClick = onClick, tileHeight = LocalDenseTokens.current.chipTile,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(
            // Intrinsic width first: in a lazy or scrolling row the width is unbounded, and a weighted label would get 0dp
            // (one letter per line). Bounded parents still cap it, and then the label wraps at spaces.
            Modifier.align(Alignment.Center).width(IntrinsicSize.Max).padding(horizontal = narrowPad(10.dp, 8.dp), vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = typeFilterLabel(selected)
            Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.label.forLabel(label)) // "Types: Fire, Water" is Inter
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}
