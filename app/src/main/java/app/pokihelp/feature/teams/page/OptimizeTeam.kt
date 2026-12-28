package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.pro.prep.AutoRole
import app.pokihelp.core.domain.pro.prep.FoeRow
import app.pokihelp.core.domain.pro.prep.MemberOptimize
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.TeamOptimize
import app.pokihelp.core.domain.pro.prep.autoRole
import app.pokihelp.core.domain.pro.prep.beforeAfterLine
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.metaSecondLine
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.calc.TopCountRow
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ReasonLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val OPTIMIZE_TEAM = "Optimize vs meta"
internal const val OPTIMIZE_PREVIEW = "Preview changes"
internal val OPTIMIZE_VIEWS = listOf("Beats", "Survives")

/**
 * The top [n] foes the optimizer reads: the speed tiers' usage (live as soon as the ladder's ranks show, else the Smogon file), a ranked
 * Pokémon whose live set isn't held yet on its Smogon set (data policy: live first, Smogon fallback).
 */
internal fun optimizeThreats(container: app.pokihelp.AppContainer, doubles: Boolean, data: GameData, n: Int): List<ThreatSet> =
    app.pokihelp.core.data.meta.setsWithFallback(container.meta.speedUsage(doubles, data, n))
        ?.let { app.pokihelp.core.data.meta.threatSets(it, data, n) }.orEmpty()

/** Auto's pick for every filled slot of [slots]. */
internal fun autoRoles(data: GameData, slots: List<TeamSlot>): Map<Int, AutoRole> {
    val ms = slots.map { s -> s.speciesId?.let { memberFacts(data, s) } }
    val plan = speedPlan(ms.filterNotNull())
    return ms.withIndex().mapNotNull { (i, m) -> m?.let { i to autoRole(it, plan) } }.toMap()
}

/** The run behind the Summary's Optimize vs meta: the setup pop-up, the search with its progress, then the preview. */
@Stable
internal class TeamOptimizeRun(private val scope: kotlinx.coroutines.CoroutineScope) {
    var setup by mutableStateOf(false)
    var progress by mutableStateOf<Pair<String, Float>?>(null)
    var preview by mutableStateOf<TeamOptimize?>(null)
    var message by mutableStateOf<String?>(null)
    private var job: Job? = null
    val running: Boolean get() = progress != null

    /**
     * [keepMoves]: slots whose moves stay (S4's "Keep my moves"); every other chosen slot gets its moveset picked too. [brain]: the team
     * brain, for what players run (the move chooser) and the team score (S5: one judge); null skips both.
     */
    fun start(
        data: GameData, slots: List<TeamSlot>, chosen: Map<Int, RoleChoice>, threats: List<ThreatSet>, doubles: Boolean,
        keepMoves: Set<Int> = emptySet(), brain: app.pokihelp.core.domain.brain.TeamBrain? = null,
    ) {
        job?.cancel()
        setup = false
        message = null
        val names = chosen.keys.sorted().map { i -> slots[i].speciesId?.let { battleSpecies(data, slots[i]) }?.let { displayName(it) } ?: "" }
        progress = (names.firstOrNull() ?: "") to 0f
        job = scope.launch {
            try {
                val r = withContext(Dispatchers.Default) {
                    val b = brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain
                    optimizeTeam(
                        data, slots, chosen, threats, doubles, { ensureActive() },
                        { k, of, f -> progress = "${names.getOrElse(k) { "" }} (${(k + 1).coerceAtMost(of)} of $of)" to ((k + f) / of.coerceAtLeast(1)) },
                        chooseMoves = chosen.keys - keepMoves, usageOf = { s -> b?.builds?.usageOf(s) }, teamScore = brain?.let { tb -> { t -> tb.score(t).total } },
                        bans = b?.bans ?: app.pokihelp.core.domain.brain.Bans.NONE,
                    )
                }
                if (r.members.none { it.changed }) message = r.members.firstNotNullOfOrNull { it.scoreNote } ?: "No change: the sets already do the most for these roles" else preview = r
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Something went wrong. Try again."
            } finally {
                progress = null
            }
        }
    }

    fun stop() { job?.cancel(); progress = null }
}

@Composable
internal fun rememberTeamOptimizeRun(): TeamOptimizeRun {
    val scope = rememberCoroutineScope()
    return remember(scope) { TeamOptimizeRun(scope) }
}

/** The ink checkbox: an outlined square, the check in ink when ticked. */
@Composable
internal fun Tick(checked: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(24.dp).pixelBorder(color = if (checked) c.onSurface else c.outline, shape = PixelShapes.c4), contentAlignment = Alignment.Center) {
        if (checked) PixelIcon(PixelIcons.check, null, tint = c.onSurface)
    }
}

/** The setup pop-up: which members, each one's role (Auto by default, its pick stated), Top N, and the gold Preview changes. */
@Composable
internal fun OptimizeSetupDialog(
    data: GameData, slots: List<TeamSlot>, count: Int, onCount: (Int) -> Unit, onDismiss: () -> Unit, only: Int? = null,
    onPreview: (Map<Int, RoleChoice>, Set<Int>) -> Unit,
) {
    val autos = remember(data, slots) { autoRoles(data, slots) }
    var chosen by remember(slots, only) { mutableStateOf(autos.keys.filter { only == null || it == only }.associateWith { RoleChoice.AUTO }) }
    var keep by remember(slots, only) { mutableStateOf(emptySet<Int>()) }
    PickerDialog(OPTIMIZE_TEAM, onDismiss) {
        OptimizeSetupBody(data, slots, autos, chosen, count, onCount, { chosen = it }, only, keep, { keep = it }) { onPreview(chosen, keep) }
    }
}

/** The setup pop-up's content, for screenshots. [chosen]: ticked slots and their role choice. */
@Composable
internal fun ColumnScope.OptimizeSetupBody(
    data: GameData, slots: List<TeamSlot>, autos: Map<Int, AutoRole>, chosen: Map<Int, RoleChoice>, count: Int, onCount: (Int) -> Unit,
    onChosen: (Map<Int, RoleChoice>) -> Unit, only: Int? = null, keepMoves: Set<Int> = emptySet(), onKeepMoves: (Set<Int>) -> Unit = {},
    onPreview: () -> Unit,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var picking by remember { mutableStateOf<Int?>(null) }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        TopCountRow(count, onCount)
        slots.forEachIndexed { i, s ->
            if (only != null && i != only) return@forEachIndexed
            val auto = autos[i] ?: return@forEachIndexed
            val species = battleSpecies(data, s) ?: return@forEachIndexed
            val on = i in chosen
            val choice = chosen[i] ?: RoleChoice.AUTO
            val name = app.pokihelp.core.domain.displayName(species)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox) { v -> onChosen(if (v) chosen + (i to choice) else chosen - i) }
                        .semantics { contentDescription = "Optimize $name" },
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tick(on)
                    SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = s.shiny, contentDescription = null)
                    Column(Modifier.weight(1f)) {
                        OneLineText(name, Modifier.fillMaxWidth(), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                        val moves = if (i in keepMoves) " · keeps its moves" else ""
                        OneLineText((if (choice == RoleChoice.AUTO) "Auto: ${auto.role.label} (${auto.why})" else choice.label) + moves, Modifier.fillMaxWidth(), style = t.caption, color = muted)
                    }
                }
                PixelButton(
                    "${choice.label} ▾", { picking = i }, Modifier.widthIn(max = 140.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                    maxLines = 1, enabled = on, spokenText = "$name's role: ${choice.label}. Change", disabledReason = "Tick $name first",
                )
            }
        }
        val any = chosen.isNotEmpty()
        PixelButton(OPTIMIZE_PREVIEW, onPreview, Modifier.fillMaxWidth().padding(top = 4.dp), enabled = any, maxLines = 1, disabledReason = "Tick a Pokémon first")
        Text("Picks moves, spread, nature and item for each role (Keep my moves in its role list). Nothing changes until you apply.", style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    picking?.let { i ->
        val now = chosen[i] ?: RoleChoice.AUTO
        val keep = i in keepMoves
        OptionsDialog("Role", RoleChoice.entries.map { r ->
            FilterOption(r.label, r == now, { onChosen(chosen + (i to r)); picking = null }, role = Role.RadioButton)
        } + FilterOption(KEEP_MOVES, keep, { onKeepMoves(if (keep) keepMoves - i else keepMoves + i) }, role = Role.Checkbox), single = true, onDismiss = { picking = null })
    }
}

/**
 * The preview before anything changes (the Fit whole team pattern): per member its role, each change old → new, what it loses, its
 * counts before → after, and a compact table of the top foes that the Beats | Survives switch turns between. Each member has a tick;
 * Item Clause holds Apply back with the reason. [onApply] gets the ticked slots (one Undo step).
 */
@Composable
internal fun OptimizePreviewSheet(
    preview: TeamOptimize, data: GameData, onApply: (Set<Int>) -> Unit, onCancel: () -> Unit,
    /** S5: the team score for a team (the brain's TeamScorer); null hides the team line. */
    scoreOf: ((List<TeamSlot>) -> Double)? = null,
) {
    var off by remember(preview) { mutableStateOf(emptySet<Int>()) }
    var view by remember { mutableIntStateOf(0) }
    val changed = preview.members.filter { it.changed }.map { it.slot }.toSet()
    val chosen = changed - off
    val clash = remember(preview, chosen) { improveClash(data, preview.team(chosen), preview.original) }
    // Off the main thread: a full score plays the team's leads against every top team.
    val teamLine by produceState<String?>(null, preview, chosen, scoreOf) {
        value = scoreOf?.let { f -> withContext(Dispatchers.Default) { teamScoreLine(f(preview.original), f(preview.team(chosen))) } }
    }
    PixelBottomSheet(onCancel, title = OPTIMIZE_TEAM) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.sm)) {
            OptimizePreviewBody(preview, data, off, { slot, on -> off = if (on) off - slot else off + slot }, view, { view = it })
        }
        Column(Modifier.fillMaxWidth().padding(start = screenPadding(), end = screenPadding(), top = Spacing.sm, bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            teamLine?.let { OneLineText(it, Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body.copy(fontFeatureSettings = "tnum")) }
            clash?.let { ReasonLine(Reason("opt:clash", it, tone = Tone.WARN), oneLine = true) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton(FIT_CANCEL_PREVIEW, onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = "Cancel, keep the team as it is")
                PixelButton(
                    FIT_APPLY, { onApply(chosen) }, Modifier.weight(1f), enabled = chosen.isNotEmpty() && clash == null, maxLines = 1,
                    shorter = listOf("Apply"), disabledReason = clash ?: FIT_NONE_CHOSEN, feedback = null,
                )
            }
        }
    }
}

/** The preview's list, for screenshots. [off]: unticked slots; [view] 0 Beats, 1 Survives. */
@Composable
internal fun OptimizePreviewBody(
    preview: TeamOptimize, data: GameData, off: Set<Int>, onToggle: (Int, Boolean) -> Unit, view: Int, onView: (Int) -> Unit, tableRows: Int = Int.MAX_VALUE,
) = Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SegmentedControl(OPTIMIZE_VIEWS, view, onView, Modifier.fillMaxWidth(), allowStack = false)
    val pickable = preview.members.count { it.changed } > 1
    var attacksOpen by remember(preview) { mutableStateOf(emptySet<Int>()) }
    preview.members.forEach { m ->
        PixelDivider()
        val checked = m.slot !in off
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            val head = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            Row(
                if (pickable && m.changed) head.toggleable(checked, role = Role.Checkbox) { onToggle(m.slot, it) }.semantics { contentDescription = "Apply ${m.name}'s changes" } else head,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pickable && m.changed) Tick(checked)
                battleSpecies(data, preview.original[m.slot])?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, shiny = preview.original[m.slot].shiny, contentDescription = null) }
                Column(Modifier.weight(1f)) {
                    OneLineText(m.name, Modifier.fillMaxWidth().semantics { heading() }, style = t.cardTitle)
                    OneLineText(m.role.label + (m.autoWhy?.let { " · Auto: $it" } ?: ""), Modifier.fillMaxWidth(), style = t.caption, color = muted)
                }
            }
            Column(Modifier.alpha(if (checked || !m.changed) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (!m.changed) Text(m.scoreNote ?: "No change: its set already does the most for this role", style = t.body, color = muted)
                m.changes.filter { it.first != MOVES_ROW }.forEach { (label, values) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(label, Modifier.widthIn(min = 60.dp), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
                        OneLineText(buildAnnotatedString { withStyle(SpanStyle(color = muted)) { append("${values.first} → ") }; append(values.second) }, Modifier.weight(1f), style = t.body)
                    }
                }
                // S4: each changed move with why, then what the new moves give up (in [MemberOptimize.loses]).
                m.after.moveChanges.forEach { c ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(MOVES_ROW, Modifier.widthIn(min = 60.dp), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
                        Text(app.pokihelp.feature.calc.moveChangeLine(c), Modifier.weight(1f), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (m.changed) m.scoreNote?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                val support = m.role == SpreadRole.SUPPORT
                // A support's worth is its job: moving first for it and staying in; its attacks are details behind ▾.
                OneLineText(if (support) supportLine(m, preview.top) else beforeAfterLine(m, preview.top), Modifier.fillMaxWidth(), style = t.body.copy(fontFeatureSettings = "tnum"))
                if (!support) metaSecondLine(m.after)?.let { OneLineText(it, Modifier.fillMaxWidth(), style = t.caption, color = muted) }
                m.loses?.let { Text(it, style = t.body, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                m.notes.forEach { Text(it, style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                val rows = m.after.rows.take(tableRows)
                if (support && view == 0) {
                    val open = m.slot in attacksOpen
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(open, role = Role.Button) { attacksOpen = if (it) attacksOpen + m.slot else attacksOpen - m.slot },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OneLineText("Its attacks (${rows.size})", Modifier.weight(1f), style = t.label)
                        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
                    }
                    if (open) rows.forEach { FoeTableRow(data, it, false) }
                } else rows.forEach { FoeTableRow(data, it, view == 1) }
            }
        }
    }
}

/** The role list's S4 switch. */
internal const val KEEP_MOVES = "Keep my moves"

/** The Moves change row's label. */
internal const val MOVES_ROW = "Moves"

/** S5: "Team score 71.2 → 73.0", the team as it is against the ticked changes. */
internal fun teamScoreLine(before: Double, after: Double): String =
    "Team score ${String.format(java.util.Locale.ROOT, "%.1f", before)} → ${String.format(java.util.Locale.ROOT, "%.1f", after)}"

/** A support's line: "Moves before 19 of 20 · Not OHKO'd by 13 → 17 · Survives 2 hits from 9". */
internal fun supportLine(m: MemberOptimize, top: Int): String =
    "Moves before ${m.after.firsts} of $top · Not OHKO'd by ${m.before.notOhkod} → ${m.after.notOhkod} · Survives 2 hits from ${m.after.notTwoHkod}"

/** One foe: sprite, name, then my best hit (Beats) or its best hit into me (Survives): move, range and the verdict. */
@Composable
private fun FoeTableRow(data: GameData, r: FoeRow, survives: Boolean) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        data.speciesById[r.speciesId]?.let { SpriteSlot(it.spriteId, it.types.first(), 24.dp, contentDescription = null) }
        OneLineText(r.name, Modifier.weight(0.9f), style = t.caption)
        val (what, verdict) = if (!survives) {
            val acc = if (r.myAccuracy < 1.0) " ${(r.myAccuracy * 100).roundToInt()}%" else ""
            // Every move it has does nothing (Psychic into Kingambit): say so rather than "0–0%".
            if (r.myMove == null || r.myMax <= 0.0) (if (r.myMove == null) "No attack" else "Immune") to "—"
            else "${r.myMove} ${r.myMin.roundToInt()}–${r.myMax.roundToInt()}%" to when (r.myTier) { 1 -> "OHKO$acc"; 2 -> "2HKO$acc"; else -> "—" }
        } else {
            "${r.theirMove ?: "—"} ${r.theirMin.roundToInt()}–${r.theirMax.roundToInt()}%" to when (r.theirTier) { 1 -> "KO'd"; 2 -> "Survives 1"; 3 -> "Survives 2"; else -> "Survives 3" }
        }
        OneLineText(what, Modifier.weight(1.3f), style = t.caption)
        OneLineText(verdict, Modifier.widthIn(min = 64.dp), style = t.caption.copy(fontWeight = FontWeight.SemiBold), color = if (verdict == "—") muted else androidx.compose.ui.graphics.Color.Unspecified)
    }
}
