package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.HpBar
import app.pokihelp.core.designsystem.components.HpBarHeight
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.countUp
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.displayName





@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    var showRolls by rememberSaveable { mutableStateOf(false) }
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    // Hero card: tonal fill, no gold; the leading band is the KO scale colour for the verdict (same mapping as the badge).
    val band = MaterialTheme.scales.ko.getValue(koBandOf(state.verdict.kind, state.ko?.hits)).band
    // No credit here: the Damage tab says it once, in its footer (HeroSource at the end of the tab).
    PixelCard(modifier, kind = CardKind.Hero, band = band) {
        val compact = LocalWidthClass.current == WidthClass.Compact
        // The toggle row's own 48dp touch height supplies the bottom space.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // B16: the title in sentence case and ink, and no mascot in the result card (A8: the numbers speak for themselves).
            Text(
                headline(displayName(state.attacker.species), state.move.name, displayName(state.defender.species)),
                Modifier.fillMaxWidth().semantics { heading() },
                style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold, color = c.onSurface, // a sentence with Pokémon names: Inter, not the pixel font
            )
            BigPercent(formatRange(min, max), formatRange(r.minPercent, r.maxPercent), headlinePercentSp())
            HpRollBar(r, state.sitrus, shownMin = min, shownMax = max)
            // Verdict badge and HP numbers share one wrapping row; the HP numbers double as the rolls toggle (a plain row, not a clipped pill).
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                KoVerdictBadge(badgeText(state.ko), state.verdict.kind, announceKo = true, hits = state.ko?.hits)
                Row(
                    Modifier.heightIn(min = 48.dp)
                        .pixelClickable(role = Role.Button, onClickLabel = if (showRolls) "Hide the rolls" else "Show the rolls") { showRolls = !showRolls }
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
            state.nearMiss?.let { Text(it, style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            // Wave 3, item 8: a secondary line keeps one line (shrinks to the floor, then "…"); with the rolls open it shows whole.
            state.applied?.let {
                if (showRolls) Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                else FitText(it, MaterialTheme.pokiType.body, Modifier.semantics { contentDescription = it }, color = c.onSurfaceVariant)
            }
            state.setterNote?.let { Text(it, style = MaterialTheme.pokiType.body) }
            // An ability Champions lacks: icon and words, so the player knows the number can't happen in game.
            state.warning?.let { w ->
                Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.WARN)
                    Text(w, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
                }
            }
            PixelDivider()
            HeroSpeedRow(state)
        }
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
    val small = remember { base.copy(fontSize = PERCENT_SMALL.sp, lineHeight = 22.sp) }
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

/** The app's one HP bar ([HpBar]) fed from the calc's result; [labels] adds the captions under it. The pinned verdict passes a slim bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HpRollBar(
    r: MoveDamage, sitrus: Boolean, labels: Boolean = true, height: Dp = HpBarHeight, shownMin: Double = r.minPercent, shownMax: Double = r.maxPercent,
) {
    // [shownMin]/[shownMax]: the counting headline's numbers, so the bar follows the % and they finish together (item 12).
    val seg = hpSegmentsShown(hpSegments(r), r.startHp.toDouble() / r.defenderHp, r.minPercent, r.maxPercent, shownMin, shownMax)
    val left = hpLeftText(r)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HpBar(seg.safe.toFloat(), seg.rollEnd.toFloat(), sitrus, "HP left after the hit: $left", height = height)
        if (labels) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Caption labels so both usually share one line; the second still drops below rather than breaking a word.
            val label = MaterialTheme.pokiType.caption
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            Text(if (left == "1 HP") "1 HP left after hit" else "HP left after hit", Modifier.padding(end = 8.dp), style = label, color = soft) // keeps an 8dp gap; when the pair does not fit, the second label wraps
            if (sitrus) Text("Sitrus at 50%", style = label, color = soft)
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
                g.label?.let { Text(it, style = MaterialTheme.pokiType.label.forLabel(it)) }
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
