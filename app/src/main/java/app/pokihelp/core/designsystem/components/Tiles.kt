package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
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
fun LogButton(label: String, icon: IconMeaning, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    LogButton(label, onClick, modifier, enabled) { AppIcon(icon, null, size = AppIconSize.section) }

/** The same with any [icon], which gets 18dp. */
@Composable
fun LogButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: @Composable () -> Unit) = PixelSurface(
    modifier.heightIn(min = 56.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick, enabled = enabled,
) {
    Row(Modifier.align(Alignment.Center).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        icon()
        PixelText(label)
    }
}

/**
 * One choice of a two-column grid: who, or which move. 72dp (56 for a word alone), [leading] before the name, [caption] under it; ink with
 * the notch when [chosen] (null: a tap goes on at once and nothing stays chosen).
 */
@Composable
fun ChoiceTile(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, caption: String? = null, height: Dp = 72.dp, chosen: Boolean? = null, enabled: Boolean = true, leading: @Composable () -> Unit,
) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    val on = chosen == true
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = height).then(if (chosen != null) Modifier.semantics { selected = on } else Modifier), shape = PixelShapes.c4,
        color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, border = if (on) pick.fill else c.outline, contentColor = if (on) pick.content else c.onSurface,
        depth = SlabDepth.Raised, onClick = onClick, enabled = enabled,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(breakAfterHyphen(label), Modifier.realName(label), style = MaterialTheme.pokiType.label)
                caption?.let { Text(it, style = MaterialTheme.pokiType.caption, color = if (on) pick.content else c.onSurfaceVariant) }
            }
        }
    }
}

/** One Pokémon of a strip to choose from: its sprite in a 60dp tile, ink with the notch when [chosen]. Give each the same weight. */
@Composable
fun SpriteTile(name: String, type: String, spriteId: String?, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, shiny: Boolean = false) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.heightIn(min = 60.dp).semantics { contentDescription = name; selected = chosen }, shape = PixelShapes.c4, color = if (chosen) pick.fill else MaterialTheme.pokiColors.raisedFill,
        border = if (chosen) pick.fill else c.outline, depth = SlabDepth.Raised, onClick = onClick, role = Role.RadioButton,
    ) {
        if (chosen) SelectedNotch(pick.notch)
        Box(Modifier.align(Alignment.Center)) { SpriteSlot(spriteId, type, Dense.listSprite, shiny = shiny, contentDescription = null, peekable = false, tapRetries = false) }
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
 * [tags] (its stat stages), then [warnings] in the watch colours (its status). A long item takes a second line with large text. The tile
 * opens the Pokémon.
 */
@Composable
fun BattleTile(
    name: String, item: String, type: String, spriteId: String?, hp: Float, hpText: String, onClick: () -> Unit, modifier: Modifier = Modifier, tags: List<String> = emptyList(),
    warnings: List<String> = emptyList(), shiny: Boolean = false,
) = PixelSurface(
    modifier.fillMaxWidth().heightIn(min = if (isLargeText()) 142.dp else 108.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick,
) {
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(spriteId, type, Dense.listSprite, shiny = shiny, contentDescription = null, peekable = false, tapRetries = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(name, style = t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            HpMeter(hp, Modifier.weight(1f))
            Text(hpText, style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        FlowRow(Modifier.heightIn(min = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            tags.forEach { MiniTag(it, dense = true) }
            warnings.forEach { MiniTag(it, dense = true, tone = StatusTone.WARN) }
        }
    }
}

/** HP left as a plain 8dp bar: good over half, watch to a fifth, problem under it. The number beside it says it too. */
@Composable
fun HpMeter(fraction: Float, modifier: Modifier = Modifier, height: Dp = BarHeight) {
    val x = MaterialTheme.pokiColors
    val fill = when { fraction > 0.5f -> x.success; fraction > 0.2f -> x.warning; else -> MaterialTheme.colorScheme.error }
    Canvas(modifier.fillMaxWidth().height(height)) { drawValueBar(fraction, fill, x.track) }
}

/** One Pokémon of a [SpriteStrip]; [badge] is its number when the order of the choice counts. */
data class SpritePick(val spriteId: String?, val type: String, val name: String, val chosen: Boolean = false, val badge: Int? = null)

private val STRIP_SPRITE = 48.dp
private val STRIP_GAP = 8.dp

/** Six Pokémon in one line to tap: 48dp sprites 8dp apart, smaller where the line is short (each still 48dp to tap down to a line of 288dp). The chosen ones have the ink outline and, with a [SpritePick.badge], their number. */
@Composable
fun SpriteStrip(picks: List<SpritePick>, modifier: Modifier = Modifier, enabled: Boolean = true, onPick: ((Int) -> Unit)? = null) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val side = minOf(STRIP_SPRITE, (maxWidth - STRIP_GAP * 5) / 6)
    val short = side < STRIP_SPRITE
    val cell = if (short) maxWidth / 6 else side // on a short line the room between the sprites is tapped too
    val pick = MaterialTheme.selection
    Row(horizontalArrangement = Arrangement.spacedBy(if (short) 0.dp else STRIP_GAP)) {
        picks.forEachIndexed { i, p ->
            Box(
                Modifier.size(cell, STRIP_SPRITE)
                    .then(if (onPick != null) Modifier.pixelClickable(enabled = enabled, role = Role.Button) { onPick(i) } else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = p.name + (p.badge?.let { ", number $it" } ?: ""); if (onPick != null) selected = p.chosen },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(side)
                        .then(if (p.chosen) Modifier.drawBehind { val o = 3.dp.toPx(); drawRect(pick.fill, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o)) } else Modifier)
                        .then(if (p.chosen) Modifier.drawBehind { val o = 1.dp.toPx(); drawRect(pick.content, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o)) } else Modifier),
                ) {
                    SpriteSlot(p.spriteId, p.type, side, contentDescription = null, peekable = onPick == null, tapRetries = false)
                    if (p.badge != null) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(18.dp).background(pick.fill, PixelShapes.c2), contentAlignment = Alignment.Center) {
                        Text("${p.badge}", Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.caption, fontWeight = FontWeight.SemiBold, color = pick.content)
                    }
                }
            }
        }
    }
}

/** A short list of answers in a [PickerDialog], one line each; the chosen one is the ink row with its check. A tap applies at once. */
@Composable
fun ChoiceLines(options: List<String>, chosen: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) = Column(modifier.fillMaxWidth().selectableGroup().padding(bottom = 8.dp)) {
    val pick = MaterialTheme.selection
    options.forEachIndexed { i, o ->
        val on = i == chosen
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).then(if (on) Modifier.pixelSurface(PixelShapes.c4, pick.fill, pick.fill) else Modifier)
                .selectable(on, role = Role.RadioButton) { onPick(i) },
        ) {
            if (on) SelectedNotch(pick.notch)
            Row(Modifier.fillMaxWidth().heightIn(min = 47.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(o, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, color = if (on) pick.content else Color.Unspecified)
                if (on) PixelGlyph(Glyphs.check, tint = pick.content)
            }
        }
        if (!on && i + 1 != chosen && i < options.lastIndex) PixelDivider(Modifier.padding(horizontal = 16.dp))
    }
}
