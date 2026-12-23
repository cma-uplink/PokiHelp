package app.pokihelp.feature.teams.history

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.domain.Stat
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

/** What a history row leads with: the first change, else the oldest-version line, else the kind word. */
fun versionTitle(changes: List<String>, isOldest: Boolean, kind: String): String =
    changes.firstOrNull() ?: if (isOldest) "The oldest saved version" else kindWord(kind)

/** "6:51 PM · Edited · + 3 more changes": the clock, the tag, and how many more changes there are. */
fun versionLine(clock: String, tag: String, moreChanges: Int): String =
    "$clock · $tag" + if (moreChanges > 0) " · + $moreChanges more ${if (moreChanges == 1) "change" else "changes"}" else ""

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
