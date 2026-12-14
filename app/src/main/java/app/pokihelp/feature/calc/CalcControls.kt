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

/** "100 BP · spread"; unsupported moves (basePower 0, special formulas) read "Not supported yet". */
fun moveLine(move: Move, supported: Boolean = move.power > 0): String =
    if (!supported) "Not supported yet"
    else "${move.power} BP" + if (move.target in SPREAD_TARGETS) " · spread" else ""

fun spSummary(sp: Stats): String = "${sp.hp}/${sp.atk}/${sp.def}/${sp.spa}/${sp.spd}/${sp.spe}"

fun spSpoken(sp: Stats): String = "HP ${sp.hp}, Atk ${sp.atk}, Def ${sp.def}, SpA ${sp.spa}, SpD ${sp.spd}, Spe ${sp.spe}"

fun enumLabel(e: Enum<*>): String = e.name.lowercase().replaceFirstChar { it.uppercase() }

/** One line under the collapsed Field header: the format plus everything switched on. */
fun fieldSummary(field: Field, tailwind: Boolean, trickRoom: Boolean = false): String = buildList {
    add(if (field.doubles) "Doubles" else "Singles")
    if (field.weather != Weather.NONE) add(enumLabel(field.weather))
    if (field.terrain != Terrain.NONE) add("${enumLabel(field.terrain)} Terrain")
    if (field.reflect) add("Reflect")
    if (field.lightScreen) add("Light Screen")
    if (field.auroraVeil) add("Aurora Veil")
    if (field.doubles && field.helpingHand) add("Helping Hand")
    if (field.doubles && field.friendGuard) add("Friend Guard")
    if (field.crit) add("Crit")
    if (tailwind) add("Tailwind")
    if (trickRoom) add("Trick Room")
}.joinToString(" · ")
