package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MODELLED_ABILITIES
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.allyBlocker
import app.pokihelp.core.domain.damage.isPriorityBlock
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.MANY_HITS
import app.pokihelp.core.domain.pro.live.hitsToKo
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.blockedReason
import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.assumedAbility
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.moveHit
import app.pokihelp.feature.teams.threatOf
import java.util.Locale

/**
 * One attack from full HP. [fewest]..[most]: hits to the KO ([hitsToKo]); [blocked]: what makes it do nothing, when that isn't the
 * type. [hurt]: the same attack at [hurtHp] percent, the HP its user has left when it moves second; null when that changes nothing.
 * [calc]: the calc with this attack and both sets, for a tap on its row; [spread]: it hits both foes, so it does three quarters.
 * [sure]: [most] hits KO whatever the rolls; false when even [MANY_HITS] may not be enough.
 */
data class DamageLine(
    val hit: Hit, val fewest: Int, val most: Int, val priority: Int, val blocked: String?, val hurt: Hit? = null, val hurtHp: Int = 100,
    val calc: CalcInputs? = null, val spread: Boolean = false, val sure: Boolean = true,
)

/** One of the six that can be picked: its slot and what it battles as. */
data class DamageMember(val slot: Int, val species: Species)

/**
 * One of yours ([mine]) against one foe of [list], or the one that was picked before it left the list. [foes] and [pair] are what this
 * was worked out for; the pair may name an empty slot or no foe, [mine] and [foe] never do. [setNote]: where the foe's set comes from.
 * [duel] is null without both. [assumed]: see [assumedAbilities].
 */
data class DamagePart(
    val foes: Foes, val pair: DamagePair, val doubles: Boolean, val members: List<DamageMember> = emptyList(), val list: List<Foe> = emptyList(),
    val mine: DamageMember? = null, val foe: Foe? = null, val setNote: String? = null, val duel: DamageDuel? = null,
    val assumed: List<String> = emptyList(),
)

/**
 * Both directions, every attack of each set, the most damage first ([byDamage]). [field]: the conditions in force; [setters]: "Drought
 * sets Sun"; [guards]: a partner's Armor Tail and the like that stops priority here ("Your Farigiraf's Armor Tail blocks Fake Out").
 * [mineTurns], [theirsTurns]: turns to a likely KO, what [verdict] counts. [calc]: both sides, their best attacks and the field; null
 * when neither can attack. [trickRoom]: the Speed order is turned round. [mineCause], [foeCause]: what changes each one's Speed ([speedCause]).
 */
data class DamageDuel(
    val verdict: Duelist, val foe: Species, val mineTurns: Int?, val theirsTurns: Int?, val deals: List<DamageLine>, val takes: List<DamageLine>,
    val mySpeed: Int, val foeSpeed: Int, val field: Field, val setters: String?, val calc: CalcInputs?, val guards: String? = null,
    val trickRoom: Boolean = false, val mineCause: String? = null, val foeCause: String? = null,
)

/** Most damage first; attacks that do nothing here go last. Status moves never get this far. */
internal val byDamage: Comparator<DamageLine> = compareBy({ it.hit.damage.effectiveness == 0.0 }, { -it.hit.damage.max })

/** The line under the Damage card saying where [foe]'s set comes from; null for a team's own set or no foe. */
internal fun foeNote(data: GameData, foes: Foes, foe: Foe?): String? = when {
    foe == null -> null
    foe.edited -> "Your changes to its set"
    foes is Foes.Team -> null // its own set
    foe.fromUsage -> topSetNote(data, foes as Foes.Top, foe.key)
    else -> DEFAULT_BUILD_NOTE
}

fun damagePart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit): DamagePart {
    val data = input.data
    val members = input.slots.mapIndexedNotNull { i, s -> battleSpecies(data, s)?.let { DamageMember(i, it) } }
    val list = cache.foes(input)
    val picked = input.pair.foe
    val member = members.firstOrNull { it.slot == input.pair.mine } ?: members.firstOrNull()
    val foe = list.firstOrNull { it.key == picked } ?: picked?.let { anyFoe(data, input.foes, it) } ?: list.firstOrNull()
    val note = foeNote(data, input.foes, foe)
    val duel = if (member == null || foe == null) null
        // Turn 1's weather and terrain, by the Speed tab's rule: your six and the foe team, or the chosen top foe (or one picked from all).
        else damageDuel(
            data, member, threatOf(data, input.slots[member.slot])!!, foe, input.doubles, input.pair.conditions,
            turnOneFor(data, input.slots, if (foe in list) turnOneFoes(input, list, foe) else listOf(foe.slot)), checkCancel,
        )
    return DamagePart(input.foes, input.pair, input.doubles, members, list, member, foe, note, duel, assumedAbilities(data, listOfNotNull(member?.let { input.slots[it.slot] }, foe?.slot)))
}

/**
 * A foe picked from every Pokémon (the Against row's "+"), [id] its species: from the top list its most used set as any top foe; beside
 * a team, which keys its six by slot, the same set built as a top foe with no list. Null when the data doesn't know it.
 */
internal fun anyFoe(data: GameData, foes: Foes, id: String): Foe? = when (foes) {
    is Foes.Top -> topFoe(data, foes, id)
    is Foes.Team -> id.takeIf { it.toIntOrNull() == null }?.let { topFoe(data, Foes.Top(emptyList(), edits = foes.edits), it) }
}

/** [MANY_HITS] of [d] KO from its HP now whatever the rolls (counted as [hitsToKo] counts). */
private fun sureInMany(d: MoveDamage, sitrus: Boolean): Boolean = d.effectiveness > 0.0 && koByUse(
    d.hits.map { it.rolls }, d.later.map { it.rolls }, d.defenderHp, d.startHp.coerceIn(1, d.defenderHp), MANY_HITS,
    sitrus && d.startHp > d.defenderHp / 2, d.counts.filterKeys { it > 0 }, d.knockAt, d.sturdy, d.sash,
).last() >= SURE_KO

private fun damageDuel(
    data: GameData, member: DamageMember, own: Threat, foe: Foe, doubles: Boolean, conditions: Conditions, turn: TurnOne, checkCancel: () -> Unit,
): DamageDuel {
    // Like turn 1's terrain, a teammate's Armor Tail (or the foe team's) guards whoever stands beside it.
    val me = guarded(own, turn, mine = true, doubles = doubles)
    val them = guarded(foe.threat, turn, mine = false, doubles = doubles)
    val field = Field(doubles = doubles, weather = turn.weather, terrain = turn.terrain).let {
        it.copy(
            weather = conditions.weather ?: it.weather, terrain = conditions.terrain ?: it.terrain, crit = conditions.crit,
            helpingHand = conditions.helpingHand && doubles, reflect = conditions.reflect, lightScreen = conditions.lightScreen,
        )
    }
    val j = judge(data, me, them, field, turn, conditions.trickRoom)
    val inputs = CalcInputs(me.side, them.side, field)
    /** The calc's sides: a guard beside the defender becomes its Defender's ally chip, which the calc shows. */
    fun calcOf(attacker: Side, defender: Side) = CalcInputs(
        attacker.copy(allyAbility = null), defender.copy(allyAbility = null),
        defender.allyAbility?.let { field.copy(fieldAbilities = field.fieldAbilities + it) } ?: field,
        trickRoom = conditions.trickRoom,
    )
    /** Every attack of [from]'s set into [to]; [hp]: what the user has left when it moves second, else 100. */
    fun lines(from: Threat, to: Side, hp: Int): List<DamageLine> = from.moves.filter { data.movesById[it]?.category != "Status" }.map { id ->
        checkCancel()
        val hit = moveHit(data, from.side, id, to, field)
        val (fewest, most) = hitsToKo(hit.damage, hit.damage.startHp, to.item == "sitrusberry")
        val hurt = if (hp in 1..99) moveHit(data, from.side.copy(hpPercent = hp), id, to, field).takeIf { it.damage.max != hit.damage.max } else null
        val priority = priorityOf(hit.move, abilityOf(from.side, data.speciesById.getValue(from.side.speciesId)), 100.0, if (groundedSide(data, from.side)) field.terrain else Terrain.NONE)
        DamageLine(
            hit, fewest, most, priority, blockedReason(data, hit.damage), hurt, hp, calcOf(from.side.copy(moveId = id), to),
            spread = field.doubles && field.spreadHitsMultiple && hit.move.target in SPREAD_TARGETS,
            sure = most < MANY_HITS || sureInMany(hit.damage, to.item == "sitrusberry"),
        )
    }.sortedWith(byDamage)
    val (mineId, theirsId) = j.bout.mine?.moveId to j.bout.theirs?.moveId
    val deals = lines(me, them.side, if (j.bout.order == Order.LAST) j.bout.mine?.hp ?: 100 else 100)
    val takes = lines(them, me.side, if (j.bout.order == Order.FIRST) j.bout.theirs?.hp ?: 100 else 100)
    return DamageDuel(
        duelist(member.slot, member.species, j), foe.species, j.bout.mine?.turns, j.bout.theirs?.turns,
        deals, takes, sideSpeed(data, inputs, me.side, false), sideSpeed(data, inputs, them.side, false), field, turn.line,
        when { // the calc's attacker always has a move; its Swap needs one on the other side too
            mineId != null -> calcOf(me.side.copy(moveId = mineId), them.side.copy(moveId = theirsId))
            theirsId != null -> calcOf(them.side.copy(moveId = theirsId), me.side)
            else -> null
        },
        guardNote(turn, me.side.speciesId, them.side.speciesId, deals, takes), conditions.trickRoom,
        speedCause(data, me.side, field), speedCause(data, them.side, field),
    )
}

/**
 * "Your Farigiraf's Armor Tail blocks Fake Out and Sucker Punch." for the foe's priority moves a guard beside [mine] stops ([takes]),
 * and "Their …" for yours ([deals]); null when no guard stops anything here.
 */
internal fun guardNote(turn: TurnOne, mine: String, foe: String, deals: List<DamageLine>, takes: List<DamageLine>): String? {
    fun line(g: Guard?, blocked: List<DamageLine>, whose: String) = g?.let {
        val names = blocked.filter { l -> allyBlocker(l.hit.damage.hits.first().blockedBy) != null }.map { l -> l.hit.move.name }.distinct()
        if (names.isEmpty()) null else "$whose ${displayName(g.species)}'s ${g.abilityName} blocks ${nameList(names)}."
    }
    return listOfNotNull(line(turn.guardFor(mine, true), takes, "Your"), line(turn.guardFor(foe, false), deals, "Their")).joinToString(" ").ifEmpty { null }
}

/**
 * A calc can't leave an ability out: while nobody has picked one it counts the likeliest ([defaultAbility]). This names it for each
 * of [slots] where that changes a number. Intimidate doesn't: it only counts when it is picked.
 */
fun assumedAbilities(data: GameData, slots: List<TeamSlot>): List<String> = slots.mapNotNull { slot ->
    val form = battleSpecies(data, slot)?.takeIf { slot.ability == null && !it.isMega } ?: return@mapNotNull null
    val ability = assumedAbility(form).takeIf { it in MODELLED_ABILITIES && it != "intimidate" } ?: return@mapNotNull null
    "${displayName(form)} has no ability yet. Counted as ${data.abilitiesById[ability]?.name ?: ability}."
}

private fun hits(n: Int) = if (n == 1) "1 hit" else "$n hits"
private fun turns(n: Int) = if (n == 1) "1 turn" else "$n turns"

/** Who wins and why, in a sentence that names both: "Garchomp wins: likely KO in 1 turn, Sneasler needs 2." */
fun duelSentence(d: DamageDuel): String {
    val me = displayName(d.verdict.species)
    val foe = displayName(d.foe)
    val (m, t) = d.mineTurns to d.theirsTurns
    if (m == null && t == null) return "Neither gets a likely KO in $MAX_HITS turns."
    if (d.verdict.matchup == Matchup.SPEED_TIE) return "Speed tie: whoever moves first wins, with a likely KO in ${turns(m ?: t!!)}."
    val won = d.verdict.matchup == Matchup.WINS
    val (winner, loser) = if (won) me to foe else foe to me
    val (w, l) = if (won) m to t else t to m
    return when {
        l == null -> "$winner wins: likely KO in ${turns(w!!)}, $loser has none in $MAX_HITS."
        l == w -> "$winner wins: both need ${turns(w)} and it moves first."
        else -> "$winner wins: likely KO in ${turns(w!!)}, $loser needs $l."
    }
}

/** "Sneasler is faster: 172 to 169 Speed." and, when priority turns that round, the move that does. */
fun speedSentence(d: DamageDuel): String {
    val me = displayName(d.verdict.species)
    val foe = displayName(d.foe)
    val speed = when {
        d.mySpeed == d.foeSpeed -> "Speed tie at ${d.mySpeed}."
        d.mySpeed > d.foeSpeed -> "$me is faster: ${d.mySpeed} to ${d.foeSpeed} Speed."
        else -> "$foe is faster: ${d.foeSpeed} to ${d.mySpeed} Speed."
    }
    val bySpeed = if (d.mySpeed == d.foeSpeed) Order.TIE else if (d.mySpeed > d.foeSpeed) Order.FIRST else Order.LAST
    val order = d.verdict.order
    if (order == bySpeed) return speed
    return "$speed ${if (order == Order.FIRST) "$me's ${d.verdict.mine?.move?.name}" else "$foe's ${d.verdict.theirs?.move?.name}"} still goes first."
}

/** "×2 super effective", "Neutral", "×0.5 resisted", "No effect". */
fun effectWords(effectiveness: Double): String {
    val x = "×" + if (effectiveness % 1.0 == 0.0) effectiveness.toInt().toString() else effectiveness.toString()
    return when {
        effectiveness == 0.0 -> "No effect"
        effectiveness > 1.0 -> "$x super effective"
        effectiveness < 1.0 -> "$x resisted"
        else -> "Neutral"
    }
}

/** What to know about an attack beside its numbers: effectiveness, a KO that only may happen, priority, accuracy, charging. */
fun lineNotes(l: DamageLine): List<String> {
    val d = l.hit.damage
    if (d.effectiveness == 0.0) return listOf(
        l.blocked?.let { if (it == "fails") "Fails here" else if (isPriorityBlock(d.hits.first().blockedBy)) "Blocked by $it" else "No effect: $it" } ?: "No effect",
    )
    val ko = l.hit.ko
    return listOfNotNull(
        effectWords(d.effectiveness),
        ko?.takeIf { it.chance < 1.0 && it.hits < MANY_HITS }?.let { String.format(Locale.ROOT, "%.1f%% to KO in %s", (it.chance * 100).coerceIn(0.1, 99.9), hits(it.hits)) },
        l.priority.takeIf { it != 0 }?.let { "priority ${if (it > 0) "+$it" else "−${-it}"}" },
        d.accuracy?.takeIf { it < 100 }?.let { "$it% accurate" },
        l.hit.catch,
    )
}

/** The foe's set in one line: item, ability, nature and Stat Points. */
fun setLine(data: GameData, foe: Foe): String {
    val side = foe.threat.side
    return listOfNotNull(
        side.item?.let { data.itemsById[it]?.name } ?: foe.slot.item?.let { data.itemsById[it]?.name } ?: "No item",
        data.abilitiesById[abilityOf(side, foe.species)]?.name, side.nature.displayName,
    ).joinToString(" · ")
}
