package app.pokihelp.feature.calc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.koWord

/** What a screen reader hears for the pinned verdict: range, KO word, HP numbers, speed, and the warning when there is one. */
internal fun pinnedVerdictSpoken(state: CalcUiState): String {
    val r = state.result
    return "${formatRange(r.minPercent, r.maxPercent)} of HP, ${badgeText(state.ko)}, ${r.min}–${r.max} of ${r.defenderHp} HP, ${state.speedLine}." +
        state.warning?.let { " Warning: $it." }.orEmpty()
}

/** The result as one 40dp line under the tabs once its number has scrolled away, or at the bottom ([atBottom]) while it is still further down: move, percent, KO word. A tap scrolls back to the card. */
@Composable
internal fun PinnedVerdict(state: CalcUiState, onExpand: () -> Unit, modifier: Modifier = Modifier, atBottom: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val spoken = pinnedVerdictSpoken(state)
    val immune = state.immune
    Column(modifier.fillMaxWidth().background(c.surfaceContainer)) {
        if (atBottom) PixelDivider(color = c.outline)
        Row(
            Modifier.fillMaxWidth().drawnHeight(maxOf(39.dp, 26.dp * LocalDensity.current.fontScale)).heightIn(min = 48.dp)
                .pixelClickable(role = Role.Button, onClickLabel = "Show the full result", onClick = onExpand)
                .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick("Show the full result") { onExpand(); true } }
                .padding(horizontal = screenPadding()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.warning != null) StatusMark(StatusTone.WARN)
            Text(state.move.name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (immune) "0%" else formatRange(state.result.minPercent, state.result.maxPercent), style = t.cardTitle, maxLines = 1, softWrap = false)
            KoWord(koWord(state.ko, uses = state.result.hits.size > 1, immune = immune), koBadgeBand(state.verdict.kind, state.ko?.hits))
        }
        if (!atBottom) PixelDivider(color = c.outline)
    }
}
