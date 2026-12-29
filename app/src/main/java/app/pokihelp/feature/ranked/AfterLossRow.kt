package app.pokihelp.feature.ranked

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.LossSearch
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.feature.teams.page.FixUi
import app.pokihelp.feature.teams.page.MatchupFixBody
import app.pokihelp.feature.teams.page.anchorFromName
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val AFTER_LOSS = "Fix what beat you"
internal const val AFTER_LOSS_READS = "It plays what you logged of their sets, and the most used set for the rest."
internal const val AFTER_LOSS_EDITED = "Your team has changed since this match. This reads it as it is now."
internal const val AFTER_LOSS_COVERED = "Your team as it is now has an answer to each Pokémon they brought."

/** "Sneasler is your worst matchup here: it beats 3 of your 4." [LossReport.of] counts the ones brought, when the log has them. */
internal fun worstLossLine(r: LossReport): String? = r.worst?.let {
    "${it.name} is your worst matchup here: " + if (r.losing > 0) "it beats ${r.losing} of your ${r.of}." else "none of your ${r.of} beats it."
}

/**
 * The quiet row on a lost match ([app.pokihelp.core.domain.brain.canFixLoss]): "Fix what beat you" with the team version's [record]
 * under it. Nothing is worked out until it is tapped. After Apply it says what changed, with an Undo.
 */
@Composable
internal fun AfterLossRow(record: String?, applied: String?, onOpen: () -> Unit, onUndo: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val tap = if (applied == null) Modifier.pixelClickable(role = Role.Button, onClick = onOpen).semantics(mergeDescendants = true) {} else Modifier
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(tap).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (applied == null) AFTER_LOSS else "Changed $applied", style = t.body.copy(fontWeight = FontWeight.SemiBold))
            record?.let { Text(it, style = t.body, color = muted) }
        }
        if (applied == null) PixelIcon(PixelIcons.chevronRight, null) else PixelButton("Undo", onUndo, style = PixelButtonStyle.Secondary, spokenText = "Undo: $applied")
    }
}

/** The sheet's content without the search, for the screenshots. [report] is null while it runs. */
@Composable
internal fun AfterLossBody(report: LossReport?, failed: Boolean, edited: Boolean, data: GameData, slots: List<TeamSlot>, onAgain: () -> Unit = {}, onApply: (MatchupFix) -> Unit = {}) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        if (edited) Text(AFTER_LOSS_EDITED, style = t.body, color = muted)
        when {
            failed -> MatchupFixBody(FixUi.Failed, data, slots) {}
            report == null -> MatchupFixBody(FixUi.Working, data, slots) {}
            report.worst == null -> Text(AFTER_LOSS_COVERED, style = t.body)
            else -> {
                Text(worstLossLine(report)!!, style = t.body)
                MatchupFixBody(FixUi.Done(report.fix, report.timedOut), data, slots, onAgain, onApply = onApply)
            }
        }
        Text(AFTER_LOSS_READS, style = t.body, color = muted)
    }
}

/** The row, its sheet and the search for a saved lost [match] of [team], as the team is now. [record]: [versionRecord]. */
@Composable
internal fun AfterLoss(data: GameData, match: MatchRecord, team: Team, record: String?, onFailed: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var applied by remember { mutableStateOf<Triple<String, List<TeamSlot>, List<TeamSlot>>?>(null) } // the change, the team before, after
    /** Puts [next] in the team's place, only where it still holds [from]. */
    fun put(from: List<TeamSlot>, next: List<TeamSlot>, done: () -> Unit) = scope.launch {
        var changed = false
        val ok = container.teams.update { l -> l.map { if (it.id == team.id && it.slots == from) it.copy(slots = next).also { changed = true } else it } }
        if (ok && changed) done() else onFailed()
    }
    // An edit made elsewhere since takes the Undo away.
    val shown = applied?.takeIf { it.third == team.slots }
    AfterLossRow(record, shown?.first, { open = true }) { shown?.let { (_, before, after) -> put(after, before) { applied = null } } }
    if (!open) return
    val brain by remember(data, team.id) { container.brainHub.brains(data, team.id) }.collectAsStateWithLifecycle(null)
    val b = brain as? DefaultTeamBrain
    val slots = team.slots
    var runs by remember(b, slots, match) { mutableIntStateOf(0) }
    val search = remember(b, slots, match) { b?.let { LossSearch(it, slots, match, anchorFromName(data, team.name, slots)) } }
    val answer by produceState<Pair<LossSearch, Result<LossReport?>>?>(null, search, runs) {
        value = null
        if (search != null) value = search to try {
            Result.success(withContext(Dispatchers.Default) { search.run({ ensureActive() }) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val now = answer?.takeIf { it.first === search }?.second
    PixelBottomSheet({ open = false }, title = AFTER_LOSS) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) {
            AfterLossBody(now?.getOrNull(), now != null && now.getOrNull() == null, match.teamHash.isNotBlank() && teamHash(slots) != match.teamHash, data, slots, { runs++ }) { fix ->
                val next = applyChanges(slots, listOf(fix.change))
                put(slots, next) { applied = Triple(fix.line, slots, next); open = false }
            }
        }
    }
}
