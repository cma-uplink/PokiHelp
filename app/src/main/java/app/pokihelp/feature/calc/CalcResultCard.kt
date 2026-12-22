package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.LabelSp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.LocalNarrowWindow

import app.pokihelp.core.designsystem.Dense

import app.pokihelp.core.designsystem.WidthClass

import app.pokihelp.core.designsystem.LocalWidthClass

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.components.PixelDivider
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.calcCue
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons

/** Counts up from 0 on first show, then glides between results (200 ms, the Motion glide). Static in previews. */
@Composable
internal fun countUp(target: Double): Double {
    val reduced = rememberReducedMotion()
    if (LocalInspectionMode.current || reduced) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target.toFloat(), tween(Motion.glideMs, easing = Motion.emphasizedDecelerate)) }
    // Once settled, show the exact Double so the text matches the screen-reader label.
    return if (anim.value == target.toFloat()) target else anim.value.toDouble()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    var showRolls by rememberSaveable { mutableStateOf(false) }
    // Taps only: an automatic bubble would move the inputs below while the user steps them.
    val mascot = rememberMascotState(MascotScreen.CALC, autoLines = false)
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    // Hero card: tonal fill, no gold; the leading band is the KO scale colour for the verdict (same mapping as the badge).
    val band = MaterialTheme.scales.ko.getValue(koBandOf(state.verdict.kind, state.ko?.hits)).band
    Column(modifier) {
        PixelCard(Modifier, kind = CardKind.Hero, band = band) {
            val compact = LocalWidthClass.current == WidthClass.Compact
            // The toggle row's own 48dp touch height supplies the bottom space.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // The mascot sits beside the headline, never beside the numbers, so the percentage keeps the card's full width.
                MascotRow(calcCue(koBandOf(state.verdict.kind, state.ko?.hits), state.ko?.chance, state.attackerMovesLast), mascot) {
                    Text(
                        headline(displayName(state.attacker.species), state.move.name, displayName(state.defender.species)),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.pokiType.body, // a sentence with Pokémon names: Inter, not the pixel font
                    )
                }
                BigPercent(formatRange(min, max), formatRange(r.minPercent, r.maxPercent), headlinePercentSp())
                HpRollBar(r, state.sitrus)
                // Verdict badge and HP numbers share one wrapping row; the HP numbers double as the rolls toggle (a plain row, not a clipped pill).
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    KoVerdictBadge(badgeText(state.ko), state.verdict.kind, announceKo = true, hits = state.ko?.hits)
                    Row(
                        Modifier.heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClickLabel = if (showRolls) "Hide the rolls" else "Show the rolls") { showRolls = !showRolls }
                            .semantics { stateDescription = if (showRolls) "Expanded" else "Collapsed" },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text("${r.min}–${r.max} of ${r.defenderHp} HP", style = MaterialTheme.pokiType.numberDense, color = c.onSurface)
                        PixelIcon(if (showRolls) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
                    }
                }
                AnimatedVisibility(showRolls, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
                    Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        RollsList(rollGroups(r))
                        Text(SPEED_FOOTNOTE, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                    }
                }
                Text(state.sentence, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
                state.accuracyLine?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
                state.applied?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
                state.setterNote?.let { Text(it, style = MaterialTheme.pokiType.body) }
                // An ability Champions lacks: icon and words, so the player knows the number can't happen in game.
                state.warning?.let { w ->
                    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        PixelIcon(PixelIcons.warn, null)
                        Text(w, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
                    }
                }
                PixelDivider()
                HeroSpeedRow(state)
            }
        }
        // The credit sits under the card, not in it (Q17): live, Smogon or Sample, nothing without usage.
    HeroSource(state, Modifier.padding(top = Spacing.xs))
    }
}

/** The headline percentage's size for this window: 32sp, 28 on Compact, 22 on a narrow window. Pro mode uses it too (never smaller). */
@Composable
internal fun headlinePercentSp(): Int =
    if (LocalNarrowWindow.current) PERCENT_NARROW else if (LocalWidthClass.current == WidthClass.Compact) PERCENT_COMPACT else PERCENT_BIG

/** The headline percentage: [bigSp] (32, or 28 on Compact), or 18sp when the final text would not fit on one line. */
@Composable
internal fun BigPercent(text: String, finalText: String, bigSp: Int) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.pokiType.numberHero
    val big = remember(bigSp) { base.copy(fontSize = bigSp.sp, lineHeight = (bigSp * 1.2f).sp) }
    val small = remember { base.copy(fontSize = PERCENT_SMALL.sp, lineHeight = 24.sp) }
    val (bigPx, smallPx) = remember(finalText, big, small, measurer) {
        measurer.measure(finalText, big, softWrap = false, maxLines = 1).size.width to measurer.measure(finalText, small, softWrap = false, maxLines = 1).size.width
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = pickPercentSize(bigPx, constraints.maxWidth, bigSp)
        Text(
            text, Modifier.semantics { contentDescription = "$finalText of HP" },
            style = if (size == bigSp) big else small,
            // Last resort at 18sp: wrap at the range separator rather than clip.
            softWrap = size != bigSp && smallPx > constraints.maxWidth,
        )
    }
}

/** Safe segment (green), hatched roll range (yellow), the rest of the track; a tick at 50% when Sitrus is held. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HpRollBar(r: MoveDamage, sitrus: Boolean, labels: Boolean = true, height: Dp = 12.dp) {
    val seg = hpSegments(r)
    val safe = HpBarColors.HpLeft
    val hatch = HpBarColors.RollA
    val stripe = Color.Black.copy(alpha = 0.25f)
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val tick = MaterialTheme.colorScheme.onSurface
    val left = hpLeftText(r)
    val desc = "HP left after the hit: $left"
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Canvas(Modifier.fillMaxWidth().height(height).clip(RectangleShape).semantics { contentDescription = desc }) {
            // 1 HP of a big pool is under a pixel: keep a 2dp sliver so Sturdy or a Sash still shows HP left.
            val x0 = if (seg.safe > 0) maxOf(size.width * seg.safe.toFloat(), 2.dp.toPx()) else 0f
            val x1 = maxOf(size.width * seg.rollEnd.toFloat(), x0)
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
        if (labels) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Caption labels so both usually share one line; the second still drops below rather than breaking a word.
            val label = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal)
            Text(if (left == "1 HP") "1 HP left after hit" else "HP left after hit", Modifier.padding(end = 8.dp), style = label) // keeps an 8dp gap; when the pair does not fit, the second label wraps
            if (sitrus) Text("Sitrus at 50%", style = label)
        }
    }
}

@Composable
internal fun RollsList(groups: List<RollGroup>) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.numberDense
    val density = LocalDensity.current
    // One cell width for every roll ("888" in the number font), so the columns line up.
    val cellDp = remember(style, density) { with(density) { measurer.measure("888", style, softWrap = false, maxLines = 1).size.width.toDp() } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = rollColumns(maxWidth.value, cellDp.value)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            groups.forEach { g ->
                g.label?.let { Text(it, style = MaterialTheme.typography.labelLarge.forLabel(it)) }
                // Whole rows of cells, each roll right-aligned in its cell: a break can only fall between rows.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    g.rolls.chunked(cols).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { Text(it.toString(), Modifier.width(cellDp), style = style, textAlign = TextAlign.End, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ItemStrip(options: List<ItemOption>, selected: String?, onSelect: (String?) -> Unit) {
    if (options.isEmpty()) return // a Mega holds its stone
    val c = MaterialTheme.colorScheme
    Column {
        SectionHeader("Item swaps", Modifier.padding(horizontal = screenPadding()))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = screenPadding()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            options.forEach { o ->
                val on = o.id == selected
                OutlinedCard(
                    onClick = { onSelect(o.id) },
                    modifier = Modifier.widthIn(min = 104.dp).semantics { this.selected = on },
                    shape = PixelShapes.c6,
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) c.primary else c.outline),
                ) {
                    Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(o.name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            formatRange(o.minPercent, o.maxPercent), maxLines = 1, softWrap = false,
                            style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium,
                        )
                        Text(o.verdict, style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
