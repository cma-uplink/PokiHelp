package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.FieldChange
import app.pokihelp.core.domain.brain.FitField
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.MemberChange
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.changeSpoken
import app.pokihelp.core.domain.brain.fitScoreLine
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ReasonLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val FIT_APPLY = "Apply changes"
internal const val FIT_CANCEL_PREVIEW = "Cancel"
internal const val FIT_NONE_CHOSEN = "Tick a Pokémon to apply its changes"
internal const val FIT_PREVIEW_ONE = "Every change below and why. Nothing changes until you tap Apply changes."
private val FIT_PREVIEW_LINES = listOf(
    FIT_PREVIEW_ONE,
    "Each line shows the set now, then the set Fit team proposes, in darker ink.",
    "The reason under it is what that change alone adds to the team score, or what it does in battle.",
    "Untick a Pokémon to keep its set as it is.",
    "Undo takes the change back.",
)

/** "No change: Incineroar, Farigiraf", or null when every member changes. */
internal fun noChangeLine(names: List<String>): String? = names.takeIf { it.isNotEmpty() }?.let { "No change: ${it.joinToString(", ")}" }

/**
 * The preview before Fit team or Fit whole team changes anything (owner 2026-12-26). The score line ([fitScoreLine]) and what the
 * whole change fixes, then one block per Pokémon that changes: its sprite and name, then one line per changed field, the old value in
 * quiet ink and the new in normal ink, and the reason under it. Members that stay are named once at the bottom. With more than one
 * Pokémon each has a checkbox; the score line follows the ticks (worked out off the main thread), and a pick that would break Item
 * Clause holds Apply back with the reason. "Cancel" and the one gold "Apply changes" stay pinned under the list. [onApply] gets the
 * ticked slots; Cancel, the close X and a swipe down change nothing.
 */
@Composable
internal fun FitPreviewSheet(preview: FitPreview, data: GameData, title: String, brain: TeamBrain?, onApply: (Set<Int>) -> Unit, onCancel: () -> Unit) {
    val pickable = preview.members.size > 1
    var off by remember(preview) { mutableStateOf(emptySet<Int>()) }
    val chosen = preview.slots - off
    val next = remember(preview, chosen) { preview.team(chosen) }
    val clash = remember(next) { improveClash(data, next, preview.original) }
    // The total and the brain's own grade for the ticked changes (the Summary's letter, S gate included).
    val after by produceState(preview.after to preview.afterGrade, preview, chosen) {
        value = when {
            chosen.size == preview.slots.size -> preview.after to preview.afterGrade
            chosen.isEmpty() || brain == null -> preview.before to preview.beforeGrade
            else -> withContext(Dispatchers.Default) { brain.score(next).let { it.total to it.grade } }
        }
    }
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelBottomSheet(onCancel, title = title, titleAction = { HelpButton(HelpTopic(title, FIT_PREVIEW_LINES), boxed = false) }) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OneLineText(fitScoreLine(preview.before, after.first, preview.filled, preview.beforeGrade, after.second), Modifier.fillMaxWidth().semantics { heading() }, style = t.cardTitle.copy(fontFeatureSettings = "tnum"))
                if (preview.fixes.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.GOOD)
                    OneLineText(preview.fixes.joinToString(" · "), Modifier.weight(1f), style = t.body)
                }
            }
            preview.members.forEach { m ->
                PixelDivider()
                MemberBlock(m, data, preview.proposed[m.slot], m.slot !in off, pickable) { on -> off = if (on) off - m.slot else off + m.slot }
            }
            noChangeLine(preview.unchanged)?.let {
                PixelDivider()
                Text(it, style = t.body, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = screenPadding(), end = screenPadding(), top = Spacing.sm, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            clash?.let { ReasonLine(Reason("fit:clash", it, tone = Tone.WARN), oneLine = true) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelButton(FIT_CANCEL_PREVIEW, onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = "Cancel, keep the team as it is")
                PixelButton(
                    FIT_APPLY, { onApply(chosen) }, Modifier.weight(1f), enabled = chosen.isNotEmpty() && clash == null, maxLines = 1,
                    shorter = listOf("Apply"), disabledReason = clash ?: FIT_NONE_CHOSEN, feedback = null, // the caller's Success, once the change is made
                )
            }
        }
    }
}

/** One Pokémon's block: its checkbox (when the user may pick), sprite and name, then each change. An unticked Pokémon's changes go quiet. */
@Composable
private fun MemberBlock(m: MemberChange, data: GameData, slot: TeamSlot, checked: Boolean, pickable: Boolean, onToggle: (Boolean) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val t = MaterialTheme.pokiType
        val head = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        Row(
            if (pickable) head.toggleable(checked, role = Role.Checkbox, onValueChange = onToggle).semantics { contentDescription = "Apply ${m.name}'s changes" } else head,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pickable) TickBox(checked)
            battleSpecies(data, slot)?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, shiny = slot.shiny, contentDescription = null) }
            OneLineText(m.name, Modifier.weight(1f), style = t.cardTitle)
        }
        Column(Modifier.alpha(if (checked) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            m.changes.forEach { ChangeLine(m.name, it) }
        }
    }

/** The ink checkbox: an outlined square, the check in ink when ticked. */
@Composable
private fun TickBox(checked: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(24.dp).pixelBorder(color = if (checked) c.onSurface else c.outline, shape = PixelShapes.c4), contentAlignment = Alignment.Center) {
        if (checked) PixelIcon(PixelIcons.check, null, tint = c.onSurface)
    }
}

/**
 * One change: the field, then "old → new" (old quiet, new normal), shrinking then ending in an ellipsis; a Stat Points spread, too long
 * for one line at 360 dp, puts the old spread over "→ new". The reason sits under the values in quiet ink. Read as one sentence:
 * "Clawitzer, item: Life Orb to Choice Specs. Answers Garchomp".
 */
@Composable
private fun ChangeLine(name: String, c: FieldChange) = Row(
    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = changeSpoken(name, c) },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val nums = t.body.copy(fontFeatureSettings = "tnum")
    Text(c.label, Modifier.widthIn(min = 60.dp), style = nums.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (c.field == FitField.SP) {
            OneLineText(c.old, Modifier.fillMaxWidth(), style = nums, color = muted)
            OneLineText(buildAnnotatedString { withStyle(SpanStyle(color = muted)) { append("→ ") }; append(c.new) }, Modifier.fillMaxWidth(), style = nums)
        } else OneLineText(
            buildAnnotatedString {
                withStyle(SpanStyle(color = muted)) { append("${c.old} → ") }
                append(c.new)
            },
            Modifier.fillMaxWidth(), style = nums,
        )
        // Each reason line wraps to three lines and the cost to two (coordinator 2026-12-27): a shrunk one-liner hid the duel's key part.
        c.why?.lines()?.forEach { Text(it, Modifier.fillMaxWidth(), style = t.body, color = muted, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        c.cost?.let { Text(it, Modifier.fillMaxWidth(), style = t.body, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
