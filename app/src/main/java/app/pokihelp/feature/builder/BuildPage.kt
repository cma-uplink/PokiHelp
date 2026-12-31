package app.pokihelp.feature.builder

import app.pokihelp.feature.guide.LESSON_BUILD
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.core.data.withBlock
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.Block
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.StepBar
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.AnchorSetEditor
import app.pokihelp.feature.teams.brainui.SixStrip
import app.pokihelp.feature.teams.brainui.SpeciesChoice
import app.pokihelp.feature.teams.brainui.appUsage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

internal const val BUILD_TITLE = "Build a team"
internal const val BUILD_AROUND = "Build around a Pokémon"
internal const val BUILD_FINISH = "Finish it for me"
internal const val BUILD_NEXT = "Next"
internal const val BUILD_SKIP = "Skip"
internal const val BUILD_STOP = "Stop"
internal const val BUILD_AGAIN = "Start over"
internal const val BUILD_BACK = "Back to the steps"
internal const val BUILD_SAVE = "Save team"
internal const val BUILD_OPEN = "Open team"

/** The ruler's words, short enough for seven on a phone. */
internal fun stepWord(step: BuildStep): String = when (step) {
    BuildStep.SET -> "Set"
    BuildStep.SPEED -> "Speed"
    BuildStep.STOPS -> "Stops"
    BuildStep.HELP -> "Help"
    BuildStep.SUPPORT -> "Support"
    BuildStep.GAPS -> "Gaps"
    BuildStep.FINISH -> "Finish"
}

/** One button of the bar; the last one is gold, unless it only skips or stops. [shorter]: what it says where the words don't fit. */
internal data class BuildButton(val label: String, val shorter: String? = null, val blocked: String? = null)

/** "Finish it for me" stands on every step; the way on is "Skip" while a step still has something to choose and nothing was chosen. */
internal fun buildBar(ui: BuildUi): List<BuildButton> {
    val finish = BuildButton(BUILD_FINISH, "Finish")
    val save = BuildButton(if (ui.savedId == null) BUILD_SAVE else BUILD_OPEN, if (ui.savedId == null) "Save" else "Open", "No team to save".takeIf { ui.result == null })
    return when {
        ui.progress != null -> listOf(BuildButton(BUILD_STOP))
        ui.finished != null -> listOf(BuildButton(if (ui.main == null) "Back" else BUILD_BACK, "Back"), save)
        ui.main == null -> listOf(BuildButton(STRONG_TEAM, "Strong team", "Loading".takeIf { ui.loading }))
        ui.step != BuildStep.FINISH -> listOf(finish, BuildButton(if (canSkip(ui)) BUILD_SKIP else BUILD_NEXT))
        ui.full -> listOf(BuildButton(BUILD_AGAIN, "Restart"), save.copy(blocked = "The sets are being finished".takeIf { ui.result == null }))
        else -> listOf(finish)
    }
}

private fun canSkip(ui: BuildUi) = !ui.taken && !ui.full && ui.step in setOf(BuildStep.HELP, BuildStep.SUPPORT, BuildStep.GAPS) && ui.view?.choices?.any { it.best != null } != false

internal val BuildHelp = HelpTopic(
    BUILD_TITLE,
    listOf(
        "Start with a Pokémon you like. Each step shows what it needs next and who could bring it. You choose, and the next step answers to that.",
        "Build me a strong team needs no Pokémon: it shows up to three teams that play differently, and a Surprise team when a rare plan is about as good.",
        "Finish it for me works at any step: it keeps what you chose and fills the rest. It goes on when you leave the page, and a message says when it is done.",
        "Locked things never change. Tap a move, the item, the ability, the nature or the Stat Points on the first step to lock them.",
        "Not for me leaves a Pokémon out of this team. Pick any Pokémon by hand takes every Pokémon, owned or not, and says what fits.",
        "Only ones I own uses nothing but the Pokémon you marked as yours. It stays on for your next team until you turn it off. Partners you don't own leave the team when you turn it on.",
        "Tap a partner in the row of six to take it out.",
    ),
    lesson = LESSON_BUILD,
)

/**
 * Building a team around [around] (a species or Mega form id), the build left unfinished, a Pokémon chosen here, or none at all ("Build me a
 * strong team"). [nav]: where the set editor can go.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun BuildPage(data: GameData, around: String?, onOpenTeam: (String) -> Unit, nav: TeamPageNav) {
    val container = LocalAppContainer.current
    val vm: BuildViewModel = viewModel(
        key = "build-$around",
        factory = viewModelFactory {
            initializer {
                val engines = container.repository.data.filterNotNull().flatMapLatest { d -> container.builderHub.builders(d).map { BuildEngine(d, it) } }
                BuildViewModel(
                    engines, container.teams, around?.takeIf { it in data.speciesById }, drafts = container.buildDrafts, saved = createSavedStateHandle(), search = container.buildSearch,
                    workAhead = true, ownedFirst = { container.preferences.buildOwnedOnly.first() }, onOwnedOnly = { on -> container.appScope.launch { container.preferences.setBuildOwnedOnly(on) } },
                    styles = { main -> container.repository.data.filterNotNull().flatMapLatest { container.builderHub.styles(it, main = main) } },
                    onDislike = { team, species -> container.appScope.launch { container.blocks.update { b -> species.fold(b) { all, id -> withBlock(all, Block(BlockKind.POKEMON, id, team)) } } } },
                )
            }
        },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    // A search that ends on screen needs no message.
    DisposableEffect(vm, ui.main) { val main = ui.main; vm.shown(main, true); onDispose { vm.shown(main, false) } }
    TitleInTopBar(if (ui.main == null) BUILD_TITLE else BUILD_AROUND)
    HelpInTopBar(BuildHelp)
    BackHandler(enabled = ui.progress == null && (ui.finished != null || ui.main != null && ui.step != BuildStep.SET)) { vm.back() }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var leavingOut by rememberSaveable { mutableStateOf(false) }
    val again: () -> Unit = { if (ui.filled > 1) leaving = true else vm.startOver() }
    BuildContent(
        ui, data, usage = { appUsage(data) },
        act = BuildActions(
            onMain = vm::setMain, onChange = again, onEditSet = { editing = true }, onKeepMove = vm::keepMove, onKeepPart = vm::keepPart, onStyle = vm::setStyle, onStep = vm::goTo,
            onAdd = vm::add, onNotForMe = vm::notForMe, onOwn = { choosing = true }, onRemove = vm::remove, onFinish = vm::finish, onNext = vm::next, onStop = vm::cancel,
            onAgain = again, onBack = { vm.back() }, onSave = { vm.save(onOpenTeam) }, onShow = vm::show, onRetry = vm::retry,
            onLimits = vm::setLimits, onLeaveOut = { leavingOut = true },
        ),
    )
    if (leaving) ConfirmDialog(
        "Start over?", BUILD_AGAIN, { leaving = false; vm.startOver() }, { leaving = false },
        text = if (ui.savedId != null) "The saved team stays in My teams." else "The Pokémon you picked so far are lost.",
    )
    if (choosing) PickSpeciesDialog(OWN_CHOICE, data, { appUsage(data) }, vm::own) { choosing = false }
    if (leavingOut) PickSpeciesDialog(LEAVE_OUT_TITLE, data, { appUsage(data) }, { vm.setLimits(ui.ownedOnly, ui.exclude + it) }) { leavingOut = false }
    ui.own?.let { own -> OwnChoiceSheet(own, ui.slots, data, { vm.addOwn() }, vm::dropOwn, { vm.own(own.speciesId) }, vm::dropOwn) }
    if (editing && ui.main != null) {
        val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
        AnchorSetEditor(
            data, builtAroundName(displayName(data, ui.main!!)), vm.mainFirst(ui).map { ui.slots[it] }, brain, nav, vm::setsEdited,
            onChangePokemon = { editing = false; again() }, onDismiss = { editing = false },
        )
    }
}

internal class BuildActions(
    val onMain: (String) -> Unit = {}, val onChange: () -> Unit = {}, val onEditSet: () -> Unit = {}, val onKeepMove: (Int) -> Unit = {}, val onKeepPart: (LockPart) -> Unit = {},
    val onStyle: (BuilderStyle) -> Unit = {}, val onStep: (BuildStep) -> Unit = {}, val onAdd: (BuilderPick) -> Unit = {}, val onNotForMe: (BuilderPick, NotForMe) -> Unit = { _, _ -> },
    val onOwn: () -> Unit = {}, val onRemove: (Int) -> Unit = {}, val onFinish: () -> Unit = {}, val onNext: () -> Unit = {}, val onStop: () -> Unit = {}, val onAgain: () -> Unit = {},
    val onBack: () -> Unit = {}, val onSave: () -> Unit = {}, val onShow: (Int) -> Unit = {}, val onRetry: () -> Unit = {},
    val onLimits: (ownedOnly: Boolean, exclude: Set<String>) -> Unit = { _, _ -> }, val onLeaveOut: () -> Unit = {},
)

/** The page: the ruler, the six places, the step's own content and the bar. Stateless, for the page and the pictures. */
@Composable
internal fun BuildContent(ui: BuildUi, data: GameData, modifier: Modifier = Modifier, usage: @Composable () -> BestUsage? = { null }, act: BuildActions = BuildActions()) =
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
            val steps = BuildStep.entries
            val head: @Composable () -> Unit = {
                if (ui.main != null) StepBar(
                    steps.size, if (ui.finished != null) steps.size else ui.step.ordinal, labels = if (LocalNarrowWindow.current || isLargeText()) emptyList() else steps.map(::stepWord),
                    modifier = Modifier.tourSpot(TourSpot.BuilderSteps), reached = ui.reached.ordinal, onStep = { act.onStep(steps[it]) },
                )
                val shown = ui.finished?.teams?.getOrNull(ui.shown)?.slots ?: ui.slots
                val main = ui.main?.let { displayName(data, it) }
                // The finished team is only looked at: a stray tap there must not take somebody out.
                SixStrip(
                    shown, data, Modifier.tourSpot(TourSpot.BuilderSix).padding(bottom = Spacing.sm), // the items reach below their tiles
                    onTap = { i: Int -> if (battleSpecies(data, shown[i])?.let { displayName(it) } == main) act.onEditSet() else act.onRemove(i) }.takeIf { ui.finished == null && ui.progress == null },
                ) { if (it == main) "Edit the set of $it" else "Take $it out" }
            }
            if (ui.starting) SpeciesChoice(data, usage(), act.onMain, Modifier.weight(1f), side = screenPadding()) {
                if (ui.trouble != null) EngineFailed("No team was built. Your choices are kept.", act.onRetry, Modifier.padding(vertical = Spacing.sm))
                BuildLimits(ui, data, act)
                Text("Who is your team about?", Modifier.padding(vertical = Spacing.sm).semantics { heading() }, style = MaterialTheme.pokiType.title)
            } else {
                val scroll = rememberScrollState()
                LaunchedEffect(ui.step, ui.finished != null, ui.shown, ui.filled) { scroll.scrollTo(0) }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = screenPadding()).padding(bottom = 12.dp)) {
                    head()
                    BuildBody(ui, data, act)
                }
            }
            BottomActionBar {
                val bar = buildBar(ui)
                bar.forEachIndexed { i, b ->
                    val action = when (b.label) {
                        BUILD_STOP -> act.onStop
                        BUILD_AGAIN -> act.onAgain
                        BUILD_BACK, "Back" -> act.onBack
                        BUILD_FINISH, STRONG_TEAM -> act.onFinish
                        BUILD_NEXT, BUILD_SKIP -> act.onNext
                        else -> act.onSave // also Open team: saved already, so it opens that team
                    }
                    val gold = b.label != BUILD_STOP && b.label != BUILD_SKIP && i == bar.lastIndex
                    PixelButton(
                        b.label, action, Modifier.weight(1f).tourSpot(if (i == bar.lastIndex) TourSpot.BuilderNext else if (b.label == BUILD_FINISH) TourSpot.BuilderFinish else null), style = if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, enabled = b.blocked == null,
                        spokenText = listOfNotNull(b.label, b.blocked).joinToString(". "), maxLines = 1, shorter = listOfNotNull(b.shorter), pad = 8.dp,
                    )
                }
            }
        }
    }
