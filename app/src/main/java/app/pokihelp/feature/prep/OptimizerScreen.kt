package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.MAX_GOALS
import app.pokihelp.core.domain.pro.prep.SpreadPlan
import app.pokihelp.core.domain.pro.prep.defaultLeftoverOrder
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.calc.withSpecies
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gates the spread optimizer, vs the meta and KO odds (P3-P5) and their entry points. PT3 sets it to true in its last commit. */
const val PREP_READY = true

/** What the optimizer is set to and its last answer; kept across rotation. */
class OptimizerState : ViewModel() {
    var ready by mutableStateOf(false)
    var me by mutableStateOf<Side?>(null)
    var teamId by mutableStateOf<String?>(null)
    var index by mutableStateOf<Int?>(null)
    var calc by mutableStateOf<CalcInputs?>(null)
    var entries by mutableStateOf(emptyList<GoalEntry>())
    var order by mutableStateOf(emptyList<Stat>())
    internal var answer by mutableStateOf<SpreadAnswer?>(null)
    var running by mutableStateOf(false)
    var applied by mutableStateOf<Int?>(null)
    var failed by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)
    /** The goal being added or changed, and which one it is ([editing]; null adds one). */
    var form by mutableStateOf<GoalForm?>(null)
    var editing by mutableStateOf<Int?>(null)
    private var job: Job? = null
    private var runs = 0

    fun start(data: GameData, s: PrepStart) {
        if (ready) return
        me = s.set.side
        teamId = s.set.team?.id
        index = s.set.index
        calc = s.calc
        order = defaultLeftoverOrder(data.speciesById.getValue(s.set.side.speciesId).baseStats)
        ready = true
    }

    /** Any change to the question drops the old answer. */
    fun changed() { job?.cancel(); answer = null; running = false; applied = null; failed = false }

    /** Puts [entry] in the list: at the goal being changed, else at the end. */
    fun put(entry: GoalEntry) {
        val i = editing
        entries = if (i != null && i in entries.indices) entries.mapIndexed { j, e -> if (j == i) entry else e } else (entries + entry).take(MAX_GOALS)
        form = null; editing = null
        changed()
    }

    fun must(index: Int, on: Boolean) {
        entries = entries.mapIndexed { j, e -> if (j == index) GoalEntry(e.form.copy(must = on), e.goal.withMust(on)) else e }
        changed()
    }

    fun remove(index: Int) { entries = entries.filterIndexed { j, _ -> j != index }; changed() }

    /** Another Pokémon: its own build. My KO moves must be its own (a Mega also keeps its base form's moves); [notice] says what was dropped. */
    fun setPokemon(data: GameData, id: String) {
        val old = me ?: return
        val species = data.speciesById.getValue(id)
        me = withSpecies(old, species, data)
        teamId = null; index = null
        val learns = moveOptions(data, species).mapTo(HashSet()) { it.move.id } + species.learnset + (species.baseSpecies?.let(data.speciesById::get)?.learnset.orEmpty())
        val kept = entries.filter { e -> (e.goal as? Goal.Ko)?.let { it.moveId in learns } ?: true }
        val dropped = entries.size - kept.size
        notice = if (dropped > 0) "Removed $dropped KO goal${if (dropped > 1) "s" else ""}: ${displayName(species)} doesn't learn ${if (dropped > 1) "those moves" else "that move"}." else null
        entries = kept
        order = defaultLeftoverOrder(species.baseStats)
        changed()
    }

    fun find(data: GameData) {
        val side = me ?: return
        val g = entries.map { it.goal }
        val o = order
        changed()
        running = true
        val run = ++runs
        job = viewModelScope.launch {
            try {
                safely { withContext(Dispatchers.Default) { spreadAnswer(data, side, g, o) { ensureActive() } } }
                    .onSuccess { answer = it }.onFailure { failed = true }
            } finally {
                if (run == runs) running = false // a newer run owns the flag
            }
        }
    }
}

/** P3, route OPTIMIZER (C16): Stat Points that meet speed, bulk and KO goals. [onUseInCalc] opens a plan on the Damage tab. */
@Composable
fun OptimizerScreen(data: GameData, teamId: String?, slot: Int?, onUseInCalc: (CalcInputs) -> Unit) {
    val start = rememberPrepStart(data, teamId, slot)
    val st: OptimizerState = viewModel()
    LaunchedEffect(start) { start?.let { st.start(data, it) } }
    val doubles = rememberDoubles()
    val me = st.me
    if (!st.ready || me == null || doubles == null) {
        SkeletonPage(Modifier.padding(screenPadding()))
        return
    }
    val container = LocalAppContainer.current
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(null)
    // Live sets when the ladder's top 20 all have them, else the Smogon file; the source line at the end names it.
    val usage = rememberBestUsage(data, doubles, OPTIMIZER_THREATS, fetch = true)
    val threats = remember(usage, data) { usage?.format?.let { threatSets(it, data, OPTIMIZER_THREATS) }.orEmpty() }
    var changing by rememberSaveable { mutableStateOf(false) }
    var leftover by rememberSaveable { mutableStateOf(false) }
    val team: Team? = st.teamId?.let { id -> teams?.firstOrNull { it.id == id } }
    // A set from a team only ever goes back to that team slot, never silently to the calc.
    fun updated(plan: SpreadPlan): Team? = st.index?.let { i -> team?.let { applySpread(data, it, i, me.speciesId, plan.nature, plan.sp) } }
    fun shown(i: Int): SpreadPlan? = st.answer?.let { it.plans.getOrNull(i) ?: it.closest }
    val actions = object : OptimizerActions {
        override fun onChange() { changing = true }
        override fun onAddGoal() { st.editing = null; st.form = GoalForm(myScarf = scarfDefault(me)) }
        override fun onEditGoal(index: Int) { st.editing = index; st.form = st.entries[index].form }
        override fun onMust(index: Int, on: Boolean) = st.must(index, on)
        override fun onRemoveGoal(index: Int) = st.remove(index)
        override fun onLeftover() { leftover = true }
        override fun onFind() = st.find(data)
        override fun onUse(plan: Int) { shown(plan)?.let(::updated)?.let { container.teamEdits.apply(it); st.applied = plan } }
        override fun onCalc(plan: SpreadPlan) {
            val calc = st.calc ?: return
            if (st.teamId == null) st.applied = st.answer?.plans?.indexOf(plan)?.coerceAtLeast(0)
            onUseInCalc(calc.copy(attacker = me.copy(nature = plan.nature, sp = plan.sp)))
        }
    }
    HelpInTopBar(OPTIMIZER_HELP)
    OptimizerPage(
        data, OptimizerUi(me, st.entries.map { it.goal }, st.order, st.answer, st.running, st.failed, st.notice), actions,
        use = { i, plan -> usePlan(i, st.applied, fromTeam = st.teamId != null, teamsRead = teams != null, team = team, slot = st.index ?: 0, fits = updated(plan) != null) },
        foot = if (threats.isEmpty()) null else usage?.let { u -> { BestSourceLine(u, Modifier.padding(top = 8.dp), selectedRegulation = data.regulation) } },
    )
    if (changing) SpeciesPickerSheet(calcRoster(data).filter { defaultMoveId(data, it) != null }, { st.setPokemon(data, it); changing = false }, { changing = false }, usage = usage?.format)
    if (leftover) LeftoverSheet(st.order, { st.order = it; st.changed() }) { leftover = false }
    st.form?.let { form ->
        GoalSheet(data, me, doubles, threats, usage, form, st.editing != null, { st.form = it }, st::put) { st.form = null; st.editing = null }
    }
}

/** What stands beside "To calc" for plan [i]: the button that saves it to its team slot, or why it can't be saved. */
internal fun usePlan(i: Int, applied: Int?, fromTeam: Boolean, teamsRead: Boolean, team: Team?, slot: Int, fits: Boolean): UsePlan {
    val name = team?.name?.ifBlank { null } ?: "the team"
    return when {
        applied == i -> UsePlan.Done(if (fromTeam) "Saved to $name" else "Sent to the calc")
        !fromTeam || !teamsRead -> UsePlan.None
        team == null -> UsePlan.Note("That team is gone, so this spread can't be saved to it.")
        !fits -> UsePlan.Note("Slot ${slot + 1} of $name holds a different Pokémon now, so this spread can't be saved to it.")
        else -> UsePlan.Button("Use plan ${i + 1} on $name")
    }
}

private const val OPTIMIZER_THREATS = 20
