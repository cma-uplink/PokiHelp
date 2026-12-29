package app.pokihelp.core.designsystem.components


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.koChanceBand
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText

/** The band that colours a badge: a chance takes [koChanceBand], every other kind its [koBandOf]. */
internal fun koBadgeBand(kind: VerdictKind, hits: Int?): KoBand = if (kind == VerdictKind.CHANCE) koChanceBand(hits) else koBandOf(kind, hits)

private val SURE_KO = setOf(VerdictKind.OHKO, VerdictKind.GUARANTEED)

/** True when the verdict turns into a guaranteed KO (chance 1.0) from another kind; never for the first verdict shown. */
internal fun koBecameSure(previous: VerdictKind?, now: VerdictKind): Boolean =
    previous != null && previous !in SURE_KO && now in SURE_KO

/**
 * How a hit ends, as a badge (0.51): the card fill with the KO colour on its edge and on an 8dp square, then the words, 24dp tall.
 * [text] comes from badgeText() or koWord(). [compact] keeps the words on the caption size where a row is tight. [announceKo]: fire
 * Success when the verdict becomes a guaranteed KO (the live Calc card only). [hits]: how many uses the KO takes, to tell a 2HKO from a
 * 3HKO+ in colour; null counts as two. Colours come from the KO scale.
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
    val colour = MaterialTheme.scales.ko.getValue(koBadgeBand(kind, hits)).band
    Row(
        // The badge swaps at once when the verdict changes: no stamp animation.
        modifier.semantics(mergeDescendants = true) { contentDescription = text }.heightIn(min = 24.dp)
            .pixelSurface(shape = PixelShapes.c2, fill = MaterialTheme.pokiColors.cardFill, borderColor = colour)
            .padding(horizontal = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(colour))
        Text(text, style = if (compact) MaterialTheme.pokiType.caption else MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}
