package app.pokihelp.feature.collection

import app.pokihelp.feature.teams.rankedThreats
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.isNeutral
import app.pokihelp.feature.teams.RankedThreat

/** The order of the My Pokémon list. */
enum class OwnedSort(val label: String) { NAME("Name"), ADDED("Date added") }

/** [shown] in [sort] order; it comes in oldest first ([sortedEntries]). */
fun sortOwned(shown: List<Pair<Species, OwnedEntry>>, sort: OwnedSort): List<Pair<Species, OwnedEntry>> =
    if (sort == OwnedSort.ADDED) shown else shown.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { displayName(it.first) })

/** The [n] most used Pokémon of [ranked] the user does not have; a Mega counts as had with its base form, and the two take one place. */
fun missingMostUsed(ranked: List<RankedThreat>, owned: Set<String>, n: Int = 3): List<RankedThreat> =
    ranked.filter { ownedKey(it.species) !in owned }.distinctBy { ownedKey(it.species) }.take(n)

/** "Missing picks": [missingMostUsed] of everything a player can bring ([calcRoster]: legal, Megas included) in the usage the app shows. */
fun missingPicks(data: GameData, usage: BestUsage?, owned: Set<String>): List<RankedThreat> = missingMostUsed(rankedThreats(usage, calcRoster(data)), owned)

/** "38%" of the collection, rounded down so 100% means all of it. */
fun ownedPercent(p: CollectionProgress): Int = if (p.total == 0) 0 else p.owned * 100 / p.total

/** Spec 6.1: oldest first, then id. */
fun sortedEntries(entries: List<OwnedEntry>): List<OwnedEntry> = entries.sortedWith(compareBy({ it.addedAt }, { it.speciesId }))

fun addOwned(entries: List<OwnedEntry>, key: String, now: Long): List<OwnedEntry> =
    if (entries.any { it.speciesId == key }) entries else entries + OwnedEntry(key, addedAt = now)

fun removeOwned(entries: List<OwnedEntry>, key: String): List<OwnedEntry> = entries.filterNot { it.speciesId == key }

/** The shiny mark of the owned Pokémon [key]; a key that is not owned changes nothing. */
fun setOwnedShiny(entries: List<OwnedEntry>, key: String, on: Boolean): List<OwnedEntry> =
    entries.map { if (it.speciesId == key) it.copy(shiny = on) else it }

/** Nothing set but the species and its ability: not worth keeping as a build. */
fun isBlankBuild(slot: TeamSlot): Boolean =
    slot.moves.all { it == null } && slot.item == null && slot.nature.isNeutral && slot.sp == Stats.ZERO

/** A build's set on one line: "Choice Scarf · Rough Skin · Jolly · 2 / 32 / 0 / 0 / 0 / 32". */
fun buildSetLine(data: GameData, slot: TeamSlot): String = listOfNotNull(
    slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item", slot.ability?.let { data.abilitiesById[it]?.name ?: it }, slot.nature.displayName,
    Stat.entries.joinToString(" / ") { "${slot.sp[it]}" },
).joinToString(" · ")

/** "Earthquake, Dragon Claw, Rock Slide, Protect"; "No moves". */
fun buildMovesLine(data: GameData, slot: TeamSlot): String = slot.moves.filterNotNull().joinToString(", ") { data.movesById[it]?.name ?: it }.ifEmpty { "No moves" }

/** "Scarf set"; an unnamed build at [index] goes by the item it holds now ("Choice Scarf"), else "Build 2". */
fun buildName(data: GameData, build: OwnedBuild, index: Int): String =
    build.label.ifBlank { build.slot.item?.let { data.itemsById[it]?.name } ?: "Build ${index + 1}" }

/**
 * Puts [build] under [key] (replacing a build with its id, else appended), marking [key] owned when it isn't. Locks belong to
 * a team, so the saved slot has none; a shiny build marks the Pokémon shiny (never clears it).
 */
fun upsertBuild(entries: List<OwnedEntry>, key: String, build: OwnedBuild, now: Long): List<OwnedEntry> {
    val b = build.copy(slot = build.slot.copy(speciesId = key, keep = emptySet(), locks = SlotLocks.NONE))
    return addOwned(entries, key, now).map { e ->
        val marked = if (b.slot.shiny) e.copy(shiny = true) else e
        if (e.speciesId != key) e
        else if (e.builds.any { it.id == b.id }) marked.copy(builds = e.builds.map { if (it.id == b.id) b else it })
        else marked.copy(builds = e.builds + b)
    }
}

/** True when [key] already has a build equal to [slot]. */
fun hasBuild(entries: List<OwnedEntry>, key: String, slot: TeamSlot): Boolean =
    entries.firstOrNull { it.speciesId == key }?.builds.orEmpty().any { it.slot == slot.copy(speciesId = key, keep = emptySet(), locks = SlotLocks.NONE) }

fun deleteBuild(entries: List<OwnedEntry>, key: String, buildId: String): List<OwnedEntry> =
    entries.map { e -> if (e.speciesId == key) e.copy(builds = e.builds.filterNot { it.id == buildId }) else e }

/** Undo of [deleteBuild]: back at [index] unless the Pokémon was removed meanwhile or the build is already there. */
fun restoreBuild(entries: List<OwnedEntry>, key: String, build: OwnedBuild, index: Int): List<OwnedEntry> =
    entries.map { e ->
        if (e.speciesId != key || e.builds.any { it.id == build.id }) e
        else e.copy(builds = e.builds.toMutableList().apply { add(index.coerceIn(0, size), build) })
    }

/** What a bulk change did: the new list and how many Pokémon and builds it added. */
data class OwnedAdded(val entries: List<OwnedEntry>, val pokemon: Int, val builds: Int)

/**
 * Spec 6.4 "Add from my teams": every filled slot's Pokémon is marked owned; its build is saved unless it is blank or an equal
 * build is already there. Species missing from [data] are skipped.
 */
fun addFromTeams(entries: List<OwnedEntry>, teams: List<Team>, data: GameData, now: Long, newId: () -> String): OwnedAdded {
    var out = entries
    var pokemon = 0
    var builds = 0
    for (slot in teams.flatMap { it.slots }) {
        val key = slot.speciesId?.let(data.speciesById::get)?.let(::ownedKey) ?: continue
        if (out.none { it.speciesId == key }) { out = addOwned(out, key, now); pokemon++ }
        if (!isBlankBuild(slot) && !hasBuild(out, key, slot)) { out = upsertBuild(out, key, OwnedBuild(newId(), slot = slot), now); builds++ }
    }
    return OwnedAdded(out, pokemon, builds)
}

private fun pokemon(n: Int) = "$n Pokémon"
private fun builds(n: Int) = if (n == 1) "1 build" else "$n builds"

/** "Added 9 Pokémon and 12 builds" (no full stop), or null when nothing was added. */
fun addedWords(pokemon: Int, builds: Int): String? = when {
    pokemon > 0 && builds > 0 -> "Added ${pokemon(pokemon)} and ${builds(builds)}"
    pokemon > 0 -> "Added ${pokemon(pokemon)}"
    builds > 0 -> "Added ${builds(builds)}"
    else -> null
}

fun addFromTeamsMessage(r: OwnedAdded): String =
    addedWords(r.pokemon, r.builds)?.let { "$it from your teams." } ?: "Everything in your teams is already here."

/**
 * Spec 6.1 restore: new species are added whole; for a species already owned, a build is added when no build there has the
 * same slot, with a new id when its id is taken. Nothing is removed or changed.
 */
fun mergeOwned(existing: List<OwnedEntry>, restored: List<OwnedEntry>, newId: () -> String): OwnedAdded {
    val out = existing.toMutableList()
    var pokemon = 0
    var builds = 0
    for (r in restored) {
        val i = out.indexOfFirst { it.speciesId == r.speciesId }
        if (i < 0) { out += r; pokemon++; builds += r.builds.size; continue }
        var e = out[i].let { if (r.shiny && !it.shiny) it.copy(shiny = true) else it } // a restore never drops a shiny flag
        for (b in r.builds) {
            if (e.builds.any { it.slot == b.slot }) continue
            e = e.copy(builds = e.builds + if (e.builds.any { it.id == b.id }) b.copy(id = newId()) else b)
            builds++
        }
        out[i] = e
    }
    return OwnedAdded(out, pokemon, builds)
}

/** "Garchomp: Mega Garchomp with Garchompite". */
data class MegaRow(val base: Species, val mega: Species, val itemName: String, val shiny: Boolean = false) {
    val text: String get() = "${displayName(base)}: ${displayName(mega)} with $itemName"
}

data class TypeCount(val type: String, val owned: Int, val total: Int)

data class CollectionProgress(
    val owned: Int, // owned team species in this data
    val total: Int, // team species in this data
    val builds: Int,
    val notInData: Int, // owned ids this data doesn't have (kept on disk)
    val megas: List<MegaRow>,
    val notMarked: List<Species>, // in a team, not owned, first seen first
    val byType: List<TypeCount>,
    val megaTotal: Int = megas.size, // Megas this data has
)

fun collectionProgress(data: GameData, entries: List<OwnedEntry>, teams: List<Team>, roster: List<Species>): CollectionProgress {
    val ids = entries.mapTo(HashSet()) { it.speciesId }
    val megasByBase = data.species.filter { it.isMega && !it.isUpcoming && it.megaItem != null }.groupBy { it.baseSpecies }
    val megas = sortedEntries(entries).mapNotNull { e -> data.speciesById[e.speciesId]?.let { it to e.shiny } }.flatMap { (base, shiny) ->
        megasByBase[base.id].orEmpty().map { m -> MegaRow(base, m, data.itemsById[m.megaItem]?.name ?: m.megaItem!!, shiny) }
    }
    val notMarked = teams.asSequence().flatMap { it.slots }.mapNotNull { it.speciesId?.let(data.speciesById::get) }
        .map(::ownedKey).distinct().filter { it !in ids }.mapNotNull(data.speciesById::get).toList()
    return CollectionProgress(
        owned = roster.count { it.id in ids },
        total = roster.size,
        builds = entries.sumOf { it.builds.size },
        notInData = ids.count { it !in data.speciesById },
        megas = megas,
        notMarked = notMarked,
        byType = ALL_TYPES.map { t -> roster.filter { t in it.types }.let { has -> TypeCount(t, has.count { it.id in ids }, has.size) } },
        megaTotal = megasByBase.values.sumOf { it.size },
    )
}
