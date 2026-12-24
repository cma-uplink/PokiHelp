package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel

/**
 * One of the Damage tab's sections under the side panel (Item swaps, Spread hit, Field), the slot editor's look: a [PixelDivider],
 * then [label] (a [SectionLabel], or the caller's own row built on one), then [content], straight on the page with no card.
 */
@Composable
internal fun CalcSection(label: @Composable () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap)) {
        PixelDivider()
        label()
        content()
    }

/** [CalcSection] headed by a plain [SectionLabel] reading [title]. */
@Composable
internal fun CalcSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    CalcSection({ SectionLabel(title) }, modifier, content)

/**
 * The width left for a section label's trailing (the Field summary and its chevron) on a [rowDp] row once the label's own
 * [labelDp] and the [gapDp] between them are taken; never below 0. The label keeps its whole word; the trailing shrinks, then ends in "…".
 */
internal fun trailingRoomDp(rowDp: Float, labelDp: Float, gapDp: Float = 8f): Float = (rowDp - labelDp - gapDp).coerceAtLeast(0f)
