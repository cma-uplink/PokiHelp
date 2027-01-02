package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.applyStage
import app.pokihelp.core.domain.damage.calcMoveDamage
import java.util.Optional

/*
 * Hand-ups (plan-first grading, 0.66.0): what a teammate does to raise a Pokémon on purpose. Bulldoze into a Weakness Policy, Beat Up into
 * Justified, Charm on a Contrary Mega Staraptor. The scorer fights the raised Pokémon's duels again and counts a win it only gets that way as
 * half an answer: it takes a turn, and a Taunt or a knockout stops it.
 */

/**
 * What a Pokémon fights with once it was helped, as a cache key: stat stages, one place per stat in [STAGED] order, and (fun techs, 0.80.0)
 * another [ability] (Skill Swap, Simple Beam), the [hits] its Rage Fist counts, or attacks that always crit ([crits]: Dragon Cheer).
 */
internal class Stages(private val by: IntArray, val ability: String? = null, val hits: Int = 0, val crits: Boolean = false) {
    private val hash = ((by.contentHashCode() * 31 + ability.hashCode()) * 31 + hits) * 31 + crits.hashCode()
    val map: Map<Stat, Int> by lazy(LazyThreadSafetyMode.PUBLICATION) { STAGED.indices.filter { by[it] != 0 }.associate { STAGED[it] to by[it] } }
    fun of(stat: Stat): Int = by[STAGED.indexOf(stat)]
    /** These with [others] on top, within the game's limits. */
    operator fun plus(others: Map<Stat, Int>): Map<Stat, Int> = (map.keys + others.keys).associateWith { ((map[it] ?: 0) + (others[it] ?: 0)).coerceIn(-6, 6) }
    override fun hashCode() = hash
    override fun equals(other: Any?) = this === other || other is Stages && other.hash == hash && other.by.contentEquals(by) && other.ability == ability && other.hits == hits && other.crits == crits
}

/**
 * [giver]'s [move] leaves [stages] on [taker] and costs it [cost] of its HP at the mean roll. [giver] is [taker] when its own move does it.
 * [third]: who else the plan needs, and its move (Simple Beam on Dondozo before Tatsugiri comes in).
 */
internal class HandUp(val giver: Member, val taker: Member, val move: Move, val stages: Stages, val cost: Double, val third: Pair<Member, Move>? = null) {
    val own: Boolean get() = giver === taker
    /** [handUpText] says it all: no list of stages behind it. */
    val said: Boolean get() = third != null || move.id in setOf(SPEED_SWAP, AFTER_YOU, SKILL_SWAP, DECORATE, DRAGON_CHEER) || stages.hits > 0
}

/** A hand-up that takes more of its taker's HP than this is no plan. */
internal const val HAND_UP_MAX_COST = 0.6

/** A raise that costs its taker more HP than this wins no duel for sure: it is told, never counted. */
internal const val HAND_UP_FAIR = 0.35

/** What a duel counts as when it is only won with a hand-up, or by a trade. */
internal const val PLAN_ANSWER = 0.5

internal const val FINAL_GAMBIT = "finalgambit"

private const val CONTRARY = "contrary"
private const val ANGER_POINT = "angerpoint"

/** Abilities that take a type's attack for nothing and are raised by it; and the ones a hit of a type raises. */
private val DRAWS: Map<String, Pair<String, Stat>> = mapOf(
    "lightningrod" to ("Electric" to Stat.SPA), "stormdrain" to ("Water" to Stat.SPA), "motordrive" to ("Electric" to Stat.SPE), "sapsipper" to ("Grass" to Stat.ATK),
)
private val HIT_RAISES: Map<String, Triple<Set<String>, Stat, Int>> = mapOf(
    JUSTIFIED to Triple(setOf("Dark"), Stat.ATK, 1), "rattled" to Triple(setOf("Dark", "Bug", "Ghost"), Stat.SPE, 1),
)
private val DROP_TAKERS = setOf(CONTRARY, "defiant", "competitive")

/** Targets a move can have that let it be aimed at the user's own partner. */
private val AT_PARTNER = setOf("normal", "any", "allAdjacent")
internal fun reachesPartner(move: Move): Boolean = move.target in AT_PARTNER

/** Whether anything a teammate does can raise [m]: most Pokémon stop here. */
internal val Member.raisable: Boolean
    get() = slot.item == WEAKNESS_POLICY || RAGE_FIST in moveIds || ability in DROP_TAKERS || ability in HIT_RAISES || ability in DRAWS || ability == ANGER_POINT

internal const val RAGE_FIST = "ragefist"
internal const val SPEED_SWAP = "speedswap"
internal const val AFTER_YOU = "afteryou"
internal const val SKILL_SWAP = "skillswap"
internal const val SIMPLE_BEAM = "simplebeam"
internal const val DECORATE = "decorate"
internal const val DRAGON_CHEER = "dragoncheer"
private val DOUBLE_ATTACK = setOf("purepower", "hugepower")

/** Whether its own moves help any partner that wants it, whatever that partner's ability: a faster turn, a doubled Attack, +2 in both attacks. */
internal val Member.lends: Boolean
    get() = SPEED_SWAP in moveIds || AFTER_YOU in moveIds || DECORATE in moveIds || DRAGON_CHEER in moveIds || SKILL_SWAP in moveIds && ability in DOUBLE_ATTACK

/** What Commander does for Dondozo, and for one that Simple Beam made Simple first. */
private val COMMANDED = Stages(IntArray(STAGED.size) { 2 })
private val COMMANDED_SIMPLE = Stages(IntArray(STAGED.size) { 4 }, ability = "simple")

/** The best hand-up a teammate on [team] (or its own Contrary) gives this Pokémon, or null. */
internal fun Member.handUpFrom(team: List<Member>): HandUp? {
    // Tatsugiri in Dondozo's mouth: all of its stats, and no turn spent on it.
    if (slot.speciesId == DONDOZO) commanderPartner(this, team)?.let { g ->
        val beam = team.firstNotNullOfOrNull { o -> if (o === g || o === this) null else o.moves.firstOrNull { it.id == SIMPLE_BEAM }?.let { o to it } }
        g.moves.firstOrNull()?.let { return HandUp(g, this, it, if (beam == null) COMMANDED else COMMANDED_SIMPLE, 0.0, beam) }
    }
    if (!raisable && (support || team.none { it.lends })) return null
    var best: HandUp? = null
    for (g in team) {
        val up = handUps.getOrPut(g.slot) { Optional.ofNullable(handUp(g, this)) }.orElse(null) ?: continue
        if (up.move.id in LENT && !up.own && lendsTo(g, team) !== this) continue
        if (best == null || worth(up) > worth(best)) best = up
    }
    return best
}

/** Moves that help any partner, one at a time: a turn spent on one is not spent on the next. */
private val LENT = setOf(SPEED_SWAP, AFTER_YOU, SKILL_SWAP, DECORATE, DRAGON_CHEER)

/** Who [g] spends its turn on: the teammate that beats the most more with it. Counted for everybody, one Alcremie lifted a whole team (0.82.0). */
private fun lendsTo(g: Member, team: List<Member>): Member? = team.filter { it !== g && !it.support }.mapNotNull { t ->
    val up = t.handUps.getOrPut(g.slot) { Optional.ofNullable(handUp(g, t)) }.orElse(null)?.takeIf { it.move.id in LENT } ?: return@mapNotNull null
    t to ((t.cellsRaised(up.stages)?.get(0)?.count(::beats) ?: 0) - t.cells.count(::beats))
}.maxWithOrNull(compareBy({ it.second }, { it.first.id }))?.first

/** How much a raise helps its taker: the stat it attacks with, then Speed, then half for each defence, less what it cost. */
private fun worth(up: HandUp): Double = worth(up.stages, up.taker) - 2 * up.cost
private fun worth(s: Stages, m: Member): Double =
    s.of(if (m.physical) Stat.ATK else Stat.SPA) + s.of(if (m.physical) Stat.SPA else Stat.ATK) * 0.25 + speedWorth(s.of(Stat.SPE), m) + (s.of(Stat.DEF) + s.of(Stat.SPD)) * 0.5 +
        (if (s.ability in DOUBLE_ATTACK && m.physical) 2.0 else 0.0) + s.hits * 0.75 + if (s.crits) 1.0 else 0.0

/** A slow Pokémon loses nothing with its Speed: it moves earlier under Trick Room. */
private fun speedWorth(n: Int, m: Member): Double = if (n < 0 && m.slow) 0.0 else n * 0.75

/** The best thing [g] can do for [t]; [g] and [t] the same build: what its own attacks do for a Contrary user. */
internal fun handUp(g: Member, t: Member): HandUp? {
    val own = g.slot == t.slot
    return g.moves.mapNotNull { move -> if (own) ownRaise(t, move) else raiseBy(g, t, move) }.filter { worth(it) > 0 }
        // Of two that do the same for the partner, the one that hits the foes as well.
        .maxWithOrNull(compareBy({ worth(it) }, { if (it.move.target == "allAdjacent") 1 else 0 }))
}

private fun ownRaise(t: Member, move: Move): HandUp? =
    if (t.ability != CONTRARY || move.category == "Status") null else ownStages(move, t.ability)?.let { HandUp(t, t, move, Stages(it), 0.0) }

private fun raiseBy(g: Member, t: Member, move: Move): HandUp? {
    lent(g, t, move)?.let { return HandUp(g, t, move, it, 0.0) }
    if (!reachesPartner(move) || move.id in SELF_KO_MOVES || t.ability == "telepathy" && move.category != "Status") return null
    val mold = g.ability in MOLD_BREAKERS
    if (move.id == BEAT_UP) {
        if (t.ability != JUSTIFIED && RAGE_FIST !in t.moveIds) return null
        val cost = beatUpHits(g.data, move, g, t, listOf(g, t)).sumOf { it.rolls.average() } / t.stats.hp
        val got = if (t.ability == JUSTIFIED) raise(Stat.ATK to BEAT_UP_HITS) else Stages(IntArray(STAGED.size), hits = BEAT_UP_HITS)
        return HandUp(g, t, move, got, cost).takeIf { cost > 0 && cost <= HAND_UP_MAX_COST }
    }
    val drop = if (move.category == "Status" || g.ability != "sheerforce" && t.slot.item != app.pokihelp.core.domain.damage.COVERT_CLOAK) foeStages(move, t.ability, mold) else null
    val turned = drop != null && t.ability in DROP_TAKERS
    if (move.category == "Status") return if (turned) HandUp(g, t, move, Stages(drop!!), 0.0) else null
    if (move.id !in g.moveIds || move.power <= 0) return null
    val type = AbilityEffects.typeAfterAbility(g.ability, move)
    // Lightning Rod and its kin take the hit for nothing.
    DRAWS[t.ability]?.let { (drawn, stat) -> if (type == drawn && !mold) return HandUp(g, t, move, raise(stat to 1), 0.0) }
    val policy = t.slot.item == WEAKNESS_POLICY && t.ability != CONTRARY
    val hitRaise = HIT_RAISES[t.ability]?.takeIf { type in it.first }
    val angers = t.ability == ANGER_POINT && move.willCrit
    if (!turned && !policy && hitRaise == null && !angers) return null
    val d: MoveDamage = calcMoveDamage(g.attacker, t.defender, move, Field(doubles = true, weather = duelWeather(g, t)), g.data.typeChart)
    if (d.effectiveness == 0.0) return null
    val by = IntArray(STAGED.size)
    fun add(stat: Stat, n: Int) { by[STAGED.indexOf(stat)] += n }
    // Whatever the hit is for, it still lowers what it always lowers: Bulldoze into a Weakness Policy costs a stage of Speed.
    drop?.forEachIndexed { k, n -> by[k] += n }
    if (policy && d.effectiveness > 1.0) policyStages(t.ability).forEachIndexed { k, n -> by[k] += n }
    hitRaise?.let { add(it.second, it.third) }
    if (angers) add(Stat.ATK, 6)
    if (by.all { it == 0 }) return null
    val cost = d.hits.sumOf { it.rolls.average() } / d.defenderHp
    return if (cost > HAND_UP_MAX_COST || d.max >= d.defenderHp) null else HandUp(g, t, move, Stages(by), cost)
}

/** What a move that helps any partner ([lends]) gives [t]; null when it has no use for it. */
private fun lent(g: Member, t: Member, move: Move): Stages? = if (t.support) null else when (move.id) {
    // It trades Speed with a slow one, or calls it right behind itself: as many stages as still end below the giver's own Speed.
    SPEED_SWAP, AFTER_YOU -> if (!t.slow || t.ironBall) null else (MAX_STAGE downTo 2).firstOrNull { applyStage(t.stats.spe, it) <= g.speed }?.let { raise(Stat.SPE to it) }
    SKILL_SWAP -> if (g.ability in DOUBLE_ATTACK && t.physical && t.ability !in DOUBLE_ATTACK) Stages(IntArray(STAGED.size), ability = g.ability) else null
    DECORATE -> raise(Stat.ATK to 2, Stat.SPA to 2).takeIf { t.ability != CONTRARY }
    // +2 for a Dragon type and +1 from the lens: every attack is a critical hit.
    DRAGON_CHEER -> if ("Dragon" in t.types && t.slot.item == "scopelens") Stages(IntArray(STAGED.size), crits = true) else null
    else -> null
}
private const val MAX_STAGE = 6

/** What one use of set-up move [move] raises, when this Pokémon attacks with it: Calm Mind for a special attacker, Iron Defense beside Body Press. */
internal fun Member.ownSetUp(move: Move): Stages? {
    if (support || ability == CONTRARY || slot.item == "assaultvest" || slot.item?.startsWith("choice") == true) return null
    val by = app.pokihelp.feature.calc.SETUP_MOVES[move.id] ?: return null
    val hitsWith = buildSet { damaging.forEach { add(if (it.id == "bodypress") Stat.DEF else if (it.category == "Physical") Stat.ATK else Stat.SPA) } }
    if (by.none { (stat, n) -> n > 0 && (stat in hitsWith || stat == Stat.SPE) }) return null
    return Stages(IntArray(STAGED.size) { by[STAGED[it]] ?: 0 })
}

private fun raise(vararg by: Pair<Stat, Int>) = Stages(IntArray(STAGED.size) { k -> by.firstOrNull { it.first == STAGED[k] }?.second ?: 0 })

/**
 * Whether [m]'s Final Gambit takes [foe] with it: it moves first, the foe isn't a Ghost type and has no more HP than it, and no Focus Sash or
 * Sturdy holds.
 */
internal fun tradesWith(m: Member, foe: Member): Boolean = FINAL_GAMBIT in m.moveIds && m.speed > foe.speed && "Ghost" !in foe.types &&
    m.stats.hp >= foe.stats.hp && foe.slot.item != "focussash" && foe.ability != "sturdy"

internal fun tradesOf(m: Member, foes: List<Member>): BooleanArray? = if (FINAL_GAMBIT !in m.moveIds) null else BooleanArray(foes.size) { tradesWith(m, foes[it]) }

/** [plain] cells with what the team's plan adds: a duel won only with the [raised] stats, or a trade, is [PLAN_ANSWER]. */
internal fun withPlan(plain: DoubleArray, raised: DoubleArray?, trades: BooleanArray?): DoubleArray {
    if (raised == null && trades == null) return plain
    return DoubleArray(plain.size) { k -> if (plain[k] < PLAN_ANSWER && (raised != null && beats(raised[k]) || trades != null && trades[k])) PLAN_ANSWER else plain[k] }
}

/** "Bulldoze from Farigiraf sets off Tyranitar's Weakness Policy", "Charm from Whimsicott raises Mega Staraptor (Contrary)". */
internal fun handUpText(up: HandUp): String {
    val ability = up.taker.ability?.let { up.taker.data.abilitiesById[it]?.name ?: it }
    return when {
        up.third != null -> "${up.third.second.name} from ${up.third.first.name}, then ${up.giver.name} inside ${up.taker.name} (Commander), raises all of its stats by 4"
        up.move.id == SPEED_SWAP -> "Speed Swap from ${up.giver.name} makes ${up.taker.name} the fast one"
        up.move.id == AFTER_YOU -> "After You from ${up.giver.name} lets ${up.taker.name} move right after it"
        up.move.id == SKILL_SWAP -> "Skill Swap from ${up.giver.name} gives ${up.taker.name} ${up.taker.data.abilitiesById[up.stages.ability]?.name}, which doubles its Attack"
        up.move.id == DRAGON_CHEER -> "Dragon Cheer from ${up.giver.name} makes every attack of ${up.taker.name} a critical hit"
        up.move.id == DECORATE -> "Decorate from ${up.giver.name} raises ${up.taker.name}'s attacks by 2"
        up.stages.hits > 0 -> "Beat Up from ${up.giver.name} takes ${up.taker.name}'s Rage Fist from 50 to ${50 + 50 * up.stages.hits} power"
        up.stages === COMMANDED -> "${up.giver.name} inside ${up.taker.name} (Commander) raises all of its stats by 2"
        up.own -> "${up.taker.name}'s ${up.move.name} raises itself ($ability)"
        up.taker.slot.item == WEAKNESS_POLICY && up.taker.ability !in DROP_TAKERS -> "${up.move.name} from ${up.giver.name} sets off ${up.taker.name}'s Weakness Policy"
        else -> "${up.move.name} from ${up.giver.name} raises ${up.taker.name} ($ability)"
    }
}
