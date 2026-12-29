package app.pokihelp.feature.teams.brainui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestKind
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.FoeMatchup
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.cardSubLine
import app.pokihelp.ui.LocalAppContainer
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * H10, route BEST_SIX: the strongest team from the Pokémon you have, and why (spec 8.5). With an anchor ([around] from the route, or
 * picked here) it is Build around (spec 2026-12-25): the team keeps that Pokémon and its profile shows before the build.
 */
@Composable
fun BestSixScreen(
    data: GameData, onOpenTeam: (String) -> Unit, onOpenCollection: () -> Unit, around: String? = null,
    /** The guided build ("Step by step", guided spec G1) around the anchor shown (or from its own picker); null hides the entry. */
    onStepByStep: ((String?) -> Unit)? = null,
) {
    val container = LocalAppContainer.current
    val vm: BestSixViewModel = viewModel(
        key = "bestsix-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                BestSixViewModel(
                    container.brainHub.brains(data), container.collection.state, container.teams,
                    initialAnchor = around?.takeIf { it in data.speciesById }, nameOf = { displayName(data, it) },
                    // "Skip the 10 most used": the usage the other screens read, for the format in Settings, Megas as their team species.
                    usageIds = combine(container.meta.bestUsageFlow(data), container.preferences.format) { pair, f ->
                        topUsageIds(pair.of(f == BattleFormat.DOUBLES).format, { teamSpeciesOf(data, it) })
                    },
                    baseOf = { teamSpeciesOf(data, it) },
                )
            }
        },
    )
    val anchor by vm.anchor.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val role by vm.role.collectAsStateWithLifecycle()
    val roleWarning by vm.roleWarning.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    TitleInTopBar(bestSixTitle(anchor))
    if (anchor != null) HelpInTopBar(BuildAroundHelp) else HelpInTopBar(BestSixHelp)
    // Picked here from Best 6: Back goes back to Best 6. Opened around a Pokémon (the Pokémon page): Back leaves as usual.
    BackHandler(enabled = anchor != null && around == null) { vm.setAnchor(null) }
    val state by vm.state.collectAsStateWithLifecycle()
    val owned by vm.ownedCount.collectAsStateWithLifecycle()
    val ownedOnly by vm.ownedOnly.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val savedId by vm.savedId.collectAsStateWithLifecycle()
    val swapped by vm.swapped.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()
    val undo by vm.undo.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // A hand swap says what changed and can be taken back; a newer one replaces the bar.
    LaunchedEffect(undo) {
        val swap = undo ?: return@LaunchedEffect
        val text = swapText(swap.into, swap.out) { displayName(data, it) }
        if (snackbar.showSnackbar(text, "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.undoSwap(swap) else vm.swapSeen(swap)
    }
    var picking by rememberSaveable { mutableStateOf<PickMode?>(null) }
    val leaveOut by vm.leaveOut.collectAsStateWithLifecycle()
    val mustHave by vm.mustHave.collectAsStateWithLifecycle()
    val skipTop by vm.skipTop.collectAsStateWithLifecycle()
    val topUsage by vm.topUsage.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // The switch names where "most used" comes from; no usage, no switch.
    // The Top N the teams are scored against: opening Best 6 asks for those foes' live sets, so the brain can read them live.
    val topN by container.preferences.teamFoeCount.collectAsStateWithLifecycle(app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT)
    val usageSource = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, topN, fetch = true)?.let(::bestShortSource)?.takeIf { topUsage.isNotEmpty() }
    var choice by rememberSaveable { mutableStateOf<String?>(null) } // LEAVE_OUT or MUST_HAVE while its sheet is open
    var sharing by rememberSaveable { mutableStateOf(false) } // the Built around card's sheet
    var barHeight by remember { mutableIntStateOf(0) } // the pinned bar's measured height, so the page never hides under it
    val phase = when (state) {
        is BestSixState.Idle -> BestSixPhase.IDLE
        is BestSixState.Running -> BestSixPhase.RUNNING
        is BestSixState.Done -> BestSixPhase.DONE
        is BestSixState.Failed -> BestSixPhase.FAILED
    }
    val bar = bestSixBar(phase, saved = savedId != null)
    // No bar while running, so nothing to pad for.
    val barPad = if (bar.isEmpty()) 0.dp else with(LocalDensity.current) { barHeight.toDp() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = barPad + Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val idle = phase == BestSixPhase.IDLE || phase == BestSixPhase.FAILED
            val pick = anchor
            if (pick != null) {
                // Build around: the anchor first, then (before a build) what it brings, its limits and what partners should bring.
                AnchorCard(data, pick) { choosing = true }
                PlayItAsRow(role, roleWarning, vm::setRole)
                val p = profile
                if (idle && p != null) AnchorProfileSections(p)
            }
            // With nothing owned the "No Pokémon yet" state below is the one empty state.
            // Wave 3 item 6: past the empty state the intro is behind the top bar's "?", not a paragraph over the result.
            else if (idle && owned != 0) EmptyState(BittoPose.Idle, "Build the strongest team you can", BEST_SIX_INTRO)
            if (idle) FewPicksNote(data)
            val count = owned
            // With nothing marked the switch has nothing to limit, so it waits until there is.
            if (count != 0) OwnedOnlyRow(ownedOnly, vm::setOwnedOnly)
            if (pick == null && idle) BuildAroundRow { choosing = true }
            if (idle) BestSixControls(
                leaveOut.size, mustHave.size, skipTop, usageSource,
                onLeaveOut = { choice = LEAVE_OUT }, onMustHave = { choice = MUST_HAVE }, onSkipTop = vm::setSkipTop,
            )
            when {
                // Once a team is built (or a profile fills the page) the big empty state would push it down: one line says where the six came from.
                count == 0 && (!idle || pick != null) -> ReasonLine(Reason("none-marked", noOwnedLine(pick != null)))
                count == 0 -> EmptyState(BittoPose.Searching, NO_OWNED_TITLE, NO_OWNED_BODY) {
                    PixelButton("My Pokémon", onOpenCollection, style = PixelButtonStyle.Secondary, spokenText = "Open My Pokémon")
                }
                count != null && count < 6 && ownedOnly -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ReasonLine(Reason("few", "You have $count Pokémon. The rest are filled from all Pokémon and marked Not owned."))
                    PixelButton("My Pokémon", onOpenCollection, style = PixelButtonStyle.Secondary, spokenText = "Open My Pokémon")
                }
            }
            when (val s = state) {
                is BestSixState.Running -> Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelProgressBar(s.progress)
                    Text("Checking teams… ${(s.progress * 100).roundToInt()}%", style = MaterialTheme.pokiType.body)
                    PixelButton("Cancel", vm::cancel, style = PixelButtonStyle.Secondary, icon = PixelIcons.close)
                }
                else -> {
                    if (s is BestSixState.Failed) BrainUnavailable()
                    if (s is BestSixState.Done) Result(
                        s.team, data, saveFailed, anchored = anchor != null, swapped, vm::alternatives, vm::swapIn, onPick = { picking = it }, onKind = vm::showKind,
                        // Wisp idea 16: a team built around a Pokémon shares as a card. Secondary: Save team stays the gold action.
                        onShare = if (anchor != null) ({ sharing = true }) else null,
                        whyNot = { WhyNotRow(engine, data, s.team.slots, null, vm.keptSlots(s.team), onUse = vm::useAnyway) },
                    )
                }
            }
        }
        // With nothing marked, Build uses all Pokémon, and the empty state says so.
        if (bar.isNotEmpty()) BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height }) {
            val saved = savedId
            if (phase == BestSixPhase.DONE && saved != null) {
                PixelButton("Open team", { onOpenTeam(saved) }, Modifier.weight(1f), icon = PixelIcons.teams, shorter = listOf("Open"), spokenText = "Open the saved team")
                PixelButton("Build again", vm::build, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = "Build again")
            } else if (phase == BestSixPhase.DONE) {
                PixelButton("Save team", { vm.save(onOpenTeam) }, Modifier.weight(1f), icon = PixelIcons.plus, shorter = listOf("Save"), spokenText = "Save as new team")
                PixelButton("Build again", vm::build, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = "Build again")
            } else {
                PixelButton("Build team", vm::build, Modifier.weight(1f), icon = PixelIcons.sparkle, spokenText = "Build my team")
                // Guided spec G1: the one-shot build stays the gold action; Step by step is the secondary one beside it.
                if (onStepByStep != null) PixelButton(STEP_BY_STEP, { onStepByStep(anchor) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = "Build step by step")
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = barPad))
    }
    val done = (state as? BestSixState.Done)?.team
    val shareAnchor = anchor
    if (sharing && done != null && shareAnchor != null) AroundCardSheet(done, data, shareAnchor, engine, format, role) { sharing = false }
    val mode = picking
    if (mode != null && done != null) MemberPickSheet(mode, done, data, anchored = anchor != null, onDismiss = { picking = null }) { ids ->
        picking = null
        if (mode == PickMode.WITHOUT) vm.rebuildWithout(ids) else vm.rebuildKeeping(ids)
    }
    // Leave out and Must have: the same picker, many at a time, team species only and never the anchor.
    val open = choice
    if (open != null) {
        val roster = remember(data, anchor) { choiceRoster(data, anchor) }
        val must = open == MUST_HAVE
        ChoicePickerSheet(
            open, roster, if (must) mustHave else leaveOut, { displayName(data, it) },
            onToggle = if (must) vm::toggleMustHave else vm::toggleLeaveOut, onDismiss = { choice = null },
            note = if (must) MUST_HAVE_LIMIT else null, full = must && mustHave.size >= MUST_HAVE_MAX,
        )
    }
    // One picker for Best 6's "Build around a Pokémon" and the anchor's Change: every legal Pokémon, Mega forms too.
    if (choosing) {
        val roster = remember(data) { calcRoster(data) }
        SpeciesPickerSheet(roster, { id -> choosing = false; vm.setAnchor(id) }, { choosing = false })
    }
}

/** The bar after a hand swap: "Sylveon is in for Politoed". */
internal fun swapText(into: String, out: String?, nameOf: (String) -> String): String = if (out == null) "${nameOf(into)} is in" else "${nameOf(into)} is in for ${nameOf(out)}"

internal enum class PickMode { WITHOUT, KEEP }

private const val BEST_SIX_INTRO = "Builds the strongest team from the Pokémon you have, and says why."

/** Best 6's "?" in the top bar. */
internal val BestSixHelp = HelpTopic(
    "Best 6",
    listOf(
        BEST_SIX_INTRO,
        "Only my Pokémon limits it to the ones you marked; the rest come from all Pokémon, marked Not owned.",
        "Strongest scores highest. Safest has the smallest worst matchup. Different plays less used Pokémon.",
        "Leave out and Must have steer the build. Build around starts from one Pokémon.",
    ),
)
internal const val NO_OWNED_TITLE = "No Pokémon marked yet"
internal const val NO_OWNED_BODY = "Build team picks from all Pokémon for now. Mark the ones you have to build from them."
internal const val NO_OWNED_LINE = "No Pokémon marked, so all six come from all Pokémon."
internal const val NO_OWNED_AROUND_LINE = "No Pokémon marked, so its partners come from all Pokémon."

/** The no-owned note: with an anchor the user chose one Pokémon, so only the partners come from all Pokémon. */
internal fun noOwnedLine(around: Boolean) = if (around) NO_OWNED_AROUND_LINE else NO_OWNED_LINE

/**
 * Whether a pick shows "Not owned" (coordinator 2026-12-27): only when the team mixes owned and not owned picks. With none owned the
 * info line already says "none owned", and the tag on every row is noise.
 */
internal fun notOwnedTagShown(notOwned: Int): Boolean = notOwned in 1..5

/**
 * UI wave B31: the result card's one info line, "Checked 4,391 teams · none owned" ("3 of 6 owned"; nothing when all six are
 * owned); [timedOutAfter] ("2.0") says the search stopped at its time limit.
 */
internal fun bestSixInfoLine(evaluated: Int, notOwned: Int, timedOutAfter: String? = null): String = listOfNotNull(
    "Checked ${NumberFormat.getIntegerInstance(Locale.US).format(evaluated)} teams",
    timedOutAfter?.let { "stopped at $it s" },
    when (notOwned) { 0 -> null; 6 -> "none owned"; else -> "${6 - notOwned} of 6 owned" },
).joinToString(" · ")

/** Where Best 6 is, from the view model's state. */
internal enum class BestSixPhase { IDLE, RUNNING, DONE, FAILED }

/** The pinned bar's buttons: one gold action per phase, none while running; once [saved], Open team replaces Save team. */
internal fun bestSixBar(phase: BestSixPhase, saved: Boolean = false): List<String> = when (phase) {
    BestSixPhase.IDLE, BestSixPhase.FAILED -> listOf("Build team")
    BestSixPhase.RUNNING -> emptyList()
    BestSixPhase.DONE -> listOf(if (saved) "Open team" else "Save team", "Build again")
}

@Composable
private fun OwnedOnlyRow(checked: Boolean, onChange: (Boolean) -> Unit) = SectionCard(null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Only my Pokémon", style = MaterialTheme.pokiType.cardTitle)
            Text("Off lets all Pokémon in.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelSwitch(checked, null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Result(
    team: BestTeam, data: GameData, saveFailed: Boolean, anchored: Boolean, swapped: Set<Int>,
    alternatives: (Int) -> StateFlow<Load<List<OtherPick>>>, onSwap: (Int, OtherPick) -> Unit, onPick: (PickMode) -> Unit,
    onShare: (() -> Unit)? = null, onKind: (BestKind) -> Unit = {}, whyNot: @Composable () -> Unit = {},
) {
    KindRow(team, onKind)
    PixelCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        GradeBlock(gradeView(team.score), partHighlights(team.score))
        team.worst?.let { ReasonLine(Reason("best6:worst", worstLine(it, team.slots.size), 0.0, Tone.WARN)) }
        // The honest line when the anchor limits every team, or its partners carry it (pivot spec 3).
        team.note?.let { ReasonLine(Reason("best6:note", it, 0.0, Tone.WARN)) }
        team.plan?.let { RolePlanLines(it) }
        // UI wave B31: one muted line, no glyph ("Checked 4,391 teams · none owned").
        Text(
            bestSixInfoLine(team.evaluated, team.notOwnedCount, if (team.timedOut) seconds(BEST_SIX_BUDGET_MS) else null),
            Modifier.padding(top = Spacing.xs), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val members = team.members.sortedBy { it.slotIndex }
    @Composable fun Card(pick: MemberPick, modifier: Modifier = Modifier) =
        MemberCard(pick, team, data, anchored, pick.slotIndex in swapped, { alternatives(pick.slotIndex) }, { onSwap(pick.slotIndex, it) }, modifier)
    if (LocalWidthClass.current == WidthClass.Expanded) {
        members.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                pair.forEach { Card(it, Modifier.weight(1f)) }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    } else members.forEach { Card(it) }
    whyNot()
    if (saveFailed) ReasonLine(Reason("savefail", "Couldn't save the team. Try again."))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PixelButton("Try without…", { onPick(PickMode.WITHOUT) }, style = PixelButtonStyle.Secondary, shorter = listOf("Without…"), spokenText = "Try again without…")
        PixelButton("Keep…", { onPick(PickMode.KEEP) }, style = PixelButtonStyle.Secondary, spokenText = "Keep and rebuild")
        if (onShare != null) PixelButton(AROUND_SHARE, onShare, style = PixelButtonStyle.Secondary, icon = ShareIcons.image, spokenText = "Share as a picture")
    }
}

/** "Worst matchup: Heatran, 1 of 6 beats it". */
internal fun worstLine(worst: FoeMatchup, size: Int): String = "Worst matchup: ${worst.foe.name}, " + when (val n = worst.beatenBy.size) {
    0 -> "none of $size beats it"
    1 -> "1 of $size beats it"
    else -> "$n of $size beat it"
}

/** Under a kind the build has no team of its own for: Strongest is that team too. */
internal const val SAME_AS_STRONGEST = "Same as Strongest"

/**
 * Strongest, Safest and Different in one row of three equal cells, each with its grade and score; the one on screen wears the selection
 * look. A kind with no team of its own is quiet and says [SAME_AS_STRONGEST].
 */
@Composable
private fun KindRow(team: BestTeam, onKind: (BestKind) -> Unit) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val quiet = disabledLook(c)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BestKind.entries.forEach { kind ->
            val x = if (kind == team.kind) team else team.alternatives.firstOrNull { it.kind == kind }
            val on = x === team
            val ink = if (x == null) quiet.content else if (on) pick.content else c.onSurface
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(on, enabled = x != null, role = Role.RadioButton) { if (!on) onKind(kind) }
                    .pixelSurface(PixelShapes.c4, if (x == null) quiet.fill else if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, if (x == null) quiet.border else c.outline)
                    .semantics(mergeDescendants = true) { contentDescription = "${kind.label}, ${x?.let { gradeView(it.score).spoken } ?: SAME_AS_STRONGEST}" }
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (on) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
                Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    OneLineText(kind.label, style = t.body.copy(fontWeight = FontWeight.SemiBold), color = ink)
                    if (x != null) OneLineText("${x.score.grade?.label ?: "–"} ${x.score.total.roundToInt()}", style = t.body, color = ink)
                    else Text(SAME_AS_STRONGEST, style = t.caption, color = ink, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

/** The Build around picture in its preview: the anchor's set, its partners with their first reason, and who threatens it. */
@Composable
private fun AroundCardSheet(team: BestTeam, data: GameData, anchor: String, brain: TeamBrain?, format: BattleFormat?, role: AnchorRole, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val name = displayName(data, anchor)
    val sub = cardSubLine(format, data.regulation, null)
    val spoken = remember(team, name) { "Build around $name: " + team.members.sortedBy { it.slotIndex }.mapNotNull { m -> team.slots.getOrNull(m.slotIndex)?.speciesId?.let { displayName(data, it) } }.joinToString(", ") }
    CardShareSheet(
        spoken, listOf(team, name, format, role, brain),
        { dark ->
            val card = withContext(Dispatchers.Default) {
                aroundCardContent(team, data, name, brain?.let { b -> aroundThreats(b, team.slots[0]) { ensureActive() } }.orEmpty(), sub, role)
            }
            renderAroundCard(context, checkNotNull(card) { "unknown anchor" }, dark)
        },
        "Build around $name", "Share team picture", "around-card.png",
        // No snackbar on this screen: a failed share shows as a note in the preview.
        onMessage = null, onDismiss = onDismiss,
    )
}

/** The default budget from [BestSixOptions]. */
private val BEST_SIX_BUDGET_MS = BestSixOptions().budgetMs

private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberCard(
    pick: MemberPick, team: BestTeam, data: GameData, anchored: Boolean, swappedIn: Boolean,
    alternatives: () -> StateFlow<Load<List<OtherPick>>>, onSwap: (OtherPick) -> Unit, modifier: Modifier = Modifier,
) {
    val slot = team.slots.getOrNull(pick.slotIndex) ?: pick.candidate.slot
    val species = slot.speciesId?.let(data.speciesById::get) ?: return
    val t = MaterialTheme.pokiType
    PixelCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, shiny = slot.shiny, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(breakAfterHyphen(displayName(species)), Modifier.realName(displayName(species)), style = t.cardTitle)
                    // The engine keeps the anchor in slot 0.
                    if (anchored && pick.slotIndex == 0) YourPickTag()
                    if (swappedIn) YourSwapTag()
                    if (!pick.candidate.owned && notOwnedTagShown(team.notOwnedCount)) NotOwnedTag()
                }
                pick.candidate.buildLabel?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        Text(buildSummary(slot, data), style = t.body)
        // A partner says first why it suits the anchor ("Covers its Ice weakness"), then what it adds to the team.
        ReasonList(memberReasons(pick, memberFitNote(data, team.slots, pick.slotIndex)), max = 3)
        // Other Pokémon that could take this slot; the anchor stays, so its card has none.
        if (!(anchored && pick.slotIndex == 0)) OtherPicks(data, displayName(species), team, alternatives, onSwap)
    }
}

/** Multi-select of the six: leave them out ("Try again without…") or keep them ("Keep and rebuild"). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MemberPickSheet(mode: PickMode, team: BestTeam, data: GameData, anchored: Boolean, onDismiss: () -> Unit, onBuild: (Set<String>) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // The anchor (slot 0) always stays, so it is never offered to leave out or to keep.
    val ids = remember(team, anchored) { team.slots.mapNotNull { it.speciesId }.let { if (anchored) it.drop(1) else it } }
    PixelBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(if (mode == PickMode.WITHOUT) "Try again without…" else "Keep and rebuild", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            Text(
                if (mode == PickMode.WITHOUT) "Pick the Pokémon to leave out." else "Pick the Pokémon to keep. The rest are built around them.",
                style = MaterialTheme.pokiType.body,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                LabelGroup(ids.map { displayName(data, it) }) {
                    ids.forEach { id ->
                        val on = id in chosen
                        PixelFilterChip(displayName(data, id), on, { chosen = if (on) chosen - id else chosen + id })
                    }
                }
            }
            PixelButton("Build again", { onBuild(chosen.toSet()) }, Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty(), icon = PixelIcons.sparkle)
        }
    }
}
