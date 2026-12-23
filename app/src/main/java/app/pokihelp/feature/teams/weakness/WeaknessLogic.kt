package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.ThreatHit
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.slotWithMove
import java.util.Locale

/** "×0", "×¼", "×½", "×1", "×2", "×4"; anything else (Dry Skin's 1.25) as a plain number. */
fun timesText(m: Double): String = "×" + when (m) {
    0.0 -> "0"; 0.25 -> "¼"; 0.5 -> "½"; 1.0 -> "1"; 2.0 -> "2"; 4.0 -> "4"
    else -> String.format(Locale.ROOT, "%.2f", m).trimEnd('0').trimEnd('.')
}

/** "×4 Weak", "Neutral", "×½ Resists", "Immune", then " (Levitate)" when the ability changed it. */
fun exposureWords(e: MemberExposure): String {
    val word = when {
        e.multiplier == 0.0 -> "Immune"
        e.multiplier < 1.0 -> "${timesText(e.multiplier)} Resists"
        e.multiplier == 1.0 -> "Neutral"
        else -> "${timesText(e.multiplier)} Weak"
    }
    return word + (e.byAbility?.let { " ($it)" } ?: "")
}

fun exposureTone(m: Double): StatusTone = when {
    m > 1.0 -> StatusTone.BAD
    m == 1.0 -> StatusTone.NEUTRAL
    else -> StatusTone.GOOD
}

/** "Heatran, takes 4 times damage, weak"; "Rotom-Wash, takes no damage, immune, Levitate". */
fun exposureSpoken(name: String, e: MemberExposure): String {
    val m = e.multiplier
    val takes = when (m) {
        0.0 -> "takes no damage"; 0.25 -> "takes a quarter damage"; 0.5 -> "takes half damage"; 1.0 -> "takes normal damage"
        else -> "takes ${timesText(m).drop(1)} times damage"
    }
    val word = when { m == 0.0 -> "immune"; m < 1.0 -> "resists"; m == 1.0 -> "neutral"; else -> "weak" }
    return listOfNotNull(name, takes, word, e.byAbility).joinToString(", ")
}

/** The chips: the team's weak types, plus [extra] (the route's type and the open one) when missing, each once. */
fun chipTypes(detail: WeaknessDetail, vararg extra: String): List<String> = (detail.teamWeakTypes + extra).distinct()

/** The member the type hurts most (earliest on a tie), for "Swap in" on a full team; null when nobody is filled. */
fun mostExposed(members: List<MemberExposure>): Int? = members.maxWithOrNull(compareBy<MemberExposure> { it.multiplier }.thenByDescending { it.slot })?.slot

/** "84.0–100.0%": the brain's damage range for one member; its KO words come from the brain's [ThreatHit.text]. */
fun hitRange(hit: ThreatHit): String = formatRange(hit.minPercent, hit.maxPercent)

/** A fix turned into the new team and the snackbar text. */
data class Applied(val team: Team, val message: String)

/**
 * [fix] applied to [team], or null when it no longer fits: the slot changed, a Pokémon with the same number is already on
 * the team (Species Clause), another member holds the item (Item Clause), the move or ability is already there or not
 * the species' own. A second tap on a stale row is then a no-op instead of a broken team.
 */
fun applyFix(data: GameData, team: Team, fix: Fix): Applied? {
    val slots = team.slots
    fun name(i: Int) = slots.getOrNull(i)?.speciesId?.let { displayName(data, it) }
    fun with(i: Int, slot: TeamSlot) = team.copy(slots = slots.mapIndexed { j, s -> if (j == i) slot else s })
    fun heldElsewhere(i: Int, item: String) = slots.withIndex().any { (j, s) -> j != i && s.item == item }
    return when (fix) {
        is Fix.AddPokemon -> {
            val incoming = fix.suggestion.candidate.slot
            val sp = incoming.speciesId?.let(data.speciesById::get) ?: return null
            val i = fix.replaceSlot ?: slots.indexOfFirst { it.speciesId == null }.takeIf { it >= 0 } ?: return null
            if (i !in slots.indices) return null
            if (slots.withIndex().any { (j, s) -> j != i && s.speciesId?.let(data.speciesById::get)?.num == sp.num }) return null
            val slot = incoming.copy(
                item = incoming.item?.takeUnless { heldElsewhere(i, it) },
                moves = List(MOVES_PER_SLOT) { incoming.moves.getOrNull(it) },
            )
            Applied(with(i, slot), name(i)?.let { "Swapped $it for ${displayName(sp)}" } ?: "Added ${displayName(sp)}")
        }
        is Fix.SetItem -> {
            val s = slots.getOrNull(fix.slot)?.takeIf { it.speciesId != null && it.item != fix.itemId } ?: return null
            val item = data.itemsById[fix.itemId] ?: return null
            if (heldElsewhere(fix.slot, fix.itemId)) return null
            Applied(with(fix.slot, s.copy(item = fix.itemId)), "Gave ${item.name} to ${name(fix.slot)}")
        }
        is Fix.AddMove -> {
            val s = slots.getOrNull(fix.slot) ?: return null
            val sp = s.speciesId?.let(data.speciesById::get)?.takeIf { fix.moveId in it.learnset } ?: return null
            val move = data.movesById[fix.moveId]?.takeIf { it.id !in s.moves } ?: return null
            val index = fix.replaceIndex ?: s.moves.indexOfFirst { it == null }.takeIf { it >= 0 } ?: return null
            if (index !in 0 until MOVES_PER_SLOT || index in s.keep) return null // a kept place since the fix was made: stale
            Applied(with(fix.slot, slotWithMove(s, index, move.id)), "Taught ${move.name} to ${displayName(sp)}")
        }
        is Fix.SetAbility -> {
            val s = slots.getOrNull(fix.slot)?.takeIf { it.ability != fix.abilityId } ?: return null
            val sp = s.speciesId?.let(data.speciesById::get)?.takeIf { fix.abilityId in abilityIds(it) } ?: return null
            val ability = data.abilitiesById[fix.abilityId]?.name ?: fix.abilityId
            Applied(with(fix.slot, s.copy(ability = fix.abilityId)), "${displayName(sp)} now has $ability")
        }
        is Fix.OpenWeakness, is Fix.OpenCounters -> null
    }
}

/** The tag on the Threats card: "Sample" only when the threats truly are sample (or unknown), else the real source's short name. */
fun threatsTagLabel(t: BrainThreats?): String = if (t == null || t.isSample) "Sample" else t.short

/** What the weakness screen shows. */
sealed interface WeaknessUi {
    data object Loading : WeaknessUi
    data class Problem(val title: String, val body: String) : WeaknessUi
    /** [hasMeta]: false when no sample teams could be read; the threats card then says so. */
    data class Ready(val team: Team, val detail: WeaknessDetail, val chips: List<String>, val hasMeta: Boolean, val threats: BrainThreats? = null) : WeaknessUi
}

/** Spec 7.3 edge cases, in order; null means "analyse [type] for [team]". */
fun weaknessProblem(team: Team?, storeError: Boolean, type: String?): WeaknessUi.Problem? = when {
    team == null && storeError -> WeaknessUi.Problem("Couldn't read your teams", "Try again in a moment.")
    team == null -> WeaknessUi.Problem("Team not found", "It may have been deleted.")
    type == null -> WeaknessUi.Problem("Unknown type", "This type isn't in the game.")
    team.slots.none { it.speciesId != null } -> WeaknessUi.Problem("No Pokémon yet", "Add Pokémon to your team first.")
    else -> null
}
