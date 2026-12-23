package app.pokihelp.feature.teams.page

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.scales
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.usageSourceText

/** The Against control's value: "Top 20", or the team's name. */
internal fun foesShort(foes: Foes): String = when (foes) {
    is Foes.Top -> "Top ${foes.ids.size}"
    is Foes.Team -> foes.name
}

/** A source line's three parts: the name, the full text and the link (null when the source has none). */
internal data class SourceParts(val label: String, val source: String, val url: String?)

/** The line under the Against control: the live credit with its link, Smogon's file, or the Sample tag; none for a team. */
internal fun foesSource(foes: Foes): SourceParts? = when {
    foes !is Foes.Top -> null
    foes.updated != null -> SourceParts(BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(foes.updated)), BATTLE_DATA_SITE)
    foes.label == null -> SourceParts(SAMPLE_LABEL, SAMPLE_LABEL, null)
    foes.usage != null -> SourceParts(foes.label, usageSourceText(foes.label, foes.usage), null)
    else -> SourceParts(foes.label, foes.label, null)
}

@Composable
internal fun FoesSource(foes: Foes, modifier: Modifier = Modifier) {
    foesSource(foes)?.let { SourceLine(it.label, it.source, it.url, modifier) }
}

/** The editor's usage source as parts: live data carries the credit and link; Smogon and Sample name themselves. */
internal fun usedSource(live: Boolean, source: String): SourceParts =
    if (live) SourceParts(BATTLE_DATA_NAME, source, BATTLE_DATA_SITE)
    else SourceParts(source.substringBefore(", ").substringBefore(" · "), source, null)

@Composable
internal fun UsageSourceLine(live: Boolean, source: String, modifier: Modifier = Modifier) {
    val p = usedSource(live, source)
    SourceLine(p.label, p.source, p.url, modifier)
}

/** The hero band's KO step for a status tone; neutral has none. */
internal fun toneBand(tone: StatusTone): KoBand? = when (tone) {
    StatusTone.GOOD -> KoBand.SURVIVES
    StatusTone.WARN -> KoBand.TWO_HKO
    StatusTone.BAD -> KoBand.OHKO
    StatusTone.NEUTRAL -> null
}

@Composable
internal fun bandFor(tone: StatusTone): Color =
    toneBand(tone)?.let { MaterialTheme.scales.ko.getValue(it).band } ?: MaterialTheme.colorScheme.outlineVariant

/** The compact header's known height: 4 + 40 + 8 dp of strip and the 49 dp tab row. */
internal val COMPACT_HEADER_ESTIMATE = 101.dp

/** What the shrink gives back: the measured difference, or until the compact height is measured, [fullPx] less the estimate, so the first shrink never guesses 0. */
internal fun savedHeight(fullPx: Int, compactPx: Int, estimatePx: Int): Int =
    if (compactPx in 1 until fullPx) fullPx - compactPx else (fullPx - estimatePx).coerceAtLeast(0)

/** Compact stays until the page is back at the top; full turns compact only when it has scrolled [startPx] and has room left to scroll past the saved height. */
internal fun compactHeader(scroll: Int, maxScroll: Int, wasCompact: Boolean, startPx: Int, savedPx: Int): Boolean =
    if (wasCompact) scroll > 0 else scroll >= startPx && maxScroll >= startPx + savedPx
