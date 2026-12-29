package app.pokihelp.feature.teams.history

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ChangeKind(val word: String) { ADDED("Added"), REMOVED("Removed"), CHANGED("Changed") }

/** One change: [field] in summary case ("item", "Atk SP"), [text] the value or "Life Orb → Choice Scarf". */
data class Change(val kind: ChangeKind, val field: String, val text: String)

/** A changed slot; [speciesId] is the newer species (the removed one when the slot was emptied). */
data class SlotDiff(val index: Int, val speciesId: String, val name: String, val changes: List<Change>, val shiny: Boolean = false)

/** What changed from one version to another (spec 10.5). [unchanged]: slots with the same Pokémon and build. */
data class TeamDiff(val team: List<Change>, val slots: List<SlotDiff>, val unchanged: Int) {
    val isEmpty: Boolean get() = team.isEmpty() && slots.isEmpty()
}

/** Changes from [a] to [b], slot by slot. Ids missing from [data] show as the raw id. */
fun diffTeams(a: Team, b: Team, data: GameData): TeamDiff {
    val team = buildList {
        if (a.name != b.name) add(Change(ChangeKind.CHANGED, "name", "${a.name} → ${b.name}"))
        if (a.note != b.note) add(Change(ChangeKind.CHANGED, "note", if (b.note.isEmpty()) "removed" else "edited"))
        if (a.folder != b.folder) add(Change(ChangeKind.CHANGED, "folder", "${a.folder ?: "No folder"} → ${b.folder ?: "No folder"}"))
    }
    var unchanged = 0
    val slots = (0 until maxOf(a.slots.size, b.slots.size)).mapNotNull { i ->
        val x = a.slots.getOrNull(i) ?: TeamSlot()
        val y = b.slots.getOrNull(i) ?: TeamSlot()
        val changes = slotChanges(x, y, data)
        if (changes.isEmpty() && y.speciesId != null) unchanged++
        val id = y.speciesId ?: x.speciesId
        if (changes.isEmpty() || id == null) null else SlotDiff(i, id, speciesName(id, data), changes, shiny = y.shiny)
    }
    return TeamDiff(team, slots, unchanged)
}

private fun speciesName(id: String, data: GameData) = displayName(data, id)

private fun slotChanges(x: TeamSlot, y: TeamSlot, data: GameData): List<Change> {
    val (s, t) = x.speciesId to y.speciesId
    return when {
        s == t && s == null -> emptyList()
        s == null -> listOf(Change(ChangeKind.ADDED, "Pokémon", speciesName(t!!, data)))
        t == null -> listOf(Change(ChangeKind.REMOVED, "Pokémon", speciesName(s, data)))
        s != t -> listOf(Change(ChangeKind.CHANGED, "Pokémon", "${speciesName(s, data)} → ${speciesName(t, data)}"))
        else -> buildList {
            value("item", x.item, y.item) { data.itemsById[it]?.name ?: it }?.let(::add)
            value("ability", x.ability, y.ability) { data.abilitiesById[it]?.name ?: it }?.let(::add)
            if (x.nature != y.nature) add(Change(ChangeKind.CHANGED, "nature", "${x.nature.displayName} → ${y.nature.displayName}"))
            Stat.entries.filter { x.sp[it] != y.sp[it] }.forEach { add(Change(ChangeKind.CHANGED, "${it.short} SP", "${x.sp[it]} → ${y.sp[it]}")) }
            val before = x.moves.filterNotNull().toSet()
            val after = y.moves.filterNotNull().toSet()
            fun move(id: String) = data.movesById[id]?.name ?: id
            (after - before).forEach { add(Change(ChangeKind.ADDED, "move", move(it))) }
            (before - after).forEach { add(Change(ChangeKind.REMOVED, "move", move(it))) }
            fun onOff(on: Boolean) = if (on) "on" else "off"
            if (x.shiny != y.shiny) add(Change(ChangeKind.CHANGED, "shiny", "${onOff(x.shiny)} → ${onOff(y.shiny)}"))
            if (x.keep != y.keep) {
                fun kept(s: TeamSlot) = s.keep.sorted().mapNotNull { s.moves.getOrNull(it) }.joinToString(", ") { move(it) }.ifEmpty { "none" }
                add(Change(ChangeKind.CHANGED, "kept moves", "${kept(x)} → ${kept(y)}"))
            }
        }
    }
}

private fun value(field: String, from: String?, to: String?, name: (String) -> String): Change? = when {
    from == to -> null
    from == null -> Change(ChangeKind.ADDED, field, name(to!!))
    to == null -> Change(ChangeKind.REMOVED, field, name(from))
    else -> Change(ChangeKind.CHANGED, field, "${name(from)} → ${name(to)}")
}

/** One line per change, e.g. "Garchomp: item Life Orb → Choice Scarf", "Added Garchomp", "Name: A → B". */
fun summaryLines(diff: TeamDiff): List<String> =
    diff.team.map { "${it.field.replaceFirstChar(Char::uppercase)}: ${it.text}" } + diff.slots.flatMap { s ->
        s.changes.map { c ->
            when {
                c.field == "Pokémon" && c.kind == ChangeKind.CHANGED -> c.text
                c.field == "Pokémon" -> "${c.kind.word} ${c.text}"
                c.kind == ChangeKind.CHANGED -> "${s.name}: ${c.field} ${c.text}"
                else -> "${s.name}: ${c.kind.word.lowercase()} ${c.field} ${c.text}"
            }
        }
    }

/** TalkBack reads "→" as "to". */
fun spokenArrows(text: String) = text.replace(" → ", " to ")

/** "Today 14:32", "Yesterday 09:10", "12 Dec, 14:32" ("12 Dec 2025, …" in another year); 12 h as "2:32 PM". */
fun timeLabel(at: Long, now: Long, zone: ZoneId, is24h: Boolean): String {
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val clock = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", Locale.ENGLISH).format(t)
    return when (t.toLocalDate()) {
        today -> "Today $clock"
        today.minusDays(1) -> "Yesterday $clock"
        else -> DateTimeFormatter.ofPattern(if (t.year == today.year) "d MMM" else "d MMM yyyy", Locale.ENGLISH).format(t) + ", $clock"
    }
}

/** The day part of [timeLabel]: "Today", "Yesterday", "12 Dec", or "30 Dec 2025" in another year. */
fun dayLabel(at: Long, now: Long, zone: ZoneId): String {
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when (t.toLocalDate()) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> DateTimeFormatter.ofPattern(if (t.year == today.year) "d MMM" else "d MMM yyyy", Locale.ENGLISH).format(t)
    }
}

/** The clock part of [timeLabel]: "14:32", or "2:32 PM" in 12 h. */
fun clockLabel(at: Long, zone: ZoneId, is24h: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", Locale.ENGLISH).format(Instant.ofEpochMilli(at).atZone(zone))

/** One changed part as its old and new value ("Life Orb" to "Choice Scarf"); null stands for nothing there. [what]: the part, when the values alone don't say it. */
data class DiffLine(val from: String?, val to: String?, val what: String? = null)

/** A slot's changes as lines: a new move beside the one it took the place of, every other part with its old and new value. */
fun diffLines(changes: List<Change>): List<DiffLine> {
    val added = changes.filter { it.field == "move" && it.kind == ChangeKind.ADDED }.map { it.text }
    val removed = changes.filter { it.field == "move" && it.kind == ChangeKind.REMOVED }.map { it.text }
    val moves = (0 until maxOf(added.size, removed.size)).map { DiffLine(removed.getOrNull(it), added.getOrNull(it), "move") }
    return changes.filter { it.field != "move" }.map { c ->
        val stat = c.field.removeSuffix(" SP").takeIf { it != c.field }
        fun value(v: String) = when { stat != null -> "$v $stat"; c.field == "shiny" -> if (v == "on") "Shiny" else "Not shiny"; else -> v }
        when (c.kind) {
            ChangeKind.ADDED -> DiffLine(null, c.text, c.field)
            ChangeKind.REMOVED -> DiffLine(c.text, null, c.field)
            ChangeKind.CHANGED -> c.text.split(ARROW, limit = 2).let { if (it.size == 2) DiffLine(value(it[0]), value(it[1]), c.field) else DiffLine(null, c.text, c.field) }
        }
    } + moves
}

private const val ARROW = " → "

/**
 * What one history row says a version changed, on one line: "Rillaboom: U-turn over Protect", "Garchomp: Choice Scarf, Jolly", "Added
 * Pelipper, Archaludon"; more than that at once is "6 changes". Empty when nothing changed.
 */
fun changeLine(diff: TeamDiff): String {
    val slots = diff.slots.map { it to diffLines(it.changes).let { l -> l.filterNot(::isPoints) + l.filter(::isPoints).take(1) } } // a spread is one change
    val count = diff.team.size + slots.sumOf { it.second.size }
    fun only(kind: ChangeKind) = diff.team.isEmpty() && diff.slots.all { s -> s.changes.singleOrNull()?.let { it.field == "Pokémon" && it.kind == kind } == true }
    return when {
        count == 0 -> ""
        diff.slots.isNotEmpty() && only(ChangeKind.ADDED) -> "Added " + diff.slots.joinToString(", ") { it.name }
        diff.slots.isNotEmpty() && only(ChangeKind.REMOVED) -> "Removed " + diff.slots.joinToString(", ") { it.name }
        diff.slots.isEmpty() && diff.team.size == 1 -> diff.team.single().let { c ->
            if (c.field == "note") "Notes ${c.text}" else c.text.split(ARROW, limit = 2).let { "${c.field.replaceFirstChar(Char::uppercase)}: ${it.last()}" }
        }
        diff.team.isEmpty() && slots.size == 1 && count <= 2 -> {
            val (slot, lines) = slots.single()
            val one = lines.singleOrNull()
            if (one?.what == "Pokémon") "${one.to} over ${one.from}"
            else "${slot.name}: " + (one?.let(::lineWords) ?: lines.joinToString(", ") { if (isPoints(it)) "Stat Points" else it.to ?: "no ${it.what}" })
        }
        else -> "$count changes"
    }
}

private fun isPoints(l: DiffLine) = l.what?.endsWith(" SP") == true

private fun lineWords(l: DiffLine): String = when {
    isPoints(l) -> "Stat Points"
    l.what == "kept moves" -> "keeps ${l.to}"
    l.what == "shiny" -> l.to!!.lowercase()
    l.from == null -> "added ${l.to}"
    l.to == null -> "removed ${l.from}"
    else -> "${l.to} over ${l.from}"
}

/** The row's words for a version: what it changed; the first one of all is the team as it was made or, past the limit, the oldest one left. */
fun versionText(diff: TeamDiff?, kind: String): String = when {
    diff == null -> if (kind == "opened") "Team made" else "The oldest saved version"
    else -> changeLine(diff).ifEmpty { kindWord(kind) }
}

/** Consecutive groups of versions by their day label; the newest-first order is kept. */
fun versionDays(versions: List<TeamVersion>, now: Long, zone: ZoneId): List<Pair<String, List<TeamVersion>>> {
    val out = mutableListOf<Pair<String, MutableList<TeamVersion>>>()
    for (v in versions) {
        val day = dayLabel(v.at, now, zone)
        if (out.lastOrNull()?.first == day) out.last().second += v else out += day to mutableListOf(v)
    }
    return out
}

/** The word for a version without a name. */
fun kindWord(kind: String) = when (kind) {
    "opened" -> "Opened"
    "before-restore" -> "Before restore"
    "restore" -> "Restored"
    else -> "Edited"
}
