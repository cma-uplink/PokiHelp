package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.typechart.MultiplierBadge
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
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

/** The word under a multiplier: today's inline rule, moved here. */
internal fun exposureWord(m: Double): String = when {
    m > 1.0 -> "Weak"
    m == 1.0 -> "Neutral"
    m > 0.0 -> "Resists"
    else -> "Immune"
}

/** A member in the weakness sheet: sprite, name and note, the multiplier badge, and a 76 dp column with the tone glyph over its word. One line each: text shrinks, then ends in an ellipsis. */
@Composable
internal fun ExposureRow(form: Species, note: String?, multiplier: Double, tone: StatusTone, spoken: String, shiny: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val glyph = when {
        multiplier > 1.0 -> PixelIcons.warn
        multiplier == 1.0 -> PixelIcons.status
        multiplier > 0.0 -> PixelIcons.shield
        else -> PixelIcons.immune
    }
    val ink = when (tone) { StatusTone.BAD -> c.error; StatusTone.GOOD -> x.success; StatusTone.WARN -> x.warning; StatusTone.NEUTRAL -> c.onSurfaceVariant }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, shiny = shiny, contentDescription = null)
        Column(Modifier.weight(1f)) {
            OneLineText(displayName(form), style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
            if (note != null) OneLineText(note, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
        }
        MultiplierBadge(multiplier)
        Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PixelIcon(glyph, null, tint = ink)
            OneLineText(exposureWord(multiplier), style = MaterialTheme.pokiType.body)
        }
    }
    PixelDivider()
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
