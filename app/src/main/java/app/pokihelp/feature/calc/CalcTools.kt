package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.ui.Routes

/** The three tabs that stay on this screen; Stat tiers and Counters moved into the Pro tools sheet (C2). */
// "Reverse", not "Reverse calc": the three choices must fit beside the Pro tools button on a phone.
enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Reverse"), SAVED("Saved") }

enum class ProToolTarget { STAT_TIERS, COUNTERS, OPTIMIZER, VS_META, KO_ODDS }

internal data class ProToolRow(val label: String, val detail: String, val icon: IconMeaning, val target: ProToolTarget)

/** Stat tiers and Counters always; the three prep tools only when [prepReady]. Order and wording are the design's. */
internal fun proToolRows(prepReady: Boolean): List<ProToolRow> = buildList {
    add(ProToolRow("Stat tiers", "Who outspeeds whom", IconMeaning.StatTiers, ProToolTarget.STAT_TIERS))
    add(ProToolRow("Counters", "Who beats a Pokémon", IconMeaning.Counters, ProToolTarget.COUNTERS))
    if (prepReady) {
        add(ProToolRow("Optimize SP", "Stat Points that meet your goals", IconMeaning.Optimizer, ProToolTarget.OPTIMIZER))
        add(ProToolRow("Vs the meta", "This attacker against the top threats", IconMeaning.VsMeta, ProToolTarget.VS_META))
        add(ProToolRow("KO odds", "KO chances over two turns", IconMeaning.KoOdds, ProToolTarget.KO_ODDS))
    }
}

/** True when the segmented control and the labelled Pro tools button share one row; else the button is an icon tile (Q34). */
internal fun toolsRowFits(availableDp: Float, segmentNeedDp: Float, proLabelDp: Float, gapDp: Float = 8f): Boolean =
    segmentNeedDp + gapDp + proLabelDp <= availableDp

private fun proToolsSpoken(prepReady: Boolean) =
    if (prepReady) "Pro tools: stat tiers, counters, optimize, vs the meta, KO odds" else "Pro tools: stat tiers, counters"

@Composable
internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit, onProTools: () -> Unit, prepReady: Boolean = true) {
    HelpInTopBar(helpFor(selected)) // the top bar's "?"
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // As drawn: the segments use the pixel tag, the Pro tools button the label.
    val segment = MaterialTheme.pokiType.tag
    val button = MaterialTheme.pokiType.label
    val padH = narrowPad(14.dp, 10.dp)
    val spoken = proToolsSpoken(prepReady)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = screenPadding())) {
        val availableDp = with(density) { constraints.maxWidth.toDp().value }
        val group = labelsFitPixel(CalcTool.entries.map { it.label }) // the segments share one face
        val widest = CalcTool.entries.maxOf { with(density) { measurer.measure(it.label, segment.forLabel(it.label, group), maxLines = 1).size.width.toDp().value } }
        val proText = with(density) { measurer.measure("Pro tools", button.forLabel("Pro tools"), maxLines = 1).size.width.toDp().value }
        val segmentNeed = (widest + 8f) * CalcTool.entries.size + 8f
        val proNeed = proText + 20f + 8f + 2 * padH.value
        val labelled = toolsRowFits(availableDp, segmentNeed, proNeed)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SegmentedControl(CalcTool.entries.map { it.label }, selected.ordinal, { onSelect(CalcTool.entries[it]) }, Modifier.weight(1f), allowStack = false)
            if (labelled) PixelButton(
                "Pro tools", onProTools, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.AllTools), spokenText = spoken,
            ) else PixelSurface(
                Modifier.size(48.dp).semantics { contentDescription = spoken }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
                shadow = 2.dp, onClick = onProTools, role = Role.Button,
            ) { AppIcon(IconMeaning.AllTools, null, Modifier.align(Alignment.Center), AppIconSize.tile) }
        }
    }
}

@Composable
internal fun ProToolsSheet(prepReady: Boolean, onPick: (ProToolTarget) -> Unit, onDismiss: () -> Unit) {
    ActionSheet(
        "Pro tools",
        proToolRows(prepReady).map { row ->
            SheetAction(row.label, appIconVector(row.icon), row.detail, null, opensList = true) { onPick(row.target) }
        },
        onDismiss,
    )
}

/** Routing keeps today's paths (Q26 a). */
internal fun routeProTool(
    target: ProToolTarget, onSpeedTiers: () -> Unit, onCounters: () -> Unit, onOpenTool: (String) -> Unit,
) = when (target) {
    ProToolTarget.STAT_TIERS -> onSpeedTiers()
    ProToolTarget.COUNTERS -> onCounters()
    ProToolTarget.OPTIMIZER -> onOpenTool(Routes.optimizer())
    ProToolTarget.VS_META -> onOpenTool(Routes.massCalc())
    ProToolTarget.KO_ODDS -> onOpenTool(Routes.KO_ODDS)
}
