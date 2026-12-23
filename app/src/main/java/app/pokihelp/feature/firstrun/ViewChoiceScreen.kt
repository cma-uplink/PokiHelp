package app.pokihelp.feature.firstrun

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
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** The sample block is drawn at this scale: 0.6 keeps the Pro numbers legible. */
private const val MINIATURE_SCALE = 0.6f

/** Fixed sample rows (base stats of three real Pokémon: HP, Atk, Def, SpA, SpD, Spe), the same in both miniatures. */
internal data class ViewSample(val name: String, val stats: List<Int>) {
    val total get() = stats.sum()
    val speed get() = stats.last()
}

internal val VIEW_SAMPLES = listOf(
    ViewSample("Garchomp", listOf(108, 130, 95, 80, 85, 102)),
    ViewSample("Incineroar", listOf(95, 115, 90, 80, 90, 60)),
    ViewSample("Rillaboom", listOf(100, 125, 90, 60, 70, 85)),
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

private const val DEFAULT_SPOKEN = "Preview: three Pokémon with a stat bar and the speed number on each row."
private const val PRO_SPOKEN = "Preview: three Pokémon with all six base stats and the total on each row."

/** One stacked choice: the live miniature above its label, a 48 dp minimum tile, the ink edge and "Selected" when chosen (never gold). */
@Composable
private fun ViewChoice(label: String, sentence: String, preview: String, height: Dp, pro: Boolean, selected: Boolean, onClick: () -> Unit) {
    PixelSurface(
        // One spoken line, the label first: the name, what it means, then what the picture shows.
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.RadioButton; this.selected = selected; contentDescription = "$label. $sentence $preview" },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(Rhythm.block).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ViewMiniature(pro, height)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.pokiType.label)
                if (selected) Text("Selected", style = MaterialTheme.pokiType.caption)
            }
            Text(sentence, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Box(Modifier.matchParentSize().pixelBorder(width = 2.dp, color = MaterialTheme.colorScheme.onSurface, shape = PixelShapes.c4))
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
        val placeable = measurables.first().measure(Constraints.fixedWidth(wideWidthPx(c.maxWidth, MINIATURE_SCALE)))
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

/** The sample: rows as tall and as tightly spaced as the live lists are in each mode; Pro adds the six numbers and the total. */
@Composable
private fun ViewSampleBlock() {
    val dense = LocalDenseTokens.current
    val pro = LocalProMode.current
    val t = MaterialTheme.pokiType
    PixelSurface(Modifier.fillMaxWidth(), shape = PixelShapes.c4) {
        Column(Modifier.fillMaxWidth().padding(dense.cardPad), verticalArrangement = Arrangement.spacedBy(dense.cardGap)) {
            VIEW_SAMPLES.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = dense.spriteRowMin), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(dense.listSprite).pixelBorder(width = 2.dp, color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c4))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.name, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        StatBar(s.total / 6, s.total / 6)
                    }
                    Text(
                        if (pro) s.stats.joinToString(" ") + " · ${s.total}" else "Speed ${s.speed}",
                        style = t.numberDense, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(name = "360 x 1.3", widthDp = 360, heightDp = 780, fontScale = 1.3f, showBackground = true)
@Composable private fun ViewChoicePreviewLight() = PokiHelpTheme(darkTheme = false) { ViewChoiceScreen {} }

@Preview(name = "360 x 1.3 dark", widthDp = 360, heightDp = 780, fontScale = 1.3f, showBackground = true, backgroundColor = 0xFF121430)
@Composable private fun ViewChoicePreviewDark() = PokiHelpTheme(darkTheme = true) { ViewChoiceScreen {} }
