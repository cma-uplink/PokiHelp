package app.pokihelp.feature.teams.brainui

import app.pokihelp.feature.teams.share.cardGrade
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.DialogTitle
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.feature.teams.share.cardMembers
import app.pokihelp.feature.teams.share.cardSubLine
import app.pokihelp.feature.teams.share.renderTeamCard
import app.pokihelp.ui.LocalAppContainer
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import app.pokihelp.core.domain.brain.TeamBrain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/**
 * H10, route BEST_SIX: the strongest team from the Pokémon you have, and why (spec 8.5). With an anchor ([around] from the route, or
 * picked here) it is Build around (spec 2026-12-25): the team keeps that Pokémon and its profile shows before the build. The search and
 * what was chosen for it live in the app ([BestSixSearch]), so they go on when this page is left.
 */
@Composable
fun BestSixScreen(
    data: GameData, onOpenTeam: (String) -> Unit, onOpenCollection: () -> Unit, around: String? = null,
    /** The guided build ("Step by step", guided spec G1) around the anchor shown (or from its own picker); null hides the entry. */
    onStepByStep: ((String?) -> Unit)? = null,
) {
    val container = LocalAppContainer.current
    val vm: BestSixViewModel = viewModel(key = bestSixKey(around), factory = viewModelFactory { initializer { BestSixViewModel(container.bestSixSearch, around, createSavedStateHandle()) } })
    DisposableEffect(vm) { vm.shown(true); onDispose { vm.shown(false) } }
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // The Top N the teams are scored against: opening Best 6 asks for those foes' live sets, so the brain can read them live.
    val foes by container.preferences.teamFoeCount.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    val source = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, foes, fetch = true)?.let(::bestShortSource)
    BestSixPage(
        vm.session, data, around, source, foes, { n -> container.appScope.launch { container.preferences.setTeamFoeCount(n) } }, format,
        onOpenTeam, onOpenCollection, onStepByStep,
    ) { FewPicksNote(data) }
}

/** One view model per Pokémon the page is opened around: the same place in the back stack can be given another one. */
internal fun bestSixKey(around: String?) = "best6-$around"

/** The page itself, on the values it shows; [source] names where "most used" comes from. */
@Composable
internal fun BestSixPage(
    session: BestSixSession, data: GameData, around: String?, source: String?, foes: Int, onFoes: (Int) -> Unit, format: BattleFormat?,
    onOpenTeam: (String) -> Unit, onOpenCollection: () -> Unit, onStepByStep: ((String?) -> Unit)?, picksNote: @Composable () -> Unit = {},
) {
    val anchor by session.anchor.collectAsStateWithLifecycle()
    val state by session.state.collectAsStateWithLifecycle()
    val role by session.role.collectAsStateWithLifecycle()
    val profile by session.profile.collectAsStateWithLifecycle()
    val mustHave by session.mustHave.collectAsStateWithLifecycle()
    val leaveOut by session.leaveOut.collectAsStateWithLifecycle()
    val undo by session.undo.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    var choice by rememberSaveable { mutableStateOf<String?>(null) } // LEAVE_OUT or MUST_HAVE while its list is open
    var picking by rememberSaveable { mutableStateOf<PickMode?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    TitleInTopBar(bestSixTitle(anchor))
    if (state !is BestSixState.Running) HelpInTopBar(if (anchor != null) BuildAroundHelp else BestSixHelp)
    // From a result Back goes to the setup, where every choice still stands. A Pokémon picked here goes next; opened around one, Back leaves as usual.
    BackHandler(enabled = state is BestSixState.Done || (anchor != null && around == null && state !is BestSixState.Running)) {
        if (state is BestSixState.Done) session.cancel() else session.setAnchor(null)
    }
    val snackbar = remember { SnackbarHostState() }
    // A hand swap says what changed and can be taken back; a newer one replaces the bar.
    LaunchedEffect(undo) {
        val swap = undo ?: return@LaunchedEffect
        val text = swapText(swap.into, swap.out) { displayName(data, it) }
        if (snackbar.showSnackbar(text, "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) session.undoSwap(swap) else session.swapSeen(swap)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (val s = state) {
            is BestSixState.Done -> {
                val swapped by session.swapped.collectAsStateWithLifecycle()
                val savedId by session.savedId.collectAsStateWithLifecycle()
                val saveFailed by session.saveFailed.collectAsStateWithLifecycle()
                val engine by session.engine.collectAsStateWithLifecycle()
                BestSixResult(
                    BestSixResultState(s.team, anchor != null, swapped, savedId?.let(session::savedName), saveFailed), data, engine,
                    BestSixResultActions(
                        session::alternatives, session::swapIn, session::showKind, { picking = it }, { session.save() }, { sharing = true },
                        { savedId?.let(onOpenTeam) }, session::build,
                    ),
                ) {
                    WhyNotRow(engine, data, s.team.slots, null, session.keptSlots(s.team), onUse = session::useAnyway)
                    if (engine is DefaultTeamBrain) PixelDivider()
                }
            }
            else -> Column(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = screenPadding()).padding(bottom = Spacing.lg),
            ) {
                val brief by session.brief.collectAsStateWithLifecycle()
                if (s is BestSixState.Running) Working(s.progress, fixedSlots(anchor, brief?.slot, mustHave, data), data, session::cancel)
                else {
                    val ownedOnly by session.ownedOnly.collectAsStateWithLifecycle()
                    val skipTop by session.skipTop.collectAsStateWithLifecycle()
                    val topUsage by session.topUsage.collectAsStateWithLifecycle()
                    val owned by session.ownedCount.collectAsStateWithLifecycle()
                    val warning by session.roleWarning.collectAsStateWithLifecycle()
                    val setup = BestSixSetupState(mustHave, leaveOut, ownedOnly, skipTop, source?.takeIf { topUsage.isNotEmpty() }, foes, owned)
                    val act = BestSixSetupActions(
                        { choosing = true }, session::toggleMustHave, session::toggleLeaveOut, { choice = it }, session::setOwnedOnly, session::setSkipTop, onFoes,
                        onOpenCollection, session::build, onStepByStep?.let { go -> { go(anchor) } },
                    )
                    val notes: @Composable () -> Unit = {
                        picksNote()
                        if (s is BestSixState.Failed) EngineFailed(BUILD_FAILED, session::build, Modifier.padding(vertical = Spacing.sm))
                    }
                    val pick = anchor
                    if (pick != null) BuildAroundSetup(data, pick, brief, profile, role, warning, session::setRole, setup, act, notes) else BestSixSetup(setup, data, act, notes)
                }
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
    val done = (state as? BestSixState.Done)?.team
    val brain by session.engine.collectAsStateWithLifecycle()
    if (sharing && done != null) ShareCard(done, data, anchor, brain, format, role) { sharing = false }
    val mode = picking
    if (mode != null && done != null) MemberPickDialog(mode, done, data, anchored = anchor != null, onDismiss = { picking = null }) { ids ->
        picking = null
        if (mode == PickMode.WITHOUT) session.rebuildWithout(ids) else session.rebuildKeeping(ids)
    }
    // Leave out and Must have: the same picker, many at a time, team species only and never the anchor.
    val blocked = remember(brain) { blockedPokemon(brain) }
    val open = choice
    if (open != null) {
        val roster = remember(data, anchor) { choiceRoster(data, anchor) }
        val must = open == MUST_HAVE
        ChoicePickerSheet(
            open, roster, if (must) mustHave else leaveOut, { displayName(data, it) },
            onToggle = if (must) session::toggleMustHave else session::toggleLeaveOut, onDismiss = { choice = null },
            note = if (must) MUST_HAVE_LIMIT else null, full = must && mustHave.size >= MUST_HAVE_MAX, blocked = blocked,
        )
    }
    // One picker for "Build around" and the anchor's Change: every legal Pokémon, Mega forms too.
    if (choosing) {
        val roster = remember(data) { calcRoster(data) }
        SpeciesPickerSheet(roster, { id -> choosing = false; session.setAnchor(id) }, { choosing = false }, noteOf = { s -> if (isBlocked(s, blocked)) ({ DontSuggestNote() }) else null })
    }
}

/** The members the search keeps, for the row above the bar: the anchor with its set, then the must-haves. */
internal fun fixedSlots(anchor: String?, set: TeamSlot?, mustHave: List<String>, data: GameData): List<TeamSlot> =
    listOfNotNull(anchor?.let { set ?: TeamSlot(teamSpeciesOf(data, it)) }) + mustHave.filter { it in data.speciesById }.map { TeamSlot(it) }

/** "Checking teams with Pelipper" while one Pokémon is kept, "… with your 3 picks" for more, else "Checking teams". */
internal fun checkingLine(fixed: List<String>): String = when (fixed.size) {
    0 -> "Checking teams"
    1 -> "Checking teams with ${fixed[0]}"
    else -> "Checking teams with your ${fixed.size} picks"
}

/** The search at work (B7): who is in for sure, what it does and how far it is, and Cancel, which goes back to the setup as it was. */
@Composable
private fun Working(progress: Float, fixed: List<TeamSlot>, data: GameData, onCancel: () -> Unit) {
    SixStrip(fixed, data, Modifier.padding(bottom = Spacing.lg))
    EngineProgress(
        checkingLine(fixed.mapNotNull { battleSpecies(data, it)?.let(::displayName) }), "${(progress * 100).roundToInt()}%", progress, onCancel,
        stop = "Cancel", stopSpoken = "Cancel and go back to the setup",
    )
}

/** The bar after a hand swap: "Sylveon is in for Politoed". */
internal fun swapText(into: String, out: String?, nameOf: (String) -> String): String = if (out == null) "${nameOf(into)} is in" else "${nameOf(into)} is in for ${nameOf(out)}"

internal enum class PickMode { WITHOUT, KEEP }

internal const val BUILD_FAILED = "The build stopped with an error. Your choices are kept."

/** Best 6's "?" in the top bar. */
internal val BestSixHelp = HelpTopic(
    "Best 6",
    listOf(
        "Builds the strongest team from the Pokémon you have, and says why.",
        "Only my Pokémon limits it to the ones you marked; the rest come from all Pokémon, marked Not owned.",
        "Strongest scores highest. Safest has the smallest worst matchup. Different plays less used Pokémon.",
        "Leave out and Must have steer the build. Build around starts from one Pokémon.",
        "The build goes on when you leave the page. A message says when it is ready.",
    ),
)
internal const val NO_OWNED_TITLE = "You have not marked any Pokémon. The team comes from all Pokémon."
internal const val NO_OWNED_AROUND_LINE = "No Pokémon marked, so its partners come from all Pokémon."

/**
 * Whether a pick shows "Not owned" (coordinator 2026-12-27): only when the team mixes owned and not owned picks. With none owned the
 * info line already says "none owned", and the tag on every row is noise.
 */
internal fun notOwnedTagShown(notOwned: Int): Boolean = notOwned in 1..5

/**
 * UI wave B31: the result card's one info line, "Checked 4,391 teams · none owned" ("3 of 6 owned"; nothing when all six are
 * owned); [timedOutAfter] ("2.0") says the search stopped at its time limit.
 */
internal fun bestSixInfoLine(evaluated: Int, notOwned: Int, timedOutAfter: String? = null, size: Int = 6): String = listOfNotNull(
    "Checked ${NumberFormat.getIntegerInstance(Locale.US).format(evaluated)} teams",
    timedOutAfter?.let { "stopped at $it s" },
    when (notOwned) { 0 -> null; 6 -> "none owned"; else -> "${6 - notOwned} of 6 owned" },
).joinToString(" · ")

/** The Built around card in the share sheet: "Built around <Name>", the six, the grade and each partner's first reason. */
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

/** The result as a picture: the Built around card with an anchor, else the team's own card. */
@Composable
private fun ShareCard(team: BestTeam, data: GameData, anchor: String?, brain: TeamBrain?, format: BattleFormat?, role: AnchorRole, onDismiss: () -> Unit) {
    if (anchor != null) return AroundCardSheet(team, data, anchor, brain, format, role, onDismiss)
    val context = LocalContext.current
    val card = remember(team) { Team("best6", BEST_SIX_NAME, team.slots) }
    val sub = cardSubLine(format, data.regulation, null)
    val names = remember(card, data) { cardMembers(card, data).joinToString(", ") { it.name } }
    CardShareSheet(
        "Team picture of $BEST_SIX_NAME: $names", listOf(card, sub), { dark -> renderTeamCard(context, card, data, dark, sub, cardGrade(team.score)) }, BEST_SIX_NAME,
        "Share team picture", "team-card.png", onMessage = null, onDismiss = onDismiss,
    )
}

/** Which of the six to leave out ("Without…") or to keep ("Keep…") in the next build (B9); the choice also joins Leave out or Must have on the setup. */
@Composable
internal fun MemberPickDialog(mode: PickMode, team: BestTeam, data: GameData, anchored: Boolean, onDismiss: () -> Unit, onBuild: (Set<String>) -> Unit) {
    val without = mode == PickMode.WITHOUT
    val title = if (without) "Try without" else "Keep"
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // The anchor (slot 0) always stays, so it is never offered to leave out or to keep.
    val slots = remember(team, anchored) { team.slots.filter { it.speciesId != null }.let { if (anchored) it.drop(1) else it } }
    PixelDialog(onDismiss, Modifier.semantics { paneTitle = title }) {
        DialogTitle(title, onDismiss)
        Column {
            Text(
                if (without) "Tick who should not be in the team." else "Tick who has to stay.", Modifier.padding(bottom = Spacing.xs),
                style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            slots.forEachIndexed { i, slot ->
                val id = slot.speciesId!!
                val s = battleSpecies(data, slot) ?: return@forEachIndexed
                val on = id in chosen
                Row(
                    Modifier.fillMaxWidth().heightIn(min = if (i < slots.lastIndex) 47.dp else 48.dp).toggleable(on, role = Role.Checkbox) { chosen = if (on) chosen - id else chosen + id },
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelCheckbox(on, null)
                    SpriteSlot(s.spriteId, s.types.first(), Sprites.inline, contentDescription = null)
                    Text(displayName(s), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                }
                if (i < slots.lastIndex) PixelDivider()
            }
            val all = chosen.size == slots.size
            PixelButton(
                if (without) "Rebuild without" else "Keep and rebuild", { onBuild(chosen.toSet()) }, Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = chosen.isNotEmpty() && !all, disabledReason = if (all) "Leave at least one Pokémon unticked" else "Tick at least one Pokémon",
            )
        }
    }
}

/** The default budget from [BestSixOptions]. */
internal val BEST_SIX_BUDGET_MS = BestSixOptions().budgetMs

internal fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0)
