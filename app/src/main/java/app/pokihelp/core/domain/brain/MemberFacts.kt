package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.intimidateBoosts
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.calc.attackForm
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.slotStats

/** One speed-control source of a member: "Tailwind" 1.0. Trick Room is flagged so the scorer can halve it. */
data class SpeedSource(val label: String, val credit: Double, val trickRoom: Boolean = false, val item: Boolean = false)

/** A Pokémon as it fights: by its Mega's name when it holds its stone, else by its species ("Garchomp" and "Mega Garchomp Z" are two foes). */
private fun battleName(species: Species, form: Species): String = displayName(if (form.isMega) form else species)

/** [Member.name] for a bare [slot]; empty for an empty one. A line about the species itself (a row title, who learns what) uses [displayName]. */
fun battleName(data: GameData, slot: TeamSlot): String {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return slot.speciesId.orEmpty()
    return battleName(species, battleSpecies(data, slot) ?: species)
}

/**
 * Everything the brain needs to know about one (species, build), computed once (spec 5.2). [cells]: the duel value
 * (1 wins, 0.5 speed tie, 0 loses) against each scored threat, in threat order; empty for threats themselves. Against a threat with
 * several sets ([foeSets]) it is their share-weighted mean, so read a cell with [beats], [loses] or [answerOf], never `== 0.0`.
 */
class Member internal constructor(
    val slot: TeamSlot,
    val species: Species,
    val form: Species,
    val ability: String?,
    val stats: Stats,
    val moves: List<Move>,
    internal val data: GameData,
    /** Stages a teammate handed it ([HandUp]), by [STAGED]; null as it comes in. */
    internal val raise: Stages? = null,
) {
    /** Set once by the brain that owns this member; read only after that. */
    var cells: DoubleArray = DoubleArray(0)
        internal set
    /** [cells] with Speed order reversed (Trick Room); same hits, so it costs no extra damage maths. */
    var cellsTr: DoubleArray = DoubleArray(0)
        internal set
    /**
     * [cells] and [cellsTr] with [drawback] lifted by a partner, set only when the drawback changes duels ([Drawback.inDuels]);
     * [cells] themselves are the duels with the drawback on, as on its own.
     */
    var liftedCells: DoubleArray? = null
        internal set
    var liftedCellsTr: DoubleArray? = null
        internal set
    /**
     * [cells] and [cellsTr] in the weather it is made for ([ownWeather]: Swift Swim or Electro Shot in rain, Chlorophyll in sun), set only for
     * such a member; read when a teammate sets that weather (coordinator 2026-12-27).
     */
    var weatherCells: DoubleArray? = null
        internal set
    var weatherCellsTr: DoubleArray? = null
        internal set
    /** As a foe: its common sets, the top one (this member) first. Empty when it is judged on one set, as every real set is. */
    var foeSets: List<FoeVariant> = emptyList()
        internal set(v) { field = v; setsKey = if (v.size < 2) null else SetsKey(v.map { it.member.slot }) }
    /** The builds of [foeSets] for the shared duel cache; null with one set. */
    internal var setsKey: SetsKey? = null
        private set
    /** What a teammate can hand it, by the teammate's build ([handUp]), and its duels once it has been handed that. */
    internal val handUps = java.util.concurrent.ConcurrentHashMap<TeamSlot, java.util.Optional<HandUp>>()
    private val raisedCells = java.util.concurrent.ConcurrentHashMap<Stages, Array<DoubleArray>>()
    /** Works out [raisedCells]; set by the brain that owns this member. */
    internal var raisedDuels: ((Member) -> Array<DoubleArray>)? = null
    /** The foes, by place, its Final Gambit takes along ([tradesWith]); set by the brain that owns it, null without the move. */
    internal var trades: BooleanArray? = null

    /** The same Pokémon with [by] on it. */
    internal fun raisedBy(by: Stages): Member = Member(slot, species, form, by.ability ?: ability, stats, if (by.crits) moves.map { it.copy(willCrit = true) } else moves, data, by)

    /** Its duels after one use of a set-up move of its own, by move. Empty when it has none. */
    internal val afterSetUp: List<Pair<Move, Array<DoubleArray>>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        moves.mapNotNull { mv -> ownSetUp(mv)?.let(::cellsRaised)?.let { mv to it } }
    }

    /** [cells] and [cellsTr] with [by] on it. */
    internal fun cellsRaised(by: Stages): Array<DoubleArray>? = raisedDuels?.let { duels -> raisedCells[by] ?: duels(raisedBy(by)).also { raisedCells[by] = it } }

    /** Its numbers in [HitCache]. */
    @Volatile internal var hitId: HitCache.Id? = null
    @Volatile internal var hitIdIntimidated: HitCache.Id? = null
    @Volatile internal var targetId: HitCache.Id? = null
    /** The weather that doubles its Speed (Swift Swim, Chlorophyll, Sand Rush, Slush Rush), or null. */
    val speedWeather: app.pokihelp.core.domain.damage.Weather? get() = WEATHER_SPEED[ability]
    /**
     * The weather it is made for: the one of its speed ability, else the one in which its Electro Shot or Solar Beam needs no charge turn.
     * Null when it needs none: a Power Herb or Mega Sol skips the charge, and Drizzle or Drought brings the weather along.
     */
    val ownWeather: FieldKind? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        (WEATHER_SPEED[ability]?.let(::fieldOf) ?: moves.firstNotNullOfOrNull { WEATHER_CHARGE_MOVES[it.id] }?.takeIf { slot.item != "powerherb" && ability != "megasol" })
            ?.takeIf { it != FIELD_SETTER_ABILITIES[ability] }
    }
    val id: String get() = species.id
    /** What every reason calls it ([battleName]): "Mega Garchomp Z" when it holds its stone. */
    val name: String get() = battleName(species, form)
    val types: List<String> get() = form.types
    val moveIds: Set<String> = moves.mapTo(HashSet()) { it.id }
    /** Damaging moves the calc supports (power above 0). */
    val damaging: List<Move> = moves.filter { it.category != "Status" && it.power > 0 }
    /** Damaging moves for coverage: [damaging] plus [VARIABLE_POWER]. */
    val coverage: List<Move> = moves.filter { it.category != "Status" && (it.power > 0 || it.id in VARIABLE_POWER) }
    val status: List<Move> = moves.filter { it.category == "Status" }
    /** Atk-based damaging moves at least as many as Sp. Atk ones; a tie goes to the higher stat. */
    val physical: Boolean = run {
        val p = coverage.count { it.category == "Physical" }
        val s = coverage.size - p
        if (p != s) p > s else stats.atk >= stats.spa
    }
    /** The stats it attacks with: Aegislash's are its Blade Forme's ([attackForm]). */
    val hitStats: Stats = attackForm(data, form).let { if (it === form) stats else slotStats(data, slot, it) ?: stats }
    val bulk: Double = stats.hp * (stats.def + stats.spd) / 2.0 / 1000.0
    val frail: Boolean get() = bulk < 14
    val bulky: Boolean get() = bulk >= 22
    /** It holds an Iron Ball: half Speed, and grounded (Ground moves hit a Flying type or a Levitate user). */
    val ironBall: Boolean get() = slot.item == IRON_BALL
    /** Base Speed as the speed plan reads it: the battle form's, halved by an Iron Ball. */
    val planSpeed: Int get() = if (ironBall) form.baseStats.spe / 2 else form.baseStats.spe
    /**
     * It wants Trick Room: slow by base Speed, or built for it (a Speed-lowering nature with no Speed points), or no faster in battle than a
     * plain base-60 Pokémon is ([SLOW_SPEED]).
     */
    val slow: Boolean get() = planSpeed <= SLOW_BASE_SPEED || builtSlow || speed <= SLOW_SPEED
    /** A Speed-lowering nature and no Speed points: its Speed is given up on purpose. */
    val builtSlow: Boolean get() = slot.nature.minus == app.pokihelp.core.domain.Stat.SPE && slot.sp.spe == 0
    val scarf: Boolean get() = slot.item == "choicescarf"
    /** Speed in battle: Choice Scarf and Iron Ball counted. */
    val speed: Int = effectiveSpeed(stats.spe, SpeedMods(stage = raise?.of(app.pokihelp.core.domain.Stat.SPE) ?: 0, scarf = slot.item == "choicescarf", ironBall = slot.item == IRON_BALL))
    val grounded: Boolean get() = ironBall || "Flying" !in form.types && ability != "levitate"
    /** Flying type or Levitate: only an Iron Ball grounds it. */
    val airborne: Boolean get() = "Flying" in form.types || ability == "levitate"
    val effectiveBst: Int = form.baseStats.total + (POWER_BONUS[ability] ?: 0)
    /** Effective BST as its base form (for a second Mega Stone holder, whose stone is wasted). */
    val baseEffectiveBst: Int = species.baseStats.total + (POWER_BONUS[battleAbility(slot, species)] ?: 0)
    val isMega: Boolean get() = form.isMega
    /**
     * Multiplier taken from each of [ALL_TYPES], ability counted; [typeOnly] without the ability. An Iron Ball grounds it, as the
     * calc does: Ground hits a Flying type as its other type, and Levitate stops nothing.
     */
    val typeOnly: DoubleArray = DoubleArray(ALL_TYPES.size) {
        val type = ALL_TYPES[it]
        val types = if (ironBall && type == "Ground") form.types - "Flying" else form.types
        if (types.isEmpty()) 1.0 else multiplier(data.typeChart, type, types)
    }
    val takes: DoubleArray = DoubleArray(ALL_TYPES.size) {
        val type = ALL_TYPES[it]
        val mod = if (ironBall && type == "Ground" && ability in FLOAT_ABILITIES) null else abilityTypeModifier(ability, type)
        typeOnly[it] * (mod ?: 1.0)
    }
    /** Best multiplier of [coverage] against each single type; empty when it has no damaging move. */
    val offense: DoubleArray = if (coverage.isEmpty()) DoubleArray(0)
    else DoubleArray(ALL_TYPES.size) { t -> coverage.maxOf { multiplier(data.typeChart, it.type, listOf(ALL_TYPES[t])) } }
    val spreadMoves: List<Move> = damaging.filter { it.target in SPREAD_TARGETS }
    val hasProtect: Boolean = PROTECT_MOVES.any { it in moveIds }
    val speedSources: List<SpeedSource> = buildList {
        val prankster = ability == "prankster"
        SPEED_CONTROL.forEach { (id, credit) ->
            val move = moves.firstOrNull { it.id == id } ?: return@forEach
            add(SpeedSource(move.name, credit + if (prankster && id in PRANKSTER_SPEED_MOVES) PRANKSTER_BONUS else 0.0, id == "trickroom"))
        }
        if (slot.item == "choicescarf") add(SpeedSource(data.itemsById["choicescarf"]?.name ?: "Choice Scarf", SCARF_CREDIT, item = true))
    }
    val sets: Map<FieldKind, Double> = buildMap {
        FIELD_SETTER_ABILITIES[ability]?.let { put(it, 1.0) }
        moves.forEach { m -> FIELD_SETTER_MOVES[m.id]?.let { if (it !in this) put(it, 0.5) } }
    }
    /** Field user weight per field, capped at 1 per member. */
    val uses: Map<FieldKind, Double> = FieldKind.entries.associateWith { f ->
        var w = 0.0
        FIELD_USER_ABILITIES[ability]?.let { (k, v) -> if (k == f) w += v }
        moves.forEach { m -> FIELD_USER_MOVES[m.id]?.forEach { (k, v) -> if (k == f) w += v } }
        FIELD_TYPE_USERS[f]?.let { u ->
            val ok = u.type in form.types && (!u.stab || coverage.any { it.type == u.type }) && (!u.grounded || grounded)
            if (ok) w += u.weight
        }
        w.coerceAtMost(1.0)
    }.filterValues { it > 0.0 }
    val roles: Set<Role> = buildSet {
        if (FAKE_OUT in moveIds) add(Role.FAKE_OUT)
        if (ability == INTIMIDATE) add(Role.INTIMIDATE)
        if (REDIRECT_MOVES.any { it in moveIds }) add(Role.REDIRECTION)
        if ("tailwind" in moveIds) add(Role.TAILWIND)
        if ("trickroom" in moveIds) add(Role.TRICK_ROOM)
        if (SPEED_DROP_MOVES.any { it in moveIds }) add(Role.SPEED_DROP)
        if (PARALYSIS_MOVES.any { it in moveIds }) add(Role.PARALYSIS)
        // Gale Wings (at full HP) and Triage raise moves too.
        if (damaging.any { effectivePriority(it, ability, 100.0, Terrain.NONE) > 0 && it.id != FAKE_OUT }) add(Role.PRIORITY)
        if (spreadMoves.isNotEmpty()) add(Role.SPREAD)
        if (hasProtect) add(Role.PROTECT)
        if (sets.keys.any { it.weather }) add(Role.WEATHER)
        if (sets.keys.any { !it.weather }) add(Role.TERRAIN)
        if (coverage.isNotEmpty()) add(if (physical) Role.PHYSICAL else Role.SPECIAL)
        if (coverage.count { it.id != FAKE_OUT } < 2) add(Role.SUPPORT)
        if (PERISH_SONG in moveIds) add(Role.PERISH_SONG)
        if (ability in TRAP_ABILITIES || TRAP_MOVES.any { it in moveIds }) add(Role.TRAP)
    }
    val support: Boolean get() = Role.SUPPORT in roles
    /** An attacker with an attack of its own type that moves first (Extreme Speed, Sucker Punch, Gale Wings) and Stat Points behind it; with [strikesOnGrass], Grassy Glide in Grassy Terrain too. */
    val strikesFirst: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { strikes(Terrain.NONE) }
    val strikesOnGrass: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { strikes(Terrain.GRASSY) }
    private fun strikes(terrain: Terrain): Boolean = !support && firstStrikes(terrain).isNotEmpty()
    /** Its attacks of its own type that move first in [terrain], with Stat Points behind them. */
    internal fun firstStrikes(terrain: Terrain): List<Move> = damaging.filter { it.id != FAKE_OUT && it.type in form.types && (if (it.category == "Physical") slot.sp.atk else slot.sp.spa) > 0 && effectivePriority(it, ability, 100.0, terrain, grounded) > 0 }
    /** Its ability's drawback (Slow Start, Truant, Defeatist), or null. */
    val drawback: Drawback? = drawbackOf(ability)
    /** Its part of a team's fit ([pickPlan], [teamWeather]), worked out once: the picks and Best 6 read it for every team they weigh. */
    val fitPart: FitPart by lazy(LazyThreadSafetyMode.PUBLICATION) { fitPartOf(this) }
    /** Its first move that removes an ally's ability ([ENABLER_MOVES] order), or null. */
    val enabler: Move? = ENABLER_MOVES.firstNotNullOfOrNull { id -> moves.firstOrNull { it.id == id } }

    /** The calc side of this member with [moveId]; Intimidate flagged so the attacker facing it loses an Atk stage. */
    fun side(data: GameData, moveId: String?): Side =
        Side(form.id, slot.nature, legalSp(data, slot.sp), (if (form.isMega) form.megaItem else slot.item?.takeIf { isCalcItem(data, it) }), moveId, intimidate = ability == INTIMIDATE)

    private val calcItem = (if (form.isMega) form.megaItem else slot.item?.takeIf { isCalcItem(data, it) })
    private val grounded0 = "Flying" !in form.types // the calc's own rule for the type; Levitate and the rest are read from the ability below
    /** The calc's attacker (attackerBattler with no stepper boost), with or without the foe's Intimidate. */
    val attacker: Battler = Battler(form.types, hitStats, boosts = raise?.map.orEmpty(), item = calcItem, grounded = grounded0, ability = ability, timesHit = raise?.hits ?: 0)
    val attackerIntimidated: Battler = attacker.copy(boosts = intimidateBoosts(ability).let { raise?.plus(it) ?: it })
    /** The calc's defender (defenderBattler). */
    val defender: Battler = Battler(form.types, stats, boosts = raise?.map.orEmpty(), item = calcItem, grounded = grounded0, ability = ability)

    fun takesFrom(type: String): Double = takes[ALL_TYPES.indexOf(type)]
}

/**
 * The cells to read: the reversed ones for a slow member when the team sets Trick Room, else the normal ones; with [lifted], the
 * ones without its drawback (a partner removes it), when they differ.
 */
fun Member.cellsIn(trickRoom: Boolean, lifted: Boolean = false, weather: Boolean = false): DoubleArray {
    val tr = trickRoom && slow
    if (weather) (if (tr) weatherCellsTr else weatherCells)?.let { return it }
    if (lifted) (if (tr) liftedCellsTr else liftedCells)?.let { return it }
    return if (tr) cellsTr else cells
}

/** [Member.cellsIn] on [team]: lifted when a teammate removes its drawback; in its own weather when the team sets it. */
fun Member.cellsOn(team: List<Member>, trickRoom: Boolean, doubles: Boolean): DoubleArray {
    val plain = cellsIn(trickRoom, drawbackLifted(this, team, doubles), teamSetsOwnWeather(this, team))
    if (!doubles) return plain
    return withPlan(plain, handUpFrom(team)?.let { cellsRaised(it.stages) }?.get(if (trickRoom && slow) 1 else 0), trades)
}

/** True when someone on [team] sets the weather that doubles [m]'s Speed. */
fun teamSetsSpeedWeather(m: Member, team: List<Member>): Boolean {
    val f = m.speedWeather?.let(::fieldOf) ?: return false
    return team.any { f in it.sets }
}

/** True when someone on [team] sets the weather [m] is made for ([Member.ownWeather]). */
fun teamSetsOwnWeather(m: Member, team: List<Member>): Boolean = m.ownWeather?.let { f -> team.any { f in it.sets } } == true

/** [m]'s own weather when [team] sets it, for its duels on that team; else null. */
fun ownWeatherOn(m: Member, team: List<Member>): app.pokihelp.core.domain.damage.Weather? = if (teamSetsOwnWeather(m, team)) m.ownWeather?.let(::weatherOf) else null

internal fun fieldOf(w: app.pokihelp.core.domain.damage.Weather): FieldKind? = FieldKind.entries.firstOrNull { it.weather && weatherOf(it) == w }

internal fun weatherOf(f: FieldKind): app.pokihelp.core.domain.damage.Weather? = when (f) {
    FieldKind.SUN -> app.pokihelp.core.domain.damage.Weather.SUN
    FieldKind.RAIN -> app.pokihelp.core.domain.damage.Weather.RAIN
    FieldKind.SAND -> app.pokihelp.core.domain.damage.Weather.SAND
    FieldKind.SNOW -> app.pokihelp.core.domain.damage.Weather.SNOW
    else -> null
}

/** The ability a member battles with: the Mega's own, else the build's, else its only one. Null: there is a choice nobody made yet. */
fun battleAbility(slot: TeamSlot, form: Species): String? =
    if (form.isMega) form.abilities.slot0 else slot.ability ?: abilityIds(form).singleOrNull()

/** Member facts for a filled slot whose species is in the data, else null. */
fun memberFacts(data: GameData, slot: TeamSlot): Member? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val form = battleSpecies(data, slot) ?: return null
    // A move it can't learn earns nothing, as one missing from the data: the team page flags both as rule breaks.
    val moves = slot.moves.mapNotNull { it?.let(data.movesById::get) }.filter { it.id in species.learnset }.distinctBy { it.id }
    val stats = slotStats(data, slot, form) ?: return null
    return Member(slot, species, form, battleAbility(slot, form), stats, moves, data)
}

/**
 * An owned build made safe for this data (spec 5.2): unlearnable or unknown moves dropped, an impossible ability becomes
 * slot 0, SP clamped, unknown and not-in-Champions items dropped. Each drop is an INFO reason.
 */
fun cleanBuild(data: GameData, slot: TeamSlot): Pair<TeamSlot, List<Reason>> {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return slot to emptyList()
    val notes = mutableListOf<Reason>()
    val moves = slot.moves.map { id ->
        if (id == null) return@map null
        val move = data.movesById[id]
        when {
            move == null -> { notes += Reason("skip:move:$id", "Skipped a move that is not in this data"); null }
            id !in species.learnset -> { notes += Reason("skip:move:$id", "Skipped ${move.name}: not learnable in this data"); null }
            else -> id
        }
    }
    val ability = slot.ability?.takeIf { it in abilityIds(species) } ?: species.abilities.slot0
    if (slot.ability != null && slot.ability != ability) {
        notes += Reason("skip:ability", "Skipped ${data.abilitiesById[slot.ability]?.name ?: slot.ability}: not one of its abilities here")
    }
    val sp = legalSp(data, slot.sp)
    if (sp != slot.sp) notes += Reason("skip:sp", "Stat Points trimmed to this regulation's limits")
    val item = slot.item?.takeIf { it in data.itemsById && it !in data.notInChampionsItems }
    if (slot.item != null && item == null) {
        notes += Reason("skip:item", "Skipped ${data.itemsById[slot.item]?.name ?: "an item"}: not in Champions")
    }
    return slot.copy(moves = moves, ability = ability, sp = sp, item = item) to notes
}
