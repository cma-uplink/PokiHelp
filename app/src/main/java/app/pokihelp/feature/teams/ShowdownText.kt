package app.pokihelp.feature.teams

import app.pokihelp.core.domain.natureNamed
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.calc.withSp

/** A parsed paste: the slots that could be read, and one plain-English note for everything changed or dropped. */
data class ImportResult(val name: String?, val slots: List<TeamSlot>, val notes: List<String>)

/*
 * Showdown team text, the format its teambuilder imports and exports.
 * Showdown's Champions formats keep Stat Points in the "EVs:" line (its validator says "Stat Points" and caps them at 32
 * per stat and the format's 66 total), so "EVs:" maps 1:1 to SP. A spread over those limits (pasted from a
 * non-Champions format) is converted and noted, see [parseSp]. "Shiny: Yes" is kept; another Level is noted; IVs, Tera Type,
 * gender, happiness and nicknames don't exist in our team model and are ignored.
 */
fun parseShowdownTeam(text: String, data: GameData): ImportResult {
    val notes = mutableListOf<String>()
    var name: String? = null
    val blocks = mutableListOf<List<String>>()
    var block = mutableListOf<String>()
    fun endBlock() { if (block.isNotEmpty()) blocks += block; block = mutableListOf() }
    for (raw in text.lines()) {
        val line = raw.trim()
        when {
            line.startsWith("===") -> {
                endBlock()
                if (blocks.isNotEmpty() || name != null) { notes += "Only the first team was imported."; break }
                // "=== [gen9championsvgc2026regmd] Rain ===" -> "Rain"
                name = line.trim('=', ' ').substringAfter("]").trim().ifEmpty { null }
            }
            line.isEmpty() -> endBlock()
            else -> block += line
        }
    }
    endBlock()
    val lookup = Lookup(data)
    val slots = mutableListOf<TeamSlot>()
    for ((i, b) in blocks.withIndex()) {
        // Stop at six, so sets that are dropped anyway add no notes.
        if (slots.size == TEAM_SIZE) { notes += "Only the first $TEAM_SIZE Pokémon were imported (${blocks.size - i} more skipped)."; break }
        parseSet(b, data, lookup, notes)?.let { slots += it }
    }
    return ImportResult(name, slots, notes)
}

/**
 * Showdown text for the filled slots, in Showdown's own export layout (SP written as "EVs:", as Champions formats expect).
 * No "=== name ===" header (Showdown's single-team import box doesn't expect one), so a re-import gets a new name;
 * empty move slots are skipped, so moves move up on a round trip.
 */
fun formatShowdownTeam(team: Team, data: GameData): String =
    team.slots.map { formatShowdownSet(it, data) }.filter { it.isNotEmpty() }.joinToString("\n")

/** One parsed set: the slot (null when no Pokémon could be read) and plain-English notes, as [parseShowdownTeam] gives. */
data class SetImport(val slot: TeamSlot?, val notes: List<String>)

/**
 * Reads the first set of [text] (one set, or a whole team: a "=== name ===" header is skipped) with the team importer's
 * rules: SP from "EVs:", Megas as their base form holding the stone, unknown parts dropped with a note. A paste with more
 * sets adds the note "Only the first Pokémon was used."
 */
fun parseShowdownSet(text: String, data: GameData): SetImport {
    val blocks = text.lines().map { it.trim() }.filterNot { it.startsWith("===") }
        .joinToString("\n").split(Regex("\n{2,}")).map { b -> b.lines().filter { it.isNotEmpty() } }.filter { it.isNotEmpty() }
    if (blocks.isEmpty()) return SetImport(null, listOf("No Pokémon found in the text."))
    val notes = mutableListOf<String>()
    val slot = parseSet(blocks.first(), data, Lookup(data), notes)
    if (blocks.size > 1) notes += "Only the first Pokémon was used."
    return SetImport(slot, notes)
}

/** One slot as Showdown text, in the layout of [formatShowdownTeam], ending in a newline; "" when the slot has no species. */
fun formatShowdownSet(slot: TeamSlot, data: GameData): String {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return ""
    return buildString {
        append(species.name)
        slot.item?.let { append(" @ ").append(data.itemsById[it]?.name ?: it) }
        append('\n')
        slot.ability?.let { append("Ability: ").append(data.abilitiesById[it]?.name ?: it).append('\n') }
        append("Level: ").append(data.rules.level).append('\n')
        if (slot.shiny) append("Shiny: Yes\n")
        val sp = Stat.entries.filter { slot.sp[it] > 0 }.joinToString(" / ") { "${slot.sp[it]} ${it.short}" }
        if (sp.isNotEmpty()) append("EVs: ").append(sp).append('\n')
        append(slot.nature.displayName).append(" Nature\n")
        slot.moves.filterNotNull().forEach { append("- ").append(data.movesById[it]?.name ?: it).append('\n') }
    }
}

/** Name-or-id lookups that match Showdown's spelling ("Flabébé", "flabebe", "Mr. Mime"). */
private class Lookup(data: GameData) {
    private fun <T> index(items: List<T>, id: (T) -> String, name: (T) -> String): Map<String, T> =
        items.associateBy(id) + items.associateBy { normalizeForSearch(name(it)) }
    val species = index(data.species, { it.id }, { it.name })
    val items = index(data.items, { it.id }, { it.name })
    val abilities = index(data.abilities, { it.id }, { it.name })
    val moves = index(data.moves, { it.id }, { it.name })
}

/** Ends the note about a set whose text names no ability although there is a choice. */
const val NO_ABILITY_NOTE = "no ability in the text, so pick one."

private fun parseSet(lines: List<String>, data: GameData, lookup: Lookup, notes: MutableList<String>): TeamSlot? {
    // "Nickname (Species) (M) @ Item"
    val head = lines.first()
    val itemName = head.substringAfter(" @ ", "").trim()
    var who = head.substringBefore(" @ ").trim().removeSuffix("(M)").removeSuffix("(F)").trim()
    if (who.endsWith(")") && "(" in who) who = who.substringAfterLast("(").removeSuffix(")").trim()
    var species = lookup.species[normalizeForSearch(who)]
    if (species == null) { notes += "Skipped \"$who\": not a Pokémon in the game data."; return null }
    var item = if (itemName.isEmpty()) null else lookup.items[normalizeForSearch(itemName)]
    if (itemName.isNotEmpty() && item == null) notes += "${displayName(species)}: unknown item \"$itemName\" was dropped."
    if (species.isMega) {
        val base = species.battleOnly?.let { lookup.species[normalizeForSearch(it)] }
        val stone = species.megaItem?.let(data.itemsById::get)
        if (base != null) {
            if (item == null) item = stone
            val how = if (stone == null) "" else if (item == stone) " holding ${stone.name}" else "; give it ${stone.name} to Mega Evolve"
            notes += "${displayName(species)} was imported as ${displayName(base)}$how."
            species = base
        }
    } else if (species.isBattleOnly) {
        // Aegislash-Blade, Mimikyu-Busted...: a team can't start in that form, so it would show as not legal.
        val base = species.battleOnly?.let { lookup.species[normalizeForSearch(it)] }
        if (base != null) {
            notes += "${displayName(species)} was imported as ${displayName(base)}: it takes that form only in battle."
            species = base
        }
    }
    // With a choice to make, the player makes it: nothing is picked for them (as in the editor).
    var slot = TeamSlot(speciesId = species.id, ability = abilityIds(species).singleOrNull(), item = item?.id)
    var abilityGiven = false
    val moves = mutableListOf<String>()
    for (line in lines.drop(1)) {
        when {
            line.startsWith("Ability:") -> {
                val a = line.removePrefix("Ability:").trim()
                val ability = lookup.abilities[normalizeForSearch(a)]
                abilityGiven = true
                if (ability == null) notes += "${displayName(species)}: unknown ability \"$a\"${if (slot.ability == null) ", so pick one" else " was dropped"}."
                else slot = slot.copy(ability = ability.id)
            }
            line.startsWith("Shiny:") -> slot = slot.copy(shiny = line.removePrefix("Shiny:").trim().equals("yes", ignoreCase = true))
            line.startsWith("EVs:") -> slot = slot.copy(sp = parseSp(line.removePrefix("EVs:"), data) { notes += "${displayName(species)}: $it" })
            line.endsWith(" Nature") -> {
                val word = line.removeSuffix(" Nature").trim()
                val nature = natureNamed(word) // "Hardy Nature" reads as Serious: Champions has no Hardy, and the stats are the same
                if (nature == null) notes += "${displayName(species)}: unknown nature \"$word\"; kept Serious." else slot = slot.copy(nature = nature)
            }
            line.startsWith("-") || line.startsWith("~") -> {
                val m = line.drop(1).trim()
                val move = lookup.moves[normalizeForSearch(m)]
                when {
                    move == null -> notes += "${displayName(species)}: unknown move \"$m\" was dropped."
                    moves.size == MOVES_PER_SLOT -> notes += "${displayName(species)}: only the first $MOVES_PER_SLOT moves were kept."
                    else -> moves += move.id
                }
            }
            line.startsWith("Level:") -> line.removePrefix("Level:").trim().toIntOrNull()?.takeIf { it != data.rules.level }
                ?.let { notes += "${displayName(species)}: level $it changed to ${data.rules.level}" }
            // IVs, Tera Type, Happiness and the rest have no place in a Champions team.
        }
    }
    if (!abilityGiven && slot.ability == null) notes += "${displayName(species)}: $NO_ABILITY_NOTE"
    return slot.copy(moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) })
}

/**
 * "32 HP / 32 Atk / 2 Spe" -> SP. A spread over the SP limits is a classic EV spread: each value becomes (EV + 4) / 8,
 * the stat it adds at level 50 with 31 IVs (252 -> 32, 4 -> 1), then the calc's SP rules clamp what is still over.
 */
private fun parseSp(text: String, data: GameData, note: (String) -> Unit): Stats {
    val values = text.split('/').mapNotNull { part ->
        val words = part.trim().split(Regex("\\s+")).takeIf { it.size == 2 } ?: return@mapNotNull null
        val stat = Stat.entries.firstOrNull { it.short.equals(words[1], ignoreCase = true) } ?: return@mapNotNull null
        words[0].toIntOrNull()?.let { stat to it.coerceAtLeast(0) }
    }
    val maxPer = data.rules.maxSpPerStat
    val evs = values.any { it.second > maxPer } // only EV spreads go over 32 in one stat; an SP spread over 66 total is clamped
    val sp = values.fold(Stats.ZERO) { sp, (stat, v) -> withSp(sp, stat, if (evs) (v + 4) / 8 else v, maxPer, data.rules.maxSpTotal) }
    if (evs) note("${values.sumOf { it.second.toLong() }} EVs changed to ${sp.total} SP")
    else if (sp.total < values.sumOf { it.second }) note("Stat Points over the ${data.rules.maxSpTotal} total were reduced to ${sp.total}.")
    return sp
}
