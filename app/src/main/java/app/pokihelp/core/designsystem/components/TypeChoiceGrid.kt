package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.domain.ALL_TYPES

/**
 * The 18 types as equal chips, three to a row (two where large text meets a narrow phone), each its symbol and full name; a picked one
 * is ink with a notch, like every other choice. The type picker and the filter sheets share it. At [max] picks the others are
 * disabled; with [max] 1 every type stays open, because a tap swaps the pick.
 */
@Composable
fun TypeChoiceGrid(selected: Set<String>, onType: (String) -> Unit, modifier: Modifier = Modifier, max: Int = ALL_TYPES.size) =
    ChoiceGrid(ALL_TYPES, if (isLargeText() && LocalNarrowWindow.current) 2 else 3, modifier) { type, m ->
        val on = type in selected
        PixelFilterChip(
            type, on, { onType(type) }, m, enabled = on || max == 1 || selected.size < max, role = if (max == 1) Role.RadioButton else Role.Checkbox,
            maxLines = 1, pad = 2.dp, leading = { TypeIcon(type, nameOnLongPress = false) },
        )
    }

/** [options] in rows of [columns] equal cells, 8dp apart; each cell's 48dp target leaves the gap between the rows. */
@Composable
fun <T> ChoiceGrid(options: List<T>, columns: Int, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) = Column(modifier.fillMaxWidth()) {
    options.chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            row.forEach { cell(it, Modifier.weight(1f)) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
