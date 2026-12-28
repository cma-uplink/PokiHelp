package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.ItemGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.MAX_GOALS
import app.pokihelp.core.domain.pro.prep.SpreadPlan
import app.pokihelp.core.domain.pro.prep.defaultLeftoverOrder
import app.pokihelp.core.domain.pro.prep.optimizeSpread
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.calc.MovePickerSheet
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.calcItems
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.itemName
import app.pokihelp.feature.calc.liveSetNote
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.calc.withSpecies
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.moveCatch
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
    var source by mutableStateOf("")
    var teamId by mutableStateOf<String?>(null)
    var index by mutableStateOf<Int?>(null)
    var calc by mutableStateOf<CalcInputs?>(null)
    var goals by mutableStateOf(emptyList<Goal>())
    var order by mutableStateOf(emptyList<Stat>())
    var plans by mutableStateOf<List<SpreadPlan>?>(null)
    var running by mutableStateOf(false)
    var applied by mutableStateOf<Int?>(null)
    var failed by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)
    private var job: Job? = null
    private var runs = 0

    fun start(data: GameData, s: PrepStart) {
        if (ready) return
        me = s.set.side
        source = s.set.source
        teamId = s.set.team?.id
        index = s.set.index
        calc = s.calc
        order = defaultLeftoverOrder(data.speciesById.getValue(s.set.side.speciesId).baseStats)
        ready = true
    }

    /** Any change to the question drops the old answer. */
    fun changed() { job?.cancel(); plans = null; running = false; applied = null; failed = false }

    fun find(data: GameData) {
        val side = me ?: return
        val g = goals
        val o = order
        changed()
        running = true
        val run = ++runs
        job = viewModelScope.launch {
            try {
                safely { withContext(Dispatchers.Default) { optimizeSpread(data, side, g, o) { ensureActive() } } }
                    .onSuccess { plans = it }.onFailure { failed = true }
            } finally {
                if (run == runs) running = false // a newer run owns the flag
            }
        }
    }
}

/** P3, route OPTIMIZER: Stat Points that meet speed, bulk and KO goals (spec 6.6, 8.6). [onUseInCalc]: optional, for a set from the calc. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptimizerScreen(data: GameData, teamId: String?, slot: Int?, onUseInCalc: ((CalcInputs) -> Unit)? = null) {
    val start = rememberPrepStart(data, teamId, slot)
    val st: OptimizerState = viewModel()
    LaunchedEffect(start) { start?.let { st.start(data, it) } }
    val me = st.me
    if (!st.ready || me == null) {
        SkeletonPage(Modifier.padding(screenPadding()))
        return
    }
    val container = LocalAppContainer.current
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(null)
    val doubles = rememberDoubles() ?: run {
        SkeletonPage(Modifier.padding(screenPadding()))
        return
    }
    // Live sets when the ladder's top 20 all have them, else the Smogon file; the source line under Goals names it.
    val usage = rememberBestUsage(data, doubles, OPTIMIZER_THREATS, fetch = true)
    val threats = remember(usage, data) { usage?.format?.let { threatSets(it, data, OPTIMIZER_THREATS) }.orEmpty() }
    var changing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val total = data.rules.maxSpTotal
    val team: Team? = st.teamId?.let { id -> teams?.firstOrNull { it.id == id } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Rhythm.block),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        SectionCard("Your Pokémon") {
            SetHeader(data, me, st.source, onChange = { changing = true })
        }
        SectionCard("Goals", trailing = { Text(goalCountText(st.goals.size), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant) }) {
            st.notice?.let { HonestyNote(it) }
            if (st.goals.isEmpty()) Text("Add up to $MAX_GOALS goals: survive a hit, KO a Pokémon, or outspeed one.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            st.goals.forEachIndexed { i, g ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(goalLabel(data, g), style = MaterialTheme.pokiType.body)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Row(Modifier.weight(1f)) { SwitchRow("Must", null, g.must) { on -> st.goals = st.goals.mapIndexed { j, x -> if (j == i) x.withMust(on) else x }; st.changed() } }
                        PixelIconButton(PixelIcons.cross, "Remove goal: ${goalLabel(data, g)}", { st.goals = st.goals.filterIndexed { j, _ -> j != i }; st.changed() })
                    }
                }
            }
            if (st.goals.size >= MAX_GOALS) Text("Remove a goal to add another.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else PixelButton(
                "Add goal", { adding = true }, Modifier.fillMaxWidth(),
                style = if (optimizerGold(st.goals.size) == OptimizerGold.ADD_GOAL) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, icon = PixelIcons.plus,
            )
        }
        // The top threats' sets come from it: never inside a card, as on the other tools.
        if (threats.isNotEmpty()) usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
        SectionCard("Leftover to") {
            // Six chips share a row when they fit, else two rows of three (T5); each chip is at least 48 dp tall.
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.pokiType.label
            val numberStyle = MaterialTheme.pokiType.numberDense
            val density = LocalDensity.current
            val chipNeed = remember(labelStyle, numberStyle, density) {
                with(density) {
                    val label = Stat.entries.maxOf { measurer.measure(it.short, labelStyle).size.width }
                    val digit = measurer.measure("1", numberStyle).size.width
                    (label + digit).toDp().value + 6f + 20f
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cols = leftoverColumns(maxWidth.value, chipNeed)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Stat.entries.chunked(cols).forEach { rowStats ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowStats.forEach { s ->
                                PixelFilterChip(
                                    s.short, s in st.order, { st.order = if (s in st.order) st.order - s else st.order + s; st.changed() },
                                    Modifier.weight(1f).heightIn(min = 48.dp),
                                    leading = leftoverNumber(st.order, s)?.let { n -> { Text(n.toString(), style = numberStyle) } },
                                )
                            }
                        }
                    }
                }
            }
            Text(
                if (st.order.isEmpty()) "Leftover SP stay unspent." else "In this order: " + st.order.joinToString(", ") { it.short },
                style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PixelButton(
            "Find spread", { st.find(data) }, Modifier.fillMaxWidth(),
            style = if (optimizerGold(st.goals.size) == OptimizerGold.FIND_SPREAD) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
            enabled = st.goals.isNotEmpty() && !st.running, disabledReason = findSpreadReason(st.goals.size, st.running),
        )
        if (st.running) PixelProgressBar(null)
        if (st.failed) HonestyNote(PREP_ERROR)
        st.plans?.let { plans ->
            if (plans.isEmpty()) HonestyNote("No spread meets every Must goal. Turn off Must on a goal, or remove one.")
            plans.forEachIndexed { i, plan ->
                SectionCard("Plan ${i + 1}") {
                    Text(plan.nature.displayName, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(spLine(plan.sp, total), style = MaterialTheme.pokiType.numberDense)
                    plan.results.forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                            if (r.met) StatusBadge("Met", PixelIcons.check, StatusTone.GOOD) else StatusBadge("Missed", PixelIcons.warn, StatusTone.BAD)
                            Text(r.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                        }
                    }
                    val idx = st.index
                    val calc = st.calc
                    // A set from a team only ever goes back to that team slot, never silently to the calc.
                    val updated = if (team != null && idx != null) applySpread(data, team, idx, me.speciesId, plan.nature, plan.sp) else null
                    when {
                        st.applied == i -> StatusBadge(if (st.teamId != null) "Saved to ${team?.name?.ifBlank { null } ?: "the team"}" else "Sent to the calc", PixelIcons.check, StatusTone.GOOD)
                        st.teamId != null && teams == null -> {}
                        st.teamId != null && team == null -> HonestyNote("That team is gone, so this spread can't be saved to it.")
                        st.teamId != null && updated == null -> HonestyNote("Slot ${(idx ?: 0) + 1} of ${team?.name ?: "the team"} holds a different Pokémon now, so this spread wasn't saved.")
                        updated != null -> PixelButton("Use spread", {
                            container.teamEdits.apply(updated)
                            st.applied = i
                        }, style = PixelButtonStyle.Secondary, shorter = listOf("Use"), spokenText = "Use plan ${i + 1} on ${team?.name}")
                        onUseInCalc != null && calc != null -> PixelButton("To calc", {
                            onUseInCalc(calc.copy(attacker = me.copy(nature = plan.nature, sp = plan.sp)))
                            st.applied = i
                        }, style = PixelButtonStyle.Secondary, shorter = listOf("Use"), spokenText = "Use plan ${i + 1} in the calc")
                    }
                }
            }
        }
        HonestyNote("Exact for these goals with the calc's damage rules: the abilities and items it models count, others don't. Other matchups can change with a new spread.")
    }

    if (changing) SpeciesPickerSheet(calcRoster(data).filter { defaultMoveId(data, it) != null }, { id ->
        val species = data.speciesById.getValue(id)
        st.me = withSpecies(me, species, data)
        st.source = "Chosen here"
        st.teamId = null; st.index = null
        // My KO moves must be its own (a Mega also keeps its base form's moves); say what was dropped instead of losing it quietly.
        val learns = moveOptions(data, species).mapTo(HashSet()) { it.move.id } + species.learnset +
            (species.baseSpecies?.let(data.speciesById::get)?.learnset.orEmpty())
        val kept = st.goals.filter { it !is Goal.Ko || it.moveId in learns }
        val dropped = st.goals.size - kept.size
        st.notice = if (dropped > 0) "Removed $dropped KO goal${if (dropped > 1) "s" else ""}: ${displayName(species)} doesn't learn ${if (dropped > 1) "those moves" else "that move"}." else null
        st.goals = kept
        st.order = defaultLeftoverOrder(species.baseStats)
        st.changed()
        changing = false
    }, { changing = false })
    if (adding) AddGoalSheet(data, me, doubles, threats, usage, onAdd = { st.goals = st.goals + it; st.changed(); adding = false }, onDismiss = { adding = false })
}

private fun Goal.withMust(on: Boolean): Goal = when (this) {
    is Goal.Survive -> copy(must = on)
    is Goal.Ko -> copy(must = on)
    is Goal.Outspeed -> copy(must = on)
}

private const val OPTIMIZER_THREATS = 20

/** The opponent a goal is about: a usage threat's top set, or a custom build. */
private fun threatSideOf(data: GameData, t: ThreatSet): Side? = battleSpecies(data, t.slot)?.let { memberSide(data, t.slot, it) }

/** "Add goal" (spec 8.6): Survive a hit, KO a Pokémon, or Outspeed; opponents from the top threats or custom. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddGoalSheet(data: GameData, me: Side, doubles: Boolean, threats: List<ThreatSet>, usage: BestUsage?, onAdd: (Goal) -> Unit, onDismiss: () -> Unit) {
    var kind by rememberSaveable { mutableIntStateOf(0) } // Survive, KO, Outspeed
    // Defaults follow the usage data: if it loads while the sheet is open, Top threats becomes the default.
    var customPick by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val custom = customPick ?: threats.isEmpty()
    var threatId by rememberSaveable { mutableStateOf<String?>(null) }
    var speciesId by rememberSaveable { mutableStateOf<String?>(null) }
    var preset by rememberSaveable { mutableStateOf(Preset.MAX_ATK) }
    var item by rememberSaveable { mutableStateOf<String?>(null) }
    var theirMove by rememberSaveable { mutableStateOf<String?>(null) }
    var myMove by rememberSaveable { mutableStateOf(me.moveId) }
    var hits by rememberSaveable { mutableIntStateOf(1) }
    var strict by rememberSaveable { mutableStateOf(true) } // Always / Guaranteed
    var speedPick by rememberSaveable { mutableStateOf<Int?>(null) } // Threat, Max speed, Number
    val speedFrom = (speedPick ?: if (threats.isEmpty()) 1 else 0).let { if (it == 0 && threats.isEmpty()) 1 else it }
    var number by rememberSaveable { mutableIntStateOf(150) }
    var tailwind by rememberSaveable { mutableStateOf(false) }
    var scarf by rememberSaveable { mutableStateOf(scarfDefault(me)) }
    var trickRoom by rememberSaveable { mutableStateOf(false) }
    var must by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) } // species, item, theirMove, myMove
    val threat = threats.firstOrNull { it.mon.id == threatId }

    // The opponent as the calc sees it; for Survive it attacks with [theirMove] (default: its best hit on me).
    val opponent: Side? = if (!custom) threat?.let { threatSideOf(data, it) } else speciesId?.let { id ->
        val sp = data.speciesById.getValue(id)
        withSpecies(Side(id, preset.nature, legalSp(data, preset.sp), null, null), sp, data)
            .copy(nature = preset.nature, sp = legalSp(data, preset.sp), item = if (sp.isMega) sp.megaItem else item)
    }
    val field = remember(opponent, me, doubles) { opponent?.let { broughtField(data, it, me, doubles) } ?: Field(doubles = doubles) }
    val bestMove = remember(opponent, threat, custom, me, doubles) {
        opponent?.let { o ->
            val moves = if (!custom && threat != null) slotMoves(data, threat.slot) else listOfNotNull(defaultMoveId(data, data.speciesById.getValue(o.speciesId)))
            bestHit(data, o, moves, me, doubles)?.move?.id ?: moves.firstOrNull()
        }
    }
    val attackMove = theirMove ?: bestMove
    val goal: Goal? = when (kind) {
        0 -> opponent?.let { o -> attackMove?.let { Goal.Survive(o.copy(moveId = it), hits, field, if (strict) 0.0 else 1.0 / 16, must) } }
        1 -> opponent?.let { o -> myMove?.let { Goal.Ko(o.copy(moveId = null), it, hits, field, if (strict) 1.0 else 0.5, must) } }
        else -> {
            val mods = SpeedMods(tailwind = tailwind, scarf = scarf)
            when (speedFrom) {
                0 -> threat?.let { t -> threatSpeed(data, t)?.let { Goal.Outspeed(it, t.label, mods, trickRoom, must) } }
                1 -> speciesId?.let { id -> Goal.Outspeed(maxSpeed(data, id), "max Speed ${displayName(data, id)}", mods, trickRoom, must) }
                else -> Goal.Outspeed(number, "Speed $number", mods, trickRoom, must)
            }
        }
    }

    PixelBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            Text("Add goal", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            SegmentedControl(listOf("Survive a hit", "KO a Pokémon", "Outspeed"), kind, { kind = it; theirMove = null })
            if (kind < 2) {
                if (threats.isNotEmpty()) SegmentedControl(listOf("Top threats", "Custom"), if (custom) 1 else 0, { customPick = it == 1; theirMove = null })
                if (!custom) {
                    ThreatGrid(data, threats, threatId, null) { threatId = it; theirMove = null }
                    ThreatSource(data, usage, threat)
                }
                else {
                    PixelButton(speciesId?.let { data.speciesById[it]?.let(::displayName) } ?: "Choose Pokémon", { sheet = "species" }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Preset.entries.forEach { p -> PixelFilterChip(p.label, preset == p, { preset = p; theirMove = null }) }
                    }
                    if (speciesId?.let { data.speciesById[it]?.isMega } != true) {
                        PixelButton("Item: ${itemName(data, item)}", { sheet = "item" }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown)
                    }
                }
                if (kind == 0 && opponent != null) {
                    PixelButton("Their move: ${attackMove?.let { id -> data.movesById[id]?.name?.let { it + moveCatch(data, opponent, id, field)?.let { c -> ", $c" }.orEmpty() } } ?: "none"}", { sheet = "theirMove" }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown)
                }
                if (kind == 1) PixelButton("My move: ${myMove?.let { id -> data.movesById[id]?.name?.let { it + moveCatch(data, me, id, field)?.let { c -> ", $c" }.orEmpty() } } ?: "none"}", { sheet = "myMove" }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown)
                val hitsControl: @Composable (Modifier) -> Unit = { m -> SegmentedControl(listOf("1 hit", "2 hits"), hits - 1, { hits = it + 1 }, m) }
                val rollControl: @Composable (Modifier) -> Unit = { m ->
                    SegmentedControl(if (kind == 0) listOf("Always", "15 of 16 rolls") else listOf("Guaranteed", "50% or more"), if (strict) 0 else 1, { strict = it == 0 }, m)
                }
                // Side by side when both fit; else stacked, each on its own full row.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (twoChoicesShareRow(maxWidth.value, LocalDensity.current.fontScale)) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        hitsControl(Modifier.weight(1f)); rollControl(Modifier.weight(1.35f))
                    } else Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) { hitsControl(Modifier.fillMaxWidth()); rollControl(Modifier.fillMaxWidth()) }
                }
            } else {
                SegmentedControl(if (threats.isEmpty()) listOf("Max speed", "Number") else listOf("Threat", "Max speed", "Number"),
                    if (threats.isEmpty()) speedFrom - 1 else speedFrom, { speedPick = if (threats.isEmpty()) it + 1 else it })
                when (speedFrom) {
                    0 -> {
                        ThreatGrid(data, threats, threatId, speed = { threatSpeed(data, it) }) { threatId = it }
                        ThreatSource(data, usage, threat)
                    }
                    1 -> PixelButton(speciesId?.let { data.speciesById[it]?.let(::displayName) } ?: "Choose Pokémon", { sheet = "species" }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown)
                    else -> {
                        PixelSlider(number, { number = it.coerceAtLeast(1) }, 400, "Target Speed", "$number")
                        PixelStepper("Target Speed", number, { number = (number + it).coerceIn(1, 400) }, range = 1..400, signed = false)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelFilterChip("Tailwind", tailwind, { tailwind = !tailwind }, leading = { FieldIcon(FieldIcons.tailwind) })
                    PixelFilterChip("Scarf", scarf, { scarf = !scarf }, leading = { ItemGlyph("choicescarf") })
                    PixelFilterChip("Trick Room", trickRoom, { trickRoom = !trickRoom }, leading = { FieldIcon(FieldIcons.trickRoom) })
                }
                if (trickRoom) Text("Trick Room: the goal is to be slower.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SwitchRow("Must", "Every plan meets it, or there is no plan.", must) { must = it }
            goal?.let { Text(goalLabel(data, it), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            PixelButton("Add", { goal?.let(onAdd) }, Modifier.fillMaxWidth(), enabled = goal != null)
        }
    }

    when (sheet) {
        "species" -> SpeciesPickerSheet(calcRoster(data), { speciesId = it; item = null; theirMove = null; sheet = null }, { sheet = null })
        "item" -> ItemSheet(calcItems(data), item, emptyMap(), { item = it; sheet = null }, { sheet = null }, data.notInChampionsItems)
        "theirMove" -> opponent?.let { o -> MovePickerSheet(moveOptions(data, data.speciesById.getValue(o.speciesId)), { theirMove = it; sheet = null }, { sheet = null }) }
        "myMove" -> MovePickerSheet(moveOptions(data, data.speciesById.getValue(me.speciesId)), { myMove = it; sheet = null }, { sheet = null })
    }
}

/** Under the top threats: how the picked threat's live set was read (liveSetNote), then the usage source line with its credit. */
@Composable
private fun ThreatSource(data: GameData, usage: BestUsage?, threat: ThreatSet?) {
    threat?.let { liveSetNote(data, usage, it.mon.id) }?.let {
        Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
}

/** Columns of the threat grid: 3 when three tiles (the longest word + 50dp for padding, sprite and gaps) fit the width, else 2. */
internal fun threatGridColumns(availableDp: Float, longestWordDp: Float, gapDp: Float = 6f): Int {
    val need = longestWordDp + 50f // 6 + 32 sprite + 6 + 6
    return if (3 * need + 2 * gapDp <= availableDp) 3 else 2
}

/** The hits and roll controls share a row when each gets about 150dp at the current text scale. */
internal fun twoChoicesShareRow(widthDp: Float, fontScale: Float): Boolean = widthDp / fontScale >= 300f

/** The top threats as sprite tiles, three or two to a row; the picked one is the selection ink with its notch (A1). Outspeed adds each one's Speed under its name. */
@Composable
private fun ThreatGrid(data: GameData, threats: List<ThreatSet>, selected: String?, speed: ((ThreatSet) -> Int?)?, onPick: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val tileStyle = t.caption.copy(fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Labels wrap at spaces only, so the longest single word sets how many tiles fit.
        val longest = remember(threats, tileStyle, density) {
            threats.maxOfOrNull { th ->
                th.label.split(' ').maxOf { w -> with(density) { measurer.measure(w, tileStyle, softWrap = false, maxLines = 1).size.width.toDp().value } }
            } ?: 0f
        }
        val cols = threatGridColumns(maxWidth.value, longest)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            threats.chunked(cols).forEach { rowThreats ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowThreats.forEach { th ->
                        val on = th.mon.id == selected
                        val sp = speed?.invoke(th)
                        val species = battleSpecies(data, th.slot)
                        PixelSurface(
                            Modifier.weight(1f).semantics { this.selected = on; contentDescription = if (sp != null) "${th.label} $sp" else th.label },
                            shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
                            contentColor = if (on) pick.content else c.onSurface, shadow = 2.dp, onClick = { onPick(th.mon.id) },
                            role = Role.RadioButton, tileHeight = 48.dp,
                        ) {
                            Row(
                                Modifier.align(Alignment.CenterStart).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PixelSurface(Modifier.size(32.dp), shape = PixelShapes.c2, color = MaterialTheme.pokiColors.tileFill, role = null) {
                                    if (species != null) SpriteSlot(species.spriteId, species.types.first(), 32.dp, contentDescription = null)
                                }
                                Column(Modifier.weight(1f)) {
                                    // A single long word stays whole: it shrinks to the floor, then ends in an ellipsis.
                                    if (' ' in th.label) Text(th.label, style = tileStyle) else FitText(th.label, tileStyle)
                                    if (sp != null) Text(sp.toString(), style = t.numberDense, color = if (on) pick.content else c.onSurfaceVariant)
                                }
                            }
                            if (on) SelectedNotch(pick.notch)
                        }
                    }
                    repeat(cols - rowThreats.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
