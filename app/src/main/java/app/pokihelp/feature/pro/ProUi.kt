package app.pokihelp.feature.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.Risk
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.brainui.SampleTag
import java.text.NumberFormat
import java.util.Locale

/** "49.4%" with one decimal; under 0.1% reads "<0.1%". [p] is a share, 0..1. */
fun percentText(p: Double): String = if (p < 0.001) "<0.1%" else String.format(Locale.ROOT, "%.1f%%", p * 100)

/** "Up 3.1", "Down 1.2" or "New"; [delta] in share points (0.031 = 3.1). */
fun trendText(kind: Mover, delta: Double): String = when (kind) {
    Mover.RISING -> "Up ${points(delta)}"
    Mover.FALLING -> "Down ${points(delta)}"
    Mover.NEW -> "New"
}

/** What TalkBack hears for [trendText]: "up 3.1 points". */
fun trendSpoken(kind: Mover, delta: Double): String = when (kind) {
    Mover.RISING -> "up ${points(delta)} points"
    Mover.FALLING -> "down ${points(delta)} points"
    Mover.NEW -> "new"
}

private fun points(delta: Double) = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(delta) * 100)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "2026-11" -> "Nov 2026"; anything else as it is. */
fun monthText(month: String): String {
    val (y, m) = month.split('-').takeIf { it.size == 2 } ?: return month
    return MONTHS.getOrNull((m.toIntOrNull() ?: 0) - 1)?.let { "$it $y" } ?: month
}

/** "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles". */
fun usageSourceText(label: String, f: UsageFormat): String =
    "$label · ${f.regulation} · ${monthText(f.month)} · ${f.cutoff}+ · ${NumberFormat.getIntegerInstance(Locale.US).format(f.battles)} battles"

/**
 * Where numbers come from (spec 8.0): info glyph, [source] text, and a "Source" text button that opens [url]. Sample data
 * ([label] "Sample") shows the Sample tag instead of the link.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceLine(label: String, source: String, url: String?, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    val sample = label == SAMPLE_LABEL
    FlowRow(
        modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (sample) {
            SampleTag() // spec 8.0: the tag instead of the source
            return@FlowRow
        }
        Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
            PixelIcon(PixelIcons.info, null, Modifier.padding(top = 4.dp), size = 12.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(source, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val link = safeLink(url) // https on a known host only
        if (link != null) {
            PixelButton("Source", { runCatching { uri.openUri(link) } }, style = PixelButtonStyle.Secondary, spokenText = "Open the source: $label")
        }
    }
}

/** A turn idea's risk as icon + word: Low (check, good), Medium (minus, warn), High (warn, bad). */
@Composable
fun RiskTag(risk: Risk, modifier: Modifier = Modifier) = when (risk) {
    Risk.LOW -> StatusTag(risk.label, PixelIcons.check, StatusTone.GOOD, modifier)
    Risk.MEDIUM -> StatusTag(risk.label, PixelIcons.minus, StatusTone.WARN, modifier)
    Risk.HIGH -> StatusTag(risk.label, PixelIcons.warn, StatusTone.BAD, modifier)
}

/** What a tool can't do, in plain words: info glyph and body text, always visible (never collapsed). */
@Composable
fun HonestyNote(text: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        PixelIcon(PixelIcons.info, null, Modifier.padding(top = 4.dp), size = 12.dp, tint = c.onSurfaceVariant)
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
    }
}

/** A usage move as glyph + word ("Up 3.1", "Down 1.2", "New"); TalkBack hears "up 3.1 points". */
@Composable
fun TrendWord(kind: Mover, delta: Double, modifier: Modifier = Modifier) {
    val icon = when (kind) { Mover.RISING -> ProIcons.trendUp; Mover.FALLING -> ProIcons.trendDown; Mover.NEW -> ProIcons.newMark }
    Row(
        modifier.clearAndSetSemantics { contentDescription = trendSpoken(kind, delta) },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(icon, 16.dp, null)
        Text(trendText(kind, delta), style = MaterialTheme.pokiType.table14)
    }
}

/** A share as "49.4%" in the table number style. */
@Composable
fun PercentText(p: Double, modifier: Modifier = Modifier) =
    Text(percentText(p), modifier.semantics { contentDescription = percentText(p).removeSuffix("%").replace("<", "under ") + " percent" }, style = MaterialTheme.pokiType.table14)

@Composable
private fun ProUiSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    SourceLine("Smogon", "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles", "https://www.smogon.com/stats/")
    SourceLine(SAMPLE_LABEL, "Sample usage built from the sample teams", null)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { Risk.entries.forEach { RiskTag(it) } }
    HonestyNote("Abilities that change damage are not counted.")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        TrendWord(Mover.RISING, 0.031); TrendWord(Mover.FALLING, -0.012); TrendWord(Mover.NEW, 0.02); PercentText(0.4942)
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun ProUiLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ProUiSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ProUiDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ProUiSamples() } }
