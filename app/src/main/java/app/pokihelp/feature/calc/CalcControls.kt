package app.pokihelp.feature.calc

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName

/** Same ranking as global search: exact, then prefix, then substring; accent-insensitive. */
fun filterRoster(roster: List<Species>, query: String): List<Species> {
    val q = normalizeForSearch(query)
    return if (q.isEmpty()) roster else rankByName(roster, q, roster.size) { it.name }
}

/** "100 BP · spread"; basePower-0 moves read "Not supported yet". */
fun moveLine(move: Move): String =
    if (move.power <= 0) "Not supported yet"
    else "${move.power} BP" + if (move.target in SPREAD_TARGETS) " · spread" else ""

fun spSummary(sp: Stats): String = "${sp.hp}/${sp.atk}/${sp.def}/${sp.spa}/${sp.spd}/${sp.spe}"

fun enumLabel(e: Enum<*>): String = e.name.lowercase().replaceFirstChar { it.uppercase() }

/** One line under the collapsed Field header: the format plus everything switched on. */
fun fieldSummary(field: Field, tailwind: Boolean): String = buildList {
    add(if (field.doubles) "Doubles" else "Singles")
    if (field.weather != Weather.NONE) add(enumLabel(field.weather))
    if (field.terrain != Terrain.NONE) add("${enumLabel(field.terrain)} Terrain")
    if (field.reflect) add("Reflect")
    if (field.lightScreen) add("Light Screen")
    if (field.auroraVeil) add("Aurora Veil")
    if (field.helpingHand) add("Helping Hand")
    if (field.friendGuard) add("Friend Guard")
    if (field.crit) add("Crit")
    if (tailwind) add("Tailwind")
}.joinToString(" · ")
