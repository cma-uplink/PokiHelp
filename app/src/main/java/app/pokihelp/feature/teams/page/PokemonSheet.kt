package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.MoreChip
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.ReorderColumn
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.FitResult
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.fitLine
import app.pokihelp.core.domain.brain.fitPreview
import app.pokihelp.core.domain.brain.fitTeam
import app.pokihelp.core.domain.brain.roleOf
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.ownedBuildActions
import app.pokihelp.feature.dex.statRows
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.blockTargets
import app.pokihelp.feature.teams.ItemField
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.MoveSheet
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.NatureSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.NO_USAGE_TEXT
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.SlotTipsCard
import app.pokihelp.feature.teams.brainui.SuggestedItems
import app.pokihelp.feature.teams.history.UndoButton
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.share.ShareIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A part of a Pokémon the sheet can open at: its picker shows at once, or its card comes into view. */
enum class SheetField(val label: String) { ABILITY("Ability"), ITEM("Item"), NATURE("Nature"), MOVES("Moves"), STAT_POINTS("Stat Points") }

private enum class Picker { ITEM, NATURE, MOVE, REPLACE, MORE, MEGA }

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
    doubles: Boolean = true, brain: TeamBrain? = null, mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>? = { null },
) = PixelBottomSheet(onDismiss) {
    Column(Modifier.fillMaxHeight()) { // bounded: the sheet's max height is the screen
        PokemonSheetContent(state, index, actions, data, used, nav, onChange, onRemove, onDismiss, field, canUndo, own, doubles = doubles, brain = brain, mostUsedOf = mostUsedOf)
    }
}

/**
 * The slot editor as a page of its own (B27): the team page draws it in its place, with a back arrow in the header. System Back
 * and the arrow both call [onDismiss], which returns to the team. Everything the sheet had is here (the content is shared).
 */
@Composable
internal fun SlotEditorPage(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData?, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField? = null, canUndo: Boolean = false,
    doubles: Boolean = true, brain: TeamBrain? = null, own: Boolean = true, mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>? = { null },
) {
    BackHandler(onBack = onDismiss)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
    ) {
        PokemonSheetContent(state, index, actions, data, used, nav, onChange, onRemove, onDismiss, field, canUndo, own = own, doubles = doubles, brain = brain, page = true, mostUsedOf = mostUsedOf)
    }
}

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
internal const val RESET_SHORT = "Most used"
internal const val RESET_SPOKEN = "Reset moves, item, ability and nature to the most used set"
internal const val RESET_DETAIL = "Moves, item, ability and nature; Stat Points stay"

/** Fit team shows once slot [index] has at least one teammate: with none there is no team to fit, and Autofill stays the gold action. */
internal fun fitTeamShown(slots: List<TeamSlot>, index: Int): Boolean =
    slots.getOrNull(index)?.speciesId != null && slots.withIndex().any { it.index != index && it.value.speciesId != null }

/** The pinned header, then the scrolling body. Lays out in the caller's column: the sheet gives it the whole height. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.PokemonSheetContent(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, data: GameData?, used: Pair<MostUsed, String>?, nav: TeamPageNav,
    onChange: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, field: SheetField? = null, canUndo: Boolean = false, own: Boolean = true,
    scroll: ScrollState = rememberScrollState(), doubles: Boolean = true, brain: TeamBrain? = null, page: Boolean = false,
    mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>? = { null },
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
    // Item Clause by hand: an item another member holds moves here after a confirm, never a second copy (owner, 2026-12-26).
    var moving by remember { mutableStateOf<ItemMove?>(null) }
    var afterMove by remember { mutableStateOf<(() -> Unit)?>(null) }
    val pickItem: (String?, () -> Unit) -> Unit = { id, done ->
        val move = if (own && data != null) itemMoveFor(id, state.team.slots, index) else null
        if (move == null) { actions.onItem(index, id); done() } else { moving = move; afterMove = done }
    }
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
    val dont = LocalDontSuggest.current
    val stoneName = { id: String -> data?.itemsById?.get(id)?.name ?: id }
    val megaName = { id: String -> "Mega " + (data?.species?.firstOrNull { it.megaItem == id }?.let { displayName(it).removePrefix("Mega ") } ?: "form") }
    var fullHeight by remember { mutableIntStateOf(0) }
    var compactHeight by remember { mutableIntStateOf(0) }
    val startPx = with(density) { 24.dp.roundToPx() }
    val estimatePx = with(density) { COMPACT_SHEET_HEADER_ESTIMATE.roundToPx() }
    LaunchedEffect(scroll, startPx, estimatePx) {
        snapshotFlow { compactHeader(scroll.value, scroll.maxValue, compact, startPx, savedHeight(fullHeight, compactHeight, estimatePx)) }
            .collect { compact = it }
    }
    Box(Modifier.padding(start = if (page) screenPadding() - 10.dp else screenPadding(), end = screenPadding()).padding(bottom = Spacing.sm).onSizeChanged { if (compact) compactHeight = it.height else fullHeight = it.height }) {
        SheetHeader(
            view, look, compact, own, state.megaTypes, canUndo, actions::onUndo, { pickItem(it) {} }, { actions.onShiny(index, it) }, { picker = Picker.MORE },
            stoneName = stoneName,
            megaName = megaName,
            baseName = displayName(species),
            onOpenPage = { onDismiss(); nav.onOpenPokemon(form.id) }, // the form shown: Mega Meganium opens Mega Meganium
            onBack = if (page) onDismiss else null,
            // B24: the two ways out are quiet header actions, so the one gold button below is Fit team.
            onChange = if (own) onChange else null,
            onCalc = { onDismiss(); nav.onOpenInCalc(slot) },
        )
    }
    val others = state.team.slots.filterIndexed { i, _ -> i != index }.mapNotNullTo(HashSet()) { it.item }
    val bans = (brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain)?.bans ?: app.pokihelp.core.domain.brain.Bans.NONE
    val filled = used?.let { u -> remember(slot, u, others, bans) {
        val open = u.first.without(bans)
        autofillFor(slot, open, others).let { f -> if (data == null) f else soundMostUsed(data, slot, f, open, others, all = false) }
    } }
    // A full set gets "Reset to most used" in the menu; it does not show once the set is the most used one.
    val reset = if (filled != null) null else used?.let { u -> remember(slot, u, others) { resetToMostUsed(slot, u.first, others).let { r -> if (data == null) r else soundMostUsed(data, slot, r, u.first, others, all = true) } } }
    val fit = own && brain != null && data != null && fitTeamShown(state.team.slots, index)
    var fitting by remember(index) { mutableStateOf(false) }
    // Fit team's proposal while its preview is open (owner 2026-12-26): nothing changes until Apply changes.
    var proposal by remember(index) { mutableStateOf<FitProposal?>(null) }
    val latestTeam by rememberUpdatedState(state.team.slots)
    // One judge (polish47 P1): Optimize vs meta's sets for this member are worked out once, shortly after the sheet settles, so Fit
    // team reads them from the cache and stays inside its own budget.
    if (fit) LaunchedEffect(state.team.slots, index) {
        delay(FIT_WARM_DELAY_MS)
        val team = state.team.slots
        withContext(Dispatchers.Default) { runCatching { app.pokihelp.core.domain.brain.fitMetaSeeds(brain!!, team, index) { ensureActive() } } }
    }
    val scope = rememberCoroutineScope()
    val fire = rememberFeedback()
    Column(
        Modifier.weight(1f).verticalScroll(scroll).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
    // B24: one gold full-width Fit team (once there are teammates), which builds the set for the team. Autofill fills the empty
    // parts from most used: gold only when Fit team has no team to fit, else a quiet full-width button under it. "Reset to most
    // used" lives in the ⋯ menu with its ↺ (see the menu below).
    if (fit || filled != null || message != null) Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (fit) PixelButton(
            if (fitting) FIT_WORKING else FIT_TEAM,
            {
                fitting = true
                val team = state.team.slots
                scope.launch {
                    val result = try {
                        withContext(Dispatchers.Default) {
                            // One judge (polish47 P1): Fit compares against Optimize vs meta at the brain's own Top N (fitMetaSeeds).
                            fitTeam(brain!!, team, index, checkCancel = { ensureActive() })?.let { r ->
                                FitProposal(r, team, if (r.slot == team[index]) null else fitPreview(brain, team, team.toMutableList().also { it[index] = r.slot }) { ensureActive() })
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    fitting = false
                    message = when {
                        result == null -> { fire(Feedback.Reject); FIT_FAILED }
                        result.preview == null || result.preview.members.isEmpty() -> FIT_ALREADY
                        else -> { proposal = result; null }
                    }
                }
            },
            Modifier.fillMaxWidth(), icon = PixelIcons.star, enabled = !fitting, spokenText = FIT_SPOKEN, disabledReason = FIT_WORKING,
        )
        if (filled != null) PixelButton(
            AUTOFILL, { actions.onApplySlot(index, filled) }, Modifier.fillMaxWidth(), style = if (fit) PixelButtonStyle.Secondary else PixelButtonStyle.Primary,
            icon = PixelIcons.sparkle, spokenText = AUTOFILL_SPOKEN, feedback = Feedback.Success,
        )
        message?.let { Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { ReasonLine(Reason("message", it)) } }
    }
    proposal?.let { p ->
        if (p.preview != null && data != null) FitPreviewSheet(p.preview, data, FIT_TEAM, brain, {
            proposal = null
            // One Undo step, and only onto the team the proposal was made from.
            message = if (latestTeam != p.team) FIT_MOVED else {
                actions.onApplySlot(index, p.result.slot); fire(Feedback.Success); fitLine(p.result, p.team[index])
            }
        }) { proposal = null }
    }
    // Coach item 3: what is wrong with this set, with a one-tap fix and its cost; nothing when nothing is (no noise).
    if (own && data != null) SetCheckCard(brain, state.team.slots, index) { fixed -> actions.onApplySlot(index, fixed); fire(Feedback.Success) }
    // B28: the tips come up here, under the header, once there is a tip; until then (and with none) they stay at the bottom.
    // One card, moved whole: it keeps its state and its brain work when it changes place.
    var tipsOnTop by rememberSaveable(index) { mutableStateOf(false) }
    val pageCredit = used?.first?.live == true // the footer below carries the live credit, so the tips card leaves its own out
    val tipsCard = remember(index) {
        movableContentOf { d: GameData, s: TeamEditorUiState, a: TeamEditorActions, credit: Boolean ->
            SlotTipsCard(d, s, index, a, footerCredit = credit, onTips = { n -> if (n > 0) tipsOnTop = true })
        }
    }
    val tipsShown = EDITOR_BRAIN_READY && data != null
    if (tipsShown && tipsOnTop) tipsCard(data!!, state, actions, pageCredit)
    // Ability, Item and Nature sit on the sheet itself: their rows and fields are boxes already, so no card around boxes.
    val share = used?.let { shareLabel(it.first.live, it.second) }
    Column(Modifier.bringIntoViewRequester(abilityCard), verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Ability") { if (share != null && used.first.abilities.isNotEmpty()) ShareCaption(share) }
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
        // Wave 4: one-tap chips, the chosen one's effect and share under them (a select row and sheet when they don't fit one row).
        // Upcoming Pokémon can carry an ability Champions lacks: it stays pickable, and its line says so.
        if (data != null) AbilityPart(view, form, usage, battleMoves, data, own) { actions.onAbility(index, it) }
        else AbilityChooser(
            view.abilities, slot.ability, used?.first?.abilities.orEmpty().associate { it.first.id to it.second }, null,
            if (own) { id: String -> actions.onAbility(index, id) } else null,
        )
        if (slot.ability == null) SlotNote("Pick an ability.")
    }
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Item")
        ItemField(slot.item, view.itemName ?: "No item", slot.item?.let(state.megaTypes::get), { picker = Picker.ITEM }, bare = true)
        view.stoneNote?.let { SlotNote(it) }
        MostUsedChips("items", share, used?.first?.items?.take(most)?.map { (item, p) -> MostUsedOption(item.name, p, slot.item == item.id) { pickItem(item.id) {} } })
    }
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Nature")
        NatureField(slot.nature, { picker = Picker.NATURE }, bare = true)
        // Live shares are the ladder's own; Smogon's are summed from the top spreads, so at least that much: the caption says so.
        MostUsedChips(
            "natures", used?.let { shareLabel(it.first.live, it.second, atLeast = !it.first.live) },
            used?.first?.natures?.take(most)?.map { (n, p) -> MostUsedOption(n.displayName, p, slot.nature == n) { actions.onNature(index, n) } },
        )
    }
    PixelCard {
        SectionLabel("Moves")
        // The Summary's own check, so a move it can't learn is flagged here too, under the move that is wrong.
        val rosterIds = remember(state.roster) { state.roster.mapTo(HashSet()) { it.id } }
        val placed = remember(data, rosterIds, state.team.slots, index) {
            data?.let { d -> placeMoveBreaks(d, slot, breaksIn(d, rosterIds, state.team.slots, index, SheetField.MOVES)) } ?: MoveBreaks(emptyMap(), emptyList())
        }
        // B25: one line per move, the lock at its end. Narrow and large text drop PP, then accuracy, before a name is cut (moveColumns).
        BoxWithConstraints {
            val lockRoom = if (own) LOCK_SLOT else 0.dp
            val columns = moveColumns(maxWidth - lockRoom, LocalDensity.current.fontScale, view.moves.mapNotNull { it?.name }, t.bodyLarge.fontSize.value, t.caption.fontSize.value)
            Column {
                MoveListHeader(Modifier.padding(end = lockRoom), columns = columns)
                // Owner, 0.39: long press a move and drag it to put the moves in the player's own order (one undo step); the
                // lock and the warnings under a move travel with it. The empty places stay after the chosen moves and never move.
                // Keyed by move id, not place, so a row keeps its own state (its slide) when the moves change places.
                val chosen = view.moves.indices.filter { view.moves[it] != null }
                ReorderColumn(
                    chosen.map { slot.moves.getOrNull(it) ?: "place $it" }, { from, to -> actions.onMoveOrder(index, chosen[from], chosen[to]) },
                    { id -> view.moves.getOrNull(slot.moves.indexOf(id))?.name ?: id },
                ) { id, rowModifier, _ ->
                    val i = slot.moves.indexOf(id).takeIf { it >= 0 } ?: id.removePrefix("place ").toIntOrNull() ?: return@ReorderColumn
                    val m = view.moves.getOrNull(i) ?: return@ReorderColumn
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LOCK_GAP)) {
                            MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, Modifier.weight(1f).then(rowModifier), onClick = { moveIndex = i; picker = Picker.MOVE }, columns = columns, iconTips = false)
                            // Foes have no locks.
                            if (own) {
                                val kept = i in slot.keep
                                LockToggle(kept, m.name, { actions.onKeep(index, i, it) })
                            }
                        }
                        placed.byMove[i]?.forEach { MoveBreakLine(it) }
                    }
                }
                view.moves.indices.filter { view.moves[it] == null }.forEach { i ->
                    if (chosen.isNotEmpty() || i != view.moves.indexOfFirst { it == null }) PixelDivider()
                    SelectRow("Move ${i + 1}", "Add a move", { moveIndex = i; picker = Picker.MOVE }, empty = true)
                    placed.byMove[i]?.forEach { MoveBreakLine(it) }
                }
            }
        }
        placed.rest.forEach { SlotNote(it) }
        MostUsedChips("moves", share, used?.first?.moves?.take(most * 2)?.map { (m, p) ->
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
    // The compact stat grid (owner, 2026-12-26): six light tiles in two columns; tap one and the slim slider under the grid edits it.
    // The column heads and the bar key are behind the "?" by the title.
    PixelCard(Modifier.bringIntoViewRequester(pointsCard).testTag(STAT_POINTS_CARD_TAG)) {
        SectionLabel("Stat Points") { StatPointsTrailing(slot.sp.total, state.rules.maxSpTotal, state.rules.maxSpPerStat) }
        var spStat by rememberSaveable(index) { mutableStateOf(Stat.HP) }
        SlotStatBlock(statRows(view.form ?: species, slot.sp, slot.nature.plus, slot.nature.minus, state.rules.maxSpPerStat), slot.sp, spStat, { spStat = it }) { stat ->
            SpSlider(
                "${stat.short} SP", slot.sp[stat], { actions.onSp(index, stat, it) }, max = state.rules.maxSpPerStat,
                compact = true, canRaise = slot.sp.total < state.rules.maxSpTotal,
            )
        }
        // Where this Speed sits in the meta, and the SP to survive the most used threat that KOs it now ("Apply" is one undo step).
        if (own && data != null) SlotHintLines(data, state.team.slots, index, doubles, used?.second) { sp -> actions.onApplySlot(index, slot.copy(sp = sp)) }
        // Coach item 4: up to 3 goals (survive, Speed under the team's mode, KO) and the cheapest legal spread that meets them.
        if (own && data != null) MakeSpreadButton(brain, state.team.slots, index, { next -> actions.onApplySlot(index, next); fire(Feedback.Success) }) { sp -> actions.onApplySlot(index, slot.copy(sp = sp)); fire(Feedback.Success) }
    }
    if (tipsShown && !tipsOnTop) tipsCard(data!!, state, actions, pageCredit)
    // One footer for where the numbers come from, once on the page. Live numbers: their credit in full, with the link to their site;
    // Smogon and Sample name themselves. No numbers: why the lists sort by name.
    if (used != null) UsageSourceLine(used.first.live, used.second)
    // Wave 3, items 6 and 7: one muted line and a "?" with the why (no blue info glyph, no open paragraph).
    else if (own) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FitText(NO_USAGE_TEXT, t.body, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        HelpButton(HelpTopic("No usage data", listOf(noUsageWhy(LocalFormatName.current ?: "Doubles"))), boxed = false)
    }
    }
    // Its builds in My Pokémon, then the prep tools and Remove. Composed outside the menu: these rows open a picker of their own.
    // A saved build whose item a teammate holds goes through the same Item Clause move (one change with the build).
    val builds = if (COLLECTION_READY && data != null) ownedBuildActions(slot, data, { b ->
        val move = if (own) itemMoveFor(b.item, state.team.slots, index, b) else null
        if (move == null) actions.onApplySlot(index, b) else { moving = move; afterMove = null }
    }, { message = it }) else emptyList()
    val close = { picker = null }
    when (picker) {
        Picker.ITEM -> if (data != null) SetItemSheet(
            itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, usage, { heldBy(it, state.team.slots, index, data) },
            state.notInChampionsItems, state.megaTypes.keys, { pickItem(it, close) }, close,
            suggested = {
                if (EDITOR_BRAIN_READY) SuggestedItems(data, state, index, skip = usage?.items.orEmpty().mapTo(HashSet()) { it.first.id }, showSource = usage?.items.isNullOrEmpty()) { pickItem(it, close) }
            },
            megaMate = if (own) megaTeammate(data, state.team.slots, index) else null,
        ) else ItemSheet(
            itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, { actions.onItem(index, it); close() }, close, state.notInChampionsItems,
        )
        Picker.NATURE -> if (data != null) SetNatureSheet(
            slot.nature, natureOrder(usage, roleOf(battleMoves, form, usage, doubles), trickRoomMember(state.team.slots, form, data)), usage,
            // What each nature does to this Pokémon with its Stat Points (wave 4: the real numbers, never one line for all).
            { natureEffect(form.baseStats, legalSp(data, slot.sp), it, state.rules.maxSpPerStat) }, { actions.onNature(index, it); close() }, close,
        ) else NatureSheet(slot.nature, { actions.onNature(index, it); close() }, close)
        Picker.MOVE -> if (data != null) {
            val teammates = state.slots.filterIndexed { i, v -> i != index && v.species != null }.map { v -> displayName(v.species!!) to v.slot.moves }
            SetMoveSheet(
                view.learnable, MovePickContext(form, battleAbility(slot, form), view.stats?.atk ?: form.baseStats.atk, view.stats?.spa ?: form.baseStats.spa, view.moves, moveIndex, teammates, usage, data.typeChart),
                { actions.onMove(index, moveIndex, it); close() }, close, doubles, data,
            )
        } else MoveSheet(view.learnable, slot.moves.getOrNull(moveIndex) != null, { actions.onMove(index, moveIndex, it); close() }, close)
        Picker.REPLACE -> ActionSheet("Replace which move?", view.moves.mapIndexed { i, m ->
            SheetAction(m?.name ?: "Move ${i + 1}", PixelIcons.swap) { actions.onMove(index, i, replacement) }
        }, close)
        Picker.MORE -> ActionSheet(
            displayName(species),
            // B24: Reset to most used moved here from beside Fit team, with its own ↺ (one Undo step, like Autofill).
            // Scrolled, the compact header has no Mega or Shiny buttons: they head the menu instead (wave 3 follow-up).
            (if (compact && own) headerToggleActions(view, stoneName, { pickItem(it) {} }, { picker = Picker.MEGA }, { actions.onShiny(index, it) }) else emptyList()) +
                listOfNotNull(reset?.let { r -> SheetAction(RESET_MOST_USED, PixelIcons.restore, RESET_DETAIL) { actions.onApplySlot(index, r) } }) +
                builds + listOfNotNull(if (own && data != null && dont != null) SheetAction(DONT_SUGGEST, PixelIcons.cross, "This Pokémon, its item or a move", null, opensList = true) { dont.ask(blockTargets(data, slot)) } else null) +
                slotMenu(state.team.id, index, nav.onOpenTool, onRemove),
            close,
        )
        Picker.MEGA -> ActionSheet("Which Mega?", megaToggle(view)?.stones.orEmpty().map { stone -> SheetAction(megaName(stone), PixelIcons.sparkle) { pickItem(stone) {} } }, close)
        null -> {}
    }
    moving?.let { m ->
        if (data != null) ItemMoveDialog(
            m, state.team.slots, data, brain, state.megaTypes, mostUsedOf,
            onMove = { r -> moveItem(actions, state.team, m, r); moving = null; afterMove?.invoke(); afterMove = null },
            onDismiss = { if (m.set != null) message = null; moving = null; afterMove = null }, // a cancelled build was not used
        )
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
 * always. [caption] (A10) says what the numbers are and where they come from ("Share of its sets · live"; Smogon's natures,
 * a lower bound, say "at least"), tight on its chips; it is "Most used" when there is no source to name.
 * Collapsed (the default) it is one line: as many chips as fit, in order, then a "+N" arrow chip ([OneRowChips]); the arrow
 * opens every chip in wrapped rows, with an up arrow at the end. Open or shut is kept per field, through rotation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MostUsedChips(what: String, caption: String?, options: List<MostUsedOption>?, role: Role = Role.RadioButton) {
    val shown = remember(options) { shownOptions(options.orEmpty()) }
    if (shown.isEmpty()) return
    var open by rememberSaveable(what) { mutableStateOf(false) }
    val chips: @Composable () -> Unit = {
        shown.forEach { o -> PixelFilterChip(optionLabel(o.name, o.share), o.on, o.onPick, role = role) }
    }
    Column {
        ShareCaption(caption ?: "Most used", spoken = "Most used $what. ${caption ?: ""}".trim())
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

/** The editor's compact header before it is measured: the 48dp row and the 8dp under it. */
internal val COMPACT_SHEET_HEADER_ESTIMATE = 56.dp

/** The lock's room beside a move: its 48dp target and the gap. */
internal val LOCK_SLOT = 52.dp
private val LOCK_GAP = 4.dp

/**
 * A note in the slot editor: the status system's amber "!" and the sentence (wave 3, item 7: the editor's notes no longer show the
 * old yellow ⚠). The shared NoteRow keeps its glyph for the other screens' owners to switch.
 */
@Composable
private fun SlotNote(text: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
    StatusMark(StatusTone.WARN, Modifier.padding(top = 2.dp), spoken = "Warning")
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}

/** A rule break under its move: the warning glyph, then the sentence, in line with the move's name. */
@Composable
private fun MoveBreakLine(text: String) = Row(Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
    StatusMark(StatusTone.BAD, Modifier.padding(top = 4.dp), spoken = "Problem") // the status system's ▲ (wave 3, item 7)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}

/** Fit team's answer for the preview: the result, the team it was made from, and what would change (null when nothing would). */
internal class FitProposal(val result: FitResult, val team: List<TeamSlot>, val preview: FitPreview?)
