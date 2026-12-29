package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.feature.builder.AppUsage
import app.pokihelp.feature.builder.BuilderActions
import app.pokihelp.feature.builder.BuilderResultPage
import app.pokihelp.feature.builder.BuilderSheet
import app.pokihelp.feature.builder.BuilderUi
import app.pokihelp.feature.builder.BuilderViewModel
import app.pokihelp.feature.builder.sameTeam
import app.pokihelp.feature.builder.requestFromJson
import app.pokihelp.feature.builder.toJson
import app.pokihelp.feature.teams.TeamEditorActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The one button: with a team, and without one or on an empty one. */
internal const val IMPROVE_TEAM = "Improve this team"
internal const val BUILD_TEAM = "Build a team"
internal const val TUNE_SET = "Tune this set"
internal const val FILL_PLACE = "Fill the empty place"
internal const val FILL_A_PLACE = "Fill an empty place"

/** What the builder button reads for [slots]. */
internal fun builderLabel(slots: List<TeamSlot>): String = if (teamIsEmpty(slots.map { it.speciesId })) BUILD_TEAM else IMPROVE_TEAM

/** The builder's page is titled by what was asked: one place, one set, or the whole team. */
internal fun builderTitle(r: BuilderRequest?, place: Int?): String = when {
    place != null -> FILL_PLACE
    r?.onlySlot != null -> TUNE_SET
    else -> builderLabel(r?.slots.orEmpty())
}

/** The question about [team] as it is now, with its own locks and its main Pokémon; [problem] and [onlySlot] fill it in further. */
internal fun builderRequest(team: Team, task: BuilderTask = BuilderTask.BETTER, problem: BuilderProblem? = null, onlySlot: Int? = null) = BuilderRequest(
    task, team.slots, main = team.main?.takeIf { id -> team.slots.any { it.speciesId == id } }, limit = if (task == BuilderTask.TUNE) ChangeLimit.SETS else ChangeLimit.FEW, problem = problem, onlySlot = onlySlot,
)

/** [team] with the locks and the main Pokémon of [r]; null when it has them already, or is not the team [r] is about. */
internal fun withRequestLocks(team: Team, r: BuilderRequest): Team? {
    val next = team.copy(slots = team.slots.mapIndexed { i, s -> r.slots.getOrNull(i)?.takeIf { it.speciesId == s.speciesId }?.let { s.copy(keep = it.keep, locks = it.locks) } ?: s }, main = r.main)
    return next.takeIf { it != team && sameTeam(r.slots, next.slots) }
}

/**
 * What the team page needs for the builder: its answers ([vm]), the [styles] that can be built around the team's main Pokémon and the app-wide
 * Top N. [onApplied]: the team got what the builder found for the lost match [String].
 */
class TeamBuilderSource(
    val vm: BuilderViewModel, val styles: List<BuilderStyle> = BuilderStyle.entries, val topN: Int? = null, val usage: @Composable (GameData) -> BestUsage? = AppUsage,
    val onApplied: (matchId: String, slots: List<TeamSlot>) -> Unit = { _, _ -> },
)

/** The builder on the team page: every button there asks through this one. */
@Stable
internal class TeamBuilderHost(private val ask: (BuilderRequest) -> Unit, private val begin: (BuilderRequest, Int?) -> Unit, private val team: () -> Team, /** An answer or a search stands in the page's place. */ val open: Boolean) {
    /** Opens the pop-up with [task] and [problem] filled in. */
    fun open(task: BuilderTask = BuilderTask.BETTER, problem: BuilderProblem? = null) = ask(builderRequest(team(), task, problem))
    /** Who fits in the empty [place]: no pop-up, the choice at once. */
    fun fill(place: Int) = begin(builderRequest(team()), place)
    /** Only the set in [slot]: no pop-up either. */
    fun tune(slot: Int) = begin(builderRequest(team(), BuilderTask.TUNE, onlySlot = slot), null)
}

private val AskedSaver: Saver<BuilderRequest?, String> = Saver(save = { it?.toJson().orEmpty() }, restore = { requestFromJson(it) })

/**
 * The builder for one team page: the pop-up, what must be settled first and the way in from other pages ([BuilderAsked]). [page] draws the
 * answer in the team page's place while [TeamBuilderHost.open]. The locks set in the pop-up go to the team at Start. The answer goes in
 * through [onSlots] as one change with one Undo, and only onto the team it was worked out for.
 */
@Composable
internal fun rememberTeamBuilder(
    source: TeamBuilderSource?, data: GameData?, current: Team, actions: TeamEditorActions, onSlots: SlotsApply, onBuildAround: () -> Unit,
): Pair<TeamBuilderHost?, @Composable () -> Unit> {
    if (source == null || data == null) return null to {}
    val vm = source.vm
    val team by rememberUpdatedState(current)
    val ui by vm.ui.collectAsStateWithLifecycle()
    var asking by rememberSaveable(stateSaver = AskedSaver) { mutableStateOf<BuilderRequest?>(null) }
    var match by rememberSaveable { mutableStateOf<String?>(null) } // the lost match the question came from
    val begin: (BuilderRequest, Int?) -> Unit = { r, place ->
        asking = null
        if (r.task == BuilderTask.AROUND) onBuildAround()
        else {
            withRequestLocks(team, r)?.let(actions::onReplaceTeam)
            vm.start(r, place)
        }
    }
    val asked by BuilderAsked.asked.collectAsStateWithLifecycle()
    LaunchedEffect(current.id, asked) {
        BuilderAsked.take(current.id)?.let { a -> vm.close(); match = a.matchId; asking = builderRequest(team, a.task, a.problem) }
    }
    // A cancelled search: the pop-up comes back as it was filled in, for the team as it is now.
    val back = (ui as? BuilderUi.Ask)?.request
    LaunchedEffect(back) { if (back != null) { vm.close(); asking = back.copy(slots = team.slots) } }
    val apply: (List<TeamSlot>) -> Unit = { slots ->
        val from = team.slots
        val fits = applySlots(data, from, slotsChange(from, slots)) != null
        // A team that would break a rule with it counts as changed: the page says that nothing was applied.
        val done = vm.apply(if (fits) from else emptyList(), slots) { onSlots(improvedLine(from, it), from, it) }
        if (done) { match?.let { source.onApplied(it, slots) }; match = null }
    }
    val act = BuilderActions(
        onTick = vm::tick, onApply = apply, onCancel = vm::cancel, onKeepLooking = vm::keepLooking, onNotForMe = vm::notForMe, onOwn = vm::own, onCloseOwn = vm::closeOwn,
        onPickTeam = vm::pickTeam, onSettle = vm::settle, onStart = { begin(it, null) }, onAgain = { vm.again(team.slots) },
    )
    val shown = ui
    val settling = shown is BuilderUi.Settle
    asking?.let { r -> BuilderSheet(r, data, source.styles, { begin(it, null) }, { asking = null; match = null }, source.topN) { source.usage(data) } }
    if (settling) BuilderResultPage(shown, data, act) { source.usage(data) } // a sheet over the team page
    val open = shown !is BuilderUi.Ask && !settling
    return TeamBuilderHost({ match = null; asking = it }, { r, place -> match = null; begin(r, place) }, { team }, open) to {
        if (open) BuilderPage(shown, data, act, { if (shown is BuilderUi.Working) vm.cancel() else vm.close() }) { source.usage(data) }
    }
}

/** The builder's answer with its title and the way back. */
@Composable
internal fun BuilderPage(ui: BuilderUi, data: GameData, act: BuilderActions, onBack: () -> Unit, usage: @Composable () -> BestUsage?) = Column(Modifier.fillMaxSize()) {
    BackHandler(onBack = onBack)
    PixelTopAppBar(builderTitle(ui.request, ui.place), navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) })
    BuilderResultPage(ui, data, act, Modifier.weight(1f), usage)
}

/**
 * One-shot "open the builder" for a team's page, with the question filled in: Fix on the Watchlist, on a weakness and after a lost match. The
 * page takes it when it opens, or at once when it is on screen already ([asked] counts the requests).
 */
object BuilderAsked {
    /** [matchId]: the lost match it is about, which keeps the version the team got ([TeamBuilderSource.onApplied]). */
    data class Question(val task: BuilderTask, val problem: BuilderProblem?, val matchId: String? = null)

    const val TTL_MS = 10_000L
    private var pending: Triple<String, Question, Long>? = null
    private val _asked = MutableStateFlow(0)
    val asked: StateFlow<Int> = _asked.asStateFlow()

    @Synchronized fun ask(teamId: String, question: Question, now: Long = System.currentTimeMillis()) { pending = Triple(teamId, question, now); _asked.value++ }

    /** "Fix" for [problem] on team [teamId]. */
    fun fix(teamId: String, problem: BuilderProblem, matchId: String? = null) = ask(teamId, Question(BuilderTask.FIX, problem, matchId))

    /** The question for [teamId], once; null for another team or an old request, which is dropped. */
    @Synchronized fun take(teamId: String, now: Long = System.currentTimeMillis()): Question? {
        val p = pending ?: return null
        if (now - p.third !in 0..TTL_MS) { pending = null; return null }
        if (p.first != teamId) return null
        pending = null
        return p.second
    }
}
