package app.pokihelp.feature.teams.brainui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToInt

/** The guided build's title (route GUIDED) and its entry beside Build around. */
internal const val STEP_BY_STEP = "Step by step"
internal const val GUIDED_NEXT = "Next"
internal const val GUIDED_AUTO = "Auto the rest"
internal const val GUIDED_PICK_ANCHOR = "Pick a Pokémon"
internal const val GUIDED_SAVE = "Save team"
internal const val GUIDED_OPEN = "Open team"
internal const val GUIDED_ADD = "Add"
internal const val GUIDED_ADDED = "Added"

/** The ruler's short labels, one per step, short enough for five on a phone at 1.3× text. */
internal fun rulerLabel(step: GuidedStep): String = when (step) {
    GuidedStep.ANCHOR -> "Anchor"
    GuidedStep.COVERS -> "Covers"
    GuidedStep.WEAK -> "Weak"
    GuidedStep.MODE -> "Mode"
    GuidedStep.FILL -> "Fill"
}

/** Each step's eyebrow over its own lines. */
internal fun stepTitle(step: GuidedStep): String? = when (step) {
    GuidedStep.ANCHOR -> null
    GuidedStep.COVERS -> "What it covers"
    GuidedStep.WEAK -> "Weak spots"
    GuidedStep.MODE -> null
    GuidedStep.FILL -> "Still open"
}

/**
 * The pinned bar's buttons, one gold action first: Pick a Pokémon before an anchor; Next with Auto the rest on steps 1 to 4; on Fill, Auto
 * the rest while places are empty, then Save team, then Open team once saved. None while Auto the rest runs.
 */
internal fun guidedBar(ui: GuidedUi): List<String> = when {
    ui.progress != null -> emptyList()
    ui.team[0].speciesId == null -> listOf(GUIDED_PICK_ANCHOR)
    ui.step != GuidedStep.FILL -> if (ui.full) listOf(GUIDED_NEXT) else listOf(GUIDED_NEXT, GUIDED_AUTO)
    !ui.full -> listOf(GUIDED_AUTO)
    ui.savedId != null -> listOf(GUIDED_OPEN)
    else -> listOf(GUIDED_SAVE)
}

/** The top bar's "?" for the guided build. */
internal val GuidedHelp = HelpTopic(
    STEP_BY_STEP,
    listOf(
        "Build the way players do: pick the main Pokémon, see what it covers and what threatens it, then add partners for each need.",
        PLAY_IT_AS_HELP,
        "Pull it away: Follow Me, Rage Powder, Storm Drain or Lightning Rod draw single-target attacks. Spread attacks still hit; Wide Guard stops those.",
        "Switch in: partners that take 35% or less (or nothing) from the attacks that threaten it, best when they beat the attacker back.",
        "Switch loop: two Pokémon that each switch into the other's threats.",
        "Auto the rest keeps your picks and fills the empty places. Tap a partner in the team row to take it out.",
    ),
)

/** Route GUIDED: the guided build around [around] (a species or Mega form id), or from step 1's picker. */
@Composable
fun GuidedBuildScreen(data: GameData, onOpenTeam: (String) -> Unit, around: String? = null) {
    val container = LocalAppContainer.current
    val vm: GuidedBuildViewModel = viewModel(
        key = "guided-${data.dataVersion}-$around",
        factory = viewModelFactory {
            initializer {
                GuidedBuildViewModel(
                    container.brainHub.brains(data), container.teams, initialAnchor = around?.takeIf { it in data.speciesById },
                    nameOf = { displayName(data, it) },
                )
            }
        },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    TitleInTopBar(STEP_BY_STEP)
    HelpInTopBar(GuidedHelp)
    BackHandler(enabled = ui.step != GuidedStep.ANCHOR) { vm.back() }
    var barHeight by remember { mutableIntStateOf(0) }
    val bar = guidedBar(ui)
    val barPad = if (bar.isEmpty()) 0.dp else with(LocalDensity.current) { barHeight.toDp() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        GuidedContent(
            ui, data, Modifier.padding(bottom = barPad),
            onChangeAnchor = { choosing = true }, onStep = vm::goTo, onAdd = vm::add, onRemove = vm::remove, onCancel = vm::cancel, onRole = vm::setRole,
        )
        if (bar.isNotEmpty()) BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height }) {
            bar.forEachIndexed { i, label ->
                val style = if (i == 0) PixelButtonStyle.Primary else PixelButtonStyle.Secondary
                val action: () -> Unit = when (label) {
                    GUIDED_PICK_ANCHOR -> ({ choosing = true })
                    GUIDED_NEXT -> vm::next
                    GUIDED_AUTO -> vm::autoRest
                    GUIDED_SAVE -> ({ vm.save(onOpenTeam) })
                    else -> ({ ui.savedId?.let(onOpenTeam) })
                }
                val icon = when (label) {
                    GUIDED_AUTO -> PixelIcons.sparkle
                    GUIDED_SAVE -> PixelIcons.plus
                    GUIDED_OPEN -> PixelIcons.teams
                    else -> null
                }
                PixelButton(label, action, Modifier.weight(1f), style = style, icon = icon, maxLines = 1)
            }
        }
    }
    if (choosing) {
        val roster = remember(data) { calcRoster(data) }
        SpeciesPickerSheet(roster, { id -> choosing = false; vm.setAnchor(id) }, { choosing = false })
    }
}

/** The page under the bar: the step ruler, the team row, then the step's own content. Stateless, for the screen, previews and goldens. */
@Composable
internal fun GuidedContent(
    ui: GuidedUi, data: GameData, modifier: Modifier = Modifier,
    onChangeAnchor: () -> Unit = {}, onStep: (GuidedStep) -> Unit = {}, onAdd: (GuidedPick) -> Unit = {}, onRemove: (Int) -> Unit = {}, onCancel: () -> Unit = {}, onRole: (AnchorRole) -> Unit = {},
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = screenPadding()).padding(top = Spacing.sm, bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        StepRuler(ui.step, ui.reached, onStep)
        if (ui.team[0].speciesId != null) TeamStrip(ui.team, data, onRemove)
        val progress = ui.progress
        if (progress != null) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelProgressBar(progress)
                Text("Filling the rest… ${(progress * 100).roundToInt()}%", style = t.body)
                PixelButton("Cancel", onCancel, style = PixelButtonStyle.Secondary, icon = PixelIcons.close)
            }
            return@Column
        }
        when (ui.step) {
            GuidedStep.ANCHOR -> {
                val id = ui.anchorId
                if (id == null) EmptyState(BittoPose.Idle, "Build like a player", "Pick your Mega or the Pokémon the team is built for. Each step shows what it needs next.")
                else {
                    AnchorCard(data, id, onChangeAnchor)
                    PlayItAsRow(ui.role, ui.roleWarning, onRole)
                    ui.team[0].takeIf { it.speciesId != null }?.let { Text(buildSummary(it, data), style = t.body, color = muted) }
                }
            }
            else -> Unit
        }
        val score = ui.score
        if (score != null) PixelCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { GradeBlock(gradeView(score), partHighlights(score)) }
        if (ui.lines.isNotEmpty()) {
            stepTitle(ui.step)?.let { SectionLabel(it) }
            PixelCard { ReasonList(ui.lines) }
        }
        if (ui.loading) Text(if (ui.step == GuidedStep.ANCHOR) "Reading its set…" else "Checking partners…", style = t.body, color = muted)
        FewPicksNote(data)
        if (ui.failed) ReasonLine(Reason("guided:failed", "Couldn't work this out. Try again.", 0.0, Tone.WARN))
        ui.lanes.forEach { lane -> LaneSection(lane, ui.team, data, ui.ownedMarked, onAdd) }
        if (ui.saveFailed) ReasonLine(Reason("guided:savefail", "Couldn't save the team. Try again.", 0.0, Tone.WARN))
    }
}

/** Five steps in one row: done ones in the accent, the open one in ink and bold, later ones muted; a reached step is tappable. */
@Composable
private fun StepRuler(step: GuidedStep, reached: GuidedStep, onStep: (GuidedStep) -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GuidedStep.entries.forEach { s ->
            val open = s == step
            val canGo = s.ordinal <= reached.ordinal && !open
            val color = when {
                open -> c.onSurface
                s.ordinal <= reached.ordinal -> c.primary
                else -> c.outlineVariant
            }
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) { selected = open; contentDescription = "Step ${s.ordinal + 1} of ${GuidedStep.entries.size}, ${s.label}" }
                    .then(if (canGo) Modifier.pixelClickable(role = Role.Tab, onClickLabel = "Go to ${s.label}") { onStep(s) } else Modifier),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.fillMaxWidth().height(if (open) 4.dp else 3.dp).background(color))
                OneLineText(
                    "${s.ordinal + 1} ${rulerLabel(s)}",
                    style = t.body.copy(fontWeight = if (open) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (open) c.onSurface else c.onSurfaceVariant,
                )
            }
        }
    }
}

/** The six places in one row: the anchor first, then the picks; tap a pick to take it out; empty places are outlined. */
@Composable
private fun TeamStrip(team: List<TeamSlot>, data: GameData, onRemove: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        team.forEachIndexed { i, s ->
            val form = battleSpecies(data, s)
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (form != null && i > 0) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Take out ${displayName(form)}") { onRemove(i) } else Modifier)
                    .semantics { contentDescription = form?.let { displayName(it) } ?: "Empty place ${i + 1}" },
                contentAlignment = Alignment.Center,
            ) {
                if (form != null) SpriteSlot(form.spriteId, form.types.first(), Sprites.inline, shiny = s.shiny, contentDescription = null)
                else Box(Modifier.size(Sprites.inline).border(1.dp, c.outlineVariant))
            }
        }
    }
}

/** One lane: its eyebrow, then its picks in one card with dividers (or the note when it has none). */
@Composable
private fun LaneSection(lane: GuidedLaneView, team: List<TeamSlot>, data: GameData, ownedMarked: Boolean, onAdd: (GuidedPick) -> Unit) {
    SectionLabel(lane.lane.label)
    if (lane.picks.isEmpty()) {
        lane.note?.let { ReasonLine(Reason("lane:empty", it), oneLine = false) }
        return
    }
    val full = team.none { it.speciesId == null }
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
        lane.picks.forEachIndexed { i, p ->
            if (i > 0) PixelDivider()
            PickRow(p, data, added = team.any { it.speciesId == p.candidate.speciesId }, canAdd = !full, ownedMarked = ownedMarked, onAdd = { onAdd(p) })
        }
    }
}

/** A pick: sprite, name (and Not owned, only when some Pokémon are marked owned), its reasons; "Add" on the right, "Added" once it is in the team. */
@Composable
private fun PickRow(p: GuidedPick, data: GameData, added: Boolean, canAdd: Boolean, ownedMarked: Boolean, onAdd: () -> Unit) {
    val t = MaterialTheme.pokiType
    val slot = p.candidate.slot
    val form = battleSpecies(data, slot) ?: return
    val name = displayName(form)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(form.spriteId, form.types.first(), Sprites.inline, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(breakAfterHyphen(name), style = t.cardTitle, maxLines = 1)
                OneLineText(buildSummary(slot, data), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (ownedMarked && !p.candidate.owned && p.candidate.source != BuildSource.OWNED_BUILD) NotOwnedTag()
            PixelButton(
                if (added) GUIDED_ADDED else GUIDED_ADD, onAdd, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                icon = if (added) PixelIcons.check else PixelIcons.plus, enabled = !added && canAdd, maxLines = 1,
                spokenText = if (added) "$name added" else "Add $name",
            )
        }
        ReasonList(p.reasons)
    }
}

// ---------------------------------------------------------------- previews (the handoff's Garchomp and Incineroar)

private val previewAnchor = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(0, 32, 0, 0, 2, 32), listOf("earthquake", "protect", null, null))
private val previewPick = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 16, 0, 18, 0), listOf("fakeout", "protect", null, null))

internal fun previewGuidedUi(step: GuidedStep, full: Boolean = false): GuidedUi {
    val pick = GuidedPick(
        Candidate(previewPick, false, BuildSource.TEAM_SLOT), if (step == GuidedStep.MODE) GuidedLane.SUPPORT else GuidedLane.SWITCH_IN,
        listOf(
            Reason("a", "Switches into Rillaboom's Wood Hammer: takes 28%, beats it: OHKO with Flare Blitz", 0.0, Tone.GOOD),
            Reason("b", "Switch loop: Garchomp and Incineroar: Garchomp comes back on Raichu's Thunderbolt, immune (Ground)", 0.0, Tone.GOOD),
            Reason("c", "Job: Fake Out · Intimidate · beats 9 of the top 20", 0.0, Tone.GOOD),
        ), 4.2,
    )
    val lines = when (step) {
        GuidedStep.COVERS -> listOf(
            Reason("1", "Attacks: Ground (Earthquake)"), Reason("2", "OHKOs 4 of the top 20: Incineroar (Earthquake), Heatran, Gholdengo, Kingambit", 0.0, Tone.GOOD),
            Reason("3", "Walls it: Talonflame (immune), Rotom-Wash (immune)", 0.0, Tone.WARN),
        )
        GuidedStep.WEAK -> listOf(Reason("1", "Ice ×4: 3 of the top 20 carry it · Froslass Blizzard: OHKO · Baxcalibur Icicle Crash: OHKO +1", 0.0, Tone.BAD))
        GuidedStep.FILL -> listOf(Reason("1", "No super-effective hit on Kingambit (Fighting, Ground or Fire would)", 0.0, Tone.WARN))
        else -> emptyList()
    }
    val team = listOf(previewAnchor) + (if (full) List(TEAM_SIZE - 1) { previewPick } else listOf(TeamSlot()) + List(TEAM_SIZE - 2) { TeamSlot() })
    val lanes = if (full || step == GuidedStep.ANCHOR || step == GuidedStep.COVERS) emptyList()
    else listOf(GuidedLaneView(if (step == GuidedStep.MODE) GuidedLane.SUPPORT else if (step == GuidedStep.FILL) GuidedLane.FILL else GuidedLane.SWITCH_IN, listOf(pick)))
    return GuidedUi(step, step, "garchomp", team, lines, lanes)
}

@Composable
private fun GuidedPreview(step: GuidedStep, dark: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface { GuidedContent(previewGuidedUi(step), previewTeamData) }
}

@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedAnchorLight() = GuidedPreview(GuidedStep.ANCHOR)
@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedCoversLight() = GuidedPreview(GuidedStep.COVERS)
@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedWeakLight() = GuidedPreview(GuidedStep.WEAK)
@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF121430) @Composable private fun GuidedWeakDark() = GuidedPreview(GuidedStep.WEAK, dark = true)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun GuidedWeakLarge() = GuidedPreview(GuidedStep.WEAK)
@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedModeLight() = GuidedPreview(GuidedStep.MODE)
@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF121430) @Composable private fun GuidedModeDark() = GuidedPreview(GuidedStep.MODE, dark = true)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun GuidedFillLarge() = GuidedPreview(GuidedStep.FILL)
