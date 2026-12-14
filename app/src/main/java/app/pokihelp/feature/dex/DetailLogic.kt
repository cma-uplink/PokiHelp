package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.PokemonSample
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.GROUP_ORDER
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.domain.weaknessGroups
import java.util.Locale

enum class DetailTab(val label: String) {
    STATS("Stats"), USAGE("Usage"), COUNTERS("Counters"), MATCHUPS("Matchups"), MOVES("Moves"), ABILITIES("Abilities"),
}

enum class AbilitySlot(val label: String) { FIRST("Ability 1"), SECOND("Ability 2"), HIDDEN("Hidden") }

val MOVE_CATEGORIES = listOf("Physical", "Special", "Status")

/** [value] is the stat now; [zeroSp] is the same stat at 0 SP and neutral nature (the bar's base fill). */
data class StatRow(val stat: Stat, val value: Int, val zeroSp: Int, val base: Int)
data class AbilityRow(val id: String, val name: String, val desc: String, val slot: AbilitySlot)
data class UsageView(
    val regulation: String,
    val ladderUsage: Double,
    val brought: Double,
    val winRate: Double,
    val item: String,
    val ability: String,
    val moves: List<Move>,
)

data class DetailInputs(
    val speciesId: String,
    val shiny: Boolean = false,
    val tab: DetailTab = DetailTab.STATS,
    val sp: Stats = Stats.ZERO,
    val plus: Stat? = null,
    val minus: Stat? = null,
    val spStat: Stat = Stat.ATK,
    val moveType: String? = null,
    val categories: Set<String> = emptySet(),
    val openedId: String = speciesId, // shared-element key: stays the opened species while the form changes
)

data class DetailUiState(
    val inputs: DetailInputs,
    val species: Species,
    val name: String,
    val group: List<Species>,
    val stats: List<StatRow>,
    val bst: Int,
    val nature: Nature?,
    val spLeft: Int,
    val maxSpPerStat: Int,
    val maxSpTotal: Int,
    val matchups: List<Pair<Double, List<String>>>,
    val moves: List<Move>,
    val shownMoves: List<Move>,
    val moveTypes: List<String>,
    val abilities: List<AbilityRow>,
    val megaNotes: List<String>,
    val usage: UsageView?,
    val canOpenInCalc: Boolean,
    val favorite: Boolean,
) {
    /** The base form's id: favourites and the form switcher hang off it. */
    val rootId: String get() = group.first().id
}

/** The default forme plus its Megas. Other formes, and Megas whose base isn't in the data, stand alone. */
fun formGroup(data: GameData, species: Species): List<Species> {
    val baseId = species.baseSpecies
    val root = if (species.isMega) data.speciesById[baseId]?.takeIf { !it.isMega } else species
    if (root != null && root.id != baseId) return listOf(root)
    return listOfNotNull(root) + data.species.filter { it.isMega && it.baseSpecies == baseId }
}

/** "Base", "Mega", "Mega X", "Curly Mega"... */
fun formLabel(species: Species): String = if (!species.isMega) "Base" else species.forme.orEmpty().replace('-', ' ')

/** "Garchomp-Mega-Z" -> "Mega Garchomp Z"; other names stay as Showdown writes them. */
fun displayName(species: Species): String =
    if (!species.isMega) species.name else "Mega " + species.name.split('-').filter { it != "Mega" }.joinToString(" ")

fun dexNumber(num: Int): String = String.format(Locale.ROOT, "#%04d", num)

/** Sets [stat] to +10% ([mod] 1), −10% (-1) or neutral (0). HP is never changed by a nature. */
fun withNatureMod(plus: Stat?, minus: Stat?, stat: Stat, mod: Int): Pair<Stat?, Stat?> {
    if (stat == Stat.HP) return plus to minus
    val p = if (plus == stat) null else plus
    val m = if (minus == stat) null else minus
    return when (mod) {
        1 -> stat to m
        -1 -> p to stat
        else -> p to m
    }
}

fun natureMod(plus: Stat?, minus: Stat?, stat: Stat): Int = when (stat) {
    plus -> 1
    minus -> -1
    else -> 0
}

/** The real nature for a +/− pair, or null while only one side is set. */
fun natureOf(plus: Stat?, minus: Stat?): Nature? =
    if (plus == null || minus == null) null else Nature.entries.firstOrNull { it.plus == plus && it.minus == minus }

fun statRows(species: Species, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int): List<StatRow> {
    val now = statsAt50(species.baseStats, sp, plus, minus, maxSpPerStat)
    val zero = statsAt50(species.baseStats)
    return Stat.entries.map { StatRow(it, now[it], zero[it], species.baseStats[it]) }
}

/**
 * All five groups in [GROUP_ORDER], empty ones kept so the tab can say "None" (v1 matchups mock). Counts an ability only when
 * every ability the species can have does it ([damageTaken]), the same rule as Compare.
 */
fun matchupGroups(chart: TypeChart, species: Species): List<Pair<Double, List<String>>> {
    val found = weaknessGroups(ALL_TYPES.associateWith { damageTaken(chart, species, it) }).toMap()
    return GROUP_ORDER.map { it to found[it].orEmpty() }
}

/** Damaging moves first, STAB first, then strongest, then by name. */
fun learnsetMoves(data: GameData, species: Species): List<Move> =
    species.learnset.mapNotNull(data.movesById::get)
        .sortedWith(compareBy({ it.category == "Status" }, { it.type !in species.types }, { -it.power }, { it.name }))

/** No type and no categories selected means "all". */
fun filterMoves(moves: List<Move>, type: String?, categories: Set<String>): List<Move> =
    moves.filter { (type == null || it.type == type) && (categories.isEmpty() || it.category in categories) }

fun abilitySlot(species: Species, abilityId: String): AbilitySlot? = when (abilityId) {
    species.abilities.slot0 -> AbilitySlot.FIRST
    species.abilities.slot1 -> AbilitySlot.SECOND
    species.abilities.hidden -> AbilitySlot.HIDDEN
    else -> null
}

fun abilityRows(data: GameData, species: Species): List<AbilityRow> = with(species.abilities) {
    listOfNotNull(slot0 to AbilitySlot.FIRST, slot1?.let { it to AbilitySlot.SECOND }, hidden?.let { it to AbilitySlot.HIDDEN })
}.map { (id, slot) ->
    val a = data.abilitiesById[id]
    AbilityRow(id, a?.name ?: id, a?.desc.orEmpty(), slot)
}

/** Megas stay (their ability is their own); battle-only formes would only repeat their base. */
fun abilityHolders(data: GameData, abilityId: String): List<Pair<Species, AbilitySlot>> =
    data.species.filter { !it.isBattleOnly }.mapNotNull { s -> abilitySlot(s, abilityId)?.let { s to it } }

/** Megas and battle-only formes share their base's learnset, so they are left out. */
fun moveLearners(data: GameData, moveId: String): List<Species> =
    data.species.filter { it.battleOnly == null && moveId in it.learnset }

/** v1 abilities mock: "Mega Garchomp has Sand Force. Switch to Mega above to see it." */
fun megaNotes(data: GameData, group: List<Species>, species: Species): List<String> =
    if (species.isMega) emptyList() else group.filter { it.isMega }.map { m ->
        val ability = data.abilitiesById[m.abilities.slot0]?.name ?: m.abilities.slot0
        "${displayName(m)} has $ability. Switch to ${formLabel(m)} above to see it."
    }

fun usageView(sample: PokemonSample?, data: GameData): UsageView? = sample?.let { s ->
    UsageView(
        regulation = s.regulation, ladderUsage = s.ladderUsage, brought = s.brought, winRate = s.winRate,
        item = data.itemsById[s.build.item]?.name ?: s.build.item,
        ability = data.abilitiesById[s.build.ability]?.name ?: s.build.ability,
        moves = s.build.moves.mapNotNull(data.movesById::get),
    )
}

fun buildDetail(
    inputs: DetailInputs,
    data: GameData,
    samples: List<PokemonSample>,
    favorites: Set<String>,
    calcAttackers: Set<String>,
): DetailUiState {
    val species = data.speciesById.getValue(inputs.speciesId)
    val group = formGroup(data, species)
    val moves = learnsetMoves(data, species)
    return DetailUiState(
        inputs = inputs,
        species = species,
        name = displayName(species),
        group = group,
        stats = statRows(species, inputs.sp, inputs.plus, inputs.minus, data.rules.maxSpPerStat),
        bst = species.baseStats.total,
        nature = natureOf(inputs.plus, inputs.minus),
        spLeft = data.rules.maxSpTotal - inputs.sp.total,
        maxSpPerStat = data.rules.maxSpPerStat,
        maxSpTotal = data.rules.maxSpTotal,
        matchups = matchupGroups(data.typeChart, species),
        moves = moves,
        shownMoves = filterMoves(moves, inputs.moveType, inputs.categories),
        moveTypes = ALL_TYPES.filter { t -> moves.any { it.type == t } },
        abilities = abilityRows(data, species),
        megaNotes = megaNotes(data, group, species),
        usage = usageView(samples.firstOrNull { it.speciesId == species.id }, data),
        canOpenInCalc = species.id in calcAttackers,
        favorite = group.first().id in favorites,
    )
}
