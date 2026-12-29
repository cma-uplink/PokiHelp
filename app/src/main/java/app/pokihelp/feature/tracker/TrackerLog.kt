package app.pokihelp.feature.tracker

import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.feature.teams.abilityIds
import androidx.compose.runtime.saveable.Saver
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ChoiceTile
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.SpriteTile
import app.pokihelp.core.designsystem.components.StepButton
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.live.moveNumbers
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.battle.opponentChoices
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.teamRoster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// What a tap on the log bar opens: the sheets that log a move, switch, item, ability or faint, the field, and the log itself.

/** What the tracker's screens do. Every one does nothing by default, so a preview or a test gives only what it needs. */
interface TrackerCalls {
    fun log(e: LoggedEvent) {}
    fun nextTurn() {}
    fun undo() {}
    fun change(turn: Int, index: Int, e: LoggedEvent?) {}
    fun setHp(r: Ref, hp: Int) {}
    fun typeHp(r: Ref, hp: Int?) {}
    fun commitTyped() {}
    fun stepStage(r: Ref, stat: String, delta: Int) {}
    fun addFoe(speciesId: String): Int? = null
    fun paste(r: PasteResult) {}
    fun ideas(open: Boolean) {}
    /** The battle goes without being saved. */
    fun discard() {}
    fun openCalc(inputs: CalcInputs) {}
}

/** Which sheet of the battle is open. */
enum class BattleSheet { MOVE, SWITCH, ITEM, ABILITY, FAINTED, MORE, FIELD, STAGES, STATUS, MEGA, LOG, PASTE }

/** Keeps a chosen Pokémon across rotation and a theme change. */
internal val RefSaver: Saver<Ref?, Any> = Saver(save = { r -> r?.let { listOf(it.mine, it.index) } ?: emptyList<Any>() }, restore = { l -> (l as List<*>).takeIf { it.size == 2 }?.let { Ref(it[0] as Boolean, it[1] as Int) } })

@Composable
internal fun LogSheetFrame(title: String, onDismiss: () -> Unit, onBack: (() -> Unit)? = null, onDelete: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss, title = title, onTitleBack = onBack, titleAction = onDelete?.let { delete -> { DeleteEntry(delete) } }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), content = content)
    }

@Composable
private fun DeleteEntry(onDelete: () -> Unit) = CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.error) {
    PixelIconButton(Glyphs.trash.icon, "Delete this entry", onDelete, boxed = false)
}

/** Two equal columns, 8dp apart, each line as high as its taller cell. */
@Composable
internal fun <T> TileGrid(items: List<T>, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.chunked(2).forEach { line ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
            if (line.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Foes above, mine below, as on the field. */
@Composable
internal fun WhoGrid(data: GameData, st: TrackerState, refs: List<Ref>, hp: Boolean = false, chosen: Ref? = null, choosing: Boolean = false, onPick: (Ref) -> Unit) {
    if (refs.isEmpty()) { HonestyNote("No Pokémon to choose. Log a Switch first."); return }
    val sides = listOf(false to "Foes", true to "Yours").map { (mine, label) -> label to refs.filter { it.mine == mine } }.filter { it.second.isNotEmpty() }
    sides.forEachIndexed { i, (label, group) ->
        SectionLabel(label, Modifier.padding(top = if (i == 0) 0.dp else 8.dp))
        TileGrid(group) { r, m -> WhoTile(data, st, r, m, hp, if (choosing) r == chosen else null) { onPick(r) } }
    }
}

@Composable
private fun WhoTile(data: GameData, st: TrackerState, r: Ref, modifier: Modifier, hp: Boolean, chosen: Boolean? = null, onPick: () -> Unit) =
    ChoiceTile(shownSpecies(data, st, r)?.let(::displayName) ?: "?", onPick, modifier, caption = if (hp) "${hpPercent(monNow(st, r))}%" else null, chosen = chosen) { RefSprite(data, st, r, 40.dp) }

/** The Pokémon a step is about, and what it used. */
@Composable
private fun StepHead(data: GameData, st: TrackerState, r: Ref, note: String? = null, moveId: String? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    RefSprite(data, st, r, 32.dp)
    Text(shownSpecies(data, st, r)?.let(::displayName) ?: "?", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    note?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    moveId?.let { id ->
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            data.movesById[id]?.let { TypeIcon(it.type) }
            Text(moveName(data, id), style = MaterialTheme.pokiType.body)
        }
    }
}

/**
 * Item 36: what a tracker search lists for [query]: the shared ranking the Dex and pickers use (exact, prefix, part of the
 * name, then small typos, accents ignored), at most [limit]; nothing until something is typed.
 */
internal fun trackerMatches(names: List<Pair<String, String>>, query: String, limit: Int = 30): List<Pair<String, String>> =
    if (normalizeForSearch(query).isEmpty()) emptyList() else rankByName(names, query, limit) { it.second }

/** A search over [names] (id to name); shows matches only once something is typed. */
@Composable
private fun SearchList(placeholder: String, names: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    PixelSearchBar(query, { query = it }, placeholder, onClear = { query = "" })
    val shown = remember(names, query) { trackerMatches(names, query) }
    shown.forEach { (id, n) -> PickRow(n) { onPick(id) } }
}

/** One thing to log: 48dp, its picture, name and how likely it is. */
@Composable
private fun PickRow(label: String, note: String? = null, picture: (@Composable () -> Unit)? = null, onClick: () -> Unit) = Column {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 47.dp).pixelClickable(role = Role.Button, onClick = onClick), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        picture?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        note?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    PixelDivider()
}

private fun maybe(p: Double) = "${pct(p)} maybe"

/** The HP each target keeps after [h] by the live numbers; a target they can't tell (an ally, a move without a number) is left out. */
internal fun calculatedHp(data: GameData, st: TrackerState, h: HitEntry): Map<Ref, Int> {
    val live = liveView(st.session, st.read, st.opp ?: return emptyMap())
    return h.targets.filter { it.mine != h.user.mine }.mapNotNull { t ->
        val (me, foe) = if (h.user.mine) h.user to t else t to h.user
        val i = live.mineAt.indexOf(me.index)
        val j = live.theirsAt.indexOf(foe.index)
        if (i < 0 || j < 0) return@mapNotNull null
        val hit = moveNumbers(data, live.view, h.user.mine, if (h.user.mine) i else j, h.moveId, if (h.user.mine) j else i, h.crit) ?: return@mapNotNull null
        val m = monNow(st, t)
        t to hpAfter(m.hp, m.maxHp, hit.likelyMin, hit.likelyMax)
    }.toMap()
}

/**
 * "Move": who, which move, on whom, then the HP after it. A step that has one answer is left out, and a move that deals no damage is
 * logged as soon as it is aimed. One sheet whose content changes, so it never slides in again between steps. [start]: the logged move
 * being changed, which opens at its last step.
 */
@Composable
internal fun MoveSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit, start: LoggedEvent.Move? = null, onDelete: (() -> Unit)? = null) {
    val s = st.session
    val actives = activeRefs(st.read)
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf(start?.user) }
    var move by rememberSaveable { mutableStateOf(start?.moveId) }
    var other by rememberSaveable { mutableStateOf(false) }
    var hit by remember {
        mutableStateOf(start?.takeIf { data.movesById[it.moveId]?.category != "Status" && it.targets.isNotEmpty() }?.let { e ->
            HitEntry(e.user, e.moveId, e.targets, e.targets.zip(e.hp).mapNotNull { (t, hp) -> hp?.let { t to it } }.toMap(), e.crit, e.missed, touched = e.targets.toSet() - e.calculatedFor.toSet())
        })
    }
    fun aimed(user: Ref, id: String, targets: List<Ref>) {
        val e = HitEntry(user, id, targets)
        if (targets.isEmpty() || data.movesById[id]?.category == "Status") { log(e.event()); onDismiss() } else hit = e
    }
    fun pickMove(user: Ref, id: String) {
        when (val aim = aimOf(data, id, user, actives)) {
            is Aim.Pick -> move = id
            is Aim.All -> { move = id; aimed(user, id, aim.targets) }
            Aim.None -> aimed(user, id, emptyList())
        }
    }
    val w = who
    val h = hit
    // After a rotation the HP step is gone: a move with no target to pick then goes back to the move list, not an empty step.
    val m = w?.let { shownMove(move, h != null, move?.let { aimOf(data, it, w, actives) }) }
    val title = when { w == null -> "Who used a move?"; m == null -> if (other) "Other move" else "Which move?"; h == null -> "On whom?"; else -> "HP after" }
    val back: (() -> Unit)? = when {
        w == null -> null
        m == null -> ({ if (other) other = false else who = null })
        h == null -> ({ move = null })
        else -> ({ hit = null; if (aimOf(data, m, w, actives) !is Aim.Pick) move = null })
    }
    LogSheetFrame(title, onDismiss, back, onDelete) {
        when {
            w == null -> WhoGrid(data, st, actives) { who = it }
            m == null -> {
                StepHead(data, st, w)
                @Composable fun Moves(ids: List<Pair<String, String?>>) = TileGrid(ids) { (id, note), mod ->
                    ChoiceTile(moveName(data, id), { pickMove(w, id) }, mod, caption = note, height = 56.dp) { data.movesById[id]?.let { TypeIcon(it.type) } }
                }
                if (w.mine) Moves(s.slots[w.index].moves.filterNotNull().map { it to null })
                else if (other) {
                    val sp = data.speciesById[s.oppPreview[w.index]]
                    val all = remember(sp) { sp?.learnset.orEmpty().mapNotNull(data.movesById::get).sortedBy { it.name }.map { it.id to it.name } }
                    SearchList("Search all its moves", all) { pickMove(w, it) }
                } else {
                    val seen = st.read.facts[w.index].moves
                    val likely = if (seen.size >= 4) emptyList() else st.opp?.get(w.index)?.belief?.moves.orEmpty().filter { !it.revealed && it.moveId !in seen && it.p >= 0.05 }.sortedByDescending { it.p }.take(LIKELY_MOVES)
                    if (seen.isNotEmpty()) { SectionLabel("Seen"); Moves(seen.map { it to null }) }
                    if (likely.isNotEmpty()) { SectionLabel("Likely", Modifier.padding(top = if (seen.isEmpty()) 0.dp else 8.dp)); Moves(likely.map { it.moveId to maybe(it.p) }) }
                    PixelButton("Other move", { other = true }, Modifier.padding(top = 8.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary)
                }
            }
            h == null -> {
                StepHead(data, st, w, moveId = m)
                val options = (aimOf(data, m, w, actives) as? Aim.Pick)?.options.orEmpty()
                val (across, own) = options.partition { it.mine != w.mine }
                TileGrid(across) { r, mod -> WhoTile(data, st, r, mod, hp = true) { aimed(w, m, listOf(r)) } }
                if (own.isNotEmpty()) {
                    SectionLabel(if (own.any { it == w }) "Its own side" else "Ally", Modifier.padding(top = if (across.isEmpty()) 0.dp else 8.dp))
                    TileGrid(own) { r, mod -> WhoTile(data, st, r, mod, hp = true) { aimed(w, m, listOf(r)) } }
                }
            }
            else -> HitStep(data, st, h, { hit = it }) { log(h.event()); onDismiss() }
        }
    }
}

private const val LIKELY_MOVES = 4

/** One slider per target, starting at the calculated HP, then Crit and Missed. A number the user has not touched follows Crit. */
@Composable
private fun HitStep(data: GameData, st: TrackerState, h: HitEntry, onHit: (HitEntry) -> Unit, onSave: () -> Unit) {
    val latest by rememberUpdatedState(h)
    LaunchedEffect(h.user, h.moveId, h.targets, h.crit) {
        if (h.touched.containsAll(h.targets)) return@LaunchedEffect
        val from = withContext(Dispatchers.Default) { try { calculatedHp(data, st, h) } catch (e: Exception) { emptyMap() } } // no number: it stays at the HP before
        onHit(latest.calculated(from))
    }
    h.targets.forEachIndexed { i, t ->
        val m = monNow(st, t)
        Column(Modifier.padding(top = if (i == 0) 0.dp else 8.dp)) {
            StepHead(data, st, t, "before ${hpPercent(m)}%")
            HpSliderRow(if (h.missed) m.hp else h.hp[t] ?: m.hp, m.maxHp, !t.mine, refName(data, st.session, t), { onHit(h.set(t, it, m.maxHp)) })
        }
    }
    Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelFilterChip("Crit", h.crit, { onHit(h.copy(crit = !h.crit)) }, Modifier.weight(1f), tile = 48.dp)
        PixelFilterChip("Missed", h.missed, { onHit(h.copy(missed = !h.missed)) }, Modifier.weight(1f), tile = 48.dp)
    }
    PixelButton("Save", onSave, Modifier.padding(top = 12.dp).fillMaxWidth(), spokenText = "Save the move")
}

/** Who a sheet is about: a sprite for each Pokémon out, then the chosen one's name. */
@Composable
private fun WhoStrip(data: GameData, st: TrackerState, refs: List<Ref>, chosen: Ref, onPick: (Ref) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        refs.forEach { r ->
            val sp = shownSpecies(data, st, r)
            SpriteTile(sp?.let(::displayName) ?: "?", sp?.types?.first() ?: "normal", sp?.spriteId, r == chosen, { onPick(r) }, Modifier.weight(1f), shiny = r.mine && st.session.slots[r.index].shiny)
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(shownSpecies(data, st, chosen)?.let(::displayName) ?: "?", style = MaterialTheme.pokiType.cardTitle)
    }
}

/** "Item": what one of them holds (Item Clause tells the others), or that it is gone. Mine is known, so it can only be used up. */
@Composable
internal fun ItemSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit, start: LoggedEvent.Item? = null, onDelete: (() -> Unit)? = null) {
    val refs = start?.let { listOf(it.ref) } ?: activeRefs(st.read)
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf(refs.firstOrNull { !it.mine && !st.read.facts[it.index].itemKnown && !monNow(st, it).itemGone } ?: refs.firstOrNull()) }
    var other by rememberSaveable { mutableStateOf(false) }
    LogSheetFrame("Which item?", onDismiss, if (other) ({ other = false }) else null, onDelete) {
        val w = who ?: return@LogSheetFrame HonestyNote("No Pokémon to choose. Log a Switch first.")
        val stones = remember(data) { megaTypesByItem(data.species) }
        val facts = if (w.mine) null else st.read.facts[w.index]
        fun pick(id: String?) { log(LoggedEvent.Item(w, id)); onDismiss() }
        WhoStrip(data, st, refs, w) { who = it; other = false }
        if (other) {
            PickRow("No item") { pick(null) }
            val all = remember(data) { data.items.sortedBy { it.name }.map { it.id to it.name } }
            Box(Modifier.padding(top = 8.dp)) { Column { SearchList("Search all items", all) { pick(it) } } }
            return@LogSheetFrame
        }
        val gone = monNow(st, w).itemGone
        when {
            w.mine -> st.session.slots[w.index].item.let { id -> Text((if (id == null) "No item" else guessItemName(data, id)) + if (gone) ", used" else "", style = MaterialTheme.pokiType.body) }
            facts!!.itemKnown -> Text((if (facts.item == null) "No item" else guessItemName(data, facts.item)) + if (gone) ", used" else ", seen", style = MaterialTheme.pokiType.body)
            st.opp == null -> SkeletonRows(count = 4)
            else -> st.opp[w.index]?.itemShares.orEmpty().filter { it.value != null && it.p >= 0.01 }.take(4).forEach { g ->
                PickRow(guessItemName(data, g.value), maybe(g.p), { ItemTile(g.value!!, stones[g.value], size = 32.dp) }) { pick(g.value) }
            }
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!w.mine) PixelButton("Other item", { other = true }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton("Used up", { log(LoggedEvent.Item(w, seen = false, gone = true)); onDismiss() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = !gone, spokenText = "Item used up or lost")
        }
    }
}

/** "Ability": one of theirs showed its ability (its own, or its Mega's). Mine are known, so only theirs are offered. */
@Composable
internal fun AbilitySheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit, start: LoggedEvent.Ability? = null, onDelete: (() -> Unit)? = null) {
    val refs = start?.let { listOf(it.ref) } ?: activeRefs(st.read).filter { !it.mine }
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf(refs.firstOrNull { st.read.facts[it.index].ability == null } ?: refs.firstOrNull()) }
    LogSheetFrame("Which ability?", onDismiss, onDelete = onDelete) {
        val w = who ?: return@LogSheetFrame HonestyNote("No Pokémon to choose. Log a Switch first.")
        val id = st.session.oppPreview[w.index] ?: return@LogSheetFrame
        WhoStrip(data, st, refs, w) { who = it }
        val shares = st.opp?.get(w.index)?.abilityShares.orEmpty().associate { it.value to it.p }
        val ids = (listOfNotNull(data.speciesById[id]).flatMap(::abilityIds) + megaForms(data, id).flatMap(::abilityIds)).distinct()
        ids.sortedByDescending { shares[it] ?: 0.0 }.forEach { a ->
            PickRow(abilityName(data, a), if (st.read.facts[w.index].ability == a) "seen" else shares[a]?.let(::maybe)) { log(LoggedEvent.Ability(w, a)); onDismiss() }
        }
    }
}

/** A place on the field: a side and its position. */
internal data class FieldPlace(val mine: Boolean, val position: Int)

/** Who stands on [p]; null when it is empty or its Pokémon fainted. */
internal fun occupant(read: TrackerRead, p: FieldPlace): Ref? = (if (p.mine) read.mine else read.theirs).indexOfFirst { it.position == p.position && !it.fainted }.takeIf { it >= 0 }?.let { Ref(p.mine, it) }

/** The places a switch can fill: both sides' own, as long as somebody can still come in there. */
internal fun fieldPlaces(st: TrackerState): List<FieldPlace> = listOf(false, true).flatMap { mine -> (0 until positions(st.session.doubles)).map { FieldPlace(mine, it) } }

private val PlaceSaver: Saver<FieldPlace?, Any> = Saver(save = { p -> p?.let { listOf(it.mine, it.position) } ?: emptyList<Any>() }, restore = { l -> (l as List<*>).takeIf { it.size == 2 }?.let { FieldPlace(it[0] as Boolean, it[1] as Int) } })

/** "Switch": who goes out (or an empty place), then who comes in, in one sheet. [out]: the place chosen already. */
@Composable
internal fun SwitchSheet(
    data: GameData, st: TrackerState, out: FieldPlace?, log: (LoggedEvent) -> Unit, addFoe: (String) -> Int?, onDismiss: () -> Unit, start: LoggedEvent.SwitchIn? = null, onDelete: (() -> Unit)? = null,
) {
    val places = fieldPlaces(st)
    var from by rememberSaveable(stateSaver = PlaceSaver) { mutableStateOf(out ?: start?.let { FieldPlace(it.ref.mine, it.position) } ?: places.firstOrNull { occupant(st.read, it) == null && benchRefs(st, it.mine).isNotEmpty() }) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val p = from
    LogSheetFrame("Switch", onDismiss, onDelete = onDelete) {
        listOf(false to "Foes", true to "Yours").forEachIndexed { i, (mine, label) ->
            SectionLabel(label, Modifier.padding(top = if (i == 0) 0.dp else 8.dp))
            TileGrid(places.filter { it.mine == mine }) { place, mod ->
                val r = occupant(st.read, place)
                if (r != null) WhoTile(data, st, r, mod, hp = false, chosen = place == p) { from = place }
                else ChoiceTile("Empty place", { from = place }, mod, chosen = place == p) { EmptySlot(40.dp) }
            }
        }
        if (p == null) return@LogSheetFrame
        SectionLabel("Comes in", Modifier.padding(top = 12.dp))
        val bench = benchRefs(st, p.mine)
        TileGrid(bench) { r, mod -> WhoTile(data, st, r, mod, hp = true) { log(LoggedEvent.SwitchIn(r, p.position)); onDismiss() } }
        if (p.mine) { if (bench.isEmpty()) HonestyNote("Nobody is left to come in.") }
        else if (st.session.oppPreview.any { it == null }) PixelButton("Other Pokémon", { picking = true }, Modifier.padding(top = 8.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary)
        else if (bench.isEmpty()) HonestyNote("Nobody is left to come in.")
    }
    if (picking && p != null) {
        val roster = remember(data) { teamRoster(data) }
        val six = st.session.oppPreview.map { TeamSlot(speciesId = it) }
        val choices = remember(roster, six) { opponentChoices(data, roster, six, -1) }
        SpeciesPickerSheet(choices, { id -> picking = false; addFoe(id)?.let { log(LoggedEvent.SwitchIn(Ref(false, it), p.position)); onDismiss() } }, { picking = false })
    }
}

/** A field effect's glyph. */
internal fun fieldIcon(k: FieldKey, value: String): ImageVector? = when (k) {
    FieldKey.MY_TAILWIND, FieldKey.THEIR_TAILWIND -> FieldIcons.tailwind
    FieldKey.TRICK_ROOM -> FieldIcons.trickRoom
    FieldKey.MY_REFLECT, FieldKey.THEIR_REFLECT -> FieldIcons.reflect
    FieldKey.MY_LIGHT_SCREEN, FieldKey.THEIR_LIGHT_SCREEN -> FieldIcons.lightScreen
    FieldKey.MY_VEIL, FieldKey.THEIR_VEIL -> FieldIcons.auroraVeil
    FieldKey.WEATHER -> Weather.entries.firstOrNull { it.name == value }?.let(FieldIcons::of)
    FieldKey.TERRAIN -> Terrain.entries.firstOrNull { it.name == value }?.let(FieldIcons::of)
}

/** "Tailwind (you)", "Rain": a field effect as its chip says it. */
private fun effectLabel(k: FieldKey, value: String) = if (k == FieldKey.WEATHER || k == FieldKey.TERRAIN) fieldName(k, value) else k.label

/**
 * Every field toggle; each tap logs at once (and can be undone). Owner rule (no wasted space): one labelled line of small chips per
 * group, "+N" for the rest. Weather and terrain: nothing picked is none; a tap on the picked one clears it. What is on can have its turns set.
 */
@Composable
internal fun FieldSheet(read: TrackerRead, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Field", onDismiss) {
    val w = with(LocalDensity.current) { (FIELD_LABEL * fontScale) + 8.dp }
    @Composable
    fun group(title: String, keys: List<FieldKey>, short: (FieldKey) -> String = { it.label }) = LabelGroup(keys.map(short)) {
        CompactFilterRow(
            title,
            keys.map { k ->
                val on = k in read.field
                FilterOption(short(k), on, { log(LoggedEvent.Field(k.key, if (on) null else ON)) }, leading = fieldIcon(k, ON)?.let { { FieldIcon(it, size = 24.dp, snug = true) } }, spoken = k.label.takeIf { it != short(k) })
            },
            labelWidth = w, chipPad = 8.dp,
        )
    }
    @Composable
    fun one(title: String, k: FieldKey, values: List<String>) = LabelGroup(values.map { fieldName(k, it) }) {
        val now = read.field[k]?.value
        CompactFilterRow(
            title,
            values.map { v -> FilterOption(fieldName(k, v), now == v, { log(LoggedEvent.Field(k.key, v.takeIf { now != v })) }, leading = fieldIcon(k, v)?.let { { FieldIcon(it, size = 24.dp, snug = true) } }) },
            labelWidth = w, single = true, chipPad = 8.dp,
        )
    }
    val side: (FieldKey) -> String = { it.label.substringBefore(" (") }
    group(FIELD_SHEET_ROWS[0], listOf(FieldKey.MY_TAILWIND, FieldKey.THEIR_TAILWIND, FieldKey.TRICK_ROOM))
    one(FIELD_SHEET_ROWS[1], FieldKey.WEATHER, Weather.entries.filter { it != Weather.NONE }.map { it.name })
    one(FIELD_SHEET_ROWS[2], FieldKey.TERRAIN, Terrain.entries.filter { it != Terrain.NONE }.map { it.name })
    group(FIELD_SHEET_ROWS[3], listOf(FieldKey.MY_REFLECT, FieldKey.MY_LIGHT_SCREEN, FieldKey.MY_VEIL), side)
    group(FIELD_SHEET_ROWS[4], listOf(FieldKey.THEIR_REFLECT, FieldKey.THEIR_LIGHT_SCREEN, FieldKey.THEIR_VEIL), side)
    if (read.field.isNotEmpty()) {
        SectionLabel("Turns left", Modifier.padding(top = 8.dp))
        read.field.entries.sortedBy { it.key.ordinal }.forEach { (k, e) ->
            val left = read.turnsLeft(k)
            val label = effectLabel(k, e.value)
            fun set(n: Int) = log(LoggedEvent.Field(k.key, e.value, left = n))
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                fieldIcon(k, e.value)?.let { FieldIcon(it, size = 24.dp, snug = true) }
                Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                StepButton(false, "$label, one turn less", { set(left - 1) }, enabled = left > 1, width = 48.dp)
                Text("$left", Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.numberMid, textAlign = TextAlign.Center)
                StepButton(true, "$label, one turn more", { set(left + 1) }, enabled = left < FIELD_TURNS_MAX, width = 48.dp)
            }
        }
        Text("Counted from the turn it was set. Your items count, theirs are not known.", Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PixelButton("Done", onDismiss, Modifier.padding(top = 12.dp).fillMaxWidth())
}

/** The room of a row's label; a longer one takes two lines. */
private val FIELD_LABEL = 52.dp

/** The Field sheet's row labels, in order. */
internal val FIELD_SHEET_ROWS = listOf("Speed", "Weather", "Terrain", "Your screens", "Their screens")

/** "Mega Evolution": who, and which form when it has two. */
@Composable
internal fun MegaSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    val w = who
    fun evolve(r: Ref, form: Species) { log(LoggedEvent.Mega(r, form.id)); onDismiss() }
    LogSheetFrame("Mega Evolution", onDismiss, if (w == null) null else ({ who = null })) {
        if (w == null) {
            val can = activeRefs(st.read).filter { megaChoices(data, st, it).isNotEmpty() }
            if (can.isEmpty()) HonestyNote("Nobody on the field can Mega Evolve.")
            else WhoGrid(data, st, can) { r -> megaChoices(data, st, r).let { if (it.size == 1) evolve(r, it.single()) else who = r } }
        } else TileGrid(megaChoices(data, st, w)) { f, mod ->
            ChoiceTile(displayName(f), { evolve(w, f) }, mod) { SpriteSlot(f.spriteId, f.types.first(), 40.dp, contentDescription = null, peekable = false, tapRetries = false) }
        }
    }
}

/** "More": what has no button of its own on the bar. */
@Composable
internal fun MoreSheet(onPick: (BattleSheet) -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) = ActionSheet("More", listOf(
    SheetAction("Stat stages", IconMeaning.StatTiers) { onPick(BattleSheet.STAGES) },
    SheetAction("Status", Glyphs.problem.icon) { onPick(BattleSheet.STATUS) },
    SheetAction("Field", FieldIcons.sun) { onPick(BattleSheet.FIELD) }.withPicture { FieldIcon(FieldIcons.sun, size = 24.dp, snug = true) },
    SheetAction("Mega Evolution", IconMeaning.Shiny) { onPick(BattleSheet.MEGA) },
    SheetAction("Log", Glyphs.note.icon) { onPick(BattleSheet.LOG) },
    SheetAction("Paste their team", PixelIcons.copy) { onPick(BattleSheet.PASTE) },
    SheetAction("End without saving", Glyphs.trash.icon, null, null, destructive = true, onClick = onDiscard),
), onDismiss)

/** One entry of the log: its turn, who and what. */
@Composable
internal fun EntryRow(data: GameData, st: TrackerState, e: LogEntry, height: Dp, onClick: (() -> Unit)?) = Column {
    val r = entryRef(e.event)
    Row(
        Modifier.fillMaxWidth().heightIn(min = height - 1.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Change it", onClick = onClick) else Modifier.semantics(mergeDescendants = true) {}),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Turn ${e.turn + 1}", Modifier.widthIn(min = 44.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (r != null) RefSprite(data, st, r, 24.dp)
        else (e.event as? LoggedEvent.Field)?.let { f -> FieldKey.of(f.key)?.let { fieldIcon(it, f.value ?: ON) } }?.let { FieldIcon(it, size = 24.dp, snug = true) } ?: Spacer(Modifier.size(24.dp))
        Text(entryText(data, st.session, e.event), Modifier.weight(1f).semantics { r?.let { contentDescription = "${refName(data, st.session, it)}: ${entryText(data, st.session, e.event)}" } }, style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    PixelDivider()
}

/** "Log": every entry of this game, the newest first. A tap on one changes it; what came after is worked out again. */
@Composable
internal fun LogListSheet(data: GameData, st: TrackerState, calls: TrackerCalls, onDismiss: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<List<Int>?>(null) }
    val entries = remember(st.session) { logEntries(st.session) }
    val chosen = open?.let { (t, i) -> entries.firstOrNull { it.turn == t && it.index == i } }
    if (chosen != null) { ChangeEntrySheet(data, st, chosen, { calls.change(chosen.turn, chosen.index, it) }, calls::addFoe) { open = null }; return }
    PixelBottomSheet(onDismiss, title = "Log") {
        if (entries.isEmpty()) Text("Nothing is logged yet.", Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), style = MaterialTheme.pokiType.body)
        else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            items(entries, key = { it.turn * 1_000 + it.index }) { e -> EntryRow(data, st, e, 48.dp) { open = listOf(e.turn, e.index) } }
        }
    }
}

/** The sheet that logged an entry, opened again at the moment of [entry]: what it logs now takes the entry's place. */
@Composable
private fun ChangeEntrySheet(data: GameData, st: TrackerState, entry: LogEntry, onChange: (LoggedEvent?) -> Unit, addFoe: (String) -> Int?, onDismiss: () -> Unit) {
    val then = remember(st.session, entry) { st.session.before(entry.turn, entry.index).let { s -> st.copy(session = s, read = readSession(s, data)) } }
    val delete = { onChange(null); onDismiss() }
    when (val e = entry.event) {
        is LoggedEvent.Move -> MoveSheet(data, then, onChange, onDismiss, e, delete)
        is LoggedEvent.SwitchIn -> SwitchSheet(data, then, null, onChange, addFoe, onDismiss, e, delete)
        is LoggedEvent.Item -> ItemSheet(data, then, onChange, onDismiss, e, delete)
        is LoggedEvent.Ability -> AbilitySheet(data, then, onChange, onDismiss, e, delete)
        is LoggedEvent.Hp -> {
            val m = monNow(then, e.ref)
            var hp by rememberSaveable { mutableIntStateOf(e.hp) }
            LogSheetFrame("HP", onDismiss, onDelete = delete) {
                StepHead(data, then, e.ref, "before ${hpPercent(m)}%")
                HpSliderRow(hp, m.maxHp, !e.ref.mine, refName(data, st.session, e.ref), { hp = it })
                PixelButton("Save", { onChange(e.copy(hp = hp)); onDismiss() }, Modifier.padding(top = 12.dp).fillMaxWidth())
            }
        }
        is LoggedEvent.Stage -> {
            var value by rememberSaveable { mutableIntStateOf(e.value) }
            LogSheetFrame("Stat stages", onDismiss, onDelete = delete) {
                StepHead(data, then, e.ref)
                StageStepper(STAGES.first { it.first == e.stat }.second, value, refName(data, st.session, e.ref)) { value = (value + it).coerceIn(-6, 6) }
                PixelButton("Save", { onChange(e.copy(value = value)); onDismiss() }, Modifier.padding(top = 12.dp).fillMaxWidth())
            }
        }
        is LoggedEvent.SetStatus -> LogSheetFrame("Status", onDismiss, onDelete = delete) {
            StepHead(data, then, e.ref)
            val types = shownSpecies(data, then, e.ref)?.types.orEmpty()
            (listOf(Status.NONE) + statusChoices(types, null, e.status)).forEach { s -> PickRow(if (s == Status.NONE) "None" else s.label, if (s == e.status) "now" else null) { onChange(e.copy(status = s)); onDismiss() } }
        }
        is LoggedEvent.Mega, is LoggedEvent.Field -> LogSheetFrame(entryText(data, st.session, e), onDismiss) {
            entryRef(e)?.let { StepHead(data, then, it) }
            PixelButton("Delete this entry", delete, Modifier.padding(top = 8.dp).fillMaxWidth(), style = PixelButtonStyle.Delete)
        }
    }
}
