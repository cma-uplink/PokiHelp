package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.moveHit

/**
 * One side of a duel: the move it uses, the percent of HP it has when it acts on turn 1 (0: it falls first), and the turns it needs
 * for a likely KO (null: none within the calc's look-ahead, or the move can't be used turn after turn).
 */
data class Blow(val moveId: String, val hp: Int, val turns: Int?)

/** A team member against a foe, one on one, in the member's eyes. [order]: who acts first on the turn that decides the duel. */
data class Bout(val mine: Blow?, val theirs: Blow?, val order: Order, val matchup: Matchup)

/** Who wins a duel: the one question Threats and Damage ask. Anything that answers it can take [duelJudge]'s place. */
fun interface DuelJudge {
    fun judge(data: GameData, mine: Threat, theirs: Threat, field: Field): Bout
}

/** The judge everything asks: the brain's turn-by-turn duel. */
val duelJudge: DuelJudge get() = turnDuelJudge

/**
 * [bout] with both moves' numbers, each at the HP its user has when it acts (at full HP when it falls first). [mineHp], [theirsHp]:
 * that HP when it changes the attack, 0 when its user falls first, else 100. [needs]: the weather or terrain a win depends on
 * ("Torkoal's Sun"); on Threats only these two bring any, on Damage [turn] may name a teammate. Worked out when asked: a list shows one pair of six.
 */
class Judged(val bout: Bout, private val data: GameData, private val mineAs: Threat, private val foeAs: Threat, private val field: Field, private val turn: TurnOne = TurnOne.NONE) {
    private val me get() = mineAs.side
    private val foe get() = foeAs.side
    val mine: Hit? by lazy { hit(bout.mine, me, foe) }
    val theirs: Hit? by lazy { hit(bout.theirs, foe, me) }
    val mineHp: Int by lazy { shownHp(bout.mine, mine, me, foe) }
    val theirsHp: Int by lazy { shownHp(bout.theirs, theirs, foe, me) }

    val needs: String? by lazy {
        val plain = field.copy(weather = Weather.NONE, terrain = Terrain.NONE)
        if (bout.matchup != Matchup.WINS || plain == field || duelJudge.judge(data, mineAs, foeAs, plain).matchup == Matchup.WINS) null
        else listOfNotNull(
            field.weather.takeIf { it != Weather.NONE }?.let { w -> "${setBy(weatherWord(w)) ?: bringer { WEATHER_SETTERS[it] == w }}'s ${enumLabel(w)}" },
            field.terrain.takeIf { it != Terrain.NONE }?.let { t -> "${setBy(terrainWord(t)) ?: bringer { TERRAIN_SETTERS[it] == t }}'s ${enumLabel(t)} Terrain" },
        ).joinToString(" and ")
    }

    /** Who set [what] on turn 1, a teammate too. */
    private fun setBy(what: String): String? = turn.setters.firstOrNull { it.second == what }?.first?.name

    private fun bringer(sets: (ability: String) -> Boolean): String =
        listOf(me, foe).map { data.speciesById.getValue(it.speciesId) to it }.let { both -> both.firstOrNull { (sp, side) -> sets(abilityOf(side, sp)) } ?: both.first() }.first.name

    private fun hit(b: Blow?, from: Side, to: Side) =
        b?.let { moveHit(data, from.copy(hpPercent = if (it.hp == 0) 100 else it.hp), it.moveId, to, field).copy(uses = it.turns) }
    private fun shownHp(b: Blow?, h: Hit?, from: Side, to: Side): Int =
        if (b == null || h == null || b.hp == 0 || b.hp == 100) b?.hp ?: 100
        else if (moveHit(data, from, b.moveId, to, field).damage.max == h.damage.max) 100 else b.hp
}

/** Whether [side] stands on the ground: terrain reaches it and Grassy Glide gains priority. */
fun groundedSide(data: GameData, side: Side): Boolean =
    side.item == "ironball" || "Flying" !in data.speciesById.getValue(side.speciesId).types &&
        abilityOf(side, data.speciesById.getValue(side.speciesId)) !in setOf("levitate", "eelevate") && side.item != "airballoon"

fun judge(data: GameData, mine: Threat, theirs: Threat, field: Field, turn: TurnOne = TurnOne.NONE): Judged =
    Judged(duelJudge.judge(data, mine, theirs, field), data, mine, theirs, field, turn)
