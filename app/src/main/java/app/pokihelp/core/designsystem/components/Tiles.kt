package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/** A tool on Home: 56dp, its 18dp icon over one line of label, or [beside] it where the label needs the width. [spoken] is the whole name. */
@Composable
fun ToolTileSmall(
    icon: IconMeaning, label: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier, labelStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.pokiType.label,
    beside: Boolean = false,
) = PixelSurface(
    modifier.heightIn(min = 56.dp).semantics { contentDescription = spoken }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.tileFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick,
) {
    val content: @Composable () -> Unit = {
        AppIcon(icon, null, size = AppIconSize.section)
        Text(label, Modifier.clearAndSetSemantics {}, style = labelStyle, maxLines = 1, softWrap = false)
    }
    val m = Modifier.align(Alignment.Center).padding(horizontal = 4.dp)
    if (beside) Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    else Column(m, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

/** A tool in the full list: 56dp, two in a row; its icon in a 20dp column, then the name over one caption. */
@Composable
fun ToolTileWide(icon: IconMeaning, label: String, caption: String, onClick: () -> Unit, modifier: Modifier = Modifier) = PixelSurface(
    modifier.fillMaxWidth().heightIn(min = 56.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick,
) {
    Row(Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { AppIcon(icon, null, size = AppIconSize.section) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.pokiType.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One tapped row in its own raised box: 48dp, an icon or not, the words, the arrow at the end. */
@Composable
fun BoxedRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) = PixelSurface(
    modifier.fillMaxWidth().heightIn(min = 48.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick,
) {
    Row(Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.invoke()
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
        PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The attacker or defender at the top of the calculator: 56dp, its sprite, the role over the name, the arrow; ink while it is the side shown. */
@Composable
fun SideTile(role: String, name: String, type: String, spriteId: String?, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { selected = chosen; contentDescription = "$role, $name" }, shape = PixelShapes.c4,
        color = if (chosen) pick.fill else MaterialTheme.pokiColors.raisedFill, border = if (chosen) pick.fill else c.outline, contentColor = if (chosen) pick.content else c.onSurface,
        depth = SlabDepth.Raised, onClick = onClick,
    ) {
        if (chosen) SelectedNotch(pick.notch)
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 6.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(spriteId, type, 32.dp, contentDescription = null, peekable = false, tapRetries = false)
            Column(Modifier.weight(1f)) {
                Text(role, style = MaterialTheme.pokiType.caption, color = if (chosen) pick.content.copy(alpha = 0.85f) else c.onSurfaceVariant, maxLines = 1)
                Text(name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PixelGlyph(Glyphs.chevronDown)
        }
    }
}

/** What to log in the tracker: 56dp, three in a row, an 18dp icon beside the word. */
@Composable
fun LogButton(label: String, icon: IconMeaning, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = PixelSurface(
    modifier.heightIn(min = 56.dp).widthIn(min = 104.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick, enabled = enabled,
) {
    Row(Modifier.align(Alignment.Center).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(icon, null, size = AppIconSize.section)
        PixelText(label)
    }
}

/** A type to pick, six in a row: 48dp, its symbol over its name; ink with the notch when chosen. */
@Composable
fun TypePickTile(type: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, single: Boolean = false) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    val name = typeTipLabel(type)
    PixelSurface(
        modifier.heightIn(min = 48.dp).semantics { contentDescription = name; selected = chosen }, shape = PixelShapes.c4,
        color = if (chosen) pick.fill else MaterialTheme.pokiColors.raisedFill, border = if (chosen) pick.fill else c.outline, contentColor = if (chosen) pick.content else c.onSurface,
        depth = SlabDepth.Raised, onClick = onClick, enabled = enabled, role = if (single) Role.RadioButton else Role.Checkbox,
    ) {
        if (chosen) SelectedNotch(pick.notch)
        Column(Modifier.align(Alignment.Center).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TypeIcon(type, nameOnLongPress = false)
            // The name shrinks before it is cut: "Fighting" is wide for a sixth of a narrow phone.
            Text(
                name, style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.SemiBold, lineHeight = MaterialTheme.pokiType.caption.fontSize * (12f / 11f)), maxLines = 1, softWrap = false,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = TYPE_NAME_MIN, maxFontSize = MaterialTheme.pokiType.caption.fontSize, stepSize = STEP),
            )
        }
    }
}

private val TYPE_NAME_MIN = androidx.compose.ui.unit.TextUnit(8f, androidx.compose.ui.unit.TextUnitType.Sp)
private val STEP = androidx.compose.ui.unit.TextUnit(0.5f, androidx.compose.ui.unit.TextUnitType.Sp)

/**
 * One Pokémon on the field in the tracker: 108dp (142 with large text), its sprite, name and item, the HP bar with its number, and
 * [tags] (its stat stages). The tile opens the Pokémon.
 */
@Composable
fun BattleTile(
    name: String, item: String, type: String, spriteId: String?, hp: Float, hpText: String, onClick: () -> Unit, modifier: Modifier = Modifier, tags: List<String> = emptyList(),
) = PixelSurface(
    modifier.fillMaxWidth().heightIn(min = if (isLargeText()) 142.dp else 108.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick,
) {
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(spriteId, type, Dense.listSprite, contentDescription = null, peekable = false, tapRetries = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(name, style = t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            HpMeter(hp, Modifier.weight(1f))
            Text(hpText, style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        Row(Modifier.heightIn(min = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { tags.forEach { MiniTag(it, dense = true) } }
    }
}

/** HP left as a plain 8dp bar: good over half, watch to a fifth, problem under it. The number beside it says it too. */
@Composable
fun HpMeter(fraction: Float, modifier: Modifier = Modifier, height: Dp = BarHeight) {
    val x = MaterialTheme.pokiColors
    val fill = when { fraction > 0.5f -> x.success; fraction > 0.2f -> x.warning; else -> MaterialTheme.colorScheme.error }
    Canvas(modifier.fillMaxWidth().height(height)) { drawValueBar(fraction, fill, x.track) }
}
