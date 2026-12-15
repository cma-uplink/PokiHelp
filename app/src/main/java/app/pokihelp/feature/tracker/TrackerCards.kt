package app.pokihelp.feature.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.RiskTag
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.brainui.ReasonList
import kotlinx.coroutines.delay

internal const val UPDATING = "Updating for your latest log…"

/** What the advisor can't do (spec 8.4, PT2 report): always on screen, collapsed or not. */
const val ADVISOR_NOTE = "Ideas, not a simulator: a one-turn guess with a fixed foe model. Each foe stays in, uses its strongest likely move " +
    "on the target it hurts most, and Protects 1 time in 4 when it can. In this model foes never switch or use status moves, " +
    "and most abilities are not counted."

/** The screen's one source line (spec 8.0): a short row that opens where the percentages come from, or the Sample tag. */
@Composable
internal fun SourceRow(usage: UsageFile?, doubles: Boolean) {
    val (label, text) = usageSource(usage, doubles) ?: return
    if (label == SAMPLE_LABEL) { StatusTag(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL); return }
    var open by rememberSaveable { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { open = true },
        horizontalArrangement = Arrangement.spacedBy(Rhythm.item), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.info, null)
        Text(usageSourceShort(usage, doubles) ?: label, Modifier.weight(1f).semantics { contentDescription = "Source: $text" }, style = MaterialTheme.pokiType.body, color = dim)
        PixelIcon(PixelIcons.chevronRight, null, tint = dim)
    }
    if (open) LogSheetFrame("Where the guesses come from", { open = false }) {
        SourceLine(label, text, usage?.sourceUrl)
        Text("Percentages are how often each set was used in those battles. What you log narrows them.", style = MaterialTheme.pokiType.body)
    }
}

/** Said when there is no usage for the format. */
@Composable
internal fun NoUsageNote(usage: UsageFile?, doubles: Boolean) {
    // The file loads just after the app starts: only say there is none once it had time to.
    val waited by produceState(false) { delay(USAGE_WAIT_MS); value = true }
    noUsageNote(usage, doubles, waited)?.let { HonestyNote(it) }
}

private const val USAGE_WAIT_MS = 3_000L

/** Turn ideas (spec 6.4, 8.4): collapsed by default; the advisor's limits are always shown. */
@Composable
internal fun IdeasCard(data: GameData, st: TrackerState, open: Boolean, ideas: IdeasState, onOpen: (Boolean) -> Unit) {
    SectionCard("Turn ideas", icon = VoxelIcons.tiers) {
        HonestyNote(ADVISOR_NOTE)
        PixelButton(
            if (open) "Hide turn ideas" else "Show turn ideas", { onOpen(!open) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
            icon = if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, shorter = listOf(if (open) "Hide" else "Show"),
        )
        if (!open) return@SectionCard
        burnNote(st.read)?.let { HonestyNote(it) }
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
                if (k > 0) DashedDivider()
                val at = ideas.live
                val mine = at.mineAt.map { mineName(data, at.session, it) }
                val theirs = at.theirsAt.map { theirName(data, at.session, it) }
                val bench = at.bench.map { mineName(data, at.session, it) }
                Text("${k + 1}. " + actionsLine(data, idea.actions, mine, theirs, bench), style = MaterialTheme.pokiType.cardTitle)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    RiskTag(idea.risk)
                    Text("One of yours faints first: ${guess(idea.lossChance)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ReasonList(idea.reasons, max = 3)
            }
        }
    }
}
