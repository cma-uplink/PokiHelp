package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.tourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.Routes

/** The three tabs that stay on this screen; Stat tiers and Counters moved into the Pro tools sheet (C2). */
// The reverse calc is named after its two questions: what it takes to survive a hit, or to knock the target out.
enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Survive / KO"), SAVED("Saved") }

enum class ProToolTarget { STAT_TIERS, COUNTERS, OPTIMIZER, VS_META, KO_ODDS }

internal data class ProToolRow(val label: String, val detail: String, val icon: IconMeaning, val target: ProToolTarget)

/** Stat tiers and Counters always; the three prep tools only when [prepReady]. Order and wording are the design's. */
internal fun proToolRows(prepReady: Boolean): List<ProToolRow> = buildList {
    add(ProToolRow("Stat tiers", "Compare Speed and other stats", IconMeaning.StatTiers, ProToolTarget.STAT_TIERS))
    add(ProToolRow("Counters", "Who beats this set", IconMeaning.Counters, ProToolTarget.COUNTERS))
    if (prepReady) {
        add(ProToolRow("Style and goals", "A set for your attacker", IconMeaning.Optimizer, ProToolTarget.OPTIMIZER))
        add(ProToolRow("Vs the meta", "Test against the top 20", IconMeaning.VsMeta, ProToolTarget.VS_META))
        add(ProToolRow("KO odds", "Add hits over two turns", IconMeaning.KoOdds, ProToolTarget.KO_ODDS))
    }
}

private fun proToolsSpoken(prepReady: Boolean) =
    if (prepReady) "Pro tools: stat tiers, counters, style and goals, vs the meta, KO odds" else "Pro tools: stat tiers, counters"

/** The three tabs and Pro tools (C1), 48dp high; with large text Pro tools is its picture alone. */
@Composable
internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit, onProTools: () -> Unit, modifier: Modifier = Modifier, prepReady: Boolean = true) {
    HelpInTopBar(helpFor(selected)) // the top bar's "?"
    val spoken = proToolsSpoken(prepReady)
    val labelled = !isLargeText() && !LocalNarrowWindow.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SegmentedControl(CalcTool.entries.map { it.label }, selected.ordinal, { onSelect(CalcTool.entries[it]) }, Modifier.weight(1f).tourSpot(TourSpot.CalcReverse), allowStack = false)
        PixelSurface(
            Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
            shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, onClick = onProTools, role = Role.Button,
        ) {
            Row(
                Modifier.align(Alignment.Center).padding(horizontal = if (labelled) 10.dp else 0.dp).clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(IconMeaning.AllTools, null, size = TOOLS_ICON)
                if (labelled) Text("Pro tools", style = MaterialTheme.pokiType.label, maxLines = 1, softWrap = false)
            }
        }
    }
}
private val TOOLS_ICON = 18.dp

@Composable
internal fun ProToolsSheet(prepReady: Boolean, onPick: (ProToolTarget) -> Unit, onDismiss: () -> Unit) {
    ActionSheet(
        "Pro tools",
        proToolRows(prepReady).map { row ->
            SheetAction(row.label, appIconVector(row.icon), row.detail, null, opensList = true) { onPick(row.target) }
        },
        divided = true, onDismiss = onDismiss,
    )
}

/** Routing keeps today's paths (Q26 a). */
internal fun routeProTool(
    target: ProToolTarget, onSpeedTiers: () -> Unit, onCounters: () -> Unit, onOpenTool: (String) -> Unit, onGoals: () -> Unit,
) = when (target) {
    ProToolTarget.STAT_TIERS -> onSpeedTiers()
    ProToolTarget.COUNTERS -> onCounters()
    ProToolTarget.OPTIMIZER -> onGoals()
    ProToolTarget.VS_META -> onOpenTool(Routes.massCalc())
    ProToolTarget.KO_ODDS -> onOpenTool(Routes.KO_ODDS)
}
