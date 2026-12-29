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
    return if (normalizeForSearch(query).isEmpty()) roster else rankByName(roster, query, roster.size) { it.name }
}

/** "100 BP · spread" (Doubles only: Singles has no spread penalty); unsupported moves (basePower 0, special formulas) read "Not supported yet". */
fun moveLine(move: Move, supported: Boolean = move.power > 0, doubles: Boolean = true): String =
    if (!supported) "Not supported yet"
    else "${move.power} BP" + if (doubles && move.target in SPREAD_TARGETS) " · spread" else ""

/** B15: the spread with the zeros dropped, then the stat it makes: "HP 2 · Atk 32 · Spe 32 → Atk 200" ("No SP → Atk 200" with none). */
fun spOnly(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No SP" }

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
    if (field.doubles) (ALLY_ABILITIES + FIELD_WIDE_ABILITIES).forEach { (id, name) -> if (id in field.fieldAbilities) add(name) }
    if (field.doubles) GUARD_ABILITIES.forEach { (id, name) -> if (id in field.fieldAbilities) add("$name (defender's ally)") }
    if (field.crit) add("Crit")
    if (tailwind) add("Tailwind")
    if (trickRoom) add("Trick Room")
}.joinToString(" · ")

/** Field toggles (spec 4) for abilities the attacker's ally brings: id to name. */
val ALLY_ABILITIES = listOf("battery" to "Battery", "powerspot" to "Power Spot", "steelyspirit" to "Steely Spirit")

/**
 * Abilities the defender's ally can bring that stop priority moves aimed at the defender (the Damage tab passes any of them on);
 * the Field panel offers the first, the one Champions players meet.
 */
val GUARD_ABILITIES = listOf("armortail" to "Armor Tail", "queenlymajesty" to "Queenly Majesty", "dazzling" to "Dazzling")

/** Field toggles for abilities that work for every Pokémon in play, whoever has them. */
val FIELD_WIDE_ABILITIES = listOf(
    "fairyaura" to "Fairy Aura", "darkaura" to "Dark Aura", "aurabreak" to "Aura Break",
    "tabletsofruin" to "Tablets of Ruin", "swordofruin" to "Sword of Ruin", "vesselofruin" to "Vessel of Ruin", "beadsofruin" to "Beads of Ruin",
)

fun withFieldAbility(field: Field, id: String, on: Boolean): Field =
    field.copy(fieldAbilities = if (on) field.fieldAbilities + id else field.fieldAbilities - id)

/** The attacker stepper's label: the stat the move attacks with (Body Press: Defense; Foul Play: the target's Attack). */
fun boostLabel(move: Move): String = if (move.id in TARGET_ATTACK) "Target's Attack boost" else stageLabel(offenseStat(move))
/** "Defense boost": the stepper of one stat's stage. */
fun stageLabel(stat: Stat): String = when (stat) {
    Stat.DEF -> "Defense boost"
    Stat.SPA -> "Sp. Atk boost"
    Stat.SPD -> "Sp. Def boost"
    Stat.SPE -> "Speed boost"
    else -> "Attack boost"
}
/** "+1", "0" or "\u22122": a stage as the steppers write it. */
fun stageText(n: Int): String = if (n > 0) "+$n" else if (n < 0) "\u2212${-n}" else "0"

/** One line of the rolls panel: [label] null for a one-hit move. */
data class RollGroup(val label: String?, val rolls: List<Int>)

/** A one-hit move or identical hits list their 16 rolls once; otherwise (Triple Axel) each hit gets its own line. */
fun rollGroups(d: MoveDamage): List<RollGroup> = when {
    d.hits.size == 1 -> listOf(RollGroup(null, d.rolls))
    d.sameHits -> listOf(RollGroup("Each of ${d.hits.size} hits", d.rolls))
    else -> d.hits.mapIndexed { i, h -> RollGroup("Hit ${i + 1}", h.rolls) }
}

/** The title of [CALC_FOOTNOTE_LINES]' section behind the top bar's "?" on the Damage tab. */
const val FOOTNOTE_TITLE = "What the calc doesn't count"

/** What the calc still does not model, one help line each (the Damage tab's [CALC_FOOTNOTE_HELP]). */
val CALC_FOOTNOTE_LINES = listOf(
    "Not counted yet: accuracy and evasion stages.",
    "Also not counted yet: ally abilities other than the ones under Field (Friend Guard, Battery, Power Spot, Steely Spirit), " +
        "moves that depend on the last turn (Stomping Tantrum, Lash Out, Assurance), and Rivalry.",
    "Counter, Mirror Coat, Metal Burst, Comeuppance, Spit Up and Beat Up are not supported.",
)

/** Under the rolls, with the speed line's details. */
const val SPEED_FOOTNOTE = "Speed counts Choice Scarf, paralysis, Tailwind and Speed stages."
