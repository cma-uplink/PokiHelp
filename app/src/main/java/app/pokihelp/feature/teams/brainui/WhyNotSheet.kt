package app.pokihelp.feature.teams.brainui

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.core.domain.brain.whyNot
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.page.improveHeadline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val WHY_NOT = "Why not this one?"
internal const val WHY_USE = "Use it anyway"
/** The button's words when the asked Pokémon raises the score. */
internal const val WHY_USE_BETTER = "Use it"

/**
 * "Why not this one?": one row that opens the Pokémon picker, then the sheet with the best team that holds the pick. [slot]: the place it is
 * for; null tries every place not in [locked]. [strong]: the row's words in the weight of a foldable row beside it. [onUse] gets the result to put in; the caller gives the Undo. Nothing without the real engine.
 */
@Composable
internal fun WhyNotRow(brain: TeamBrain?, data: GameData, slots: List<TeamSlot>, slot: Int?, locked: Set<Int>, modifier: Modifier = Modifier, strong: Boolean = false, onUse: (WhyNot) -> Unit) {
    val engine = brain as? DefaultTeamBrain ?: return
    var choosing by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    if (strong) LeadRow(WHY_NOT, { choosing = true }, modifier) else WhyNotLine(modifier) { choosing = true }
    if (choosing) {
        val roster = remember(data) { calcRoster(data) }
        SpeciesPickerSheet(roster, { id -> choosing = false; asked = id }, { choosing = false })
    }
    asked?.let { id -> WhyNotSheet(engine, data, slots, id, slot, locked, { asked = null; onUse(it) }, { asked = null }) }
}

/** The row itself: 48 dp, a chevron at the end. */
@Composable
internal fun WhyNotLine(modifier: Modifier = Modifier, onClick: () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Choose a Pokémon", onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(WHY_NOT, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    PixelIcon(PixelIcons.chevronRight, null)
}

/** Works out [whyNot] for [speciesId] while the sheet is open; closing it, or a change of team, stops the work. */
@Composable
private fun WhyNotSheet(
    brain: DefaultTeamBrain, data: GameData, slots: List<TeamSlot>, speciesId: String, slot: Int?, locked: Set<Int>, onUse: (WhyNot) -> Unit, onDismiss: () -> Unit,
) {
    val load by produceState<Load<WhyNot>>(Load.Loading, brain, slots, speciesId, slot, locked) {
        value = Load.Loading
        value = try {
            Load.Ready(withContext(Dispatchers.Default) { whyNot(brain, slots, speciesId, slot, locked) { ensureActive() } })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed
        }
    }
    PixelBottomSheet(onDismiss, title = "Why not ${displayName(data, speciesId)}?") {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            when (val l = load) {
                Load.Loading -> {
                    Text("Trying it on your team…", style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PixelProgressBar(null)
                }
                Load.Failed -> BrainUnavailable()
                is Load.Ready -> WhyNotBody(l.value, slots, data) { onUse(l.value) }
            }
        }
    }
}

/** The answer: the score with it, the first rule it breaks, the set it plays and for whom, what it wins and what it loses, then "Use it anyway". */
@Composable
internal fun WhyNotBody(why: WhyNot, before: List<TeamSlot>, data: GameData, onUse: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val after = why.after
    if (after != null) Text(improveHeadline(why.before, after), style = t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    why.rule?.let { ReasonLine(Reason("why:rule", it, 0.0, Tone.WARN)) }
    val at = why.replaced
    val slot = at?.let { why.slots?.getOrNull(it) } ?: return
    val form = battleSpecies(data, slot) ?: return
    val out = before.getOrNull(at)?.let { battleSpecies(data, it) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(if (out == null) displayName(form) else "${displayName(form)} for ${displayName(out)}", style = t.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(buildSummary(slot, data), style = t.body, color = muted)
        }
    }
    if (why.wins.isNotEmpty()) { SectionLabel("What it wins"); ReasonList(why.wins) }
    if (why.loses.isNotEmpty()) { SectionLabel("What it loses"); ReasonList(why.loses) }
    // Never the gold action: the screen behind it keeps its own.
    PixelButton(if (after != null && after > why.before) WHY_USE_BETTER else WHY_USE, onUse, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap)
}
