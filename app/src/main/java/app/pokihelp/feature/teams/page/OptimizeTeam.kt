package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.FilterSwitchRow
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.AutoRole
import app.pokihelp.core.domain.pro.prep.FoeRow
import app.pokihelp.core.domain.pro.prep.MemberOptimize
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.TeamOptimize
import app.pokihelp.core.domain.pro.prep.autoRole
import app.pokihelp.core.domain.pro.prep.metaSecondLine
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.calc.TopCountRow
import app.pokihelp.feature.dex.possessive
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ArrowLine
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineCheckbox
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.ScoreHeadline
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    /** The team the run works on: what it finds is for this team alone. */
    private var team: List<TeamSlot> = emptyList()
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
        team = slots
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

    /** [now] is the team on the page: with another one the search stops and its preview goes, as its score is no longer this team's. */
    fun follow(now: List<TeamSlot>) {
        if (now == team || !running && preview == null) return
        stop()
        preview = null
        message = TEAM_CHANGED
    }
}

@Composable
internal fun rememberTeamOptimizeRun(): TeamOptimizeRun {
    val scope = rememberCoroutineScope()
    // The open setup pop-up lives through a rotation; a search at work does not.
    return rememberSaveable(saver = Saver({ it.setup }, { TeamOptimizeRun(scope).apply { setup = it } })) { TeamOptimizeRun(scope) }
}

/** The setup pop-up (B4): which members, each one's role (Auto by default, its pick stated), Top N, and the gold Preview changes. */
@Composable
internal fun OptimizeSetupDialog(
    data: GameData, slots: List<TeamSlot>, count: Int, onCount: (Int) -> Unit, onDismiss: () -> Unit, only: Int? = null,
    onPreview: (Map<Int, RoleChoice>, Set<Int>) -> Unit,
) {
    val autos = remember(data, slots) { autoRoles(data, slots) }
    // As plain lists, so the choices live through a rotation: the ticked slots, the role picked for a slot, and the slots that keep their moves.
    var off by rememberSaveable(slots, only) { mutableStateOf(emptyList<Int>()) }
    var roles by rememberSaveable(slots, only) { mutableStateOf(List(slots.size) { RoleChoice.AUTO.name }) }
    var keep by rememberSaveable(slots, only) { mutableStateOf(emptyList<Int>()) }
    var picking by rememberSaveable(slots, only) { mutableStateOf<Int?>(null) }
    val all = autos.keys.filter { only == null || it == only }.associateWith { RoleChoice.valueOf(roles.getOrElse(it) { RoleChoice.AUTO.name }) }
    val chosen = all - off.toSet()
    val scroll = rememberScrollState()
    // One pop-up at a time: the role's stands in place of the setup, which comes back as it was.
    if (picking?.let { autos[it] } == null) PickerDialog(OPTIMIZE_TEAM, onDismiss) {
        OptimizeSetupBody(data, slots, autos, all, off.toSet(), count, onCount, { i, on -> off = if (on) off - i else off + i }, { picking = it }, scroll) { onPreview(chosen, keep.toSet() intersect chosen.keys) }
    }
    picking?.let { i ->
        val auto = autos[i] ?: return@let
        PickerDialog("${possessive(memberName(data, slots[i]))} role", { picking = null }) {
            OptimizeRoleBody(auto, all[i] ?: RoleChoice.AUTO, { roles = roles.mapIndexed { n, r -> if (n == i) it.name else r }; picking = null }, i in keep) { keep = if (it) keep + i else keep - i }
        }
    }
}

private fun memberName(data: GameData, slot: TeamSlot): String = battleSpecies(data, slot)?.let { displayName(it) }.orEmpty()

/** What a member's role button says: "Auto: Support", or the role the user picked. */
internal fun roleWords(choice: RoleChoice, auto: AutoRole): String = if (choice == RoleChoice.AUTO) "Auto: ${auto.role.label}" else choice.label

/** The setup pop-up's content. [roles]: every member's role choice; [off]: the slots that are not ticked. */
@Composable
internal fun ColumnScope.OptimizeSetupBody(
    data: GameData, slots: List<TeamSlot>, autos: Map<Int, AutoRole>, roles: Map<Int, RoleChoice>, off: Set<Int>, count: Int, onCount: (Int) -> Unit,
    onTick: (Int, Boolean) -> Unit, onRole: (Int) -> Unit, scroll: ScrollState = rememberScrollState(), onPreview: () -> Unit,
) = Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
    val t = MaterialTheme.pokiType
    TopCountRow(count, onCount)
    Spacer(Modifier.height(4.dp))
    roles.toSortedMap().forEach { (i, choice) ->
        val auto = autos[i] ?: return@forEach
        val species = battleSpecies(data, slots[i]) ?: return@forEach
        val name = displayName(species)
        val on = i !in off
        val member: @Composable (Modifier) -> Unit = { m ->
            Row(
                m.heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox) { onTick(i, it) }.semantics { contentDescription = "Optimize $name" },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelCheckbox(on, null)
                SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = slots[i].shiny, contentDescription = null)
                Text(breakAfterHyphen(name), Modifier.weight(1f).realName(name), style = t.label)
            }
        }
        val role: @Composable (Modifier) -> Unit = { m ->
            val words = roleWords(choice, auto)
            PixelButton(
                words, { onRole(i) }, m, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                maxLines = 2, enabled = on, opensList = true, tight = true,
                // A reason of the button's own would make it as wide as the row.
                spokenText = "${possessive(name)} role: $words. ${if (on) "Change" else "Tick $name first"}",
            )
        }
        // The role stands under the name where both would not fit on a line.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (isLargeText() || maxWidth < 280.dp) Column { member(Modifier.fillMaxWidth()); role(Modifier.fillMaxWidth().padding(start = 32.dp, bottom = 8.dp)) }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { member(Modifier.weight(1f)); role(Modifier.width(124.dp)) }
        }
    }
    Spacer(Modifier.height(8.dp))
    EngineApply(onPreview, label = OPTIMIZE_PREVIEW, blocked = "Tick a Pokémon first".takeIf { roles.keys.all { it in off } })
    Text("Nothing changes until you apply.", Modifier.padding(top = 8.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A member's role (B4a): Auto with what it would choose, the five roles, and whether its moves stay. A tap on a role picks it. */
@Composable
internal fun ColumnScope.OptimizeRoleBody(auto: AutoRole, choice: RoleChoice, onChoice: (RoleChoice) -> Unit, keepMoves: Boolean, onKeepMoves: (Boolean) -> Unit) =
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        Column(Modifier.selectableGroup()) {
            RoleChoice.entries.forEachIndexed { i, r ->
                RoleRow(r.label, auto.role.label.takeIf { r == RoleChoice.AUTO }, r == choice) { onChoice(r) }
                val next = RoleChoice.entries.getOrNull(i + 1)
                if (next != null && r != choice && next != choice) PixelDivider()
            }
        }
        PixelDivider()
        FilterSwitchRow(KEEP_MOVES, keepMoves, onKeepMoves)
    }

/** One role in 48dp; the chosen one is ink with a check. */
@Composable
private fun RoleRow(label: String, caption: String?, chosen: Boolean, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    val t = MaterialTheme.pokiType
    // The ink reaches 8dp over the words' own edge, so the words stay in line.
    PixelSurface(
        Modifier.layout { m, k ->
            val over = 8.dp.roundToPx()
            val p = m.measure(k.copy(minWidth = k.maxWidth + 2 * over, maxWidth = k.maxWidth + 2 * over))
            layout(k.maxWidth, p.height) { p.place(-over, 0) }
        }.semantics { selected = chosen },
        shape = PixelShapes.c4, color = if (chosen) pick.fill else Color.Transparent, contentColor = if (chosen) pick.content else LocalContentColor.current,
        border = if (chosen) pick.fill else Color.Transparent, onClick = onClick, role = Role.RadioButton,
    ) {
        if (chosen) SelectedNotch(pick.notch)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp, end = if (chosen) 12.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = t.cardTitle)
            if (caption != null) Text(caption, style = t.caption, color = if (chosen) pick.content else MaterialTheme.colorScheme.onSurfaceVariant)
            if (chosen) PixelGlyph(Glyphs.check, tint = pick.content)
        }
    }
}

/** The members not ticked at the start: those whose picked role lowers the team score. None when only one changes: it has no box, and the headline states the drop. */
internal fun optimizeUnticked(p: TeamOptimize): Set<Int> = if (p.members.count { it.changed } < 2) emptySet() else p.members.filter { m -> m.changed && m.teamScore?.let { (was, now) -> now < was - 1e-6 } == true }.mapTo(HashSet()) { it.slot }

/** What is ticked in a preview, which side its tables show and the team score of exactly the ticked changes. */
private class OptimizeChoice(val off: Set<Int>, val onToggle: (Int, Boolean) -> Unit, val view: Int, val onView: (Int) -> Unit, val chosen: Set<Int>, val scores: Pair<Double, Double>?, val blocked: String?)

@Composable
private fun rememberOptimizeChoice(preview: TeamOptimize, data: GameData, scoreOf: ((List<TeamSlot>) -> Double)?): OptimizeChoice {
    var off by rememberSaveable { mutableStateOf(optimizeUnticked(preview).toList()) }
    var view by rememberSaveable { mutableIntStateOf(0) }
    val chosen = remember(preview, off) { preview.members.filter { it.changed && it.slot !in off }.mapTo(HashSet()) { it.slot } }
    val clash = remember(preview, chosen) { improveClash(data, preview.team(chosen), preview.original) }
    // Off the main thread: a full score plays the team's leads against every top team.
    val scores by produceState<Pair<Double, Double>?>(null, preview, chosen, scoreOf) {
        value = scoreOf?.let { f -> withContext(Dispatchers.Default) { (value?.first ?: f(preview.original)) to f(preview.team(chosen)) } }
    }
    return OptimizeChoice(off.toSet(), { slot, on -> off = if (on) off - slot else off + slot }, view, { view = it }, chosen, scores, clash ?: FIT_NONE_CHOSEN.takeIf { chosen.isEmpty() })
}

private val OPTIMIZE_HELP = HelpTopic(
    OPTIMIZE_TEAM,
    listOf(
        "Every change below fits the Pokémon's role against the top foes. Nothing changes until you tap Apply.",
        "The team score counts exactly what is ticked.",
        "Beats counts the foes its best attack knocks out in one or two hits. Survives counts the foes that can't knock it out in one hit.",
        "Tap a Pokémon to see why its role was chosen and everything it gains and gives up.",
        "Undo takes the changes back.",
    ),
)

/** The preview of Optimize vs meta for the team (B5), a page in the team page's place. [onApply] gets the ticked slots. */
@Composable
internal fun OptimizePage(preview: TeamOptimize, data: GameData, scoreOf: ((List<TeamSlot>) -> Double)?, onApply: (Set<Int>) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val choice = rememberOptimizeChoice(preview, data, scoreOf)
    Column(Modifier.fillMaxSize()) {
        PixelTopAppBar(OPTIMIZE_TEAM, navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) }, help = OPTIMIZE_HELP)
        OptimizePreviewList(
            preview, data, choice.off, choice.onToggle, choice.view, choice.onView, Modifier.weight(1f).fillMaxWidth(), choice.scores,
            PaddingValues(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = Spacing.lg),
        )
        BottomActionBar { EngineApply({ onApply(choice.chosen) }, Modifier.weight(1f), blocked = choice.blocked) }
    }
}

/** The same preview for one Pokémon, over its slot editor. */
@Composable
internal fun OptimizePreviewSheet(
    preview: TeamOptimize, data: GameData, onApply: (Set<Int>) -> Unit, onCancel: () -> Unit,
    /** The team score for a team (the brain's TeamScorer); null hides the headline. */
    scoreOf: ((List<TeamSlot>) -> Double)? = null,
) {
    val choice = rememberOptimizeChoice(preview, data, scoreOf)
    PixelBottomSheet(onCancel, title = OPTIMIZE_TEAM, titleAction = { HelpButton(OPTIMIZE_HELP, boxed = false) }) {
        OptimizePreviewList(preview, data, choice.off, choice.onToggle, choice.view, choice.onView, Modifier.weight(1f, fill = false).fillMaxWidth(), choice.scores, PaddingValues(horizontal = screenPadding()))
        Column(Modifier.fillMaxWidth().padding(horizontal = screenPadding()).padding(top = 12.dp, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            EngineApply({ onApply(choice.chosen) }, blocked = choice.blocked)
        }
    }
}

/**
 * The preview's list: the team score before and after what is ticked, Beats or Survives, then per Pokémon that changes its role, each
 * change, its count before and after, one cost, and the table of the top foes behind "Its attacks". The first table starts open.
 * [off]: unticked slots; [view] 0 Beats, 1 Survives.
 */
@Composable
internal fun OptimizePreviewList(
    preview: TeamOptimize, data: GameData, off: Set<Int>, onToggle: (Int, Boolean) -> Unit, view: Int, onView: (Int) -> Unit, modifier: Modifier = Modifier,
    scores: Pair<Double, Double>? = null, room: PaddingValues = PaddingValues(0.dp), tableRows: Int = Int.MAX_VALUE,
) {
    val changing = remember(preview) { preview.members.filter { it.changed } }
    var tables by rememberSaveable { mutableStateOf(listOfNotNull(changing.firstOrNull()?.slot)) }
    var details by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(modifier, contentPadding = room) {
        item(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (scores != null) ScoreHeadline(scores.first, scores.second, gain = true) else Spacer(Modifier.height(32.dp))
                SegmentedControl(OPTIMIZE_VIEWS, view, onView, Modifier.fillMaxWidth(), allowStack = false)
            }
        }
        changing.forEach { m ->
            val open = m.slot in tables
            item(key = "member${m.slot}") {
                MemberPlan(m, data, preview, m.slot !in off, changing.size > 1, { onToggle(m.slot, it) }, view, m.slot in details, { details = if (m.slot in details) details - m.slot else details + m.slot })
                EngineLinkRow("${if (view == 0) "Its" else "Their"} attacks (${m.after.rows.size})", null, { tables = if (open) tables - m.slot else tables + m.slot }, open = open)
            }
            if (open) itemsIndexed(m.after.rows.take(tableRows), key = { n, _ -> "foe${m.slot}:$n" }) { _, r -> FoeTableRow(data, r, view == 1) }
            item(key = "end${m.slot}") { if (open) Spacer(Modifier.height(8.dp)); PixelDivider() }
        }
        val still = preview.original.indices.filter { i -> preview.original[i].speciesId != null && changing.none { it.slot == i } }.map { memberName(data, preview.original[it]) }
        item(key = "unchanged") {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                noChangeLine(still)?.let { Text(it, style = MaterialTheme.pokiType.caption, color = soft) }
                preview.members.filter { !it.changed && it.scoreNote != null }.forEach { Text("${it.name}: ${it.scoreNote}", style = MaterialTheme.pokiType.caption, color = soft) }
            }
        }
    }
}

/** One Pokémon's plan without its table; a tap on its name opens why ([details]) and everything it gives up. */
@Composable
private fun MemberPlan(
    m: MemberOptimize, data: GameData, preview: TeamOptimize, checked: Boolean, pickable: Boolean, onToggle: (Boolean) -> Unit, view: Int, details: Boolean, onDetails: () -> Unit,
) = Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (pickable) Box(Modifier.width(34.dp)) { EngineCheckbox(checked, onToggle, "Apply ${possessive(m.name)} changes") }
        Row(
            Modifier.weight(1f).semantics { stateDescription = if (details) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (details) "Hide why" else "Show why", onClick = onDetails).heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val slot = preview.original[m.slot]
            battleSpecies(data, slot)?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, shiny = slot.shiny, contentDescription = null) }
            Column(Modifier.weight(1f)) {
                Text(m.name, style = t.cardTitle)
                Text(if (m.autoWhy == null) m.role.label else "Auto: ${m.role.label}", style = t.caption, color = soft)
            }
        }
    }
    if (details) m.autoWhy?.let { Text("Auto chose ${m.role.label}: $it", Modifier.padding(bottom = 4.dp), style = t.caption, color = soft) }
    val fields = m.changes.toMap()
    listOf("Item" to "Item", "Nature" to "Nature", "Stat Points" to "SP").forEach { (key, label) -> fields[key]?.let { FieldRow(label, it.first, it.second) } }
    m.after.moveChanges.forEach { c ->
        val place = preview.original[m.slot].moves.indexOfFirst { id -> id != null && data.movesById[id]?.name == c.from }
        FieldRow(if (place >= 0) "Move ${place + 1}" else "Move", c.from.orEmpty(), c.to ?: "None")
        if (details) MarkedLine(c.reason, StatusTone.GOOD)
    }
    ArrowLine(countWords(m, view, preview.top), modifier = Modifier.heightIn(min = 24.dp).padding(top = 2.dp), style = t.label.copy(fontFeatureSettings = "tnum"))
    val costs = optimizeCosts(m)
    if (details) {
        ArrowLine(countWords(m, 1 - view, preview.top), style = t.body)
        (if (m.role == SpreadRole.SUPPORT) supportLine(m, preview.top) else metaSecondLine(m.after))?.let { Text(it, style = t.body) }
        costs.forEach { MarkedLine(it, StatusTone.BAD) }
        m.notes.forEach { Text(it, style = t.caption, color = soft) }
    } else when {
        costs.isNotEmpty() -> MarkedLine(costs.first(), StatusTone.BAD)
        view == 0 && m.after.notOhkod > m.before.notOhkod -> MarkedLine("Not OHKO'd by ${m.before.notOhkod} → ${m.after.notOhkod}", StatusTone.GOOD)
        view == 1 && m.after.beaten > m.before.beaten -> MarkedLine("Beats ${m.before.beaten} → ${m.after.beaten}", StatusTone.GOOD)
    }
}

/** "Beats 17 → 19 of the top 20", or for Survives "Not OHKO'd by 13 → 15 of the top 20". */
internal fun countWords(m: MemberOptimize, view: Int, top: Int): String =
    if (view == 0) "Beats ${m.before.beaten} → ${m.after.beaten} of the top $top" else "Not OHKO'd by ${m.before.notOhkod} → ${m.after.notOhkod} of the top $top"

/** What a plan costs, one line each, most important first: the team score it lowers, then the foes it answers less well, then what the new moves give up. */
internal fun optimizeCosts(m: MemberOptimize): List<String> {
    if (!m.changed) return emptyList()
    var from = ""
    val lost = m.loses.orEmpty().split(" · ").filter { it.isNotBlank() }.map { part ->
        val words = when {
            part.startsWith(LOSES) -> part.removePrefix(LOSES).also { from = "Loses " }
            part.startsWith(GIVES_UP) -> part.removePrefix(GIVES_UP).also { from = "Gives up " }
            else -> part
        }
        when {
            words.startsWith("now ") -> words.replaceFirstChar(Char::uppercase)
            words.endsWith(" more") && words.first().isDigit() -> "And $words"
            else -> from + words
        }
    }
    return listOfNotNull(m.scoreNote) + lost
}

private const val LOSES = "Loses: "
private const val GIVES_UP = "Gives up: "

/** The role pop-up's switch. */
internal const val KEEP_MOVES = "Keep my moves"

/** A support's line: "Moves before 19 of 20 · Survives 2 hits from 9". */
internal fun supportLine(m: MemberOptimize, top: Int): String = "Moves before ${m.after.firsts} of $top · Survives 2 hits from ${m.after.notTwoHkod}"

/** How many hits a range takes: "OHKO", "2HKO", "1–2 hits", "3 hits"; from five on "5+ hits". [atLeast]: the fewest, when more than damage counts (healing). */
internal fun hitsWord(min: Double, max: Double, atLeast: Int = 1): Pair<String, KoBand> {
    if (max <= 0.0) return "No effect" to KoBand.SURVIVES
    fun hits(percent: Double) = if (percent <= 0.0) FAR else ceil(100 / percent - 1e-9).toInt().coerceIn(1, FAR)
    val few = maxOf(hits(max), atLeast)
    val many = maxOf(hits(min), few)
    val word = when {
        few >= FAR -> "$FAR+ hits"
        many >= FAR -> "$few–$FAR+ hits"
        few < many -> "$few–$many hits"
        few == 1 -> "OHKO"
        few == 2 -> "2HKO"
        else -> "$few hits"
    }
    return word to when (few) { 1 -> KoBand.OHKO; 2 -> KoBand.TWO_HKO; else -> KoBand.THREE_PLUS }
}

private const val FAR = 5

/** One line of the table: the attack, its range ("" without one) and how many hits it takes. */
internal class FoeLine(val attack: String, val range: String, val word: String, val band: KoBand, val spoken: String)

internal fun foeLine(r: FoeRow, survives: Boolean): FoeLine {
    val move = if (survives) r.theirMove else r.myMove
    val min = if (survives) r.theirMin else r.myMin
    val max = if (survives) r.theirMax else r.myMax
    if (move == null) return FoeLine("No attack", "", "—", KoBand.SURVIVES, "${r.name}: no attack")
    // The tier knows of healing between hits, which the bare range does not.
    val fewest = when { survives -> r.theirTier; r.myTier == 0 && r.myAccuracy >= 1.0 && min >= 50.0 -> 3; else -> 1 }
    val (word, band) = hitsWord(min, max, fewest)
    val range = if (max <= 0.0) "" else "${min.roundToInt()}–${max.roundToInt()}%"
    val sure = if (survives || r.myAccuracy >= 1.0) "" else ", hits ${(r.myAccuracy * 100).roundToInt()}% of the time"
    return FoeLine(move, range, word, band, "${r.name}: $move${if (range.isEmpty()) "" else ", ${range.replace("–", " to ")}"}, $word$sure")
}

/** One foe: its picture and name, then my best hit (Beats) or its best hit into me (Survives). With large text the attack takes a line of its own. */
@Composable
private fun FoeTableRow(data: GameData, r: FoeRow, survives: Boolean) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val line = remember(r, survives) { foeLine(r, survives) }
    val large = isLargeText()
    val name: @Composable (Modifier) -> Unit = { m -> Text(r.name, m, style = t.caption, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val attack: @Composable (Modifier) -> Unit = { m -> Text(line.attack, m, style = t.caption, color = soft, letterSpacing = (-0.35).sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val range: @Composable () -> Unit = { Text(line.range, style = t.caption, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
    val word: @Composable (Modifier) -> Unit = { m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(MaterialTheme.scales.ko.getValue(line.band).band))
            Text(line.word, style = t.caption, maxLines = 1, softWrap = false)
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 26.dp).clearAndSetSemantics { contentDescription = line.spoken },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        data.speciesById[r.speciesId]?.let { SpriteSlot(it.spriteId, it.types.first(), 20.dp, contentDescription = null) }
        if (large) Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { name(Modifier.weight(1f)); word(Modifier) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { attack(Modifier.weight(1f)); range() }
        } else { name(Modifier.width(92.dp)); attack(Modifier.weight(1f)); range(); word(Modifier.widthIn(min = 52.dp)) }
    }
}
