package app.pokihelp.feature.builder

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.buttonColors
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
import app.pokihelp.feature.teams.page.builderLabel

internal const val BEAT_META = "Beat the meta"
internal const val KEEP_POKEMON = "Keep my Pokémon"
internal const val FIND_CHANGES = "Find the changes"
/** The switch for "only the Pokémon marked as mine". */
internal const val ONLY_OWNED = "Only ones I own"
internal const val STRONG_TEAM = "Build me a strong team"
internal const val NEEDS_MOVES = "Needs a Pokémon with moves"
internal const val SETTLE_TITLE = "Before it starts"
internal const val ALLOW_IT = "Allow it"
internal const val KEEP_STYLE = "Keep the style"
internal const val CHANGE_LOCKS = "Change the locks"
internal const val LEAVE_OUT_TITLE = "Leave which one out?"

/** A task as the pop-up shows it: [blocked] says why it can't be chosen now. */
internal data class TaskRow(val task: BuilderTask, val title: String, val help: String, val blocked: String? = null)

/**
 * What the builder does for this team, the usual one first; a tap starts it (owner 2027-01-01: "confusing to know what to press"). A problem
 * the window was opened with stands before it. An empty team can only be built.
 */
internal fun taskRows(r: BuilderRequest, data: GameData): List<TaskRow> {
    val filled = r.slots.filter { it.speciesId != null }
    if (filled.isEmpty()) return listOf(TaskRow(BuilderTask.BETTER, STRONG_TEAM, "Six that play well together"), TaskRow(BuilderTask.AROUND, "Build around a Pokémon", "Start from your favourite"))
    return listOfNotNull(
        r.problem?.let { TaskRow(BuilderTask.FIX, "Fix: ${problemWords(it, data)}", "Who helps, and what your sets can do") },
        TaskRow(BuilderTask.BETTER, "Make the team better", betterHelp(r)),
        TaskRow(BuilderTask.TUNE, KEEP_POKEMON, "Only better moves, items and points", NEEDS_MOVES.takeIf { filled.none { s -> s.moves.any { it != null } } }),
        TaskRow(BuilderTask.META, BEAT_META, "You choose how many top Pokémon to beat"),
    )
}

/** What "Make the team better" may do: "Fills 2 places, swaps up to 2 Pokémon". */
private fun betterHelp(r: BuilderRequest): String {
    val free = TEAM_SIZE - r.slots.count { it.speciesId != null }
    val swaps = when (r.limit) { ChangeLimit.SETS -> "changes sets only"; ChangeLimit.FEW -> "swaps up to 2 Pokémon"; ChangeLimit.ANY -> "may swap any Pokémon" }
    return if (free > 0) "Fills $free ${if (free == 1) "place" else "places"}, $swaps" else swaps.replaceFirstChar(Char::uppercase)
}

/** What the request keeps of the window's choices: tuning never swaps, and only a weakness has a problem. */
internal fun finalRequest(r: BuilderRequest): BuilderRequest = r.copy(
    limit = if (r.task == BuilderTask.TUNE) ChangeLimit.SETS else r.limit,
    style = if (r.task == BuilderTask.TUNE) BuilderStyle.ANY else r.style,
    problem = r.problem.takeIf { r.task == BuilderTask.FIX },
    foes = if (r.task == BuilderTask.META) r.foes else emptySet(),
    top = r.top.takeIf { r.task == BuilderTask.META },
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

private enum class Picking(val title: String) { FOE("Beat which Pokémon?"), LEAVE_OUT(LEAVE_OUT_TITLE), LOCKS("") }

/**
 * The way into the builder: a few choices, each a button that starts the search. "Beat the meta" first asks which foes, on its own page.
 * Only "From" stands beside them; the rest is behind "More options". [styles]: the ones that can be built; no other is shown. [topN]: the
 * app-wide number of top Pokémon.
 */
@Composable
fun BuilderSheet(
    request: BuilderRequest, data: GameData, styles: List<BuilderStyle>, onStart: (BuilderRequest) -> Unit, onDismiss: () -> Unit,
    topN: Int? = null, usage: @Composable () -> BestUsage? = { AppUsage(data) },
) {
    var r by rememberSaveable(request, stateSaver = RequestSaver) { mutableStateOf(request) }
    val empty = r.slots.none { it.speciesId != null }
    var foes by rememberSaveable { mutableStateOf(request.task == BuilderTask.META && !empty) }
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    val start = { task: BuilderTask -> onStart(finalRequest(r.copy(task = task))) }
    PixelBottomSheet(onDismiss, title = if (foes) BEAT_META else builderLabel(r.slots), onTitleBack = if (foes) ({ foes = false }) else null) {
        if (foes) EngineSheetBody(bottom = { EngineApply({ start(BuilderTask.META) }, label = FIND_CHANGES) }) { MetaFoes(r, data, topN, { r = it }) { picking = Picking.FOE } }
        else EngineSheetBody {
            Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                taskRows(r, data).forEachIndexed { i, row -> TaskButton(row, gold = i == 0) { if (row.task == BuilderTask.META) foes = true else start(row.task) } }
            }
            val width = filterLabelWidth(listOf("Change", "Style", "Keep", "Main", "From", "Leave out"))
            PoolFrom(r.ownedOnly, width, Modifier.padding(top = Spacing.sm)) { r = r.copy(ownedOnly = it) }
            Limits(r, data, styles, width, { r = it }) { picking = it }
        }
    }
    when (picking) {
        null -> {}
        Picking.LOCKS -> LocksSheet(r.slots, data, { r = r.copy(slots = it) }, { picking = null })
        Picking.FOE -> PickSpeciesDialog(Picking.FOE.title, data, usage, { r = r.copy(foes = r.foes + it) }) { picking = null }
        Picking.LEAVE_OUT -> PickSpeciesDialog(Picking.LEAVE_OUT.title, data, usage, { r = r.copy(exclude = r.exclude + it) }) { picking = null }
    }
}

/** One choice: what it does, and under it what may change. A tap starts it. */
@Composable
private fun TaskButton(row: TaskRow, gold: Boolean, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val look = buttonColors(if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, row.blocked == null, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    PixelSurface(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, shape = PixelShapes.c4, color = look.fill, contentColor = look.ink, border = look.border,
        shadow = if (row.blocked == null) 2.dp else 0.dp, onClick = onClick, enabled = row.blocked == null,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.title, style = t.cardTitle)
                Text(row.blocked ?: row.help, style = t.caption)
            }
            PixelGlyph(Glyphs.chevronRight)
        }
    }
}

/** Which foes "Beat the meta" goes after: the top ones, and any the player adds to them. */
@Composable
private fun MetaFoes(r: BuilderRequest, data: GameData, topN: Int?, onChange: (BuilderRequest) -> Unit, onAdd: () -> Unit) {
    val width = filterLabelWidth(listOf("Top", "Also"))
    val top = r.top ?: topN ?: TEAM_FOE_COUNT_DEFAULT
    Text("Finds changes so your team beats as many of these as it can. Protect and support moves still count.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    CompactFilterRow("Top", TEAM_FOE_COUNTS.map { n -> FilterOption("$n", n == top, { onChange(r.copy(top = n)) }, spoken = "Top $n") }, labelWidth = width, single = true, title = "How many top Pokémon")
    CompactFilterRow(
        "Also",
        r.foes.map { id -> FilterOption(speciesName(data, id), true, { onChange(r.copy(foes = r.foes - id)) }, spoken = "${speciesName(data, id)}, take off the list") } +
            FilterOption("Add Pokémon…", false, onAdd, spoken = "Add a Pokémon to beat", role = Role.Button),
        labelWidth = width, single = false, title = "Also beat",
    )
    if (moreWords(r, data) != MORE_OPTIONS) Text(moreWords(r, data), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The settings most searches never need, behind one fold; its line names whatever is set. */
@Composable
private fun Limits(r: BuilderRequest, data: GameData, styles: List<BuilderStyle>, width: Dp, onChange: (BuilderRequest) -> Unit, onPick: (Picking) -> Unit) {
    val filled = r.slots.filter { it.speciesId != null }
    var more by rememberSaveable { mutableStateOf(false) }
    @Composable fun line(label: String, options: List<FilterOption>, title: String, single: Boolean = true) =
        CompactFilterRow(label, options, labelWidth = width, single = single, title = title)
    FoldRow(moreWords(r, data), more) { more = !more }
    if (!more) return
    // No "Sets only" here: that is "Keep my Pokémon".
    if (filled.isNotEmpty()) line("Change", (ChangeLimit.entries - ChangeLimit.SETS).map { l -> FilterOption(l.label, r.limit == l, { onChange(r.copy(limit = l)) }) }, "How much may change")
    val offered = (listOf(BuilderStyle.ANY) + styles).distinct()
    if (offered.size > 1) line("Style", offered.map { s -> FilterOption(s.label, r.style == s, { onChange(r.copy(style = s)) }) }, "Style")
    if (filled.isNotEmpty()) {
        val locked = filled.filter { lockedParts(it).isNotEmpty() }
        line(
            "Keep",
            locked.map { s -> FilterOption(slotName(data, s), true, { onPick(Picking.LOCKS) }, spoken = "${slotName(data, s)}, locked: ${lockWords(s)}", role = Role.Button) } +
                FilterOption(if (locked.isEmpty()) "Choose…" else "More…", false, { onPick(Picking.LOCKS) }, spoken = "Choose what must stay", role = Role.Button),
            "Keep", single = false,
        )
        line(
            "Main",
            listOf(FilterOption("The Mega", r.main == null, { onChange(r.copy(main = null)) }, spoken = "The Mega is the main Pokémon")) +
                filled.map { s -> FilterOption(slotName(data, s), r.main == s.speciesId, { onChange(r.copy(main = s.speciesId)) }) },
            "Main Pokémon, never swapped out",
        )
    }
    PoolLeaveOut(r.exclude, data, width, { onChange(r.copy(exclude = it)) }) { onPick(Picking.LEAVE_OUT) }
}

/** Which Pokémon a search may use: any, or only the player's own. Always in sight, never behind a fold. [width]: the column its label shares with the other lines. */
@Composable
internal fun PoolFrom(ownedOnly: Boolean, width: Dp, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) = CompactFilterRow(
    "From", listOf(FilterOption("Any Pokémon", !ownedOnly, { onChange(false) }), FilterOption(ONLY_OWNED, ownedOnly, { onChange(true) })),
    labelWidth = width, single = true, title = "Which Pokémon it may use", modifier = modifier,
)

/** The Pokémon left out this time. */
@Composable
internal fun PoolLeaveOut(out: Set<String>, data: GameData, width: Dp, onChange: (Set<String>) -> Unit, onLeaveOut: () -> Unit) = CompactFilterRow(
    "Leave out",
    out.map { id -> FilterOption(speciesName(data, id), true, { onChange(out - id) }, spoken = "${speciesName(data, id)}, allow again") } +
        FilterOption("Choose…", false, onLeaveOut, spoken = "Choose a Pokémon to leave out", role = Role.Button),
    labelWidth = width, single = false, title = "Left out this time",
)

internal const val MORE_OPTIONS = "More options"

/** The fold's line, so a setting that is on is never hidden: "More options: Trick Room, main Swampert, 2 left out". */
internal fun moreWords(r: BuilderRequest, data: GameData): String {
    val kept = r.slots.count { it.speciesId != null && lockedParts(it).isNotEmpty() }
    val set = listOfNotNull(
        "may change anything".takeIf { r.limit == ChangeLimit.ANY && r.slots.any { it.speciesId != null } }, r.style.label.takeIf { r.style != BuilderStyle.ANY },
        kept.takeIf { it > 0 }?.let { "$it kept" }, r.main?.let { "main ${speciesName(data, it)}" }, r.exclude.size.takeIf { it > 0 }?.let { "$it left out" },
    )
    return if (set.isEmpty()) MORE_OPTIONS else "$MORE_OPTIONS: " + set.joinToString(", ")
}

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
