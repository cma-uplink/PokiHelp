package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.ItemArt
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.Bans
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.fitLine
import app.pokihelp.core.domain.brain.fitTeam
import app.pokihelp.core.domain.brain.roleOf
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.collection.USE_MY_BUILD
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.blockTargets
import app.pokihelp.feature.teams.ITEM_FIELD_ART
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.SetMoveLockHeads
import app.pokihelp.feature.teams.SetMoveRows
import app.pokihelp.feature.teams.SetSection
import app.pokihelp.feature.teams.StatPointsGrid
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.NO_USAGE_TEXT
import app.pokihelp.feature.teams.brainui.SlotTipsBody
import app.pokihelp.feature.teams.brainui.SuggestedItems
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.tracker.MORE
import app.pokihelp.ui.TakeWholeWindow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A part of a Pokémon the editor can open at: its picker shows at once, or it comes into view. */
enum class SheetField(val label: String) { ABILITY("Ability"), ITEM("Item"), NATURE("Nature"), MOVES("Moves"), STAT_POINTS("Stat Points") }
private enum class Picker { ITEM, NATURE, MOVE, MORE, MEGA }

/**
 * The slot editor (T10), a page of its own over the team page: the whole set of one filled slot, with no bottom bar and no rail. Every edit
 * goes to [actions] at once. [used]: what players run on it and where that comes from, or null when there are no numbers. [field] opens that
 * part's picker straight away, or scrolls to it when it has none; [onChange] asks the page for the Pokémon picker. System Back and the arrow
 * both call [onDismiss]. [sources]: what the app's engines and stores add ([AppSlotSources]).
 */
@Composable
internal fun SlotEditorPage(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField? = null, canUndo: Boolean = false,
    doubles: Boolean = true, brain: TeamBrain? = null, mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>? = { null },
    incoming: String? = null, // a move to put in: the page opens on the choice of its place
    sources: SlotSources = AppSlotSources, start: SlotStart = SlotStart(),
) {
    TakeWholeWindow()
    BackHandler(onBack = onDismiss)
    val messages = remember { SnackbarHostState() }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
    ) {
        SlotEditorContent(state, index, actions, data, used, nav, onChange, onRemove, onDismiss, field, canUndo, doubles, brain, mostUsedOf, sources, if (incoming != null) start.copy(replace = incoming) else start, messages, incoming)
        PixelSnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
    }
}

/** What stands open when the editor opens, for the boards: a stat's slider, or a foldable part. */
internal data class SlotStart(val stat: Stat? = null, val spread: Boolean = false, val tips: Boolean = false, val check: Boolean = false, val menu: Boolean = false, val make: SpreadStart = SpreadStart(), val replace: String? = null)

internal const val FIT_TEAM = "Fit team"
/** How long the sheet waits before warming Optimize vs meta's sets for Fit team (edits in between restart the wait). */
internal const val FIT_WARM_DELAY_MS = 1500L
internal const val FIT_WORKING = "Fitting…"
internal const val FIT_SPOKEN = "Fill this Pokémon for your team"
internal const val FIT_FAILED = "Fit team can't run right now. Your Pokémon is not changed."
internal const val FIT_MOVED = "Your team changed meanwhile, so nothing was applied."
internal const val FIT_ALREADY = "Fit team: this set already fits your team"

internal const val AUTOFILL = "Autofill"
internal const val AUTOFILL_SPOKEN = "Fill the empty parts from most used"
internal const val RESET_MOST_USED = "Reset to most used"
internal const val RESET_SPOKEN = "Reset moves, item, ability and nature to the most used set"

/** Fit team shows once slot [index] has at least one teammate: with none there is no team to fit, and Autofill stays the gold action. */
internal fun fitTeamShown(slots: List<TeamSlot>, index: Int): Boolean =
    slots.getOrNull(index)?.speciesId != null && slots.withIndex().any { it.index != index && it.value.speciesId != null }
internal const val MAKE_SPREAD = "Make spread"
internal const val SLOT_TIPS = "Tips for this slot"

/** A set nobody has started: no item and no move, so Autofill comes before Fit team. */
internal fun untouched(slot: TeamSlot): Boolean = slot.item == null && slot.moves.all { it == null }
/** A nature nobody has chosen: a neutral one while no Stat Points are spent (what [filledFromMostUsed] fills too). */
internal fun natureOpen(slot: TeamSlot): Boolean = slot.nature.plus == null && slot.sp.total == 0
/** What a tap on a locked move says: it must be unlocked before another takes its place. */
internal fun lockedLine(moveName: String): String = "$moveName is locked. Unlock it to change it."

@Composable
private fun SlotEditorContent(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField?, canUndo: Boolean,
    doubles: Boolean, brain: TeamBrain?, mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>?, sources: SlotSources, start: SlotStart, messages: SnackbarHostState, incoming: String?,
) {
    val view = state.slots[index]
    val species = view.species ?: return
    val look = slotLook(view) ?: return
    val slot = view.slot
    val slots = state.team.slots
    sources.LoadSets(slot, data) // the one fetch on the Team page: this species' live sets, while the editor is open
    val usage = remember(used) { pickerUsage(used) } // a picker never shows another source's numbers
    val form = view.form ?: species
    val battleMoves = view.moves.filterNotNull()
    val scope = rememberCoroutineScope()
    val fire = rememberFeedback()
    val say: (String, String?, () -> Unit) -> Unit = { text, action, onAction ->
        scope.launch {
            messages.currentSnackbarData?.dismiss()
            if (messages.showSnackbar(text, action, duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onAction()
        }
    }
    val tell: (String) -> Unit = { say(it, null) {} }
    val teamNow by rememberUpdatedState(state.team)
    // Says what [change] did to this Pokémon. Its Undo puts back this Pokémon alone, and only while nobody changed it again.
    val saying: (String, () -> Unit) -> Unit = { text, change ->
        val was = teamNow.slots[index]
        change()
        scope.launch {
            val made = withTimeoutOrNull(CHANGE_SHOWS_MS) { snapshotFlow { teamNow.slots.getOrNull(index) }.first { it != was } }
            if (made == null) tell(text)
            else say(text, "Undo") {
                teamNow.slots.getOrNull(index)?.let { now ->
                    undoSlot(now, was, made) { back -> actions.onReplaceTeam(teamNow.copy(slots = teamNow.slots.mapIndexed { i, s -> if (i == index) back else s })) }?.let(tell)
                }
            }
        }
    }

    var moveIndex by rememberSaveable { mutableIntStateOf(moveToFix(slot, species)) }
    var picker by rememberSaveable {
        mutableStateOf(when (field) {
            SheetField.ITEM -> Picker.ITEM
            SheetField.NATURE -> Picker.NATURE
            SheetField.MOVES -> if (moveIndex in slot.keep) null else Picker.MOVE // a locked move says so instead (below)
            else -> if (start.menu) Picker.MORE else null
        })
    }
    var arrived by rememberSaveable { mutableStateOf(false) } // what the page opened for is done once, not again after a rotation
    var replacement by rememberSaveable { mutableStateOf(start.replace) } // a tip's move waiting for a place
    // Item Clause by hand: an item another member holds moves here after a confirm, never a second copy (owner, 2026-12-26).
    var moving by rememberSaveable(stateSaver = itemMoveSaver) { mutableStateOf<ItemMove?>(null) }
    val pickItem: (String?) -> Unit = { id ->
        val move = itemMoveFor(id, slots, index)
        // Two Megas are allowed on a team, but only one can Mega Evolve in a battle: say so, with the way back.
        val mate = if (id != null && id in state.megaTypes) megaTeammate(data, slots, index) else null
        when {
            move != null -> moving = move
            mate != null -> saying(megaTakenLine(mate)) { actions.onItem(index, id) }
            else -> actions.onItem(index, id)
        }
        picker = null
    }
    val openMove: (Int) -> Unit = { i ->
        val name = view.moves.getOrNull(i)?.name
        if (i in slot.keep && name != null) say(lockedLine(name), "Unlock") { actions.onKeep(index, i, false) } else { moveIndex = i; picker = Picker.MOVE }
    }
    val abilityPart = remember { BringIntoViewRequester() }
    val pointsPart = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        if (arrived) return@LaunchedEffect
        withFrameNanos {} // the parts need a place first
        arrived = true
        when (field) {
            SheetField.ABILITY -> abilityPart.bringIntoView()
            SheetField.STAT_POINTS -> pointsPart.bringIntoView()
            SheetField.MOVES -> if (moveIndex in slot.keep) openMove(moveIndex)
            else -> {}
        }
    }
    val dont = LocalDontSuggest.current
    val stoneName = { id: String -> data.itemsById[id]?.name ?: id }

    val others = slots.filterIndexed { i, _ -> i != index }.mapNotNullTo(HashSet()) { it.item }
    val bans = (brain as? DefaultTeamBrain)?.bans ?: Bans.NONE
    val filled = used?.let { u -> remember(slot, u, others, bans) {
        val open = u.first.without(bans)
        soundMostUsed(data, slot, autofillFor(slot, open, others), open, others, all = false)
    } }
    // A full set gets "Reset to most used"; it does not show once the set is the most used one.
    val reset = if (filled != null) null else used?.let { u -> remember(slot, u, others) { soundMostUsed(data, slot, resetToMostUsed(slot, u.first, others), u.first, others, all = true) } }
    // Its builds in My Pokémon. A saved build whose item a teammate holds goes through the same Item Clause move (one change with the build).
    val builds = sources.builds(slot, data, { b ->
        val move = itemMoveFor(b.item, slots, index, b)
        if (move == null) actions.onApplySlot(index, b) else moving = move
    }, tell)
    val fit = rememberFitTeam(brain, state, index, tell)
    val hints = sources.hints(data, slots, index, doubles)
    val check = if (untouched(slot)) SlotCheck.NONE else sources.check(brain, slots, index)
    var spreadOpen by rememberSaveable(index) { mutableStateOf(start.spread) }
    var checkOpen by rememberSaveable(index) { mutableStateOf(start.check) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val leftPane = minOf(LEFT_PANE, maxWidth / 2)
        val wide = LocalWidthClass.current == WidthClass.Expanded && maxWidth >= TWO_PANES_FROM
        var tipsOpen by rememberSaveable(index) { mutableStateOf(start.tips || wide) } // open by itself where there is room (T10 tablet)
        val tips = sources.tips(data, state, index, tipsOpen)

        val abilitySection: @Composable () -> Unit = {
            SetSection("Ability", Modifier.bringIntoViewRequester(abilityPart), tight = true) {
                AbilityPart(view, form, usage, battleMoves, data) { actions.onAbility(index, it) }
                // The Mega's ability is fixed while the stone is held; the choice above is kept for when it goes.
                view.megaAbility?.let { Text(megaAbilityLabel(it), Modifier.padding(top = 2.dp), style = MaterialTheme.pokiType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        val itemSection: @Composable (Boolean) -> Unit = { divider ->
            SetSection("Item", tight = true, divider = divider) {
                SelectRow(
                    "Item", view.itemName ?: "Choose an item", { picker = Picker.ITEM }, labelShown = false, empty = slot.item == null,
                    leading = slot.item?.let { id -> { ItemArt(id, state.megaTypes[id], ITEM_FIELD_ART) } },
                )
                val holder = itemMoveFor(slot.item, slots, index, slot)?.copy(set = null) // an older team or a pasted one: two hold it
                if (holder != null) FieldNote("Held by ${heldBy(slot.item!!, slots, index, data)}") { moving = holder }
                view.stoneNote?.let { FieldNote(it, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
        val natureSection: @Composable (Boolean) -> Unit = { divider ->
            SetSection("Nature", tight = true, divider = divider) {
                if (natureOpen(slot)) SelectRow("Nature", "Choose a nature", { picker = Picker.NATURE }, labelShown = false, empty = true)
                else NatureField(slot.nature, { picker = Picker.NATURE }, bare = true)
            }
        }
        val movesSection: @Composable () -> Unit = {
            SetSection("Moves", tight = true, trailing = if (battleMoves.isEmpty()) null else ({ SetMoveLockHeads() })) {
                // The Summary's own check, so a move it can't learn is flagged here too, under the move that is wrong.
                val rosterIds = remember(state.roster) { state.roster.mapTo(HashSet()) { it.id } }
                val breaks = remember(data, rosterIds, slots, index) { placeMoveBreaks(data, slot, breaksIn(data, rosterIds, slots, index, SheetField.MOVES)) }
                SetMoveRows(
                    data, slot.moves, openMove, { from, to -> actions.onMoveOrder(index, from, to) },
                    locked = slot.keep, onLock = { i, lock -> actions.onKeep(index, i, lock) },
                ) { i -> breaks.byMove[i]?.forEach { FieldNote(it, StatusTone.BAD, Modifier.padding(start = 40.dp, bottom = 4.dp)) } }
                breaks.rest.forEach { FieldNote(it, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
        val pointsSection: @Composable (Boolean) -> Unit = { divider ->
            SetSection(
                "Stat points", Modifier.bringIntoViewRequester(pointsPart), tight = true, divider = divider,
                trailing = { PointsSpent(slot.sp, state.rules.maxSpTotal, state.rules.maxSpPerStat, hints.source) },
            ) {
                StatPointsGrid(form, slot.sp, slot.nature, state.rules.maxSpPerStat, { s, n -> actions.onSp(index, s, n) }, canRaise = slot.sp.total < state.rules.maxSpTotal, startOpen = start.stat)
                // Where this Speed sits in the meta, and the SP to survive the most used threat that KOs it now ("Apply" is one undo step).
                if (!untouched(slot) || slot.sp.total > 0) SlotHintRows(hints) { sp -> actions.onApplySlot(index, slot.copy(sp = sp)) }
            }
        }
        // One gold action: Fit team, or Autofill while the set is untouched or there is no team to fit. Beside it Autofill for what is
        // empty, then the way back to the most used set; an untouched set offers a saved build instead.
        val buttons: @Composable () -> Unit = {
            val fill = filled?.let { f -> SlotButton(AUTOFILL, AUTOFILL_SPOKEN) { actions.onApplySlot(index, f) } }
            val back = reset?.let { r -> SlotButton(RESET_MOST_USED, RESET_SPOKEN) { saying("$RESET_MOST_USED: done") { actions.onApplySlot(index, r) } } }
            val build = builds.firstOrNull { it.label == USE_MY_BUILD }?.let { b -> SlotButton(b.label, b.label, b.onClick) }
            val fitting = fit?.let { f -> SlotButton(if (f.working) FIT_WORKING else FIT_TEAM, FIT_SPOKEN, enabled = !f.working, onClick = f.start) }
            val gold = if (fill != null && (untouched(slot) || fitting == null)) fill else fitting
            val plain = when { gold == fill -> build ?: fitting.takeIf { untouched(slot) }; else -> fill ?: back }
            if (gold != null || plain != null || back != null) SlotButtons(gold, plain ?: back.takeIf { gold == null })
        }
        val spreadPart: @Composable () -> Unit = {
            LeadRow(MAKE_SPREAD, { spreadOpen = !spreadOpen }, open = spreadOpen)
            if (spreadOpen) MakeSpreadPart(
                brain, data, slots, index,
                onRole = { next -> actions.onApplySlot(index, next); fire(Feedback.Success) },
                onApply = { sp -> saying("Spread applied") { actions.onApplySlot(index, slot.copy(sp = sp)) } }, start = start.make,
            )
        }
        val checkPart: @Composable () -> Unit = {
            if (check.flags.isNotEmpty()) {
                LeadRow(SET_CHECK, { checkOpen = !checkOpen }, open = checkOpen, value = if (checkOpen) null else toCheck(check.flags.size), mark = StatusTone.WARN)
                if (checkOpen) SetCheckBody(check) { fixed -> saying("Fix applied") { actions.onApplySlot(index, fixed) } }
            }
        }
        val tipsPart: @Composable () -> Unit = {
            LeadRow(SLOT_TIPS, { tipsOpen = !tipsOpen }, open = tipsOpen)
            if (tipsOpen && tips != null) SlotTipsBody(
                tips, data, state, index, actions, onReplace = { replacement = it }, onMessage = tell,
                onWhyNot = { why -> why.slots?.let { next -> actions.onReplaceTeam(state.team.copy(slots = next)); onDismiss() } },
                mostUsed = used?.let { u -> {
                    MostUsedPart(u.first, u.second, slot, pickItem, { actions.onNature(index, it) }) { id ->
                        val at = slot.moves.indexOf(id)
                        val free = slot.moves.indexOf(null)
                        when {
                            at >= 0 && at in slot.keep -> openMove(at) // says that it is locked
                            at >= 0 -> actions.onMove(index, at, null)
                            free >= 0 -> actions.onMove(index, free, id)
                            else -> replacement = id
                        }
                    }
                } },
            )
        }
        val noUsage: @Composable () -> Unit = {
            if (used == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(NO_USAGE_TEXT, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HelpButton(HelpTopic("No usage data", listOf(noUsageWhy(LocalFormatName.current ?: "Doubles"))), boxed = false)
            }
        }
        val header: @Composable (Boolean, Dp, Dp) -> Unit = { compact, side, pad ->
            SheetHeader(
                view, look, compact, canUndo, actions::onUndo, pickItem, { picker = Picker.MEGA }, { actions.onShiny(index, it) }, { picker = Picker.MORE },
                onBack = onDismiss, onChange = onChange, onCalc = { onDismiss(); nav.onOpenInCalc(slot) },
                onOpenPage = { onDismiss(); nav.onOpenPokemon(form.id) }, // the form shown: Mega Meganium opens Mega Meganium
                stoneName = stoneName, baseName = displayName(species), side = side, pad = pad,
            )
        }

        var compact by remember { mutableStateOf(false) }
        if (wide) Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(leftPane).fillMaxHeight()) { // bounded: the page fills the window
                header(false, 12.dp, 24.dp)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp)) {
                    abilitySection()
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Box(Modifier.weight(1f)) { itemSection(false) }
                        Box(Modifier.weight(1f)) { natureSection(false) }
                    }
                    PixelDivider()
                    movesSection()
                    buttons()
                }
            }
            PixelVerticalDivider()
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) { // bounded: as above
                pointsSection(true)
                spreadPart()
                PixelDivider()
                checkPart()
                if (check.flags.isNotEmpty()) PixelDivider()
                tipsPart()
                noUsage()
            }
        } else Column(Modifier.fillMaxSize()) {
            // The header shrinks once the body has scrolled, and grows back at the top; both heights are measured as shown.
            val scroll = rememberScrollState()
            val density = LocalDensity.current
            var fullHeight by remember { mutableIntStateOf(0) }
            var compactHeight by remember { mutableIntStateOf(0) }
            val startPx = with(density) { 24.dp.roundToPx() }
            val estimatePx = with(density) { COMPACT_SHEET_HEADER_ESTIMATE.roundToPx() }
            LaunchedEffect(scroll, startPx, estimatePx) {
                snapshotFlow { compactHeader(scroll.value, scroll.maxValue, compact, startPx, savedHeight(fullHeight, compactHeight, estimatePx)) }.collect { compact = it }
            }
            Box(Modifier.onSizeChanged { if (compact) compactHeight = it.height else fullHeight = it.height }) { header(compact, 4.dp, screenPadding()) }
            Column(Modifier.weight(1f).verticalScroll(scroll).navigationBarsPadding().padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg)) {
                abilitySection()
                itemSection(true)
                natureSection(true)
                movesSection()
                pointsSection(true)
                buttons()
                PixelDivider()
                spreadPart()
                PixelDivider()
                tipsPart()
                if (check.flags.isNotEmpty()) PixelDivider()
                checkPart()
                noUsage()
            }
        }

        val close = { picker = null }
        when (picker) {
            Picker.ITEM -> SetItemSheet(
                itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, usage, { heldBy(it, slots, index, data) },
                state.notInChampionsItems, state.megaTypes.keys, pickItem, close,
                suggested = sources.items(data, state, index)?.let { picks ->
                    { SuggestedItems(picks, data, state, index, skip = usage?.items.orEmpty().mapTo(HashSet()) { it.first.id }, showSource = usage?.items.isNullOrEmpty()) { pickItem(it) } }
                } ?: {},
                megaMate = megaTeammate(data, slots, index),
            )
            Picker.NATURE -> SetNatureSheet(
                slot.nature, natureOrder(usage, roleOf(battleMoves, form, usage, doubles), trickRoomMember(slots, form, data)), usage,
                // What each nature does to this Pokémon with its Stat Points (wave 4: the real numbers, never one line for all).
                { natureEffect(form.baseStats, legalSp(data, slot.sp), it, state.rules.maxSpPerStat) }, { actions.onNature(index, it); close() }, close, onClear = { actions.onNature(index, Nature.SERIOUS); close() },
            )
            Picker.MOVE -> {
                val teammates = state.slots.filterIndexed { i, v -> i != index && v.species != null }.map { v -> displayName(v.species!!) to v.slot.moves }
                SetMoveSheet(
                    view.learnable, MovePickContext(form, battleAbility(slot, form), view.stats?.atk ?: form.baseStats.atk, view.stats?.spa ?: form.baseStats.spa, view.moves, moveIndex, teammates, usage, data.typeChart, slot.keep),
                    { actions.onMove(index, moveIndex, it); close() }, close, doubles, data, onSwap = { from -> actions.onMoveOrder(index, from, moveIndex); close() },
                )
            }
            Picker.MORE -> ActionSheet(
                displayName(species),
                slotMenu(
                    state.team.id, index, nav.onOpenTool, onRemove, builds,
                    dontSuggest = if (dont != null) { { dont.ask(blockTargets(data, slot)) } } else null,
                    // Scrolled, the compact header has no Mega or Shiny buttons: they head the menu instead.
                    first = if (compact) headerToggleActions(view, stoneName, pickItem, { picker = Picker.MEGA }, { actions.onShiny(index, it) }) else emptyList(),
                    fitTeam = fit?.takeIf { filled != null && untouched(slot) }?.start,
                    reset = reset?.takeIf { fit == null }?.let { r -> { actions.onApplySlot(index, r) } },
                ),
                close,
            )
            Picker.MEGA -> WhichMegaDialog(data, view, pickItem, close)
            null -> {}
        }
        // A move sent here from another page asks for its place at once: free ones too, and a locked move is unlocked first, never pushed out.
        replacement?.let { id ->
            ReplaceMoveDialog(
                data, slot, id, { at -> actions.onMove(index, at, id); replacement = null },
                onUnlock = if (id == incoming) ({ at -> actions.onKeep(index, at, false) }) else null,
            ) { replacement = null }
        }
        fit?.Preview(data, brain, slots) { p -> saying(fitLine(p.result, p.team[index])) { actions.onApplySlot(index, p.result.slot) } }
        moving?.let { m ->
            ItemMoveDialog(
                m, slots, data, brain, state.megaTypes, mostUsedOf,
                onMove = { r -> moveItem(actions, state.team, m, r); moving = null },
                onDismiss = { moving = null },
            )
        }
    }
}
/** How long a change may take to show in the team before its message leaves Undo out. */
private const val CHANGE_SHOWS_MS = 500L
/** From this width the editor stands in two panes. */
private val TWO_PANES_FROM = 840.dp
/** What the slot is, beside its Stat Points and the advice. */
private val LEFT_PANE = 560.dp

/** One of the editor's two wide buttons. */
private class SlotButton(val label: String, val spoken: String, val enabled: Boolean = true, val onClick: () -> Unit) {
    constructor(label: String, spoken: String, onClick: () -> Unit) : this(label, spoken, true, onClick)
}

/** The gold action with the plain one beside it (1 to 1.25), under each other at large text; one alone takes the whole line. */
@Composable
private fun SlotButtons(gold: SlotButton?, plain: SlotButton?) {
    @Composable fun Draw(b: SlotButton, style: PixelButtonStyle, m: Modifier) =
        PixelButton(b.label, b.onClick, m, style = style, enabled = b.enabled, spokenText = b.spoken, feedback = Feedback.Success, pad = 8.dp, icon = null)
    if (isLargeText()) Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        gold?.let { Draw(it, PixelButtonStyle.Primary, Modifier.fillMaxWidth()) }
        plain?.let { Draw(it, PixelButtonStyle.Secondary, Modifier.fillMaxWidth()) }
    } else Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        gold?.let { Draw(it, PixelButtonStyle.Primary, Modifier.weight(1f)) }
        plain?.let { Draw(it, PixelButtonStyle.Secondary, Modifier.weight(1.25f)) }
    }
}

/**
 * Where "Moves" opens: the first move the Pokémon can't have or has twice (an unlocked one before a locked one), else the first free place,
 * else the first move that isn't locked. All four locked: the first, and the page says that it must be unlocked.
 */
internal fun moveToFix(slot: TeamSlot, species: Species): Int {
    val wrong = slot.moves.indices.filter { i -> slot.moves[i].let { m -> m != null && (m !in species.learnset || slot.moves.indexOf(m) < i) } }
    return wrong.firstOrNull { it !in slot.keep } ?: wrong.firstOrNull() ?: slot.moves.indexOf(null).takeIf { it >= 0 }
        ?: slot.moves.indices.firstOrNull { it !in slot.keep } ?: 0
}

/** Why a Pokémon with no usage numbers still gets a list and tips. */
internal fun noUsageWhy(format: String): String =
    "Neither the live ladder nor Smogon lists it in $format yet. The lists sort by name and the tips use the app's own scoring."

/**
 * What a set-share number means, said once over its numbers (A10): "Share of its sets · live", "· Smogon" or "· Sample".
 * [atLeast]: Smogon's natures are summed from its top spreads only, so the real share is at least the number shown.
 */
internal fun shareLabel(live: Boolean, source: String, atLeast: Boolean = false): String {
    val from = if (live) "live" else usedSource(false, source).label
    return (if (atLeast) "Share of its sets, at least" else "Share of its sets") + " · " + from
}

/** The muted one-line caption for [shareLabel] (shrinks to the floor, then ends in "…"). */
@Composable
internal fun ShareCaption(text: String, modifier: Modifier = Modifier, spoken: String = text) {
    val t = MaterialTheme.pokiType
    Text(
        text, modifier.semantics { contentDescription = spoken }, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize * 0.9f, maxFontSize = t.caption.fontSize, stepSize = 0.5.sp),
    )
}

/** The editor's compact header before it is measured. */
internal val COMPACT_SHEET_HEADER_ESTIMATE = 56.dp
