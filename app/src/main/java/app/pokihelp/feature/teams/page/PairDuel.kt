package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.RECHARGE_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.PINCH
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.FIRST_TURN_MOVES
import app.pokihelp.core.domain.pro.live.meanDamage
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.FAILS_IF_HIT
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.STRONGEST
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.matchupOf
import app.pokihelp.feature.teams.moveHit

/**
 * One side of a duel: the move it uses, the percent of HP it has when it acts on turn 1 (0: it falls first), and the turns it needs
 * for a likely KO (null: none within the calc's look-ahead, or the move can't be used turn after turn).
 */
data class Blow(val moveId: String, val hp: Int, val turns: Int?)

/** A team member against a foe, one on one, in the member's eyes. [order]: who acts first with these two moves. */
data class Bout(val mine: Blow?, val theirs: Blow?, val order: Order, val matchup: Matchup)

/** Who wins a duel: the one question Threats and Damage ask. Anything that answers it can take [duelJudge]'s place. */
fun interface DuelJudge {
    fun judge(data: GameData, mine: Threat, theirs: Threat, field: Field): Bout
}

val duelJudge = DuelJudge { data, mine, theirs, field -> MoveDuel(data, mine, theirs, field).bout() }

/** Attacks that hit for more or less as their user loses HP. */
private val USER_HP_MOVES = setOf("eruption", "waterspout", "dragonenergy", "flail", "reversal")
/** Attacks that can't be used two turns in a row, or that take their user out: they only count when one use is enough. */
private val ONE_USE_MOVES = FIRST_TURN_MOVES + RECHARGE_MOVES
private val SELF_KO_MOVES = setOf("explosion", "selfdestruct", "mistyexplosion", "finalgambit")

/**
 * Each side keeps to one attack. Mine is the one that does best against whatever they pick, theirs the one that answers it best.
 * The one that moves second acts with the HP it has left, so Eruption shrinks and Flail grows.
 * shortcut: that HP also stands for later turns, and nobody switches moves mid-duel; `core/domain/brain/Duel` (branch b6-plans) does both.
 */
private class MoveDuel(private val data: GameData, mine: Threat, theirs: Threat, private val field: Field, trickRoom: Boolean = false, tailwind: Boolean = false) {
    private inner class Swing(val hit: Hit, val from: Fighter, val to: Fighter, val foeHits: Boolean) {
        val priority = priorityOf(hit.move, from.ability, 100.0, if (from.grounded) field.terrain else Terrain.NONE) // Grassy Glide: grounded users only
        /** HP the target has left on average after turn 1, in percent; a move that charges or fails has not hit yet. */
        val leaves: Int = if (hit.catch != null) 100 else (100 - meanDamage(hit.damage) * 100 / hit.damage.defenderHp).toInt().let { if (it <= 0) (if (hit.damage.holdsOn) 1 else 0) else it }
        // Sucker Punch fails on a foe with no attack, and is no sure answer to a support or setup Pokémon (suckerPunchSure).
        private fun turnsOf(h: Hit): Int? =
            h.turns?.takeUnless {
                h.catch == FAILS_IF_HIT && foeHits || h.move.id in SELF_KO_MOVES || h.move.id in ONE_USE_MOVES && it > 1 ||
                    h.move.id in NEEDS_FOE_ATTACK && (!foeHits || !to.attacksEveryTurn)
            }
        private val atFull = turnsOf(hit)
        private val hpMatters = hit.move.id in USER_HP_MOVES || PINCH[from.ability] == hit.move.type || from.ability == "defeatist"

        private val weakened = HashMap<Int, Hit>()

        /** This attack when its user has [hp] percent left. */
        fun at(hp: Int): Hit = if (hp !in 1..99 || !hpMatters) hit
            else weakened.getOrPut(hp) { moveHit(data, from.side.copy(hpPercent = hp), hit.move.id, to.side, field) }

        fun turns(hp: Int): Int? = if (hp !in 1..99 || !hpMatters) atFull else turnsOf(at(hp))
    }

    private inner class Fighter(threat: Threat) {
        val side: Side = threat.side
        val ability: String = abilityOf(side, data.speciesById.getValue(side.speciesId))
        val grounded = groundedSide(data, side)
        val moves = threat.moves
        val attacksEveryTurn = threat.attacksEveryTurn
    }

    private val a = Fighter(mine)
    private val b = Fighter(theirs)
    private val speed = CalcInputs(a.side, b.side, field).let { orderOf(sideSpeed(data, it, a.side, tailwind), sideSpeed(data, it, b.side, false), reversed = trickRoom) }

    private fun hits(from: Fighter, to: Fighter): List<Hit> =
        from.moves.map { moveHit(data, from.side, it, to.side, field) }.filter { it.damage.effectiveness > 0.0 }.sortedWith(STRONGEST)

    private fun order(x: Swing?, y: Swing?): Order {
        val (p, q) = (x?.priority ?: 0) to (y?.priority ?: 0)
        return if (p > q) Order.FIRST else if (p < q) Order.LAST else speed
    }

    private fun result(x: Swing?, y: Swing?): Matchup = when (val o = order(x, y)) {
        Order.FIRST -> matchupOf(x?.turns(100), y?.turns(x?.leaves ?: 100), o)
        Order.LAST -> matchupOf(x?.turns(y?.leaves ?: 100), y?.turns(100), o)
        // A Speed tie is a coin flip: it only counts as one when the flip decides the duel.
        Order.TIE -> {
            val won = matchupOf(x?.turns(100), y?.turns(x?.leaves ?: 100), Order.FIRST)
            val lost = matchupOf(x?.turns(y?.leaves ?: 100), y?.turns(100), Order.LAST)
            if (won == lost) won else Matchup.SPEED_TIE
        }
    }

    /** The attack with the best (lowest) [outcome]; among equals the one that does most at the HP its user has left when [against] goes first. */
    private fun <T : Comparable<T>> strongest(swings: List<Swing>, against: Swing?, mine: Boolean, outcome: (Swing) -> T): Swing? {
        val best = swings.minOfOrNull(outcome) ?: return null
        fun hp(s: Swing): Int {
            val second = if (mine) order(s, against) == Order.LAST else order(against, s) == Order.FIRST
            return if (second) against?.leaves ?: 100 else 100
        }
        return swings.filter { outcome(it) == best }.minWithOrNull { p, q -> STRONGEST.compare(p.at(hp(p)), q.at(hp(q))) }
    }

    fun bout(): Bout {
        val (mine, theirs) = hits(a, b) to hits(b, a)
        val ours = mine.map { Swing(it, a, b, theirs.isNotEmpty()) }
        val others = theirs.map { Swing(it, b, a, mine.isNotEmpty()) }
        val x = strongest(ours, others.firstOrNull(), mine = true) { s -> others.maxOfOrNull { result(s, it) } ?: result(s, null) }
        val y = strongest(others, x, mine = false) { s -> Matchup.entries.last().ordinal - result(x, s).ordinal }
        val o = order(x, y)
        fun blow(s: Swing, hp: Int) = Blow(s.hit.move.id, hp, s.turns(hp))
        return Bout(
            x?.let { blow(it, if (o == Order.LAST) y?.leaves ?: 100 else 100) }, y?.let { blow(it, if (o == Order.FIRST) x?.leaves ?: 100 else 100) },
            o, result(x, y),
        )
    }
}

/**
 * [bout] with both moves' numbers, each at the HP its user has when it acts (at full HP when it falls first). [mineHp], [theirsHp]:
 * that HP when it changes the attack, 0 when its user falls first, else 100. [needs]: the weather or terrain a win depends on
 * ("Torkoal's Sun"); on Threats only these two bring any, on Damage [turn] may name a teammate. Worked out when asked: a list shows one pair of six.
 */
class Judged(
    val bout: Bout, private val data: GameData, private val mineAs: Threat, private val foeAs: Threat, private val field: Field, private val turn: TurnOne = TurnOne.NONE,
    private val trickRoom: Boolean = false,
) {
    private val me get() = mineAs.side
    private val foe get() = foeAs.side
    val mine: Hit? by lazy { hit(bout.mine, me, foe) }
    val theirs: Hit? by lazy { hit(bout.theirs, foe, me) }
    val mineHp: Int by lazy { shownHp(bout.mine, mine, me, foe) }
    val theirsHp: Int by lazy { shownHp(bout.theirs, theirs, foe, me) }

    val needs: String? by lazy {
        val plain = field.copy(weather = Weather.NONE, terrain = Terrain.NONE)
        if (bout.matchup != Matchup.WINS || plain == field || bout(data, mineAs, foeAs, plain, trickRoom).matchup == Matchup.WINS) null
        else listOfNotNull(
            field.weather.takeIf { it != Weather.NONE }?.let { w -> "${setBy(weatherWord(w)) ?: bringer { WEATHER_SETTERS[it] == w }}'s ${enumLabel(w)}" },
            field.terrain.takeIf { it != Terrain.NONE }?.let { t -> "${setBy(terrainWord(t)) ?: bringer { TERRAIN_SETTERS[it] == t }}'s ${enumLabel(t)} Terrain" },
        ).joinToString(" and ")
    }

    /** Who set [what] on turn 1, a teammate too. */
    private fun setBy(what: String): String? = turn.setters.firstOrNull { it.second == what }?.first?.name

    private fun bringer(sets: (ability: String) -> Boolean): String =
        listOf(me, foe).map { data.speciesById.getValue(it.speciesId) to it }.let { both -> both.firstOrNull { (sp, side) -> sets(abilityOf(side, sp)) } ?: both.first() }.first.name

    private fun hit(b: Blow?, from: Side, to: Side) = b?.let { moveHit(data, from.copy(hpPercent = if (it.hp == 0) 100 else it.hp), it.moveId, to, field) }
    private fun shownHp(b: Blow?, h: Hit?, from: Side, to: Side): Int =
        if (b == null || h == null || b.hp == 0 || b.hp == 100) b?.hp ?: 100
        else if (moveHit(data, from, b.moveId, to, field).damage.max == h.damage.max) 100 else b.hp
}

/** Whether [side] stands on the ground: terrain reaches it and Grassy Glide gains priority. */
fun groundedSide(data: GameData, side: Side): Boolean =
    side.item == "ironball" || "Flying" !in data.speciesById.getValue(side.speciesId).types &&
        abilityOf(side, data.speciesById.getValue(side.speciesId)) !in setOf("levitate", "eelevate") && side.item != "airballoon"

/**
 * The duel of [mine] and [theirs] in [field]; in Doubles a partner's Armor Tail and the like from [turn] guards each side ([guarded]).
 * [trickRoom]: the slower one moves first among equal priority (Damage's condition).
 */
fun judge(data: GameData, mine: Threat, theirs: Threat, field: Field, turn: TurnOne = TurnOne.NONE, trickRoom: Boolean = false): Judged {
    val m = guarded(mine, turn, mine = true, doubles = field.doubles)
    val t = guarded(theirs, turn, mine = false, doubles = field.doubles)
    return Judged(bout(data, m, t, field, trickRoom), data, m, t, field, turn, trickRoom)
}

/** [duelJudge]'s answer, or under Trick Room the same duel with the Speed order turned round. */
private fun bout(data: GameData, mine: Threat, theirs: Threat, field: Field, trickRoom: Boolean): Bout =
    if (trickRoom) MoveDuel(data, mine, theirs, field, trickRoom = true).bout() else duelJudge.judge(data, mine, theirs, field)

/** The duel with [mine]'s own Tailwind, or under its own Trick Room, already up. */
internal fun helpedBout(data: GameData, mine: Threat, theirs: Threat, field: Field, tailwind: Boolean): Bout =
    MoveDuel(data, mine, theirs, field, trickRoom = !tailwind, tailwind = tailwind).bout()

/** [threat] beside the guard [turn] names for its side ([TurnOne.guardFor]), in Doubles: priority moves into it then fail. */
fun guarded(threat: Threat, turn: TurnOne, mine: Boolean, doubles: Boolean): Threat {
    val g = if (doubles) turn.guardFor(threat.side.speciesId, mine) else null
    return if (g == null || threat.side.allyAbility == g.ability) threat else threat.copy(side = threat.side.copy(allyAbility = g.ability))
}
