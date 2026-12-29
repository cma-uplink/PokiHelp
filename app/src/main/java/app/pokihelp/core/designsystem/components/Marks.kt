package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/** Which card of a strip shows: 8dp squares, filled for the one in view, in one 48dp target that goes to the next. */
@Composable
fun PageDots(count: Int, current: Int, onNext: () -> Unit, modifier: Modifier = Modifier, spoken: String = "Next team") {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onNext)
            .semantics { contentDescription = spoken; stateDescription = "${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Canvas(Modifier.size(8.dp)) {
                val b = kotlin.math.round(1.dp.toPx()).coerceAtLeast(1f)
                if (i == current) drawRect(ink) else {
                    drawRect(ink, size = Size(size.width, b)); drawRect(ink, Offset(0f, size.height - b), Size(size.width, b))
                    drawRect(ink, size = Size(b, size.height)); drawRect(ink, Offset(size.width - b, 0f), Size(b, size.height))
                }
            }
        }
    }
}

/** A small quiet tag: "Not owned", "Ally", "+1 Spe". 18dp, 16 in [dense] rows, 22 with large text. [tone] gives it a state's fill, "Poison". */
@Composable
fun MiniTag(text: String, modifier: Modifier = Modifier, dense: Boolean = false, tone: StatusTone = StatusTone.NEUTRAL) {
    val k = toneColors(tone).let { if (tone == StatusTone.NEUTRAL) it.copy(fill = MaterialTheme.colorScheme.run { if (dense) surfaceContainer else surfaceContainerHigh }) else it }
    Box(
        modifier.heightIn(min = if (isLargeText()) 22.dp else if (dense) 16.dp else 18.dp).background(k.fill, PixelShapes.c2).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.pokiType.caption, color = k.ink, maxLines = 1, softWrap = false) }
}

/** The mark of one choice of several, 20dp with an 8dp ink square when [chosen]. Decorative: the row is the radio button. */
@Composable
fun RadioMark(chosen: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.size(20.dp).pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.cardFill, c.outline), contentAlignment = Alignment.Center) {
        if (chosen) Box(Modifier.size(8.dp).background(c.onSurface))
    }
}

/**
 * Where a run of steps stands: 4dp bars, ink for the step at hand, value for the ones done, the track for the rest. [labels] stand under them.
 * [current] may be [count]: every step is done. With [onStep] a tap opens a step up to [reached], each a 48dp target.
 */
@Composable
fun StepBar(count: Int, current: Int, modifier: Modifier = Modifier, labels: List<String> = emptyList(), reached: Int = current, onStep: ((Int) -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    Row(
        modifier.fillMaxWidth().then(
            if (onStep != null) Modifier
            else Modifier.clearAndSetSemantics { contentDescription = "Step ${current + 1} of $count" + (labels.getOrNull(current)?.let { ": $it" } ?: "") },
        ),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(count) { i ->
            val tap = if (onStep == null) Modifier else Modifier.heightIn(min = 48.dp)
                .then(if (i <= reached && i != current) Modifier.pixelClickable(role = Role.Tab) { onStep(i) } else Modifier)
                .semantics(mergeDescendants = true) {
                    selected = i == current
                    contentDescription = "Step ${i + 1} of $count" + (labels.getOrNull(i)?.let { ": ${it.substringAfter(' ')}" } ?: "")
                    stateDescription = if (i == current) "Open" else if (i < current) "Done" else "Not done"
                }
            Column(Modifier.weight(1f).then(tap), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(if (i == current) c.onSurface else if (i < current) x.value else x.track))
                labels.getOrNull(i)?.let {
                    Text(
                        it, style = MaterialTheme.pokiType.caption, fontWeight = if (i == current) FontWeight.SemiBold else null,
                        color = if (i == current) c.onSurface else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** How a duel against the meta ends: 62x40, a 4dp line in the tone's colour, its mark and the word. */
@Composable
fun VerdictBlock(word: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val ink = statusInk(tone)
    Row(
        modifier.widthIn(min = 62.dp).heightIn(min = 40.dp).drawBehind { drawRect(ink, size = Size(4.dp.toPx(), size.height)) }.padding(start = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        (if (tone == StatusTone.WARN || tone == StatusTone.NEUTRAL) Glyphs.minus else verdictGlyph(tone)).let { PixelGlyph(it, minOf(it.height, 10).dp, tint = ink) }
        PixelText(word)
    }
}

/** The mark of a win, an even duel or a loss in the matchup grid: neutral and watch are the "=" of an even one. */
internal fun verdictGlyph(tone: StatusTone): Glyph = when (tone) { StatusTone.GOOD -> Glyphs.check; StatusTone.BAD -> Glyphs.problem; else -> Glyphs.equal }

/**
 * One square of the matchup grid, 44dp on a phone and 56 on a tablet: the tone's fill with its mark, two marks when it is a [strong]
 * win or loss. The chosen one has the ink edge. With the 4dp gaps around it the target is
 * 48dp: a clickable reaches that far past its own edge.
 */
@Composable
fun MatchupSquare(tone: StatusTone, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier, strong: Boolean = false, chosen: Boolean = false, side: Dp = 44.dp, width: Dp = side) {
    val k = toneColors(tone)
    Box(
        modifier.size(width, side).pixelSurface(PixelShapes.c2, k.fill, if (chosen) MaterialTheme.selection.fill else k.edge)
            .pixelClickable(role = Role.Button, onClickLabel = if (chosen) "Hide details" else "Show details", onClick = onClick)
            .semantics { contentDescription = spoken; selected = chosen },
        contentAlignment = Alignment.Center,
    ) {
        if (chosen) Box(Modifier.matchParentSize().padding(2.dp).pixelSurface(PixelShapes.c2, Color.Transparent, MaterialTheme.selection.fill))
        val glyph = verdictGlyph(tone)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(if (strong) 2 else 1) { PixelGlyph(glyph, if (strong) minOf(glyph.height, 10).dp else glyph.height.dp, tint = k.ink) } }
    }
}

/** Brought or led: a 48dp toggle that stands under a 48dp sprite (wider at the end of a row), ink when on. */
@Composable
fun BringMark(label: String, on: Boolean, onChange: (Boolean) -> Unit, spoken: String, modifier: Modifier = Modifier, width: Dp = 48.dp) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.size(width, 48.dp).semantics { contentDescription = spoken }, shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
        border = if (on) pick.fill else c.outline, contentColor = if (on) pick.content else c.onSurface, depth = SlabDepth.Raised,
        onClick = { onChange(!on) }, role = Role.Checkbox, toggleState = androidx.compose.ui.state.ToggleableState(on),
    ) {
        if (on) SelectedNotch(pick.notch)
        Text(label, Modifier.align(Alignment.Center).clearAndSetSemantics {}, style = MaterialTheme.pokiType.label, maxLines = 1, softWrap = false)
    }
}

/** Who moves first, in a 48dp band: a caption, then each number and sprite with an arrow between. */
@Composable
fun TurnOrderLine(label: String, order: List<Pair<String?, String>>, spoken: String, modifier: Modifier = Modifier, inset: Dp = 16.dp) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceContainer).clearAndSetSemantics { contentDescription = spoken }.padding(horizontal = inset),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    Text(label, Modifier.weight(1f, fill = false).width(64.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    order.forEachIndexed { i, (sprite, type) ->
        if (i > 0) PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", style = t.caption, fontWeight = FontWeight.SemiBold)
            SpriteSlot(sprite, type, 32.dp, contentDescription = null)
        }
    }
}
