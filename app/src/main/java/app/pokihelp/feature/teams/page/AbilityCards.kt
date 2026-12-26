package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.teams.valueInk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelIconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.SlotView
import app.pokihelp.feature.teams.brainui.ReasonLine
import java.util.IdentityHashMap

/** The pickers' numbers: the very row the "Most used" chips show, so a picker never shows another source's numbers. */
internal fun pickerUsage(used: Pair<MostUsed, String>?): SlotUsage? =
    used?.let { (m, source) -> SlotUsage(m.moves, m.abilities, m.items, m.natures, m.spreads, m.live, source, pairingGuessed = false) }

private val FLAG_WORDS = listOf("pulse", "punch", "bite", "slicing", "sound")
private val boostWords = IdentityHashMap<GameData, HashMap<Pair<String, String>, String?>>()

/**
 * What the moves an ability boosts have in common, in a word: a flag ("pulse"), "recoil", "contact", or their one shared type.
 * Null when they share none, or when it boosts no move.
 */
internal fun boostWord(abilityId: String, form: Species, data: GameData): String? = synchronized(boostWords) {
    boostWords.getOrPut(data) { HashMap() }.getOrPut(abilityId to form.id) {
        val hit = data.moves.filter { it.category != "Status" && AbilityEffects.powerMultiplier(abilityId, it, form) > 1.0 }
        when {
            hit.isEmpty() -> null
            else -> FLAG_WORDS.firstOrNull { f -> hit.all { it.has(f) } }
                ?: "recoil".takeIf { hit.all { it.recoil } }
                ?: "contact".takeIf { hit.all { it.has("contact") } }
                ?: hit.map { it.type }.distinct().singleOrNull()
        }
    }
}

/** "Mega Launcher boosts 3 of your 4 moves", or why it does not: null with no moves or when the ability boosts no move in the game. */
internal fun abilitySynergy(abilityId: String?, moves: List<Move>, form: Species, data: GameData): String? {
    if (abilityId == null || moves.isEmpty()) return null
    val name = data.abilitiesById[abilityId]?.name ?: abilityId
    if (data.moves.none { it.category != "Status" && AbilityEffects.powerMultiplier(abilityId, it, form) > 1.0 }) return null
    val n = moves.count { AbilityEffects.powerMultiplier(abilityId, it, form) > 1.0 }
    if (n > 0) return "$name boosts $n of your ${moves.size} moves"
    return boostWord(abilityId, form, data)?.let { "$name but no $it moves" } ?: "$name boosts none of your moves"
}

/** The most used listed ability, else the one that boosts the most of [moves] (at least one, no tie), else none. */
internal fun recommendedAbility(abilities: List<Ability>, usage: SlotUsage?, moves: List<Move>, form: Species): String? {
    val ids = abilities.mapTo(HashSet()) { it.id }
    usage?.abilities?.filter { it.first.id in ids }?.maxByOrNull { it.second }?.let { return it.first.id }
    val counts = abilities.associate { a -> a.id to moves.count { AbilityEffects.powerMultiplier(a.id, it, form) > 1.0 } }
    val best = counts.values.maxOrNull() ?: return null
    if (best < 1) return null
    return counts.entries.filter { it.value == best }.singleOrNull()?.key
}

/**
 * Whether an ability card shows its whole effect (A8): the selected and the recommended ones do; the others show one line (name,
 * share) until [opened] by their arrow.
 */
internal fun abilityDescShown(id: String, selected: String?, recommended: String?, opened: Set<String>): Boolean =
    id == selected || id == recommended || id in opened

/**
 * The base abilities as cards (spec 28). Each card is cream; the selected one wears the app's one selection look, the ink fill
 * with the corner notch (wave 3, item 9; never a gold fill), and the
 * recommended one a 4 dp gold edge and a small "Pick" badge. Only the selected and the recommended cards show their effect (A8);
 * the rest are one line (name and share) with an arrow that opens the effect in place. Under the list, what it does for these
 * moves. Foe sets ([own] false) show the cards without the tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilityCards(view: SlotView, form: Species, usage: SlotUsage?, moves: List<Move>, data: GameData, own: Boolean, onPick: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val slot = view.slot
    val best = remember(view.abilities, usage, moves, form) { recommendedAbility(view.abilities, usage, moves, form) }
    val share = remember(usage) { usage?.abilities.orEmpty().associate { it.first.id to it.second } }
    var opened by rememberSaveable(slot.speciesId) { mutableStateOf(emptyList<String>()) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        view.abilities.forEach { a ->
            val selected = slot.ability == a.id
            val recommended = a.id == best
            val full = abilityDescShown(a.id, slot.ability, best, opened.toSet())
            val canOpen = !selected && !recommended && (a.desc.isNotEmpty() || !a.champions)
            val pick = MaterialTheme.selection
            val ink = if (selected) pick.content else c.onSurface
            val quiet = if (selected) pick.content.copy(alpha = 0.8f) else c.onSurfaceVariant
            val card = Modifier.fillMaxWidth().background(if (selected) pick.fill else MaterialTheme.pokiColors.cardFill, PixelShapes.c4)
                .then(if (recommended) Modifier.recommendedEdge(c.primaryContainer) else Modifier)
                .selectedCard(false)
            Box {
            if (selected) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
            Row(
                card.semantics(mergeDescendants = true) { this.selected = selected }
                    .then(if (own) Modifier.selectable(selected, role = Role.RadioButton) { onPick(a.id) } else Modifier)
                    .heightIn(min = 48.dp).padding(start = if (recommended) 12.dp else 10.dp, end = if (canOpen) 0.dp else 10.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(a.name, style = t.body, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        if (recommended) PickBadge(ink = ink)
                    }
                    if (full && a.desc.isNotEmpty()) Text(a.desc, style = t.body, color = quiet)
                    if (full && !a.champions) NotInChampionsNote(quiet, text = "${a.name}: not in Champions yet")
                }
                share[a.id]?.let { s -> Text("${Math.round(s * 100)}%", style = t.numberMid, color = valueInk(onSelection = selected), maxLines = 1, softWrap = false) }
                if (canOpen) {
                    val open = a.id in opened
                    PixelIconButton(
                        if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide what ${a.name} does" else "What ${a.name} does",
                        { opened = if (open) opened - a.id else opened + a.id }, Modifier.expandState(open), boxed = false,
                    )
                }
            }
            }
        }
    }
    abilitySynergy(battleAbility(slot, form), moves, form, data)?.let { text ->
        ReasonLine(Reason("ability:synergy", text, tone = if ("boosts none" in text || " but no " in text) Tone.WARN else Tone.GOOD))
    }
}

