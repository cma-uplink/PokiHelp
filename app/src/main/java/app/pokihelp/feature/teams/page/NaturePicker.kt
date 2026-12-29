package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.components.natureRowFor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.NatureGrid
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.pro.previewUsageFormat
import app.pokihelp.feature.pro.shortSource
import app.pokihelp.feature.pro.usageSourceText

/**
 * The nature picker (owner 2026-12-29: the game's table, nothing to scroll): the current nature with its real effect for this Pokémon on
 * one line, then [NatureGrid] with the share of the species' sets under a name. A tap picks. [effect] gives the numbers: null where the caller has no Pokémon stats, and then the line says what the nature is for.
 */
@Composable
internal fun SetNatureSheet(current: Nature, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit, onDismiss: () -> Unit) =
    PickerDialog("Choose nature", onDismiss, actions = if (isLowWindow()) ({ ChosenNature(current, remember(current, effect) { effect?.invoke(current) }, null, Modifier.width(260.dp)) }) else null) {
        SetNatureBody(current, usage, effect, onPick)
    }

/** A phone on its side: the table takes the whole height, so the chosen nature's line stands beside the title. */
@Composable
private fun isLowWindow(): Boolean = LocalConfiguration.current.screenHeightDp < 480

@Composable
internal fun ColumnScope.SetNatureBody(current: Nature, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit) {
    val share = remember(usage) { usage?.natures.orEmpty().associate { it.first to it.second } }
    val effects = remember(effect) { if (effect == null) emptyMap() else CHAMPIONS_NATURES.associateWith(effect) }
    val low = isLowWindow()
    BoxWithConstraints(Modifier.weight(1f, fill = false)) {
        val row = if (low) natureRowFor(maxHeight - 4.dp) else 48.dp
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = if (low) 4.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!low) ChosenNature(current, effects[current], share[current])
            NatureGrid(current, onPick, Modifier.tourSpot(TourSpot.NatureTable), share = share, row = row, tight = low) { natureTileSpoken(it, effects[it], share[it]) }
            if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source)
        }
    }
}

/** The nature the slot has now and what it does to this Pokémon: "Modest  SpA 152 → 167 · Atk 102 → 91". */
@Composable
private fun ChosenNature(current: Nature, effect: List<StatDelta>?, share: Double?, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = "Chosen: " + natureTileSpoken(current, effect, share) },
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    Text(current.displayName, style = t.cardTitle, maxLines = 1, softWrap = false)
    FitText(natureEffectLine(current, effect), t.numberDense, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Gap between the name and each stat, and an arrow's size and its gap to the word: [natureChangeDp] measures with these. */
internal const val NATURE_GAP_DP = 8f
internal const val NATURE_ARROW_DP = 80f / 7
internal const val NATURE_ARROW_GAP_DP = 6f

/** Width, in dp, the stat change takes after the name, from the two stat words' widths: two gaps, two arrows and their gaps. */
internal fun natureChangeDp(plusWordDp: Float, minusWordDp: Float): Float =
    2 * (NATURE_GAP_DP + NATURE_ARROW_DP + NATURE_ARROW_GAP_DP) + plusWordDp + minusWordDp

/**
 * "▲Spe ▼Atk" (no brackets): each arrow 6 dp before its word, the raised stat in the success colour and the
 * lowered one in the error colour ([tint] instead, on a selected row); nothing for a neutral nature. The picker rows and every
 * nature field draw it, so the arrows never sit on the letters. Place it in a Row spaced [NATURE_GAP_DP] after the name.
 */
@Composable
internal fun NatureChange(n: Nature, style: TextStyle, tint: Color? = null) {
    val plus = n.plus ?: return
    val minus = n.minus!!
    ArrowStat(Glyphs.raise, plus.short, tint ?: MaterialTheme.pokiColors.success, style)
    ArrowStat(Glyphs.lower, minus.short, tint ?: MaterialTheme.colorScheme.error, style)
}

@Composable
private fun ArrowStat(arrow: Glyph, word: String, colour: Color, style: TextStyle) =
    Row(horizontalArrangement = Arrangement.spacedBy(NATURE_ARROW_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(arrow, tint = colour, scale = NATURE_ARROW_DP / arrow.width)
        Text(word, style = style, color = colour, maxLines = 1, softWrap = false)
    }

@Composable
internal fun NaturePickerPreview(dark: Boolean) = PickerDialogPreview("Choose nature", dark) {
    run {
        val usage = SlotUsage(
            emptyList(), emptyList(), emptyList(), listOf(Nature.JOLLY to 0.52, Nature.ADAMANT to 0.31), emptyList(), live = false,
            source = shortSource(usageSourceText("Smogon", previewUsageFormat)), pairingGuessed = false,
        )
        // Garchomp with 32 Atk and 32 Spe SP: Jolly reads "Spe 154 → 169 · SpA 100 → 90".
        val base = Stats(108, 130, 95, 80, 85, 102)
        val sp = Stats(2, 32, 0, 0, 0, 32)
        SetNatureBody(Nature.JOLLY, usage, { natureEffect(base, sp, it, 32) }, {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f) @Composable private fun NaturePickerSmall() = NaturePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun NaturePickerSmallDark() = NaturePickerPreview(true)
