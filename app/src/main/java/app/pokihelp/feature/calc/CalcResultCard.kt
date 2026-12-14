package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.ui.graphics.RectangleShape
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons

/** Counts up from 0 on first show, then glides between results (handoff: 600ms). Static in previews. */
@Composable
private fun countUp(target: Double): Double {
    val reduced = rememberReducedMotion()
    if (LocalInspectionMode.current || reduced) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target.toFloat(), tween(Motion.countUpMs, easing = Motion.emphasizedDecelerate)) }
    // Once settled, show the exact Double so the text matches the screen-reader label.
    return if (anim.value == target.toFloat()) target else anim.value.toDouble()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    var showRolls by rememberSaveable { mutableStateOf(false) }
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    Card(
        modifier.fillMaxWidth(),
        shape = PixelShapes.c8,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
    ) {
        Column(Modifier.padding(start = narrowPad(Spacing.lg, Spacing.md), top = narrowPad(Spacing.lg, Spacing.md), end = narrowPad(Spacing.lg, Spacing.md), bottom = 0.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { // the button's own 48dp touch height supplies the rest
            // The badge drops below the title when the row is too narrow, so words never break mid-word.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    headline(state.attacker.species.name, state.move.name, state.defender.species.name),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                )
                KoVerdictBadge(badgeText(state.ko), state.verdict.kind)
            }
            BigPercent(formatRange(min, max), formatRange(r.minPercent, r.maxPercent))
            Text(
                "${r.min}–${r.max} of ${r.defenderHp} HP · 16 rolls",
                style = NumberStyle.copy(fontSize = 14.sp), color = c.onPrimaryContainer.copy(alpha = 0.8f),
            )
            HpRollBar(r, state.sitrus)
            Text(state.sentence, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            // Plain row, not a clipped pill button: the label wraps in full and the chevron keeps its own width.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { showRolls = !showRolls }
                    .semantics { stateDescription = if (showRolls) "Expanded" else "Collapsed" }
                    .padding(vertical = 8.dp), // keeps a wrapped label off the card's bottom edge
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("All 16 rolls", Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                PixelIcon(if (showRolls) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
            }
            AnimatedVisibility(showRolls, enter = pokiExpandEnter(), exit = pokiExpandExit()) { RollsGrid(r.rolls) }
        }
    }
}

/** The headline percentage: 44sp, or 22sp when the final text would not fit on one line. */
@Composable
private fun BigPercent(text: String, finalText: String) {
    val measurer = rememberTextMeasurer()
    val base = NumberStyle.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val big = base.copy(fontSize = PERCENT_BIG.sp, lineHeight = 52.sp)
        val fits = measurer.measure(finalText, big, softWrap = false, maxLines = 1).size.width
        val size = pickPercentSize(fits, constraints.maxWidth)
        val fits22 = measurer.measure(finalText, base.copy(fontSize = PERCENT_SMALL.sp), softWrap = false, maxLines = 1).size.width
        Text(
            text, Modifier.semantics { contentDescription = "$finalText of HP" },
            style = if (size == PERCENT_BIG) big else base.copy(fontSize = size.sp, lineHeight = 28.sp),
            // Last resort at 22sp: wrap at the range separator rather than clip.
            softWrap = size != PERCENT_BIG && fits22 > constraints.maxWidth,
        )
    }
}

/** Safe segment (green), hatched roll range (yellow), the rest of the track; a tick at 50% when Sitrus is held. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HpRollBar(r: DamageResult, sitrus: Boolean) {
    val seg = hpSegments(r.min, r.max, r.defenderHp)
    val types = LocalPokiTypeColors.current
    val safe = types["grass"].accent
    val hatch = types["electric"].chip
    val stripe = Color.Black.copy(alpha = 0.25f)
    val track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
    val tick = MaterialTheme.colorScheme.onPrimaryContainer
    val desc = "HP left after the hit: ${formatPercent(seg.safe * 100)} to ${formatPercent(seg.rollEnd * 100)}"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(12.dp).clip(RectangleShape).semantics { contentDescription = desc }) {
            val x0 = size.width * seg.safe.toFloat()
            val x1 = size.width * seg.rollEnd.toFloat()
            drawRect(track)
            drawRect(safe, size = Size(x0, size.height))
            clipRect(left = x0, right = x1) {
                drawRect(hatch, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
                var x = x0 - size.height
                while (x < x1) {
                    drawLine(stripe, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx())
                    x += 6.dp.toPx()
                }
            }
            if (sitrus) drawLine(tick, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = 2.dp.toPx())
        }
        // The second label drops below when there is no room, so words never break mid-word.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("HP left after hit", style = MaterialTheme.typography.labelMedium)
            if (sitrus) Text("Sitrus at 50%", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RollsGrid(rolls: List<Int>) {
    // Each roll is its own item, so a line break can only fall between whole numbers.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rolls.forEach { Text(it.toString(), style = NumberStyle.copy(fontSize = 14.sp), softWrap = false) }
    }
}

@Composable
internal fun ItemStrip(options: List<ItemOption>, selected: String?, onSelect: (String?) -> Unit) {
    if (options.isEmpty()) return // a Mega holds its stone
    val c = MaterialTheme.colorScheme
    Column {
        SectionHeader("Same hit, different item", Modifier.padding(horizontal = screenPadding()), icon = VoxelIcons.bag)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = screenPadding()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            options.forEach { o ->
                val on = o.id == selected
                OutlinedCard(
                    onClick = { onSelect(o.id) },
                    modifier = Modifier.widthIn(min = 120.dp).semantics { this.selected = on },
                    shape = PixelShapes.c6,
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) c.primary else c.outline),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(o.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            formatRange(o.minPercent, o.maxPercent), maxLines = 1, softWrap = false,
                            style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Text(o.verdict, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
