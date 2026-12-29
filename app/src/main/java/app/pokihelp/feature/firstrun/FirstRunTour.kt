package app.pokihelp.feature.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.TourSpots
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The stored flag, wrapped so "not read yet" (null state) differs from "never decided" (null flag). */
private data class TourFlag(val seen: Boolean?)

/**
 * The first-run tour over the app: three short cards (Build a team, Improve this team, Calc), once, after the first-run screens. Skip, Done and
 * system back all close it for good; Settings › Show tour again brings it back. Nothing shows while the flag loads. Each card points at
 * its real button or tab. [onSpot] opens the page that has it, and is called with null when the tour closes.
 */
@Composable
fun FirstRunTourHost(prefs: Preferences, firstRunDone: Boolean, upgrade: Boolean, onSpot: (TourSpot?) -> Unit) {
    val flag by remember(prefs) { prefs.tourSeen.map { TourFlag(it) } }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var index by rememberSaveable { mutableIntStateOf(0) }
    // Hidden at once on close, before the write comes back; "Show tour again" (false) opens it afresh from the first card.
    var closed by remember { mutableStateOf(false) }
    LaunchedEffect(flag) { if (flag?.seen == false) { closed = false; index = 0 } }
    val show = !closed && flag?.let { shouldShowTour(firstRunDone, it.seen, upgrade) } == true
    DisposableEffect(show) { TourSpots.showing = show; onDispose { TourSpots.showing = false; TourSpots.lit = null } }
    if (!show) return
    val card = TOUR_CARDS[index.coerceIn(0, TOUR_CARDS.lastIndex)]
    val open by rememberUpdatedState(onSpot)
    LaunchedEffect(card) { open(card.spot) }
    val close = { closed = true; open(null); scope.launch { prefs.setTourSeen(true) }; Unit }
    val next = { if (index >= TOUR_CARDS.lastIndex) close() else index += 1 }
    val at = card.shownSpot()
    LaunchedEffect(at) { TourSpots.lit = at }
    TourOverlay(at?.let(TourSpots::boundsOf), close, next) { TourCardContent(index, next, close) }
}

/** Where the card points: its own spot when that is on screen, else its second choice, else nowhere. */
internal fun TourCard.shownSpot(): TourSpot? = listOfNotNull(spot, instead).firstOrNull { TourSpots.boundsOf(it) != null }

/** Page colour around the lit control, the card's margin and padding (and the room between that edge and the card), and the pointer. */
private val LIT_EDGE = 4.dp
private val CARD_MARGIN = 12.dp
private val POINTER_W = 16.dp
private val POINTER_H = 8.dp

/**
 * A coach mark over the whole window. The scrim dims everything but the target ([hole], root coordinates), which stays at full
 * brightness with an edge of page colour; the card sits below or above it with a pointer at it (see [tourPlacement]). With no target on
 * screen the card is centred. A tap on the lit target is [onNext]; no other tap reaches the app below; system back is [onClose].
 */
@Composable
internal fun TourOverlay(hole: Rect?, onClose: () -> Unit, onNext: () -> Unit, card: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    val c = MaterialTheme.colorScheme
    val scrim = MaterialTheme.pokiColors.scrim
    val density = LocalDensity.current
    val safeTop = WindowInsets.safeDrawing.getTop(density)
    val safeBottom = WindowInsets.safeDrawing.getBottom(density)
    // Root coordinates of the overlay itself: the target's bounds are moved by this, so both share one origin.
    var origin by remember { mutableStateOf(Offset.Zero) }
    val local = hole?.translate(-origin)
    var placement by remember { mutableStateOf<TourPlacement?>(null) }
    val lit by rememberUpdatedState(local)
    val next by rememberUpdatedState(onNext)
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // The topmost hit, so taps never reach the app underneath.
            .pointerInput(Unit) { detectTapGestures { if (lit?.contains(it) == true) next() } }
            .semantics { isTraversalGroup = true; traversalIndex = -1f; paneTitle = "Tour" }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawBehind {
                drawRect(scrim)
                if (local != null) {
                    drawRect(c.background, local.inflate(LIT_EDGE.toPx()).topLeft, local.inflate(LIT_EDGE.toPx()).size, blendMode = BlendMode.Src)
                    drawRect(Color.Black, local.topLeft, local.size, blendMode = BlendMode.Clear)
                }
            },
    ) {
        Layout(
            content = {
                PixelDialogSurface(margin = 0.dp, padding = 12.dp) { Column(content = card) }
                Box(Modifier.drawBehind { pointer(placement?.below != false, c.outline) })
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val margin = CARD_MARGIN.roundToPx()
            val cardP = measurables[0].measure(Constraints(maxWidth = (w - 2 * margin).coerceAtLeast(0), maxHeight = (h - safeTop - safeBottom).coerceAtLeast(0)))
            val pw = POINTER_W.roundToPx()
            val pointerP = measurables[1].measure(Constraints.fixed(pw, POINTER_H.roundToPx()))
            val box = local?.let { intArrayOf(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            val p = tourPlacement(box, w, h, safeTop, h - safeBottom, cardP.width, cardP.height, gap = margin + LIT_EDGE.roundToPx(), margin = margin, inset = 20.dp.roundToPx())
            if (placement != p) placement = p
            layout(w, h) {
                cardP.place(p.cardX, p.cardY)
                // On the card's edge, 2dp into it, so the two read as one shape.
                p.pointerX?.let { x -> pointerP.place(x - pw / 2, if (p.below) p.cardY - 6.dp.roundToPx() else p.cardY + cardP.height - 2.dp.roundToPx()) }
            }
        }
    }
}

/** A stepped triangle, 2-4-6-8 cells of 2dp, its tip towards the target: up when [up]. */
private fun DrawScope.pointer(up: Boolean, colour: Color) {
    val cell = size.width / 8
    repeat(4) { row ->
        val y = if (up) row * cell else size.height - (row + 1) * cell
        drawRect(colour, Offset((3 - row) * cell, y), Size((2 + 2 * row) * cell, cell))
    }
}

/** One card: icon, title and step, one sentence, then Skip and Next. The last card has Done alone: Skip would do the same. */
@Composable
internal fun ColumnScope.TourCardContent(index: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val card = TOUR_CARDS[index.coerceIn(0, TOUR_CARDS.lastIndex)]
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { AppIcon(card.icon, null, size = AppIconSize.header) }
        Text(card.title, Modifier.weight(1f).semantics { heading() }, style = t.title)
        Text(tourStepText(index), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
    Text(card.body, Modifier.padding(top = 8.dp, bottom = 12.dp), style = t.body)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val last = index >= TOUR_CARDS.lastIndex
        if (!last) PixelButton("Skip", onSkip, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Skip the tour")
        PixelButton(tourNextLabel(index), onNext, Modifier.weight(1f), spokenText = if (last) "Done, close the tour" else "Next card")
    }
}
