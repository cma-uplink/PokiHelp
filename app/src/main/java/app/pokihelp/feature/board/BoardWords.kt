package app.pokihelp.feature.board

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.teams.page.SpeedLine
import app.pokihelp.feature.teams.page.SpeedRow

/** "+1" or "−1" (a true minus, as the calc writes stages). */
private fun signed(n: Int) = if (n > 0) "+$n" else if (n < 0) "−${-n}" else "0"

/** "HP 50% · Atk +1 · Spe −1 · Burned": what differs from a fresh Pokémon; null when nothing does. */
fun monStateText(mon: BoardMon): String? = listOfNotNull(
    "HP ${mon.side.hpPercent}%".takeIf { mon.side.hpPercent < 100 },
    "Atk ${signed(mon.side.boost)}".takeIf { mon.side.boost != 0 },
    "Spe ${signed(mon.speStage)}".takeIf { mon.speStage != 0 },
    mon.side.status.label.takeIf { mon.side.status != Status.NONE },
).takeIf { it.isNotEmpty() }?.joinToString(" · ")

/** The KO word for a hit: "No effect" (immune), "5+ hits" (no KO in five), else the calc's badge ("2HKO", "43.8% OHKO"). */
fun koWord(h: BoardHit): String = when {
    h.damage.effectiveness == 0.0 -> "No effect"
    h.ko == null -> "5+ hits"
    else -> badgeText(h.ko)
}

/** "38.2–45.1% · 2HKO", or just "No effect". */
fun hitNumbers(h: BoardHit): String = if (h.damage.effectiveness == 0.0) koWord(h) else "${formatRange(h.damage.minPercent, h.damage.maxPercent)} · ${koWord(h)}"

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

private fun nameAt(data: GameData, mons: Map<Spot, BoardMon>, spot: Spot): String =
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

/** "Sun, Grassy Terrain, Trick Room, your Tailwind, foe Reflect", or "Nothing set". */
fun boardFieldSummary(f: BoardField): String = listOfNotNull(
    enumLabel(f.weather).takeIf { f.weather != Weather.NONE },
    "${enumLabel(f.terrain)} Terrain".takeIf { f.terrain != Terrain.NONE },
    "Trick Room".takeIf { f.trickRoom },
    "your Tailwind".takeIf { f.myTailwind }, "your Reflect".takeIf { f.myReflect }, "your Light Screen".takeIf { f.myLightScreen },
    "foe Tailwind".takeIf { f.foeTailwind }, "foe Reflect".takeIf { f.foeReflect }, "foe Light Screen".takeIf { f.foeLightScreen },
).takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar { it.uppercase() } ?: "Nothing set"
