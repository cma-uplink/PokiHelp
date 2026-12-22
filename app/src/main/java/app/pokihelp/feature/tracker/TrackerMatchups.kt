package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.components.ConfidenceDots
import app.pokihelp.core.designsystem.Confidence
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.live.TOP_SETS
import app.pokihelp.core.domain.pro.myForm
import app.pokihelp.core.domain.pro.topGuess
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.CHARGES_FIRST
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import kotlin.math.roundToInt



internal fun mineName(data: GameData, s: TrackerSession, i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
internal fun theirName(data: GameData, s: TrackerSession, j: Int?) = j?.let { name(data, s.oppPreview[it]) } ?: "?"

/** One matchup in a saveable number. */
private val LiveMatchup.key: Int get() = mine * 10 + theirs

/** HP left in percent, mine then theirs: what each side's hit has to get through. */
private fun hpPercents(live: LiveState, mu: LiveMatchup): Pair<Double, Double> =
    (live.view.mine.getOrNull(mu.mine)?.let { it.hp * 100.0 / it.maxHp } ?: 100.0) to (live.view.theirs.getOrNull(mu.theirs)?.hpPercent ?: 100.0)

/** The two Pokémon as they look now, mine first: Mega forms once they evolved. */
internal fun pairForms(data: GameData, live: LiveState, mu: LiveMatchup): Pair<Species?, Species?> {
    val mine = live.view.mine.getOrNull(mu.mine)?.let { myForm(data, it) }
    val theirs = live.view.theirs.getOrNull(mu.theirs)?.let { t -> data.speciesById[if (t.state.mega) t.belief.topGuess().formId else t.speciesId] }
    return mine to theirs
}

/** Live calcs (spec 6.2, 8.4): both best hits for every pair, one full-width row each. Open by default. */
@Composable
internal fun LiveCard(data: GameData, st: TrackerState, live: LiveState?, usage: BestUsagePair?, width: Dp, asList: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    LiveSection(data, st, live, usage, width, asList)
    // Always there, closed or not (the tiles and turn ideas show percents too), and never inside the card.
    SourceRow(usage, st.session.doubles, data.regulation)
}

@Composable
private fun LiveSection(data: GameData, st: TrackerState, live: LiveState?, usage: BestUsagePair?, width: Dp, asList: Boolean) {
    var open by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val t = MaterialTheme.pokiType
    val error = st.error || live?.error == true
    val ms = live?.matchups?.takeIf { !error }?.sortedWith(compareBy({ it.mine }, { it.theirs })).orEmpty()
    val toggle = { open = !open }
    // width and asList stay in the signature for the caller: one row per pair fits every width.
    SectionCard("Live calcs", trailing = {
        PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide live calcs" else "Show live calcs", toggle)
    }) {
        if (error) HonestyNote(ENGINE_ERROR)
        else if (open) {
            NoUsageNote(usage, st.session.doubles)
            StatusWarnings(data, st)
            when {
                live?.matchups == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
                ms.isEmpty() -> Text("Nothing to compare: one side has no Pokémon out.", style = t.body)
                else -> {
                    // Worked out for an earlier log: dimmed until the new numbers arrive. Names always come from the same moment as the numbers.
                    val stale = live.session != st.session
                    Box { // the tag sits on the dimmed numbers, so logging never moves the screen
                        Column(Modifier.alpha(if (stale) 0.45f else 1f)) {
                            ms.forEachIndexed { i, mu -> LiveCalcRow(data, live, mu, stale, i == ms.lastIndex) { shown = mu.key } }
                        }
                        if (stale) StatusBadge("Updating", PixelIcons.clock, StatusTone.NEUTRAL, Modifier.align(Alignment.Center))
                    }
                    ms.firstOrNull { it.key == shown }?.let { MatchupSheet(data, live, it, stale) { shown = null } }
                }
            }
        }
    }
}

private const val YOU_HIT = "You hit"
internal const val CHARGES = CHARGES_FIRST

internal fun pairSpoken(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean): String {
    val (me, them) = pairForms(data, live, mu)
    val first = firstRead(mu.theyFirstChance)
    return (if (stale) "Updating. " else "") + "Your ${me?.name ?: "?"} and their ${them?.name ?: "?"}. " +
        "${hitSpoken(data, YOU_HIT, mu.myBest)} ${hitSpoken(data, "They hit", mu.theirBest)} ${first.who}: ${first.percent}" +
        (if (first.word.isEmpty()) "" else ", ${first.word}") + ". Open the numbers"
}

/** One pair's numbers in full, both ways, and who moves first. */
@Composable
private fun MatchupSheet(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, onDismiss: () -> Unit) {
    val (me, them) = pairForms(data, live, mu)
    LogSheetFrame("${me?.name ?: "?"} vs ${them?.name ?: "?"}", onDismiss) {
        if (stale) Text(UPDATING, style = MaterialTheme.pokiType.body)
        listOf("Your best hit" to mu.myBest, "Their best hit" to mu.theirBest).forEach { (title, h) ->
            SubHeading(title)
            if (h == null) Text("No damaging move known.", style = MaterialTheme.pokiType.body)
            else {
                FactRow(moveName(data, h.moveId), "${pct(h.accuracy)} accuracy")
                if (h.charges) FactRow("Charges first", "hits next turn")
                FactRow("Damage, likeliest set", "${h.likelyMin.roundToInt()}-${h.likelyMax.roundToInt()}%")
                FactRow("Damage, $TOP_SETS likeliest sets", "${h.min.roundToInt()}-${h.max.roundToInt()}%")
                FactRow("KO chance this hit", koWords(h))
                FactRow("Hits to KO", hitsText(h))
            }
        }
        SubHeading("Who moves first")
        firstRead(mu.theyFirstChance).let { FactRow(it.who, it.percent, confidence = it.confidence) }
        HonestyNote("If both use the moves above; it counts every set they might run.")
        HonestyNote(
            "Damage and KO chance come from their $TOP_SETS likeliest sets" + (mu.theirBest ?: mu.myBest)?.share?.takeIf { it < 0.95 }?.let { ", about ${pct(it)} of what they might run" }.orEmpty() +
                ". Hits to KO use the likeliest one and count Multiscale or a resist berry only once; misses and healing are left out.",
        )
    }
}
