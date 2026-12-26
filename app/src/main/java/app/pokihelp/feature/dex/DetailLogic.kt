package app.pokihelp.feature.dex

import app.pokihelp.core.domain.natureNamed
import app.pokihelp.core.designsystem.components.BarSegment
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.statBarSegments
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.liveSourceLines
import app.pokihelp.feature.meta.LADDER_NOTE
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.usageRegulationNote
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.meta.trendOf
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.GROUP_ORDER
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.domain.weaknessGroups
import app.pokihelp.feature.teams.page.MEGA_ABILITY_LEAD
import app.pokihelp.feature.teams.page.megaAbilityLabel

enum class DetailTab(val label: String) {
    STATS("Stats"), USAGE("Usage"), MATCHUPS("Matchups"), MOVES("Moves"),
}

enum class AbilitySlot(val label: String) { FIRST("Ability 1"), SECOND("Ability 2"), HIDDEN("Hidden") }

val MOVE_CATEGORIES = listOf("Physical", "Special", "Status")

/** [value] is the stat now; [zeroSp] is the same stat at 0 SP and neutral nature (the bar's base fill); [withSp] is it with the SP but a neutral nature. */
data class StatRow(val stat: Stat, val value: Int, val zeroSp: Int, val base: Int, val withSp: Int = zeroSp)
data class AbilityRow(val id: String, val name: String, val desc: String)
/**
 * What the Usage tab needs from the meta files, live: the app's format and both files. [shown] is MetaRepository.shownUsage
 * for that format; the Smogon [usage] stays for its sets while live ones load or when they fail.
 */
data class DetailMeta(
    val doubles: Boolean = true, val usage: UsageFile? = null, val tournaments: TournamentFile? = null, val regulations: RegulationFile? = null,
    val shown: ShownUsage? = null,
)

/** One option and its share; [spriteId]/[type] for teammates. */
data class ShareLine(val id: String, val label: String, val p: Double, val spriteId: String? = null, val type: String? = null)

/** Top-8 tournament teams that used this Pokémon: [teams] of [ofTeams], in [events] events; [best] "1st · Cup" lines. */
data class TourPresence(val teams: Int, val ofTeams: Int, val events: Int, val best: List<String>)

/** One Pokémon's ladder numbers in one format. [trend] per [months], oldest first (null: absent that month). */
data class UsageEntry(
    val rank: Int, val usage: Double, val prevUsage: Double?, val mover: MoverRow?, val lead: Double?,
    val trend: List<Double?>, val months: List<String>, val regChanges: List<String>,
    val items: List<ShareLine>, val abilities: List<ShareLine>, val moves: List<ShareLine>, val spreads: List<ShareLine>,
    val teammates: List<ShareLine>, val otherItems: Double, val otherSpreads: Double,
)

/**
 * The Usage tab: where the numbers come from, and this Pokémon's [entry] (null: no numbers for it in this format).
 * [rankOnly]: live ladder data, with a rank and set shares but no usage share, trend or history.
 */
data class UsageView(
    val formatName: String, val label: String, val source: String, val url: String, val updated: String, val regulationNote: String?,
    val entry: UsageEntry?, val tour: TourPresence?, val rankOnly: Boolean = false,
    val notInLiveList: Boolean = false, // live ranks are shown and do not list this Pokémon: say so under the live credit, not Smogon's file
    val shortSource: String = "", // A10: the source and date on each section header, "live 25 Dec" or "Smogon Nov 2026"
)

/** A10: what a Usage section's header says after its title: what the percent is a share of, then the source and date. */
internal fun shareHeaderTag(teammates: Boolean, shortSource: String): String =
    (if (teammates) "share of its teams" else "share of its sets") + shortSource.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

/** How many rows a Usage section shows before "Show all N" (B11). */
internal const val USAGE_TOP_ROWS = 3

/** B11: the rows a Usage section shows: the top [USAGE_TOP_ROWS] until opened, every row once opened. */
internal fun <T> usageRowsShown(rows: List<T>, open: Boolean): List<T> = if (open) rows else rows.take(USAGE_TOP_ROWS)

/** B11: the opener under a cut Usage section, "Show all 7"; null when nothing is cut. */
internal fun showAllText(total: Int): String? = if (total > USAGE_TOP_ROWS) "Show all $total" else null

/**
 * B12: one meta Pokémon that hits the page's Pokémon super-effectively with a type of its own: its usage [rank] (a rank only, never
 * a share) and the [hits] types, its own, that hit for ×2 or more.
 */
data class MetaAttacker(val id: String, val name: String, val spriteId: String, val type: String, val rank: Int, val hits: List<String>)

/** B12: the attackers and where their ranks come from, for the Matchups footer. */
data class MetaAttackers(val list: List<MetaAttacker>, val label: String, val source: String, val url: String)

/**
 * The most used Pokémon (the top [top] of the usage list the app shows) that hit [species] for ×2 or more with one of their own
 * types (the ability rule of [damageTaken]), most used first, at most [take]. Its own species and forms are left out. Null without
 * a usage list.
 */
fun metaAttackers(meta: DetailMeta, species: Species, data: GameData, top: Int = 40, take: Int = 5): MetaAttackers? {
    val source = dexRankSource(meta.shown, meta.usage) ?: return null
    val f = meta.shown?.format ?: return null
    val list = f.pokemon.sortedBy { it.rank }.take(top).mapNotNull { m ->
        val s = data.speciesById[m.id]?.takeIf { it.num != species.num } ?: return@mapNotNull null
        val hits = s.types.filter { damageTaken(data.typeChart, species, it) >= 2.0 }
        if (hits.isEmpty()) null else MetaAttacker(s.id, displayName(s), s.spriteId, s.types.first(), m.rank, hits)
    }.distinctBy { it.id }.take(take)
    return MetaAttackers(list, source.label, source.source, source.url)
}

/** B13: the Moves tab's orders. [label] on the Sort button. */
enum class MoveSort(val label: String, val spoken: String) {
    POWER("Power", "Power, damaging and same-type first"), NAME("Name", "Name"), ACCURACY("Accuracy", "Accuracy"), COMMON("Common first", "Common moves first"),
}

/** How many of its most used moves get the "Common" tag (B13). */
internal const val COMMON_MOVES = 8

/** B13: the ids of the moves its usage sets carry most, [COMMON_MOVES] at most; empty without usage numbers. */
fun commonMoveIds(usage: UsageView?): Set<String> = usage?.entry?.moves.orEmpty().sortedByDescending { it.p }.take(COMMON_MOVES).mapTo(LinkedHashSet()) { it.id }

/** B13: [moves] (already in [learnsetMoves] order) matching [query] by name, in [sort] order; stable, so a tie keeps the power order. */
fun sortAndSearchMoves(moves: List<Move>, query: String, sort: MoveSort, common: Set<String>): List<Move> {
    val q = query.trim().replace(" ", "")
    val found = if (q.isEmpty()) moves else moves.filter { it.name.replace(" ", "").contains(q, ignoreCase = true) }
    return when (sort) {
        MoveSort.POWER -> found
        MoveSort.NAME -> found.sortedBy { it.name }
        MoveSort.ACCURACY -> found.sortedByDescending { it.accuracy ?: 101 } // never-miss moves first
        MoveSort.COMMON -> found.sortedBy { if (it.id in common) 0 else 1 }
    }
}

/** What the Usage tab's shares mean, one sentence each; with the live list it is the live wording, and nothing about shares when none follow. */
internal fun usageNotes(usage: UsageView): List<String> = when {
    usage.notInLiveList -> listOfNotNull(usage.regulationNote)
    usage.rankOnly -> listOfNotNull(LIVE_SHARES_NOTE, usage.regulationNote)
    else -> listOfNotNull(LADDER_NOTE, usage.regulationNote, "Updated ${dateText(usage.updated)}.")
}

/** Whether the Usage tab's footer line can hold [usageNotes] as its details: not live data's credit block, nor the Sample tag (they have none). */
internal fun notesInSourceLine(usage: UsageView): Boolean = usage.label != SAMPLE_LABEL && liveSourceLines(usage.source, null) == null

/**
 * One-shot "open on this tab" for the next Pokémon page of an id: the Meta tab opens pages on Usage. The last request wins,
 * a page of another id leaves it alone, and it expires after [TAB_REQUEST_TTL_MS] so a dropped tap never applies later.
 */
object DetailTabRequest {
    const val TAB_REQUEST_TTL_MS = 3_000L
    private var pending: Triple<String, DetailTab, Long>? = null
    @Synchronized fun request(id: String, tab: DetailTab, now: Long = System.currentTimeMillis()) { pending = Triple(id, tab, now) }
    /** The tab asked for [id], once; null for another id (whose request stays) or an expired one (dropped). */
    @Synchronized fun take(id: String, now: Long = System.currentTimeMillis()): DetailTab? {
        val p = pending ?: return null
        if (now - p.third !in 0..TAB_REQUEST_TTL_MS) { pending = null; return null }
        if (p.first != id) return null
        pending = null
        return p.second
    }
}

data class DetailInputs(
    val speciesId: String,
    val shiny: Boolean = false,
    val tab: DetailTab = DetailTab.STATS,
    val sp: Stats = Stats.ZERO,
    val plus: Stat? = null,
    val minus: Stat? = null,
    val picked: Nature? = null, // the nature last picked, kept so a neutral one (Docile...) shows as itself; plus/minus follow it
    val spStat: Stat = Stat.ATK,
    val moveType: String? = null,
    val categories: Set<String> = emptySet(),
    val kinds: Set<MoveKind> = emptySet(),
    val openedId: String = speciesId, // shared-element key: stays the opened species while the form changes
    val moveQuery: String = "", // B13: the Moves tab's search
    val moveSort: MoveSort = MoveSort.POWER, // B13: the Moves tab's order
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
    val megaNotes: List<MegaNote>,
    val usage: UsageView?,
    val canOpenInCalc: Boolean,
    val favorite: Boolean,
    val usageLoading: Boolean = false, // true until the meta files and the format have been read once
    val kindChips: List<Pair<MoveKind, Int>> = emptyList(), // the Kind sheet: counts over the Type and Category result
    val commonMoves: Set<String> = emptySet(), // B13: the moves tagged "Common"
    val attackers: MetaAttackers? = null, // B12: top meta attackers that hit it super-effectively
    val targets: MetaTargets? = null, // wave 3 item 21: top meta Pokémon it hits super-effectively (the default view)
    val matchupSets: MatchupSets = MatchupSets(doubles = true, sources = emptyList()), // where a meta row's matchup sheet takes its sets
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
/** Whether a team can be built around [species]: Champions legal and not a battle-only forme (a Mega form is fine). */
fun canBuildAround(species: Species): Boolean = species.status == "legal" && !species.isBattleOnly

fun formLabel(species: Species): String = if (!species.isMega) "Base" else species.forme.orEmpty().replace('-', ' ')

/** "#445", "#3": no leading zeros (B7). */
fun dexNumber(num: Int): String = "#$num"

/** The real nature for a +/− pair, or null while only one side is set. */
fun natureOf(plus: Stat?, minus: Stat?): Nature? =
    if (plus == null || minus == null) null else Nature.entries.firstOrNull { it.plus == plus && it.minus == minus }

fun statRows(species: Species, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int): List<StatRow> {
    val now = statsAt50(species.baseStats, sp, plus, minus, maxSpPerStat)
    val zero = statsAt50(species.baseStats)
    val neutral = statsAt50(species.baseStats, sp, null, null, maxSpPerStat)
    return Stat.entries.map { StatRow(it, now[it], zero[it], species.baseStats[it], neutral[it]) }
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
fun filterMoves(moves: List<Move>, type: String?, categories: Set<String>, kinds: Set<MoveKind> = emptySet()): List<Move> =
    filterKinds(moves.filter { (type == null || it.type == type) && (categories.isEmpty() || it.category in categories) }, kinds)

fun abilitySlot(species: Species, abilityId: String): AbilitySlot? = when (abilityId) {
    species.abilities.slot0 -> AbilitySlot.FIRST
    species.abilities.slot1 -> AbilitySlot.SECOND
    species.abilities.hidden -> AbilitySlot.HIDDEN
    else -> null
}

/** Every ability of the species in slot order (0, 1, H), each once: in Champions they are equal choices, so slots are never named. */
fun abilityIds(abilities: Abilities): List<String> = listOfNotNull(abilities.slot0, abilities.slot1, abilities.hidden).distinct()

fun abilityRows(data: GameData, species: Species): List<AbilityRow> = abilityIds(species.abilities).map { id ->
    val a = data.abilitiesById[id]
    AbilityRow(id, a?.name ?: id, a?.desc.orEmpty())
}

/** Megas stay (their ability is their own); battle-only formes would only repeat their base. */
fun abilityHolders(data: GameData, abilityId: String): List<Pair<Species, AbilitySlot>> =
    data.species.filter { !it.isBattleOnly }.mapNotNull { s -> abilitySlot(s, abilityId)?.let { s to it } }

/** Megas and battle-only formes share their base's learnset, so they are left out. */
fun moveLearners(data: GameData, moveId: String): List<Species> =
    data.species.filter { it.battleOnly == null && moveId in it.learnset }

/** A Mega form of the page's Pokémon: its [form] name ("Mega Garchomp") and its fixed [ability]. */
data class MegaNote(val form: String, val ability: Ability)

/** The group's Mega forms and their fixed abilities, for a base form's page (none on a Mega's own page). An ability missing from the data keeps its id as its name, as in the team editor. */
fun megaNotes(data: GameData, group: List<Species>, species: Species): List<MegaNote> =
    if (species.isMega) emptyList() else group.filter { it.isMega }.map { m ->
        val id = m.abilities.slot0
        MegaNote(displayName(m), data.abilitiesById[id] ?: Ability(id, id, ""))
    }

/**
 * The Abilities section's Mega lines, each with the length of its plain lead (the rest, the ability's name, is set in SemiBold).
 * One Mega: the team editor's own line ([megaAbilityLabel], "After Mega Evolving: Sand Force"). Several: each names its form
 * ("Mega Garchomp Z: Levitate"), so two lines never read alike.
 */
fun megaAbilityLines(notes: List<MegaNote>): List<Pair<String, Int>> =
    if (notes.size == 1) listOf(megaAbilityLabel(notes[0].ability) to MEGA_ABILITY_LEAD.length)
    else notes.map { "${it.form}: ".let { lead -> lead + it.ability.name to lead.length } }

/** "Adamant:2/32/0/0/0/32" -> "Adamant · 2 HP / 32 Atk / 32 Spe"; zero stats left out; anything malformed as it is. */
fun spreadText(spread: String): String {
    val (nature, numbers) = spread.split(':').takeIf { it.size == 2 } ?: return spread
    val sp = numbers.split('/').map { it.trim().toIntOrNull() ?: return spread }.takeIf { it.size == 6 } ?: return spread
    val parts = Stat.entries.zip(sp).filter { it.second > 0 }.joinToString(" / ") { (st, v) -> "$v ${st.short}" }
    return "${natureNamed(nature)?.displayName ?: nature.trim()} · ${parts.ifEmpty { "no SP" }}" // a Hardy spread shows as Serious
}

/** Tournament teams using [species]: a base counts every slot of its species, a Mega only the slots holding its stone. Null without a tournament file. */
fun tourPresence(file: TournamentFile?, species: Species): TourPresence? {
    val all = file?.tournaments?.flatMap { t -> t.teams.map { t to it } } ?: return null
    if (all.isEmpty()) return null
    fun uses(team: TourTeam) = team.slots.any { s ->
        if (species.isMega) s.speciesId == species.baseSpecies && s.item == species.megaItem else s.speciesId == species.id
    }
    val hits = all.filter { uses(it.second) }
    val best = hits.sortedWith(compareBy({ it.second.placing }, { -it.first.players }, { it.first.id })).take(3).map { (t, team) -> "${ordinal(team.placing)} · ${t.name}" }
    return TourPresence(hits.size, all.size, hits.map { it.first.id }.distinct().size, best)
}

/** [m]'s numbers in [f]; fields the source lacks (live data has no trend, spreads or teammates) come out empty. */
private fun usageEntry(f: UsageFormat, m: UsageMon, meta: DetailMeta, data: GameData): UsageEntry {
    fun named(list: List<Share>, name: (String) -> String?) = list.mapNotNull { s -> name(s.id)?.let { ShareLine(s.id, it, s.p) } }
    return UsageEntry(
        rank = m.rank, usage = m.usage, prevUsage = m.prevUsage, mover = trendOf(f, m),
        lead = m.lead, trend = m.trend, months = f.months, regChanges = f.regChanges,
        items = named(m.items) { id -> if (id.isEmpty()) "No item" else data.itemsById[id]?.name ?: meta.regulations?.recordedName(id)?.let { "$it (removed)" } },
        abilities = named(m.abilities) { data.abilitiesById[it]?.name },
        moves = named(m.moves) { data.movesById[it]?.name },
        spreads = m.spreads.map { ShareLine(it.spread, spreadText(it.spread), it.p) },
        teammates = m.teammates.mapNotNull { s -> data.speciesById[s.id]?.let { ShareLine(s.id, displayName(it), s.p, it.spriteId, it.types.first()) } },
        otherItems = m.otherItems, otherSpreads = m.otherSpreads,
    )
}

private fun UsageMon.hasSets() = moves.isNotEmpty() || items.isNotEmpty() || abilities.isNotEmpty()

/** [species]' live entry, with or without its sets; null when live ranks aren't shown or don't list it (a Mega: live data has none). */
private fun liveRanked(meta: DetailMeta, species: Species): Pair<ShownUsage, UsageMon>? {
    val shown = meta.shown?.takeIf { it.live } ?: return null
    return shown.format?.pokemon?.firstOrNull { it.id == species.id }?.let { shown to it }
}

/** The id to ask live sets for: on the Usage tab, while live ranks are shown and list this species without its sets. */
fun liveSetsWanted(meta: DetailMeta, species: Species, tab: DetailTab): String? =
    if (tab != DetailTab.USAGE) null else liveRanked(meta, species)?.second?.takeIf { !it.hasSets() }?.id

/**
 * The Usage tab for the app's format: live ladder data once this Pokémon's live sets are in, else the Smogon file, under its
 * own label (also while live sets load or after they failed). Null when the usage file has no numbers for that format.
 */
fun usageView(meta: DetailMeta, species: Species, data: GameData): UsageView? {
    liveRanked(meta, species)?.takeIf { it.second.hasSets() }?.let { (shown, m) ->
        return liveView(meta, species, data, shown, usageEntry(shown.format!!, m, meta, data), notInLiveList = false)
    }
    meta.shown?.takeIf { it.live && it.format != null && liveRanked(meta, species) == null }?.let { shown ->
        return liveView(meta, species, data, shown, entry = null, notInLiveList = true)
    }
    val file = meta.usage ?: return null
    val f = (if (meta.doubles) file.doubles else file.singles) ?: return null
    val entry = f.pokemon.firstOrNull { it.id == species.id }?.let { usageEntry(f, it, meta, data) }
    return UsageView(
        formatName = if (meta.doubles) "Doubles" else "Singles", label = file.label, source = usageSourceText(file.label, f), url = file.sourceUrl,
        updated = file.generatedAt, regulationNote = usageRegulationNote(f.regulation, data.regulation),
        entry = entry, tour = if (meta.doubles) tourPresence(meta.tournaments, species) else null,
        shortSource = if (file.label == SAMPLE_LABEL) SAMPLE_LABEL else "${file.label} ${monthText(f.month)}",
    )
}

/** The live credit, source line, date and regulation note, in one place for both live views. */
private fun liveView(meta: DetailMeta, species: Species, data: GameData, shown: ShownUsage, entry: UsageEntry?, notInLiveList: Boolean): UsageView {
    val f = shown.format!!
    return UsageView(
        formatName = if (meta.doubles) "Doubles" else "Singles", label = BATTLE_DATA_NAME,
        source = sourceLabel(live = true, updated = dateText(shown.updated.orEmpty())), url = BATTLE_DATA_SITE,
        updated = shown.updated.orEmpty(), regulationNote = usageRegulationNote(f.regulation, data.regulation),
        entry = entry, tour = if (meta.doubles) tourPresence(meta.tournaments, species) else null, rankOnly = f.rankOnly, notInLiveList = notInLiveList,
        shortSource = "live ${dateText(shown.updated.orEmpty())}",
    )
}

fun buildDetail(
    inputs: DetailInputs,
    data: GameData,
    meta: DetailMeta,
    favorites: Set<String>,
    calcAttackers: Set<String>,
    usage: (Species) -> UsageView? = { usageView(meta, it, data) },
): DetailUiState {
    val species = data.speciesById.getValue(inputs.speciesId)
    val group = formGroup(data, species)
    val moves = learnsetMoves(data, species)
    // Type and Category first, once: the shown list narrows it by kind, and the kind chips count within it.
    val typed = filterMoves(moves, inputs.moveType, inputs.categories)
    val usageView = usage(species)
    val common = commonMoveIds(usageView)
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
        shownMoves = sortAndSearchMoves(filterKinds(typed, inputs.kinds), inputs.moveQuery, inputs.moveSort, common),
        kindChips = kindChips(typed, inputs.kinds, meta.doubles),
        moveTypes = ALL_TYPES.filter { t -> moves.any { it.type == t } },
        abilities = abilityRows(data, species),
        megaNotes = megaNotes(data, group, species),
        usage = usageView,
        canOpenInCalc = species.id in calcAttackers,
        favorite = group.first().id in favorites,
        commonMoves = common,
        attackers = metaAttackers(meta, species, data),
        targets = metaTargets(meta, species, data, usageView),
        matchupSets = matchupSets(meta),
    )
}

/** Which parts of the stat bars apply, in legend order (nothing when no SP or nature applies; else the stat itself first): SP when any SP is on, a nature raise or drop when a row shows one. */
fun statLegendKinds(rows: List<StatRow>): List<BarSegmentKind> = buildList {
    if (rows.none { it.withSp > it.zeroSp || it.value != it.withSp }) return@buildList
    add(BarSegmentKind.BASE)
    if (rows.any { it.withSp > it.zeroSp }) add(BarSegmentKind.SP)
    if (rows.any { it.value > it.withSp }) add(BarSegmentKind.NATURE_UP)
    if (rows.any { it.value < it.withSp }) add(BarSegmentKind.NATURE_DOWN)
}

fun StatRow.segments(max: Int = 255): List<BarSegment> = statBarSegments(zeroSp, withSp, value, max)
