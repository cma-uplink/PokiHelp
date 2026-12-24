package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ConfidenceDots
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup

/** Who moves first as a badge: its words and its tone (green you, red the foe, grey even). The glyph follows the tone. */
internal fun firstBadge(theyFirst: Double): Pair<String, StatusTone> {
    val r = firstRead(theyFirst)
    return "${r.who} ${r.percent}" to when (r.who) { "You first" -> StatusTone.GOOD; "Foe first" -> StatusTone.BAD; else -> StatusTone.NEUTRAL }
}

/** Two KO badges can share line 1, so theirs says whose it is. */
internal fun koBadgeText(ko: String, mine: Boolean): String = if (mine) ko else "Foe $ko"

/** A calc line stacks (the move takes the line, range and hits go under it) when side, move, range and hits don't fit [roomDp] together. */
internal fun liveLineStacks(roomDp: Float, labelDp: Float, moveDp: Float, rangeDp: Float, hitsDp: Float, gapDp: Float = 8f): Boolean =
    labelDp + gapDp + moveDp + gapDp + rangeDp + gapDp + hitsDp > roomDp

private val SIDE_MIN = 26.dp
private val HITS_MIN = 54.dp
private val LINE_GAP = 8.dp

/**
 * One pair as a full-width row: both sprites (yours over theirs), who moves first and any KO as badges, then each side's best hit
 * with its range and what it comes to. A tap opens the rest ([MatchupSheet]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiveCalcRow(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, last: Boolean, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val (text, tone) = firstBadge(mu.theyFirstChance)
    val first = firstRead(mu.theyFirstChance)
    val mineShiny = live.view.mine.getOrNull(mu.mine)?.slot?.shiny == true // MyMon carries my own slot; theirs never
    BoxWithConstraints(Modifier.fillMaxWidth().pixelClickable(onClickLabel = "Open the numbers", role = Role.Button, onClick = onOpen)) {
        val room = maxWidth.value - PAIR_SPRITE.value - 10f
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).clearAndSetSemantics { contentDescription = pairSpoken(data, live, mu, stale) },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                pairForms(data, live, mu).toList().forEachIndexed { i, sp ->
                    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", PAIR_SPRITE, shiny = i == 0 && mineShiny, contentDescription = null)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(
                    Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(text.replace(' ', NBSP), when (tone) { StatusTone.GOOD -> PixelIcons.check; StatusTone.BAD -> PixelIcons.warn; else -> PixelIcons.swap }, tone)
                    if (first.confidence != null) ConfidenceDots(first.confidence)
                    val mineKo = mu.myBest?.let(::koText)
                    val theirKo = mu.theirBest?.let(::koText)
                    if (mineKo != null || theirKo != null) Spacer(Modifier.weight(1f)) // pushes the KO badges to the end when they fit
                    if (mineKo != null) StatusBadge(koBadgeText(mineKo, true).replace(' ', NBSP), PixelIcons.check, StatusTone.GOOD)
                    if (theirKo != null) StatusBadge(koBadgeText(theirKo, false).replace(' ', NBSP), PixelIcons.warn, StatusTone.BAD)
                }
                val sideDp = maxOf(SIDE_MIN.value, widestDp(listOf("You", "Foe"), t.body))
                CalcLine(data, "You", mu.myBest, room, sideDp)
                CalcLine(data, "Foe", mu.theirBest, room, sideDp)
            }
        }
        if (!last) Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(PixelLines.outline).background(c.outlineVariant))
    }
}

/** One side's line: "You" | move | range | hits (the hits give way to a KO badge on line 1). It stacks when [liveLineStacks]. */
@Composable
private fun CalcLine(data: GameData, who: String, h: LiveHit?, roomDp: Float, sideDp: Float) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val side: @Composable () -> Unit = { Text(who, Modifier.width(sideDp.dp), style = t.body, color = dim) }
    if (h == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(LINE_GAP)) { side(); Text("no known hit", style = t.body) }
        return
    }
    val ko = koText(h) != null
    val move = moveName(data, h.moveId)
    val range = damageText(h)
    val hits = hitsText(h)
    val stacks = liveLineStacks(
        roomDp, sideDp, widestDp(listOf(move), t.body), widestDp(listOf(range), t.numberDense), if (ko) 0f else maxOf(HITS_MIN.value, widestDp(listOf(hits), t.body)),
    )
    val numbers: @Composable () -> Unit = {
        Text(range, style = t.numberDense, softWrap = false)
        if (!ko) Text(hits, Modifier.widthIn(min = HITS_MIN), style = t.body, color = dim, textAlign = TextAlign.End, softWrap = false)
    }
    Column {
        if (stacks) {
            Row(horizontalArrangement = Arrangement.spacedBy(LINE_GAP)) { side(); Text(move, Modifier.weight(1f), style = t.body) }
            Row(Modifier.padding(start = (sideDp + LINE_GAP.value).dp), horizontalArrangement = Arrangement.spacedBy(LINE_GAP), verticalAlignment = Alignment.CenterVertically) { numbers() }
        } else Row(horizontalArrangement = Arrangement.spacedBy(LINE_GAP), verticalAlignment = Alignment.CenterVertically) {
            side(); Text(move, Modifier.weight(1f), style = t.body); numbers()
        }
        if (h.charges) Text(CHARGES, Modifier.padding(start = (sideDp + LINE_GAP.value).dp), style = t.body, color = dim)
    }
}
