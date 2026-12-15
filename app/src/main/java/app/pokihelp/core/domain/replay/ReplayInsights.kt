package app.pokihelp.core.domain.replay

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.SetInference
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.topGuess
import kotlin.math.roundToInt

/** One opposing Pokémon on the "Their sets" tab. [belief]: null when it wasn't brought or the data doesn't know it. */
data class TheirSet(val mon: ReplayMon, val belief: Belief?, val rest: List<String>)

/**
 * "Likely rest" for the side that isn't [ReplayReview.mySide] (spec 6.9): each brought Pokémon's prior updated with what the
 * log showed (moves, item, ability, Mega, Item Clause, one Mega per team). With [team] linked, speed facts against my
 * builds are added as `Order` observations; damage never is (neither side's Stat Points are in the log).
 */
fun theirSets(review: ReplayReview, inference: SetInference, data: GameData, team: Team?): List<TheirSet> {
    val my = review.mySide ?: return emptyList()
    val theirs = review.mons.withIndex().filter { it.value.side != my }.sortedByDescending { it.value.brought }
    val brought = theirs.filter { it.value.brought }.map { it.value }
    return theirs.map { (index, mon) ->
        val sp = mon.speciesId?.takeIf { mon.brought && it in data.speciesById } ?: return@map TheirSet(mon, null, emptyList())
        val obs = buildList {
            mon.megaForm?.let { add(Observation.MegaEvolved(it)) }
            mon.item?.let { add(Observation.ItemSeen(it)) }
            mon.ability?.let { add(Observation.AbilitySeen(it)) }
            mon.moves.forEach { add(Observation.MoveSeen(it)) }
            brought.filter { it !== mon }.forEach { other ->
                other.item?.let { add(Observation.ItemTaken(it)) }
                if (other.megaForm != null && mon.megaForm == null) add(Observation.MegaElsewhere)
            }
            if (team != null) review.orders.filter { it.theirs == index }.forEach { o ->
                val slot = slotFor(team, review.mons[o.mine], data) ?: return@forEach
                val mine = MyMon(slot, o.my.mega, o.my.hpPercent.roundToInt().coerceIn(1, 100), 100, o.my.stage, o.my.paralyzed, itemGone = o.my.itemGone)
                add(Observation.Order(mine, o.myMoveId, o.theirMoveId, o.theyFirst, o.field, o.state))
            }
        }
        val belief = obs.fold(inference.prior(sp)) { b, ob -> inference.update(b, ob) }
        TheirSet(mon, belief, restLines(belief, mon, data))
    }
}

/** The linked team's slot for my replay Pokémon: same species, else same species line. */
internal fun slotFor(team: Team, mon: ReplayMon, data: GameData): TeamSlot? {
    val id = mon.speciesId ?: return null
    val base = data.speciesById[id]?.baseSpecies
    return team.slots.firstOrNull { it.speciesId == id } ?: team.slots.firstOrNull { s -> s.speciesId != null && data.speciesById[s.speciesId]?.baseSpecies == base }
}

/** Plain lines for what the log didn't show, from the belief: item, ability, moves, then the most likely build. */
fun restLines(b: Belief, mon: ReplayMon, data: GameData): List<String> = buildList {
    fun pc(p: Double) = "${(p * 100).roundToInt()}%"
    if (b.noUsage) add("No usage data: only what was seen.")
    if (mon.item == null) b.itemShares().take(3).takeIf { it.isNotEmpty() }?.let { s ->
        add("Item: " + s.joinToString(", ") { "${it.value?.let { id -> data.itemsById[id]?.name } ?: "No item or other"} ${pc(it.p)}" })
    }
    if (mon.ability == null && mon.megaForm == null) b.abilityShares().take(2).takeIf { it.isNotEmpty() }?.let { s ->
        add("Ability: " + s.joinToString(", ") { "${data.abilitiesById[it.value]?.name ?: it.value} ${pc(it.p)}" })
    }
    val unseen = b.moves.filter { !it.revealed && it.moveId !in mon.moves }.sortedByDescending { it.p }.take(minOf(3, 4 - mon.moves.size))
    if (unseen.isNotEmpty()) add("Moves: " + unseen.joinToString(", ") { "${data.movesById[it.moveId]?.name ?: it.moveId} ${pc(it.p)}" })
    val top = b.topGuess()
    val p = b.sets.filter { it.value == top }.sumOf { it.p }
    val sp = top.sp
    add("Most likely build (${pc(p)}): ${top.nature.displayName} ${sp.hp}/${sp.atk}/${sp.def}/${sp.spa}/${sp.spd}/${sp.spe}" + if (top.synthetic) ", a guessed spread" else "")
}

/**
 * The match log entry for [review] from the user's side (spec 8.7): source REPLAY, preview, brought and leads from the log,
 * the result from `|win|`, the opposing reveals and the user's rating after the battle when the log has it. Null when the
 * side isn't picked or the replay has no result. The opponent's name is left blank: the user may type it. The time is the
 * battle's first `|t:|`, else the upload time, else [now] (never 1970, which would sink it to the bottom of the log).
 */
fun replayMatchRecord(review: ReplayReview, id: String, team: Team?, now: Long = System.currentTimeMillis()): MatchRecord? {
    val my = review.mySide ?: return null
    val result = when {
        review.tie -> MatchResult.TIE
        review.winner == null -> return null
        review.winner == my -> MatchResult.WIN
        else -> MatchResult.LOSS
    }
    fun ids(side: Int, keep: (ReplayMon) -> Boolean) = review.mons.filter { it.side == side && keep(it) }.mapNotNull { it.speciesId }
    val opp = 1 - my
    return MatchRecord(
        id = id, at = (review.startedAt.takeIf { it > 0 } ?: review.uploadedAt.takeIf { it > 0 })?.let { it * 1000 } ?: now, format = if (review.doubles) BattleFormat.DOUBLES else BattleFormat.SINGLES, result = result,
        teamId = team?.id, teamName = team?.name.orEmpty(), teamHash = team?.let { teamHash(it.slots) }.orEmpty(),
        myBrought = ids(my) { it.brought }, myLeads = ids(my) { it.led },
        oppPreview = ids(opp) { true }.take(6), oppBrought = ids(opp) { it.brought }, oppLeads = ids(opp) { it.led },
        reveals = review.mons.filter { it.side == opp && it.brought && it.speciesId != null }
            .map { Reveal(it.speciesId!!, it.item, it.ability, it.moves) },
        rating = review.ratingsAfter.getOrNull(my), source = MatchSource.REPLAY, replayId = review.id,
    )
}
