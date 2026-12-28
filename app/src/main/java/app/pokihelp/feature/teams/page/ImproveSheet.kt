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
import androidx.compose.runtime.mutableIntStateOf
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
import app.pokihelp.core.designsystem.components.DeltaText
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.setFixChange
import app.pokihelp.core.domain.brain.teamSetCheck
import app.pokihelp.core.domain.brain.IMPROVE_BUDGET_MS
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.heldBackLine
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.improveTeam
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.WhyNotRow
import app.pokihelp.feature.teams.brainui.builtAroundName
import app.pokihelp.feature.teams.brainui.gradedAgainst
import app.pokihelp.feature.teams.megaTeamForm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val IMPROVE_TITLE = "Improve team"
internal const val IMPROVE_EMPTY = "no change raises it"
internal const val IMPROVE_NOTHING = "Nothing to suggest for this team yet."
internal const val IMPROVE_OPTIONS = "Other options: trade a little score for a fix"
internal const val IMPROVE_TIMED_OUT = "Stopped at the time limit."
internal const val IMPROVE_AGAIN = "Keep looking"
internal const val IMPROVE_AGAIN_SPOKEN = "Keep looking for more changes"
internal const val IMPROVE_HELP_LINE = "Tries partners top players pair with your team, then swaps, sets, moves and items. It keeps your Mega, your plan and every job on the team (speed setter, Fake Out, screens, attackers), and swaps at most two Pokémon. A change shows only when it wins a real matchup against a top threat; each says the duel it wins and what it loses. A guide, not a rule."
private val IMPROVE_HELP = HelpTopic(IMPROVE_TITLE, listOf(IMPROVE_HELP_LINE))

/** "Team score 69 → 76"; a gain too small to show in whole points gets one decimal ("Team score 69.2 → 69.6"). */
internal fun improveHeadline(before: Double, after: Double): String {
    val a = before.roundToInt()
    val b = after.roundToInt()
    return if (a != b || before == after) "Team score $a → $b" else "Team score ${"%.1f".format(before)} → ${"%.1f".format(after)}"
}

/** "Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb → Sitrus Berry". */
internal fun changeLine(c: Change): String = if (c.from == SET_CHECK) "${c.who}: ${c.to}" else "${c.who}: ${c.from} → ${c.to}"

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

/** The headline: "Team score 69 → 76" with something ticked, else "Team score 78: no change raises it". */
internal fun improveTitle(result: Improvement, after: Double, anyChosen: Boolean): String =
    if (result.changes.isEmpty() && !anyChosen) "Team score ${result.before.roundToInt()}: $IMPROVE_EMPTY" else improveHeadline(result.before, after)

/**
 * Improve team (Wisp ideas spec 5; owner 2026-12-26): runs [improveTeam] off the main thread when it opens ([IMPROVE_BUDGET_MS] at
 * most; closing the sheet stops it), then shows [ImproveBody]. [onApply] gets the whole team with the ticked changes and options, for
 * one undo step. "Keep looking" runs the search again: the brain's caches are warm, so it gets further.
 */
@Composable
internal fun ImproveSheet(brain: TeamBrain, data: GameData, slots: List<TeamSlot>, teamName: String, onApply: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit) {
    val anchor = remember(data, teamName, slots) { anchorFromName(data, teamName, slots) }
    var runs by remember { mutableIntStateOf(0) }
    val ui by produceState<ImproveUi>(ImproveUi.Working, brain, slots, anchor, runs) {
        value = ImproveUi.Working
        value = try {
            ImproveUi.Done(withContext(Dispatchers.Default) {
                val r = improveTeam(brain, slots, emptySet(), anchor, IMPROVE_BUDGET_MS) { ensureActive() }
                // Coach item 3: each member's set check fixes, as unticked rows of their own.
                val b = brain as? DefaultTeamBrain
                val fixes = if (b == null) emptyList() else runCatching { teamSetCheck(b, slots).mapNotNull { setFixChange(b, slots, it) } }.getOrDefault(emptyList())
                r.copy(setFixes = fixes)
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ImproveUi.Failed
        }
    }
    val result = (ui as? ImproveUi.Done)?.result
    var off by remember(result) { mutableStateOf(emptySet<Int>()) } // the change rows the user unticked
    var on by remember(result) { mutableStateOf(emptySet<Int>()) } // the option rows the user ticked
    var fixOn by remember(result) { mutableStateOf(emptySet<Int>()) } // the set check fixes the user ticked
    val chosen = remember(result, off, on, fixOn) { result?.let { chosenChanges(it, off, on, fixOn) }.orEmpty() }
    val next = remember(slots, chosen) { applyChanges(slots, chosen) }
    val after by produceState(result?.after, result, chosen) {
        value = when {
            result == null -> null
            on.isEmpty() && fixOn.isEmpty() && chosen.size == result.changes.size -> result.after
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
                is ImproveUi.Done -> ImproveBody(
                    u.result, off, on, after ?: u.result.after, improveClash(data, next, slots),
                    onChange = { i, tick -> off = if (tick) off - i else off + i },
                    onOption = { i, tick -> on = if (tick) on + i else on - i },
                    onApply = { onApply(next) }, onAgain = { runs++ },
                    fixOn = fixOn, onFix = { i, tick -> fixOn = if (tick) fixOn + i else fixOn - i },
                )
            }
            // The anchor of a "Built around" team stays; "Use it anyway" is one undo step, as Apply is.
            if (result != null) WhyNotRow(brain, data, slots, null, slots.indices.filterTo(HashSet()) { anchor != null && slots[it].speciesId == anchor }) { w -> w.slots?.let(onApply) }
            TopScopeRow(source)
        }
    }
}

/** The ticked rows: every change not in [off], then every option in [on], then every set check fix in [fixOn]. */
internal fun chosenChanges(result: Improvement, off: Set<Int>, on: Set<Int>, fixOn: Set<Int> = emptySet()): List<Change> =
    result.changes.filterIndexed { i, _ -> i !in off } + result.options.filterIndexed { i, _ -> i in on } + result.setFixes.filterIndexed { i, _ -> i in fixOn }

/**
 * What Improve team found, compact (owner rule 2026-12-26): the headline, one row per change (ticked) with its gain and reason, the
 * line on what holds the score back, the options that trade a little score for a fix (unticked), one gold "Apply" and, when the search
 * stopped at its time limit, "Keep looking". A filled team always gets something: changes, options, or at least the held-back line.
 */
@Composable
internal fun ImproveBody(
    result: Improvement, off: Set<Int>, on: Set<Int>, after: Double, clash: String?,
    onChange: (Int, Boolean) -> Unit, onOption: (Int, Boolean) -> Unit, onApply: () -> Unit, onAgain: () -> Unit,
    fixOn: Set<Int> = emptySet(), onFix: (Int, Boolean) -> Unit = { _, _ -> },
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val held = heldBackLine(result.heldBack, result.changes.isEmpty())
    if (result.changes.isEmpty() && result.options.isEmpty() && result.setFixes.isEmpty() && held == null) {
        Text(IMPROVE_NOTHING, style = t.body)
    } else {
        val chosen = result.changes.size - off.size + on.size + fixOn.size
        Text(improveTitle(result, after, on.isNotEmpty() || fixOn.isNotEmpty()), style = t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        result.plan?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        result.verdict?.let { Text(it, style = t.body, maxLines = 4, overflow = TextOverflow.Ellipsis) }
        result.changes.forEachIndexed { i, c -> ChangeRow(c, i !in off, reasonLines = 3) { tick -> onChange(i, tick) } }
        held?.let { Text(it, style = t.body, color = muted, maxLines = 6, overflow = TextOverflow.Ellipsis) }
        if (result.options.isNotEmpty()) {
            Text(IMPROVE_OPTIONS, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            result.options.forEachIndexed { i, c -> ChangeRow(c, i in on, reasonLines = 3) { tick -> onOption(i, tick) } }
        }
        if (result.setFixes.isNotEmpty()) {
            Text(SET_CHECK, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            result.setFixes.forEachIndexed { i, c -> ChangeRow(c, i in fixOn, reasonLines = 2) { tick -> onFix(i, tick) } }
        }
        clash?.let { ReasonLine(Reason("improve:clash", it, tone = Tone.WARN), oneLine = true) }
        PixelButton(
            "Apply", onApply, Modifier.fillMaxWidth(), enabled = chosen > 0 && clash == null,
            disabledReason = clash ?: "Tick a change to apply it", feedback = Feedback.Success,
        )
    }
    if (result.timedOut) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(IMPROVE_TIMED_OUT, Modifier.weight(1f), style = t.body, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelButton(IMPROVE_AGAIN, onAgain, style = PixelButtonStyle.Secondary, spokenText = IMPROVE_AGAIN_SPOKEN)
    }
}

/** One change on one row: its checkbox, "who: from → to" and its score change, and its reason under it ([reasonLines] lines). */
@Composable
private fun ChangeRow(change: Change, checked: Boolean, reasonLines: Int, onToggle: (Boolean) -> Unit) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(changeLine(change), Modifier.weight(1f), style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // A set fix moves no score part (its case is the flag and its duel): no "0.0" beside it.
                if (change.from != SET_CHECK) DeltaText(change.gain)
            }
            // One fact per line (a duel won, then its cost), each up to [reasonLines] lines, so no line loses its key part.
            change.reason.lines().forEach { Text(it, style = t.body, color = c.onSurfaceVariant, maxLines = reasonLines, overflow = TextOverflow.Ellipsis) }
            change.source?.let { Text(it, style = t.caption, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}
