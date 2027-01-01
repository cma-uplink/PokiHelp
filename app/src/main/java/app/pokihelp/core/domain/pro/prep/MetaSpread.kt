package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.domain.readTogether
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SetContext
import app.pokihelp.core.domain.brain.WEATHER_SPEED
import app.pokihelp.core.domain.brain.duelOrder
import app.pokihelp.core.domain.brain.hitChance
import app.pokihelp.core.domain.brain.repairSet
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.firstTrue
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats
import kotlin.math.roundToInt

/**
 * What a spread is for (owner 2026-12-27, "Optimize vs meta"). The Calc offers the first three as Attack, Balanced and Bulk; the team
 * screen offers all five.
 * - [OFFENSE]: win the most KO races against the top foes (fewer hits to KO, or the same hits and moving first; misses
 *   counted), then the most KOs. Full points in the stat it attacks with; its nature raises that stat and, outside Trick Room,
 *   it keeps the Speed it has (those two hold for Balanced too).
 * - [BALANCED]: the most KO races won plus the most foes that can't OHKO it, counted together, never with fewer OHKOs, KOs or KO
 *   races than the current spread.
 * - [DEFENSIVE]: not OHKO'd by the most foes, then not 2HKO'd, keeping KOs where the points allow.
 * - [STALL]: survive the most foes over 2 and 3 hits (Leftovers and Sitrus Berry counted), then 1 hit.
 * - [SUPPORT]: no points in an attacking stat; bulk first, then the Speed its job needs.
 */
enum class SpreadRole(val label: String) {
    OFFENSE("Hyper offense"), BALANCED("Balanced"), DEFENSIVE("Defensive"), STALL("Stall"), SUPPORT("Support"),
}

/** How Speed is read: plain, doubled under the team's Tailwind, or reversed under Trick Room (no Speed points then). */
enum class MetaSpeed { PLAIN, TAILWIND, TRICK_ROOM }

/**
 * One Pokémon to optimize. [me]: its calc side (battle form, item, ability, nature, SP); [moves]: its whole moveset (status moves
 * too: they rule out Choice items and decide whether Speed matters to a support). [teamWeather]: a teammate's weather, used as the
 * duels use it. [bannedItems]: items teammates hold (Item Clause). [speedNeeded]: a support whose job wants it to move first
 * (Tailwind, Icy Wind) counts foes it outspeeds; false for Fake Out and Trick Room supports.
 */
data class MetaSetup(
    val me: Side, val moves: List<String>, val speed: MetaSpeed, val doubles: Boolean = true, val teamWeather: Weather? = null,
    val bannedItems: Set<String> = emptySet(), val speedNeeded: Boolean = true,
    /** S4: pick the moveset too ("Keep my moves" off); false keeps [moves] as they are. */
    val chooseMoves: Boolean = false,
    /** What players run on it (live first): the move chooser's usage order and the Fit rules' "players run it". */
    val usage: app.pokihelp.core.domain.brain.SlotUsage? = null,
    /** The team's speed plan for the Fit rules (null: read from [speed]). */
    val plan: app.pokihelp.core.domain.brain.SpeedPlan? = null,
    /** Moves the chooser must keep (null: [keptMoves] of [moves]). */
    val keep: Set<String>? = null,
    /** Moves the chooser never brings in (the user's "Don't suggest" list); one the set has already may stay. */
    val bannedMoves: Set<String> = emptySet(),
    /** The item it holds stays, whatever it does for the counts. */
    val keepItem: Boolean = false,
    /** Its nature stays (the user locked it). */
    val keepNature: Boolean = false,
    /** The Choice items it may be given: those players run on it. The one it holds may stay. */
    val choiceItems: Set<String> = app.pokihelp.core.domain.brain.usualChoiceItems(usage),
    /** The items players usually put on it: the others only come when none of these is free. Empty: not known, so any may come. */
    val usualItems: Set<String> = app.pokihelp.core.domain.brain.usualItems(usage),
)

/**
 * One foe for a plan, in battle terms. [myTier]: 1 OHKO, 2 2HKO, 0 neither (with [myMove], its range, KO chance and hit chance);
 * [theirTier]: how many of its best hits ([theirMove], top roll [theirMax] % of HP) it takes to KO us: 1, 2, 3, or 4 for more.
 */
data class FoeRow(
    val speciesId: String, val name: String,
    val myMove: String?, val myMin: Double, val myMax: Double, val myTier: Int, val myChance: Double, val myAccuracy: Double,
    val theirMove: String?, val theirMin: Double, val theirMax: Double, val theirTier: Int, val first: Boolean, val race: Boolean,
    val text: String,
)

/** A made spread and what it does against the foes. [firsts]: KO races won (or, for a support, foes it moves before). */
data class MetaPlan(
    val role: SpreadRole, val speciesId: String, val nature: Nature, val sp: Stats, val item: String?,
    val ohko: Int, val twoHko: Int, val notOhkod: Int, val notTwoHkod: Int, val notThreeHkod: Int, val firsts: Int, val foes: Int,
    val rows: List<FoeRow> = emptyList(),
    /** Its moveset (S4): the set's own unless the role picked new moves; [moveChanges] says which and why, [moveCost] what they give up. */
    val moves: List<String> = emptyList(), val moveChanges: List<MoveChange> = emptyList(), val moveCost: String? = null,
) {
    val beaten: Int get() = ohko + twoHko
    val spLeft: Int get() = 66 - sp.total
}

/** The plans per role, the current spread scored the same way ([now]), and what the search assumed. */
data class MetaOptimum(
    val plans: Map<SpreadRole, MetaPlan>, val now: MetaPlan, val speed: MetaSpeed, val lockedStone: String?, val notes: List<String>, val foes: Int,
)

/** A plan counts a foe as beaten when its best move KOs within that many hits at least this often, misses counted. */
const val META_KO_CHANCE = 0.5

private enum class DefItem { PLAIN, VEST, LEFTOVERS, SITRUS }

private fun defItemOf(item: String?): DefItem = when (item) {
    "assaultvest" -> DefItem.VEST; "leftovers" -> DefItem.LEFTOVERS; "sitrusberry" -> DefItem.SITRUS; else -> DefItem.PLAIN
}

/** 0: lowered, 1: neutral, 2: raised by [n]. */
private fun effect(n: Nature, s: Stat): Int = when (s) { n.plus -> 2; n.minus -> 0; else -> 1 }

/** A nature with exactly effect [e] on [s]; what it does to other stats doesn't matter to a table about [s]. */
private fun natureWith(s: Stat, e: Int): Nature = when (e) {
    1 -> Nature.SERIOUS
    2 -> Nature.entries.first { it.plus == s && it.minus != null }
    else -> Nature.entries.first { it.minus == s && it.plus != null }
}

private fun Stats.with(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

/** Type-boosting items by move type (×1.2 in the calc). */
private val TYPE_ITEMS = mapOf(
    "Fire" to "charcoal", "Water" to "mysticwater", "Grass" to "miracleseed", "Electric" to "magnet", "Ice" to "nevermeltice",
    "Fighting" to "blackbelt", "Poison" to "poisonbarb", "Ground" to "softsand", "Flying" to "sharpbeak", "Psychic" to "twistedspoon",
    "Bug" to "silverpowder", "Rock" to "hardstone", "Ghost" to "spelltag", "Dragon" to "dragonfang", "Dark" to "blackglasses",
    "Steel" to "metalcoat", "Normal" to "silkscarf", "Fairy" to "fairyfeather",
)

/** Items the counts read in full: damage boosts, Choice items, Assault Vest, Leftovers and Sitrus Berry. Any other held item stays. */
private val SCORED_ITEMS = setOf(
    "lifeorb", "expertbelt", "muscleband", "wiseglasses", "choiceband", "choicespecs", "choicescarf", "assaultvest", "leftovers", "sitrusberry",
) + TYPE_ITEMS.values

/** Moves that heal the user: a stall set with one of them is why Leftovers-style value counts. */
val RECOVERY_MOVES = setOf("recover", "roost", "slackoff", "softboiled", "moonlight", "morningsun", "synthesis", "strengthsap", "shoreup", "milkdrink", "wish", "drainpunch", "gigadrain", "hornleech", "drainingkiss", "matchagotcha", "leechseed")

/** Survives [n] hits of [d] from [hp] HP, Sitrus Berry (once, at half) and Leftovers (between hits) counted. */
private fun survives(n: Int, d: Int, hp: Int, item: DefItem): Boolean {
    var cur = hp
    var berry = item == DefItem.SITRUS
    for (i in 1..n) {
        cur -= d
        if (cur <= 0) return false
        if (berry && cur <= hp / 2) { cur += hp / 4; berry = false }
        if (item == DefItem.LEFTOVERS && i < n) cur = minOf(hp, cur + hp / 16)
    }
    return true
}

/** 1..4: the hits of [d] that KO [hp] (4 = more than 3). */
private fun theirTier(d: Int, hp: Int, item: DefItem): Int = when {
    d <= 0 -> 4
    !survives(1, d, hp, item) -> 1
    !survives(2, d, hp, item) -> 2
    !survives(3, d, hp, item) -> 3
    else -> 4
}

private class Foe(
    val set: ThreatSet, val species: Species, val side: Side, val field: Field, val speed: Int,
    /** Their strongest physical and special move on us (at most one each), and its priority. */
    val moves: List<Move>, val priority: Int, val sitrus: Boolean, val weather: Weather,
)

/** Offense table for one item: per foe, per my move, per nature effect on the move's stat, the least SP for a 2HKO and an OHKO (-1: never). */
private class Offense(val need1: Array<Array<IntArray>>, val need2: Array<Array<IntArray>>)

/** A bulk split of HP, Def and Sp. Def points (top level, not local: lint's type checks blow up on local classes in generics). */
private class Bulk(val hp: Int, val def: Int, val spd: Int)

/** One spread's counts against the foes; [races]: KO races won, [firsts]: foes it moves before, [firstSet]: which ones (bit per foe). */
private class Score(val ohko: Int, val two: Int, val n1: Int, val n2: Int, val n3: Int, val races: Int, val firsts: Int, val firstSet: Long) {
    val beaten get() = ohko + two
}

/** A candidate build and its counts. */
private class Cand(val nature: Nature, val sp: Stats, val item: String?, val score: Score)

/** One of my moves into a foe, for its row. */
private class Hit(val m: Move, val min: Double, val max: Double, val tier: Int, val chance: Double, val acc: Double)

/**
 * Optimize [s] against [threats] (the top N, live sets) for every role in [roles]. Exact damage from the calc's own path; a coarse-
 * to-fine search that only tries the Stat Points where something changes: an attacking value that reaches a new OHKO or 2HKO, a Speed
 * value that passes a foe, and per budget the bulk split that survives the most. Deterministic. Null when the species, move or foes
 * are missing. [progress] gets 0..1.
 */
fun optimizeVsMeta(
    data: GameData, s: MetaSetup, threats: List<ThreatSet>, roles: Collection<SpreadRole> = SpreadRole.entries,
    checkCancel: () -> Unit = {}, progress: (Float) -> Unit = {},
): MetaOptimum? {
    if (!s.chooseMoves) return optimizeCore(data, s, threats, roles, checkCancel, progress)
    // S4: the set as it is first (the "now" plan and every role's fallback), then each role's own moveset, kept only when it does
    // better on the role's own count, or as well with more of the role's moves' worth ([chooseMetaMoves]).
    var foes: List<Foe> = emptyList()
    var me0: Side? = null
    val steps = roles.size + 1
    val keep = optimizeCore(data, s, threats, roles, checkCancel, { progress(it / steps) }) { f, m -> foes = f; me0 = m } ?: return null
    val base = me0 ?: return keep
    val moveFoes = foes.map { MoveFoe(displayName(it.species), it.side, it.field, it.sitrus, it.speed, it.priority, it.moves) }
    val plans = LinkedHashMap(keep.plans)
    roles.forEachIndexed { k, role ->
        checkCancel()
        val pick = chooseMetaMoves(data, s, base, moveFoes, role, checkCancel)
        val now = keep.plans[role]
        if (pick.moves.toSet() == s.moves.filter { it in data.movesById }.toSet()) { progress((k + 2f) / steps); return@forEachIndexed }
        val firstAttack = pick.moves.firstOrNull { id -> data.movesById[id]?.let { app.pokihelp.core.domain.damage.calcSupports(it) } == true }
        val alt = optimizeCore(
            data, s.copy(me = s.me.copy(moveId = if (s.me.moveId in pick.moves) s.me.moveId else firstAttack ?: s.me.moveId, setMoves = pick.moves), moves = pick.moves),
            threats, setOf(role), checkCancel, { progress((k + 1 + it) / steps) }, foes,
        )?.plans?.get(role)
        if (alt != null && (now == null || roleBetter(role, alt, now, s.speedNeeded) > 0 || roleBetter(role, alt, now, s.speedNeeded) == 0 && pick.score > pick.nowScore)) {
            plans[role] = alt.copy(moves = pick.moves, moveChanges = pick.changes, moveCost = pick.cost)
        }
    }
    progress(1f)
    return keep.copy(plans = plans)
}

/** [a] against [b] on [role]'s own count ([roleKey]): positive when [a] does better. */
internal fun roleBetter(role: SpreadRole, a: MetaPlan, b: MetaPlan, speedNeeded: Boolean = true): Int {
    val x = roleKey(role, a, speedNeeded)
    val y = roleKey(role, b, speedNeeded)
    for (i in x.indices) if (x[i] != y[i]) return x[i].compareTo(y[i])
    return 0
}

/** The counts each role ranks by, in order, as the search's own key reads them from a finished plan. */
internal fun roleKey(role: SpreadRole, p: MetaPlan, speedNeeded: Boolean = true): List<Int> = when (role) {
    SpreadRole.OFFENSE -> listOf(p.firsts, p.beaten, p.ohko, p.notOhkod, p.notTwoHkod)
    SpreadRole.BALANCED -> listOf(p.firsts + p.notOhkod, p.firsts, p.beaten, p.ohko, p.notTwoHkod)
    SpreadRole.DEFENSIVE -> listOf(p.notOhkod, p.notTwoHkod, p.firsts, p.beaten, p.ohko)
    SpreadRole.STALL -> listOf(p.notTwoHkod, p.notThreeHkod, p.notOhkod, p.firsts, p.beaten)
    SpreadRole.SUPPORT -> if (speedNeeded) listOf(p.notOhkod, p.firsts, p.notTwoHkod, p.notThreeHkod) else listOf(p.notOhkod, p.notTwoHkod, p.notThreeHkod, p.firsts)
}

/**
 * The search for one fixed moveset ([MetaSetup.moves]). [prepared]: foes already read for the same Pokémon (S4 runs the search once per
 * moveset, and the foes never depend on its moves); [onFoes] gets the foes and its plain calc side.
 */
private fun optimizeCore(
    data: GameData, s: MetaSetup, threats: List<ThreatSet>, roles: Collection<SpreadRole>,
    checkCancel: () -> Unit, progress: (Float) -> Unit, prepared: List<Foe>? = null, onFoes: (List<Foe>, Side) -> Unit = { _, _ -> },
): MetaOptimum? {
    val rules = data.rules
    val per = rules.maxSpPerStat
    val total = rules.maxSpTotal
    val species = data.speciesById[s.me.speciesId] ?: return null
    val base = species.baseStats
    val myAbility = abilityOf(s.me, species)
    val me0 = s.me.copy(
        boost = 0, stages = emptyMap(), hits = null, status = app.pokihelp.core.domain.damage.Status.NONE, burned = false, hpPercent = 100, abilityOn = false,
        intimidated = 0, snarled = 0, allyAbility = null, intimidate = myAbility == "intimidate", fainted = 0, timesHit = 0, otherRaises = 0,
    )
    val setMoves = s.moves.mapNotNull(data.movesById::get).distinctBy { it.id }
    val myMoves = setMoves.filter { calcSupports(it) && it.id !in FIRST_TURN_MOVES && it.id in species.learnsetOrBase(data) }
    val statusMoves = setMoves.filter { it.category == "Status" }
    val notes = ArrayList<String>()
    val primary = (myMoves.firstOrNull { it.id == s.me.moveId } ?: myMoves.firstOrNull())?.let(::offenseStat)?.takeIf { it != Stat.DEF }
    // The attacking stats its moves use; the other one is free to lower.
    val used = myMoves.filter { it.id !in TARGET_ATTACK }.mapTo(HashSet()) { offenseStat(it) }
    val locked = species.megaItem?.takeIf { species.isMega }
    val choiceOk = statusMoves.isEmpty()
    // Final Gambit deals the user's HP and only trades when it moves first: every role keeps full HP and its Speed.
    val gambit = setMoves.any { it.id == "finalgambit" } && s.speed != MetaSpeed.TRICK_ROOM
    val hpKept = if (gambit) per else 0

    // --- Foes -------------------------------------------------------------------------------------------------------------------
    val myBaseSpeed = statsAt50(base, me0.sp, me0.nature, per).spe
    val foes = prepared ?: threats.mapNotNull { t ->
        val sp = battleSpecies(data, t.slot) ?: return@mapNotNull null
        val side = memberSide(data, t.slot, sp)
        val theirAbility = abilityOf(side, sp)
        val stats = slotStats(data, t.slot, sp) ?: return@mapNotNull null
        var their = stats.spe
        if (t.slot.item == "choicescarf") their = their * 3 / 2
        if (t.slot.item == "ironball") their /= 2
        val negate = myAbility in WEATHER_NEGATE || theirAbility in WEATHER_NEGATE
        val mineW = WEATHER_SETTERS[myAbility]
        val theirW = WEATHER_SETTERS[theirAbility]
        val weather = when {
            negate -> Weather.NONE
            s.teamWeather != null && theirW == null -> s.teamWeather
            mineW == null && s.teamWeather == null -> theirW ?: Weather.NONE
            theirW == null -> mineW ?: s.teamWeather ?: Weather.NONE
            else -> if (myBaseSpeed < their) (mineW ?: s.teamWeather!!) else theirW // the slower setter's stays
        }
        val mineT = TERRAIN_SETTERS[myAbility]
        val theirT = TERRAIN_SETTERS[theirAbility]
        val terrain = when {
            mineT == null -> theirT ?: Terrain.NONE
            theirT == null -> mineT
            else -> if (myBaseSpeed < their) mineT else theirT
        }
        if (weather != Weather.NONE && WEATHER_SPEED[theirAbility] == weather) their *= 2
        val field = Field(doubles = s.doubles, weather = weather, terrain = terrain)
        val ok = app.pokihelp.feature.calc.moveOptions(data, sp).filter { it.supported }.mapTo(HashSet()) { it.move.id }
        val theirMoves = t.slot.moves.filterNotNull().mapNotNull(data.movesById::get).filter { it.id in ok && calcSupports(it) && it.id !in FIRST_TURN_MOVES }
        // Their strongest physical and special move into a plain build of ours: the one we must survive in each category.
        fun hitOn(m: Move) = runCatching { damageOf(data, CalcInputs(side.copy(moveId = m.id), me0.copy(sp = Stats.ZERO, nature = Nature.SERIOUS, item = null), field)).max }.getOrDefault(0)
        val strong = listOf("Physical", "Special").mapNotNull { cat -> theirMoves.filter { it.category == cat && defenseStat(it) == if (cat == "Physical") Stat.DEF else Stat.SPD }.maxByOrNull(::hitOn) }
            .filter { hitOn(it) > 0 }
        val pri = strong.maxByOrNull(::hitOn)?.let { effectivePriority(it, theirAbility, 100.0, terrain) } ?: 0
        Foe(t, sp, side, field, their, strong, pri, t.slot.item == "sitrusberry", weather)
    }
    if (foes.isEmpty()) return null
    onFoes(foes, me0)
    val n = foes.size
    progress(0.05f)

    // --- Items ------------------------------------------------------------------------------------------------------------------
    fun usable(id: String?) = id == null || (id in data.itemsById && id !in data.notInChampionsItems && id !in s.bannedItems && data.species.none { it.megaItem == id })
    // An item whose job isn't damage or bulk (Air Balloon, White Herb, Focus Sash, Iron Ball…) was picked for a reason the counts
    // can't see: it stays.
    val kept = s.me.item?.takeIf { locked == null && usable(it) && (s.keepItem || it !in SCORED_ITEMS) }
    if (kept != null && kept !in SCORED_ITEMS) notes += "Item stays ${data.itemsById[kept]?.name ?: kept}: its effect isn't counted here"
    val items: List<String?> = if (locked != null) listOf(locked) else if (kept != null) listOf(kept) else {
        val current = s.me.item?.takeIf { usable(it) && (choiceOk || it !in CHOICE_ITEMS) }
        if (!choiceOk && s.me.item in CHOICE_ITEMS) notes += "Choice items left out: it runs ${statusMoves.first().name}"
        val physical = primary == Stat.ATK
        val offensive = buildList {
            add("lifeorb"); add("expertbelt"); add(if (physical) "muscleband" else "wiseglasses")
            myMoves.mapNotNull { TYPE_ITEMS[it.type] }.distinct().forEach(::add)
        }.filter(::usable).let { all -> all.filter { it in s.usualItems }.ifEmpty { all } }
        val choices = listOf(if (physical) "choiceband" else "choicespecs").filter { choiceOk && it in s.choiceItems && usable(it) }
        // Rank the offensive items by damage into the first foes with the main move, fully invested.
        val main = myMoves.firstOrNull { offenseStat(it) == primary }
        fun power(item: String): Double = if (main == null || primary == null) 0.0 else foes.take(8).sumOf { f ->
            checkCancel()
            val side = me0.copy(item = item, moveId = main.id, nature = natureWith(primary, 2), sp = Stats.ZERO.with(primary, per))
            damageOf(data, CalcInputs(side, f.side, f.field)).let { it.minPercent + it.maxPercent }
        }
        val bestOffensive = offensive.maxByOrNull(::power)
        val vest = listOf("assaultvest").filter { choiceOk && usable(it) }
        val stall = listOf("leftovers", "sitrusberry").filter(::usable)
        val brought = (listOfNotNull(bestOffensive) + choices + vest + stall).let { all -> if (s.usualItems.any(::usable)) all.filter { it in s.usualItems } else all }
        (listOf(current) + brought).distinct().ifEmpty { listOf(null) }
    }
    if (locked != null) notes += "Mega: item stays ${data.itemsById[locked]?.name ?: locked}"
    progress(0.1f)

    // --- My offense tables ------------------------------------------------------------------------------------------------------
    fun kos(side: Side, f: Foe, h: Int): Boolean {
        checkCancel()
        val d = damageOf(data, CalcInputs(side, f.side, f.field))
        if (d.effectiveness == 0.0) return false
        return d.koByUse(h, f.sitrus, accuracy = true)[h - 1] >= META_KO_CHANCE
    }
    val offenseByKey = HashMap<String, Offense>()
    val offenseOf = HashMap<String?, Offense>()
    val probe = myMoves.firstOrNull { offenseStat(it) == primary }
    // The held item gets its tables even when it isn't a candidate (Choice on a Protect set, a teammate's item), so "now" reads true.
    val tableItems = (items + s.me.item).distinct()
    tableItems.forEachIndexed { idx, item ->
        // Items that change no damage share one table (Leftovers, Sitrus Berry, Assault Vest share the plain one).
        val key = if (probe == null || primary == null) "none" else foes.take(3).joinToString("|") { f ->
            val side = me0.copy(item = item, moveId = probe.id, nature = Nature.SERIOUS, sp = Stats.ZERO.with(primary, per))
            damageOf(data, CalcInputs(side, f.side, f.field)).hits.joinToString(",") { it.rolls.last().toString() }
        }
        offenseOf[item] = offenseByKey.getOrPut(key) {
            val need1 = Array(n) { Array(myMoves.size) { IntArray(3) { -1 } } }
            val need2 = Array(n) { Array(myMoves.size) { IntArray(3) { -1 } } }
            foes.withIndex().toList().readTogether(checkCancel) { (fi, f) ->
                myMoves.forEachIndexed { mi, m ->
                    val st = offenseStat(m)
                    for (e in 0..2) {
                        if (st == primary) {
                            if (e == 0 && me0.nature.minus != primary) continue // never searched: a nature lowering the main stat
                            fun side(v: Int) = me0.copy(item = item, moveId = m.id, nature = natureWith(st, e), sp = me0.sp.with(st, v))
                            val two = firstTrue(0, per) { kos(side(it), f, 2) } ?: continue
                            need2[fi][mi][e] = two
                            need1[fi][mi][e] = firstTrue(two, per) { kos(side(it), f, 1) } ?: -1
                        } else {
                            // A move on another stat (or Foul Play): its points stay as they are; only the nature's effect changes.
                            val side = me0.copy(item = item, moveId = m.id, nature = if (m.id in TARGET_ATTACK) me0.nature else natureWith(st, e))
                            if (kos(side, f, 2)) { need2[fi][mi][e] = 0; if (kos(side, f, 1)) need1[fi][mi][e] = 0 }
                        }
                    }
                }
            }
            Offense(need1, need2)
        }
        progress(0.1f + 0.35f * (idx + 1) / tableItems.size)
    }

    // --- Their damage tables: max damage per foe, per kept move, per nature effect and SP on the stat it hits --------------------
    // [defClass][foe][kept move][effect][sp]
    val dmg = HashMap<DefItem, Array<Array<Array<IntArray>>>>()
    val classes = listOf(DefItem.PLAIN) + listOf(DefItem.VEST).filter { v -> tableItems.any { defItemOf(it) == v } }
    for ((ci, c) in classes.withIndex()) {
        val plain = dmg[DefItem.PLAIN]
        dmg[c] = foes.indices.toList().readTogether(checkCancel) { fi ->
            val f = foes[fi]
            Array(f.moves.size) { ki ->
                val m = f.moves[ki]
                val st = defenseStat(m)
                if (c == DefItem.VEST && st == Stat.DEF) return@Array plain?.get(fi)?.get(ki) ?: Array(3) { IntArray(per + 1) }
                val byValue = HashMap<Int, Int>()
                Array(3) { e ->
                    val nature = natureWith(st, e)
                    IntArray(per + 1) { v ->
                        val sp = Stats.ZERO.with(st, v)
                        val value = statsAt50(base, sp, nature, per)[st]
                        byValue.getOrPut(value) {
                            val mine = me0.copy(nature = nature, sp = sp, item = if (c == DefItem.VEST) "assaultvest" else null)
                            damageOf(data, CalcInputs(f.side.copy(moveId = m.id), mine, f.field)).let { if (it.effectiveness == 0.0) 0 else it.max }
                        }
                    }
                }
            }
        }.toTypedArray()
        progress(0.45f + 0.35f * (ci + 1) / classes.size)
    }
    fun hpOf(h: Int) = base.hp + h + 75
    fun maxHit(c: DefItem, fi: Int, defE: Int, spdE: Int, def: Int, spd: Int): Int {
        val t = dmg.getValue(if (c == DefItem.VEST) DefItem.VEST else DefItem.PLAIN)[fi]
        var best = 0
        foes[fi].moves.forEachIndexed { ki, m ->
            val d = if (defenseStat(m) == Stat.DEF) t[ki][defE][def] else t[ki][spdE][spd]
            if (d > best) best = d
        }
        return best
    }

    // --- Bulk per budget: for each nature's (Def, Sp. Def) effects and defensive item, the split of B points that survives most -----
    val bulkCache = HashMap<Triple<Int, Int, DefItem>, Pair<Array<Bulk>, Array<Bulk>>>()
    fun bulkTables(defE: Int, spdE: Int, c: DefItem): Pair<Array<Bulk>, Array<Bulk>> = bulkCache.getOrPut(Triple(defE, spdE, c)) {
        val budget = 3 * per
        // Per foe and HP points: how many hits (0..3) it survives with each Def value, and with each Sp. Def value.
        val t = dmg.getValue(if (c == DefItem.VEST) DefItem.VEST else DefItem.PLAIN)
        fun hitsSurvived(d: Int, hp: Int): Int = (3 downTo 1).firstOrNull { survives(it, d, hp, c) } ?: 0
        val kDef = Array(n) { fi -> Array(per + 1) { h -> IntArray(per + 1) { v ->
            val d = foes[fi].moves.indices.filter { defenseStat(foes[fi].moves[it]) == Stat.DEF }.maxOfOrNull { t[fi][it][defE][v] } ?: 0
            if (d <= 0) 3 else hitsSurvived(d, hpOf(h))
        } } }
        val kSpd = Array(n) { fi -> Array(per + 1) { h -> IntArray(per + 1) { v ->
            val d = foes[fi].moves.indices.filter { defenseStat(foes[fi].moves[it]) == Stat.SPD }.maxOfOrNull { t[fi][it][spdE][v] } ?: 0
            if (d <= 0) 3 else hitsSurvived(d, hpOf(h))
        } } }
        // Per HP, points and 1..3 hits: the foes it survives that many of, one bit each, so a split is an "and" and a count.
        val words = (n + 63) / 64
        fun bits(k: Array<Array<IntArray>>) = Array(per + 1) { h -> Array(per + 1) { v -> LongArray(3 * words) { w ->
            var x = 0L
            for (fi in w / 3 * 64 until minOf(n, (w / 3 + 1) * 64)) if (k[fi][h][v] > w % 3) x = x or (1L shl (fi and 63))
            x
        } } }
        val bDef = bits(kDef)
        val bSpd = bits(kSpd)
        val shortBest = arrayOfNulls<Bulk>(budget + 1)
        val longBest = arrayOfNulls<Bulk>(budget + 1)
        val shortScore = LongArray(budget + 1) { -1 }
        val longScore = LongArray(budget + 1) { -1 }
        for (h in 0..per) {
            checkCancel()
            for (d in 0..per) for (p in 0..per) {
                val sum = h + d + p
                if (sum > total) continue
                var a = 0L; var b = 0L; var cc = 0L
                val x = bDef[h][d]
                val y = bSpd[h][p]
                for (w in 0 until words) {
                    a += java.lang.Long.bitCount(x[3 * w] and y[3 * w])
                    b += java.lang.Long.bitCount(x[3 * w + 1] and y[3 * w + 1])
                    cc += java.lang.Long.bitCount(x[3 * w + 2] and y[3 * w + 2])
                }
                val sh = a * 1_000_000 + b * 1_000 + cc
                val lo = b * 1_000_000 + cc * 1_000 + a
                if (sh > shortScore[sum]) { shortScore[sum] = sh; shortBest[sum] = Bulk(h, d, p) }
                if (lo > longScore[sum]) { longScore[sum] = lo; longBest[sum] = Bulk(h, d, p) }
            }
        }
        // Prefix: the best split within B points (fewer points on a tie).
        fun prefix(best: Array<Bulk?>, score: LongArray): Array<Bulk> {
            var cur = best[0]!!
            var sc = score[0]
            return Array(budget + 1) { b -> if (score[b] > sc) { sc = score[b]; cur = best[b]!! }; cur }
        }
        prefix(shortBest, shortScore) to prefix(longBest, longScore)
    }
    progress(0.85f)

    // --- Speed -----------------------------------------------------------------------------------------------------------------
    val tr = s.speed == MetaSpeed.TRICK_ROOM
    fun speedFrom(raw: Int, item: String?, fi: Int): Int {
        var v = raw
        if (item == "choicescarf") v = v * 3 / 2
        if (item == "ironball") v /= 2
        if (s.speed == MetaSpeed.TAILWIND) v *= 2
        val w = foes[fi].weather
        if (w != Weather.NONE && WEATHER_SPEED[myAbility] == w) v *= 2
        return v
    }
    fun mySpeed(nature: Nature, spe: Int, item: String?, fi: Int): Int = speedFrom(statsAt50(base, Stats.ZERO.with(Stat.SPE, spe), nature, per).spe, item, fi)

    // --- Scoring ---------------------------------------------------------------------------------------------------------------
    val keyMoves = myMoves.indices
    fun myTier(off: Offense, fi: Int, nature: Nature, sp: Stats): Pair<Int, Int> {
        var tier = 3
        var pri = Int.MIN_VALUE
        for (mi in keyMoves) {
            val m = myMoves[mi]
            val st = offenseStat(m)
            val e = effect(nature, st)
            val have = if (st == primary) sp[st] else 0
            val t = when {
                off.need1[fi][mi][e] in 0..have -> 1
                off.need2[fi][mi][e] in 0..have -> 2
                else -> 3
            }
            val p = effectivePriority(m, myAbility, 100.0, foes[fi].field.terrain)
            if (t < tier || t == tier && p > pri) { tier = t; pri = p }
        }
        return tier to (if (pri == Int.MIN_VALUE) 0 else pri)
    }
    fun score(nature: Nature, sp: Stats, item: String?): Score {
        val off = offenseOf.getValue(item)
        val c = defItemOf(item)
        val defE = effect(nature, Stat.DEF)
        val spdE = effect(nature, Stat.SPD)
        val hp = hpOf(sp.hp)
        var o = 0; var t2 = 0; var a = 0; var b = 0; var cc = 0; var races = 0; var firsts = 0; var firstSet = 0L
        val raw = statsAt50(base, Stats.ZERO.with(Stat.SPE, sp.spe), nature, per).spe
        for (fi in 0 until n) {
            val (mt, mp) = myTier(off, fi, nature, sp)
            val tt = theirTier(maxHit(c, fi, defE, spdE, sp.def, sp.spd), hp, c)
            if (mt == 1) o++ else if (mt == 2) t2++
            if (tt >= 2) a++
            if (tt >= 3) b++
            if (tt >= 4) cc++
            val order = duelOrder(mp, foes[fi].priority, speedFrom(raw, item, fi), foes[fi].speed, tr)
            val first = order == Order.FIRST
            if (first) { firsts++; if (fi < 64) firstSet = firstSet or (1L shl fi) }
            if (mt <= 2 && (mt < tt || mt == tt && first)) races++
        }
        return Score(o, t2, a, b, cc, races, firsts, firstSet)
    }
    fun key(role: SpreadRole, sc: Score): List<Int> = when (role) {
        // A KO only counts if it lands: KO races (fewer hits, or the same hits and moving first) lead, raw KOs break ties.
        SpreadRole.OFFENSE -> listOf(sc.races, sc.beaten, sc.ohko, sc.n1, sc.n2)
        SpreadRole.BALANCED -> listOf(sc.races + sc.n1, sc.races, sc.beaten, sc.ohko, sc.n2)
        SpreadRole.DEFENSIVE -> listOf(sc.n1, sc.n2, sc.races, sc.beaten, sc.ohko)
        SpreadRole.STALL -> listOf(sc.n2, sc.n3, sc.n1, sc.races, sc.beaten)
        SpreadRole.SUPPORT -> if (s.speedNeeded) listOf(sc.n1, sc.firsts, sc.n2, sc.n3) else listOf(sc.n1, sc.n2, sc.n3, sc.firsts)
    }
    fun cmpKeys(x: List<Int>, y: List<Int>): Int { for (i in x.indices) if (x[i] != y[i]) return x[i].compareTo(y[i]); return 0 }

    // Ties: under Trick Room a −Speed nature, then fewer Speed points, the item it holds, its nature, then more attack (attackers) or bulk.
    fun prefer(role: SpreadRole, x: Cand, y: Cand): Int {
        if (tr) { val a = x.nature.minus == Stat.SPE; val b = y.nature.minus == Stat.SPE; if (a != b) return if (a) 1 else -1 }
        if (x.sp.spe != y.sp.spe) return y.sp.spe.compareTo(x.sp.spe)
        if ((x.item == s.me.item) != (y.item == s.me.item)) return if (x.item == s.me.item) 1 else -1
        if ((x.nature == s.me.nature) != (y.nature == s.me.nature)) return if (x.nature == s.me.nature) 1 else -1
        val atkX = primary?.let { x.sp[it] } ?: 0
        val atkY = primary?.let { y.sp[it] } ?: 0
        val bulkX = x.sp.hp + x.sp.def + x.sp.spd
        val bulkY = y.sp.hp + y.sp.def + y.sp.spd
        val attacker = role == SpreadRole.OFFENSE || role == SpreadRole.BALANCED
        return if (attacker) compareValues(atkX, atkY).takeIf { it != 0 } ?: compareValues(bulkX, bulkY)
        else compareValues(bulkX, bulkY).takeIf { it != 0 } ?: compareValues(atkX, atkY)
    }
    // The other used attacking stat keeps its points; an unused one gets none.
    val secondary = used.filter { it != primary && it != Stat.DEF }
    val fixed = secondary.sumOf { me0.sp[it] }
    val nowItem = s.me.item
    val nowSpeed = statsAt50(base, Stats.ZERO.with(Stat.SPE, me0.sp.spe), me0.nature, per).spe
    val nowScore = score(me0.nature, me0.sp, nowItem)
    val best = HashMap<SpreadRole, Cand>()
    fun offer(role: SpreadRole, c: Cand) {
        // The attacking roles raise the stat they attack with; Balanced never gives up an OHKO, a KO or a KO race the spread has now.
        if (!s.keepNature && (role == SpreadRole.OFFENSE || role == SpreadRole.BALANCED) && primary != null && c.nature.plus != primary) return
        if (role == SpreadRole.BALANCED && (c.score.races < nowScore.races || c.score.ohko < nowScore.ohko || c.score.beaten < nowScore.beaten)) return
        // Hyper offense puts every point it can in the stat it attacks with (after the Speed it keeps).
        if (role == SpreadRole.OFFENSE && primary != null && c.sp[primary] < minOf(per, total - c.sp.spe - fixed - hpKept)) return
        // Outside Trick Room an attacker keeps the Speed it has: speed control, ties and creep matter in ways one-on-one counts miss.
        if (!tr && (gambit || role == SpreadRole.OFFENSE || role == SpreadRole.BALANCED) && statsAt50(base, Stats.ZERO.with(Stat.SPE, c.sp.spe), c.nature, per).spe < nowSpeed) return
        // Outside Trick Room no role gives up a foe it moves before now (a fast Pokémon kept slow for bulk loses its job);
        // Speed past the last of them may go to bulk.
        if (!tr && c.score.firstSet and nowScore.firstSet != nowScore.firstSet) return
        val cur = best[role]
        val k = cmpKeys(key(role, c.score), cur?.let { key(role, it.score) } ?: List(5) { -1 })
        if (cur == null || k > 0 || k == 0 && prefer(role, c, cur) > 0) best[role] = c
    }

    val natures = if (s.keepNature) listOf(me0.nature) else CHAMPIONS_NATURES.filter { nat ->
        val m = nat.minus
        // Never lower a stat its moves attack with; supports may lower either attacking stat.
        (m == null || m !in used || used.isEmpty())
    }
    fun spread(off: Int, spe: Int, bulk: Bulk, offFirst: Boolean, offAllowed: Boolean): Stats {
        var sp = Stats(bulk.hp, 0, bulk.def, 0, bulk.spd, spe)
        if (offAllowed) secondary.forEach { sp = sp.with(it, me0.sp[it]) }
        if (primary != null && offAllowed) sp = sp.with(primary, off)
        var left = total - sp.total
        val order = buildList {
            if (offFirst && primary != null && offAllowed) add(primary)
            add(Stat.HP)
            if (base.def <= base.spd) { add(Stat.DEF); add(Stat.SPD) } else { add(Stat.SPD); add(Stat.DEF) }
            if (!offFirst && primary != null && offAllowed) add(primary)
        }
        for (st in order) {
            if (left <= 0) break
            val add = minOf(left, per - sp[st])
            if (add > 0) { sp = sp.with(st, sp[st] + add); left -= add }
        }
        return sp
    }
    // Balanced falls back on the Attack build when nothing keeps every race, so Attack is always searched with it.
    val wanted = roles.toSet() + (if (SpreadRole.BALANCED in roles) setOf(SpreadRole.OFFENSE) else emptySet())
    // Bulk splits tried: the short-fight table with the rest on attack or on bulk (shared by Offense, Balanced and Defensive, so their
    // counts compare), and the long-fight table for Stall.
    val variants = buildList {
        add(false to true); add(false to false)
        if (SpreadRole.STALL in wanted) add(true to false)
    }
    for ((ni, nature) in natures.withIndex()) {
        checkCancel()
        val defE = effect(nature, Stat.DEF)
        val spdE = effect(nature, Stat.SPD)
        // The points that keep its current Speed with this nature, for the attacking roles (they never get slower outside Trick Room).
        val keepSpe = firstTrue(0, per) { statsAt50(base, Stats.ZERO.with(Stat.SPE, it), nature, per).spe >= nowSpeed }
        for (item in items) {
            // Speed values: none, its current Speed, and each foe's outspeed point with this item (Scarf, Iron Ball, Tailwind, weather).
            val speValues = if (tr) listOf(0) else (listOf(0) + listOfNotNull(keepSpe) + foes.indices.mapNotNull { fi ->
                firstTrue(0, per) { mySpeed(nature, it, item, fi) > foes[fi].speed }
            }).distinct().sorted()
            val off = offenseOf.getValue(item)
            val c = defItemOf(item)
            val (shortT, longT) = bulkTables(defE, spdE, c)
            val offValues = if (primary == null) listOf(0) else {
                val e = effect(nature, primary)
                val v = HashSet<Int>()
                v += 0
                v += per // Hyper offense: full investment
                for (fi in 0 until n) for (mi in keyMoves) {
                    if (offenseStat(myMoves[mi]) != primary) continue
                    off.need1[fi][mi][e].takeIf { it >= 0 }?.let(v::add)
                    off.need2[fi][mi][e].takeIf { it >= 0 }?.let(v::add)
                }
                v.sorted()
            }
            for (spe in speValues) for (o in offValues) {
                for (supportOnly in listOf(false, true)) {
                    if (supportOnly && SpreadRole.SUPPORT !in wanted) continue
                    val offPts = if (supportOnly) 0 else minOf(o, total - spe - fixed - hpKept)
                    if (offPts < 0) continue
                    if (supportOnly && o != 0) continue
                    val budget = total - offPts - spe - (if (supportOnly) 0 else fixed)
                    if (budget < 0) continue
                    // A support raises no attacking stat and lowers one (or Speed, under Trick Room).
                    if (supportOnly && (nature.plus == Stat.ATK || nature.plus == Stat.SPA ||
                            nature.minus != Stat.ATK && nature.minus != Stat.SPA && nature.minus != null && !(tr && nature.minus == Stat.SPE))) continue
                    var last: Stats? = null
                    for ((tableLong, offFirst) in variants) {
                        val bulk = if (gambit) Bulk(minOf(per, budget), 0, 0) else (if (tableLong) longT else shortT)[minOf(budget, longT.size - 1)]
                        val sp = spread(offPts, spe, bulk, offFirst, !supportOnly)
                        if (sp == last || Stat.entries.any { sp[it] !in 0..per } || sp.total > total) continue
                        last = sp
                        val cand = Cand(nature, sp, item, score(nature, sp, item))
                        if (supportOnly) offer(SpreadRole.SUPPORT, cand)
                        else for (role in wanted) if (role != SpreadRole.SUPPORT) offer(role, cand)
                    }
                }
            }
        }
        progress(0.85f + 0.14f * (ni + 1) / natures.size)
    }

    // --- Results ---------------------------------------------------------------------------------------------------------------
    val nowCand = Cand(me0.nature, me0.sp, nowItem, nowScore)
    fun rows(c: Cand): List<FoeRow> = foes.mapIndexed { fi, f -> row(data, f, fi, c.nature, c.sp, c.item, me0, myMoves, ::mySpeed, tr) }
    fun plan(role: SpreadRole, c: Cand) = MetaPlan(
        role, me0.speciesId, c.nature, c.sp, c.item, c.score.ohko, c.score.two, c.score.n1, c.score.n2, c.score.n3,
        if (role == SpreadRole.SUPPORT) c.score.firsts else c.score.races, n, rows(c), moves = s.moves,
    )
    val plans = LinkedHashMap<SpreadRole, MetaPlan>()
    for (role in roles) {
        // A role with nothing that meets its rules: Balanced takes the Attack build, else the spread it has stays.
        var c = best[role] ?: (if (role == SpreadRole.BALANCED) best[SpreadRole.OFFENSE] else null) ?: nowCand.takeIf { nowItem in items } ?: continue
        // Never worse than now on the role's own count (Support only when the current spread is a support one).
        val nowOk = role != SpreadRole.SUPPORT || primary == null || me0.sp[primary] == 0
        if (nowOk && nowItem in items && cmpKeys(key(role, nowScore), key(role, c.score)) > 0) c = nowCand
        // The spread must suit the moves (SetSense.kt); a role that is bulk by name may leave the attacking stat at 0.
        val set = TeamSlot(me0.speciesId, me0.ability, c.item, c.nature, c.sp, List(4) { s.moves.getOrNull(it) })
        val sound = repairSet(data, set, SetContext(keepItem = true, bulkRole = role in BULK_ROLES))
        if (sound != set) c = Cand(sound.nature, sound.sp, c.item, score(sound.nature, sound.sp, c.item))
        plans[role] = plan(role, c)
    }
    progress(1f)
    return MetaOptimum(plans, plan(SpreadRole.BALANCED, nowCand), s.speed, locked, notes, n)
}

/** Roles the user picks for bulk: they put nothing in attack by definition. */
private val BULK_ROLES = setOf(SpreadRole.DEFENSIVE, SpreadRole.STALL, SpreadRole.SUPPORT)

/** The species' moves, or its base form's for a Mega whose data lists none. */
private fun Species.learnsetOrBase(data: GameData): Set<String> =
    if (learnset.isNotEmpty()) learnset.toSet() else data.speciesById[baseSpecies.lowercase()]?.learnset?.toSet().orEmpty()

private fun pct(v: Double) = "${v.roundToInt()}%"

/** One foe in words, from the calc's own numbers for the final spread. */
private fun row(
    data: GameData, f: Foe, fi: Int, nature: Nature, sp: Stats, item: String?, me0: Side, myMoves: List<Move>,
    mySpeed: (Nature, Int, String?, Int) -> Int, tr: Boolean,
): FoeRow {
    val side = me0.copy(nature = nature, sp = sp, item = item)
    val name = displayName(f.species)
    // My best: the fewest hits at META_KO_CHANCE, then the higher chance, then more damage.
    val hits = myMoves.map { m ->
        val d = damageOf(data, CalcInputs(side.copy(moveId = m.id), f.side, f.field))
        val ko = if (d.effectiveness == 0.0) listOf(0.0, 0.0) else d.koByUse(2, f.sitrus, accuracy = true)
        val tier = when { ko[0] >= META_KO_CHANCE -> 1; ko[1] >= META_KO_CHANCE -> 2; else -> 0 }
        Hit(m, d.minPercent, d.maxPercent, tier, if (tier == 1) ko[0] else if (tier == 2) ko[1] else 0.0, hitChance(m, abilityOf(side, data.speciesById.getValue(side.speciesId))))
    }
    val mine = hits.minWithOrNull(compareBy<Hit>({ if (it.tier == 0) 9 else it.tier }, { -it.chance }, { -(it.min + it.max) }, { it.m.id }))
    val mineDefender = me0.copy(nature = nature, sp = sp, item = item)
    val theirs = f.moves.map { m -> m to damageOf(data, CalcInputs(f.side.copy(moveId = m.id), mineDefender, f.field)) }
        .filter { it.second.effectiveness > 0.0 }.maxByOrNull { it.second.max }
    val hp = mineDefender.let { statsAt50(data.speciesById.getValue(it.speciesId).baseStats, sp, nature, data.rules.maxSpPerStat).hp }
    val defItem = defItemOf(item)
    val tt = theirs?.let { theirTier(it.second.max, hp, defItem) } ?: 4
    val myPri = mine?.let { effectivePriority(it.m, abilityOf(side, data.speciesById.getValue(side.speciesId)), 100.0, f.field.terrain) } ?: 0
    val mySp = mySpeed(nature, sp.spe, item, fi)
    val first = duelOrder(myPri, f.priority, mySp, f.speed, tr) == Order.FIRST
    val mt = mine?.tier ?: 0
    val race = mt in 1..2 && (mt < tt || mt == tt && first)
    val acc = mine?.acc?.takeIf { it < 1.0 }?.let { "; ${(it * 100).roundToInt()}% to hit" }.orEmpty()
    val chance = mine?.chance?.takeIf { it < 0.995 }?.let { "; ${(it * 100).roundToInt()}% to KO" }.orEmpty()
    val off = when {
        mine == null -> "No damaging move into $name"
        mt == 1 -> "OHKOs $name with ${mine.m.name} (${pct(mine.min)}–${pct(mine.max)}$chance$acc)"
        mt == 2 -> "2HKOs $name with ${mine.m.name} (${pct(mine.min)}–${pct(mine.max)}$chance$acc)"
        mine.max <= 0.0 -> "$name is immune to its attacks"
        else -> "No 2HKO on $name: ${mine.m.name} ${pct(mine.min)}–${pct(mine.max)}"
    }
    val def = when {
        theirs == null -> "it can't hurt it"
        tt == 1 -> "its ${theirs.first.name} can OHKO (up to ${pct(theirs.second.maxPercent)})"
        else -> "survives its ${theirs.first.name} (top roll ${pct(theirs.second.maxPercent)})"
    }
    // Speed only when it decides the race: the same hits each.
    val speed = if (mt in 1..2 && mt == tt) {
        val room = if (tr) ", Trick Room" else ""
        if (first) " · moves first ($mySp vs ${f.speed}$room)" else " · moves second ($mySp vs ${f.speed}$room)"
    } else ""
    return FoeRow(
        f.species.id, name, mine?.m?.name, mine?.min ?: 0.0, mine?.max ?: 0.0, mt, mine?.chance ?: 0.0, mine?.acc ?: 1.0,
        theirs?.first?.name, theirs?.second?.minPercent ?: 0.0, theirs?.second?.maxPercent ?: 0.0, tt, first, race, "$off · $def$speed",
    )
}

/** "Beats 11 of the top 20 (OHKO 4, 2HKO 7) · Not OHKO'd by 15 of 20". */
fun metaSummary(p: MetaPlan, top: Int = p.foes): String =
    "Beats ${p.beaten} of the top $top (OHKO ${p.ohko}, 2HKO ${p.twoHko}) · Not OHKO'd by ${p.notOhkod} of ${p.foes}"

/** "Survives 2 hits from 9 …" for a stall plan, "Moves before 12 of 20" for a support, else the KO races won. */
fun metaSecondLine(p: MetaPlan): String? = when (p.role) {
    SpreadRole.STALL -> "Survives 2 hits from ${p.notTwoHkod} and 3 hits from ${p.notThreeHkod} of ${p.foes}"
    SpreadRole.SUPPORT -> "Moves before ${p.firsts} of ${p.foes}"
    else -> "Wins the KO race against ${p.firsts} of ${p.foes}"
}
