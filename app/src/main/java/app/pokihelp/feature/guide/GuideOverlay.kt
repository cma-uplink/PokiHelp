package app.pokihelp.feature.guide

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** Page colour around the lit control, the card's margin (and the room between that edge and the card), and the pointer. */
private val LIT_EDGE = 4.dp
private val CARD_MARGIN = 12.dp
private val POINTER_W = 16.dp
private val POINTER_H = 8.dp

/** Beside its target the card is at least and at most this wide; windows lower than [LOW_WINDOW] put it there. */
private val BESIDE_LEAST = 280.dp
private val BESIDE_MOST = 360.dp
private val LOW_WINDOW = 480.dp

/** What stays lit of a wide target when the card stands over its right end. */
private val ASIDE_LEAST = 160.dp

internal const val GUIDE_CARD_TAG = "guide-card"

/**
 * The grey sheet over the whole window. It dims everything but the target ([hole], root coordinates), which stays at full brightness with an edge of
 * page colour; the card stands next to it with a pointer at it (see [placeCard]), or centred without a target. A tap on the lit target is [onNext]; no other tap
 * reaches the page. A null [card]: the next page is still on its way, so only the grey shows. [onHeight]: the card's height, for the room it needs under a target.
 */
@Composable
internal fun GuideOverlay(hole: Rect?, onNext: () -> Unit, onHeight: (Int) -> Unit = {}, card: (@Composable ColumnScope.() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val scrim = MaterialTheme.pokiColors.scrim
    val density = LocalDensity.current
    val safeTop = WindowInsets.safeDrawing.getTop(density)
    val safeBottom = WindowInsets.safeDrawing.getBottom(density)
    // Root coordinates of the overlay itself: the target's bounds are moved by this, so both share one origin.
    var origin by remember { mutableStateOf(Offset.Zero) }
    var place by remember { mutableStateOf<CardPlace?>(null) }
    val lit = place?.hole?.takeIf { hole != null }?.let { (l, t, r, b) -> Rect(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat()) }
    val latestLit by rememberUpdatedState(lit)
    val next by rememberUpdatedState(onNext)
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // The topmost hit, so taps never reach the app underneath.
            .pointerInput(Unit) { detectTapGestures { if (latestLit?.contains(it) == true) next() } }
            .semantics { isTraversalGroup = true; traversalIndex = -1f; paneTitle = "Guide" }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawBehind {
                drawRect(scrim)
                if (lit != null) {
                    val edge = lit.inflate(LIT_EDGE.toPx())
                    drawRect(c.background, edge.topLeft, edge.size, blendMode = BlendMode.Src)
                    drawRect(Color.Black, lit.topLeft, lit.size, blendMode = BlendMode.Clear)
                }
            },
    ) {
        if (card != null) Layout(
            content = {
                PixelDialogSurface(Modifier.testTag(GUIDE_CARD_TAG), margin = 0.dp, padding = 12.dp) { Column(content = card) }
                Box(Modifier.drawBehind { pointer(place?.side ?: CardSide.BELOW, c.outline) })
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val margin = CARD_MARGIN.roundToPx()
            val low = h < LOW_WINDOW.roundToPx()
            val room = CardRoom(w, h, safeTop, h - safeBottom, gap = margin + LIT_EDGE.roundToPx(), margin = margin, inset = 20.dp.roundToPx(), aside = if (low) ASIDE_LEAST.roundToPx() else null)
            val at = hole?.translate(-origin)?.let { listOf(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            val beside = besideWidth(at, room, low, BESIDE_LEAST.roundToPx(), BESIDE_MOST.roundToPx())
            val cardP = measurables[0].measure(Constraints(maxWidth = beside ?: (w - 2 * margin).coerceAtLeast(0), maxHeight = (h - safeTop - safeBottom - margin).coerceAtLeast(0)))
            onHeight(cardP.height + room.gap + margin)
            val p = placeCard(at, room, cardP.width, cardP.height, beside != null)
            if (place != p) place = p
            val upright = p.side != CardSide.LEFT && p.side != CardSide.RIGHT
            val long = POINTER_W.roundToPx()
            val short = POINTER_H.roundToPx()
            val pointerP = measurables[1].measure(if (upright) Constraints.fixed(long, short) else Constraints.fixed(short, long))
            layout(w, h) {
                cardP.place(p.cardX, p.cardY)
                // On the card's edge, 2dp into it, so the two read as one shape.
                val into = 2.dp.roundToPx()
                p.pointer?.let {
                    when (p.side) {
                        CardSide.BELOW -> pointerP.place(it - long / 2, p.cardY - short + into)
                        CardSide.ABOVE -> pointerP.place(it - long / 2, p.cardY + cardP.height - into)
                        CardSide.RIGHT -> pointerP.place(p.cardX - short + into, it - long / 2)
                        CardSide.LEFT -> pointerP.place(p.cardX + cardP.width - into, it - long / 2)
                        CardSide.CENTRED -> Unit
                    }
                }
            }
        }
    }
}

/** A stepped triangle, 2-4-6-8 cells of 2dp, its tip towards the target of a card on [side]. */
private fun DrawScope.pointer(side: CardSide, colour: Color) {
    val cell = maxOf(size.width, size.height) / 8
    repeat(4) { row ->
        val from = (3 - row) * cell
        val long = (2 + 2 * row) * cell
        val near = row * cell // from the tip
        when (side) {
            CardSide.BELOW -> drawRect(colour, Offset(from, near), Size(long, cell))
            CardSide.ABOVE -> drawRect(colour, Offset(from, size.height - near - cell), Size(long, cell))
            CardSide.RIGHT -> drawRect(colour, Offset(near, from), Size(cell, long))
            CardSide.LEFT -> drawRect(colour, Offset(size.width - near - cell, from), Size(cell, long))
            CardSide.CENTRED -> Unit
        }
    }
}

/** "3 of 9", and that the page shows an example where it does. */
internal fun cardCaption(lesson: Lesson, index: Int): String =
    (if (lesson.cards[index].page.example) "Example · " else "") + stepText(index, lesson.cards.size)

/**
 * One card: icon, title and step, the text, then the buttons. The first card has Skip and Next, the last one Back and Done, and [onThen] (the next lesson)
 * where there is one.
 */
@Composable
internal fun ColumnScope.GuideCardContent(lesson: Lesson, index: Int, onBack: () -> Unit, onNext: () -> Unit, onSkip: () -> Unit, onThen: (() -> Unit)? = null) {
    val card = lesson.cards[index]
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading(); liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { AppIcon(lesson.icon, null, size = AppIconSize.header) }
        Column(Modifier.weight(1f)) {
            Text(card.title, style = t.title)
            Text(cardCaption(lesson, index), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text(card.body, Modifier.padding(top = 8.dp, bottom = 12.dp), style = t.body)
    val last = index == lesson.cards.lastIndex
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable
        fun Way(label: String, spoken: String, gold: Boolean = false, onClick: () -> Unit) =
            PixelButton(label, onClick, Modifier.weight(1f), if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, maxLines = 1, spokenText = spoken, pad = 8.dp)
        if (!last) Way("Skip", "Skip this lesson", onClick = onSkip)
        if (index > 0) Way("Back", "Back, the card before", onClick = onBack)
        when {
            !last -> Way("Next", "Next card", gold = true, onClick = onNext)
            else -> Way("Done", "Done, close the lesson", gold = onThen == null, onClick = onNext)
        }
        if (last && onThen != null) Way("Go on", "Go on with the next lesson", gold = true, onClick = onThen)
    }
}
