package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.roleOf
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.itemName
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.dex.statRows
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.slotWithMove
import app.pokihelp.ui.HideBottomBar

private enum class FoePick { ITEM, ABILITY, NATURE, POINTS, MOVE }

/** The Stat Points as the set's row names them: "32 HP · 32 Def · 2 SpD". */
internal fun spRowText(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${sp[it]} ${it.short}" }.ifEmpty { "None" }

/**
 * The foe's set (T9a) as a full page of its own (the owner, 2026-12-26): item, ability, nature and Stat Points, then its four moves, each a
 * row that opens its list. It counts for this team's Damage tab only; Back keeps the changes, "Undo changes" puts back the set it came
 * with ([onSet] with null) and stands there only after a change. The page keeps the newest copy, so a slider never waits for the numbers.
 */
@Composable
internal fun FoeSetPage(
    foe: Foe, data: GameData, page: TeamEditorUiState, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, onSet: (String, TeamSlot?) -> Unit, startOpen: Boolean = false, onDismiss: () -> Unit,
) {
    HideBottomBar()
    BackHandler(onBack = onDismiss)
    // What "Undo changes" goes back to: the set the foe came with. A foe that was already edited brings it only once it is put back:
    // until then ([waiting]) an answer that still has the edit, worked out before the Undo, is passed over.
    var set by remember(foe.key) { mutableStateOf(foe.slot) }
    var changed by remember(foe.key) { mutableStateOf(foe.edited) }
    var original by remember(foe.key) { mutableStateOf(foe.slot.takeIf { !foe.edited }) }
    var waiting by remember(foe.key) { mutableStateOf(false) }
    var touched by remember(foe.key) { mutableStateOf(false) } // until the first change here the page follows the foe, as after a rotation
    LaunchedEffect(foe) {
        if (!foe.edited) original = foe.slot
        if (waiting && !foe.edited) { set = foe.slot; waiting = false }
        else if (!touched) { set = foe.slot; changed = foe.edited }
    }
    val state = remember(set, page.items) { buildEditorState(Team("", "", listOf(set)), data, emptyList(), page.items) }
    val view = state.slots.first()
    val species = view.species ?: return
    val form = view.form ?: species
    val usage = remember(set.speciesId, set.item, mostUsed) { pickerUsage(mostUsed(set)) }
    var pick by rememberSaveable { mutableStateOf(if (startOpen) FoePick.POINTS else null) }
    var move by rememberSaveable { mutableIntStateOf(0) }
    val edit = { next: TeamSlot -> set = next; touched = true; changed = true; waiting = false; onSet(foe.key, next) }
    val close = { pick = null }
    val name = displayName(foe.species)

    Column(Modifier.fillMaxSize()) {
        PixelTopAppBar(
            "$name's set",
            navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onDismiss, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SelectRow("Item", view.itemName ?: "No item", { pick = FoePick.ITEM }, empty = view.itemName == null)
                // A Mega's own ability is fixed while it holds its stone.
                val mega = view.megaAbility
                SelectRow("Ability", mega?.name ?: view.abilities.firstOrNull { it.id == set.ability }?.name ?: "Pick an ability", { pick = FoePick.ABILITY }, enabled = mega == null, empty = mega == null && set.ability == null)
                SelectRow("Nature", { pick = FoePick.NATURE }) { colour ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) { SelectValue(set.nature.displayName, colour); NatureMarks(set.nature) }
                }
                SelectRow("SP", spRowText(set.sp), { pick = FoePick.POINTS }, empty = set.sp.total == 0)
            }
            SectionLabel("Moves", Modifier.padding(top = Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                view.moves.forEachIndexed { i, m ->
                    SelectRow(
                        "Move ${i + 1}", m?.name ?: "Add a move", { move = i; pick = FoePick.MOVE }, labelShown = false, empty = m == null,
                        leading = m?.let { { TypeIcon(it.type, nameOnLongPress = false) } }, leadingWidth = 16.dp,
                    )
                }
            }
            view.stoneNote?.let { NoteRow(it, tone = StatusTone.WARN) }
            if (changed) PixelButton(
                "Undo changes", { onSet(foe.key, null); touched = true; changed = false; original?.let { set = it } ?: run { waiting = true } }, Modifier.fillMaxWidth().padding(top = Spacing.lg), PixelButtonStyle.Secondary,
                spokenText = "Undo changes to $name's set",
            )
        }
    }

    when (pick) {
        FoePick.ITEM -> SetItemSheet(
            itemsForSlot(state.items, state.megaTypes.keys, view.stones, set.item), set.item, state.megaTypes, usage, { null }, state.notInChampionsItems, state.megaTypes.keys,
            { edit(set.copy(item = it)); close() }, close,
        )
        FoePick.ABILITY -> {
            val share = usage?.abilities.orEmpty().associate { it.first.id to it.second }
            ActionSheet("Ability", view.abilities.sortedByDescending { share[it.id] ?: 0.0 }.map { a -> choiceAction(a.name, a.id == set.ability, detail = a.desc.ifEmpty { null }) { edit(set.copy(ability = a.id)) } }, close)
        }
        FoePick.NATURE -> SetNatureSheet(
            set.nature, natureOrder(usage, roleOf(view.moves.filterNotNull(), form, usage, true), false), usage,
            { natureEffect(form.baseStats, legalSp(data, set.sp), it, state.rules.maxSpPerStat) }, { edit(set.copy(nature = it)); close() }, close,
        )
        FoePick.POINTS -> PixelBottomSheet(close, title = "Stat Points") {
            var stat by rememberSaveable { mutableStateOf(Stat.HP) }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    StatPointsTrailing(set.sp.total, state.rules.maxSpTotal, state.rules.maxSpPerStat)
                }
                SlotStatBlock(statRows(form, set.sp, set.nature.plus, set.nature.minus, state.rules.maxSpPerStat), set.sp, stat, { stat = it }) { s ->
                    SpSlider(
                        "${s.short} SP", set.sp[s], { edit(set.copy(sp = withSp(set.sp, s, it, state.rules.maxSpPerStat, state.rules.maxSpTotal))) },
                        max = state.rules.maxSpPerStat, compact = true, canRaise = set.sp.total < state.rules.maxSpTotal,
                    )
                }
            }
        }
        FoePick.MOVE -> SetMoveSheet(
            view.learnable, MovePickContext(form, battleAbility(set, form), view.stats?.atk ?: form.baseStats.atk, view.stats?.spa ?: form.baseStats.spa, view.moves, move, emptyList(), usage, data.typeChart),
            { edit(slotWithMove(set, move, it)); close() }, close, true, data,
        )
        null -> {}
    }
}
