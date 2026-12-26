package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.forLabel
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
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Three columns, two when the names would not fit whole (a 320 dp phone, large font). The card's grid is 296 dp wide on a
            // 360 dp phone: three columns of 93 dp hold "Electric" and "Fighting" with their symbols.
            val cols = if (maxWidth >= TYPE_GRID_THREE_COLUMNS * LocalDensity.current.fontScale) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ALL_TYPES.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        row.forEach { type ->
                            val on = type in set
                            TypeTile(type, on, enabled = on || max == 1 || set.size < max, Modifier.weight(1f)) {
                                picked = toggleType(set, type, max).toList()
                            }
                        }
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

/** The narrowest grid (at 1× text) that gets three columns of type tiles. */
internal val TYPE_GRID_THREE_COLUMNS = 280.dp

/** One type tile: its chip colours, symbol and name, a check when picked; greyed when the limit is reached. */
@Composable
private fun TypeTile(type: String, on: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tc = LocalPokiTypeColors.current[type]
    PixelSurface(
        modifier, shape = PixelShapes.c2, color = tc.chip, contentColor = tc.onChip, shadow = 2.dp, onClick = onClick,
        enabled = enabled, role = Role.Checkbox, tileHeight = LocalDenseTokens.current.chipTile, toggleState = ToggleableState(on),
        feedback = Feedback.Select,
    ) {
        Box(Modifier.align(Alignment.Center).padding(horizontal = narrowPad(6.dp, 4.dp), vertical = 4.dp)) {
            SymbolAndName(type, Dense.glyph) { Text(type, style = MaterialTheme.pokiType.label, color = if (enabled) tc.onChip else LocalContentColor.current, softWrap = false) }
        }
        if (on) CheckBadge()
    }
}

/** A picked tile's check, on its top right corner, so it never takes width from the name. */
@Composable
internal fun BoxScope.CheckBadge() = PixelSurface(
    Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-6).dp), shape = PixelShapes.c2,
    color = MaterialTheme.selection.fill, contentColor = MaterialTheme.selection.content, role = null, feedback = null,
) { PixelIcon(PixelIcons.check, null, Modifier.padding(1.dp), size = 14.dp) }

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

@Composable
internal fun TypePickerSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    TypeFilterButton(emptySet(), {})
    TypeFilterButton(setOf("Water", "Fire"), {})
}

@Preview(showBackground = true) @Composable private fun TypePickerLight() = PokiHelpTheme(darkTheme = false) { Surface { TypePickerSamples() } }
