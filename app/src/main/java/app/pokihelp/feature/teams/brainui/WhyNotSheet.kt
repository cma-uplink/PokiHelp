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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.midTitle
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.core.domain.brain.whyNot
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val WHY_NOT = "Why not this one?"
internal const val WHY_USE = "Use it anyway"
/** The button's words when the asked Pokémon raises the score. */
internal const val WHY_USE_BETTER = "Use it"

/**
 * "Why not this one?": one row that opens the list of Pokémon, then the sheet with the best team that holds the pick. [slot]: the place it is
 * for; null tries every place not in [locked]. [onUse] gets the result to put in; the caller gives the Undo. Nothing without the real engine.
 */
@Composable
internal fun WhyNotRow(
    brain: TeamBrain?, data: GameData, slots: List<TeamSlot>, slot: Int?, locked: Set<Int>, modifier: Modifier = Modifier,
    usage: @Composable () -> BestUsage? = { appUsage(data) }, onUse: (WhyNot) -> Unit,
) {
    val engine = brain as? DefaultTeamBrain ?: return
    var choosing by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    WhyNotLine(modifier) { choosing = true }
    if (choosing) PickerDialog(WHY_NOT, { choosing = false }) { SpeciesChoice(data, usage(), { id -> choosing = false; asked = id }) }
    asked?.takeIf { it in data.speciesById }?.let { id ->
        WhyNotSheet(engine, data, slots, id, slot, locked, { asked = null; onUse(it) }, { asked = null; choosing = true }, { asked = null })
    }
}

/** The row itself: 48 dp, an arrow at the end. */
@Composable
internal fun WhyNotLine(modifier: Modifier = Modifier, onClick: () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Choose a Pokémon", onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(WHY_NOT, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Works out [whyNot] for [speciesId] while the sheet is open; closing it, or a change of team, stops the work. */
@Composable
private fun WhyNotSheet(
    brain: DefaultTeamBrain, data: GameData, slots: List<TeamSlot>, speciesId: String, slot: Int?, locked: Set<Int>,
    onUse: (WhyNot) -> Unit, onAnother: () -> Unit, onDismiss: () -> Unit,
) {
    var tries by rememberSaveable { mutableStateOf(0) }
    val load by produceState<Load<WhyNot>>(Load.Loading, brain, slots, speciesId, slot, locked, tries) {
        value = Load.Loading
        value = try {
            Load.Ready(withContext(Dispatchers.Default) { whyNot(brain, slots, speciesId, slot, locked) { ensureActive() } })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed
        }
    }
    PixelBottomSheet(onDismiss, title = WHY_NOT) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) {
            WhyNotContent(load, slots, data, speciesId, slot, { onUse(it) }, onAnother) { tries++ }
        }
    }
}

/** The sheet's content in each state: trying, the answer, or what went wrong with the way on. */
@Composable
internal fun WhyNotContent(load: Load<WhyNot>, slots: List<TeamSlot>, data: GameData, speciesId: String, slot: Int?, onUse: (WhyNot) -> Unit, onAnother: () -> Unit, onRetry: () -> Unit) {
    when (load) {
        Load.Loading -> {
            WhyNotTitle(data, TeamSlot(speciesId), slot?.let(slots::getOrNull), speciesId)
            EngineProgress("Trying it on your team…", null, null, null)
        }
        Load.Failed -> {
            WhyNotTitle(data, TeamSlot(speciesId), slot?.let(slots::getOrNull), speciesId)
            EngineFailed("Couldn't work this out. Your team is not changed.", onRetry, Modifier.padding(top = Spacing.sm))
        }
        is Load.Ready -> if (load.value.replaced == null || load.value.slots == null) {
            WhyNotTitle(data, TeamSlot(speciesId), slot?.let(slots::getOrNull), speciesId)
            load.value.rule?.let { RuleLine(it, Modifier.padding(top = 4.dp)) }
            EngineWayOn("Choose another", onAnother, modifier = Modifier.padding(top = Spacing.sm))
        } else WhyNotBody(load.value, slots, data) { onUse(load.value) }
    }
}

/** "Heatran for Pelipper" between their two sprites: the new one large, the one it would replace small. [chosen]: the form asked for. */
@Composable
private fun WhyNotTitle(data: GameData, into: TeamSlot, out: TeamSlot?, chosen: String? = null) {
    val form = chosen?.let(data.speciesById::get) ?: battleSpecies(data, into) ?: return
    val old = out?.let { battleSpecies(data, it) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null)
        Text(if (old == null) displayName(form) else "${displayName(form)} for ${displayName(old)}", Modifier.weight(1f), style = MaterialTheme.pokiType.midTitle)
        if (old != null) SpriteSlot(old.spriteId, old.types.first(), Sprites.inline, contentDescription = null)
    }
    PixelDivider()
}

/** The rule the change breaks ("Second Mega"), beside a "!": it can be made all the same. */
@Composable
internal fun RuleLine(text: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 24.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    PixelGlyph(Glyphs.watch, height = 10.dp, tint = statusInk(StatusTone.WARN))
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
}

/** The answer: the score with it, what it wins and what it loses, the set it plays, the first rule it breaks, then "Use it anyway". */
@Composable
internal fun WhyNotBody(why: WhyNot, before: List<TeamSlot>, data: GameData, onUse: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val after = why.after
    val at = why.replaced
    val slot = at?.let { why.slots?.getOrNull(it) }
    if (slot != null) WhyNotTitle(data, slot, before.getOrNull(at))
    if (after != null) Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        val words = buildAnnotatedString {
            append("Score ")
            withStyle(SpanStyle(color = soft, fontWeight = FontWeight.Normal)) { append(oneDecimal(why.before)) }
            append(" → ${oneDecimal(after)}")
        }
        Text(words, Modifier.weight(1f).clearAndSetSemantics { contentDescription = "Score ${oneDecimal(why.before)} to ${oneDecimal(after)}" }, style = t.numberMid)
        EngineGain(after - why.before)
    }
    if (why.wins.isNotEmpty()) { SectionLabel("What it wins"); why.wins.forEach { MarkedLine(it.text, StatusTone.GOOD) } }
    if (why.loses.isNotEmpty()) { SectionLabel("What it loses", Modifier.padding(top = 12.dp)); why.loses.forEach { MarkedLine(it.text, StatusTone.BAD) } }
    if (slot == null) { why.rule?.let { RuleLine(it) }; return }
    Text(buildSummary(slot, data), Modifier.padding(top = 12.dp), style = t.caption, color = soft)
    why.rule?.let { RuleLine(it, Modifier.padding(top = Spacing.sm)) }
    // Never the gold action: the screen behind it keeps its own.
    PixelButton(if (after != null && after > why.before) WHY_USE_BETTER else WHY_USE, onUse, Modifier.fillMaxWidth().padding(top = 12.dp), style = PixelButtonStyle.Secondary)
}

private fun oneDecimal(x: Double) = "%.1f".format(java.util.Locale.ROOT, x)
