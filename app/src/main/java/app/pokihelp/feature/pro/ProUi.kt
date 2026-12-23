package app.pokihelp.feature.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.DeltaText
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.pro.Risk
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.SampleTag
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/** "49.4%" with one decimal; under 0.1% reads "<0.1%". [p] is a share, 0..1. */
fun percentText(p: Double): String = if (p < 0.001) "<0.1%" else String.format(Locale.ROOT, "%.1f%%", p * 100)

/** "Up 3.1", "Down 1.2" or "New"; [delta] in share points (0.031 = 3.1), or ladder places when [places] ("▲ 4"). */
fun trendText(kind: Mover, delta: Double, places: Boolean = false): String = when (kind) {
    Mover.RISING -> if (places) "▲ ${placesText(delta)}" else "Up ${points(delta)}"
    Mover.FALLING -> if (places) "▼ ${placesText(delta)}" else "Down ${points(delta)}"
    Mover.NEW -> "New"
}

/** What TalkBack hears for [trendText]: "up 3.1 points", or "up 4 places" for ladder places. */
fun trendSpoken(kind: Mover, delta: Double, places: Boolean = false): String = when (kind) {
    Mover.RISING -> if (places) "up ${placesText(delta)} ${placesWord(delta)}" else "up ${points(delta)} points"
    Mover.FALLING -> if (places) "down ${placesText(delta)} ${placesWord(delta)}" else "down ${points(delta)} points"
    Mover.NEW -> "new"
}

private fun points(delta: Double) = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(delta) * 100)
private fun placesText(delta: Double) = kotlin.math.abs(delta).roundToLong().toString()
private fun placesWord(delta: Double) = if (kotlin.math.abs(delta).roundToLong() == 1L) "place" else "places"

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "2026-11" -> "Nov 2026"; anything else as it is. */
fun monthText(month: String): String {
    val (y, m) = month.split('-').takeIf { it.size == 2 } ?: return month
    return MONTHS.getOrNull((m.toIntOrNull() ?: 0) - 1)?.let { "$it $y" } ?: month
}

/**
 * A usage file format for @Preview only: previews build their source lines from it with [usageSourceText] and [shortSource],
 * as the app does, so no hard-coded month sits in a shipping file.
 */
internal val PREVIEW_USAGE_FORMAT = UsageFormat("gen9championsvgc2026regmc", "Reg M-C", "2026-11", 1630, 1_063_949, listOf("2026-11"), pokemon = emptyList())

/** "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles". */
fun usageSourceText(label: String, f: UsageFormat): String =
    "$label · ${f.regulation} · ${monthText(f.month)} · ${f.cutoff}+ · ${NumberFormat.getIntegerInstance(Locale.US).format(f.battles)} battles"

/** The source text without its battle count and rating ("Smogon · Reg M-C · Nov 2026"); both stay in the details. */
fun shortSource(source: String): String =
    source.split(" · ").filterNot { it.endsWith(" battles") || RATING.matches(it) }.joinToString(" · ").ifBlank { source }

private val RATING = Regex("""\d+\+""")

/** Who Smogon is and what "1630+" means, for players who have never heard of either. */
fun smogonNote(cutoff: String): String =
    "Smogon is a competitive Pokémon community. Each month it counts online Pokémon Showdown battles. Players rated around $cutoff or higher count the most."

/** The note for a usage [source] line ("Smogon · … · 1630+ · …"), or null for any other source. */
fun sourceNote(source: String): String? {
    val parts = source.split(" · ")
    return if (parts.first() == "Smogon") parts.firstOrNull(RATING::matches)?.let { smogonNote(it.dropLast(1)) } else null
}

/**
 * Where numbers come from (spec 8.0): a [DataSourceLine] with the short source, the details a tap opens and a "Source" link. When
 * the usage is another regulation's than [selectedRegulation], its note leads the line. Sample data ([label] "Sample") shows the
 * Sample tag instead.
 */
@Composable
fun SourceLine(
    label: String, source: String, url: String?, modifier: Modifier = Modifier, dataRegulation: String? = null, selectedRegulation: String? = null,
    format: String? = LocalFormatName.current,
) {
    if (label == SAMPLE_LABEL) { // spec 8.0: the tag instead of the source
        SampleTag(modifier, label = SAMPLE_LABEL) // sample usage, even when the meta teams are real
        return
    }
    DataSourceLine(source, dataRegulation, selectedRegulation, modifier, url, collapsed = shortSource(source), details = listOfNotNull(sourceNote(source)), label = label, format = format)
}

/** A turn idea's risk as icon + word: Low (check, good), Medium (minus, warn), High (warn, bad). */
@Composable
fun RiskTag(risk: Risk, modifier: Modifier = Modifier) = when (risk) {
    Risk.LOW -> StatusBadge(risk.label, PixelIcons.check, StatusTone.GOOD, modifier)
    Risk.MEDIUM -> StatusBadge(risk.label, PixelIcons.minus, StatusTone.WARN, modifier)
    Risk.HIGH -> StatusBadge(risk.label, PixelIcons.warn, StatusTone.BAD, modifier)
}

/** What a tool can't do, in plain words: info glyph and body text, always visible (never collapsed). */
@Composable
fun HonestyNote(text: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        PixelIcon(PixelIcons.info, null, Modifier.padding(top = 4.dp), size = Dense.glyph, tint = c.onSurfaceVariant)
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
    }
}

/** A usage move as "▲ +3.1", "▼ −1.2" or the new mark and "New"; TalkBack hears "up 3.1 points". [places]: a live ladder move, "Up 4". */
@Composable
fun TrendWord(kind: Mover, delta: Double, modifier: Modifier = Modifier, places: Boolean = false) {
    if (places && kind != Mover.NEW) {
        // Ladder places, not share points: the word says so, in the same colours as a share move.
        Text(
            trendText(kind, delta, places = true), modifier.clearAndSetSemantics { contentDescription = trendSpoken(kind, delta, places = true) },
            style = MaterialTheme.pokiType.numberDense, color = if (kind == Mover.RISING) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error,
            maxLines = 1, softWrap = false,
        )
        return
    }
    if (kind != Mover.NEW) { DeltaText(delta * 100, modifier); return } // share points, as the arrow and its colour say them
    Row(
        modifier.clearAndSetSemantics { contentDescription = trendSpoken(kind, delta) },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(ProIcons.newMark, 16.dp, null)
        Text(trendText(kind, delta), style = MaterialTheme.pokiType.numberDense)
    }
}

/** A share as "49.4%" in the table number style. */
@Composable
fun PercentText(p: Double, modifier: Modifier = Modifier) =
    Text(percentText(p), modifier.semantics { contentDescription = percentText(p).removeSuffix("%").replace("<", "under ") + " percent" }, style = MaterialTheme.pokiType.numberDense)

@Composable
private fun ProUiSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    SourceLine("Smogon", usageSourceText("Smogon", PREVIEW_USAGE_FORMAT), "https://www.smogon.com/stats/")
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
