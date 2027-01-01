package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.brainui.gainText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Types shown before "Show all". */
private const val HELP_ROWS = 3

/** Under the Defense tiles: each shared weakness with who is weak, the best type against it and "Fix", which opens the type ([onOpen]). */
@Composable
internal fun HowToFix(part: DefensePart, host: WeaknessHost, onOpen: (String) -> Unit) {
    val open = part.open
    if (open.isEmpty()) return
    val t = MaterialTheme.pokiType
    SectionLabel("How to fix", Modifier.padding(top = Spacing.md))
    open.forEachIndexed { i, tile ->
        if (i > 0) PixelDivider()
        val best = typeHelp(tile.type, open.map { it.type }, host.data.typeChart).firstOrNull()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "Show how to fix it") { onOpen(tile.type) }.padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(tile.type, size = 24.dp)
            Column(Modifier.weight(1f)) {
                Text("Weak to ${tile.type}", style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(nameList(tile.hits.filter { it.multiplier > 1.0 }.map { displayName(it.form) }, TEAM_SIZE), style = t.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
                best?.let { Text(listOfNotNull("Best: ${it.type}", helpNote(it)?.replaceFirstChar(Char::lowercase)).joinToString(", "), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            FixAction("Fix the weakness to ${tile.type}") { onOpen(tile.type) }
        }
    }
}

/** The type that takes the most of [bare] with the fewest of them (and of [open]) against it, and which it takes. */
internal fun bestTaker(bare: List<String>, open: List<String>, chart: TypeChart): Pair<String, List<String>>? = ALL_TYPES.map { t ->
    Triple(t, bare.filter { multiplier(chart, it, listOf(t)) < 1.0 }, (bare + open).distinct().count { multiplier(chart, it, listOf(t)) > 1.0 })
}.filter { it.second.isNotEmpty() }.maxWithOrNull(compareBy({ it.second.size - it.third }, { it.second.size }))?.let { it.first to it.second }

/** The types somebody is weak to and nobody takes, in one row with Fix: a Pokémon for the free place ([onAdd]), else the worst type with its best swaps. */
@Composable
internal fun NobodyTakes(part: DefensePart, host: WeaknessHost, onAdd: (slot: Int) -> Unit, onOpen: (type: String) -> Unit) {
    val bare = part.bare.filter { !it.open }.map { it.type }
    if (bare.isEmpty()) return
    val t = MaterialTheme.pokiType
    val act = { host.free?.let(onAdd) ?: onOpen(bare.first()) }
    SectionLabel("Nobody can switch into", Modifier.padding(top = Spacing.md))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "Show how to fix it") { act() }.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(nameList(bare), style = t.cardTitle)
            bestTaker(bare, part.open.map { it.type }, host.data.typeChart)?.let { (type, takes) ->
                Text("${article(type)} $type type takes ${nameList(takes)}.", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FixAction("Fix the types nobody can switch into") { act() }
    }
}

/** In an opened type: the types that stop it, the best for this team first; a tap lists their Pokémon. The abilities that do close it. */
@Composable
internal fun WhatStopsIt(tile: DefenseTile, open: List<String>, host: WeaknessHost, out: Int?) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val help = remember(tile.type, open) { typeHelp(tile.type, open, host.data.typeChart) }
    val abilities = remember(tile.type, host.roster) { stoppingAbilities(host.data, host.roster, tile.type) }
    var all by rememberSaveable(tile.type) { mutableStateOf(false) }
    SectionLabel("What stops ${tile.type}", Modifier.padding(top = Spacing.md))
    (if (all || help.size <= HELP_ROWS + 1) help else help.take(HELP_ROWS)).forEachIndexed { i, h ->
        if (i > 0) PixelDivider()
        val word = if (h.times == 0.0) "Immune" else "Resists"
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "List ${h.type} Pokémon") { host.onPick(roomFor(tile, host, out), tile.type, h.type) },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(h.type, size = 24.dp)
            Column(Modifier.weight(1f)) {
                Text("${h.type} type", style = t.cardTitle)
                helpNote(h)?.let { Text(it, style = t.caption, color = soft) }
            }
            Text(word, style = t.label, color = statusInk(StatusTone.GOOD))
            PixelGlyph(Glyphs.chevronRight, tint = soft)
        }
    }
    if (!all && help.size > HELP_ROWS + 1) { PixelDivider(); FoldRow("Show all ${help.size} types", false, { all = true }, strong = false) }
    if (abilities.isNotEmpty()) {
        PixelDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "List every Pokémon that stops it") { host.onPick(roomFor(tile, host, out), tile.type, null) },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("By type or ability", style = t.cardTitle)
                Text(nameList(abilities, 4), style = t.caption, color = soft)
            }
            PixelGlyph(Glyphs.chevronRight, tint = soft)
        }
    }
}

/** What the search for fixes says: still looking, its answer, or that it failed. */
internal sealed interface Looking {
    data object Busy : Looking
    data object Failed : Looking
    data class Found(val mends: Mends) : Looking
}

/** What [find] says about [problem], worked out off the main thread while [on]; null while it is not. */
@Composable
internal fun rememberLooking(problem: Any, find: Any?, on: Boolean, work: (checkCancel: () -> Unit) -> Mends?): Looking? =
    produceState<Looking?>(if (on) Looking.Busy else null, problem, find, on) {
        value = if (on) Looking.Busy else null
        if (on) value = withContext(Dispatchers.Default) {
            try { work { ensureActive() }?.let { Looking.Found(it) } ?: Looking.Failed } catch (e: CancellationException) { throw e } catch (e: Exception) { Looking.Failed }
        }
    }.value

@Composable
internal fun rememberMends(type: String, host: WeaknessHost?, on: Boolean): Looking? {
    val find = host?.find
    return rememberLooking(type, find, on && find != null) { cancel -> find?.invoke(type, cancel) }
}

/** The best changes for a full team's weakness, or why none is worth it. */
@Composable
internal fun MendRows(tile: DefenseTile, looking: Looking, host: WeaknessHost) =
    MendList(looking, "Pick a type above instead.", true, { mendLines(tile.type, it) }, { noSwapWords(tile, it) }, host.data, { s -> tile.hits.firstOrNull { it.slot == s }?.form }, host.onApply)

/** A set change first, as it costs no Pokémon, then with [swaps] the best swaps; or why there is none ([none]). [failed]: what to do when the search fails. */
@Composable
internal fun MendList(
    looking: Looking, failed: String, swaps: Boolean, lines: (Mend) -> List<Pair<StatusTone, String>>, none: (Mends) -> String,
    data: GameData, formAt: (slot: Int) -> Species?, onApply: (Mend) -> Unit,
) {
    val t = MaterialTheme.pokiType
    when (looking) {
        Looking.Busy -> Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            LoadingDots()
            Text("Looking for the best changes", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Looking.Failed -> Text("The best changes can't be worked out right now. $failed", Modifier.padding(vertical = Spacing.md), style = t.body)
        is Looking.Found -> {
            val m = looking.mends
            if (m.sets.isNotEmpty()) {
                SectionLabel(if (swaps) "Without a swap" else "Best changes", Modifier.padding(top = Spacing.md))
                m.sets.forEachIndexed { i, s -> if (i > 0) PixelDivider(); MendRow(s, lines(s), data, formAt(s.fix.change.slot), onApply) }
            }
            if (swaps) {
                SectionLabel("Best swaps", Modifier.padding(top = Spacing.md))
                if (m.swaps.isEmpty()) Text(none(m), Modifier.padding(bottom = Spacing.sm), style = t.body)
                m.swaps.forEachIndexed { i, s -> if (i > 0) PixelDivider(); MendRow(s, lines(s), data, formAt(s.fix.change.slot), onApply) }
            } else if (m.sets.isEmpty()) Text("No change to your sets solves it.", Modifier.padding(vertical = Spacing.md), style = t.body)
        }
    }
}

/** The best changes for a problem of Threats, Offense or Speed, then the builder: for a free place, or for more ideas. */
@Composable
internal fun FixBody(looking: Looking, host: FixHost) {
    MendList(looking, "The builder below can still look.", host.full, ::fixLines, ::noSwapWhy, host.data, host.formAt, host.onApply)
    if (looking != Looking.Busy) host.onBuilder?.let {
        PixelButton(if (host.full) "More ideas in the builder" else "Add a Pokémon with the builder", it, Modifier.fillMaxWidth().padding(top = Spacing.md), if (host.full) PixelButtonStyle.Secondary else PixelButtonStyle.Primary)
    }
}

/** "No swap is worth it" and what is wrong with the best one. */
internal fun noSwapWhy(m: Mends): String {
    val r = m.rejected ?: return "No swap is worth it: none fits this team better than what you have."
    val why = when {
        r.fix.gain < 0 -> "makes the team worse (${gainText(r.fix.gain)} points)"
        r.opens.isNotEmpty() -> "brings a new shared weakness to ${nameList(r.opens)}"
        r.fix.gain >= MEND_WORTH -> "leaves nobody to take ${nameList(r.bares, 3)}"
        else -> "gains almost nothing (${gainText(r.fix.gain)} points)"
    }
    return "No swap is worth it: the best one, ${r.fix.change.to} for ${r.fix.change.from}, $why."
}

/** Why no swap is offered, and how to play around the weakness instead. */
internal fun noSwapWords(tile: DefenseTile, m: Mends): String {
    val takes = tile.hits.filter { it.multiplier < 1.0 }.sortedBy { it.multiplier }.map { displayName(it.form) }
    val weak = tile.hits.filter { it.multiplier > 1.0 }.map { displayName(it.form) }
    return noSwapWhy(m) + if (takes.isNotEmpty()) " Switch in ${nameList(takes, 2)} against ${tile.type} attacks." else if (weak.size > 1) " Don't bring ${nameList(weak, 3)} together against ${tile.type} attackers." else ""
}

/** What a change does for a problem of Threats, Offense or Speed, one line each: how it solves it, the weaknesses, then the grade's reasons. */
internal fun fixLines(m: Mend): List<Pair<StatusTone, String>> = buildList {
    m.solved?.let { add(StatusTone.GOOD to it) }
    if (m.also.isNotEmpty()) add(StatusTone.GOOD to "No longer weak to ${nameList(m.also)} as a team")
    if (m.takes.isNotEmpty()) add(StatusTone.GOOD to "Takes ${nameList(m.takes)}, which nobody did")
    m.gains.forEach { add(StatusTone.GOOD to it) }
    if (m.opens.isNotEmpty()) add(StatusTone.WARN to "New shared weakness: ${nameList(m.opens)}")
    if (m.bares.isNotEmpty()) add(StatusTone.WARN to "Nobody takes ${nameList(m.bares)} any more")
    m.costs.forEach { add(StatusTone.WARN to it) }
}

/** What a change does, one line each: the weaknesses first, then the grade's reasons. */
internal fun mendLines(type: String, m: Mend): List<Pair<StatusTone, String>> = buildList {
    val closed = listOfNotNull(type.takeIf { m.closes }) + m.also
    if (!m.closes) add(StatusTone.GOOD to if (m.weak < m.wasWeak) "${m.weak} weak to $type instead of ${m.wasWeak}" else "One more takes $type attacks well")
    if (closed.isNotEmpty()) add(StatusTone.GOOD to "No longer weak to ${nameList(closed)} as a team")
    if (m.takes.isNotEmpty()) add(StatusTone.GOOD to "Takes ${nameList(m.takes)}, which nobody did")
    m.gains.forEach { add(StatusTone.GOOD to it) }
    if (m.opens.isNotEmpty()) add(StatusTone.WARN to "New shared weakness: ${nameList(m.opens)}")
    if (m.bares.isNotEmpty()) add(StatusTone.WARN to "Nobody takes ${nameList(m.bares)} any more")
    m.costs.forEach { add(StatusTone.WARN to it) }
}

@Composable
private fun MendRow(m: Mend, lines: List<Pair<StatusTone, String>>, data: GameData, from: Species?, onApply: (Mend) -> Unit) {
    val t = MaterialTheme.pokiType
    val c = m.fix.change
    val into = m.fix.swapIn?.speciesId?.let(data.speciesById::get)
    val title = if (into != null) "${displayName(into)} for ${from?.let(::displayName) ?: c.from}" else if (m.fix.kind == FixKind.MOVE) "${c.who}: ${c.to} instead of ${c.from}" else "${c.who}: ${c.to}"
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            from?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, contentDescription = null, shiny = LocalSlotShiny.current(c.slot)) }
            if (into != null) {
                PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                SpriteSlot(into.spriteId, into.types.first(), Sprites.row, contentDescription = null)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = t.cardTitle)
                Text(listOfNotNull(m.fix.grade?.let { "Grade $it" }, "${gainText(m.fix.gain)} points").joinToString(", "), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SmallAction(if (into != null) "Swap" else "Change", title, { onApply(m) })
        }
        lines.forEach { (tone, words) ->
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                statusGlyph(tone)?.let { PixelGlyph(it, 10.dp, Modifier.padding(top = 3.dp), tint = statusInk(tone)) }
                Text(words, Modifier.weight(1f), style = t.caption)
            }
        }
    }
}

/** The one gold button while a place is free. */
@Composable
internal fun AddAgainst(tile: DefenseTile, host: WeaknessHost) = PixelButton(
    "Add a Pokémon that stops ${tile.type}", { host.onPick(roomFor(tile, host, null), tile.type, null) }, Modifier.fillMaxWidth().padding(top = Spacing.md).semantics { contentDescription = "Add a Pokémon that stops ${tile.type}" },
)
