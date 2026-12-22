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

private val BAND_PAD = 6.dp
private val BAND_GAP = 4.dp
private val SMALL_SYMBOL = 16.dp
private val BIG_SYMBOL = 24.dp

/** How many tiles share a row: the most whose width still holds the longest type name with its symbol ([need]). All in the same unit. */
internal fun tileColumns(width: Float, need: Float, gap: Float): Int = listOf(6, 3, 2).firstOrNull { (width - gap * (it - 1)) / it >= need } ?: 1

/** Type tiles in even columns. [content] goes under each tile's type band; [words] is the whole tile for TalkBack. */
@Composable
internal fun <T> TileGrid(tiles: List<T>, type: (T) -> String, words: (T) -> String, onOpen: (T) -> Unit, content: @Composable (T) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val name = with(LocalDensity.current) { (MaterialTheme.pokiType.tag.fontSize * (LABEL_LETTER_EM * LONGEST_TYPE)).toDp() }
    val room = BAND_PAD * 2 + BAND_GAP + name + 2.dp // 2dp: the border
    val small = typeIconSide(SMALL_SYMBOL)
    val columns = tileColumns(maxWidth.value, (room + small).value, Rhythm.item.value)
    val width = (maxWidth - Rhythm.item * (columns - 1)) / columns
    val symbol = if (room + typeIconSide(BIG_SYMBOL) <= width) BIG_SYMBOL else SMALL_SYMBOL
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                row.forEach { t -> TypeTile(type(t), words(t), symbol, { onOpen(t) }, Modifier.weight(1f)) { content(t) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A white tile on a slab of the type's colour: the type's band with its symbol and name, then [content]. */
@Composable
private fun TypeTile(type: String, words: String, symbol: Dp, onOpen: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val t = LocalPokiTypeColors.current[type]
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.clearAndSetSemantics { contentDescription = words; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface, shadow = 2.dp,
        ramp = SlabRamp(MaterialTheme.pokiColors.bevelHi, t.accent, c.outline), onClick = onOpen,
    ) {
        Column(Modifier.fillMaxWidth().padding(1.dp).clip(PixelShapes.c4)) {
            Row(
                Modifier.fillMaxWidth().background(t.tint).heightIn(min = 32.dp).padding(horizontal = BAND_PAD),
                horizontalArrangement = Arrangement.spacedBy(BAND_GAP), verticalAlignment = Alignment.CenterVertically,
            ) {
                TypeIcon(type, size = symbol)
                PixelText(type.uppercase(), style = MaterialTheme.pokiType.tag, color = t.onTint)
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) { content() }
        }
    }
}

/** A group of tiles under its heading; the icon and the words carry the state, so colour never has to. */
@Composable
internal fun TileSection(title: String, icon: ImageVector, spoken: String = title, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(top = Rhythm.section - Rhythm.block), verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = spoken; heading() },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelIcon(icon, null)
            Text(title, style = MaterialTheme.pokiType.cardTitle)
        }
        content()
    }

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
