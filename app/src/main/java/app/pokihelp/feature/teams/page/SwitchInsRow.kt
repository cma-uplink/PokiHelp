package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.SWITCH_LOOP_LINES
import app.pokihelp.core.domain.brain.SwitchInReport
import app.pokihelp.core.domain.brain.ThreatSwitchIns
import app.pokihelp.core.domain.brain.spreadSynergyLine
import app.pokihelp.core.domain.brain.switchInsSummary
import app.pokihelp.core.domain.brain.switchLoopDetail
import app.pokihelp.core.domain.brain.switchLoopLine
import app.pokihelp.core.domain.brain.switchLoops
import app.pokihelp.core.domain.brain.switchThreatLines
import app.pokihelp.core.domain.brain.threatSwitchHeader
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.brainui.ExpandHeader

/** The row's name, as the Summary's other checks (Defense, Offense, Threats). */
internal const val SWITCH_INS = "Switch-ins"

/** Threats with an attack that has no switch-in or cover. */
internal fun switchInsOpen(r: SwitchInReport): Int = r.threatsTotal - r.threatsCovered

/** The row's fixed words, as Defense's: "Covered", then "1 open", "2 open" (Watch) and "3+ open" (Problem). */
internal fun switchInsWord(r: SwitchInReport): String = when (val open = switchInsOpen(r)) {
    0 -> "Covered"
    1, 2 -> "$open open"
    else -> "3+ open"
}

internal fun switchInsTone(r: SwitchInReport): StatusTone = when (switchInsOpen(r)) {
    0 -> StatusTone.GOOD
    1, 2 -> StatusTone.WARN
    else -> StatusTone.BAD
}

/** A threat's glyph: covered (check), partly covered (!), nothing switches in (triangle). */
internal fun threatSwitchTone(t: ThreatSwitchIns): StatusTone = when {
    t.covered -> StatusTone.GOOD
    t.cases.any { it.covered } -> StatusTone.WARN
    else -> StatusTone.BAD
}

/**
 * "Switch-ins" (pivot spec §4): one compact row in the Summary's check style, the name over "N of M threats covered", the status badge
 * (✓ / ! / ▲) and a ▾. Open, one ▾ row per threat, the uncovered ones first and open, each with its switch-in lines in battle terms;
 * the covered threats fold into one "N threats covered" row; our own spread moves over floating partners close the list.
 * [startOpen]: the row starts open (screenshots); [startAllOpen]: every threat too.
 */
@Composable
internal fun SwitchInsRow(report: SwitchInReport, data: GameData, modifier: Modifier = Modifier, startOpen: Boolean = false, startAllOpen: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var coveredOpen by rememberSaveable { mutableStateOf(startAllOpen) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val t = MaterialTheme.pokiType
    val groups = report.byThreat
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide switch-ins" else "Show switch-ins") { open = !open }
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(SWITCH_INS, style = t.body.copy(fontWeight = FontWeight.SemiBold))
                OneLineText(switchInsSummary(report), style = t.body, color = muted)
            }
            StatusBadge(switchInsWord(report), switchInsTone(report))
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        if (!open) return@Column
        val (covered, uncovered) = groups.partition { it.covered }
        uncovered.forEach { g ->
            PixelDivider()
            ThreatRow(g, data, startOpen = true)
        }
        if (covered.isNotEmpty()) {
            PixelDivider()
            ExpandHeader("${covered.size} threats covered", null, coveredOpen, inline = true) { coveredOpen = !coveredOpen }
            if (coveredOpen) covered.forEach { g ->
                PixelDivider()
                ThreatRow(g, data, startOpen = startAllOpen)
            }
        }
        // Switch loops (guided spec G2): one line per pair that switches into each other's threats.
        val loops = switchLoops(report).take(SWITCH_LOOP_LINES)
        if (loops.isNotEmpty()) {
            PixelDivider()
            Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                loops.forEach { l ->
                    Text(switchLoopLine(l), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                    Text(switchLoopDetail(data, l), style = t.body, color = muted)
                }
            }
        }
        val synergies = report.synergies.filter { s -> s.immune.isNotEmpty() }
        if (synergies.isNotEmpty()) {
            PixelDivider()
            Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                synergies.forEach { Text(spreadSynergyLine(data, it), style = t.body, color = muted) }
            }
        }
    }
}

/** One threat: its glyph and "Garchomp: 1 of 2 attacks covered", a ▾ that opens its switch-in lines (muted, one per line). */
@Composable
private fun ThreatRow(g: ThreatSwitchIns, data: GameData, startOpen: Boolean) {
    var open by rememberSaveable(g.threat.member.slot) { mutableStateOf(startOpen) }
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide lines" else "Show lines") { open = !open },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusMark(threatSwitchTone(g))
            OneLineText(threatSwitchHeader(g), Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        if (open) Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            switchThreatLines(data, g).forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
