package app.pokihelp.feature.calc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.koWord
import app.pokihelp.core.domain.damage.verdictKind

/**
 * Pro's table row: at least 48dp, c4; selected it has the `surfaceContainerHigh` fill, on the start edge a 6dp bar in the selection ink
 * (mirrored in RTL), an `outline` border and a 1dp line after the bar. One choice of a group, so a radio button.
 */
@Composable
internal fun PickedRowFrame(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val edge = MaterialTheme.selection.fill
    val shape = PixelShapes.c4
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
                        val w = 6.dp.toPx()
                        val l = 1.dp.toPx()
                        val rtl = layoutDirection == LayoutDirection.Rtl
                        drawRect(edge, Offset(if (rtl) size.width - w else 0f, 0f), Size(w, size.height))
                        drawRect(c.outline, Offset(if (rtl) size.width - w - l else w, 0f), Size(l, size.height))
                    },
                ),
            verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}

/** The caption under Pro's "Item swaps" label: whose item it is when the defender's panel is open; nothing on the attacker's. */
internal fun itemSwapsCaption(side: CalcSide, attacker: String, move: String): String? =
    if (side == CalcSide.DEFENDER) "For $attacker's $move" else null

/** The rows Item swaps shows. */
internal const val ITEM_SWAPS_SHOWN = 3

/** The three other items that do the most, biggest first; the one it holds is not a swap. */
internal fun bestSwaps(options: List<ItemOption>, held: String?): List<ItemOption> =
    options.filter { it.id != held }.sortedByDescending { it.maxPercent }.take(ITEM_SWAPS_SHOWN)

/** The columns a range and its KO word take at the end of a row, so they line up down the list. */
@Composable
internal fun DamageCells(min: Double, max: Double, ko: KoResult?, uses: Boolean = false) {
    val large = isLargeText()
    Text(
        formatRange(min, max), Modifier.widthIn(min = if (large) 100.dp else 88.dp), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.End, maxLines = 1, softWrap = false,
    )
    KoWord(koWord(ko, uses = uses), koBadgeBand(verdictKind(ko), ko?.hits), Modifier.widthIn(min = if (large) 104.dp else 92.dp))
}

/** Item swaps (C1): the best other items with their damage; a tap puts one in at once. Nothing for a Mega (it holds its stone). */
@Composable
internal fun ItemSwaps(state: CalcUiState, onSwap: (ItemOption) -> Unit, modifier: Modifier = Modifier, spaceAbove: Dp = 12.dp) {
    val rows = remember(state.itemStrip, state.inputs.attacker.item) { bestSwaps(state.itemStrip, state.inputs.attacker.item) }
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        SectionLabel("Item swaps", Modifier.padding(top = spaceAbove))
        rows.forEachIndexed { i, o ->
            if (i > 0) PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 47.dp).pixelClickable(role = Role.Button, onClickLabel = "Hold it") { onSwap(o) }.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(o.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                DamageCells(o.minPercent, o.maxPercent, o.ko, uses = state.result.hits.size > 1)
            }
        }
    }
}
