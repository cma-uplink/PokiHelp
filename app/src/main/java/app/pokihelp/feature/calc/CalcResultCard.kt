package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HpBar
import app.pokihelp.core.designsystem.components.HpBarHeight
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.bandRect
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.components.toneColors
import app.pokihelp.core.designsystem.countUp
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.sharedPath
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.koWord
import app.pokihelp.core.domain.displayName

/**
 * The answer (C1): who hits whom, the percent with its KO word, the bar, the HP numbers that open the 16 rolls, one sentence, the near
 * miss, what was applied and who moves first. An immune target ([ImmuneCard]) and a set without an attack ([NoMoveCard]) have their own.
 */
@Composable
internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier, rollsOpen: Boolean = false, onNumberPlaced: (LayoutCoordinates) -> Unit = {}) {
    if (state.noMove) return NoMoveCard(modifier)
    if (state.immune) return ImmuneCard(state, modifier, onNumberPlaced)
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val r = state.result
    var showRolls by rememberSection("rolls", rollsOpen)
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    CalcKeyCard(MaterialTheme.scales.ko.getValue(koBadgeBand(state.verdict.kind, state.ko?.hits)).band, modifier, Modifier.padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 8.dp)) {
        ResultTitle(state)
        HeroLine(formatRange(min, max), "${formatRange(r.minPercent, r.maxPercent)} of HP", onNumberPlaced) {
            KoVerdictBadge(koWord(state.ko, uses = r.hits.size > 1), state.verdict.kind, announceKo = true, hits = state.ko?.hits)
        }
        HpRollBar(r, state.sitrus, labels = false, shownMin = min, shownMax = max)
        // Over the sentence below, or its text would take the lower part of the 48dp target away from TalkBack.
        Row(Modifier.zIndex(1f).fillMaxWidth().drawnHeight(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (state.sitrus) "Sitrus at 50%" else "", Modifier.weight(1f), style = t.caption, color = c.onSurfaceVariant)
            Row(
                Modifier.heightIn(min = 48.dp)
                    .pixelClickable(role = Role.Button, onClickLabel = if (showRolls) "Hide the rolls" else "Show the rolls") { showRolls = !showRolls }
                    .semantics { stateDescription = if (showRolls) "Expanded" else "Collapsed" }.padding(start = 24.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("${r.min}–${r.max} of ${r.defenderHp} HP", style = t.numberDense, color = c.onSurface)
                PixelGlyph(if (showRolls) Glyphs.chevronUp else Glyphs.chevronDown, tint = c.onSurface)
            }
        }
        AnimatedVisibility(showRolls, enter = pokiExpandEnter(), exit = pokiExpandExit()) { RollTable(rollGroups(r), r) }
        Text(state.sentence, style = t.body, fontWeight = FontWeight.Medium)
        // One line each, with one near miss; with the rolls open they show whole.
        val lines = if (showRolls) Int.MAX_VALUE else 1
        @Composable
        fun Note(text: String, top: Dp) = Text(text, Modifier.padding(top = top), style = t.caption, color = c.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis)
        state.accuracyLine?.let { Note(it, 4.dp) }
        state.nearMiss?.let { Note(if (showRolls) it else firstNearMiss(it, displayName(state.defender.species)), 4.dp) }
        state.applied?.let { Note(it, 2.dp) }
        state.setterNote?.let { Note(it, 2.dp) }
        WarningLine(state)
        ResultSpeed(state)
    }
}

/** "Near miss: +4 Atk SP → OHKO 16 of 16": the first of the two, so the closed card's line is never cut in the second. */
internal fun firstNearMiss(line: String, defender: String): String = line.substringBefore(" · $defender: ")

/** An ability Champions lacks: icon and words, so the player knows the number can't happen in game. */
@Composable
private fun WarningLine(state: CalcUiState) {
    val w = state.warning ?: return
    Row(Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        StatusMark(StatusTone.WARN)
        Text(w, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
    }
}

/** The result's key card: container mid, c6, the ink edge and [band] along its start edge. */
@Composable
internal fun CalcKeyCard(band: Color, modifier: Modifier = Modifier, inner: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelSurface(modifier.fillMaxWidth(), shape = PixelShapes.c6, color = c.surfaceContainer, contentColor = c.onSurface, border = c.outline) {
        Column(
            Modifier.fillMaxWidth().drawBehind {
                val w = BAND.toPx()
                val b = PixelLines.outline.toPx()
                clipPath(PixelShapes.c6.sharedPath(size, density, inset = b)) {
                    val r = bandRect(size, w, b, layoutDirection == LayoutDirection.Rtl)
                    drawRect(band, topLeft = r.topLeft, size = r.size)
                }
            }.then(inner),
            content = content,
        )
    }
}
private val BAND = 5.dp

/** "Garchomp Earthquake → Incineroar": the defender's name is cut first. */
@Composable
private fun ResultTitle(state: CalcUiState) {
    val t = MaterialTheme.pokiType
    val spoken = headline(displayName(state.attacker.species), state.move.name, displayName(state.defender.species))
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken; heading() }) {
        val first = maxWidth * 0.75f
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${displayName(state.attacker.species)} ${state.move.name}", Modifier.widthIn(max = first), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(displayName(state.defender.species), Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The percent and its badge; a badge that does not fit beside it goes under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroLine(shown: String, spoken: String, onPlaced: (LayoutCoordinates) -> Unit, badge: @Composable () -> Unit) = FlowRow(
    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(shown, Modifier.onGloballyPositioned(onPlaced).semantics { contentDescription = spoken }, style = MaterialTheme.pokiType.numberHero, maxLines = 1, softWrap = false)
    badge()
}

/** Who moves first, under a line. A tap opens the list behind "Outspeeds 62% of the top 50" when there is usage. */
@Composable
private fun ResultSpeed(state: CalcUiState) {
    val c = MaterialTheme.colorScheme
    val m = state.metaSpeed
    var open by rememberSection("speed", false)
    val lines = heroSpeedLines(state)
    PixelDivider(Modifier.padding(top = 8.dp))
    Box(Modifier.fillMaxWidth().padding(top = 7.dp).drawnHeight(15.dp * LocalDensity.current.fontScale)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (m != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Show the list") { open = true } else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = "Speed: ${lines.first}." + lines.second?.let { " $it." }.orEmpty() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(lines.first, Modifier.weight(1f), style = MaterialTheme.pokiType.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m != null) PixelGlyph(Glyphs.chevronRight, tint = c.onSurfaceVariant)
        }
    }
    if (open && m != null) MetaSpeedSheet(state, m) { open = false }
}

/** C1c: nothing gets through. The bar stays full; rolls, near miss and applied would say nothing. */
@Composable
private fun ImmuneCard(state: CalcUiState, modifier: Modifier, onNumberPlaced: (LayoutCoordinates) -> Unit) {
    CalcKeyCard(MaterialTheme.scales.ko.getValue(KoBand.SURVIVES).band, modifier, Modifier.padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 8.dp)) {
        ResultTitle(state)
        HeroLine("0%", "0% of HP", onNumberPlaced) { KoVerdictBadge("Immune", VerdictKind.SURVIVES) }
        HpBar(state.result.startHp.toFloat() / state.result.defenderHp, 0f, false, "HP left after the hit: all of it")
        // The move is in the title, so the sentence only says who is immune, or what makes it so.
        Text(state.sentence.removeSuffix(" to ${state.move.name}."), Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
        state.setterNote?.let { Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        WarningLine(state)
        ResultSpeed(state)
    }
}

/** C1d: the set has no attack, so there is nothing to work out yet. */
@Composable
internal fun NoMoveCard(modifier: Modifier = Modifier) {
    CalcKeyCard(MaterialTheme.colorScheme.outlineVariant, modifier, Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)) {
        Text("No attacking move", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        Text("Choose one to see damage", Modifier.padding(top = 2.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** True for a roll that KOs from the target's current HP on its own; a hit held at 1 HP never does. */
internal fun rollKos(roll: Int, r: MoveDamage): Boolean = roll >= r.startHp && !(r.holdsOn && r.hits.size == 1)

/** All 16 rolls in order, eight to a line in 24dp cells; a roll that KOs has the problem fill and its mark. A move with several hits has one table per hit. */
@Composable
internal fun RollTable(groups: List<RollGroup>, r: MoveDamage) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val bad = toneColors(StatusTone.BAD)
    Column(Modifier.padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        groups.forEach { g ->
            g.label?.let { Text(it, style = t.caption, color = c.onSurfaceVariant) }
            Column(Modifier.fillMaxWidth().border(1.dp, c.outlineVariant).clearAndSetSemantics { contentDescription = g.rolls.joinToString(", ") { if (rollKos(it, r)) "$it KOs" else "$it" } }) {
                g.rolls.chunked(8).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { roll ->
                            val ko = groups.size == 1 && g.label == null && rollKos(roll, r)
                            Row(
                                Modifier.weight(1f).heightIn(min = 24.dp).then(if (ko) Modifier.background(bad.fill) else Modifier),
                                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (ko) PixelGlyph(Glyphs.problem, 8.dp, tint = bad.ink)
                                Text("$roll", style = t.numberDense, color = if (ko) bad.ink else c.onSurface, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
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
