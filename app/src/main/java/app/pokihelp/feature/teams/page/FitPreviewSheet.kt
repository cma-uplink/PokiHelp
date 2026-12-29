package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.FIT_GOES_WITH
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.MemberChange
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.FitField
import app.pokihelp.core.domain.brain.isNoCost
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineCheckbox
import app.pokihelp.feature.teams.brainui.EngineGain
import app.pokihelp.feature.teams.brainui.EngineReason
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.OldToNew
import app.pokihelp.feature.teams.brainui.ReasonMark
import app.pokihelp.feature.teams.brainui.ScoreHeadline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val FIT_NONE_CHOSEN = "Tick a Pokémon to apply its changes"
private val FIT_PREVIEW_LINES = listOf(
    "Every change below, the set now and then the set proposed. Nothing changes until you tap Apply.",
    "The number beside a Pokémon is what its new set adds to the team score.",
    "Tap a Pokémon to see why each part changes and what it costs.",
    "Untick a Pokémon to keep its set as it is.",
    "Undo takes the change back.",
)
internal val FIT_HELP = HelpTopic(FIT_ALL, FIT_PREVIEW_LINES)

/** "Unchanged: Incineroar, Farigiraf", or null when every member changes. */
internal fun noChangeLine(names: List<String>): String? = names.takeIf { it.isNotEmpty() }?.let { "Unchanged: ${it.joinToString(", ")}" }

/**
 * The two lines under the score: the best thing the [chosen] members' changes do and the biggest thing they cost. With every member
 * ticked, the foes the whole team answers more or less; else, and where that says nothing, the members' own changes, most gained first,
 * with the member's name when more than one changes.
 */
internal fun fitReasons(p: FitPreview, chosen: Set<Int>): List<EngineReason> {
    val whole = if (chosen.containsAll(p.slots)) p.fixes else emptyList()
    fun of(who: String, reason: String?, good: Boolean) = shortReason(EngineReason(reason.orEmpty().lines().first(), good)).text.let { if (p.members.size > 1) ofMember(who, it) else it }
    val fields = p.members.filter { it.slot in chosen }.sortedByDescending { it.gain ?: 0.0 }.flatMap { m -> m.changes.map { m.name to it } }
    val gain = whole.firstOrNull { !it.startsWith("Fewer") } ?: fields.firstOrNull { (_, c) -> c.why != null && c.why != FIT_GOES_WITH }?.let { (who, c) -> of(who, c.why, true) }
    val cost = whole.firstOrNull { it.startsWith("Fewer") } ?: fields.firstOrNull { (_, c) -> c.cost != null && !isNoCost(c.cost) }?.let { (who, c) -> of(who, c.cost, false) }
    return listOfNotNull(gain?.let { EngineReason(it, true) }, cost?.let { EngineReason(it, false) })
}

/** A member's [line] with its name, as one sentence: "Rillaboom beats their Archaludon: 2HKO with High Horsepower", "Archaludon loses to their Garchomp". */
internal fun ofMember(who: String, line: String): String = when {
    line.startsWith("Beats ") -> "$who beats ${line.removePrefix("Beats ")}"
    line.startsWith("Loses: their ") -> "$who loses to ${line.removePrefix("Loses: ")}"
    line.startsWith("Loses: ") -> "$who loses ${line.removePrefix("Loses: ")}"
    else -> "$who: $line"
}

/**
 * The preview of Fit team on one Pokémon (B3a) before anything changes. [onApply] gets the slots to change; the close X and a swipe down
 * change nothing.
 */
@Composable
internal fun FitPreviewSheet(preview: FitPreview, data: GameData, title: String, brain: TeamBrain?, onApply: (Set<Int>) -> Unit, onCancel: () -> Unit) =
    PixelBottomSheet(onCancel, title = title, titleAction = { HelpButton(HelpTopic(title, FIT_PREVIEW_LINES), boxed = false) }) { FitPreviewBody(preview, data, brain, onApply) }

/**
 * The score before and after what is ticked (worked out off the main thread), the best gain and the biggest cost, then one block per
 * Pokémon that changes. With more than one Pokémon each has a checkbox. A pick that would break Item Clause holds Apply back with the reason.
 */
@Composable
internal fun ColumnScope.FitPreviewBody(preview: FitPreview, data: GameData, brain: TeamBrain?, onApply: (Set<Int>) -> Unit) {
    val pickable = preview.members.size > 1
    var offList by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val off = offList.toSet()
    val chosen = preview.slots - off
    val next = remember(preview, chosen) { preview.team(chosen) }
    val clash = remember(next) { improveClash(data, next, preview.original) }
    val after by produceState(preview.after, preview, chosen) {
        value = when {
            chosen.size == preview.slots.size -> preview.after
            chosen.isEmpty() || brain == null -> preview.before
            else -> withContext(Dispatchers.Default) { brain.score(next).total }
        }
    }
    val t = MaterialTheme.pokiType
    EngineSheetBody(bottom = {
        EngineApply({ onApply(chosen) }, blocked = clash ?: FIT_NONE_CHOSEN.takeIf { chosen.isEmpty() })
    }) {
        ScoreHeadline(preview.before, after, gain = true)
        fitReasons(preview, chosen).forEach { ReasonMark(it) }
        Spacer(Modifier.height(4.dp))
        preview.members.forEach { m ->
            key(m.slot) { MemberBlock(m, data, preview.proposed[m.slot], m.slot !in off, pickable) { on -> offList = if (on) offList - m.slot else offList + m.slot } }
            PixelDivider()
        }
        if (pickable) noChangeLine(preview.unchanged)?.let { Text(it, Modifier.padding(top = 10.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One Pokémon's block: its checkbox (when the user may pick), sprite, name and gain, then each changed field. A tap opens why each part changes and what it costs. */
@Composable
private fun MemberBlock(m: MemberChange, data: GameData, slot: TeamSlot, checked: Boolean, pickable: Boolean, onToggle: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    var why by rememberSaveable { mutableStateOf(false) }
    if (pickable) Box(Modifier.width(34.dp).padding(top = 4.dp)) { EngineCheckbox(checked, onToggle, "Apply ${m.name}'s changes") }
    Column(
        Modifier.weight(1f).semantics { stateDescription = if (why) "Expanded" else "Collapsed" }
            .pixelClickable(role = Role.Button, onClickLabel = if (why) "Hide why" else "Show why") { why = !why }.padding(vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            battleSpecies(data, slot)?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, shiny = slot.shiny, contentDescription = null) }
            Text(m.name, Modifier.weight(1f), style = t.cardTitle)
            m.gain?.let { EngineGain(it) }
        }
        m.changes.forEach { c ->
            val side = if (pickable) Modifier else Modifier.padding(start = 34.dp)
            if (c.field == FitField.SP) FieldRow(c.label, c.old.replace(" / ", " · "), c.new.replace(" / ", " · "), side) else FieldRow(c.label, c.old, c.new, side)
            if (why) {
                c.why?.lines()?.forEach { MarkedLine(it, StatusTone.GOOD, side) }
                c.cost?.takeUnless(::isNoCost)?.let { MarkedLine(it, StatusTone.BAD, side) }
            }
        }
    }
}

/** "Item   Choice Scarf → Life Orb": the part that changes, the old value and the new one. */
@Composable
internal fun FieldRow(label: String, old: String, new: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 24.dp).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    Text(label, Modifier.widthIn(min = 52.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    OldToNew(old, new, Modifier.weight(1f))
}
