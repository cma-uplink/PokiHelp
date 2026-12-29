package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.koWord
import app.pokihelp.core.domain.damage.verdictKind

internal const val NO_DAMAGE_WAYS = "No single change does more"

/** Other ways (C1g), open: one change per row with what it makes of the hit, worked out off the main thread while the section is open. */
@Composable
internal fun DamageWaysSection(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column(modifier.fillMaxWidth()) {
        ExpandRow("Other ways", open, { open = !open }, "other ways")
        if (!open) return@Column
        // The rows of the calc before stay until the new ones are there, so the page does not jump.
        val rows by produceState<List<DamageWay>?>(null, state.inputs) { value = actions.damageWays(state.inputs) }
        val shown = rows
        if (shown == null) Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
        else if (shown.isEmpty()) Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(NO_DAMAGE_WAYS, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else shown.forEachIndexed { i, w ->
            if (i > 0) PixelDivider()
            UseRow(w.label, "Use: ${w.label}", { actions.onChange(w) }) {
                Text(formatRange(w.minPercent, w.maxPercent), style = MaterialTheme.pokiType.numberDense, maxLines = 1, softWrap = false)
                KoWord(koWord(w.ko), koBadgeBand(verdictKind(w.ko), w.ko?.hits))
            }
        }
    }
}

/** A 56dp row with a title, a line of numbers under it and a plain Use. */
@Composable
internal fun UseRow(title: String, spokenUse: String, onUse: (() -> Unit)?, modifier: Modifier = Modifier, line: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 55.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = line)
    }
    if (onUse != null) PixelButton("Use", onUse, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = spokenUse)
}
