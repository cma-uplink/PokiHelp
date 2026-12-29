package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.hasSets
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.blockedReason
import app.pokihelp.feature.calc.calcPriority
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.calc.verdictOf
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.defaultBuild
import app.pokihelp.feature.teams.matchupOf
import app.pokihelp.feature.teams.moveHit
import app.pokihelp.feature.teams.strongestHit
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.turnsAgainst
import app.pokihelp.feature.teams.usageMon

/**
 * Owner request (after 0.39.1): a tap on a Matchups meta row explains the matchup. Everything here comes from the calc's own
 * engine and helpers (the Counters screen's [moveHit], [strongestHit], [broughtField]; the calc's [sideSpeed], [calcPriority] and
 * KO words); nothing is a formula of its own.
 */

/** Which list a row sits in: "Strong against" (this Pokémon attacks the row's) or "Threatened by" (the row's attacks this one). */
enum class MetaView { STRONG_AGAINST, THREATENED_BY }

/** One place sets come from: a usage format and its words ("Smogon, Nov 2026", "Pokémon Champions Battle Data, 22 Dec 2026"). */
data class SetSource(val format: UsageFormat, val label: String)

/**
 * Where the sheet's sets come from, in the Usage tab's order: live ladder sets when the app shows live ranks (once a species' sets
 * are in), then the Smogon file of the format. Empty: every side gets the typical build.
 */
data class MatchupSets(val doubles: Boolean, val sources: List<SetSource>)

/** [MatchupSets] for the page's meta files. */
fun matchupSets(meta: DetailMeta): MatchupSets {
    val live = meta.shown?.takeIf { it.live }?.let { s ->
        s.format?.let { SetSource(it, listOfNotNull(BATTLE_DATA_NAME, s.updated?.takeIf(String::isNotBlank)?.let(::dateText)).joinToString(", ")) }
    }
    val file = meta.usage?.let { u ->
        (if (meta.doubles) u.doubles else u.singles)?.let { f -> SetSource(f, if (u.label == SAMPLE_LABEL) SAMPLE_LABEL else "${u.label}, ${monthText(f.month)}") }
    }
    return MatchupSets(meta.doubles, listOfNotNull(live, file))
}

/**
 * One side as the sheet uses it: its battle form ([species], the Mega when the set holds the stone), the calc [side] (Intimidate
 * off, as the calc starts), its damaging [moves], and the set in words. [source] null: the app's typical build.
 */
data class MatchupSet(
    val species: Species, val name: String, val side: Side, val moves: List<String>, val source: SetSource?,
    val item: String, val ability: String, val abilityId: String, val nature: String, val spread: String,
)

/**
 * [id]'s most common set from the first of [sets]' sources that lists its sets ([topSet], as the Counters screen and the Board read it),
 * else the typical build ([defaultBuild]: +nature, 32 SP in the better attack and Speed, its strongest moves). Null for an
 * unknown species.
 */
fun matchupSet(data: GameData, id: String, sets: MatchupSets): MatchupSet? {
    val species = data.speciesById[id] ?: return null
    val found = sets.sources.firstNotNullOfOrNull { s -> usageMon(s.format, id)?.takeIf(::hasSets)?.let { topSet(it, data) }?.let { it to s } }
    val slot = found?.first ?: defaultBuild(data, species)
    val threat = threatOf(data, slot) ?: return null
    val side = threat.side.copy(intimidate = false) // "no boosts": the calc's Intimidate switch starts off
    val battle = data.speciesById.getValue(side.speciesId)
    val ability = abilityOf(side, battle)
    return MatchupSet(
        battle, displayName(battle), side, threat.moves, found?.second,
        item = side.item?.let { data.itemsById[it]?.name ?: it } ?: "No item",
        ability = data.abilitiesById[ability]?.name ?: ability, abilityId = ability,
        nature = side.nature.displayName, spread = spWords(side.sp),
    )
}

/** "2 HP / 32 Atk / 32 Spe"; "No SP" when none are spent. */
internal fun spWords(sp: app.pokihelp.core.data.Stats): String =
    Stat.entries.filter { sp[it] > 0 }.joinToString(" / ") { "${sp[it]} ${it.short}" }.ifEmpty { "No SP" }

/**
 * One move's hit in words. [ko]: the calc's KO words ([koText]); [notes]: what else changed it (spread ×0.75, a Sitrus Berry,
 * Sturdy or a Sash, a charge turn, what blocks it).
 */
data class MoveLine(
    val moveId: String, val name: String, val type: String, val minPercent: Double, val maxPercent: Double, val ko: String,
    val effectiveness: Double, val notes: List<String>, val strongest: Boolean = false,
    val category: String = "", val band: KoBand = KoBand.SURVIVES, val hp: String = "",
) {
    val range: String get() = formatRange(minPercent, maxPercent)
}

/** The KO in the calc's words: "OHKO", "2HKO", "56.3% chance to OHKO", "Survives 5+ hits", "No effect". */
fun koText(ko: KoResult?, immune: Boolean): String =
    if (!immune && ko != null && ko.chance >= 1.0) badgeText(ko) else verdictOf(ko, immune).text

/** KO words as the boards have them: "56% chance to OHKO" is "56% OHKO", "3HKO" is "3 hits". */
internal fun koLabel(ko: String): String = ko.replace(" chance to ", " ").replace(Regex("""^([3-9])HKO$"""), "$1 hits")

/** "OHKO", "2HKO". */
internal fun koWord(hits: Int): String = if (hits == 1) "OHKO" else "${hits}HKO"

/** The verdict's verb for the first use count with a likely KO: "OHKOs", "2HKOs", and "likely OHKOs" when it isn't sure. */
internal fun koVerb(uses: Int, sure: Boolean): String = (if (sure) "" else "likely ") + koWord(uses) + "s"

/**
 * Who comes out ahead, for the status glyph: the page's Pokémon, the row's, or neither (a speed tie, or no KO either way).
 */
enum class Edge { PAGE, OTHER, EVEN }

/** One side of the duel for the verdict: [move] its best hit (null: none lands), [uses] hits to a likely KO, [turns] with charge turns. */
data class Duelist(val name: String, val move: String?, val uses: Int?, val turns: Int?, val sure: Boolean)

/**
 * The one-line verdict: who gets the KO first and how, in [order] ([x]'s view; [byPriority]: a move's priority decided it).
 * "Pikachu outspeeds and OHKOs with Thunderbolt", "Primarina 2HKOs first with Moonblast", "Speed tie: both OHKO each other".
 * Returns the text and the winner (0 = [x], 1 = [y], null = neither).
 */
fun verdictText(x: Duelist, y: Duelist, order: Order, byPriority: Boolean): Pair<String, Int?> {
    if (x.move == null && y.move == null) return "Neither can damage the other with these sets" to null
    if (x.turns == null && y.turns == null) return "Neither KOs the other within $MAX_HITS hits" to null
    val m = matchupOf(x.turns, y.turns, order)
    if (m == Matchup.SPEED_TIE) return "Speed tie: both ${koWord(x.uses ?: 1)} each other" to null
    val xWins = m == Matchup.WINS
    val w = if (xWins) x else y
    val first = if (xWins) order == Order.FIRST else order == Order.LAST
    val verb = koVerb(w.uses ?: 1, w.sure)
    val text = when {
        first && byPriority -> "${w.name} moves first and $verb with ${w.move}"
        first -> "${w.name} outspeeds and $verb with ${w.move}"
        else -> "${w.name} $verb first with ${w.move}"
    }
    return text to if (xWins) 0 else 1
}

/**
 * Everything the sheet shows. [attacker] hits [defender] in "best hits" ([best]: the super-effective moves that put the row in
 * its list, then the strongest move when it is another one); [reply] is the defender's best hit back. [calc]: the matchup for
 * "Open in Calc" (the best hit, else the reply; null when neither side lands one).
 */
data class MatchupDetail(
    val view: MetaView, val page: MatchupSet, val other: MatchupSet, val attacker: MatchupSet, val defender: MatchupSet,
    val best: List<MoveLine>, val reply: MoveLine?, val speed: String, val trickRoom: String?,
    val verdict: String, val edge: Edge, val source: String, val field: String, val calc: CalcInputs?,
    /** The Speed row in short: "Garchomp first" (or "Speed tie") and both Speeds, the page's first. [byPriority]: a move's priority decided it, as [speed] says. */
    val first: String = "", val speeds: String = "", val byPriority: Boolean = false,
    /** What the closed Sets row says; null: where the two sets come from. */
    val setsAre: String? = null,
)

/**
 * The matchup of the page's Pokémon [pageId] and a meta row's [otherId] in [view]: each side's most common set (or typical build),
 * the attacker's best hits ([qualifying]: the row's super-effective types, and the set move behind each when known), the reply,
 * the Speed order and the verdict. Level 50, no boosts; the weather and terrain their abilities bring count, as on Counters.
 * Null when a species is unknown.
 */
fun matchupDetail(data: GameData, pageId: String, otherId: String, view: MetaView, sets: MatchupSets, qualifying: List<MetaHit>): MatchupDetail? {
    val page = matchupSet(data, pageId, sets) ?: return null
    val other = matchupSet(data, otherId, sets) ?: return null
    val (atk, def) = if (view == MetaView.STRONG_AGAINST) page to other else other to page
    val field = broughtField(data, atk.side, def.side, sets.doubles)
    fun hit(a: MatchupSet, d: MatchupSet, id: String) = moveHit(data, a.side, id, d.side, field)
    val supported = moveOptions(data, atk.species).filter { it.supported }.map { it.move }
    val setHits = atk.moves.map { hit(atk, def, it) }
    // The move behind each super-effective type: the set move named for it, else its strongest set move of that type, else the
    // strongest of that type it learns (a typical build may leave one out).
    val qualified = qualifying.mapNotNull { q ->
        q.move?.let { name -> supported.firstOrNull { it.name == name } }?.let { hit(atk, def, it.id) }
            ?: strongestHit(setHits.filter { it.move.type == q.type })
            ?: strongestHit(supported.filter { it.type == q.type }.map { hit(atk, def, it.id) })
    }.distinctBy { it.move.id }
    val strongest = strongestHit(setHits)
    val shown = qualified + listOfNotNull(strongest?.takeIf { s -> qualified.none { it.move.id == s.move.id } })
    val mine = strongestHit(shown)
    val theirs = strongestHit(def.moves.map { hit(def, atk, it) })
    val best = shown.map { moveLine(data, it, def.side, field, strongest = it === mine && shown.size > 1) }

    // Speed: the calc's own Speed (Scarf, weather abilities, paralysis); the hit's priority decides first when the two differ.
    val inputs = CalcInputs(atk.side.copy(moveId = mine?.move?.id ?: atk.side.moveId), def.side, field)
    val back = CalcInputs(def.side.copy(moveId = theirs?.move?.id ?: def.side.moveId), atk.side, field)
    val sA = sideSpeed(data, inputs, atk.side, false)
    val sD = sideSpeed(data, inputs, def.side, false)
    val pA = mine?.let { calcPriority(data, inputs, atk.side, it.move) } ?: 0
    val pD = theirs?.let { calcPriority(data, back, def.side, it.move) } ?: 0
    val byPriority = mine != null && theirs != null && pA != pD
    val order = if (byPriority) (if (pA > pD) Order.FIRST else Order.LAST) else orderOf(sA, sD, reversed = false)
    val speed = speedText(atk.name, sA, mine?.move?.name, pA, def.name, sD, theirs?.move?.name, pD, byPriority)
    val trickRoom = if (byPriority || sA == sD) null else "Under Trick Room, ${if (sA < sD) atk.name else def.name} moves first"

    fun duelist(s: MatchupSet, h: Hit?, theirHit: Hit?, target: Side) = Duelist(s.name, h?.move?.name, h?.uses, h?.turnsAgainst(theirHit), h?.let { sureAt(it, target) } == true)
    val (verdict, winner) = verdictText(duelist(atk, mine, theirs, def.side), duelist(def, theirs, mine, atk.side), order, byPriority)
    val winnerSet = when (winner) { 0 -> atk; 1 -> def; else -> null }
    val edge = when { winnerSet == null -> Edge.EVEN; winnerSet === page -> Edge.PAGE; else -> Edge.OTHER }
    val calc = when {
        mine != null -> inputs
        theirs != null -> back
        else -> null
    }
    return MatchupDetail(
        view, page, other, atk, def, best, theirs?.let { moveLine(data, it, atk.side, field) }, speed, trickRoom, verdict, edge,
        sourceText(page, other), fieldText(data, field, listOf(atk, def)), calc,
        first = when (order) { Order.FIRST -> "${atk.name} first"; Order.LAST -> "${def.name} first"; else -> "Speed tie" },
        speeds = if (atk === page) "$sA vs $sD" else "$sD vs $sA", byPriority = byPriority,
    )
}

/** Whether [h]'s likely KO ([Hit.uses]) is a sure one: the calc's KO odds at that many uses are certain. */
private fun sureAt(h: Hit, target: Side): Boolean {
    val uses = h.uses ?: return false
    return h.damage.koByUse(uses, target.item == "sitrusberry")[uses - 1] >= SURE_KO
}

/** [h] in words, against [target] on [field]. */
internal fun moveLine(data: GameData, h: Hit, target: Side, field: Field, strongest: Boolean = false): MoveLine {
    val immune = h.damage.effectiveness == 0.0
    val notes = buildList {
        if (!immune && field.doubles && field.spreadHitsMultiple && h.move.target in SPREAD_TARGETS) add("spread ×0.75")
        if (!immune && target.item == "sitrusberry" && (h.ko?.hits ?: 2) > 1) add("counts Sitrus Berry")
        if (h.damage.holdsOn) add(if (h.damage.sturdy) "Sturdy holds on" else "Focus Sash holds on")
        h.catch?.let(::add)
        if (immune) blockedReason(data, h.damage)?.takeIf { it != "fails" }?.let { add("blocked by $it") }
    }
    return MoveLine(h.move.id, h.move.name, h.move.type, h.damage.minPercent, h.damage.maxPercent, koText(h.ko, immune), h.damage.effectiveness, notes, strongest,
        category = h.move.category, band = verdictOf(h.ko, immune).let { koBadgeBand(it.kind, h.ko?.hits) }, hp = "${h.damage.min}–${h.damage.max} of ${h.damage.defenderHp} HP",
    )
}

/**
 * The Speed line: "Pikachu moves first (154 vs 112)", "Speed tie (112 vs 112)", or with priority deciding "Pikachu moves first:
 * Quick Attack has priority +1".
 */
internal fun speedText(a: String, sA: Int, moveA: String?, pA: Int, d: String, sD: Int, moveD: String?, pD: Int, byPriority: Boolean): String = when {
    byPriority && pA > pD -> "$a moves first: " + if (pA > 0) "$moveA has priority ${signed(pA)}" else "$moveD has priority ${signed(pD)}"
    byPriority -> "$d moves first: " + if (pD > 0) "$moveD has priority ${signed(pD)}" else "$moveA has priority ${signed(pA)}"
    sA == sD -> "Speed tie ($sA vs $sD)"
    sA > sD -> "$a moves first ($sA vs $sD)"
    else -> "$d moves first ($sD vs $sA)"
}

private fun signed(p: Int) = if (p > 0) "+$p" else "−${-p}"

/**
 * Where the two sets come from: "Most common sets · Smogon, Nov 2026", "Typical builds", or each side's when they differ
 * ("Pikachu: most common set, Smogon, Nov 2026 · Primarina: typical build").
 */
internal fun sourceText(a: MatchupSet, b: MatchupSet): String = when {
    a.source == null && b.source == null -> "Typical builds"
    a.source != null && a.source == b.source -> "Most common sets · ${a.source.label}"
    else -> listOf(a, b).joinToString(" · ") { s -> s.source?.let { "${s.name}: most common set, ${it.label}" } ?: "${s.name}: typical build" }
}

private val WEATHER_WORDS = mapOf(Weather.SUN to "Sun", Weather.RAIN to "Rain", Weather.SAND to "Sand", Weather.SNOW to "Snow")
private val TERRAIN_WORDS = mapOf(
    Terrain.ELECTRIC to "Electric Terrain", Terrain.GRASSY to "Grassy Terrain", Terrain.PSYCHIC to "Psychic Terrain", Terrain.MISTY to "Misty Terrain",
)

/**
 * What the numbers assume: "No boosts, no field", or the weather and terrain an ability brings ("No boosts · Sun from Drought"),
 * and "Intimidate not applied" when either side has it ([intimidateCounts]: the numbers do count it).
 */
internal fun fieldText(data: GameData, field: Field, sides: List<MatchupSet>, intimidateCounts: Boolean = false): String {
    fun from(setters: Map<String, *>, value: Any) = sides.firstOrNull { setters[it.abilityId] == value }?.ability
    val parts = listOfNotNull(
        WEATHER_WORDS[field.weather]?.let { w -> from(WEATHER_SETTERS, field.weather)?.let { "$w from $it" } ?: w },
        TERRAIN_WORDS[field.terrain]?.let { t -> from(TERRAIN_SETTERS, field.terrain)?.let { "$t from $it" } ?: t },
    )
    val base = if (parts.isEmpty()) "No boosts, no field" else (listOf("No boosts") + parts).joinToString(" · ")
    val intimidate = sides.any { it.abilityId == "intimidate" }
    return if (!intimidate) base else if (intimidateCounts) "$base · Intimidate counts" else "$base · Intimidate not applied"
}

/** "Pikachu's", "Iron Hands'". */
internal fun possessive(name: String): String = if (name.endsWith("s")) "$name'" else "$name's"

/** What TalkBack reads for a move line: "Thunderbolt, Electric, 104.3 to 123.5 percent, OHKO, super effective, spread ×0.75". */
internal fun moveLineSpoken(m: MoveLine): String = listOfNotNull(
    m.name, m.type, if (m.effectiveness == 0.0) null else "${"%.1f".format(java.util.Locale.ROOT, m.minPercent)} to ${"%.1f".format(java.util.Locale.ROOT, m.maxPercent)} percent",
    m.ko, effectivenessWords(m.effectiveness), if (m.strongest) "strongest" else null,
).plus(m.notes).joinToString(", ")

/** "super effective", "super effective ×4", "not very effective"; null for neutral and no effect (the KO words say that). */
internal fun effectivenessWords(e: Double): String? = when {
    e >= 4.0 -> "super effective ×4"
    e >= 2.0 -> "super effective"
    e > 0.0 && e < 1.0 -> "not very effective"
    else -> null
}
