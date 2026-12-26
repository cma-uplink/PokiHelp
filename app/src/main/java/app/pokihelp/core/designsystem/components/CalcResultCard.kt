package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText

/**
 * The app's one HP bar (wave 3, item 12: the calc's result card, its pinned verdict and the team Damage tab all draw this; fixed
 * colours, handoff §1): the "HP" tag ([tag]), ink border, dark track, HP left up to [hpLeft], 2dp hatch stripes up to [rollEnd]
 * (the roll range), and a tick at 50% when Sitrus is held. Fractions of max HP, 0..1. HP left above zero keeps at least a 2dp
 * sliver, so 1 HP of a big pool (Sturdy, a Sash) still shows.
 */
@Composable
fun HpBar(
    hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, contentDescription: String, modifier: Modifier = Modifier,
    height: Dp = 20.dp, tag: Boolean = true,
) {
    Row(modifier.fillMaxWidth().semantics { this.contentDescription = contentDescription }, verticalAlignment = Alignment.CenterVertically) {
        // The tag grows with large text rather than clipping its word; the bar keeps its height.
        if (tag) Box(Modifier.heightIn(min = height).background(HpBarColors.Ink).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text("HP", style = MaterialTheme.pokiType.label, color = HpBarColors.RollA, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.weight(1f).height(height)) {
            val b = kotlin.math.round(PixelLines.outline.toPx()).coerceAtLeast(1f)
            drawRect(HpBarColors.Ink)
            val l = b; val t = b; val w = size.width - 2 * b; val h = size.height - 2 * b
            drawRect(HpBarColors.Track, Offset(l, t), Size(w, h))
            val x0 = if (hpLeft > 0f) maxOf(w * hpLeft.coerceIn(0f, 1f), kotlin.math.round(2.dp.toPx())).coerceAtMost(w) else 0f
            val x1 = maxOf(w * rollEnd.coerceIn(0f, 1f), x0)
            drawRect(HpBarColors.HpLeft, Offset(l, t), Size(x0, h))
            clipRect(left = l + x0, top = t, right = l + x1, bottom = t + h) {
                val stripe = kotlin.math.round(2.dp.toPx())
                var x = l + x0; var i = 0
                while (x < l + x1) { drawRect(if (i % 2 == 0) HpBarColors.RollA else HpBarColors.RollB, Offset(x, t), Size(stripe, h)); x += stripe; i++ }
            }
            if (sitrusTick) {
                val tick = kotlin.math.round(2.dp.toPx())
                drawRect(HpBarColors.Ink, Offset(l + w / 2 - tick / 2, 0f), Size(tick, size.height))
            }
        }
    }
}

/** Calc result hero card (flat, KO-coloured leading band): label headline, verdict badge, JetBrains Mono hero %, JetBrains Mono rolls line, HP bar, legend. */
@Composable
fun CalcResultCard(
    headline: String, badge: String, kind: VerdictKind, percent: String, percentDescription: String,
    rollsLine: String, hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, hpDescription: String,
    modifier: Modifier = Modifier, hits: Int? = null, footer: @Composable ColumnScope.() -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    // Band colour is the KO scale step for the verdict, the same mapping the badge uses.
    val band = MaterialTheme.scales.ko.getValue(koBandOf(kind, hits)).band
    PixelCard(modifier, kind = CardKind.Hero, band = band) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(headline, Modifier.weight(1f).semantics { heading(); contentDescription = headline }, style = t.label, color = c.onSurface)
            KoVerdictBadge(badge, kind, hits = hits)
        }
        Text(percent, Modifier.semantics { contentDescription = percentDescription }, style = t.numberHero, color = c.onSurface)
        Text(rollsLine, style = t.numberDense, color = c.onSurface)
        HpBar(hpLeft, rollEnd, sitrusTick, hpDescription)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendSwatch(HpBarColors.HpLeft, "HP left")
            LegendSwatch(HpBarColors.RollA, "Roll range")
        }
        footer()
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(12.dp).background(HpBarColors.Ink).padding(2.dp).background(color))
    Text(label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun CalcResultSamples() = Column(Modifier.padding(16.dp)) {
    // Handoff §4/§5 example: 94–112 of 202 HP, 7.8% chance to 2HKO with Sitrus.
    CalcResultCard(
        headline = "Earthquake → Incineroar", badge = badgeText(KoResult(2, 0.078125)), kind = VerdictKind.CHANCE,
        percent = "46.5–55.4%", percentDescription = "46.5 to 55.4% of HP", rollsLine = "94–112 of 202 HP · 16 rolls",
        hpLeft = 1f - 112f / 202f, rollEnd = 1f - 94f / 202f, sitrusTick = true, hpDescription = "HP left after the hit: 44.6% to 53.5%",
    )
}

@Preview(showBackground = true) @Composable private fun ResultLight() = PokiHelpTheme(darkTheme = false) { Surface { CalcResultSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ResultDark() = PokiHelpTheme(darkTheme = true) { Surface { CalcResultSamples() } }
