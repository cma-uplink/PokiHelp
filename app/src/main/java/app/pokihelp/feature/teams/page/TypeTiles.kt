package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName

/** One type opened (T4a, T5a): the type in the title, its chip ([chip]), then who and what. */
@Composable
internal fun TypeSheet(type: String, onDismiss: () -> Unit, chip: Boolean = true, content: @Composable ColumnScope.() -> Unit) = PixelBottomSheet(onDismiss, title = type) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
        if (chip) TypeChip(type, Modifier.padding(bottom = Spacing.xs))
        content()
    }
}

/** A member in an opened tile: sprite, name with a [note] under it, and one value at the right. */
@Composable
internal fun MemberRow(form: Species, note: String?, value: String, icon: ImageVector, tone: StatusTone, spoken: String, shiny: Boolean = false) = Row(
    Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).clearAndSetSemantics { contentDescription = spoken },
    horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    SpriteSlot(form.spriteId, form.types.first(), Dense.listSprite, shiny = shiny, contentDescription = null)
    Column(Modifier.weight(1f)) {
        Text(breakAfterHyphen(displayName(form)), style = MaterialTheme.pokiType.cardTitle)
        if (note != null) Text(note, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    StatusBadge(value, icon, tone, Modifier.widthIn(min = 48.dp))
}

/** The word under a multiplier: today's inline rule, moved here. */
internal fun exposureWord(m: Double): String = when {
    m > 1.0 -> "Weak"
    m == 1.0 -> "Neutral"
    m > 0.0 -> "Resists"
    else -> "Immune"
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
