package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.filterRoster
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.calc.ExpandRow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.domain.brain.BestTeam
import kotlinx.coroutines.flow.StateFlow

/** Build around (spec 2026-12-25): Best 6 with one chosen Pokémon kept and partners picked for it. */
internal const val BUILD_AROUND_TITLE = "Build around"
internal const val BUILD_AROUND_ROW = "Build around a Pokémon"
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

/** Best 6 idle, no anchor: opens the species picker. One 48 dp card with the teams icon and a chevron. */
@Composable
internal fun BuildAroundRow(onClick: () -> Unit) = PixelCard(onClick = onClick, chevron = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.teams, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(BUILD_AROUND_ROW, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The anchor: sprite, name and types, with a "Change" text action that opens the species picker. */
@Composable
internal fun AnchorCard(data: GameData, anchorId: String, onChange: () -> Unit) {
    val species = data.speciesById[anchorId] ?: return
    val name = displayName(species)
    val t = MaterialTheme.pokiType
    PixelCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TypeChipFlow { species.types.forEach { TypeChip(it) } }
            }
            // A text action, not a second button: the gold Build team in the bar stays the one action.
            Box(
                Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onChange).semantics { contentDescription = "Change $name" }
                    .padding(horizontal = Spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text("Change", style = t.body, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "Play it as": the four roles in one row, and under it why the chosen one does not suit the anchor. */
@Composable
internal fun PlayItAsRow(role: AnchorRole, warning: String?, onRole: (AnchorRole) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    SectionLabel(PLAY_IT_AS)
    SegmentedControl(AnchorRole.entries.map { it.label }, role.ordinal, { onRole(AnchorRole.entries[it]) }, Modifier.fillMaxWidth())
    if (warning != null) ReasonLine(Reason("role:warning", warning, 0.0, Tone.WARN))
}

/** Who leads and who waits in the back when the anchor plays a chosen role: "Lead: Incineroar + Whimsicott". */
@Composable
internal fun RolePlanLines(plan: GamePlan) = Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    val t = MaterialTheme.pokiType.body
    plan.leads.firstOrNull()?.let { Text("Lead: ${it.names}", style = t) }
    plan.back?.let { Text("Back: ${it.names}", style = t) }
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

/** The anchor's member card tag. */
@Composable
internal fun YourPickTag(modifier: Modifier = Modifier) = StatusBadge(YOUR_PICK, PixelIcons.star, StatusTone.GOOD, modifier)

/** Best 6 controls (spec 2026-12-25 idea 4): chips and their sheets, and the switch. */
internal const val LEAVE_OUT = "Leave out"
internal const val MUST_HAVE = "Must have"
internal const val SKIP_TOP = "Skip the 10 most used"
internal const val MUST_HAVE_LIMIT = "Up to 5"

/** A control chip's label: "Leave out", or with picks "Leave out · 2". */
internal fun choiceChipLabel(label: String, count: Int): String = if (count == 0) label else "$label · $count"

/** What the Leave out and Must have pickers offer: every team species (no Mega forms, the team holds the stone), never the anchor. */
internal fun choiceRoster(data: GameData, anchor: String?): List<Species> {
    val skip = anchor?.let { setOf(it, teamSpeciesOf(data, it)) }.orEmpty()
    return calcRoster(data).filter { !it.isMega && it.id !in skip }
}

/**
 * Best 6 idle: one row of compact chips, "Leave out" and "Must have" (each opens its sheet and shows its count), then the
 * "Skip the 10 most used" switch with its usage source ([source] null: no usage, so no switch).
 */
@Composable
internal fun BestSixControls(
    leaveOut: Int, mustHave: Int, skipTop: Boolean, source: String?,
    onLeaveOut: () -> Unit, onMustHave: () -> Unit, onSkipTop: (Boolean) -> Unit,
) = SectionCard(null) {
    val labels = listOf(choiceChipLabel(LEAVE_OUT, leaveOut), choiceChipLabel(MUST_HAVE, mustHave))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        LabelGroup(labels) {
            // Two short chips fit at 360 dp; on a narrower line the arrow opens the one that is hidden.
            OneRowChips(2, { "$MUST_HAVE, $it more" }, onMustHave) {
                PixelFilterChip(labels[0], leaveOut > 0, onLeaveOut, opensList = true, role = Role.Button)
                PixelFilterChip(labels[1], mustHave > 0, onMustHave, opensList = true, role = Role.Button)
            }
        }
        if (source != null) Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(skipTop, role = Role.Switch, onValueChange = onSkipTop),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(SKIP_TOP, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(source, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PixelSwitch(skipTop, null)
        }
        // Every team is scored against the shared Top N (the Threats tab's list): one line, its choice in a centred pop-up.
        app.pokihelp.feature.teams.page.TopScopeRow(BEST_SIX_SCOPE)
    }
}

/** What the Top N button beside it means on Best 6 and Build around. */
internal const val BEST_SIX_SCOPE = "Teams are scored against the top threats, as on Threats"

/**
 * The "Choose Pokémon" picker as a multi-pick sheet under [title]: the picks first (a tap takes one off), then the searchable
 * [roster], where a tap adds or takes off. With [full] (Must have at its limit) only picked rows can be tapped; [note] says the limit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoicePickerSheet(
    title: String, roster: List<Species>, chosen: List<String>, nameOf: (String) -> String, onToggle: (String) -> Unit, onDismiss: () -> Unit,
    note: String? = null, full: Boolean = false,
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
                    PokemonListRow(s.num, displayName(s), s.types, s.spriteId, Modifier.weight(1f).padding(start = 16.dp))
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

/** A member card's tag once the user swapped it in. */
@Composable
internal fun YourSwapTag(modifier: Modifier = Modifier) = StatusBadge(YOUR_SWAP, PixelIcons.swap, StatusTone.NEUTRAL, modifier)

/**
 * One 48 dp "Other picks" row with a chevron inside a member card ([name] is the member). Opened, it asks for [alternatives]
 * (worked out off the main thread, once per [team]) and lists them: sprite, name, team score change and one reason. A tap swaps
 * that Pokémon in. Skeleton rows while loading; [NO_OTHER_PICK] when nothing fits.
 */
@Composable
internal fun OtherPicks(data: GameData, name: String, team: BestTeam, alternatives: () -> StateFlow<Load<List<OtherPick>>>, onSwap: (OtherPick) -> Unit) {
    // Keyed by the member: a swap brings a new member, and its list starts closed.
    var open by rememberSaveable(name) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExpandRow(OTHER_PICKS, open, { open = !open }, what = "other picks for $name")
        if (open) {
            val load by remember(team) { alternatives() }.collectAsStateWithLifecycle()
            when (val l = load) {
                is Load.Loading -> SkeletonRows(count = 2)
                is Load.Failed -> Text(UNAVAILABLE, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is Load.Ready -> if (l.value.isEmpty()) {
                    Text(NO_OTHER_PICK, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else l.value.forEach { OtherPickRow(data, it) { onSwap(it) } }
            }
        }
    }
}

/** One replacement: sprite, name, its reason and its speed-plan note on one line each, the change word at the end; the whole row swaps it in. */
@Composable
private fun OtherPickRow(data: GameData, pick: OtherPick, onSwap: () -> Unit) {
    val species = data.speciesById[pick.speciesId] ?: return
    val name = displayName(species)
    val t = MaterialTheme.pokiType
    val word = changeWord(pick.change)
    val tint = when {
        pick.change > 0 -> MaterialTheme.pokiColors.success
        pick.change < 0 -> MaterialTheme.pokiColors.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Swap in", onClick = onSwap)
            .semantics(mergeDescendants = true) { contentDescription = listOfNotNull("Swap in $name", "team score $word", pick.reason?.text, pick.note?.text).joinToString(", ") },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            pick.reason?.let { Text(it.text, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            pick.note?.let { n ->
                val c = when (n.tone) {
                    Tone.GOOD -> MaterialTheme.pokiColors.success
                    Tone.WARN, Tone.BAD -> MaterialTheme.pokiColors.warning
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(n.text, style = t.body, color = c, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(word, style = t.body, fontWeight = FontWeight.SemiBold, color = tint, maxLines = 1)
    }
}
