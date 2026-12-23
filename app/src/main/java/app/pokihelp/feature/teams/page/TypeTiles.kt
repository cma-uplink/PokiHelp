package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.components.LABEL_LETTER_EM
import app.pokihelp.core.designsystem.components.LONGEST_TYPE
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone

/**
 * How many Defense cells share a row: the most (4, 3 or 2) whose width still holds a whole cell ([need]), else one. All in the same unit.
 * [need] is measured: padding, the type symbol, the gaps, the widest type name and the three counts.
 */
internal fun defenseColumns(width: Float, need: Float, gap: Float): Int = listOf(4, 3, 2).firstOrNull { (width - gap * (it - 1)) / it >= need } ?: 1

/** One type opened: its symbol and [title], what it means in a sentence, then the six. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TypeSheet(type: String, title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = PixelBottomSheet(onDismiss) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            TypeIcon(type, size = Sprites.inline)
            Text(title, style = MaterialTheme.pokiType.title)
        }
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

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
