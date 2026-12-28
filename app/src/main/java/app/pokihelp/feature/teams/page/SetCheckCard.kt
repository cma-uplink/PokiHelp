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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.setCheck
import app.pokihelp.core.domain.brain.threatSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The card's label (coach item 3). */
internal const val SET_CHECK = "Set check"

/** A fix's button. */
internal const val SET_FIX = "Apply fix"

/**
 * Set check for slot [index] of [team] (coach item 3): only when something is wrong (floor: no noise). One row per flag, its fix, the
 * first duel the fix wins and what it costs behind the ▾, and a quiet "Apply fix" (the page's gold action stays Fit team). [onFix] puts
 * the fixed slot in (one Undo step). The last line names what the check reads.
 */
@Composable
internal fun SetCheckCard(brain: TeamBrain?, team: List<TeamSlot>, index: Int, onFix: (TeamSlot) -> Unit) {
    val b = brain as? DefaultTeamBrain ?: return
    val flags by produceState(emptyList<SetFlag>(), b, team, index) {
        value = withContext(Dispatchers.Default) { runCatching { setCheck(b, team, index) }.getOrDefault(emptyList()) }
    }
    if (flags.isEmpty()) return
    SetCheckBody(flags, setCheckSource(b), onFix = onFix)
}

/** What the check reads: "Checked against Battle data · updated 22 Dec 2026 top 20 and its move ranks". */
internal fun setCheckSource(b: TeamBrain): String = "Checked against ${b.context.threatSource().line}"

/** The card without the brain, for screenshots: [flags] as rows ([startOpen]: each fix shown), then [source]. */
@Composable
internal fun SetCheckBody(flags: List<SetFlag>, source: String, startOpen: Boolean = false, onFix: (TeamSlot) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelCard {
        SectionLabel(SET_CHECK) { Text("${flags.size}", style = t.numberDense) }
        Column {
            flags.forEachIndexed { i, f ->
                if (i > 0) PixelDivider()
                FlagRow(f, startOpen, onFix)
            }
        }
        Text(source, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FlagRow(f: SetFlag, startOpen: Boolean, onFix: (TeamSlot) -> Unit) {
    var open by rememberSaveable(f.text) { mutableStateOf(startOpen) }
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val fix = f.fix
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide the fix" else "Show the fix") { open = !open },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusMark(StatusTone.WARN)
            Text(f.text, Modifier.weight(1f), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        if (open) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (fix == null) Text("No safe one-tap fix: change it by hand.", style = t.body, color = muted)
            else {
                f.fixText?.let { Text("Fix: $it", style = t.body) }
                f.gain?.let { Text(it, style = t.body, color = muted) }
                f.cost.forEach { Text(it, style = t.body, color = muted) }
                PixelButton(SET_FIX, { onFix(fix) }, Modifier.padding(top = 4.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.check, spokenText = "Apply fix: ${f.fixText}")
            }
        }
    }
}
