package app.pokihelp.feature.board

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.koChanceBand
import app.pokihelp.core.designsystem.rollRange
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.isPriorityBlock
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.FIELD_WIDE_ABILITIES
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.teams.page.SpeedLine
import app.pokihelp.feature.teams.page.SpeedRow

/** "+1" or "−1" (a true minus, as the calc writes stages). */
private fun signed(n: Int) = if (n > 0) "+$n" else if (n < 0) "−${-n}" else "0"

/** "HP 50% · Atk +1 · Spe −1 · Burned": what differs from a fresh Pokémon; null when nothing does. */
fun monStateText(mon: BoardMon): String? = listOfNotNull(
    "HP ${mon.side.hpPercent}%".takeIf { mon.side.hpPercent < 100 },
    *Stat.entries.filter { mon.stage(it) != 0 }.map { "${it.short} ${signed(mon.stage(it))}" }.toTypedArray(),
    mon.side.status.label.takeIf { mon.side.status != Status.NONE },
).takeIf { it.isNotEmpty() }?.joinToString(" · ")

/** The small tags on a card: each stage in force, an Intimidate across the field included ("−1 Atk"), then the status. */
fun monTags(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot): List<String> {
    val mon = mons[spot] ?: return emptyList()
    val drops = intimidateStages(data, mons, field, spot)
    return Stat.entries.mapNotNull { s -> (mon.stage(s) + (drops[s] ?: 0)).coerceIn(-6, 6).takeIf { it != 0 }?.let { "${signed(it)} ${s.short}" } } +
        listOfNotNull(mon.side.status.label.takeIf { mon.side.status != Status.NONE })
}

/** "Choice Scarf · Jolly · 32 Atk 32 Spe": the set in one line. */
fun boardSetLine(data: GameData, mon: BoardMon): String = listOfNotNull(
    mon.side.item?.let { data.itemsById[it]?.name }, mon.side.nature.displayName,
    Stat.entries.filter { mon.side.sp[it] > 0 }.joinToString(" ") { "${mon.side.sp[it]} ${it.short}" }.ifEmpty { null },
).joinToString(" · ")

/** "185–219%"; "0%" without any damage. */
fun hitRange(h: BoardHit): String = if (h.damage.effectiveness == 0.0) "0%" else rollRange(h.damage.minPercent, h.damage.maxPercent)

/** The KO colour of a hit: green without damage, else by how many uses it takes. */
fun koBandOf(h: BoardHit): KoBand = if (h.damage.effectiveness == 0.0) KoBand.SURVIVES else h.ko?.let { koChanceBand(it.hits) } ?: KoBand.THREE_PLUS

/** Under a move's name: "Garchomp · 100 BP · hits everyone beside it", with what a spread hit costs. */
fun moveLine(data: GameData, mons: Map<Spot, BoardMon>, spot: Spot, move: Move, hits: List<BoardHit>): String = listOfNotNull(
    nameAt(data, mons, spot), "${move.power} BP".takeIf { move.power > 0 },
    when (move.target) {
        "allAdjacent" -> "hits everyone beside it"
        "allAdjacentFoes" -> "hits both foes"
        else -> hitsCaption(move, hits)?.replaceFirstChar { it.lowercase() }
    },
    "×0.75 each".takeIf { hits.any { h -> h.spread } },
).joinToString(" · ")

/** What TalkBack reads for a move on a card: "Earthquake: Sneasler 185–219%, OHKO; Kingambit 53–64%, 2HKO". */
fun moveSpoken(data: GameData, mons: Map<Spot, BoardMon>, move: Move, hits: List<BoardHit>?): String =
    if (hits.isNullOrEmpty()) "${move.name}: no damage"
    else "${move.name}: " + hits.joinToString("; ") { "${nameAt(data, mons, it.target)}${if (it.target.mine) " (yours)" else ""} ${hitRange(it)}, ${koWord(it)}" }

/** The KO word for a hit: "Blocked" (priority stopped), "Immune" (no effect), "5+ hits" (no KO in five), else the calc's badge ("2HKO", "43.8% OHKO"). */
fun koWord(h: BoardHit): String = when {
    isPriorityBlock(h.damage.hits.first().blockedBy) -> "Blocked" // Armor Tail and the like, or Psychic Terrain
    h.damage.effectiveness == 0.0 -> "Immune"
    h.ko == null -> "5+ hits"
    else -> badgeText(h.ko)
}

/** Over a one-target move's rows: each foe is shown as if aimed at, so it must not read as a spread hit. */
const val ONE_TARGET = "One target: pick who in battle"

/**
 * The caption over a move's rows: "Hits 2: ×0.75 each" for a spread hit, [ONE_TARGET] for a one-target move shown on two or more
 * ("One target, at random" for Outrage-style moves); null with one row (nothing to pick).
 */
fun hitsCaption(move: Move, hits: List<BoardHit>): String? = when {
    hits.any { it.spread } -> "Hits ${hits.size}: ×0.75 each"
    hits.size < 2 || move.target in SPREAD_TARGETS -> null
    move.target == "randomNormal" -> "One target, at random"
    else -> ONE_TARGET
}

private fun stageName(stat: Stat) = when (stat) {
    Stat.ATK -> "Attack"
    Stat.SPA -> "Sp. Atk"
    Stat.DEF -> "Defense"
    Stat.SPD -> "Sp. Def"
    Stat.SPE -> "Speed"
    else -> stat.name
}

/**
 * The note on a Pokémon the board's Intimidate reaches: "Intimidate: Attack −1", "Intimidate ×2: Attack −2", "Intimidate: Attack +1
 * (Defiant)" when its ability changes the drop, "Intimidate: blocked by Clear Body". Null when no Intimidate faces it (or it is off).
 */
fun intimidateNote(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot): String? {
    val n = intimidatesOn(data, mons, field, spot)
    val mon = mons[spot]
    if (n == 0 || mon == null) return null
    val ability = boardAbility(data, mon)
    val abilityName = data.abilitiesById[ability]?.name ?: ability
    val head = if (n > 1) "Intimidate ×$n" else "Intimidate"
    val stages = intimidateStages(data, mons, field, spot)
    if (stages.isEmpty()) return "$head: blocked by $abilityName"
    val text = Stat.entries.filter { it in stages }.joinToString(", ") { "${stageName(it)} ${signed(stages.getValue(it))}" }
    return "$head: $text" + if (stages != mapOf(Stat.ATK to -n)) " ($abilityName)" else ""
}

/** Your two are slots 0 and 1 on the Speed line (so they are tappable); foes have none. */
fun slotOf(spot: Spot): Int? = when (spot) { Spot.YOU_1 -> 0; Spot.YOU_2 -> 1; else -> null }

fun spotOfSlot(slot: Int): Spot = if (slot == 0) Spot.YOU_1 else Spot.YOU_2

/** The order as the Speed line's rows, in turn order: yours carry a slot, foes none; ties name the others. */
fun boardSpeedRows(data: GameData, mons: Map<Spot, BoardMon>, order: List<OrderEntry>): List<SpeedRow> = order.mapNotNull { e ->
    val side = mons[e.spot]?.side ?: return@mapNotNull null
    val species = data.speciesById[side.speciesId] ?: return@mapNotNull null
    SpeedRow(
        SpeedLine(slotOf(e.spot), species, defenderBattler(data, side), side.nature, side.sp.spe, null),
        e.speed, emptyList(), e.tiesWith.mapNotNull { t -> mons[t]?.side?.speciesId?.let(data.speciesById::get) },
    )
}

internal fun nameAt(data: GameData, mons: Map<Spot, BoardMon>, spot: Spot): String =
    mons[spot]?.side?.speciesId?.let(data.speciesById::get)?.let(::displayName) ?: "?"

/** "Fake Out +3", "Earthquake", or null with no move picked. */
private fun moveText(data: GameData, e: OrderEntry): String? {
    val move = e.moveId?.let(data.movesById::get) ?: return null
    return move.name + if (e.priority != 0) " ${signed(e.priority)}" else ""
}

/** One order row: "Incineroar · Fake Out +3", or the name alone with no move picked. */
fun orderLineText(data: GameData, mons: Map<Spot, BoardMon>, e: OrderEntry): String =
    listOfNotNull(nameAt(data, mons, e.spot), moveText(data, e)).joinToString(" · ")

/** "Ties with Garchomp (foe)": who else has the same Speed in the same bracket; null when nobody does. */
fun tiesText(data: GameData, mons: Map<Spot, BoardMon>, e: OrderEntry): String? = e.tiesWith.takeIf { it.isNotEmpty() }?.let { ts ->
    "Ties with " + ts.joinToString(" and ") { t -> nameAt(data, mons, t) + if (t.mine) " (yours)" else " (foe)" }
}

/** The line under the Speed line: "First: Incineroar, Fake Out +3", with "· tie" when the first place is shared. */
fun boardOrderSummary(data: GameData, mons: Map<Spot, BoardMon>, order: List<OrderEntry>): String {
    val top = order.firstOrNull() ?: return ""
    val who = nameAt(data, mons, top.spot) + if (top.spot.mine) "" else " (foe)"
    return "First: $who" + (moveText(data, top)?.let { ", $it" } ?: "") + if (top.tiesWith.isNotEmpty()) " · tie" else ""
}

/** "Sun, Grassy Terrain, Trick Room, your Tailwind, foe Reflect", "Intimidate off" when its switch is off, or "Nothing set". */
fun boardFieldSummary(f: BoardField): String = listOfNotNull(
    enumLabel(f.weather).takeIf { f.weather != Weather.NONE },
    "${enumLabel(f.terrain)} Terrain".takeIf { f.terrain != Terrain.NONE },
    "Trick Room".takeIf { f.trickRoom },
    "your Tailwind".takeIf { f.myTailwind }, "your Reflect".takeIf { f.myReflect }, "your Light Screen".takeIf { f.myLightScreen },
    "your Aurora Veil".takeIf { f.myAuroraVeil }, "your Helping Hand".takeIf { f.myHelpingHand }, "your Friend Guard".takeIf { f.myFriendGuard },
    "foe Tailwind".takeIf { f.foeTailwind }, "foe Reflect".takeIf { f.foeReflect }, "foe Light Screen".takeIf { f.foeLightScreen },
    "foe Aurora Veil".takeIf { f.foeAuroraVeil }, "foe Helping Hand".takeIf { f.foeHelpingHand }, "foe Friend Guard".takeIf { f.foeFriendGuard },
    *FIELD_WIDE_ABILITIES.filter { it.first in f.fieldAbilities }.map { it.second }.toTypedArray(),
    "critical hits".takeIf { f.crit },
    "Intimidate off".takeIf { !f.autoIntimidate },
).takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar { it.uppercase() } ?: "Nothing set"
