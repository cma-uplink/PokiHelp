package app.pokihelp.feature.teams

import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.calc.speciesAbilities
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.hasSets
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.core.domain.damage.fieldSetterOrder
import app.pokihelp.core.domain.damage.suckerPunchSure
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf

/** A member's verdict against the threat (spec 7). Ordinal order is the sort order. */
enum class Matchup(val label: String) { WINS("Wins"), SPEED_TIE("Speed tie"), LOSES("Loses") }

/**
 * One side's best hit. [uses]: the first use count with at least a 50% KO chance within [MAX_HITS] (spec ruling 17), else null.
 * [catch]: why it may not land this turn ([CHARGES_FIRST], [FAILS_IF_HIT]), in words to show with it, else null.
 */
data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?, val catch: String? = null) {
    /** Turns to that likely KO: a move that charges spends two turns on every use. */
    val turns: Int? get() = if (catch == CHARGES_FIRST) uses?.times(2) else uses
}

/** [Hit.turns] in a duel with a foe whose best hit is [theirs]: Focus Punch moves last, so it never lands while the foe can hit its user. */
fun Hit.turnsAgainst(theirs: Hit?): Int? = turns.takeUnless { catch == FAILS_IF_HIT && theirs != null }

/** Moves that fail when their user takes damage first. */
private val FAILS_WHEN_HIT = setOf("focuspunch")

/** Also in the tracker's live calcs. */
const val CHARGES_FIRST = "charges first"
const val FAILS_IF_HIT = "fails if hit first"

private fun catchOf(move: Move, item: String?, ability: String?, weather: Weather): String? = when {
    charges(move, weather, item, ability) -> CHARGES_FIRST
    move.id in FAILS_WHEN_HIT -> FAILS_IF_HIT
    else -> null
}

/** One team member against the threat: what it deals, what it takes, Speed, and the verdict. */
data class CounterRow(
    val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup,
    val member: Side, val index: Int, // the member's calc side and its slot index in the team
    val field: Field, // the weather and terrain the two bring
)

/** Spec ruling 16: a +nature and 32 SP on the better attacking stat (Atk on a tie), 32 Speed SP, 2 HP SP, no item (a Mega: its stone). */
fun threatSide(data: GameData, species: Species): Side {
    val physical = species.baseStats.atk >= species.baseStats.spa
    val sp = if (physical) Stats(2, 32, 0, 0, 0, 32) else Stats(2, 0, 0, 32, 0, 32)
    // A Mega holds its stone (Acrobatics and Poltergeist see an item); others hold nothing.
    return Side(speciesId = species.id, nature = if (physical) Nature.ADAMANT else Nature.MODEST, sp = legalSp(data, sp), item = species.megaItem.takeIf { species.isMega }, moveId = null)
}

/**
 * A team member as the calc sees it, as [species] (its Mega when it holds the stone). A Mega battles holding its stone. An ability
 * nobody chose is [assumedAbility]: never one that sets weather or terrain or changes Speed, as on the Speed tab.
 */
fun memberSide(data: GameData, slot: TeamSlot, species: Species): Side = Side(
    speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp),
    item = if (species.isMega) species.megaItem else slot.item?.takeIf { isCalcItem(data, it) },
    moveId = null, intimidate = slot.ability == "intimidate", ability = if (species.isMega) null else slot.ability ?: assumedAbility(species),
)

/** Abilities that set the field or change Speed: they count only when chosen, or when the Pokémon has no other. */
private val FIELD_OR_SPEED: Set<String> = WEATHER_SETTERS.keys + TERRAIN_SETTERS.keys +
    setOf("chlorophyll", "swiftswim", "sandrush", "slushrush", "surgesurfer", "unburden", "quickfeet", "protosynthesis", "quarkdrive", "slowstart")

/** The ability the calc counts while nobody chose one: its only one, else the likeliest ([defaultAbility]) that doesn't set the field or change Speed. */
fun assumedAbility(species: Species): String = speciesAbilities(species).let { own ->
    own.singleOrNull() ?: (listOf(defaultAbility(species)) + own).firstOrNull { it !in FIELD_OR_SPEED } ?: own.first() // every one sets the field: the calc still needs one
}

/** Why [moveId] may not land this turn when [user] uses it, or null. */
fun moveCatch(data: GameData, user: Side, moveId: String, field: Field): String? =
    data.movesById[moveId]?.let { catchOf(it, user.item, abilityOf(user, data.speciesById.getValue(user.speciesId)), field.weather) }

/** One move's [Hit] on this [field]: a single KO program run gives both the first use with any KO chance and the first likely one. */
fun moveHit(data: GameData, attacker: Side, moveId: String, defender: Side, field: Field): Hit {
    val move = data.movesById.getValue(moveId)
    val damage = damageOf(data, CalcInputs(attacker.copy(moveId = moveId), defender, field))
    val byUse = damage.koByUse(MAX_HITS, defender.item == "sitrusberry")
    return Hit(move, damage, koResultOf(byUse), byUse.indexOfFirst { it >= 0.5 }.takeIf { it >= 0 }?.plus(1), moveCatch(data, attacker, moveId, field))
}

/** Fewer uses wins; equal uses goes to whoever moves first; no KO at all loses. */
fun matchupOf(mine: Int?, theirs: Int?, order: Order): Matchup = when {
    mine == null -> Matchup.LOSES
    theirs == null || mine < theirs -> Matchup.WINS
    mine > theirs -> Matchup.LOSES
    order == Order.FIRST -> Matchup.WINS
    order == Order.TIE -> Matchup.SPEED_TIE
    else -> Matchup.LOSES
}

/** [attacker]'s best move into [defender] (see [strongestHit]), through the calc's own damage path and in [broughtField]; null when none hits. */
fun bestHit(data: GameData, attacker: Side, moveIds: List<String>, defender: Side, doubles: Boolean): Hit? =
    broughtField(data, attacker, defender, doubles).let { f -> strongestHit(moveIds.map { moveHit(data, attacker, it, defender, f) }) }

/**
 * The weather and terrain two Pokémon bring by being there: Mega Charizard Y never attacks without its sun. With a setter on each
 * side the last one to act keeps it: a Mega evolves after both are out, else the slower one.
 */
fun broughtField(data: GameData, a: Side, b: Side, doubles: Boolean): Field {
    val plain = Field(doubles = doubles)
    fun species(s: Side) = data.speciesById.getValue(s.speciesId)
    val setters = listOf(a, b).filter { s -> abilityOf(s, species(s)).let { it in WEATHER_SETTERS || it in TERRAIN_SETTERS } }
    if (setters.isEmpty()) return plain
    // fieldSetterOrder: the order the abilities go off (a Speed tie goes to the lower species id).
    val lastFirst = fieldSetterOrder(setters.sortedByDescending { it.speciesId }, { sideSpeed(data, CalcInputs(a, b, plain), it, false) }, { species(it).isMega })
        .reversed().map { abilityOf(it, species(it)) }
    return plain.copy(
        weather = lastFirst.firstNotNullOfOrNull(WEATHER_SETTERS::get) ?: Weather.NONE, terrain = lastFirst.firstNotNullOfOrNull(TERRAIN_SETTERS::get) ?: Terrain.NONE,
    )
}

/**
 * The fewest [Hit.turns] to a likely KO, then a hit that lands at once, then the highest max damage; a move with no likely KO ranks
 * after every one with, and Focus Punch after them all. Null when none hits.
 */
fun strongestHit(hits: List<Hit>): Hit? = hits.filter { it.damage.effectiveness > 0.0 }.minWithOrNull(STRONGEST)

/** [strongestHit]'s order, best first. */
val STRONGEST: Comparator<Hit> = compareBy({ it.catch == FAILS_IF_HIT }, { it.turns ?: Int.MAX_VALUE }, { it.catch != null }, { -it.damage.max })

private fun supportedMoves(data: GameData, species: Species): Set<String> =
    moveOptions(data, species).filter { it.supported }.mapTo(LinkedHashSet()) { it.move.id }

/**
 * The threat as the finder sees it: its calc side, the damaging moves it may use, and its Speed. [attacksEveryTurn]: its set has
 * two attacks or more besides Fake Out and no setup move ([suckerPunchSure]), so Sucker Punch into it lands.
 */
data class Threat(val side: Side, val moves: List<String>, val speed: Int, val attacksEveryTurn: Boolean = true)

/** Spec ruling 16's hard-hitting build ([threatSide]) using every supported damaging move it learns. */
fun defaultThreat(data: GameData, species: Species): Threat {
    val t = threatSide(data, species)
    return Threat(t, supportedMoves(data, species).toList(), slotStats(data, TeamSlot(speciesId = species.id, nature = t.nature, sp = t.sp))!!.spe)
}

/**
 * A full build as the threat (J2): its battle form (the Mega when it holds the stone), item, ability, nature and SP, and only its own
 * supported damaging moves. Speed counts a Choice Scarf. Null when the species is unknown.
 */
fun threatOf(data: GameData, slot: TeamSlot): Threat? {
    val species = battleSpecies(data, slot) ?: return null
    val stats = slotStats(data, slot, species) ?: return null
    val supported = supportedMoves(data, species)
    val all = slot.moves.filterNotNull().distinct().mapNotNull(data.movesById::get)
    val attacks = all.count { it.category != "Status" && it.id != FAKE_OUT }
    return Threat(
        memberSide(data, slot, species), slot.moves.filterNotNull().filter { it in supported }.distinct(),
        effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf")),
        attacksEveryTurn = suckerPunchSure(attacks, all.count { it.category == "Status" && it.id !in PROTECT_MOVES }, all.any { it.id in SETUP_MOVES }),
    )
}

/**
 * Every filled slot against [threat] (spec 7). Members use their saved build, their supported damaging moves and their item
 * when the calc models it; a member holding its Mega Stone is the Mega; a member with Intimidate lowers the threat's Attack;
 * Speed counts a Choice Scarf. Sorted: wins first, then fewer uses to KO, then more uses to be KO'd, then Speed.
 * [checkCancel] runs once per member, so a newer team can stop a long run.
 */
fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean, checkCancel: () -> Unit = {}): List<CounterRow> =
    countersAgainst(data, slots, defaultThreat(data, threat), doubles, checkCancel)

/** [findCounters] against any [Threat]; each row keeps its slot index and the member's calc side. */
fun countersAgainst(data: GameData, slots: List<TeamSlot>, threat: Threat, doubles: Boolean, checkCancel: () -> Unit = {}): List<CounterRow> {
    val t = threat.side
    return slots.mapIndexedNotNull { i, slot ->
        val species = battleSpecies(data, slot) ?: return@mapIndexedNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapIndexedNotNull null
        checkCancel()
        val member = memberSide(data, slot, species)
        val supported = supportedMoves(data, species)
        val dealt = bestHit(data, member, slot.moves.filterNotNull().filter { it in supported }.distinct(), t, doubles)
        val taken = bestHit(data, t, threat.moves, member, doubles)
        val speed = effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf"))
        val order = orderOf(speed, threat.speed, reversed = false)
        CounterRow(species, dealt, taken, speed, threat.speed, order, matchupOf(dealt?.turnsAgainst(taken), taken?.turnsAgainst(dealt), order), member, i, broughtField(data, member, t, doubles))
    }.sortedWith(
        compareBy<CounterRow>({ it.matchup.ordinal }, { it.dealt?.turns ?: Int.MAX_VALUE }, { -(it.taken?.turns ?: Int.MAX_VALUE) }, { -it.speed }),
    )
}

/** A usage entry's items that the data has and Champions allows, most used first, with their share (0..1). */
fun usageItems(mon: UsageMon?, data: GameData): List<Pair<Item, Double>> =
    mon?.items.orEmpty().sortedByDescending { it.p }
        .mapNotNull { s -> data.itemsById[s.id]?.takeIf { s.id !in data.notInChampionsItems }?.let { it to s.p } }

/**
 * [id]'s own usage entry (a Mega has its own), else null. A rank-only (live) entry without sets is null too: a rank alone is
 * no usage set, so callers fall back to [defaultBuild].
 */
fun usageMon(format: UsageFormat?, id: String): UsageMon? =
    format?.pokemon?.firstOrNull { it.id == id }?.takeIf { !format.rankOnly || hasSets(it) }

/**
 * A build for a Pokémon with no usage data: [threatSide]'s nature, SP and item, its first ability, and its four strongest supported
 * damaging moves, same-type first. A Mega is its base form holding the stone.
 */
fun defaultBuild(data: GameData, species: Species): TeamSlot {
    val t = threatSide(data, species)
    val base = if (species.isMega) data.speciesById[species.baseSpecies] ?: species else species
    val moves = moveOptions(data, species).filter { it.supported }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { -it.power })).take(MOVES_PER_SLOT).map { it.id }
    return TeamSlot(
        speciesId = base.id, ability = base.abilities.slot0, item = t.item, nature = t.nature, sp = t.sp,
        moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) },
    )
}

/** The most used real set for [id] ([topSet]) and true, else [defaultBuild] and false; null when [id] is unknown. */
fun prefillBuild(data: GameData, id: String, format: UsageFormat?): Pair<TeamSlot, Boolean>? {
    val species = data.speciesById[id] ?: return null
    return usageMon(format, id)?.let { topSet(it, data) }?.let { it to true } ?: (defaultBuild(data, species) to false)
}

/**
 * The full calc for a row: the threat's best move into the member, or, when the threat cannot hit it, the member's best move into
 * the threat. Null when neither side hits.
 */
fun calcInputsFor(row: CounterRow, threat: Side): CalcInputs? = when {
    row.taken != null -> CalcInputs(threat.copy(moveId = row.taken.move.id), row.member, row.field)
    row.dealt != null -> CalcInputs(row.member.copy(moveId = row.dealt.move.id), threat, row.field)
    else -> null
}
