package app.pokihelp.feature.calc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.koWord

/**
 * Compare (C12), in the result's place: the saved attacker A and the live one B against the same defender, who does better in words, and
 * behind an arrow only what differs. A stays fixed; B follows every change below. [onNumberPlaced]: where B's number stands, for the pinned line.
 */
@Composable
internal fun CompareCard(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, open: Boolean = false, onNumberPlaced: (LayoutCoordinates) -> Unit = {}) {
    if (state.inputs.compare == null) return
    HelpInTopBar(COMPARE_HELP, order = 1) // merged into the screen's one "?" in the top bar
    // A newer edit cancels the running calc; the card keeps the last answer meanwhile, so it never blinks or changes height.
    val view by produceState(actions.lastCompare(state.inputs), state.inputs) { actions.compare(state.inputs)?.let { value = it } }
    view?.let { CompareCardContent(it, actions, modifier, open, onNumberPlaced) } ?: SkeletonBlock(modifier.fillMaxWidth().height(248.dp))
}

@Composable
internal fun CompareCardContent(v: CompareView, actions: CalcActions, modifier: Modifier = Modifier, openAtStart: Boolean = false, onNumberPlaced: (LayoutCoordinates) -> Unit = {}) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val win = v.verdict.winner
    var open by rememberSection("compare", openAtStart)
    PixelSurface(modifier.fillMaxWidth(), shape = PixelShapes.c6, color = c.surfaceContainer, contentColor = c.onSurface, border = c.outline) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 4.dp)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompareSide(v.a, "Saved", v.defender, win != CompareWinner.B, win == CompareWinner.A, Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(c.outlineVariant))
                CompareSide(v.b, "Now", v.defender, win != CompareWinner.A, win == CompareWinner.B, Modifier.weight(1f).onGloballyPositioned(onNumberPlaced))
            }
            PixelDivider(Modifier.padding(top = 12.dp))
            // A polite live region: TalkBack says the new verdict after an edit, once it has finished what it was saying.
            val spoken = (listOf(v.verdict.text + ".") + v.verdict.notes).joinToString(" ") { spokenKo(it) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 39.dp).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = spoken }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (win != CompareWinner.SAME) PixelGlyph(Glyphs.check, tint = MaterialTheme.pokiColors.success)
                Text(verdictShort(v.verdict.text), style = t.cardTitle)
            }
            PixelDivider()
            ExpandRow("What\u2019s different", open, { open = !open }, "what is different")
            if (open) Different(v)
            PixelDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Swap A and B", actions::onSwapCompare, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
                PixelButton("Close compare", actions::onCloseCompare, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
            }
        }
    }
}

/** The verdict's first words, "B hits harder"; by how much stands behind the arrow. */
internal fun verdictShort(text: String): String = text.substringBefore(": ")

/** By how much, for the part behind the arrow ("7.1–8.4% more of Incineroar's HP"): the words above it are not said again. */
internal fun verdictBy(text: String): String? = text.substringAfter(": ", "").ifEmpty { null }

/** One attacker's hit: its letter, the range (ink while it is not the lower one), the KO word and what is left. TalkBack hears it as one sentence. */
@Composable
private fun CompareSide(side: CompareColumn, word: String, defender: Species, ink: Boolean, wins: Boolean, modifier: Modifier) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val summary = compareSummary(side, defender.name)
    Column(modifier.clearAndSetSemantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniTag(side.label, Modifier.widthIn(min = 18.dp))
            Text(word, style = t.label, color = c.onSurfaceVariant, maxLines = 1)
        }
        Text(side.range, style = t.numberMid.copy(fontWeight = if (wins) FontWeight.SemiBold else FontWeight.Medium), color = if (ink) c.onSurface else c.onSurfaceVariant, maxLines = 1, softWrap = false)
        KoWord(if (side.immune) "No effect" else koWord(side.ko, uses = side.damage.hits.size > 1), koBadgeBand(side.kind, side.ko?.hits))
        Text(hpLeftWords(side.damage), style = t.caption, color = c.onSurfaceVariant)
    }
}

/** Only what is not the same, A then B on one 28dp line, after the verdict's own numbers and who moves first. */
@Composable
private fun Different(v: CompareView) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp).offset(y = (-4).dp)) {
        if (v.rows.isEmpty()) Text("A is saved. Change the calc below to see B.", Modifier.padding(vertical = 5.dp), style = t.body, color = soft)
        v.rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 28.dp).clearAndSetSemantics { contentDescription = diffSpoken(r) }, horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(r.label, style = t.body)
                Text(r.a.text, Modifier.weight(1f), style = t.body, color = soft, textAlign = TextAlign.End)
                PixelGlyph(Glyphs.arrowRight, tint = soft)
                Text(r.b.text, Modifier.widthIn(max = 140.dp), style = t.cardTitle)
            }
        }
        val more = listOfNotNull(verdictBy(v.verdict.text), v.speed) + v.verdict.notes
        more.forEach { Text(it, Modifier.padding(top = 2.dp), style = t.caption, color = soft) }
    }
}

private val previewCompare: CompareView get() {
    val i = toggleCompare(defaultInputs(previewCalcData))
    return compareView(previewCalcData, i.copy(attacker = i.attacker.copy(item = "choiceband", nature = Nature.JOLLY)))!!
}

@Preview(showBackground = true, widthDp = 360) @Composable private fun Compare360Light() =
    PokiHelpTheme(darkTheme = false) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun Compare320Dark() =
    PokiHelpTheme(darkTheme = true) { Surface { CompareCardContent(previewCompare, object : CalcActions {}, openAtStart = true) } }
