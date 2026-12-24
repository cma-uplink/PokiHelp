package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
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
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.valueInk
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
 * The base abilities as cards (spec 28): name, a small "Recommended" check tag on the pick, its effect, its share, and under the list what it
 * does for these moves. Foe sets ([own] false) show the cards without the tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilityCards(view: SlotView, form: Species, usage: SlotUsage?, moves: List<Move>, data: GameData, own: Boolean, onPick: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val slot = view.slot
    val best = remember(view.abilities, usage, moves, form) { recommendedAbility(view.abilities, usage, moves, form) }
    val share = remember(usage) { usage?.abilities.orEmpty().associate { it.first.id to it.second } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        view.abilities.forEach { a ->
            PickRow(
                slot.ability == a.id, { onPick(a.id) }, enabled = own, role = Role.RadioButton,
                trailing = share[a.id]?.let { s -> { Text("${Math.round(s * 100)}%", style = t.numberMid, color = valueInk(onGold = slot.ability == a.id)) } },
            ) { muted ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(a.name, style = t.body, fontWeight = FontWeight.SemiBold)
                    if (a.id == best) RecommendedTag(if (slot.ability == a.id) muted else MaterialTheme.pokiColors.success)
                }
                if (a.desc.isNotEmpty()) Text(a.desc, style = t.body, color = muted)
                if (!a.champions) NotInChampionsNote(muted, text = "${a.name}: not in Champions yet")
            }
        }
    }
    abilitySynergy(battleAbility(slot, form), moves, form, data)?.let { text ->
        ReasonLine(Reason("ability:synergy", text, tone = if ("boosts none" in text || " but no " in text) Tone.WARN else Tone.GOOD))
    }
}

/** The pick's mark: a small check and the word in one ink, no box, so it never competes with a selected row's gold. */
@Composable
private fun RecommendedTag(ink: Color) = Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(PixelIcons.check, null, size = 16.dp, tint = ink)
    Text("Recommended", style = MaterialTheme.pokiType.caption, color = ink)
}
