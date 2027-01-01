package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.SWITCH_LOOP_LINES
import app.pokihelp.core.domain.brain.SwitchInReport
import app.pokihelp.core.domain.brain.SwitchSafety
import app.pokihelp.core.domain.brain.coverPhrase
import app.pokihelp.core.domain.brain.immunityName
import app.pokihelp.core.domain.brain.spreadSynergyLine
import app.pokihelp.core.domain.brain.switchInsSummary
import app.pokihelp.core.domain.brain.switchLoopDetail
import app.pokihelp.core.domain.brain.switchLoopLine
import app.pokihelp.core.domain.brain.switchLoops
import app.pokihelp.core.domain.brain.switchThreatLines
import app.pokihelp.core.domain.brain.typedMoveName
import kotlin.math.roundToInt

/** The row's name, as the Summary's other checks (Defense, Offense, Threats). */
internal const val SWITCH_INS = "Safe switch-ins"

/** Threats with an attack that has no switch-in or cover. */
internal fun switchInsOpen(r: SwitchInReport): Int = r.threatsTotal - r.threatsCovered

/** "Covered", or how many foes have an attack nobody can switch into safely: "Missing vs 3 foes". */
internal fun switchInsWord(r: SwitchInReport): String = switchInsOpen(r).let { if (it == 0) "Covered" else if (it == 1) "Missing vs 1 foe" else "Missing vs $it foes" }

/**
 * One row of the open list: a foe's [attack] and the member who takes it best. [safe]: it can switch in and still take a second hit.
 * [who] is null when no teammate can come in (a cover such as Wide Guard may still stop it: [note]).
 */
internal data class SwitchLine(val threat: Member, val attack: String, val who: Member?, val note: String, val safe: Boolean, val open: Boolean)

/** One line per threat and attack, the open ones first: the best switch-in of its cases, else the one that is hurt least. */
internal fun switchLines(data: GameData, r: SwitchInReport): List<SwitchLine> = r.byThreat.flatMap { t ->
    t.cases.groupBy { it.attack.id }.values.map { cases ->
        val open = cases.any { !it.covered }
        // The member asked about is one an open case names; a covered attack shows its best switch-in.
        val pick = cases.filter { !open || !it.covered }.let { cs -> cs.firstNotNullOfOrNull { it.pivots.firstOrNull() } ?: cs.mapNotNull { it.closest }.minByOrNull { it.taken } }
        val cover = cases.firstNotNullOfOrNull { it.covers.firstOrNull() }
        SwitchLine(
            t.threat.member, typedMoveName(t.threat.member.ability, cases.first().attack), if (pick == null) cover?.member else pick.member,
            when {
                pick == null -> cover?.let { coverPhrase(data, it) } ?: "nobody can take it"
                pick.immunity != null -> "immune (${immunityName(data, pick.immunity)})"
                else -> "takes up to ${pick.taken.roundToInt()}%"
            },
            safe = !open && (pick == null || pick.safety == SwitchSafety.SAFE), open = open,
        )
    }
}.sortedBy { if (it.open) 0 else 1 }

/**
 * "Switch-ins" (T3 8): closed, how many threats are open; open (T3h), each threat's attack at the left and who takes it best at the
 * right. A tap on a row opens its lines in battle terms. The team's switch loops and its own spread moves over safe partners close the
 * list.
 */
@Composable
internal fun SwitchInsBlock(report: SwitchInReport, data: GameData, startOpen: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val n = switchInsOpen(report)
    val tone = if (n == 0) StatusTone.GOOD else StatusTone.WARN
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    FoldRow(SWITCH_INS, open, { open = !open }) {
        statusGlyph(tone)?.let { PixelGlyph(it, tint = statusInk(tone)) }
        Text(switchInsWord(report), style = t.body)
    }
    if (!open) return
    if (report.cases.isEmpty()) Text(switchInsSummary(report), Modifier.padding(bottom = Spacing.sm), style = t.body, color = soft)
    val lines = remember(report) { switchLines(data, report) }
    lines.forEachIndexed { i, l ->
        if (i > 0) PixelDivider()
        key(l.threat.form.id, l.attack) { SwitchRow(l, report, data) }
    }
    // Two members that switch into each other's threats, then partners our own spread moves never hurt.
    val more = switchLoops(report).take(SWITCH_LOOP_LINES).map { switchLoopLine(it) to switchLoopDetail(data, it) } +
        report.synergies.filter { it.immune.isNotEmpty() }.map { null to spreadSynergyLine(data, it) }
    if (more.isNotEmpty()) {
        PixelDivider()
        Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            more.forEach { (head, line) ->
                head?.let { Text(it, style = t.label) }
                Text(line, style = t.caption, color = soft)
            }
        }
    }
}

/** The widest the answer beside a threat gets; the threat has the rest. */
private val ANSWER_WIDTH = 140.dp

@Composable
private fun SwitchRow(l: SwitchLine, report: SwitchInReport, data: GameData) {
    var why by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val tone = if (l.safe) StatusTone.GOOD else StatusTone.WARN
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = (if (l.safe) "Safe" else if (l.open) "No safe switch-in" else "Safe once") + if (why) ", open" else ", closed" }
            .pixelClickable(role = Role.Button, onClickLabel = if (why) "Hide the details" else "Show the details") { why = !why },
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(l.threat.form.spriteId, l.threat.form.types.first(), Sprites.inline, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(l.threat.name, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(l.attack, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(Modifier.widthIn(max = ANSWER_WIDTH), horizontalAlignment = Alignment.End) {
                l.who?.let { Text(it.name, style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(l.note, style = t.caption, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
            }
            l.who?.let { FixSprite(data, it.slot) }
            Box(Modifier.width(12.dp), contentAlignment = Alignment.Center) { statusGlyph(tone)?.let { PixelGlyph(it, height = 10.dp, tint = statusInk(tone)) } }
        }
        if (why) Column(Modifier.padding(start = Sprites.inline + Spacing.sm, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            report.byThreat.filter { it.threat.member.form.id == l.threat.form.id }.flatMap { switchThreatLines(data, it) }.forEach { Text(it, style = t.caption, color = soft) }
        }
    }
}
