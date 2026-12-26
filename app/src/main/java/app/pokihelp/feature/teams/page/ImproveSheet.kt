package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.Feedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.improveTeam
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.builtAroundName
import app.pokihelp.feature.teams.brainui.gradedAgainst
import app.pokihelp.feature.teams.megaTeamForm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val IMPROVE_TITLE = "Improve team"
internal const val IMPROVE_EMPTY = "No change scored higher. Your team is already tuned for these checks."
internal const val IMPROVE_HELP_LINE = "Tries swaps, sets and items and keeps what raises the team score. A guide, not a rule."
private val IMPROVE_HELP = HelpTopic(IMPROVE_TITLE, listOf(IMPROVE_HELP_LINE))

/** "Team score 69 → 76"; a gain too small to show in whole points gets one decimal ("Team score 69.2 → 69.6"). */
internal fun improveHeadline(before: Double, after: Double): String {
    val a = before.roundToInt()
    val b = after.roundToInt()
    return if (a != b || before == after) "Team score $a → $b" else "Team score ${"%.1f".format(before)} → ${"%.1f".format(after)}"
}

/** "Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb → Sitrus Berry". */
internal fun changeLine(c: Change): String = "${c.who}: ${c.from} → ${c.to}"

/**
 * The species a "Built around" team was built around (the name Build around saves, [builtAroundName]): the team species of the
 * member whose name, or whose Mega's name, makes [teamName]. Null for any other team. Teams keep no anchor field, so the name is it;
 * a renamed team has no anchor.
 */
internal fun anchorFromName(data: GameData, teamName: String, slots: List<TeamSlot>): String? {
    val name = teamName.trim()
    if (!name.startsWith(builtAroundName(""))) return null
    return slots.mapNotNull { it.speciesId }.firstOrNull { id ->
        val megas = data.species.filter { it.isMega && megaTeamForm(data, it) == id }.map { it.id }
        (listOf(id) + megas).any { builtAroundName(displayName(data, it)) == name }
    }
}

private sealed interface ImproveUi {
    data object Working : ImproveUi
    data class Done(val result: Improvement) : ImproveUi
    data object Failed : ImproveUi
}

/**
 * Improve team (Wisp ideas spec 5): runs [improveTeam] off the main thread when it opens (3 s at most; closing the sheet stops it),
 * then shows the score before → after, one row per change with a checkbox and its reason, and one gold "Apply". [onApply] gets the
 * whole team with the ticked changes, for one undo step. A pick that would break a team rule names it and holds Apply back.
 */
@Composable
internal fun ImproveSheet(brain: TeamBrain, data: GameData, slots: List<TeamSlot>, teamName: String, onApply: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit) {
    val anchor = remember(data, teamName, slots) { anchorFromName(data, teamName, slots) }
    val ui by produceState<ImproveUi>(ImproveUi.Working, brain, slots, anchor) {
        value = ImproveUi.Working
        value = try {
            ImproveUi.Done(withContext(Dispatchers.Default) { improveTeam(brain, slots, emptySet(), anchor) { ensureActive() } })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ImproveUi.Failed
        }
    }
    val result = (ui as? ImproveUi.Done)?.result
    var off by remember(result) { mutableStateOf(emptySet<Int>()) } // the rows the user unticked
    val chosen = remember(result, off) { result?.changes?.filterIndexed { i, _ -> i !in off }.orEmpty() }
    val next = remember(slots, chosen) { applyChanges(slots, chosen) }
    val after by produceState(result?.after, result, chosen) {
        value = when {
            result == null -> null
            chosen.size == result.changes.size -> result.after
            chosen.isEmpty() -> result.before
            else -> withContext(Dispatchers.Default) { brain.score(next).total }
        }
    }
    val source = remember(brain) { gradedAgainst(brain.context.threatSource()) }
    val t = MaterialTheme.pokiType
    PixelBottomSheet(onDismiss, title = IMPROVE_TITLE, titleAction = { HelpButton(IMPROVE_HELP, boxed = false) }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            when (val u = ui) {
                ImproveUi.Working -> {
                    Text("Trying swaps, sets and items…", style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PixelProgressBar(null)
                }
                ImproveUi.Failed -> NoteRow("Improve team can't run for this team right now. Your team is not changed.")
                is ImproveUi.Done -> if (u.result.changes.isEmpty()) Text(IMPROVE_EMPTY, style = t.body) else {
                    val clash = improveClash(data, next, slots)
                    Text(improveHeadline(u.result.before, after ?: u.result.after), style = t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    u.result.changes.forEachIndexed { i, c -> ChangeRow(c, i !in off) { on -> off = if (on) off - i else off + i } }
                    clash?.let { ReasonLine(Reason("improve:clash", it, tone = Tone.WARN), oneLine = true) }
                    PixelButton(
                        "Apply", { onApply(next) }, Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty() && clash == null,
                        disabledReason = clash ?: "Tick a change to apply it", feedback = Feedback.Success,
                    )
                }
            }
            Text(source, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One change on one row: its checkbox, "who: from → to", and its reason under it, each one line. */
@Composable
private fun ChangeRow(change: Change, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onToggle),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).pixelBorder(color = if (checked) c.onSurface else c.outline, shape = PixelShapes.c4), contentAlignment = Alignment.Center) {
            if (checked) PixelIcon(PixelIcons.check, null, tint = c.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(changeLine(change), style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(change.reason, style = t.caption, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
