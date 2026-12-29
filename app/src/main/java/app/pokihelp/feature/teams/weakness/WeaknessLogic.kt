package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.ThreatHit
import app.pokihelp.core.domain.brain.ThreatUse
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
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
            if (battleSpecies(data, s)?.isMega == true) return null // its Mega Stone is not a free item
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

/** Whether [now] still has what [fix], worked out for the team [seen], replaces: the same Pokémon in the slot, and the same move in its place. */
fun stillFits(fix: Fix, seen: Team, now: Team): Boolean {
    fun same(i: Int?) = i == null || seen.slots.getOrNull(i)?.speciesId == now.slots.getOrNull(i)?.speciesId
    return when (fix) {
        is Fix.AddPokemon -> same(fix.replaceSlot)
        is Fix.SetItem -> same(fix.slot) && seen.slots.getOrNull(fix.slot)?.item == now.slots.getOrNull(fix.slot)?.item
        is Fix.AddMove -> same(fix.slot) && (fix.replaceIndex?.let { m -> seen.slots.getOrNull(fix.slot)?.moves?.getOrNull(m) == now.slots.getOrNull(fix.slot)?.moves?.getOrNull(m) } ?: true)
        is Fix.SetAbility -> same(fix.slot) && seen.slots.getOrNull(fix.slot)?.ability == now.slots.getOrNull(fix.slot)?.ability
        is Fix.OpenWeakness, is Fix.OpenCounters -> false
    }
}

/**
 * [now] with what the change from [before] to [after] did taken back: only the parts of a slot that still are as the change left them, so
 * anything edited since stays. A Pokémon that was swapped in and replaced again since is left alone.
 */
fun undoChange(now: Team, before: Team, after: Team): Team = now.copy(slots = now.slots.mapIndexed { i, s ->
    val old = before.slots.getOrNull(i) ?: return@mapIndexed s
    val new = after.slots.getOrNull(i) ?: return@mapIndexed s
    if (old == new) return@mapIndexed s
    if (old.speciesId != new.speciesId) return@mapIndexed if (s == new) old else s
    if (s.speciesId != new.speciesId) return@mapIndexed s
    fun <T> back(read: (TeamSlot) -> T): T = if (read(old) != read(new) && read(s) == read(new)) read(old) else read(s)
    s.copy(
        ability = back { it.ability }, item = back { it.item }, nature = back { it.nature }, sp = back { it.sp }, keep = back { it.keep },
        locks = back { it.locks },
        moves = s.moves.indices.map { m -> back { it.moves.getOrNull(m) } },
    )
})

/** The members of one row: the word they share, and them. */
data class ExposureGroup(val word: String, val tone: StatusTone, val members: List<MemberExposure>)

/** Weak, Neutral, Resists, in this order; a row without members is not drawn. */
fun exposureGroups(members: List<MemberExposure>): List<ExposureGroup> = listOf(
    ExposureGroup("Weak", StatusTone.BAD, members.filter { it.multiplier > 1.0 }),
    ExposureGroup("Neutral", StatusTone.NEUTRAL, members.filter { it.multiplier == 1.0 }),
    ExposureGroup("Resists", StatusTone.GOOD, members.filter { it.multiplier < 1.0 }),
).filter { it.members.isNotEmpty() }

/**
 * One fix as its row shows it: whose ([speciesId]), what goes ([old]) and what comes ([new]). [fix] null: nothing to do, the team has it
 * already and [note] says so. [notOwned]: a swap for a Pokémon the player does not have.
 */
data class FixLine(
    val speciesId: String?, val name: String, val old: String?, val new: String?, val fix: Fix?, val button: String, val spoken: String,
    val reasons: List<Reason> = emptyList(), val note: String? = null, val notOwned: Boolean = false,
)

/** The three groups, from the smallest change to the biggest. */
data class FixLines(val berries: List<FixLine>, val moves: List<FixLine>, val swaps: List<FixLine>) {
    val isEmpty: Boolean get() = berries.isEmpty() && moves.isEmpty() && swaps.isEmpty()
    val all: List<FixLine> get() = berries + moves + swaps
}

/** The moves Grassy Terrain halves. */
private val HALVED_BY_GRASS = setOf("earthquake", "bulldoze", "magnitude")

/** The member whose terrain already softens [type]: Grassy Terrain against Earthquake and Bulldoze, Misty Terrain against Dragon moves. */
fun terrainLine(data: GameData, team: Team, detail: WeaknessDetail): FixLine? {
    fun holder(ability: String, move: String) = team.slots.firstOrNull { it.speciesId != null && (it.ability == ability || move in it.moves) }
    val (slot, name, what) = when (detail.type) {
        "Ground" -> {
            val halved = detail.threats.map { it.moveId }.filter { it in HALVED_BY_GRASS }.distinct().ifEmpty { return null }
            Triple(holder("grassysurge", "grassyterrain"), "Grassy Terrain", halved.joinToString(" and ") { data.movesById[it]?.name ?: it })
        }
        "Dragon" -> Triple(holder("mistysurge", "mistyterrain"), "Misty Terrain", "Dragon moves")
        else -> return null
    }
    return slot?.let { FixLine(it.speciesId, name, null, null, null, "", "$name, halves $what, you have it", note = "Halves $what, you have it") }
}

/** The fixes of [detail] as rows; a full team swaps out its most exposed member for a Pokémon that resists. Nobody in the slots [stay] is swapped out. */
fun fixLines(data: GameData, team: Team, detail: WeaknessDetail, stay: Set<Int> = emptySet()): FixLines {
    val slots = team.slots
    val f = detail.fixes
    val why = Reason("weakness:${detail.type}", "Takes ${detail.type} hits well")
    fun name(id: String?) = id?.let { displayName(data, it) }.orEmpty()
    val berries = f.berries.mapNotNull { (i, item) ->
        val s = slots.getOrNull(i)?.takeIf { it.speciesId != null } ?: return@mapNotNull null
        val new = data.itemsById[item.itemId]?.name ?: item.itemId
        val old = s.item?.let { data.itemsById[it]?.name ?: it } ?: "No item"
        FixLine(s.speciesId, name(s.speciesId), old, new, Fix.SetItem(i, item.itemId, item.reasons.firstOrNull() ?: why), "Use", "Give $new to ${name(s.speciesId)}", item.reasons)
    }
    val moves = (f.moves + f.abilities).mapNotNull { fix ->
        val i = when (fix) { is Fix.AddMove -> fix.slot; is Fix.SetAbility -> fix.slot; else -> return@mapNotNull null }
        val s = slots.getOrNull(i)?.takeIf { it.speciesId != null } ?: return@mapNotNull null
        val (old, new) = if (fix is Fix.AddMove) (fix.replaceIndex?.let(s.moves::getOrNull)?.let { data.movesById[it]?.name ?: it } ?: "Empty place") to (data.movesById[fix.moveId]?.name ?: fix.moveId)
        else (s.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability") to (fix as Fix.SetAbility).abilityId.let { data.abilitiesById[it]?.name ?: it }
        FixLine(s.speciesId, name(s.speciesId), old, new, fix, "Use", "Use $new on ${name(s.speciesId)}", listOf(fix.reason))
    }
    val free = slots.any { it.speciesId == null }
    val out = if (free) null else mostExposed(detail.members.filter { it.slot !in stay })
    val resisters = if (free || out != null) f.resisters.map { it to out } else emptyList()
    val swaps = (f.swaps.filter { it.outSlot !in stay }.map { it.incoming to it.outSlot as Int? } + resisters).distinctBy { it.first.candidate.speciesId }.map { (s, slot) ->
        val new = name(s.candidate.speciesId)
        val old = slot?.let { name(slots.getOrNull(it)?.speciesId) }
        FixLine(
            s.candidate.speciesId, new, old ?: "Free place", new, Fix.AddPokemon(s, slot, s.reasons.firstOrNull() ?: why), if (old == null) "Add" else "Swap in",
            if (old == null) "Add $new" else "Swap $new in for $old", s.reasons, notOwned = !s.candidate.owned,
        )
    }
    return FixLines(berries, listOfNotNull(terrainLine(data, team, detail)) + moves, swaps)
}

/** How often [use]'s Pokémon runs its move, from [format]; null when that is not known. */
fun carryShare(use: ThreatUse, format: UsageFormat?): Double? =
    format?.pokemon?.firstOrNull { it.id == use.threat.speciesId }?.moves?.firstOrNull { it.id == use.moveId }?.p

/** The tag on the Threats card: "Sample" only when the threats truly are sample (or unknown), else the real source's short name. */
fun threatsTagLabel(t: BrainThreats?): String = if (t == null || t.isSample) "Sample" else t.short

/** What the weakness screen shows. */
sealed interface WeaknessUi {
    data object Loading : WeaknessUi
    /** An old link: the team or the type is not there. */
    data object NotFound : WeaknessUi
    data class Problem(val title: String, val body: String) : WeaknessUi
    /** [hasMeta]: false when no sample teams could be read; the threats card then says so. */
    data class Ready(val team: Team, val detail: WeaknessDetail, val chips: List<String>, val hasMeta: Boolean, val threats: BrainThreats? = null) : WeaknessUi
}

/** Spec 7.3 edge cases, in order; null means "analyse [type] for [team]". */
fun weaknessProblem(team: Team?, storeError: Boolean, type: String?): WeaknessUi? = when {
    team == null && storeError -> WeaknessUi.Problem("Couldn't read your teams", "Try again in a moment.")
    team == null || type == null -> WeaknessUi.NotFound
    team.slots.none { it.speciesId != null } -> WeaknessUi.Problem("No Pokémon yet", "Add Pokémon to your team first.")
    else -> null
}
