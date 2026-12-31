package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CHOSEN_EYEBROW
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.MoveTypeTile
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.page.ShareCaption
import app.pokihelp.feature.teams.page.usedSource
import java.util.Locale

/** A saved team member offered first in the picker: [key] says which one, [label] where it is ("Sand, slot 1"). With its set known, [team] and [summary] ([setSummary]) stand instead, and [item] on the sprite. */
data class TeamPick(val key: String, val species: Species, val label: String, val team: String? = null, val summary: String? = null, val item: String? = null)

/** A set in one line: "Choice Scarf · Jolly · 32 Atk 32 Spe": the item, the nature and the two highest Stat Points. */
internal fun setSummary(item: String?, nature: Nature, sp: Stats): String {
    val top = Stat.entries.filter { sp[it] > 0 }.sortedByDescending { sp[it] }.take(2).sortedBy { it.ordinal }
    return listOfNotNull(item, nature.displayName, top.joinToString(" ") { "${sp[it]} ${it.short}" }.ifEmpty { null }).joinToString(" · ")
}

/**
 * Item 30: the Calc picker's "From your teams": every saved team member the calc can put on that side ([roster] is the side's
 * list), each with the side it loads: the whole set (and shiny) as the attacker, as "Open in calc" does; the build as the defender.
 */
internal fun calcTeamPicks(data: GameData, teams: List<Team>, attacker: Boolean, roster: List<Species>): List<Pair<TeamPick, Side>> {
    val allowed = roster.mapTo(HashSet()) { it.id }
    return teams.flatMap { t ->
        t.slots.indices.mapNotNull { i ->
            val slot = t.slots[i]
            if (slot.speciesId == null) return@mapNotNull null
            val side = (if (attacker) calcAttackerFromSlot(data, slot) else calcSideFromSlot(data, slot))?.takeIf { it.speciesId in allowed }
                ?: return@mapNotNull null
            // Its own set decides: with no attack in it the calc asks for one, and never makes up a move.
            val own = withTeamHelpers(listOf(t), if (attacker && side.setMoves.none { m -> m == side.moveId }) side.copy(moveId = null) else side, data)
            val species = data.speciesById[side.speciesId] ?: return@mapNotNull null
            val team = t.name.ifBlank { "Untitled team" }
            TeamPick(
                "t:${t.id}:$i", species, "$team, slot ${i + 1}", team, setSummary(own.item?.let { data.itemsById[it]?.name }, own.nature, own.sp), own.item,
            ) to own
        }
    }
}

/** One row of the Pokémon picker's list: its place in the usage list, and its share of teams where the source has one (Smogon; the live ladder has places only). */
internal data class RankedPick(val species: Species, val rank: Int?, val share: Double?)

/** [roster] in [usage]'s order, the Pokémon it does not rank after them as they were. */
internal fun byUsage(roster: List<Species>, usage: UsageFormat?): List<RankedPick> {
    val used = usage?.pokemon.orEmpty().associateBy { it.id }
    return roster.map { s -> used[s.id].let { u -> RankedPick(s, u?.rank, u?.usage?.takeIf { usage?.rankOnly == false }) } }.sortedBy { it.rank ?: Int.MAX_VALUE }
}

/**
 * Choose Pokémon (C4): the search, "From your teams" with each set in one line, then every Pokémon of [roster], in the order of
 * [usage] with its place where the caller has one. Shares are only in Smogon's files, so a line over them says so ([source]: the file's label).
 */
@Composable
internal fun SpeciesPickerSheet(
    roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit,
    fromTeams: List<TeamPick> = emptyList(), onPickTeam: (TeamPick) -> Unit = {}, // "From your teams" lists first, until a search starts
    title: String = "Choose Pokémon", usage: UsageFormat? = null, source: String? = null,
    noteOf: (Species) -> (@Composable () -> Unit)? = { null }, // a line under a name
) {
    var query by rememberSaveable { mutableStateOf("") }
    val ranked = remember(roster, usage) { byUsage(roster, usage) }
    val shown = remember(ranked, query) {
        if (query.isBlank()) ranked else ranked.associateBy { it.species.id }.let { byId -> filterRoster(roster, query).mapNotNull { byId[it.id] } }
    }
    val teams = if (query.isBlank()) fromTeams else emptyList()
    val shares = remember(shown) { shown.any { it.share != null } }
    // A centred card (owner 2026-12-26). It opens on the list with no keyboard over it, as every picker does since 0.35.0
    // (item 29's open-ready-to-type gave way to that rule): tap the search to type, and the card moves up above the keyboard.
    PickerDialog(title, onDismiss) {
        PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", Modifier.padding(horizontal = 16.dp), onClear = { query = "" })
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            if (teams.isNotEmpty()) {
                item(key = "from-teams") { SectionLabel("From your teams", Modifier.padding(top = 12.dp)) }
                itemsIndexed(teams, key = { _, t -> "team:" + t.key }) { i, t ->
                    TeamPickRow(t) { onPickTeam(t) }
                    if (i < teams.lastIndex) PixelDivider()
                }
            }
            if (teams.isNotEmpty() || shares) item(key = "all-heading") {
                SectionLabel(if (query.isBlank()) "All Pokémon" else "Found", Modifier.padding(top = 12.dp), trailing = if (shares) ({ ShareCaption(teamShareLabel(source)) }) else null)
            }
            itemsIndexed(shown, key = { _, r -> r.species.id }) { i, r ->
                SpeciesPickRow(r, numbered = usage != null, note = noteOf(r.species)) { onPick(r.species.id) }
                if (i < shown.lastIndex) PixelDivider()
            }
            // Said, not blank: a search can match nothing, or Species Clause can hide every form (Rotom-Wash picked hides all Rotom).
            if (shown.isEmpty()) item {
                Text("No Pokémon to choose here.", Modifier.padding(vertical = 16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A saved set: its sprite with the item, the name with its team at the end, and the set in one line. */
@Composable
private fun TeamPickRow(t: TeamPick, onPick: () -> Unit) {
    val type = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(role = Role.Button, onClick = onPick).peekOnRow(t.species.spriteId)
            .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(t.species.spriteId, t.species.types.first(), Dense.listSprite, contentDescription = null, itemId = t.item)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(displayName(t.species), Modifier.weight(1f), style = type.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                t.team?.let { Text(it, Modifier.widthIn(max = 140.dp), style = type.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Text(t.summary ?: t.label, style = type.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One Pokémon: its place ([numbered]: the list is in usage order), sprite, name with its types, and its share of teams. */
@Composable
private fun SpeciesPickRow(r: RankedPick, numbered: Boolean, note: (@Composable () -> Unit)?, onPick: () -> Unit) {
    val type = MaterialTheme.pokiType
    val name = displayName(r.species)
    Row(
        Modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(role = Role.Button, onClick = onPick).peekOnRow(r.species.spriteId)
            .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (numbered) Text(
            r.rank?.toString().orEmpty(), Modifier.widthIn(min = 20.dp).semantics { r.rank?.let { contentDescription = "Number $it in usage" } }, style = type.label,
            textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        )
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f, fill = false), style = type.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                r.species.types.forEach { TypeIcon(it) }
            }
            if (r.species.isUpcoming) NotInChampionsNote() else note?.invoke() // Compare lists upcoming forms
        }
        r.share?.let { Text(formatShare(it), style = type.numberDense, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false) }
    }
}

/** What the shares are and where they are from: "Share of teams · Smogon". */
internal fun teamShareLabel(source: String?): String = "Share of teams · " + usedSource(false, source ?: "Smogon").label

/** "41.4%". */
private fun formatShare(share: Double): String = String.format(Locale.US, "%.1f%%", share * 100)

/**
 * The move picker's groups under their headers, without empty ones: the set's moves (the [current] one first, then its own order), then
 * the others, the hardest hit first once [damage] is known. A [current] move that is not in the set stands alone at the top; without a
 * set there is one group. Set moves the species can't list are skipped.
 */
internal fun moveGroups(moves: List<MoveOption>, setMoves: List<String>, current: String?, damage: Map<String, Pair<Double, Double>>): List<Pair<String, List<MoveOption>>> {
    val byId = moves.associateBy { it.move.id }
    val set = setMoves.distinct().mapNotNull(byId::get).sortedBy { it.move.id != current }
    val alone = current?.let(byId::get)?.takeIf { c -> set.none { it.move.id == c.move.id } }
    val listed = (set + listOfNotNull(alone)).mapTo(HashSet()) { it.move.id }
    val rest = moves.filter { it.move.id !in listed }.sortedByDescending { damage[it.move.id]?.second ?: 0.0 }
    return listOf(CHOSEN_EYEBROW to listOfNotNull(alone), "This set" to set, (if (listed.isEmpty()) "Moves" else "Other moves") to rest).filter { it.second.isNotEmpty() }
}

/** "100 BP · spread", "25 BP · 2–5 hits", or why the calc can't work it out. */
internal fun moveCaption(o: MoveOption, doubles: Boolean): String = moveLine(o.move, o.usable, doubles) + (MULTI_HIT[o.move.id]?.takeIf { o.supported && it.max > 1 }?.let {
    " · " + if (it.min == it.max) "${it.max} hits" else "${it.min}–${it.max} hits"
} ?: "")

/**
 * Choose move (C5): the search, then the set and the other moves, each with its power and, with [damages], its damage into the
 * defender that is chosen now. Status moves are never in [moves]: they do no damage.
 */
@Composable
internal fun MovePickerSheet(
    moves: List<MoveOption>, onPick: (String) -> Unit, onDismiss: () -> Unit, doubles: Boolean = true, setMoves: List<String> = emptyList(),
    current: String? = null, damages: (suspend () -> Map<String, Pair<Double, Double>>)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val damage by produceState(emptyMap<String, Pair<Double, Double>>(), moves) { damages?.let { value = it() } }
    val groups = remember(moves, setMoves, current, damage, query) {
        if (normalizeForSearch(query).isEmpty()) moveGroups(moves, setMoves, current, damage).map { (h, l) -> (h as String?) to l }
        else listOf<Pair<String?, List<MoveOption>>>(null to rankByName(moves, query, moves.size) { it.move.name })
    }
    PickerDialog("Choose move", onDismiss) {
        PixelSearchBar(query, { query = it }, "Search moves", Modifier.padding(horizontal = 16.dp), onClear = { query = "" })
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            groups.forEachIndexed { at, (header, rows) ->
                if (header != null) item(key = "header:$header") {
                    SectionLabel(header, Modifier.padding(top = 12.dp), trailing = if (at > 0 || damages == null) null else ({
                        Text("Damage", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }))
                }
                itemsIndexed(rows, key = { _, o -> o.move.id }) { i, o ->
                    PickMoveRow(o, o.move.id == current, damage[o.move.id], doubles) { onPick(o.move.id) }
                    if (i < rows.lastIndex && o.move.id != current) PixelDivider()
                }
            }
            if (groups.all { it.second.isEmpty() }) item {
                Text("No move matches.", Modifier.padding(vertical = 16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One move: its type, name with the category's mark over its power, and the damage range at the end. The [chosen] one is the selected row. */
@Composable
private fun PickMoveRow(o: MoveOption, chosen: Boolean, damage: Pair<Double, Double>?, doubles: Boolean, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val m = o.move
    val range = damage?.let { formatRange(it.first, it.second) }
    val spoken = listOfNotNull(m.name, m.type, m.category, moveCaption(o, doubles), range).joinToString(", ")
    val leading = @Composable { MoveTypeTile(m.type, size = 32.dp, nameOnLongPress = false, inBox = true) }
    val words: @Composable (Color) -> Unit = { muted ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(m.name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            MoveCategorySymbol(m.category, nameOnLongPress = false)
        }
        Text(moveCaption(o, doubles), style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val number = @Composable { range?.let { Text(it, style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) } ?: Unit }
    if (chosen) SelectedRow(
        spoken, onClick = onPick, padding = PaddingValues(start = 8.dp, top = 6.dp, end = 12.dp, bottom = 6.dp), minHeight = 52.dp, leading = leading, trailing = number,
    ) { words(it) }
    else Row(
        Modifier.fillMaxWidth().heightIn(min = 51.dp).alpha(if (o.usable) 1f else 0.38f).pixelClickable(enabled = o.usable, role = Role.Button, onClick = onPick)
            .semantics(mergeDescendants = true) { contentDescription = spoken }.padding(top = 6.dp, end = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(1.dp)) { words(MaterialTheme.colorScheme.onSurfaceVariant) }
        Box(Modifier.clearAndSetSemantics {}) { number() }
    }
}
