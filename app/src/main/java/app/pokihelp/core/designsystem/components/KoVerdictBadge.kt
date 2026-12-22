package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.scaledBy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.koChanceBand
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/** The band that colours a badge: a chance takes [koChanceBand], every other kind its [koBandOf]. */
internal fun koBadgeBand(kind: VerdictKind, hits: Int?): KoBand = if (kind == VerdictKind.CHANCE) koChanceBand(hits) else koBandOf(kind, hits)

private val SURE_KO = setOf(VerdictKind.OHKO, VerdictKind.GUARANTEED)

/** True when the verdict turns into a guaranteed KO (chance 1.0) from another kind; never for the first verdict shown. */
internal fun koBecameSure(previous: VerdictKind?, now: VerdictKind): Boolean =
    previous != null && previous !in SURE_KO && now in SURE_KO

/**
 * Flat c2 badge: red OHKO + warn, amber nHKO + clock, green Safe + shield; a % chance is a card with the band on border and glyph (handoff §1). Text from badgeText(). [compact]: 12sp label,
 * slim padding (summary cards). [announceKo]: fire Success when the verdict becomes a guaranteed KO (the live Calc card only).
 * [hits]: how many uses the KO takes, to tell a 2HKO from a 3HKO+ in colour; null counts as two. Colours come from the KO scale.
 */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier, compact: Boolean = false, announceKo: Boolean = false, hits: Int? = null) {
    if (announceKo) {
        val fire = rememberFeedback()
        val last = remember { mutableStateOf<VerdictKind?>(null) }
        // Keyed on the verdict the user's last edit produced; the first verdict only primes [last].
        LaunchedEffect(kind) {
            if (koBecameSure(last.value, kind)) fire(Feedback.Success)
            last.value = kind
        }
    }
    val c = MaterialTheme.colorScheme
    // A chance is a quiet card with the band's colour on the border and glyph only; a sure KO or Safe fills with the band.
    val chance = kind == VerdictKind.CHANCE
    val band = koBadgeBand(kind, hits)
    val step = MaterialTheme.scales.ko.getValue(band)
    val bg = if (chance) MaterialTheme.pokiColors.cardFill else step.fill
    val fg = if (chance) c.onSurface else step.ink
    val edge = if (chance) step.band else c.outline
    val icon = when (band) {
        KoBand.OHKO -> PixelIcons.warn
        KoBand.TWO_HKO, KoBand.THREE_PLUS -> PixelIcons.clock
        KoBand.SURVIVES -> PixelIcons.shield
    }
    Row(
        // The badge swaps at once when the verdict changes: no stamp animation.
        modifier.semantics(mergeDescendants = true) { contentDescription = text }.heightIn(min = if (compact) 24.dp else 28.dp)
            .pixelSurface(shape = PixelShapes.c2, fill = bg, borderColor = edge)
            .padding(horizontal = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
    ) {
        PixelImage(icon, 16.dp, null, tint = if (chance) step.band else fg)
        Text(text.uppercase(), style = MaterialTheme.pokiType.label.let { if (compact) it.scaledBy(12f / LabelSp) else it }, color = fg, maxLines = 1)
    }
}

@Composable
internal fun BadgeSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    KoVerdictBadge(badgeText(KoResult(1, 1.0)), VerdictKind.OHKO)
    KoVerdictBadge(badgeText(KoResult(2, 1.0)), VerdictKind.GUARANTEED)
    KoVerdictBadge(badgeText(KoResult(3, 1.0)), VerdictKind.GUARANTEED, hits = 3)
    KoVerdictBadge(badgeText(KoResult(2, 0.078125)), VerdictKind.CHANCE)
    KoVerdictBadge(badgeText(null), VerdictKind.SURVIVES)
}

@Preview(showBackground = true) @Composable private fun BadgeLight() = PokiHelpTheme(darkTheme = false) { Surface { BadgeSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun BadgeDark() = PokiHelpTheme(darkTheme = true) { Surface { BadgeSamples() } }
