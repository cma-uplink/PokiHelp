package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.confidenceOf
import app.pokihelp.core.designsystem.components.ConfidenceDots
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.RiskTag
import app.pokihelp.feature.teams.brainui.ReasonList
import kotlinx.coroutines.delay

internal const val UPDATING = "Updating for your latest log…"

/** The one line the card keeps; the whole note is in the info sheet. */
const val ADVISOR_SHORT = "Ideas, not a simulator: a one-turn guess with a fixed foe model."

/** What the advisor can't do (spec 8.4, PT2 report): one line on the card, all of it behind the info button. */
const val ADVISOR_NOTE = "Ideas, not a simulator: a one-turn guess with a fixed foe model. Each foe stays in, uses its strongest likely move " +
    "on the target it hurts most, and Protects 1 time in 4 when it can. In this model foes never switch or use status moves, " +
    "and most abilities are not counted."

/** The screen's one source line (spec 8.0): the shared compact row, or the Sample tag. */
@Composable
internal fun SourceRow(usage: BestUsagePair?, doubles: Boolean, appRegulation: String) {
    usage?.of(doubles)?.let { BestSourceLine(it, selectedRegulation = appRegulation) }
}

/** Beside the numbers they qualify: what a status does that the engine leaves out. */
@Composable
internal fun StatusWarnings(data: GameData, st: TrackerState) = statusWarnings(data, st.session, st.read).forEach { HonestyNote(it) }

/** Said when there is no usage for the format. */
@Composable
internal fun NoUsageNote(usage: BestUsagePair?, doubles: Boolean) {
    // The file loads just after the app starts: only say there is none once it had time to.
    val waited by produceState(false) { delay(USAGE_WAIT_MS); value = true }
    noUsageNote(usage?.of(doubles), waited)?.let { HonestyNote(it) }
}

private const val USAGE_WAIT_MS = 3_000L

/** Turn ideas (spec 6.4, 8.4): collapsed by default; the advisor's limits are always shown. */
@Composable
internal fun IdeasCard(data: GameData, st: TrackerState, open: Boolean, ideas: IdeasState, onOpen: (Boolean) -> Unit, infoOpen: Boolean = false) {
    var how by rememberSaveable { mutableStateOf(infoOpen) } // infoOpen: for previews
    if (how) PixelBottomSheet({ how = false }, title = "How turn ideas work") {
        // The titled sheet pads only its header; the body lines up under the title, like ActionSheet.
        Text(ADVISOR_NOTE, Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.md), style = MaterialTheme.pokiType.body)
    }
    SectionCard("Turn ideas", trailing = { PixelIconButton(PixelIcons.info, "How turn ideas work", { how = true }) }) {
        Text(ADVISOR_SHORT, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelButton(
            if (open) "Hide ideas" else "Show ideas", { onOpen(!open) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
            icon = if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, shorter = listOf(if (open) "Hide" else "Show"), spokenText = if (open) "Hide turn ideas" else "Show turn ideas",
        )
        if (!open) return@SectionCard
        StatusWarnings(data, st)
        // Ideas for an earlier log are hidden, never shown as advice for this turn.
        if (ideas is IdeasState.Ready && ideas.live.session != st.session || ideas == IdeasState.Closed || ideas == IdeasState.Working) {
            Text(UPDATING, style = MaterialTheme.pokiType.body)
            PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            return@SectionCard
        }
        when (ideas) {
            IdeasState.Closed, IdeasState.Working -> Unit
            IdeasState.Failed -> HonestyNote("Turn ideas are unavailable right now.")
            is IdeasState.Ready -> if (ideas.ideas.isEmpty()) Text("No ideas: none of yours is out.", style = MaterialTheme.pokiType.body)
            else ideas.ideas.forEachIndexed { k, idea ->
                if (k > 0) PixelDivider()
                val at = ideas.live
                val mine = at.mineAt.map { mineName(data, at.session, it) }
                val theirs = at.theirsAt.map { theirName(data, at.session, it) }
                val bench = at.bench.map { mineName(data, at.session, it) }
                Text("${k + 1}. " + actionsLine(data, idea.actions, mine, theirs, bench), style = MaterialTheme.pokiType.cardTitle)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    RiskTag(idea.risk)
                    Text("One of yours faints first: ${pct(idea.lossChance)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ConfidenceDots(confidenceOf(idea.lossChance), showWord = true)
                }
                ReasonList(idea.reasons, max = 3)
            }
        }
    }
}
