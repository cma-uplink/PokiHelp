package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.teams.megaTypesByItem
import kotlinx.coroutines.flow.StateFlow

/** Build around (spec 2026-12-25): Best 6 with one chosen Pokémon kept and partners picked for it. */
internal const val BUILD_AROUND_TITLE = "Build around"
internal const val YOUR_PICK = "Your pick"
internal const val BUILD_AROUND_HELP =
    "Picks partners that cover its weak spots and bring what it lacks, using common VGC team-building practice. These are guides, not rules."

internal const val PLAY_IT_AS = "Play it as"
internal const val PLAY_IT_AS_HELP =
    "Play it as sets its moves, its partners and its place in battle. Sweep late keeps it in the back, Lead hard opens with it, Support puts its support moves first."

/** The "?" text while building around a Pokémon. */
internal val BuildAroundHelp = HelpTopic(BUILD_AROUND_TITLE, listOf(BUILD_AROUND_HELP, PLAY_IT_AS_HELP))

/** The top bar's title: "Build around" with an anchor, else "Best 6". */
fun bestSixTitle(anchor: String?): String = if (anchor != null) BUILD_AROUND_TITLE else BEST_SIX_NAME

/** The anchor's needs in one line: "Trick Room, Fake Out, Covers Ice and Fairy" (the "Covers" needs folded into one). */
internal fun needsLine(needs: List<String>): String {
    val covers = needs.filter { it.startsWith(COVERS) }.map { it.removePrefix(COVERS) }
    val rest = needs.filterNot { it.startsWith(COVERS) }
    val folded = when (covers.size) {
        0 -> null
        1 -> COVERS + covers[0]
        else -> COVERS + covers.dropLast(1).joinToString(", ") + " and " + covers.last()
    }
    return (rest + listOfNotNull(folded)).joinToString(", ")
}

private const val COVERS = "Covers "

/** Anchor reasons that already name the team's speed mode. */
private val SPEED_ANCHOR_KEYS = setOf("anchor:trickroom", "anchor:tailwind")

/**
 * A partner's reasons: why it was picked for the anchor first, then the team reasons, three at most and no text twice. A speed-mode
 * line the search gave it ("Slow: moves first under Trick Room", key `fit:`) goes first unless an anchor reason already names the
 * speed mode ("Sets Trick Room for it"), so the one-line Built around card says it too. A [note] (its fit with the team,
 * [memberFitNote]) always shows, last, so a fast pick on a Trick Room team says why it is there.
 */
internal fun memberReasons(pick: MemberPick, note: Reason? = null, max: Int = 3): List<Reason> {
    val speedAnchor = pick.anchorReasons.any { it.key in SPEED_ANCHOR_KEYS }
    val fit = if (speedAnchor) emptyList() else pick.reasons.filter { it.key.startsWith("fit:") }
    // UI wave B31: the score diff already words each reason short ("Answers Basculegion-M", "Fixes: Poison weakness"); repeats dropped.
    val all = (fit + pick.anchorReasons + pick.reasons).distinctBy { it.text }.filter { it.text != note?.text }
    return if (note == null) all.take(max) else all.take(max - 1) + note
}

/**
 * Six rows that all say "makes the most of Tailwind" say nothing: each member leads with a good reason no row above it shows, when it
 * has one. Its other reasons follow in their order.
 */
internal fun ownReasonFirst(members: List<List<Reason>>): List<List<Reason>> {
    val shown = HashSet<String>()
    return members.map { reasons ->
        val first = reasons.firstOrNull()?.takeIf { it.text !in shown }
            ?: reasons.firstOrNull { it.text !in shown && it.tone != Tone.BAD && it.tone != Tone.WARN } ?: reasons.firstOrNull()
        first?.let { shown += it.text }
        if (first == null) reasons else listOf(first) + (reasons - first)
    }
}

/** The Pokémon the team is built around: sprite with its item, name, types and Change, then its set in one line. */
@Composable
internal fun AnchorHeader(data: GameData, anchorId: String, slot: TeamSlot?, onChange: (() -> Unit)?) = Column {
    val species = data.speciesById[anchorId] ?: return@Column
    val name = displayName(species)
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.hero, contentDescription = null, itemId = slot?.item, itemMegaTypes = slot?.item?.let(megaTypes::get))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            TypeChipFlow { species.types.forEach { TypeChip(it) } }
        }
        if (onChange != null) PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change $name", maxLines = 1)
    }
    if (slot != null) Text(buildSummary(slot, data), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** "Play it as": the four roles in one row, and under it why the chosen one does not suit the Pokémon. */
@Composable
internal fun PlayItAs(role: AnchorRole, warning: String?, onRole: (AnchorRole) -> Unit, modifier: Modifier = Modifier) = Column(modifier) {
    SectionLabel(PLAY_IT_AS)
    SegmentedControl(AnchorRole.entries.map { it.label }, role.ordinal, { onRole(AnchorRole.entries[it]) }, Modifier.fillMaxWidth())
    if (warning != null) LimitLine(warning, Modifier.padding(top = 8.dp))
}

/** One limit that stands alone, not in a list of marks: "!" close to its words. */
@Composable
internal fun LimitLine(text: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    PixelGlyph(Glyphs.watch, modifier = Modifier.padding(top = 5.dp), height = 10.dp, tint = statusInk(StatusTone.WARN))
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}

/** The anchor's profile: what it brings, what to watch out for, what partners should bring. Each line is one line; empty sections hide. */
@Composable
internal fun AnchorProfileSections(profile: AnchorProfile) {
    if (profile.strengths.isNotEmpty()) ProfileSection({ SectionLabel("What it brings") }) { profile.strengths.forEach { ReasonLine(it, oneLine = true) } }
    if (profile.limits.isNotEmpty()) ProfileSection({ SectionLabel("Watch out for") }) { profile.limits.forEach { ReasonLine(it, oneLine = true) } }
    if (profile.needs.isNotEmpty()) ProfileSection({ SectionLabel("Partners should bring") }) {
        ReasonLine(Reason("anchor:needs", needsLine(profile.needs)), oneLine = true)
    }
}

@Composable
private fun ProfileSection(label: @Composable () -> Unit, lines: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
    label()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { lines() }
}

/** Best 6 controls (spec 2026-12-25 idea 4). */
internal const val LEAVE_OUT = "Leave out"
internal const val MUST_HAVE = "Must have"
internal const val SKIP_TOP = "Skip the 10 most used"
internal const val MUST_HAVE_LIMIT = "Up to 5"

/** What the Leave out and Must have pickers offer: every team species (no Mega forms, the team holds the stone), never the anchor. */
internal fun choiceRoster(data: GameData, anchor: String?): List<Species> {
    val skip = anchor?.let { setOf(it, teamSpeciesOf(data, it)) }.orEmpty()
    return calcRoster(data).filter { !it.isMega && it.id !in skip }
}

/**
 * The "Choose Pokémon" picker as a multi-pick sheet under [title]: the picks first (a tap takes one off), then the searchable
 * [roster], where a tap adds or takes off. With [full] (Must have at its limit) only picked rows can be tapped; [note] says the limit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoicePickerSheet(
    title: String, roster: List<Species>, chosen: List<String>, nameOf: (String) -> String, onToggle: (String) -> Unit, onDismiss: () -> Unit,
    note: String? = null, full: Boolean = false, blocked: Set<String> = emptySet(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    PickerDialog(title, onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (note != null) Text(note, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (chosen.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                LabelGroup(chosen.map(nameOf)) { chosen.forEach { id -> PixelFilterChip(nameOf(id), true, { onToggle(id) }) } }
            }
            PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", onClear = { query = "" })
        }
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            items(shown, key = { it.id }) { s ->
                val on = s.id in chosen
                val enabled = on || !full
                Row(
                    Modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Checkbox) { onToggle(s.id) }.alpha(if (enabled) 1f else 0.38f)
                        .padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PokemonListRow(s.num, displayName(s), s.types, s.spriteId, Modifier.weight(1f).padding(start = 16.dp), note = if (isBlocked(s, blocked)) ({ DontSuggestNote() }) else null)
                    if (on) PixelIcon(PixelIcons.check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (shown.isEmpty()) item {
                Text("No Pokémon to choose here.", Modifier.padding(16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Other picks (spec 2026-12-25 idea 13): replacements for one member of the Best 6 result. */
internal const val OTHER_PICKS = "Other picks"
internal const val YOUR_SWAP = "Your swap"
internal const val NO_OTHER_PICK = "No other pick fits this slot"

/** "On your Don't suggest list" under a name in a list to choose from. */
@Composable
internal fun DontSuggestNote() = Text(ON_DONT_SUGGEST, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
