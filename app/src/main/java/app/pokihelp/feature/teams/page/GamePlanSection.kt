package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.feature.meta.dateText
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.feature.teams.inWords
import kotlin.math.roundToInt

/** The section's label (coach item 1): it took the place of "How it wins". */
internal const val GAME_PLAN = "Game plan"

/** While the leads are still being read against the top teams. */
internal const val GAME_PLAN_WORKING = "Reading leads against the top teams…"

/** The label column's width: "Or lead" fits at 1.3× text. */
private val LABEL_WIDTH = 64.dp

/**
 * One Game plan row: the [label] in its narrow column, the [value] (up to [lines] lines), and a ▾ that opens [details] (muted, one per
 * line) when there are any; open, the value shows whole. [startOpen]: opened at first (screenshots). The whole row is the 48 dp target when it opens something; else it is plain text.
 */
@Composable
internal fun PlanRow(label: String, value: String, details: List<String>, lines: Int = 2, startOpen: Boolean = false) {
    var open by rememberSaveable(label, value) { mutableStateOf(startOpen) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val t = MaterialTheme.pokiType
    val tap = if (details.isEmpty()) Modifier else Modifier.heightIn(min = 48.dp)
        .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide why" else "Show why") { open = !open }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().then(tap).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.width(LABEL_WIDTH), style = t.body, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, Modifier.weight(1f), style = t.body, fontWeight = FontWeight.SemiBold.takeIf { lines == 1 }, maxLines = if (open) Int.MAX_VALUE else lines, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        if (open) Column(Modifier.padding(start = LABEL_WIDTH + Spacing.sm, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            details.forEach { Text(it, style = t.body, color = muted) }
        }
    }
}

/**
 * The Game plan's rows: style (its plans behind the ▾), win condition, the two leads and the back pair, each with its reason behind the
 * ▾ (coach item 1: compact, one row per item). [plan] is null while it is worked out: the style row and a working line show then.
 */
@Composable
internal fun GamePlanRows(plan: GamePlan?, plans: List<WinPlan>, working: Boolean, startOpen: Boolean = false) {
    val styleDetails = plans.map { it.text } + listOfNotNull(winPlansFooter(plans))
    Column {
        PlanRow("Style", plan?.style ?: plans.firstOrNull()?.text ?: NO_PLAN_YET, styleDetails, lines = 1)
        if (plan == null) {
            if (working) Text(GAME_PLAN_WORKING, Modifier.padding(vertical = 4.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            return@Column
        }
        PlanRow("Win", plan.winCondition, plan.winDetail, startOpen = startOpen)
        plan.leads.getOrNull(0)?.let { PlanRow("Lead", it.names, listOf(it.why), lines = 1, startOpen = startOpen) }
        plan.leads.getOrNull(1)?.let { PlanRow("Or lead", it.names, listOf(it.why), lines = 1, startOpen = startOpen) }
        plan.back?.let { PlanRow("Back", it.names, listOf(it.why), lines = 1, startOpen = startOpen) }
    }
}

/** The row's label; what it holds is behind its ▾ and in [PILOT_HELP]. */
internal const val INVITES = "Invites"

/** "Draws in Heatran and Sneasler · Keeps home Incineroar", or null when nothing changes enough. */
internal fun inviteSummary(v: Invites): String? = listOfNotNull(
    v.drawsIn.takeIf { it.isNotEmpty() }?.let { "Draws in ${inWords(it.map { i -> i.foe.name })}" },
    v.keepsHome.takeIf { it.isNotEmpty() }?.let { "Keeps home ${inWords(it.map { i -> i.foe.name })}" },
).joinToString(" · ").ifEmpty { null }

/** "Draws in Heatran: 8 of 9 top teams with it bring it, usually 60%. You beat it". */
internal fun inviteLine(i: Invite, drawn: Boolean): String {
    val share = "${i.brought} of ${i.seen} top teams with it bring it, usually ${(i.usual * 100).roundToInt()}%"
    return if (drawn) "Draws in ${i.foe.name}: $share. ${if (i.beaten) "You beat it" else "You don't beat it"}" else "Keeps home ${i.foe.name}: $share"
}

/**
 * What the team makes the foe bring, as the last row of the plan: the names, each one's numbers behind the ▾, and one warning row for
 * each foe it draws in and does not beat, with a Fix ([onFix]) for a top foe. Nothing when no foe changes its mind.
 */
@Composable
internal fun InviteRows(v: Invites?, startOpen: Boolean = false, onFix: ((Invite) -> Unit)? = null) {
    val summary = v?.let(::inviteSummary) ?: return
    Column {
        PlanRow(INVITES, summary, v.drawsIn.map { inviteLine(it, true) } + v.keepsHome.map { inviteLine(it, false) }, startOpen = startOpen)
        v.drawsIn.filter { !it.beaten }.forEach { i ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = LABEL_WIDTH + Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                StatusMark(StatusTone.WARN)
                Text("Nothing of yours beats ${i.foe.name}", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                if (i.top && onFix != null) PixelButton(FIX_BUTTON, { onFix(i) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Fix ${i.foe.name}")
            }
        }
    }
}

/** The Game plan's source line: where the leads and the duel counts come from, with the threats' date. */
internal fun gamePlanSource(plan: GamePlan, threats: BrainThreats?): String {
    val date = threats?.liveUpdated?.let { " · ${dateText(it)}" }.orEmpty()
    val against = threats?.let { "duels vs ${it.short}$date" } ?: "duels vs the top ${plan.threats}"
    return if (plan.teams > 0) "Leads: bring 4 vs ${plan.teams} top tournament teams · $against" else against.replaceFirstChar { it.uppercase() }
}
