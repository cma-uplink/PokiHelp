package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import androidx.compose.foundation.layout.heightIn
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.statMark
import app.pokihelp.feature.dex.StatBlock
import app.pokihelp.feature.dex.statName
import app.pokihelp.feature.dex.statRows
import app.pokihelp.feature.dex.spSpent
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.ownedBuildActions
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.ItemField
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.MoveSheet
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.NatureSheet
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.SlotTipsCard
import app.pokihelp.feature.teams.brainui.SuggestedItems
import app.pokihelp.feature.teams.history.UndoButton
import app.pokihelp.feature.teams.share.ShareIcons
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onSizeChanged
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.MoreChip
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.brainui.NO_USAGE_TEXT
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.roleOf
import app.pokihelp.feature.teams.legalSp
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.fitLine
import app.pokihelp.core.domain.brain.fitTeam
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A part of a Pokémon the sheet can open at: its picker shows at once, or its card comes into view. */
enum class SheetField(val label: String) { ABILITY("Ability"), ITEM("Item"), NATURE("Nature"), MOVES("Moves"), STAT_POINTS("Stat Points") }

private enum class Picker { ITEM, NATURE, MOVE, REPLACE, MORE }

/**
 * The full-height editor of one filled slot: ability, item, nature, moves, Stat Points, with "Most used" beside each. Every edit
 * goes to [actions] at once. [used]: what players run on it and where that comes from, or null when there are no numbers.
 * [field] opens that part's picker straight away, or scrolls to it when it has none; [onChange] asks the page for the Pokémon picker.
 * [own] is false for a foe's set: no "Change", and no menu with My builds and Remove.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PokemonSheet(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData?, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField? = null, canUndo: Boolean = false, own: Boolean = true,
    doubles: Boolean = true, brain: TeamBrain? = null,
) = PixelBottomSheet(onDismiss) {
    Column(Modifier.fillMaxHeight()) { // bounded: the sheet's max height is the screen
        PokemonSheetContent(state, index, actions, data, used, nav, onChange, onRemove, onDismiss, field, canUndo, own, doubles = doubles, brain = brain)
    }
}

internal const val FIT_TEAM = "Fit team"
internal const val FIT_WORKING = "Fitting…"
internal const val FIT_SPOKEN = "Fill this Pokémon for your team"
internal const val FIT_FAILED = "Fit team can't run right now. Your Pokémon is not changed."

internal const val AUTOFILL = "Autofill"
internal const val AUTOFILL_SPOKEN = "Fill the empty parts from most used"
internal const val RESET_MOST_USED = "Reset to most used"
internal const val RESET_SHORT = "Most used"
internal const val RESET_SPOKEN = "Reset moves, item, ability and nature to the most used set"

/** Fit team shows once slot [index] has at least one teammate: with none there is no team to fit, and Autofill stays the gold action. */
internal fun fitTeamShown(slots: List<TeamSlot>, index: Int): Boolean =
    slots.getOrNull(index)?.speciesId != null && slots.withIndex().any { it.index != index && it.value.speciesId != null }

/** The pinned header, then the scrolling body. Lays out in the caller's column: the sheet gives it the whole height. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.PokemonSheetContent(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData?, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField? = null, canUndo: Boolean = false, own: Boolean = true,
    scroll: ScrollState = rememberScrollState(), doubles: Boolean = true, brain: TeamBrain? = null,
) {
    val view = state.slots[index]
    val species = view.species ?: return
    val look = slotLook(view, own) ?: return
    val slot = view.slot
    if (own && data != null) LoadSheetSets(slot, data) // the one fetch on the Team page: this species' live sets, while the sheet is open
    val t = MaterialTheme.pokiType
    val most = if (LocalNarrowWindow.current) 3 else 4 // a narrow window fits one chip a line
    val usage = remember(used) { pickerUsage(used) } // the chips' own row: a picker never shows another source's numbers
    val form = view.form ?: species
    val battleMoves = view.moves.filterNotNull()
    var moveIndex by rememberSaveable { mutableIntStateOf(moveToFix(slot, species)) }
    var picker by rememberSaveable {
        mutableStateOf(when (field) { SheetField.ITEM -> Picker.ITEM; SheetField.NATURE -> Picker.NATURE; SheetField.MOVES -> Picker.MOVE; SheetField.ABILITY, SheetField.STAT_POINTS, null -> null })
    }
    var replacement by rememberSaveable { mutableStateOf<String?>(null) } // a most used move waiting for a place
    var message by remember { mutableStateOf<String?>(null) } // the app's own snackbar would be under this sheet
    val abilityCard = remember { BringIntoViewRequester() }
    val pointsCard = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {} // the cards need a place first
        when (field) { SheetField.ABILITY -> abilityCard.bringIntoView(); SheetField.STAT_POINTS -> pointsCard.bringIntoView(); else -> {} }
    }
    LaunchedEffect(message) { if (message != null) { delay(5_000); message = null } }

    // The header shrinks once the body has scrolled, and grows back at the top; both heights are measured as shown.
    val density = LocalDensity.current
    var compact by remember { mutableStateOf(false) }
    var fullHeight by remember { mutableIntStateOf(0) }
    var compactHeight by remember { mutableIntStateOf(0) }
    val startPx = with(density) { 24.dp.roundToPx() }
    val estimatePx = with(density) { COMPACT_SHEET_HEADER_ESTIMATE.roundToPx() }
    LaunchedEffect(scroll, startPx, estimatePx) {
        snapshotFlow { compactHeader(scroll.value, scroll.maxValue, compact, startPx, savedHeight(fullHeight, compactHeight, estimatePx)) }
            .collect { compact = it }
    }
    Box(Modifier.padding(horizontal = screenPadding()).padding(bottom = Spacing.sm).onSizeChanged { if (compact) compactHeight = it.height else fullHeight = it.height }) {
        SheetHeader(
            view, look, compact, own, state.megaTypes, canUndo, actions::onUndo, { actions.onItem(index, it) }, { actions.onShiny(index, it) }, { picker = Picker.MORE },
            stoneName = { id -> data?.itemsById?.get(id)?.name ?: id },
            megaName = { id -> "Mega " + (data?.species?.firstOrNull { it.megaItem == id }?.let { displayName(it).removePrefix("Mega ") } ?: "form") },
            baseName = displayName(species),
            onOpenPage = { onDismiss(); nav.onOpenPokemon(form.id) }, // the form shown: Mega Meganium opens Mega Meganium
        )
    }
    Column(
        Modifier.weight(1f).verticalScroll(scroll).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
    // The two ways out as one quiet row. Then the fills side by side: Fit team (gold, once there are teammates) builds the set for the
    // team; Autofill fills the empty parts from most used, gold only when Fit team has no team to fit.
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (own) PixelButton("Change", onChange, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = "Change ${displayName(species)}")
            PixelButton("Open calc", { onDismiss(); nav.onOpenInCalc(slot) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, shorter = listOf("Calc"), spokenText = "Open in calc")
        }
        val others = state.team.slots.filterIndexed { i, _ -> i != index }.mapNotNullTo(HashSet()) { it.item }
        val filled = used?.let { u -> remember(slot, u, others) { autofillFor(slot, u.first, others) } }
        // A full set gets "Reset to most used" in Autofill's place; neither shows once the set is the most used one.
        val reset = if (filled != null) null else used?.let { u -> remember(slot, u, others) { resetToMostUsed(slot, u.first, others) } }
        val fit = own && brain != null && data != null && fitTeamShown(state.team.slots, index)
        var fitting by remember(index) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val fire = rememberFeedback()
        if (fit || filled != null || reset != null) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (fit) PixelButton(
                if (fitting) FIT_WORKING else FIT_TEAM,
                {
                    fitting = true
                    val team = state.team.slots
                    scope.launch {
                        val result = try {
                            withContext(Dispatchers.Default) { fitTeam(brain!!, team, index) { ensureActive() } }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                        fitting = false
                        message = when {
                            result == null -> { fire(Feedback.Reject); FIT_FAILED }
                            result.slot == team[index] -> fitLine(result, team[index])
                            else -> { actions.onApplySlot(index, result.slot); fire(Feedback.Success); fitLine(result, team[index]) }
                        }
                    }
                },
                Modifier.weight(1f), icon = PixelIcons.star, enabled = !fitting, spokenText = FIT_SPOKEN, disabledReason = FIT_WORKING,
            )
            if (filled != null) PixelButton(
                AUTOFILL, { actions.onApplySlot(index, filled) }, Modifier.weight(1f), style = if (fit) PixelButtonStyle.Secondary else PixelButtonStyle.Primary,
                icon = PixelIcons.sparkle, spokenText = AUTOFILL_SPOKEN, feedback = Feedback.Success,
            )
            // One Undo step, like Autofill: the whole most used set at once.
            else if (reset != null) PixelButton(
                RESET_MOST_USED, { actions.onApplySlot(index, reset) }, Modifier.weight(1f), style = if (fit) PixelButtonStyle.Secondary else PixelButtonStyle.Primary,
                icon = PixelIcons.sparkle, shorter = listOf(RESET_SHORT), spokenText = RESET_SPOKEN, feedback = Feedback.Success,
            )
        }
        message?.let { Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { ReasonLine(Reason("message", it)) } }
    }
    // Ability, Item and Nature sit on the sheet itself: their rows and fields are boxes already, so no card around boxes.
    Column(Modifier.bringIntoViewRequester(abilityCard), verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Ability")
        view.megaAbility?.let {
            // The Mega's ability is fixed while the stone is held; the base choice below is kept for when it goes.
            val line = megaAbilityLabel(it)
            Text(
                buildAnnotatedString { append(line); addStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold), MEGA_ABILITY_LEAD.length, line.length) },
                style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.body.fontSize, stepSize = 0.5.sp),
            )
            PixelText("Before it Mega Evolves", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (data != null) AbilityCards(view, form, usage, battleMoves, data, own) { actions.onAbility(index, it) }
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { // each chip's 48dp target already keeps the lines apart
            LabelGroup(pixel = false) { // the editor's option chips are all the body face (see MostUsedChips)
                view.abilities.forEach { a ->
                    val share = used?.first?.abilities?.firstOrNull { it.first.id == a.id }?.second
                    PixelFilterChip(optionLabel(a.name, share), slot.ability == a.id, { actions.onAbility(index, a.id) }, role = Role.RadioButton)
                }
            }
        }
        if (slot.ability == null) NoteRow("Pick an ability.")
        // Upcoming Pokémon can carry an ability Champions lacks: it stays pickable, marked (the cards mark each one themselves).
        if (data == null) view.abilities.firstOrNull { it.id == slot.ability && !it.champions }?.let { NotInChampionsNote(text = "${it.name}: not in Champions yet") }
    }
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Item")
        ItemField(slot.item, view.itemName ?: "No item", slot.item?.let(state.megaTypes::get), { picker = Picker.ITEM }, bare = true)
        view.stoneNote?.let { NoteRow(it) }
        MostUsedChips("items", used?.first?.items?.take(most)?.map { (item, p) -> MostUsedOption(item.name, p, slot.item == item.id) { actions.onItem(index, item.id) } })
    }
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Nature")
        NatureField(slot.nature, { picker = Picker.NATURE }, bare = true)
        // Live shares are the ladder's own; Smogon's are summed from the top spreads, so at least that much.
        MostUsedChips("natures", used?.first?.natures?.take(most)?.map { (n, p) -> MostUsedOption(n.displayName, p, slot.nature == n) { actions.onNature(index, n) } }, atLeast = used?.first?.live != true)
    }
    PixelCard {
        SectionLabel("Moves")
        // The Summary's own check, so a move it can't learn is flagged here too, under the move that is wrong.
        val rosterIds = remember(state.roster) { state.roster.mapTo(HashSet()) { it.id } }
        val placed = remember(data, rosterIds, state.team.slots, index) {
            data?.let { d -> placeMoveBreaks(d, slot, breaksIn(d, rosterIds, state.team.slots, index, SheetField.MOVES)) } ?: MoveBreaks(emptyMap(), emptyList())
        }
        // One width for the whole list: the Keep chip sits beside every move or below every move, so the column heads line up.
        BoxWithConstraints {
            val beside = own && keepBesideMove(maxWidth, LocalDensity.current.fontScale)
            // The numbers drop under the name for all four rows when one name would be cut beside them.
            val stacked = moveListStacked(
                maxWidth - if (beside) KEEP_SLOT + Spacing.sm else 0.dp, LocalDensity.current.fontScale, view.moves.mapNotNull { it?.name },
                t.bodyLarge.fontSize.value, t.caption.fontSize.value,
            )
            Column {
                MoveListHeader(Modifier.padding(end = if (beside) KEEP_SLOT else 0.dp))
                view.moves.forEachIndexed { i, m ->
                    if (i > 0) PixelDivider()
                    if (m != null) {
                        val open = { moveIndex = i; picker = Picker.MOVE }
                        // Foes have no locks. The chip is only its own target; too narrow for it beside the name, it goes below.
                        val keep: @Composable () -> Unit = {
                            val kept = i in slot.keep
                            PixelFilterChip("Keep", kept, { actions.onKeep(index, i, !kept) }, Modifier.semantics { contentDescription = "Keep ${m.name}: tips won't change it" }, role = Role.Checkbox)
                        }
                        if (!own || beside) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, Modifier.weight(1f), onClick = open, stacked = stacked)
                            if (own) keep()
                        } else Column {
                            MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = open, stacked = stacked)
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { keep() }
                        }
                    }
                    else PickerField("Move ${i + 1}", "Add a move", { moveIndex = i; picker = Picker.MOVE })
                    placed.byMove[i]?.forEach { MoveBreakLine(it) }
                }
            }
        }
        placed.rest.forEach { NoteRow(it) }
        MostUsedChips("moves", used?.first?.moves?.take(most * 2)?.map { (m, p) ->
            val at = slot.moves.indexOf(m.id)
            MostUsedOption(m.name, p, at >= 0) {
                val free = slot.moves.indexOf(null)
                when {
                    at >= 0 -> actions.onMove(index, at, null)
                    free >= 0 -> actions.onMove(index, free, m.id)
                    else -> { replacement = m.id; picker = Picker.REPLACE }
                }
            }
        }, Role.Checkbox)
    }
    // The Pokémon page's stat block (base, Stat Points, nature up and down in colour), then one slider for the stat picked above it.
    PixelCard(Modifier.bringIntoViewRequester(pointsCard)) {
        SectionLabel("Stat Points") { Text(spSpent(slot.sp.total, state.rules.maxSpTotal), style = t.numberDense) }
        StatBlock(statRows(view.form ?: species, slot.sp, slot.nature.plus, slot.nature.minus, state.rules.maxSpPerStat))
        var spStat by rememberSaveable(index) { mutableStateOf(Stat.HP) }
        SegmentedControl(
            Stat.entries.map { it.short + statMark(it, slot.nature.plus, slot.nature.minus) }, spStat.ordinal, { spStat = Stat.entries[it] }, Modifier.fillMaxWidth(),
            contentDescriptions = Stat.entries.map(::statName),
        )
        SpSlider("SP", slot.sp[spStat], { actions.onSp(index, spStat, it) }, Modifier.heightIn(min = 48.dp), max = state.rules.maxSpPerStat)
        // Where this Speed sits in the meta, and the SP to survive the most used threat that KOs it now ("Apply" is one undo step).
        if (own && data != null) SlotHintLines(data, state.team.slots, index, doubles, used?.second) { sp -> actions.onApplySlot(index, slot.copy(sp = sp)) }
    }
    if (EDITOR_BRAIN_READY && data != null) SlotTipsCard(data, state, index, actions)
    // One footer for where the numbers come from. Live numbers: their credit in full, with the link to their site; Smogon and
    // Sample name themselves. No numbers: why the lists sort by name.
    if (used != null) UsageSourceLine(used.first.live, used.second)
    else if (own) Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        ReasonLine(Reason("usage:none", NO_USAGE_TEXT, tone = Tone.INFO))
        Text(noUsageWhy(LocalFormatName.current ?: "Doubles"), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }

    // Its builds in My Pokémon, then the prep tools and Remove. Composed outside the menu: these rows open a picker of their own.
    val builds = if (COLLECTION_READY && data != null) ownedBuildActions(slot, data, { actions.onApplySlot(index, it) }, { message = it }) else emptyList()
    val close = { picker = null }
    when (picker) {
        Picker.ITEM -> if (data != null) SetItemSheet(
            itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, usage, { heldBy(it, state.team.slots, index, data) },
            state.notInChampionsItems, state.megaTypes.keys, { actions.onItem(index, it); close() }, close,
            suggested = { if (EDITOR_BRAIN_READY) SuggestedItems(data, state, index, skip = usage?.items.orEmpty().mapTo(HashSet()) { it.first.id }) { actions.onItem(index, it); close() } },
        ) else ItemSheet(
            itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, { actions.onItem(index, it); close() }, close, state.notInChampionsItems,
        )
        Picker.NATURE -> if (data != null) SetNatureSheet(
            slot.nature, natureOrder(usage, roleOf(battleMoves, form, usage, doubles), trickRoomMember(state.team.slots, form, data)), usage,
            { natureDeltas(form.baseStats, legalSp(data, slot.sp), slot.nature, it, state.rules.maxSpPerStat) }, { actions.onNature(index, it); close() }, close,
        ) else NatureSheet(slot.nature, { actions.onNature(index, it); close() }, close)
        Picker.MOVE -> if (data != null) {
            val teammates = state.slots.filterIndexed { i, v -> i != index && v.species != null }.map { v -> displayName(v.species!!) to v.slot.moves }
            SetMoveSheet(
                view.learnable, MovePickContext(form, battleAbility(slot, form), view.stats?.atk ?: form.baseStats.atk, view.stats?.spa ?: form.baseStats.spa, view.moves, moveIndex, teammates, usage, data.typeChart),
                slot.moves.getOrNull(moveIndex) != null, { actions.onMove(index, moveIndex, it); close() }, close, doubles,
            )
        } else MoveSheet(view.learnable, slot.moves.getOrNull(moveIndex) != null, { actions.onMove(index, moveIndex, it); close() }, close)
        Picker.REPLACE -> ActionSheet("Replace which move?", view.moves.mapIndexed { i, m ->
            SheetAction(m?.name ?: "Move ${i + 1}", PixelIcons.swap) { actions.onMove(index, i, replacement) }
        }, close)
        Picker.MORE -> ActionSheet(displayName(species), builds + slotMenu(state.team.id, index, nav.onOpenTool, onRemove), close)
        null -> {}
    }
}

/** Where "Moves" opens: the first move the Pokémon can't have or has twice, else the first free place, else the first. */
internal fun moveToFix(slot: TeamSlot, species: Species): Int {
    val wrong = slot.moves.withIndex().firstOrNull { (i, m) -> m != null && (m !in species.learnset || slot.moves.indexOf(m) < i) }
    return wrong?.index ?: slot.moves.indexOf(null).coerceAtLeast(0)
}

/** "Fake Out 99%"; the name alone when there are no numbers. */
private fun optionLabel(name: String, share: Double?): String = if (share == null) name else "$name ${sharePercent(share)}%"

/**
 * One-tap choices under their field; nothing when there are no numbers. Only [shownOptions]: no "0%" chips, the current pick
 * always. [atLeast]: the real share is higher, shown as "12%+". The "Most used" caption sits tight on its chips.
 * Collapsed (the default) it is one line: as many chips as fit, in order, then a "+N" arrow chip ([OneRowChips]); the arrow
 * opens every chip in wrapped rows, with an up arrow at the end. Open or shut is kept per field, through rotation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MostUsedChips(what: String, options: List<MostUsedOption>?, role: Role = Role.RadioButton, atLeast: Boolean = false) {
    val shown = remember(options) { shownOptions(options.orEmpty()) }
    if (shown.isEmpty()) return
    var open by rememberSaveable(what) { mutableStateOf(false) }
    val chips: @Composable () -> Unit = {
        shown.forEach { o -> PixelFilterChip(optionLabel(o.name, o.share) + if (atLeast) "+" else "", o.on, o.onPick, role = role) }
    }
    Column {
        PixelText("Most used", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = "Most used $what")
        // One face for every option chip in the editor (owner ruling, final gate): item names rarely fit the pixel face, so the
        // items, natures, abilities and moves all use the body face, and a short "Leftovers 3%" never sits beside a long name in another.
        LabelGroup(pixel = false) {
            if (open) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                chips()
                MoreChip(null, true, "Show fewer $what") { open = false }
            } else OneRowChips(shown.size, { hidden -> "Show $hidden more $what" }, { open = true }, chips = chips)
        }
    }
}

/**
 * The Keep chip sits beside a move when the name keeps [KEEP_NAME_MIN] (scaled with the text) after the row's fixed parts
 * (category tile, type mark, the three 36dp numbers, gaps: about 208dp) and the chip (64dp). At 360dp the name was
 * squeezed to a letter a line ("Drai/n/Pun/ch"), so there the chip goes below the move.
 */
internal fun keepBesideMove(width: Dp, fontScale: Float): Boolean = width - 208.dp - 64.dp >= KEEP_NAME_MIN * fontScale

/** 72dp of name at 1x text: a two-word name wraps between its words, as on a 411dp phone ("High / Horsepower"). */
private val KEEP_NAME_MIN = 72.dp

/** The editor's compact header before it is measured: the 48dp row and the 8dp under it. */
internal val COMPACT_SHEET_HEADER_ESTIMATE = 56.dp

/** The Keep chip's room beside a move: its 64dp and the gap. */
private val KEEP_SLOT = 72.dp

/** A rule break under its move: the warning glyph, then the sentence, in line with the move's name. */
@Composable
private fun MoveBreakLine(text: String) = Row(Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
    PixelIcon(PixelIcons.warn, "Warning", Modifier.padding(top = 4.dp), size = Dense.glyph, tint = MaterialTheme.pokiColors.warning)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}
