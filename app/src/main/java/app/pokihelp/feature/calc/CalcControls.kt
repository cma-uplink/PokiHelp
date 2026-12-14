package app.pokihelp.feature.calc

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName

/** Same ranking as global search: exact, then prefix, then substring, then small typos; accent-insensitive. */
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

/** The attacker stepper's label: the stat the move attacks with (Body Press: Defense; Foul Play: the target's Attack). */
fun boostLabel(move: Move): String = when {
    move.id in TARGET_ATTACK -> "Target's Attack boost"
    else -> when (offenseStat(move)) {
        Stat.DEF -> "Defense boost"
        Stat.SPA -> "Sp. Atk boost"
        else -> "Attack boost"
    }
}

/** One line of the rolls panel: [label] null for a one-hit move. */
data class RollGroup(val label: String?, val rolls: List<Int>)

/** A one-hit move or identical hits list their 16 rolls once; otherwise (Triple Axel) each hit gets its own line. */
fun rollGroups(d: MoveDamage): List<RollGroup> = when {
    d.hits.size == 1 -> listOf(RollGroup(null, d.rolls))
    d.sameHits -> listOf(RollGroup("Each of ${d.hits.size} hits", d.rolls))
    else -> d.hits.mapIndexed { i, h -> RollGroup("Hit ${i + 1}", h.rolls) }
}

/** The folded row that opens [CALC_FOOTNOTE]. */
const val FOOTNOTE_TITLE = "What the calc doesn't count"

/** What the calc still does not model, under the Damage tab. */
const val CALC_FOOTNOTE = "Not modelled: damage assumes full HP; abilities other than Intimidate are not applied; Levitate and Air Balloon " +
    "are not applied; accuracy is not applied (multi-hit moves use the hit count you set). Knock Off, Hex and Acrobatics ignore their " +
    "bonus conditions, and Facade doubles only from Burn. Moves whose power depends on weight or HP are not supported yet."

/** Under the result card's speed line. */
const val SPEED_FOOTNOTE = "Speed stages, Choice Scarf and paralysis not counted."
