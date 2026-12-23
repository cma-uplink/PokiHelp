package app.pokihelp.feature.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.unit.dp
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

/** One miniature: the sample block drawn at 0.5 and clipped to this height, so both choices line up. */
private val MINIATURE_HEIGHT = 108.dp
private const val MINIATURE_SCALE = 0.5f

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
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ViewChoice("Default", "Clean screens, the key numbers.", false, !pro) { pro = false }
            ViewChoice("Pro", "Denser screens with more numbers.", true, pro) { pro = true }
        }
        Text("You can change this in Settings any time.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelButton("Continue", choose, Modifier.fillMaxWidth())
    }
}

/** One stacked choice: the live miniature above its label, a 48 dp minimum tile, the ink edge and "Selected" when chosen (never gold). */
@Composable
private fun ViewChoice(label: String, sentence: String, pro: Boolean, selected: Boolean, onClick: () -> Unit) {
    PixelSurface(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.RadioButton; this.selected = selected },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(Rhythm.block), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ViewMiniature(pro)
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
 * The sample block under [pro] on or off, drawn wide and scaled down with graphicsLayer: no touches, no focus, one spoken
 * description. It is the real density tokens and mode flag, so it stays true to the screens it stands for.
 */
@Composable
internal fun ViewMiniature(pro: Boolean, modifier: Modifier = Modifier) {
    val spoken = if (pro) "Preview of the Pro view: three Pokémon with all six base stats and the total on each row."
    else "Preview of the Default view: three Pokémon with a stat bar and the speed number on each row."
    BoxWithConstraints(modifier.fillMaxWidth().height(MINIATURE_HEIGHT).clipToBounds().clearAndSetSemantics { contentDescription = spoken }) {
        Box(
            Modifier.requiredWidth(maxWidth / MINIATURE_SCALE).wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer { scaleX = MINIATURE_SCALE; scaleY = MINIATURE_SCALE; transformOrigin = TransformOrigin(0f, 0f) },
        ) {
            CompositionLocalProvider(LocalProMode provides pro, LocalDenseTokens provides if (pro) ProDense else StandardDense) { ViewSampleBlock() }
        }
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
