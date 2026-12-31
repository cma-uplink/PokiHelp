package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.afterHit
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.pro.live.charges
import kotlin.math.roundToInt

/*
 * Combos (preview plan 0.51.0): two of your own Pokémon that do together what neither does alone. Each is a rule with its real
 * conditions, and its line only claims what the calc shows: a foe of the Top N that is OHKO'd for sure with the combo and not without
 * it. A combo that changes no such result says nothing.
 */

/** The strongest combos come first. */
enum class ComboKind { BEAT_UP, WEAKNESS_POLICY, SELF_KO, STEELY_SPIRIT, RESIST_BERRY, HELPING_HAND, SAFE_SPREAD }

/**
 * [giver] makes the play and [taker] profits; [others]: who else it needs (the Trick Room setter beside a self-KO move). [half] and
 * [takerHalf]: the move, item or ability id each side brings. [first]: the giver has to move before the taker, at the same priority.
 * [wins]: how many of the Top N it turns.
 */
class Combo(
    val kind: ComboKind, val giver: Member, val taker: Member, val line: String, val half: String, val takerHalf: String?, val wins: Int,
    val first: Boolean = false, val others: List<Member> = emptyList(),
) {
    val members: List<Member> get() = listOf(giver, taker) + others
}

/** An engine may offer a combo half when players run it on at least this share of the Pokémon's sets, or when it turns [COMBO_MIN_WINS] foes. */
const val COMBO_MIN_SHARE = 0.05

/** A combo the calc shows turning this many of the Top N is offered however few play it (plan-first grading, 0.66.0). */
const val COMBO_MIN_WINS = 4

/** Its holder takes nothing from its partner's attacks. The calc knows the other immunities. */
private const val TELEPATHY = "telepathy"

/** Combo lines a pick or the game plan shows at most. */
internal const val PICK_COMBO_LINES = 1
internal const val PLAN_COMBO_LINES = 2

/** Every combo inside [ms], best kind first, then by how many foes it turns. Doubles only; empty below two Pokémon. */
fun combosOf(b: DefaultTeamBrain, ms: List<Member>): List<Combo> {
    if (!b.doubles || ms.size < 2) return emptyList()
    val out = ArrayList<Combo>()
    for (g in ms) {
        for (t in ms) if (g !== t) out += pairCombos(b, g, t, ms)
        selfKoCombo(b, g, ms)?.let { out += it }
    }
    return out.sortedWith(compareBy({ it.kind }, { -it.wins }))
}

/** The combos [g] plays for [t]; [team]: who else is there to help a Beat Up. */
internal fun pairCombos(b: DefaultTeamBrain, g: Member, t: Member, team: List<Member> = listOf(g, t)): List<Combo> =
    listOfNotNull(beatUpCombo(b, g, t, team), policyCombo(b, g, t), steelyCombo(b, g, t), berryCombo(b, g, t), helpingHandCombo(b, g, t), safeSpreadCombo(b, g, t))

/**
 * [ms][i]'s combo lines as pick reasons, [limit] at most. One is offered only when players run [ms][i]'s half on at least
 * [COMBO_MIN_SHARE] of its sets, or the user owns the partner with the other half.
 */
internal fun comboReasons(b: DefaultTeamBrain, ms: List<Member>, i: Int, limit: Int = PICK_COMBO_LINES): List<Reason> =
    combosOf(b, ms).filter { c -> ms[i] in c.members && offered(b, c, ms[i]) }.take(limit)
        .map { Reason("combo:${it.kind.name.lowercase()}:${it.giver.id}:${it.taker.id}", it.line, 0.0, Tone.GOOD) }

/** Whether an engine may offer [m] for [c]. */
internal fun offered(b: DefaultTeamBrain, c: Combo, m: Member): Boolean {
    val mine = if (m === c.giver) c.half else if (m === c.taker) c.takerHalf else null
    if (mine == null || c.wins >= COMBO_MIN_WINS || playersRun(b, m, mine)) return true
    val (other, half) = if (m === c.giver) c.taker to c.takerHalf else c.giver to c.half
    return half != null && b.context.owned.any { o -> o.speciesId == other.id && o.builds.any { half in it.slot.moves || half == it.slot.item || half == it.slot.ability } }
}

/** Players run the move, item or ability [id] on at least [COMBO_MIN_SHARE] of [m]'s sets. */
private fun playersRun(b: DefaultTeamBrain, m: Member, id: String): Boolean {
    val u = b.usageRowOf(m.slot) ?: return false
    val share = u.moves.firstOrNull { it.first.id == id }?.second ?: u.items.firstOrNull { it.first.id == id }?.second ?: u.abilities.firstOrNull { it.first.id == id }?.second
    return (share ?: 0.0) >= COMBO_MIN_SHARE
}

// --- The calc --------------------------------------------------------------------------------------------------------------------------

/** One attack that OHKOs a foe for sure; [text]: "Earthquake then OHKOs Heatran through its Shuca Berry". */
private class Ko(val move: Move, val foe: Member, val berry: String?, val onPartner: Double)

/** [t]'s attacks for these lines: ready on any turn, and not the one it faints from. */
private fun attacksOf(t: Member): List<Move> =
    t.damaging.filter { it.id !in FIRST_TURN_MOVES && it.id !in NEEDS_FOE_ATTACK && it.id !in RECHARGE_MOVES && it.id !in SELF_KO_MOVES }

private fun raised(a: Battler, by: Map<Stat, Int>): Battler =
    if (by.isEmpty()) a else a.copy(boosts = a.boosts + by.mapValues { (k, v) -> ((a.boosts[k] ?: 0) + v).coerceIn(-6, 6) })

/** Every roll KOs from full HP: no Focus Sash or Sturdy holds, and a resist Berry is counted. */
private fun sureKo(d: MoveDamage): Boolean = d.effectiveness > 0.0 && !d.holdsOn && d.min >= d.defenderHp

private fun hit(b: DefaultTeamBrain, a: Member, foe: Member, move: Move, raise: Map<Stat, Int> = emptyMap(), field: (Field) -> Field = { it }): MoveDamage? {
    val f = field(Field(doubles = true, weather = duelWeather(a, foe)))
    if (charges(move, f.weather, a.slot.item, a.ability)) return null
    return calcMoveDamage(raised(if (foe.ability == INTIMIDATE) a.attackerIntimidated else a.attacker, raise), foe.defender, move, f, b.data.typeChart)
}

/** The foes [t] OHKOs only with the help, one attack each: one that spares its partner [g] comes first, then the harder hit. */
private fun turned(b: DefaultTeamBrain, g: Member, t: Member, moves: List<Move>, raise: Map<Stat, Int> = emptyMap(), field: (Field) -> Field = { it }): List<Ko> {
    val spared = moves.associateWith { onPartner(b, t, g, it) }
    return b.threats.mapNotNull { foe ->
        if (moves.any { m -> hit(b, t, foe, m)?.let(::sureKo) == true }) return@mapNotNull null
        moves.mapNotNull { m -> hit(b, t, foe, m, raise, field)?.takeIf(::sureKo)?.let { m to it } }
            .minWithOrNull(compareBy({ spared.getValue(it.first) > 0.0 }, { -it.second.minPercent }))
            ?.let { (m, d) -> Ko(m, foe, d.effects.firstOrNull { it.id in RESIST_BERRIES }?.id, spared.getValue(m)) }
    }
}

/** The most [move] of [a] takes off its own partner [p], in percent; 0 for a move that doesn't reach it. */
private fun onPartner(b: DefaultTeamBrain, a: Member, p: Member, move: Move): Double {
    if (move.target != "allAdjacent" || p.ability == TELEPATHY) return 0.0
    return calcMoveDamage(a.attacker, p.defender, move, Field(doubles = true, weather = duelWeather(a, p)), b.data.typeChart).maxPercent
}

/** "Earthquake then OHKOs Heatran through its Shuca Berry, and 3 more of the top 20", with what the attack costs its own partner. */
private fun koLine(b: DefaultTeamBrain, t: Member, g: Member, kos: List<Ko>, then: String = " then"): String {
    val k = kos.first()
    val berry = k.berry?.let { " through its ${b.data.itemsById[it]?.name ?: it}" }.orEmpty()
    val more = if (kos.size > 1) " and ${kos.size - 1} more of the top ${b.threats.size}" else ""
    val cost = if (k.onPartner > 0.0) ". It also takes up to ${pct(k.onPartner)} off ${g.name}" else ""
    return "${k.move.name}${toHit(k.move, t)}$then OHKOs ${k.foe.name}$berry$more$cost"
}

private fun toHit(move: Move, m: Member): String = hitChance(move, m.ability).let { if (it < 1.0) " (${(it * 100).roundToInt()}% to hit)" else "" }
private fun pct(x: Double) = "${x.roundToInt().coerceAtLeast(1)}%"

// --- The rules -------------------------------------------------------------------------------------------------------------------------

/** Beat Up into a Justified partner: +1 Attack per healthy member that helps, [BEAT_UP_HITS] at most. Not when the hits would KO it. */
private fun beatUpCombo(b: DefaultTeamBrain, g: Member, t: Member, team: List<Member>): Combo? {
    val move = g.moves.firstOrNull { it.id == BEAT_UP } ?: return null
    if (t.ability != JUSTIFIED) return null
    // The two that aren't out may be any of the team: the strongest ones are the most it can cost.
    val rest = team.filter { it !== g && it !== t }.sortedByDescending { it.form.baseStats.atk }
    val n = minOf(BEAT_UP_HITS, rest.size + 2)
    val cost = beatUpHits(b.data, move, g, t, listOf(g, t) + rest, n).sumOf { it.max } * 100.0 / t.stats.hp
    if (cost >= 100.0) return null
    val kos = turned(b, g, t, attacksOf(t), mapOf(Stat.ATK to n)).ifEmpty { return null }
    val sash = if (t.slot.item == "focussash") ", so its Focus Sash no longer holds" else ""
    return Combo(ComboKind.BEAT_UP, g, t, "Beat Up from ${g.name} gives ${t.name} +$n Attack and costs it up to ${pct(cost)} HP$sash: ${koLine(b, t, g, kos)}",
        BEAT_UP, JUSTIFIED, kos.size, first = true)
}

/** A spread attack that is super effective on its partner sets off its Weakness Policy, when the partner lives through it. */
private fun policyCombo(b: DefaultTeamBrain, g: Member, t: Member): Combo? {
    if (t.slot.item != WEAKNESS_POLICY || t.ability == "contrary") return null
    val (move, cost) = g.damaging.mapNotNull { m ->
        if (onPartner(b, g, t, m) <= 0.0) return@mapNotNull null
        val d = calcMoveDamage(g.attacker, t.defender, m, Field(doubles = true, weather = duelWeather(g, t)), b.data.typeChart)
        // Its own ally: a hit that may KO it is no combo.
        if (d.effectiveness > 1.0 && (d.max < d.defenderHp || d.holdsOn)) m to d.maxPercent.coerceAtMost(99.0) else null
    }.minByOrNull { it.second } ?: return null
    val stages = policyStages(t.ability)[0]
    val kos = turned(b, g, t, attacksOf(t), mapOf(Stat.ATK to stages, Stat.SPA to stages)).ifEmpty { return null }
    return Combo(ComboKind.WEAKNESS_POLICY, g, t,
        "${move.name} from ${g.name} sets off ${t.name}'s Weakness Policy (+$stages Attack and Sp. Atk) and costs it up to ${pct(cost)} HP: ${koLine(b, t, g, kos)}",
        move.id, WEAKNESS_POLICY, kos.size, first = true)
}

/** Steely Spirit: the partner's Steel attacks do half as much again. */
private fun steelyCombo(b: DefaultTeamBrain, g: Member, t: Member): Combo? {
    if (g.ability != STEELY_SPIRIT) return null
    val steel = attacksOf(t).filter { AbilityEffects.typeAfterAbility(t.ability, it) == "Steel" }
    val kos = turned(b, g, t, steel) { it.copy(fieldAbilities = it.fieldAbilities + STEELY_SPIRIT) }.ifEmpty { return null }
    return Combo(ComboKind.STEELY_SPIRIT, g, t, "Steely Spirit from ${g.name} raises ${t.name}'s Steel attacks: ${koLine(b, t, g, kos, then = "")}", STEELY_SPIRIT, null, kos.size)
}

/** Helping Hand. A foe [t] OHKOs by itself needs none. */
private fun helpingHandCombo(b: DefaultTeamBrain, g: Member, t: Member): Combo? {
    if ("helpinghand" !in g.moveIds) return null
    val kos = turned(b, g, t, attacksOf(t)) { it.copy(helpingHand = true) }.ifEmpty { return null }
    return Combo(ComboKind.HELPING_HAND, g, t, "Helping Hand from ${g.name}: ${t.name}'s ${koLine(b, t, g, kos, then = "")}", "helpinghand", null, kos.size)
}

/**
 * A foe that lives through [t]'s attack only by its resist Berry: [g]'s Unnerve keeps it from eating it, or [g]'s Knock Off takes it
 * first (its damage counted). Read on each of the foe's common sets, so the line says how many hold the Berry.
 */
private fun berryCombo(b: DefaultTeamBrain, g: Member, t: Member): Combo? {
    val knock = g.moves.firstOrNull { it.id == KNOCK_OFF }
    if (g.ability != UNNERVE && knock == null || t.ability == UNNERVE) return null
    val moves = attacksOf(t).filter { it.id != KNOCK_OFF }
    val found = b.threats.flatMap { foe -> foe.foeSets.ifEmpty { listOf(FoeVariant(foe, 1.0, foe.slot.item)) } }.mapNotNull { v ->
        val foe = v.member
        val berry = v.itemId?.takeIf { it in RESIST_BERRIES } ?: return@mapNotNull null
        val bare = foe.defender.copy(item = null)
        val field = Field(doubles = true, weather = duelWeather(t, foe))
        val attacker = if (foe.ability == INTIMIDATE) t.attackerIntimidated else t.attacker
        fun with(m: Move, d: Battler) = calcMoveDamage(attacker, d, m, field, b.data.typeChart)
        val before = if (g.ability == UNNERVE) 0 else {
            val k = calcMoveDamage(if (foe.ability == INTIMIDATE) g.attackerIntimidated else g.attacker, foe.defender, knock!!, field, b.data.typeChart)
            // Blocked, or an item that can't be taken: no combo.
            if (k.effectiveness == 0.0 || afterHit(foe.defender, knock, g.ability).item != null) return@mapNotNull null
            k.min
        }
        moves.firstOrNull { m ->
            val held = with(m, foe.defender)
            held.effects.any { it.id == berry } && held.min + before < held.defenderHp && with(m, bare).let { it.min + before >= it.defenderHp }
        }?.let { Triple(v, berry, it) }
    }
    val (v, berry, move) = found.firstOrNull() ?: return null
    val held = "${b.data.itemsById[berry]?.name ?: berry}${if (v.member.foeSets.isEmpty() && v.share == 1.0) "" else " (${pct(v.usage * 100)} of sets)"}"
    val more = found.map { it.first.member.id }.distinct().size.let { if (it > 1) " and ${it - 1} more of the top ${b.threats.size}" else "" }
    val line = if (g.ability == UNNERVE) "Unnerve from ${g.name} stops Berries: ${t.name}'s ${move.name}${toHit(move, t)} OHKOs ${v.member.name} with $held$more"
    else "Knock Off from ${g.name} takes ${v.member.name}'s $held: ${t.name}'s ${move.name}${toHit(move, t)} then KOs it$more"
    return Combo(ComboKind.RESIST_BERRY, g, t, line, if (g.ability == UNNERVE) UNNERVE else KNOCK_OFF, null, found.size, first = g.ability != UNNERVE)
}

/** A spread attack that hits both foes and nothing of its own: Earthquake beside a Flying type, Levitate, Air Balloon or Telepathy. */
private fun safeSpreadCombo(b: DefaultTeamBrain, g: Member, t: Member): Combo? {
    for (move in attacksOf(g).filter { it.target == "allAdjacent" }.sortedByDescending { it.power }) {
        val type = AbilityEffects.typeAfterAbility(g.ability, move)
        val d = calcMoveDamage(g.attacker, t.defender, move, Field(doubles = true), b.data.typeChart)
        val why = when {
            t.ability == TELEPATHY && d.effectiveness > 0.0 -> b.data.abilitiesById[TELEPATHY]?.name ?: TELEPATHY
            d.effectiveness > 0.0 -> continue
            else -> d.hits.first().blockedBy?.let { id -> b.data.abilitiesById[id]?.name ?: b.data.itemsById[id]?.name?.let { "$it, until it pops" } }
                ?: t.types.firstOrNull { b.mult(type, listOf(it)) == 0.0 }?.let { "$it type" } ?: continue
        }
        val kos = b.threats.mapNotNull { foe -> hit(b, g, foe, move)?.takeIf(::sureKo)?.let { Ko(move, foe, null, 0.0) } }.ifEmpty { continue }
        return Combo(ComboKind.SAFE_SPREAD, g, t, "${t.name} takes nothing from ${g.name}'s ${move.name} ($why), which ${koLine(b, g, t, kos, then = "").removePrefix(move.name).trim()}",
            move.id, null, kos.size)
    }
    return null
}

/**
 * A self-KO move that opens a free turn for Trick Room: [g] faints on the turn its partner sets it (Trick Room always moves last), or
 * once it has set Trick Room itself, and the slow attacker comes in without taking a hit. Not when the blast would KO the setter.
 */
private fun selfKoCombo(b: DefaultTeamBrain, g: Member, ms: List<Member>): Combo? {
    val move = g.moves.firstOrNull { it.id in SELF_KO_MOVES } ?: return null
    fun beaten(m: Member) = m.cellsOn(ms, true, true).count(::beats)
    val setters = if (Role.TRICK_ROOM in g.roles) listOf(g) else ms.filter { Role.TRICK_ROOM in it.roles }
    for (setter in setters) {
        val cost = if (setter === g || move.category == "Status") 0.0 else onPartner(b, g, setter, move)
        if (cost >= 100.0) continue
        val user = ms.filter { it !== g && it !== setter && !it.support && it.slow }.maxByOrNull(::beaten) ?: continue
        val wins = beaten(user).takeIf { it > 0 } ?: continue
        val does = when (move.id) {
            "memento" -> " lowers a foe's Attack and Sp. Atk by 2"
            "healingwish" -> ""
            "finalgambit" -> " takes ${g.stats.hp} HP off a foe"
            else -> " hits both foes"
        }
        val when_ = if (setter === g) "once Trick Room is up" else "as ${setter.name} sets Trick Room"
        val hurt = if (cost > 0.0) " and costs ${setter.name} up to ${pct(cost)} HP" else ""
        val full = if (move.id == "healingwish") " at full HP" else ""
        return Combo(ComboKind.SELF_KO, g, user,
            "${move.name} from ${g.name}$does $when_$hurt: ${user.name} then comes in$full without taking a hit and beats $wins of the top ${b.threats.size} under it",
            move.id, null, wins, others = listOf(setter).filter { it !== g })
    }
    return null
}
