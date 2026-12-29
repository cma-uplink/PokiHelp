package app.pokihelp.feature.tracker

import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import kotlin.math.roundToInt
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.turnsLeft as fieldTurnsLeft
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.PROTECT_MOVES
import app.pokihelp.core.domain.pro.SPEED_DROP_MOVES
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.teams.slotStats

/**
 * A Pokémon right now in the current game. [hp]: mine in HP, theirs in percent ([maxHp] 100). [stint]: moves since it came in.
 * [firstActTurn]: the first turn it can act after coming in (Fake Out works only then). [manualFrom]: its HP before an HP edit made
 * this turn, so a hit logged after the edit still reads the damage. [intimidated]: Intimidate drops it took since it came in;
 * [intimidateUsed]: its own Intimidate already went off this time in.
 */
data class MonNow(
    val hp: Int, val maxHp: Int, val status: Status = Status.NONE, val spe: Int = 0, val atk: Int = 0, val megaForm: String? = null,
    val itemGone: Boolean = false, val position: Int? = null, val moved: Boolean = false, val stint: Set<String> = emptySet(),
    val lastMove: String? = null, val lastMoveTurn: Int = 0, val firstActTurn: Int = 0, val manualFrom: Int? = null,
    val intimidated: Int = 0, val intimidateUsed: Boolean = false,
    /** Kept for the tiles and the log; the live numbers don't read these three. */
    val def: Int = 0, val spa: Int = 0, val spd: Int = 0,
) {
    /** The stage of [stat], one of [STAGES]. */
    fun stage(stat: String): Int = when (stat) { SPE -> spe; ATK -> atk; DEF -> def; SPA -> spa; else -> spd }
    fun withStage(stat: String, v: Int): MonNow = v.coerceIn(-6, 6).let { when (stat) { SPE -> copy(spe = it); ATK -> copy(atk = it); DEF -> copy(def = it); SPA -> copy(spa = it); SPD -> copy(spd = it); else -> this } }

    val fainted: Boolean get() = hp <= 0
    val active: Boolean get() = position != null && !fainted
}

/** [turns]: how many it lasts from [setTurn] on, when set by hand or by one of mine with the item for it; null = the effect's own. */
data class FieldEntry(val value: String, val setTurn: Int, val turns: Int? = null)

/** The longest an effect lasts: eight turns, as Light Clay and the weather rocks give. */
const val FIELD_TURNS_MAX = 8

/** The item that keeps an effect up for [FIELD_TURNS_MAX] turns, null for the ones no item helps. */
private fun longerWith(k: FieldKey, value: String): String? = when (k) {
    FieldKey.WEATHER -> when (value) { Weather.SUN.name -> "heatrock"; Weather.RAIN.name -> "damprock"; Weather.SAND.name -> "smoothrock"; Weather.SNOW.name -> "icyrock"; else -> null }
    FieldKey.TERRAIN -> "terrainextender"
    FieldKey.MY_REFLECT, FieldKey.MY_LIGHT_SCREEN, FieldKey.MY_VEIL -> "lightclay"
    else -> null
}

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
    val history: List<GameSummary>, val gameStart: List<Int>, val speedEvidence: List<Boolean>,
    /** Like [facts], but only what the games before the running one showed: no paste, nothing of this game. */
    val earlier: List<SeenFacts> = emptyList(),
) {
    /** Whether an earlier game showed something about the Speed of their [j]th. */
    fun earlierSpeedSeen(j: Int): Boolean = observations[j].take(gameStart[j]).any { it is Observation.Order }
    fun fieldState(doubles: Boolean): FieldState = fieldStateOf(field, doubles)
    fun turnsLeft(key: FieldKey): Int = field[key]?.let { fieldTurnsLeft(it.turns ?: key.turns, it.setTurn, turn) } ?: 0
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

/** Its first turn out, from when it came in (not from what was logged): logging every move is not required. */
fun firstTurnOut(m: MonNow, turn: Int) = turn <= m.firstActTurn

/** My Pokémon as the engine sees it on [turn]. */
fun myMonOf(slot: TeamSlot, m: MonNow, turn: Int) = MyMon(
    slot, mega = m.megaForm != null, hp = m.hp, maxHp = m.maxHp, speedStage = m.spe, paralyzed = m.status == Status.PARALYSIS,
    atkStage = m.atk, firstTurnOut = firstTurnOut(m, turn), protectedLastTurn = m.lastMove in PROTECT_MOVES && m.lastMoveTurn == turn - 1, itemGone = m.itemGone,
    intimidated = m.intimidated,
)

fun theirStateOf(m: MonNow, field: FieldState) = TheirSpeedState(
    stage = m.spe, tailwind = field.theirTailwind, paralyzed = m.status == Status.PARALYSIS, itemGone = m.itemGone,
    hpPercent = m.hp.toDouble(), mega = m.megaForm != null, intimidated = m.intimidated,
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
    val earlier = MutableList(n) { SeenFacts() }
    /** An earlier game is being replayed, not the paste and not the running game. */
    var past = false

    fun fact(j: Int, f: (SeenFacts) -> SeenFacts) {
        facts[j] = f(facts[j])
        if (past) earlier[j] = f(earlier[j])
    }

    fun reveal(j: Int, o: Observation) {
        if (o is Observation.MoveSeen) {
            if (past && o.moveId !in earlier[j].moves) earlier[j] = earlier[j].copy(moves = earlier[j].moves + o.moveId)
            if (o.moveId in facts[j].moves) return
            facts[j] = facts[j].copy(moves = facts[j].moves + o.moveId)
        }
        obs[j] += o
    }

    fun seeItem(j: Int, item: String?) {
        fact(j) { it.copy(item = item, itemKnown = true) }
        reveal(j, Observation.ItemSeen(item))
        // Item Clause: no other of theirs holds it.
        if (item != null) for (k in 0 until n) if (k != j && s.oppPreview[k] != null) obs[k] += Observation.ItemTaken(item)
    }

    fun seeAbility(j: Int, ability: String) {
        fact(j) { it.copy(ability = ability) }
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
        val games = s.games.ifEmpty { listOf(GameLog()) }
        var start = List(n) { 0 }
        var now: Game? = null
        games.forEachIndexed { gi, g ->
            val current = gi == games.lastIndex
            if (current) start = obs.map { it.size }
            past = !current
            now = Game(g, current).also { it.play() }
            if (!current) history += GameSummary(gi + 1, now!!.leads(), now!!.appeared.toList(), g.note)
        }
        val g = now!!
        val speedEvidence = obs.map { list -> list.any { it is Observation.Order } }
        return TrackerRead(g.mine, g.theirs, g.activeField(g.turn), g.turn, obs, facts, g.leads(), g.appeared.toList(), history, start, speedEvidence, earlier)
    }

    /** A move's snapshot: who was out and how, when it was used (order observations use the earlier move's moment). */
    class Snap(val field: FieldState, val mine: Map<Int, MyMon>, val theirs: Map<Int, TheirSpeedState>)
    class Used(val user: Ref, val moveId: String, val snap: Snap)

    /** [current]: the game being played; "one Mega per battle" facts stay in their own game (an earlier game's Mega says nothing now). */
    inner class Game(val g: GameLog, val current: Boolean) {
        val mine = s.slots.map { maxHpOf(data, it).let { hp -> MonNow(hp, hp) } }.toMutableList()
        val theirs = MutableList(n) { MonNow(100, 100) }
        val field = mutableMapOf<FieldKey, FieldEntry>()
        val appeared = linkedSetOf<Int>()
        var turn = 1
        /** Slots with nobody standing when this turn began (by side): whoever fills one came in before the turn, so it acts this turn. */
        val openSlots = mutableSetOf<Pair<Boolean, Int>>()
        var megaThisTurn = emptyMap<Ref, String>()
        /** Who came in since this turn began, the leads on turn 1: only their weather or terrain can have just started. */
        val entered = mutableSetOf<Ref>()

        fun side(mine: Boolean) = if (mine) this.mine else theirs
        fun mon(r: Ref) = side(r.mine).getOrNull(r.index)
        fun set(r: Ref, f: (MonNow) -> MonNow) { mon(r)?.let { side(r.mine)[r.index] = f(it) } }
        fun leads() = g.oppLeads.ifEmpty { appeared.take(positions(s.doubles)) }

        /** [intimidate] false: the leads, who all come in before any Intimidate goes off (see [play]). */
        fun enter(r: Ref, position: Int, intimidate: Boolean = true) {
            val list = side(r.mine)
            for (i in list.indices) if (list[i].position == position || i == r.index) list[i] = list[i].copy(position = null)
            // Switching in is the turn, and a replacement for a faint comes in at the end of it: either way it first acts next turn.
            val acts = if (openSlots.remove(r.mine to position)) turn else turn + 1
            // Stages, Intimidate drops included, go when it leaves: it starts fresh each time in.
            set(r) { it.copy(position = position, moved = false, stint = emptySet(), spe = 0, atk = 0, def = 0, spa = 0, spd = 0, firstActTurn = acts, manualFrom = null, intimidated = 0, intimidateUsed = false) }
            if (!r.mine) appeared += r.index
            entered += r
            if (intimidate) intimidate(r)
        }

        /** Its ability as far as we know: mine as built (a Mega's own), theirs once revealed or from its Mega. */
        fun knownAbility(r: Ref): String? {
            val m = mon(r) ?: return null
            m.megaForm?.let { return data.speciesById[it]?.abilities?.slot0 }
            if (!r.mine) return facts[r.index].ability
            val slot = s.slots[r.index]
            return slot.ability ?: slot.speciesId?.let(data.speciesById::get)?.let(::defaultAbility)
        }

        /**
         * [r] came in with Intimidate: every foe out takes a drop (what it does is up to the foe's ability, in the calc), once per
         * entry. A known Mirror Armor sends it back to [r].
         */
        fun intimidate(r: Ref) {
            val m = mon(r) ?: return
            if (!m.active || m.intimidateUsed || knownAbility(r) != "intimidate") return
            set(r) { it.copy(intimidateUsed = true) }
            val foes = side(!r.mine)
            for (i in foes.indices) if (foes[i].active) {
                val hit = Ref(!r.mine, i).let { t -> if (knownAbility(t) == "mirrorarmor") r else t }
                set(hit) { it.copy(intimidated = (it.intimidated + 1).coerceAtMost(6)) }
            }
        }

        /** Whether [r] is mine and still holds the item that makes [value] of [k] last longer. */
        fun lengthens(r: Ref, k: FieldKey, value: String) = r.mine && mon(r)?.itemGone == false && s.slots[r.index].item.let { it != null && it == longerWith(k, value) }

        /** The turns [value] of [k] lasts when [user]'s move sets it: more only with my own item, as a foe's is not known. */
        fun turnsBy(user: Ref, k: FieldKey, value: String): Int? = FIELD_TURNS_MAX.takeIf { lengthens(user, k, value) }

        /**
         * The same for an effect ticked in the Field sheet, which doesn't say who set it. Weather and terrain: one of mine that came in
         * this turn has the ability for it and no foe out can have it. A screen of mine: everyone of mine out who knows the move has the item.
         * In doubt it is the effect's own time.
         */
        fun turnsByHand(k: FieldKey, value: String): Int? {
            fun sets(ability: String?) = WEATHER_SETTERS[ability]?.name == value && k == FieldKey.WEATHER || TERRAIN_SETTERS[ability]?.name == value && k == FieldKey.TERRAIN
            val mineOut = mine.indices.filter { mine[it].active }.map { Ref(true, it) }
            val by = when (k) {
                FieldKey.WEATHER, FieldKey.TERRAIN -> mineOut.filter { it in entered && sets(knownAbility(it)) }
                FieldKey.MY_REFLECT -> mineOut.filter { "reflect" in s.slots[it.index].moves }
                FieldKey.MY_LIGHT_SCREEN -> mineOut.filter { "lightscreen" in s.slots[it.index].moves }
                FieldKey.MY_VEIL -> mineOut.filter { "auroraveil" in s.slots[it.index].moves }
                else -> emptyList()
            }
            if (by.isEmpty() || by.any { !lengthens(it, k, value) }) return null
            val foeCan = theirs.indices.any { j ->
                theirs[j].active && (knownAbility(Ref(false, j))?.let(::sets) ?: s.oppPreview[j]?.let(data.speciesById::get)?.let { sp ->
                    (listOf(sp) + megaForms(data, sp.id)).any { it.abilities.run { listOf(slot0, slot1, hidden) }.any(::sets) }
                } ?: true)
            }
            return if ((k == FieldKey.WEATHER || k == FieldKey.TERRAIN) && foeCan) null else FIELD_TURNS_MAX
        }

        fun activeField(t: Int) = field.filter { (k, e) -> (e.turns ?: k.turns) - (t - e.setTurn) > 0 }

        /** A Mega logged anywhere in this turn happened before its moves (it evolves at the start of the turn). */
        fun withMega(r: Ref, m: MonNow) = megaThisTurn[r]?.let { m.copy(megaForm = it) } ?: m

        fun snap(): Snap {
            val f = fieldStateOf(activeField(turn), s.doubles)
            val my = mine.withIndex().filter { it.value.active }.associate { (i, m) -> i to myMonOf(s.slots[i], withMega(Ref(true, i), m), turn) }
            val th = theirs.withIndex().filter { it.value.active }.associate { (j, m) -> j to theirStateOf(withMega(Ref(false, j), m), f) }
            return Snap(f, my, th)
        }

        fun openSlotsNow() {
            openSlots.clear()
            for ((isMine, list) in listOf(true to mine, false to theirs)) for (p in 0 until positions(s.doubles))
                if (list.none { it.position == p && it.active }) openSlots += isMine to p
        }

        fun play() {
            openSlotsNow() // the leads act on turn 1
            g.myLeads.forEachIndexed { p, i -> if (i in mine.indices) enter(Ref(true, i), p, intimidate = false) }
            g.oppLeads.forEachIndexed { p, j -> if (j in theirs.indices) enter(Ref(false, j), p, intimidate = false) }
            // All leads are out before their abilities go off.
            g.myLeads.forEach { i -> if (i in mine.indices) intimidate(Ref(true, i)) }
            g.oppLeads.forEach { j -> if (j in theirs.indices) intimidate(Ref(false, j)) }
            g.turns.forEachIndexed { ti, events ->
                turn = ti + 1
                if (ti > 0) entered.clear()
                openSlotsNow()
                megaThisTurn = events.filterIsInstance<LoggedEvent.Mega>().associate { it.ref to it.formId }
                for (side in listOf(mine, theirs)) for (i in side.indices) side[i] = side[i].copy(manualFrom = null)
                field.keys.retainAll(activeField(turn).keys)
                val used = mutableListOf<Used>()
                events.forEach { apply(it, used) }
            }
        }

        fun apply(e: LoggedEvent, used: MutableList<Used>) {
            when (e) {
                is LoggedEvent.Move -> move(e, used)
                is LoggedEvent.SwitchIn -> if (mon(e.ref) != null) enter(e.ref, e.position)
                is LoggedEvent.Hp -> set(e.ref) { it.copy(hp = e.hp.coerceIn(0, it.maxHp), manualFrom = it.manualFrom ?: it.hp) }
                is LoggedEvent.Item -> {
                    if (!e.ref.mine && e.seen && mon(e.ref) != null) seeItem(e.ref.index, e.itemId)
                    if (e.gone) set(e.ref) { it.copy(itemGone = true) }
                }
                is LoggedEvent.Ability -> if (!e.ref.mine && mon(e.ref) != null) {
                    seeAbility(e.ref.index, e.abilityId)
                    // Their Intimidate is shown as it comes in: logged before it moved, it went off on this entry.
                    if (mon(e.ref)?.stint?.isEmpty() == true) intimidate(e.ref)
                }
                is LoggedEvent.Mega -> if (mon(e.ref) != null) {
                    set(e.ref) { it.copy(megaForm = e.formId) }
                    if (!e.ref.mine) {
                        reveal(e.ref.index, Observation.MegaEvolved(e.formId))
                        if (current) for (k in 0 until n) if (k != e.ref.index && s.oppPreview[k] != null) obs[k] += Observation.MegaElsewhere
                    }
                }
                is LoggedEvent.SetStatus -> set(e.ref) { it.copy(status = e.status) }
                is LoggedEvent.Stage -> set(e.ref) { it.withStage(e.stat, e.value) }
                is LoggedEvent.Field -> FieldKey.of(e.key)?.let { k -> if (e.value == null) field.remove(k) else field[k] = FieldEntry(e.value, turn, e.left?.coerceIn(1, FIELD_TURNS_MAX) ?: turnsByHand(k, e.value)) }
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
                // HP edited on the card before the hit was logged: the hit's damage counts from the HP before that edit.
                val before = if (after != null && after == target.hp && target.manualFrom != null) target.manualFrom else target.hp
                if (after != null) {
                    val burnt = user.status == Status.BURN && m?.category == "Physical" // the calc doesn't model burn: a burnt hit would mislead
                    if (damaging && t !in e.calculatedFor && t.mine != e.user.mine && !burnt && after < before) {
                        if (e.user.mine) snap.mine[e.user.index]?.let { me ->
                            val state = snap.theirs[t.index]?.copy(hpPercent = before.toDouble()) ?: theirStateOf(target.copy(hp = before), snap.field)
                            obs[t.index] += Observation.TookHit(me, e.moveId, snap.field, e.crit, spread, before.toDouble(), after.toDouble(), state)
                        } else snap.mine[t.index]?.let { me ->
                            val state = snap.theirs[e.user.index] ?: theirStateOf(user, snap.field)
                            obs[e.user.index] += Observation.DealtHit(me.copy(hp = before), e.moveId, snap.field, e.crit, spread, before - after.coerceAtLeast(0), state)
                        }
                    }
                    set(t) { it.copy(hp = after.coerceIn(0, it.maxHp), manualFrom = null) }
                }
                // Icy Wind / Electroweb: a target whose HP didn't drop (Protect, immunity) keeps its Speed.
                if (e.moveId in SPEED_DROP_MOVES && t.mine != e.user.mine && (after == null || after < before)) set(t) { it.copy(spe = (it.spe - 1).coerceAtLeast(-6)) }
            }
            if (!e.missed) when {
                e.moveId == "trickroom" -> if (FieldKey.TRICK_ROOM in activeField(turn)) field.remove(FieldKey.TRICK_ROOM) else field[FieldKey.TRICK_ROOM] = FieldEntry(ON, turn)
                else -> fieldFromMove(e.moveId, e.user.mine)?.let { (k, v) -> field[k] = FieldEntry(v, turn, turnsBy(e.user, k, v)) }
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

/** The move a Move sheet shows after a restore: the HP step it led to may be gone ([hitOpen] false). */
fun shownMove(move: String?, hitOpen: Boolean, aim: Aim?): String? = move?.takeIf { hitOpen || aim is Aim.Pick }

/**
 * The HP step of the Move sheet: one number per target ([hp]: their percent, my HP), starting at the calculated one. [touched]: the
 * targets whose number the user set, so what is saved for them was seen in the game. [missed] logs no HP at all.
 */
data class HitEntry(
    val user: Ref, val moveId: String, val targets: List<Ref>, val hp: Map<Ref, Int> = emptyMap(), val crit: Boolean = false, val missed: Boolean = false, val touched: Set<Ref> = emptySet(),
) {
    fun set(target: Ref, value: Int, max: Int) = copy(hp = hp + (target to value.coerceIn(0, max)), touched = touched + target, missed = false)
    /** The calculated numbers, for the targets the user has not touched. */
    fun calculated(from: Map<Ref, Int>) = copy(hp = hp + from.filterKeys { it !in touched })
    fun event() = LoggedEvent.Move(user, moveId, targets, if (missed) emptyList() else targets.map { hp[it] }, crit = crit, missed = missed,
        calculatedFor = if (missed) emptyList() else targets.filter { it !in touched && it in hp })
}

/** The HP [max] a hit of [low] to [high] percent leaves of [now], in the middle of its range. */
fun hpAfter(now: Int, max: Int, low: Double, high: Double): Int = (now - (low + high) / 2 * max / 100).roundToInt().coerceIn(0, now)
