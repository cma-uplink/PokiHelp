package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.CardHeader
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * The design's `.pick` row: at least 48dp, c4. Selected: `surfaceContainerHigh` fill, `outline` border, and on the start edge a
 * 6dp gold bar then a 1dp `outline` line (mirrored in RTL). Unselected: no frame. One choice of a group, so a radio button.
 */
@Composable
internal fun PickedRowFrame(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = PixelShapes.c4
    val bar = 6.dp
    val line = 1.dp
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .then(if (selected) Modifier.background(c.surfaceContainerHigh) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
    ) {
        if (selected) Box(Modifier.matchParentSize().pixelBorder(color = c.outline, shape = shape))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(
                    if (!selected) Modifier else Modifier.drawBehind {
                        val w = bar.toPx()
                        val l = line.toPx()
                        val rtl = layoutDirection == LayoutDirection.Rtl
                        drawRect(c.primaryContainer, Offset(if (rtl) size.width - w else 0f, 0f), Size(w, size.height))
                        drawRect(c.outline, Offset(if (rtl) size.width - w - l else w, 0f), Size(l, size.height))
                    },
                ),
            verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}

/** The caption under "Item swaps": says whose item it is when the defender's panel is open; nothing on the attacker's. */
internal fun itemSwapsCaption(side: CalcSide, attacker: String, move: String): String? =
    if (side == CalcSide.DEFENDER) "For $attacker's $move" else null

/** The attacker's item swaps as a table: name, damage range, verdict. Nothing for a Mega (it holds its stone). */
@Composable
internal fun ItemSwapTable(options: List<ItemOption>, selected: String?, caption: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    if (options.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    PixelSurface(modifier.fillMaxWidth(), shape = PixelShapes.c8, color = MaterialTheme.pokiColors.cardFill, border = c.outlineVariant, role = null) {
        Column(Modifier.padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 4.dp)) {
            CardHeader("Item swaps", Modifier.padding(horizontal = 16.dp))
            caption?.let {
                Text(it, Modifier.padding(horizontal = 16.dp, vertical = 2.dp), style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = c.onSurfaceVariant)
            }
            options.forEach { o ->
                val on = o.id == selected
                PickedRowFrame(on, { onSelect(o.id) }) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(o.name, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = if (on) FontWeight.SemiBold else null)
                        Text(
                            formatRange(o.minPercent, o.maxPercent), style = MaterialTheme.pokiType.numberDense.copy(letterSpacing = (-0.02).em), softWrap = false,
                        )
                        // A least width that grows with the text size, so the verdicts line up and wrap only when text is large.
                        Text(
                            o.verdict, Modifier.widthIn(min = (100 * fontScale).dp),
                            style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = c.onSurfaceVariant, textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}
