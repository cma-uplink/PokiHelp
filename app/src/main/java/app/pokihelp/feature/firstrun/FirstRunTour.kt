package app.pokihelp.feature.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import app.pokihelp.core.designsystem.TourSpots
import kotlin.math.round
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.ranked.OneLineText
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The stored flag, wrapped so "not read yet" (null state) differs from "never decided" (null flag). */
private data class TourFlag(val seen: Boolean?)

/**
 * The first-run tour over the app: three short cards (Best 6, Check gaps, Calc), once, after the first-run screens. Skip, Done and
 * system back all close it for good; Settings › Show tour again brings it back. Nothing shows while the flag loads. Wave 3 item 15:
 * each card points at its button or tab when that is on screen ([TourOverlay]).
 */
@Composable
fun FirstRunTourHost(prefs: Preferences, firstRunDone: Boolean, upgrade: Boolean) {
    val flag by remember(prefs) { prefs.tourSeen.map { TourFlag(it) } }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var index by rememberSaveable { mutableIntStateOf(0) }
    // Hidden at once on close, before the write comes back; "Show tour again" (false) opens it afresh from the first card.
    var closed by remember { mutableStateOf(false) }
    LaunchedEffect(flag) { if (flag?.seen == false) { closed = false; index = 0 } }
    val show = !closed && flag?.let { shouldShowTour(firstRunDone, it.seen, upgrade) } == true
    DisposableEffect(show) { TourSpots.showing = show; onDispose { TourSpots.showing = false } }
    if (!show) return
    val close = { closed = true; scope.launch { prefs.setTourSeen(true) }; Unit }
    val card = TOUR_CARDS[index.coerceIn(0, TOUR_CARDS.lastIndex)]
    TourOverlay(TourSpots.boundsOf(card.spot), close) {
        TourCardContent(index, onNext = { if (index >= TOUR_CARDS.lastIndex) close() else index++ }, onSkip = close)
    }
}

/** Room around the target inside the cut-out, the cut-out's ring, and the pointer (a stepped pixel triangle). */
private val HOLE_PAD = 4.dp
private val HOLE_RING = 2.dp
private val POINTER_W = 14.dp
private val POINTER_H = 8.dp
/** PixelDialogSurface's own padding around its tile: the pointer sits in it, against the tile's edge. */
private val CARD_INSET = 12.dp

/**
 * Wave 3 item 15: a coach mark over the whole window. The scrim dims everything but the target ([hole], root coordinates), which
 * is cut out with a ring round it; the card sits above or below the target with a pointer at it (see [tourPlacement]). With no
 * target on screen (another page, or the target scrolled away) the card is centred, as before. Taps never reach the app below;
 * system back closes the tour ([onClose]).
 */
@Composable
internal fun TourOverlay(hole: Rect?, onClose: () -> Unit, card: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    val c = MaterialTheme.colorScheme
    val scrim = c.scrim.copy(alpha = 0.62f)
    val ring = c.surface
    val tile = c.surfaceContainerLow
    val edge = c.outline
    val density = LocalDensity.current
    val safeTop = WindowInsets.safeDrawing.getTop(density)
    val safeBottom = WindowInsets.safeDrawing.getBottom(density)
    // Root coordinates of the overlay itself: the target's bounds are moved by this, so both share one origin.
    var origin by remember { mutableStateOf(Offset.Zero) }
    val local = hole?.translate(-origin)?.inflate(with(density) { HOLE_PAD.toPx() })
    var placement by remember { mutableStateOf<TourPlacement?>(null) }
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) {} // as the first-run overlay: the topmost hit, so taps never reach the app underneath
            .semantics { isTraversalGroup = true; traversalIndex = -1f; paneTitle = "Tour" }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawBehind {
                drawRect(scrim)
                if (local != null) {
                    val r = round(HOLE_RING.toPx())
                    drawRect(ring, Offset(local.left - r, local.top - r), Size(local.width + 2 * r, local.height + 2 * r))
                    drawRect(Color.Black, local.topLeft, local.size, blendMode = BlendMode.Clear)
                }
            },
    ) {
        Layout(
            content = {
                PixelDialogSurface(content = card)
                Box(Modifier.drawBehind { pointer(placement?.below != false, tile, edge) })
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val cardP = measurables[0].measure(Constraints(maxWidth = w, maxHeight = (h - safeTop - safeBottom).coerceAtLeast(0)))
            val pw = POINTER_W.roundToPx()
            val ph = POINTER_H.roundToPx()
            val pointerP = measurables[1].measure(Constraints.fixed(pw, ph))
            val box = local?.let { intArrayOf(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            val p = tourPlacement(box, w, h, safeTop, h - safeBottom, cardP.width, cardP.height, gap = 0, margin = (CARD_INSET + 12.dp).roundToPx())
            if (placement != p) placement = p
            layout(w, h) {
                cardP.place(p.cardX, p.cardY)
                p.pointerX?.let { x ->
                    val inset = CARD_INSET.roundToPx()
                    // Against the tile's edge, overlapping its 1dp border so the two read as one shape.
                    val y = if (p.below) p.cardY + inset - ph + 1 else p.cardY + cardP.height - inset - 1
                    pointerP.place(x - pw / 2, y)
                }
            }
        }
    }
}

/** A stepped pixel triangle, 7-5-3-1 cells of 2dp, tip towards the target: up when [up], the tile's fill with its edge colour. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.pointer(up: Boolean, fill: Color, edge: Color) {
    val cell = size.width / 7f
    val rows = 4
    for (row in 0 until rows) {
        val cells = 7 - row * 2 // the base row is widest
        val y = if (up) size.height - (row + 1) * cell else row * cell
        val x = row * cell
        drawRect(edge, Offset(x, y), Size(cells * cell, cell))
        if (cells > 2) drawRect(fill, Offset(x + cell, y), Size((cells - 2) * cell, cell))
    }
    // The base row joins the tile: its fill runs edge to edge between the two edge cells.
    val baseY = if (up) size.height - cell else 0f
    drawRect(fill, Offset(cell, baseY), Size(5 * cell, cell))
}

/** One card: icon and step, title, two lines, where to find it, the step squares, then Skip and Next (or Done, the one gold action). */
@Composable
internal fun TourCardContent(index: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val card = TOUR_CARDS[index.coerceIn(0, TOUR_CARDS.lastIndex)]
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppIcon(card.icon, null, size = AppIconSize.header)
        OneLineText(card.title, Modifier.weight(1f).semantics { heading() }, style = t.title)
        OneLineText(tourStepText(index), style = t.caption, color = c.onSurfaceVariant)
    }
    Text(card.body, style = t.body)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PixelIcon(PixelIcons.chevronRight, null, size = 16.dp, tint = c.onSurfaceVariant)
        OneLineText(card.where, Modifier.weight(1f, fill = false), style = t.body, color = c.onSurfaceVariant)
    }
    StepSquares(index, TOUR_CARDS.size)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Skip", onSkip, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Skip the tour")
        PixelButton(tourNextLabel(index), onNext, Modifier.weight(1f), spokenText = if (index >= TOUR_CARDS.lastIndex) "Done, close the tour" else "Next card")
    }
}

/** Where the tour is: the current card's square in the selection ink, the others hollow. Spoken as "Card 1 of 3". */
@Composable
private fun StepSquares(index: Int, total: Int) {
    val ink = MaterialTheme.selection.fill
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Card ${tourStepText(index, total)}" },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(total) { i ->
            Box(Modifier.size(8.dp).then(if (i == index) Modifier.background(ink) else Modifier.border(1.dp, MaterialTheme.colorScheme.outline)))
        }
    }
}

@Composable
private fun TourPreview(index: Int, dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface { Column { PixelDialogSurface { TourCardContent(index, {}, {}) } } }
}

@Preview(widthDp = 360, fontScale = 1.3f) @Composable private fun TourFirstLargeText() = TourPreview(0, false)
@Preview(widthDp = 360) @Composable private fun TourGaps() = TourPreview(1, false)
@Preview(widthDp = 360) @Composable private fun TourLastDark() = TourPreview(2, true)
