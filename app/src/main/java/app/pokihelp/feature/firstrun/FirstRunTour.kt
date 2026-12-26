package app.pokihelp.feature.firstrun

import androidx.compose.foundation.background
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
import app.pokihelp.core.designsystem.components.PixelDialog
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
 * system back all close it for good; Settings › Show tour again brings it back. Nothing shows while the flag loads.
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
    if (!show) return
    val close = { closed = true; scope.launch { prefs.setTourSeen(true) }; Unit }
    PixelDialog(close, dismissOnOutside = false) {
        TourCardContent(index, onNext = { if (index >= TOUR_CARDS.lastIndex) close() else index++ }, onSkip = close)
    }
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
