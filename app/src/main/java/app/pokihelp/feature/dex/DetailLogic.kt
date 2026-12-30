package app.pokihelp.feature.dex

import app.pokihelp.core.data.TeamSlot
import kotlin.math.roundToInt
import kotlin.math.abs
import java.util.Locale
import app.pokihelp.feature.pro.percentText
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.domain.natureNamed
import app.pokihelp.core.designsystem.components.BarSegment
import app.pokihelp.core.designsystem.components.FULL_BASE_STAT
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

enum class DetailTab(val label: String) {
    STATS("Stats"), USAGE("Usage"), MATCHUPS("Matchups"), MOVES("Moves"),
}

enum class AbilitySlot(val label: String) { FIRST("Ability 1"), SECOND("Ability 2"), HIDDEN("Hidden") }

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

/** One option and its share; [spriteId]/[type] for teammates. [shown] is the short form a row draws where [label] is long; TalkBack reads [label]. */
data class ShareLine(val id: String, val label: String, val p: Double, val spriteId: String? = null, val type: String? = null, val shown: String = label)

/**
 * Top-8 tournament teams that used this Pokémon: [teams] of [ofTeams], in [events] of the [latest] tournaments; [best] "1st · Cup"
 * lines. The lists are shares of those teams, most used first. [label], [source] and [url] credit the tournament file.
 */
data class TourPresence(
    val teams: Int, val ofTeams: Int, val events: Int, val best: List<String>, val latest: Int = 0,
    val items: List<ShareLine> = emptyList(), val abilities: List<ShareLine> = emptyList(), val moves: List<ShareLine> = emptyList(), val teammates: List<ShareLine> = emptyList(),
    val label: String = "", val source: String = "", val url: String? = null,
)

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
    val upcoming: Boolean = false, // not in Champions yet
    val notInLiveList: Boolean = false, // live ranks are shown and do not list this Pokémon: say so under the live credit, not Smogon's file
)

/** How many rows a Usage section shows before "Show all N" (B11). */
internal const val USAGE_TOP_ROWS = 3

/** B11: the rows a Usage section shows: the top [USAGE_TOP_ROWS] until opened, every row once opened. */
internal fun <T> usageRowsShown(rows: List<T>, open: Boolean): List<T> = if (open) rows else rows.take(USAGE_TOP_ROWS)

/**
 * B12: one meta Pokémon that hits the page's Pokémon super-effectively: its usage [rank] (a rank only, never a share), the [hits]
 * that do ×2 or more (its own types and its usual moves, as [usualHits]) and the [best] of them.
 */
data class MetaAttacker(val id: String, val name: String, val spriteId: String, val type: String, val rank: Int, val hits: List<MetaHit>, val best: BestHit? = null)

/** B12: the attackers and where their ranks come from, for the Matchups footer. */
data class MetaAttackers(val list: List<MetaAttacker>, val label: String, val source: String, val url: String)

/**
 * The most used Pokémon (the top [top] of the usage list the app shows) that hit [species] for ×2 or more with one of their own
 * types or usual moves (the ability rule of [damageTaken]), most used first, at most [take]. Its own species and forms are left out. Null without
 * a usage list.
 */
fun metaAttackers(meta: DetailMeta, species: Species, data: GameData, top: Int = META_ROWS_TOP, take: Int = 5): MetaAttackers? {
    val source = dexRankSource(meta.shown, meta.usage) ?: return null
    val f = meta.shown?.format ?: return null
    val file = if (meta.doubles) meta.usage?.doubles else meta.usage?.singles
    val list = f.pokemon.sortedBy { it.rank }.take(top).mapNotNull { m ->
        val s = data.speciesById[m.id]?.takeIf { it.num != species.num } ?: return@mapNotNull null
        val moves = m.moves.ifEmpty { file?.pokemon?.firstOrNull { it.id == m.id }?.moves.orEmpty() }.map { it.id to it.p }
        val hits = usualHits(s, moves, data).map { it to damageTaken(data.typeChart, species, it.type) }.filter { it.second >= 2.0 }
        if (hits.isEmpty()) null else MetaAttacker(s.id, displayName(s), s.spriteId, s.types.first(), m.rank, hits.map { it.first }, bestHit(hits))
    }.distinctBy { it.id }.take(take)
    return MetaAttackers(list, source.label, source.source, source.url)
}

/** B13: the Moves tab's orders. [label] on the Sort button. */
enum class MoveSort(val label: String, val spoken: String) {
    POWER("Power", "Power, damaging and same-type first"), ACCURACY("Accuracy", "Accuracy"), PP("PP", "PP"), NAME("Name", "Name"), COMMON("Most used", "Most used first"),
}

/** How many of its most used moves get the "Common" tag (B13). */
internal const val COMMON_MOVES = 8

/** B13: the ids of the moves its usage sets carry most, [COMMON_MOVES] at most; empty without usage numbers. */
fun commonMoveIds(usage: UsageView?): Set<String> = usage?.entry?.moves.orEmpty().sortedByDescending { it.p }.take(COMMON_MOVES).mapTo(LinkedHashSet()) { it.id }

/** The ids of all the moves its usage sets carry, most used first. */
fun usedMoveIds(usage: UsageView?): List<String> = usage?.entry?.moves.orEmpty().sortedByDescending { it.p }.map { it.id }

/** B13: [moves] (already in [learnsetMoves] order) matching [query] by name, in [sort] order ([used]: most used first); stable, so a tie keeps the power order. */
fun sortAndSearchMoves(moves: List<Move>, query: String, sort: MoveSort, used: Collection<String>): List<Move> {
    val q = query.trim().replace(" ", "")
    val found = if (q.isEmpty()) moves else moves.filter { it.name.replace(" ", "").contains(q, ignoreCase = true) }
    return when (sort) {
        MoveSort.POWER -> found
        MoveSort.NAME -> found.sortedBy { it.name }
        MoveSort.ACCURACY -> found.sortedByDescending { it.accuracy ?: 101 } // never-miss moves first
        MoveSort.PP -> found.sortedByDescending { it.pp }
        MoveSort.COMMON -> used.withIndex().associate { it.value to it.index }.let { place -> found.sortedBy { place[it.id] ?: Int.MAX_VALUE } }
    }
}

/** What the Usage tab's shares mean, one sentence each; with the live list it is the live wording, and nothing about shares when none follow. */
internal fun usageNotes(usage: UsageView): List<String> = when {
    usage.notInLiveList -> listOfNotNull(usage.regulationNote)
    usage.rankOnly -> listOfNotNull(LIVE_SHARES_NOTE, usage.regulationNote)
    else -> listOfNotNull(LADDER_NOTE, usage.entry?.let(::usageSummary), usage.regulationNote, "Updated ${dateText(usage.updated)}.")
}

/** What the headline leaves out: "Last month 35.6%. Lead share 8.0%." */
internal fun usageSummary(e: UsageEntry): String =
    (e.prevUsage?.let { "Last month ${percentText(it)}." } ?: "Not used last month.") + e.lead?.let { " Lead share ${percentText(it)}." }.orEmpty()

/** The change beside the rank, without its arrow: "−2.3" share points, "4" places, or "New". */
internal fun rankMoveText(m: MoverRow): String = when {
    m.kind == Mover.NEW -> "New"
    m.places -> "${abs(m.delta).roundToInt()}"
    else -> (if (m.kind == Mover.RISING) "+" else "\u2212") + String.format(Locale.ROOT, "%.1f", abs(m.delta) * 100)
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
    val moveTypes: Set<String> = emptySet(), // a move matches any of them
    val categories: Set<String> = emptySet(),
    val kinds: Set<MoveKind> = emptySet(),
    val commonOnly: Boolean = false, // only the moves tagged "Common"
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
    val abilities: List<AbilityRow>,
    val megaNotes: List<MegaNote>,
    val usage: UsageView?,
    val canOpenInCalc: Boolean,
    val favorite: Boolean,
    val usageLoading: Boolean = false, // true until the meta files and the format have been read once
    val kindChips: List<Pair<MoveKind, Int>> = emptyList(), // the filter sheet: every kind, counted over the Type and Category result
    val commonMoves: Set<String> = emptySet(), // B13: the moves tagged "Common"
    val attackers: MetaAttackers? = null, // B12: top meta attackers that hit it super-effectively
    val targets: MetaTargets? = null, // wave 3 item 21: top meta Pokémon it hits super-effectively (the default view)
    val matchupSets: MatchupSets = MatchupSets(doubles = true, sources = emptyList()), // where a meta row's matchup sheet takes its sets
) {
    /** The base form's id: favourites and the form switcher hang off it. */
    val rootId: String get() = group.first().id
    /** What "Calc" opens: the Pokémon itself, or the base of a battle form. */
    val calcId: String get() = species.outOfBattleId
}

/** The default forme plus its Megas and the forms it takes in battle. Other formes, and Megas whose base isn't in the data, stand alone. */
fun formGroup(data: GameData, species: Species): List<Species> {
    val baseId = species.baseSpecies
    val inBattle = species.isMega || species.isBattleOnly
    val root = if (inBattle) data.speciesById[baseId]?.takeIf { !it.isMega } else species
    if (root != null && root.id != baseId) return listOf(root)
    return listOfNotNull(root) + data.species.filter { (it.isMega || it.isBattleOnly) && it.baseSpecies == baseId }
}

/** Whether a team can be built around [species]: Champions legal and not a battle-only forme (a Mega form is fine). */
fun canBuildAround(species: Species): Boolean = species.status == "legal" && !species.isBattleOnly

/** "Base", "Mega", "Mega X", "Curly Mega"... */
fun formLabel(species: Species): String = when {
    species.isMega || species.isBattleOnly -> species.forme.orEmpty().replace('-', ' ')
    species.id == "aegislash" -> "Shield"
    else -> "Base"
}

/** When a Pokémon takes the battle form [species], for the top of its Stats tab; null for every other Pokémon. */
fun battleFormNote(species: Species): String? = if (!species.isBattleOnly) null else when (species.id) {
    "aegislashblade" -> "Aegislash turns into this form when it attacks. King's Shield turns it back."
    "mimikyubusted" -> "Mimikyu looks like this once a hit has broken its Disguise. Its stats stay the same."
    "palafinhero" -> "Palafin comes back in this form after it has switched out once."
    "morpekohangry" -> "Morpeko changes form at the end of each turn. Aura Wheel is Dark-type in this one."
    "castformsunny" -> "Castform takes this form in sun."
    "castformrainy" -> "Castform takes this form in rain."
    "castformsnowy" -> "Castform takes this form in snow."
    else -> "This form only appears in battle."
}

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
fun filterMoves(moves: List<Move>, types: Set<String>, categories: Set<String>, kinds: Set<MoveKind> = emptySet()): List<Move> =
    filterKinds(moves.filter { (types.isEmpty() || it.type in types) && (categories.isEmpty() || it.category in categories) }, kinds)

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

/** A Mega form of the page's Pokémon: the [tag] on its ability ("Mega", or "Mega X" where there are two) and its fixed [ability]. */
data class MegaNote(val tag: String, val ability: Ability)

/** The group's Mega forms and their fixed abilities, for a base form's page (none on a Mega's own page). An ability missing from the data keeps its id as its name, as in the team editor. */
fun megaNotes(data: GameData, group: List<Species>, species: Species): List<MegaNote> =
    if (species.isMega) emptyList() else group.filter { it.isMega }.map { m ->
        val id = m.abilities.slot0
        MegaNote(formLabel(m), data.abilitiesById[id] ?: Ability(id, id, ""))
    }

/** "Adamant:2/32/0/0/0/32" -> "Adamant · 2 HP / 32 Atk / 32 Spe"; zero stats left out; anything malformed as it is. */
fun spreadText(spread: String): String {
    val (nature, numbers) = spread.split(':').takeIf { it.size == 2 } ?: return spread
    val sp = numbers.split('/').map { it.trim().toIntOrNull() ?: return spread }.takeIf { it.size == 6 } ?: return spread
    val parts = Stat.entries.zip(sp).filter { it.second > 0 }.joinToString(" / ") { (st, v) -> "$v ${st.short}" }
    return "${natureNamed(nature)?.displayName ?: nature.trim()} · ${parts.ifEmpty { "no SP" }}" // a Hardy spread shows as Serious
}

/** What a row shows of [spreadText]: "Adamant · 32 Atk 32 Spe". A last point or two beside two full stats is left out. */
fun spreadShown(spread: String): String {
    val (nature, numbers) = spreadText(spread).split(" · ").takeIf { it.size == 2 } ?: return spread
    val parts = numbers.split(" / ")
    fun points(p: String) = p.substringBefore(' ').toIntOrNull() ?: 0
    val main = parts.filter { points(it) > SPARE_POINTS }
    return "$nature · ${(if (main.size >= 2) main else parts).joinToString(" ")}"
}

private const val SPARE_POINTS = 2

/** Tournament teams using [species]: a base counts every slot of its species, a Mega only the slots holding its stone. Null without a tournament file. */
fun tourPresence(file: TournamentFile?, species: Species, data: GameData): TourPresence? {
    val all = file?.tournaments?.flatMap { t -> t.teams.map { t to it } } ?: return null
    if (all.isEmpty()) return null
    fun mine(s: TeamSlot) = if (species.isMega) s.speciesId == species.baseSpecies && s.item == species.megaItem else s.speciesId == species.outOfBattleId
    val hits = all.filter { (_, team) -> team.slots.any(::mine) }
    /** The share of its teams each id is on, most first; [line] is null for an id the data does not know. */
    fun shares(ids: (TourTeam) -> List<String>, line: (String, Double) -> ShareLine?): List<ShareLine> =
        hits.flatMap { ids(it.second).distinct() }.groupingBy { it }.eachCount().entries
            .sortedWith(compareBy({ -it.value }, { it.key })).mapNotNull { (id, n) -> line(id, n.toDouble() / hits.size) }
    fun own(of: (TeamSlot) -> List<String>): (TourTeam) -> List<String> = { team -> team.slots.filter(::mine).flatMap(of) }
    val best = hits.sortedWith(compareBy({ it.second.placing }, { -it.first.players }, { it.first.id })).take(3).map { (t, team) -> "${ordinal(team.placing)} · ${t.name}" }
    return TourPresence(
        hits.size, all.size, hits.map { it.first.id }.distinct().size, best, latest = file.tournaments.size,
        items = shares(own { listOfNotNull(it.item) }) { id, p -> data.itemsById[id]?.let { ShareLine(id, it.name, p) } },
        abilities = shares(own { listOfNotNull(it.ability) }) { id, p -> data.abilitiesById[id]?.let { ShareLine(id, it.name, p) } },
        moves = shares(own { it.moves.filterNotNull() }) { id, p -> data.movesById[id]?.let { ShareLine(id, it.name, p) } },
        teammates = shares({ team -> team.slots.filterNot(::mine).mapNotNull { it.speciesId } }) { id, p ->
            data.speciesById[id]?.let { ShareLine(id, displayName(it), p, it.spriteId, it.types.first()) }
        },
        label = file.label, source = file.source, url = file.sourceUrl,
    )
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
        spreads = m.spreads.map { ShareLine(it.spread, spreadText(it.spread), it.p, shown = spreadShown(it.spread)) },
        teammates = m.teammates.mapNotNull { s -> data.speciesById[s.id]?.let { ShareLine(s.id, displayName(it), s.p, it.spriteId, it.types.first()) } },
        otherItems = m.otherItems, otherSpreads = m.otherSpreads,
    )
}

private fun UsageMon.hasSets() = moves.isNotEmpty() || items.isNotEmpty() || abilities.isNotEmpty()

/** [species]' live entry, with or without its sets; null when live ranks aren't shown or don't list it (a Mega: live data has none). */
private fun liveRanked(meta: DetailMeta, species: Species): Pair<ShownUsage, UsageMon>? {
    val shown = meta.shown?.takeIf { it.live } ?: return null
    return shown.format?.pokemon?.firstOrNull { it.id == species.outOfBattleId }?.let { shown to it }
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
    val entry = f.pokemon.firstOrNull { it.id == species.outOfBattleId }?.let { usageEntry(f, it, meta, data) }
    return UsageView(
        formatName = if (meta.doubles) "Doubles" else "Singles", label = file.label, source = usageSourceText(file.label, f), url = file.sourceUrl,
        updated = file.generatedAt, regulationNote = usageRegulationNote(f.regulation, data.regulation),
        entry = entry, tour = if (meta.doubles) tourPresence(meta.tournaments, species, data) else null, upcoming = species.isUpcoming,
    )
}

/** The live credit, source line, date and regulation note, in one place for both live views. */
private fun liveView(meta: DetailMeta, species: Species, data: GameData, shown: ShownUsage, entry: UsageEntry?, notInLiveList: Boolean): UsageView {
    val f = shown.format!!
    return UsageView(
        formatName = if (meta.doubles) "Doubles" else "Singles", label = BATTLE_DATA_NAME,
        source = sourceLabel(live = true, updated = dateText(shown.updated.orEmpty())), url = BATTLE_DATA_SITE,
        updated = shown.updated.orEmpty(), regulationNote = usageRegulationNote(f.regulation, data.regulation),
        entry = entry, tour = if (meta.doubles) tourPresence(meta.tournaments, species, data) else null, rankOnly = f.rankOnly, notInLiveList = notInLiveList, upcoming = species.isUpcoming,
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
    val usageView = usage(species)
    val common = commonMoveIds(usageView)
    val typed = filterMoves(moves, inputs.moveTypes, inputs.categories).filter { !inputs.commonOnly || it.id in common }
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
        shownMoves = sortAndSearchMoves(filterKinds(typed, inputs.kinds), inputs.moveQuery, inputs.moveSort, usedMoveIds(usageView)),
        kindChips = kindOptions(typed, inputs.kinds, meta.doubles),
        abilities = abilityRows(data, species),
        megaNotes = megaNotes(data, group, species),
        usage = usageView,
        canOpenInCalc = species.outOfBattleId in calcAttackers,
        favorite = group.first().id in favorites,
        commonMoves = common,
        attackers = metaAttackers(meta, species, data),
        targets = metaTargets(meta, species, data, usageView),
        matchupSets = matchupSets(meta),
    )
}

/**
 * The stat table's bar with a spread: the base stat as long as without one, then what the Stat Points and the nature add or take away.
 * One Stat Point is one point of the level-50 value, as is one of the base stat, so all share the base stat's scale. A stat that would
 * run past the end makes its own bar's scale longer, so what was added still shows.
 */
fun StatRow.segments(max: Int = FULL_BASE_STAT): List<BarSegment> {
    val extra = zeroSp - base // what level 50 adds to every base stat
    val now = (value - extra).coerceAtLeast(0)
    return statBarSegments(base, withSp - extra, now, maxOf(max, withSp - extra, now))
}
