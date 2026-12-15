package app.pokihelp.feature.tracker

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.PROTECT_MOVES
import app.pokihelp.core.domain.pro.SPEED_DROP_MOVES
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.feature.teams.slotStats

/** A Pokémon right now in the current game. [hp]: mine in HP, theirs in percent ([maxHp] 100). [stint]: moves since it came in. */
data class MonNow(
    val hp: Int, val maxHp: Int, val status: Status = Status.NONE, val spe: Int = 0, val atk: Int = 0, val megaForm: String? = null,
    val itemGone: Boolean = false, val position: Int? = null, val moved: Boolean = false, val stint: Set<String> = emptySet(),
    val lastMove: String? = null, val lastMoveTurn: Int = 0,
) {
    val fainted: Boolean get() = hp <= 0
    val active: Boolean get() = position != null && !fainted
}

data class FieldEntry(val value: String, val setTurn: Int)

/** What was revealed about one of theirs, across the whole set. [itemKnown] with a null [item] = it holds nothing. */
data class SeenFacts(val item: String? = null, val itemKnown: Boolean = false, val ability: String? = null, val moves: List<String> = emptyList())

/** A finished game in a set, for the "From game 1" card. Preview indices. */
data class GameSummary(val number: Int, val oppLeads: List<Int>, val oppBrought: List<Int>, val note: String)

/**
 * The log replayed: the current game's Pokémon, field and turn, plus every opposing Pokémon's observations (pasted facts first,
 * then every game of the set, so game 2 starts from what game 1 showed). [field] holds only effects still up.
 */
class TrackerRead(
    val mine: List<MonNow>, val theirs: List<MonNow>, val field: Map<FieldKey, FieldEntry>, val turn: Int,
    val observations: List<List<Observation>>, val facts: List<SeenFacts>, val oppLeads: List<Int>, val oppBrought: List<Int>,
    val history: List<GameSummary>,
) {
    fun fieldState(doubles: Boolean): FieldState = fieldStateOf(field, doubles)
    fun turnsLeft(key: FieldKey): Int = field[key]?.let { key.turns - (turn - it.setTurn) } ?: 0
}

fun positions(doubles: Boolean) = if (doubles) 2 else 1

private fun maxHpOf(data: GameData, slot: TeamSlot) = slotStats(data, slot)?.hp ?: 1

private fun fieldStateOf(field: Map<FieldKey, FieldEntry>, doubles: Boolean) = FieldState(
    doubles = doubles,
    weather = field[FieldKey.WEATHER]?.value?.let { v -> Weather.entries.firstOrNull { it.name == v } } ?: Weather.NONE,
    terrain = field[FieldKey.TERRAIN]?.value?.let { v -> Terrain.entries.firstOrNull { it.name == v } } ?: Terrain.NONE,
    trickRoom = FieldKey.TRICK_ROOM in field, myTailwind = FieldKey.MY_TAILWIND in field, theirTailwind = FieldKey.THEIR_TAILWIND in field,
    myReflect = FieldKey.MY_REFLECT in field, myLightScreen = FieldKey.MY_LIGHT_SCREEN in field, myAuroraVeil = FieldKey.MY_VEIL in field,
    theirReflect = FieldKey.THEIR_REFLECT in field, theirLightScreen = FieldKey.THEIR_LIGHT_SCREEN in field, theirAuroraVeil = FieldKey.THEIR_VEIL in field,
)

/** My Pokémon as the engine sees it on [turn]. */
fun myMonOf(slot: TeamSlot, m: MonNow, turn: Int) = MyMon(
    slot, mega = m.megaForm != null, hp = m.hp, maxHp = m.maxHp, speedStage = m.spe, paralyzed = m.status == Status.PARALYSIS,
    atkStage = m.atk, firstTurnOut = !m.moved, protectedLastTurn = m.lastMove in PROTECT_MOVES && m.lastMoveTurn == turn - 1, itemGone = m.itemGone,
)

fun theirStateOf(m: MonNow, field: FieldState) = TheirSpeedState(
    stage = m.spe, tailwind = field.theirTailwind, paralyzed = m.status == Status.PARALYSIS, itemGone = m.itemGone,
    hpPercent = m.hp.toDouble(), mega = m.megaForm != null,
)

/** Field effects a move sets for its user's side (the tracker turns them on so the user doesn't have to). */
private fun fieldFromMove(moveId: String, mine: Boolean): Pair<FieldKey, String>? = when (moveId) {
    "tailwind" -> (if (mine) FieldKey.MY_TAILWIND else FieldKey.THEIR_TAILWIND) to ON
    "reflect" -> (if (mine) FieldKey.MY_REFLECT else FieldKey.THEIR_REFLECT) to ON
    "lightscreen" -> (if (mine) FieldKey.MY_LIGHT_SCREEN else FieldKey.THEIR_LIGHT_SCREEN) to ON
    "auroraveil" -> (if (mine) FieldKey.MY_VEIL else FieldKey.THEIR_VEIL) to ON
    "sunnyday" -> FieldKey.WEATHER to Weather.SUN.name
    "raindance" -> FieldKey.WEATHER to Weather.RAIN.name
    "sandstorm" -> FieldKey.WEATHER to Weather.SAND.name
    "snowscape", "chillyreception" -> FieldKey.WEATHER to Weather.SNOW.name
    "electricterrain" -> FieldKey.TERRAIN to Terrain.ELECTRIC.name
    "grassyterrain" -> FieldKey.TERRAIN to Terrain.GRASSY.name
    "psychicterrain" -> FieldKey.TERRAIN to Terrain.PSYCHIC.name
    "mistyterrain" -> FieldKey.TERRAIN to Terrain.MISTY.name
    else -> null
}

/** Replays [s] (spec 8.4 and 8.5). Pure; cheap enough to run on every change. */
fun readSession(s: TrackerSession, data: GameData): TrackerRead = Replay(s, data).run()

private class Replay(val s: TrackerSession, val data: GameData) {
    val n = s.oppPreview.size
    val obs = List(n) { mutableListOf<Observation>() }
    val facts = MutableList(n) { SeenFacts() }
    val history = mutableListOf<GameSummary>()

    fun reveal(j: Int, o: Observation) {
        if (o is Observation.MoveSeen) {
            if (o.moveId in facts[j].moves) return
            facts[j] = facts[j].copy(moves = facts[j].moves + o.moveId)
        }
        obs[j] += o
    }

    fun seeItem(j: Int, item: String?) {
        facts[j] = facts[j].copy(item = item, itemKnown = true)
        reveal(j, Observation.ItemSeen(item))
        // Item Clause: no other of theirs holds it.
        if (item != null) for (k in 0 until n) if (k != j && s.oppPreview[k] != null) obs[k] += Observation.ItemTaken(item)
    }

    fun seeAbility(j: Int, ability: String) {
        facts[j] = facts[j].copy(ability = ability)
        reveal(j, Observation.AbilitySeen(ability))
    }

    fun run(): TrackerRead {
        s.oppFacts.forEach { e ->
            when (e) {
                is LoggedEvent.Item -> if (!e.ref.mine && e.seen) seeItem(e.ref.index, e.itemId)
                is LoggedEvent.Ability -> if (!e.ref.mine) seeAbility(e.ref.index, e.abilityId)
                is LoggedEvent.Move -> if (!e.user.mine) reveal(e.user.index, Observation.MoveSeen(e.moveId))
                else -> Unit
            }
        }
        var game: Game? = null
        s.games.forEachIndexed { gi, g ->
            game = Game(g).also { it.play() }
            if (gi < s.games.lastIndex) history += GameSummary(gi + 1, game!!.leads(), game!!.appeared.toList(), g.note)
        }
        val now = game!!
        return TrackerRead(now.mine, now.theirs, now.activeField(now.turn), now.turn, obs, facts, now.leads(), now.appeared.toList(), history)
    }

    /** A move's snapshot: who was out and how, when it was used (order observations use the earlier move's moment). */
    class Snap(val field: FieldState, val mine: Map<Int, MyMon>, val theirs: Map<Int, TheirSpeedState>)
    class Used(val user: Ref, val moveId: String, val snap: Snap)

    inner class Game(val g: GameLog) {
        val mine = s.slots.map { maxHpOf(data, it).let { hp -> MonNow(hp, hp) } }.toMutableList()
        val theirs = MutableList(n) { MonNow(100, 100) }
        val field = mutableMapOf<FieldKey, FieldEntry>()
        val appeared = linkedSetOf<Int>()
        var turn = 1

        fun side(mine: Boolean) = if (mine) this.mine else theirs
        fun mon(r: Ref) = side(r.mine).getOrNull(r.index)
        fun set(r: Ref, f: (MonNow) -> MonNow) { mon(r)?.let { side(r.mine)[r.index] = f(it) } }
        fun leads() = g.oppLeads.ifEmpty { appeared.take(positions(s.doubles)) }

        fun enter(r: Ref, position: Int) {
            val list = side(r.mine)
            for (i in list.indices) if (list[i].position == position || i == r.index) list[i] = list[i].copy(position = null)
            set(r) { it.copy(position = position, moved = false, stint = emptySet(), spe = 0, atk = 0) }
            if (!r.mine) appeared += r.index
        }

        fun activeField(t: Int) = field.filter { (k, e) -> k.turns - (t - e.setTurn) > 0 }

        fun snap(): Snap {
            val f = fieldStateOf(activeField(turn), s.doubles)
            val my = mine.withIndex().filter { it.value.active }.associate { (i, m) -> i to myMonOf(s.slots[i], m, turn) }
            val th = theirs.withIndex().filter { it.value.active }.associate { (j, m) -> j to theirStateOf(m, f) }
            return Snap(f, my, th)
        }

        fun play() {
            g.myLeads.forEachIndexed { p, i -> if (i in mine.indices) enter(Ref(true, i), p) }
            g.oppLeads.forEachIndexed { p, j -> if (j in theirs.indices) enter(Ref(false, j), p) }
            g.turns.forEachIndexed { ti, events ->
                turn = ti + 1
                field.keys.retainAll(activeField(turn).keys)
                val used = mutableListOf<Used>()
                events.forEach { apply(it, used) }
            }
        }

        fun apply(e: LoggedEvent, used: MutableList<Used>) {
            when (e) {
                is LoggedEvent.Move -> move(e, used)
                is LoggedEvent.SwitchIn -> if (mon(e.ref) != null) enter(e.ref, e.position)
                is LoggedEvent.Hp -> set(e.ref) { it.copy(hp = e.hp.coerceIn(0, it.maxHp)) }
                is LoggedEvent.Item -> {
                    if (!e.ref.mine && e.seen && mon(e.ref) != null) seeItem(e.ref.index, e.itemId)
                    if (e.gone) set(e.ref) { it.copy(itemGone = true) }
                }
                is LoggedEvent.Ability -> if (!e.ref.mine && mon(e.ref) != null) seeAbility(e.ref.index, e.abilityId)
                is LoggedEvent.Mega -> if (mon(e.ref) != null) {
                    set(e.ref) { it.copy(megaForm = e.formId) }
                    if (!e.ref.mine) {
                        reveal(e.ref.index, Observation.MegaEvolved(e.formId))
                        for (k in 0 until n) if (k != e.ref.index && s.oppPreview[k] != null) obs[k] += Observation.MegaElsewhere
                    }
                }
                is LoggedEvent.SetStatus -> set(e.ref) { it.copy(status = e.status) }
                is LoggedEvent.Stage -> set(e.ref) { if (e.stat == SPE) it.copy(spe = e.value.coerceIn(-6, 6)) else it.copy(atk = e.value.coerceIn(-6, 6)) }
                is LoggedEvent.Field -> FieldKey.of(e.key)?.let { k -> if (e.value == null) field.remove(k) else field[k] = FieldEntry(e.value, turn) }
            }
        }

        fun move(e: LoggedEvent.Move, used: MutableList<Used>) {
            val user = mon(e.user) ?: return
            val m = data.movesById[e.moveId]
            val snap = snap()
            if (!e.user.mine) {
                val j = e.user.index
                reveal(j, Observation.MoveSeen(e.moveId))
                // Two different moves in one stint: it can't be Choice-locked.
                if (user.stint.size == 1 && e.moveId !in user.stint) obs[j] += Observation.NotChoiceLocked
            }
            // Speed order: this move against every earlier move of the other side this turn.
            used.filter { it.user.mine != e.user.mine }.forEach { a ->
                val myRef = if (e.user.mine) e.user else a.user
                val theirRef = if (e.user.mine) a.user else e.user
                val mineAt = a.snap.mine[myRef.index] ?: snap.mine[myRef.index]
                val stateAt = a.snap.theirs[theirRef.index] ?: snap.theirs[theirRef.index]
                if (mineAt != null && stateAt != null) {
                    val myMove = if (e.user.mine) e.moveId else a.moveId
                    val theirMove = if (e.user.mine) a.moveId else e.moveId
                    obs[theirRef.index] += Observation.Order(mineAt, myMove, theirMove, theyFirst = !a.user.mine, field = a.snap.field, state = stateAt)
                }
            }
            val damaging = m != null && m.category != "Status" && m.power > 0 && m.id !in MULTI_HIT
            val spread = e.targets.size > 1
            e.targets.forEachIndexed { i, t ->
                val after = e.hp.getOrNull(i)
                val target = mon(t) ?: return@forEachIndexed
                if (e.missed) return@forEachIndexed
                if (after != null) {
                    val burnt = user.status == Status.BURN && m?.category == "Physical" // the calc doesn't model burn: a burnt hit would mislead
                    if (damaging && t.mine != e.user.mine && !burnt && after < target.hp) {
                        if (e.user.mine) snap.mine[e.user.index]?.let { me ->
                            obs[t.index] += Observation.TookHit(me, e.moveId, snap.field, e.crit, spread, target.hp.toDouble(), after.toDouble(), theirStateOf(target, snap.field))
                        } else snap.mine[t.index]?.let { me ->
                            obs[e.user.index] += Observation.DealtHit(me, e.moveId, snap.field, e.crit, spread, target.hp - after.coerceAtLeast(0), theirStateOf(user, snap.field))
                        }
                    }
                    set(t) { it.copy(hp = after.coerceIn(0, it.maxHp)) }
                }
                if (e.moveId in SPEED_DROP_MOVES && t.mine != e.user.mine) set(t) { it.copy(spe = (it.spe - 1).coerceAtLeast(-6)) }
            }
            if (!e.missed) when {
                e.moveId == "trickroom" -> if (FieldKey.TRICK_ROOM in activeField(turn)) field.remove(FieldKey.TRICK_ROOM) else field[FieldKey.TRICK_ROOM] = FieldEntry(ON, turn)
                else -> fieldFromMove(e.moveId, e.user.mine)?.let { (k, v) -> field[k] = FieldEntry(v, turn) }
            }
            set(e.user) { it.copy(moved = true, stint = it.stint + e.moveId, lastMove = e.moveId, lastMoveTurn = turn) }
            used += Used(e.user, e.moveId, snap)
        }
    }
}

/** Who a move can be aimed at: spread moves hit every listed Pokémon at once (null), single targets pick one. */
sealed interface Aim {
    data object None : Aim
    data class Pick(val options: List<Ref>) : Aim
    data class All(val targets: List<Ref>) : Aim
}

/** Targets of [moveId] used by [user] given who is out ([actives] by side). */
fun aimOf(data: GameData, moveId: String, user: Ref, actives: List<Ref>): Aim {
    val target = data.movesById[moveId]?.target ?: return Aim.None
    val foes = actives.filter { it.mine != user.mine }
    val ally = actives.filter { it.mine == user.mine && it != user }
    return when (target) {
        in SPREAD_TARGETS -> Aim.All(if (target == "allAdjacent") foes + ally else foes)
        "normal", "any", "adjacentFoe", "randomNormal" -> Aim.Pick(if (target == "adjacentFoe" || target == "randomNormal") foes else foes + ally)
        "adjacentAlly" -> Aim.Pick(ally)
        "adjacentAllyOrSelf" -> Aim.Pick(ally + user)
        else -> Aim.None
    }.let { if (it is Aim.Pick && it.options.size <= 1) (if (it.options.isEmpty()) Aim.None else Aim.All(it.options)) else it }
}
