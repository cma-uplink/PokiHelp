package app.pokihelp.feature.builder

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChoiceGrid
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.EngineWayOn
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.PickRow

internal const val BUILDER_TITLE = "What do you want to do?"
/** The switch for "only the Pokémon marked as mine". */
internal const val ONLY_OWNED = "Only ones I own"
internal const val STRONG_TEAM = "Build me a strong team"
internal const val NEEDS_POKEMON = "Needs a Pokémon on the team"
internal const val NEEDS_MOVES = "Needs a Pokémon with moves"
internal const val CHOOSE_PROBLEM = "Choose what you lose to first"
internal const val SETTLE_TITLE = "Before it starts"
internal const val ALLOW_IT = "Allow it"
internal const val KEEP_STYLE = "Keep the style"
internal const val CHANGE_LOCKS = "Change the locks"
internal const val LEAVE_OUT_TITLE = "Leave which one out?"

/** A task as the pop-up shows it: [blocked] says why it can't be chosen now. */
internal data class TaskRow(val task: BuilderTask, val title: String, val help: String, val blocked: String? = null)

/** The five things the builder does, for this team. An empty team has nothing to fix or tune yet. */
internal fun taskRows(slots: List<TeamSlot>): List<TaskRow> {
    val filled = slots.filter { it.speciesId != null }
    return listOf(
        if (filled.isEmpty()) TaskRow(BuilderTask.BETTER, STRONG_TEAM, "Six that play well together") else TaskRow(BuilderTask.BETTER, "Make it better overall", "Raise the grade"),
        TaskRow(BuilderTask.META, "Beat the meta", "The top Pokémon, or the ones you pick"),
        TaskRow(BuilderTask.AROUND, "Build around a Pokémon", "Start from your favourite"),
        TaskRow(BuilderTask.FIX, "Fix a weakness", "“I keep losing to Trick Room”", NEEDS_POKEMON.takeIf { filled.isEmpty() }),
        TaskRow(BuilderTask.TUNE, "Only tune the sets", "Same Pokémon; new points, items and moves", NEEDS_MOVES.takeIf { filled.none { s -> s.moves.any { it != null } } }),
    )
}

/** What the request of [task] keeps of the pop-up's choices: tuning never swaps, and only a weakness has a problem. */
internal fun finalRequest(r: BuilderRequest): BuilderRequest = r.copy(
    limit = if (r.task == BuilderTask.TUNE) ChangeLimit.SETS else r.limit,
    style = if (r.task == BuilderTask.TUNE) BuilderStyle.ANY else r.style,
    problem = r.problem.takeIf { r.task == BuilderTask.FIX },
    foes = if (r.task == BuilderTask.META) r.foes else emptySet(),
    onlySlot = r.onlySlot.takeIf { r.task == BuilderTask.TUNE },
)

/** "Rillaboom", "Rock moves", "Trick Room", "A lost match". */
internal fun problemWords(p: BuilderProblem, data: GameData): String = when (p) {
    is BuilderProblem.Foe -> speciesName(data, p.speciesId)
    is BuilderProblem.Type -> "${p.type} attacks"
    is BuilderProblem.Style -> p.style.label
    is BuilderProblem.LostMatch -> "A lost match"
}

internal fun speciesName(data: GameData, id: String): String = data.speciesById[id]?.let(::displayName) ?: id

private enum class Picking(val title: String) { FOE("Beat which Pokémon?"), PROBLEM("Which Pokémon beats you?"), TYPE("Which attacks beat you?"), LEAVE_OUT(LEAVE_OUT_TITLE), LOCKS("") }

/**
 * The builder's one question: what to do, then in one line each how much may change, the style, and what must stay. Rarer limits stand
 * behind "More limits". [styles]: the ones that can be built; no other is shown. [topN]: the app-wide number of top Pokémon.
 */
@Composable
fun BuilderSheet(
    request: BuilderRequest, data: GameData, styles: List<BuilderStyle>, onStart: (BuilderRequest) -> Unit, onDismiss: () -> Unit,
    topN: Int? = null, usage: @Composable () -> BestUsage? = { AppUsage(data) },
) {
    val rows = taskRows(request.slots)
    var r by rememberSaveable(request, stateSaver = RequestSaver) {
        mutableStateOf(if (rows.first { it.task == request.task }.blocked != null) request.copy(task = BuilderTask.BETTER) else request)
    }
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    val blocked = CHOOSE_PROBLEM.takeIf { r.task == BuilderTask.FIX && r.problem == null }
    PixelBottomSheet(onDismiss, title = BUILDER_TITLE) {
        EngineSheetBody(bottom = { EngineApply({ onStart(finalRequest(r)) }, label = "Start", blocked = blocked) }) {
            Column(Modifier.selectableGroup()) {
                rows.forEach { row -> TaskLine(row, r.task == row.task) { r = r.copy(task = row.task) } }
            }
            PixelDivider(Modifier.padding(top = Spacing.xs))
            Limits(r, data, styles, topN, { r = it }) { picking = it }
        }
    }
    when (picking) {
        null -> {}
        Picking.LOCKS -> LocksSheet(r.slots, data, { r = r.copy(slots = it) }, { picking = null })
        Picking.TYPE -> PickerDialog(Picking.TYPE.title, { picking = null }) {
            TypeChoiceGrid(
                setOfNotNull((r.problem as? BuilderProblem.Type)?.type), { r = r.copy(problem = BuilderProblem.Type(it)); picking = null },
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp), max = 1,
            )
        }
        Picking.FOE -> PickSpeciesDialog(Picking.FOE.title, data, usage, { r = r.copy(foes = r.foes + it) }) { picking = null }
        Picking.PROBLEM -> PickSpeciesDialog(Picking.PROBLEM.title, data, usage, { r = r.copy(problem = BuilderProblem.Foe(it)) }) { picking = null }
        Picking.LEAVE_OUT -> PickSpeciesDialog(Picking.LEAVE_OUT.title, data, usage, { r = r.copy(exclude = r.exclude + it) }) { picking = null }
    }
}

@Composable
private fun TaskLine(row: TaskRow, chosen: Boolean, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    PickRow(chosen, onPick, Modifier.semantics(mergeDescendants = true) {}, enabled = row.blocked == null, minHeight = 48.dp, role = Role.RadioButton) { muted ->
        if (row.blocked == null) Text(row.title, style = t.cardTitle) else Text(row.title, style = t.cardTitle, color = soft)
        Text(row.blocked ?: row.help, style = t.caption, color = muted)
    }
}

/** One line a limit, each with its label in the same narrow column. */
@Composable
private fun Limits(r: BuilderRequest, data: GameData, styles: List<BuilderStyle>, topN: Int?, onChange: (BuilderRequest) -> Unit, onPick: (Picking) -> Unit) {
    val filled = r.slots.filter { it.speciesId != null }
    var more by rememberSaveable { mutableStateOf(false) }
    val width = filterLabelWidth(listOf("Lose to", "Against", "Change", "Style", "Keep", "Main", "From", "Leave out"))
    @Composable fun line(label: String, options: List<FilterOption>, title: String, single: Boolean = true) =
        CompactFilterRow(label, options, labelWidth = width, single = single, title = title)

    when (r.task) {
        BuilderTask.META -> line(
            "Against",
            listOf(FilterOption(topN?.let { "Top $it" } ?: "Top Pokémon", r.foes.isEmpty(), { onChange(r.copy(foes = emptySet())) })) +
                r.foes.map { id -> FilterOption(speciesName(data, id), true, { onChange(r.copy(foes = r.foes - id)) }, spoken = "${speciesName(data, id)}, take off the list") } +
                FilterOption("Choose…", false, { onPick(Picking.FOE) }, spoken = "Choose a Pokémon to beat", role = Role.Button),
            "Beat which Pokémon", single = false,
        )
        BuilderTask.FIX -> {
            val p = r.problem
            val special = p?.takeIf { it !is BuilderProblem.Style }?.let { FilterOption(problemWords(it, data), true, {}) }
            line(
                "Lose to",
                listOfNotNull(special) + listOf(
                    FilterOption("A Pokémon…", false, { onPick(Picking.PROBLEM) }, role = Role.Button),
                    FilterOption("A type…", false, { onPick(Picking.TYPE) }, role = Role.Button),
                ) + PROBLEM_STYLES.map { s -> FilterOption(s.label, (p as? BuilderProblem.Style)?.style == s, { onChange(r.copy(problem = BuilderProblem.Style(s))) }) },
                "What you lose to",
            )
        }
        else -> {}
    }
    if (filled.isNotEmpty() && r.task != BuilderTask.TUNE && r.task != BuilderTask.AROUND)
        line("Change", ChangeLimit.entries.map { l -> FilterOption(l.label, r.limit == l, { onChange(r.copy(limit = l)) }) }, "How much may change")
    val offered = (listOf(BuilderStyle.ANY) + styles).distinct()
    if (offered.size > 1 && r.task != BuilderTask.TUNE && r.task != BuilderTask.AROUND)
        line("Style", offered.map { s -> FilterOption(s.label, r.style == s, { onChange(r.copy(style = s)) }) }, "Style")
    if (filled.isNotEmpty() && r.task != BuilderTask.AROUND) {
        val locked = filled.filter { lockedParts(it).isNotEmpty() }
        line(
            "Keep",
            locked.map { s -> FilterOption(slotName(data, s), true, { onPick(Picking.LOCKS) }, spoken = "${slotName(data, s)}, locked: ${lockWords(s)}", role = Role.Button) } +
                FilterOption(if (locked.isEmpty()) "Choose…" else "More…", false, { onPick(Picking.LOCKS) }, spoken = "Choose what must stay", role = Role.Button),
            "Keep", single = false,
        )
    }
    if (r.task != BuilderTask.TUNE) PoolFrom(r.ownedOnly, width) { onChange(r.copy(ownedOnly = it)) }
    FoldRow(moreWords(r, data), more) { more = !more }
    if (more) {
        if (filled.isNotEmpty() && r.task != BuilderTask.AROUND) line(
            "Main",
            listOf(FilterOption("The Mega", r.main == null, { onChange(r.copy(main = null)) }, spoken = "The Mega is the main Pokémon")) +
                filled.map { s -> FilterOption(slotName(data, s), r.main == s.speciesId, { onChange(r.copy(main = s.speciesId)) }) },
            "Main Pokémon, never swapped out",
        )
        PoolLeaveOut(r.exclude, data, width, { onChange(r.copy(exclude = it)) }) { onPick(Picking.LEAVE_OUT) }
    }
}

/** Which Pokémon a search may use: any, or only the player's own. Always in sight, never behind a fold. [width]: the column its label shares with the other lines. */
@Composable
internal fun PoolFrom(ownedOnly: Boolean, width: Dp, onChange: (Boolean) -> Unit) = CompactFilterRow(
    "From", listOf(FilterOption("Any Pokémon", !ownedOnly, { onChange(false) }), FilterOption(ONLY_OWNED, ownedOnly, { onChange(true) })),
    labelWidth = width, single = true, title = "Which Pokémon it may use",
)

/** The Pokémon left out this time. */
@Composable
internal fun PoolLeaveOut(out: Set<String>, data: GameData, width: Dp, onChange: (Set<String>) -> Unit, onLeaveOut: () -> Unit) = CompactFilterRow(
    "Leave out",
    out.map { id -> FilterOption(speciesName(data, id), true, { onChange(out - id) }, spoken = "${speciesName(data, id)}, allow again") } +
        FilterOption("Choose…", false, onLeaveOut, spoken = "Choose a Pokémon to leave out", role = Role.Button),
    labelWidth = width, single = false, title = "Left out this time",
)

/** What stands behind the fold, so a limit that is set is never hidden: "More limits: main Swampert, 2 left out". */
internal fun moreWords(r: BuilderRequest, data: GameData): String {
    val set = listOfNotNull(
        r.main?.let { "main ${speciesName(data, it)}" }, r.exclude.size.takeIf { it > 0 }?.let { "$it left out" },
    )
    return if (set.isEmpty()) "More limits" else "More limits: " + set.joinToString(", ")
}

/** What a team can lose to: every style but "any" and "balance", which say nothing to play against. */
private val PROBLEM_STYLES = BuilderStyle.entries - setOf(BuilderStyle.ANY, BuilderStyle.BALANCE, BuilderStyle.BOTH)

/**
 * What must be settled before any search. Locks that can't both hold lead to the locks; a style that needs more than the request allows
 * has exactly two ways out. [onSettle] gets the way out, [onStart] the request with changed locks.
 */
@Composable
internal fun SettleSheet(ui: BuilderUi.Settle, data: GameData, onSettle: (BuilderRequest) -> Unit, onStart: (BuilderRequest) -> Unit, onDismiss: () -> Unit) {
    var locks by rememberSaveable { mutableStateOf(false) }
    if (locks) { LocksEditor(ui.request, data, onStart) { locks = false }; return }
    val conflicts = ui.check.conflicts
    val need = ui.check.style
    PixelBottomSheet(onDismiss, title = SETTLE_TITLE) {
        EngineSheetBody(bottom = {
            if (conflicts.isNotEmpty()) PixelButton(CHANGE_LOCKS, { locks = true }, Modifier.fillMaxWidth())
            else if (need != null) {
                PixelButton(ALLOW_IT, { onSettle(need.allowed) }, Modifier.fillMaxWidth())
                EngineWayOn(KEEP_STYLE, { onSettle(need.kept) }, "Keep the style the team has", Modifier.padding(top = Spacing.sm))
            }
        }) {
            if (conflicts.isNotEmpty()) conflicts.forEach { MarkedLine(it.text, StatusTone.WARN, Modifier.padding(vertical = Spacing.xs)) }
            else if (need != null) {
                MarkedLine(need.text, StatusTone.WARN, Modifier.padding(vertical = Spacing.xs))
                val out = need.protectedSlots.sorted().mapNotNull { ui.request.slots.getOrNull(it)?.takeIf { s -> s.speciesId != null }?.let { s -> slotName(data, s) } }
                val soft = MaterialTheme.colorScheme.onSurfaceVariant
                if (out.isNotEmpty()) MarkedLine("It would also replace ${out.joinToString(" and ")}, which it protects now.", StatusTone.WARN, Modifier.padding(vertical = Spacing.xs))
                Text("Keep the style: your team stays as it plays now.", Modifier.padding(vertical = Spacing.xs), style = MaterialTheme.pokiType.caption, color = soft)
            }
        }
    }
}

/** The locks of [request]'s team; closing it asks again when they changed. */
@Composable
internal fun LocksEditor(request: BuilderRequest, data: GameData, onStart: (BuilderRequest) -> Unit, onClose: () -> Unit) {
    var r by rememberSaveable(request, stateSaver = RequestSaver) { mutableStateOf(request) }
    LocksSheet(r.slots, data, { r = r.copy(slots = it) }, { onClose(); if (r.slots != request.slots) onStart(r) })
}
