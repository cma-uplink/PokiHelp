package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.battleAbility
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
 * The slot editor's ability part (wave 4): the species' abilities as one-tap chips with the chosen one's effect and share under
 * them ([AbilityChooser]; a select row and sheet when they don't fit one row), the recommended one starred, then what it does for
 * these moves (the synergy line, a mechanics note the editor keeps). Foe sets ([own] false) show the chosen ability without the tap.
 */
@Composable
internal fun AbilityPart(view: SlotView, form: Species, usage: SlotUsage?, moves: List<Move>, data: GameData, own: Boolean, onPick: (String) -> Unit) {
    val slot = view.slot
    val best = remember(view.abilities, usage, moves, form) { recommendedAbility(view.abilities, usage, moves, form) }
    val share = remember(usage) { usage?.abilities.orEmpty().associate { it.first.id to it.second } }
    AbilityChooser(view.abilities, slot.ability, share, best, if (own) onPick else null)
    abilitySynergy(battleAbility(slot, form), moves, form, data)?.let { text ->
        ReasonLine(Reason("ability:synergy", text, tone = if ("boosts none" in text || " but no " in text) Tone.WARN else Tone.GOOD))
    }
}
