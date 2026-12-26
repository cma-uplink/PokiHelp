package app.pokihelp.feature.firstrun

import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.selection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import app.pokihelp.core.designsystem.art.TypeIcon
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import kotlin.math.ceil
import kotlin.math.roundToInt
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.StandardDense
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** The sample block is drawn at this scale: 0.75 keeps the Pro numbers legible. */
private const val MINIATURE_SCALE = 0.75f

/** Fixed sample rows (base stats of three real Pokémon: HP, Atk, Def, SpA, SpD, Spe), the same in both miniatures. */
internal data class ViewSample(val name: String, val type: String, val stats: List<Int>) {
    val total get() = stats.sum()
    val speed get() = stats.last()
}

internal val VIEW_SAMPLES = listOf(
    ViewSample("Garchomp", "dragon", listOf(108, 130, 95, 80, 85, 102)),
    ViewSample("Incineroar", "fire", listOf(95, 115, 90, 80, 90, 60)),
)

/** First launch, question 2: Default or Pro view. Default is pre-selected; system back means Continue with what is shown. */
@Composable
fun ViewChoiceScreen(onPick: (pro: Boolean) -> Unit) {
    var pro by rememberSaveable { mutableStateOf(false) }
    val choose = { onPick(pro) }
    BackHandler(onBack = choose)
    FirstRunColumn {
        Text("How much detail do you want?", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        SharedMiniatureHeight { h ->
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                ViewChoice("Default", "Clean screens, the key numbers.", DEFAULT_SPOKEN, h, false, !pro) { pro = false }
                ViewChoice("Pro", "Denser screens with more numbers.", PRO_SPOKEN, h, true, pro) { pro = true }
            }
        }
        Text("You can change this in Settings any time.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelButton("Continue", choose, Modifier.fillMaxWidth())
    }
}

private const val DEFAULT_SPOKEN = "Preview: two Pokémon with a stat bar and the speed number on each row."
private const val PRO_SPOKEN = "Preview: two Pokémon with all six base stats and the total on each row."

/**
 * One stacked choice: the live miniature (on its own panel) above its label, a 48 dp minimum tile; when chosen, the selection's
 * ink fill and corner notch (wave 3 item 9: the app's one selected look, never gold).
 */
@Composable
private fun ViewChoice(label: String, sentence: String, preview: String, height: Dp, pro: Boolean, selected: Boolean, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        // One spoken line, the label first: the name, what it means, then what the picture shows.
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.RadioButton; this.selected = selected; contentDescription = "$label. $sentence $preview" },
        shape = PixelShapes.c4, color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = null,
    ) {
        if (selected) SelectedNotch(pick.notch)
        Column(Modifier.fillMaxWidth().padding(Rhythm.block).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ViewMiniature(pro, height)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.pokiType.label)
            }
            Text(sentence, style = MaterialTheme.pokiType.body, color = if (selected) pick.content else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The sample block under [pro] on or off, measured at full width and placed scaled down (origin top-left) by a custom layout,
 * so the tile reserves exactly [height]. No touches, no focus. It is the real density tokens and mode flag, so it stays true
 * to the screens it stands for.
 */
@Composable
internal fun ViewMiniature(pro: Boolean, height: Dp, modifier: Modifier = Modifier) {
    Layout(
        content = { MiniatureContent(pro) }, modifier = modifier.fillMaxWidth().height(height).clipToBounds(),
    ) { measurables, c ->
        // Measured at the full height the tile reserves (scaled back up), so the frame fills it with no gap under it.
        val placeable = measurables.first().measure(Constraints.fixed(wideWidthPx(c.maxWidth, MINIATURE_SCALE), wideWidthPx(c.maxHeight, MINIATURE_SCALE)))
        layout(c.maxWidth, c.maxHeight) {
            placeable.placeWithLayer(0, 0) { scaleX = MINIATURE_SCALE; scaleY = MINIATURE_SCALE; transformOrigin = TransformOrigin(0f, 0f) }
        }
    }
}

@Composable
private fun MiniatureContent(pro: Boolean) =
    CompositionLocalProvider(LocalProMode provides pro, LocalDenseTokens provides if (pro) ProDense else StandardDense) { ViewSampleBlock() }

/** Pixels the full-size sample is measured at, so that after scaling it fills [availablePx]. */
internal fun wideWidthPx(availablePx: Int, scale: Float): Int = (availablePx / scale).roundToInt()

/** Pixels a [contentPx]-tall sample takes once scaled, rounded up so nothing is clipped. */
internal fun miniatureSize(contentPx: Int, scale: Float): Int = ceil(contentPx * scale - 0.001f).toInt() // the epsilon keeps float noise (100 * 0.6f) from adding a pixel

/**
 * Measures both samples at the width the tiles give them and hands [content] the taller scaled height, so the two
 * miniatures line up and neither clips at any text size.
 */
@Composable
private fun SharedMiniatureHeight(content: @Composable (Dp) -> Unit) {
    SubcomposeLayout { c ->
        val innerPx = (c.maxWidth - (Rhythm.block * 2).roundToPx()).coerceAtLeast(0)
        val wide = Constraints.fixedWidth(wideWidthPx(innerPx, MINIATURE_SCALE))
        val tallest = listOf(false, true).maxOf { pro -> subcompose(pro) { MiniatureContent(pro) }.first().measure(wide).height }
        val h = miniatureSize(tallest, MINIATURE_SCALE).toDp()
        val placed = subcompose("content") { content(h) }.map { it.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
        layout(c.maxWidth, placed.maxOfOrNull { it.height } ?: 0) { placed.forEach { it.place(0, 0) } }
    }
}

/** Column widths in sp, so the grid grows with the text: six equal stat columns, then a slightly wider Total. */
internal const val STAT_CELL_SP = 32f
internal const val TOTAL_CELL_SP = 46f
private val STAT_HEADERS = listOf("HP", "Atk", "Def", "SpA", "SpD", "Spe")

/** The seven column widths shared by the header and every row. */
internal fun gridColumnWidths(cell: Float, total: Float, stats: Int = 6): List<Float> = List(stats) { cell } + total

/** Left edge of each column from the grid's left edge: the header and the numbers under it read the same list. */
internal fun gridColumnLefts(widths: List<Float>): List<Float> = widths.runningFold(0f) { x, w -> x + w }.dropLast(1)

/**
 * The sample: rows as tall and as tightly spaced as the live lists are in each mode. Pro is a table: a bold header on a tinted
 * band over seven right-aligned columns, the same widths in every row. The frame fills whatever height it is given and the rows
 * sit centred in it. A type icon stands in for the sprite: pictures are not downloaded during first run, and the icon draws offline.
 */
@Composable
private fun ViewSampleBlock() {
    val dense = LocalDenseTokens.current
    val pro = LocalProMode.current
    val t = MaterialTheme.pokiType
    val widths = gridColumnWidths(STAT_CELL_SP, TOTAL_CELL_SP)
    PixelSurface(Modifier.fillMaxSize(), shape = PixelShapes.c4) {
        Column(
            Modifier.fillMaxWidth().align(Alignment.Center).padding(dense.cardPad),
            verticalArrangement = Arrangement.spacedBy(dense.cardGap, Alignment.CenterVertically),
        ) {
            if (pro) GridRow(
                STAT_HEADERS + "Total", widths, t.bodyLarge.copy(fontWeight = FontWeight.Bold), MaterialTheme.colorScheme.onSurface,
                Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 4.dp),
            )
            VIEW_SAMPLES.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = dense.spriteRowMin), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(dense.listSprite), contentAlignment = Alignment.Center) { TypeIcon(s.type, size = 24.dp) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.name, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        StatBar(s.total / 6, s.total / 6)
                    }
                    if (pro) GridCells((s.stats + s.total).map { "$it" }, widths, t.numberDense, Color.Unspecified)
                    else GridCells(listOf("Speed ${s.speed}"), listOf(SPEED_CELL_SP), t.numberDense, Color.Unspecified)
                }
            }
        }
    }
}

/** Default's one right-hand column: "Speed" and its number in the same fixed width on every row. */
private const val SPEED_CELL_SP = 80f

/** The header row: a spacer for the icon, name and bar, then the same cells the numbers use. */
@Composable
private fun GridRow(cells: List<String>, widths: List<Float>, style: TextStyle, color: Color, modifier: Modifier) =
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        GridCells(cells, widths, style, color)
    }

/**
 * Right-aligned fixed-width cells. A Box aligns the text: Text's own textAlign does nothing with softWrap off. The cells sit in
 * their own gapless Row, so a parent row's spacing never pushes the number columns away from the header columns.
 */
@Composable
private fun GridCells(cells: List<String>, widths: List<Float>, style: TextStyle, color: Color) = Row {
    val density = LocalDensity.current
    cells.forEachIndexed { i, text ->
        Box(Modifier.width(with(density) { widths[i].sp.toDp() }), contentAlignment = Alignment.CenterEnd) {
            Text(text, style = style.copy(fontFeatureSettings = "tnum"), color = color, maxLines = 1, softWrap = false)
        }
    }
}

@Preview(name = "360 x 1.3", widthDp = 360, heightDp = 780, fontScale = 1.3f, showBackground = true)
@Composable private fun ViewChoicePreviewLight() = PokiHelpTheme(darkTheme = false) { ViewChoiceScreen {} }

@Preview(name = "360 x 1.3 dark", widthDp = 360, heightDp = 780, fontScale = 1.3f, showBackground = true, backgroundColor = 0xFF121430)
@Composable private fun ViewChoicePreviewDark() = PokiHelpTheme(darkTheme = true) { ViewChoiceScreen {} }
