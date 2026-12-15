package app.pokihelp.feature.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.core.domain.normalizeForSearch

/** The sheet frame every log sheet uses: full height, scrolling, a title and an optional Back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogSheetFrame(title: String, onDismiss: () -> Unit, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
                if (onBack != null) PixelButton("Back", onBack, style = PixelButtonStyle.Secondary)
            }
            content()
        }
    }

internal fun refName(data: GameData, s: TrackerSession, r: Ref): String = if (r.mine) name(data, s.slots.getOrNull(r.index)?.speciesId) else name(data, s.oppPreview.getOrNull(r.index))

/** Who is out, theirs first, by position. */
internal fun activeRefs(read: TrackerRead): List<Ref> =
    read.theirs.withIndex().filter { it.value.active }.sortedBy { it.value.position }.map { Ref(false, it.index) } +
        read.mine.withIndex().filter { it.value.active }.sortedBy { it.value.position }.map { Ref(true, it.index) }

/** Two labelled chip groups, "Theirs" then "Yours". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhoChips(data: GameData, s: TrackerSession, refs: List<Ref>, onPick: (Ref) -> Unit) {
    if (refs.isEmpty()) { HonestyNote("No Pokémon to choose. Log a Switch first."); return }
    listOf(false to "Theirs", true to "Yours").forEach { (mine, label) ->
        val group = refs.filter { it.mine == mine }
        if (group.isEmpty()) return@forEach
        SubHeading(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            group.forEach { r -> PixelFilterChip(refName(data, s, r), false, { onPick(r) }) }
        }
    }
}

/** A 48dp tappable row: a name and a short note ("seen", "80%"). */
@Composable
private fun ChoiceRow(label: String, note: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        note?.let { Text(it, style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A search over [names] (id to name); shows matches only once something is typed. */
@Composable
private fun SearchList(placeholder: String, names: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    PixelSearchBar(query, { query = it }, placeholder, onClear = { query = "" })
    val q = normalizeForSearch(query)
    if (q.isNotEmpty()) names.filter { normalizeForSearch(it.second).contains(q) }.take(30).forEach { (id, n) -> ChoiceRow(n, null) { onPick(id) } }
}

/**
 * "Move" (spec 8.4): who, then the move (theirs: seen and likely first, then search; mine: the build), then the target, then
 * HP after the hit. A single foe's HP chip logs at once; Missed logs at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    val read = st.read
    val actives = activeRefs(read)
    var who by remember { mutableStateOf<Ref?>(null) }
    var move by remember { mutableStateOf<String?>(null) }
    var targets by remember { mutableStateOf<List<Ref>?>(null) }
    var crit by remember { mutableStateOf(false) }
    var hp by remember { mutableStateOf(mapOf<Ref, Int>()) }
    fun done(missed: Boolean = false) {
        val ts = targets.orEmpty()
        log(LoggedEvent.Move(who!!, move!!, ts, if (missed) emptyList() else ts.map { hp[it] }, crit = crit, missed = missed))
        onDismiss()
    }
    fun damaging(id: String) = data.movesById[id]?.let { it.category != "Status" } == true
    fun pickMove(id: String) {
        move = id
        when (val aim = aimOf(data, id, who!!, actives)) {
            is Aim.Pick -> targets = null
            is Aim.All -> targets = aim.targets
            Aim.None -> targets = emptyList()
        }
        if (targets != null && (targets!!.isEmpty() || !damaging(id))) done()
    }
    val w = who
    val m = move
    val ts = targets
    when {
        w == null -> LogSheetFrame("Who used a move?", onDismiss) { WhoChips(data, s, actives) { who = it } }
        m == null -> LogSheetFrame("${refName(data, s, w)} used", onDismiss, onBack = { who = null }) {
            if (w.mine) {
                s.slots[w.index].moves.filterNotNull().forEach { id -> ChoiceRow(moveName(data, id), null) { pickMove(id) } }
            } else {
                val belief = st.opp?.get(w.index)?.belief
                belief?.moves.orEmpty().sortedWith(compareBy({ !it.revealed }, { -it.p })).filter { it.revealed || it.p >= 0.05 }.forEach { g ->
                    ChoiceRow(moveName(data, g.moveId), if (g.revealed) "seen" else pct(g.p)) { pickMove(g.moveId) }
                }
                DashedDivider()
                val sp = data.speciesById[s.oppPreview[w.index]]
                val all = remember(sp) { sp?.learnset.orEmpty().mapNotNull(data.movesById::get).sortedBy { it.name }.map { it.id to it.name } }
                SearchList("Search all its moves", all) { pickMove(it) }
            }
        }
        ts == null -> LogSheetFrame("${moveName(data, m)} on", onDismiss, onBack = { move = null }) {
            val aim = aimOf(data, m, w, actives) as? Aim.Pick
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                aim?.options.orEmpty().forEach { r ->
                    PixelFilterChip(refName(data, s, r) + if (r.mine) " (yours)" else " (theirs)", false, {
                        targets = listOf(r)
                        if (!damaging(m)) done()
                    })
                }
            }
        }
        else -> LogSheetFrame("HP after ${moveName(data, m)}", onDismiss, onBack = { if (aimOf(data, m, w, actives) is Aim.Pick) targets = null else move = null }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                PixelFilterChip("Crit", crit, { crit = !crit })
                PixelButton("Missed", { done(missed = true) }, style = PixelButtonStyle.Secondary, spokenText = "It missed: log it")
            }
            ts.forEach { t ->
                val now = (if (t.mine) read.mine else read.theirs)[t.index]
                SubHeading(refName(data, s, t) + if (t.mine) ": HP left" else ": HP now")
                if (t.mine) HpField(hp[t] ?: now.hp, now.maxHp, refName(data, s, t)) { v -> hp = hp + (t to v) }
                else PercentChips(hp[t] ?: now.hp, refName(data, s, t)) { v ->
                    hp = hp + (t to v)
                    if (ts.size == 1) done()
                }
            }
            Text("HP after the hit narrows their set. Skip it with Done if you didn't see it.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PixelButton("Done", { done() }, Modifier.fillMaxWidth())
        }
    }
}

/** "Item": theirs shows what it holds (Item Clause tells the others); "gone" marks it used up or knocked off. Mine: used up. */
@Composable
internal fun ItemSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    var who by remember { mutableStateOf<Ref?>(null) }
    var gone by remember { mutableStateOf(false) }
    val w = who
    if (w == null) LogSheetFrame("Whose item?", onDismiss) { WhoChips(data, s, activeRefs(st.read)) { who = it } }
    else LogSheetFrame("${refName(data, s, w)}'s item", onDismiss, onBack = { who = null }) {
        if (w.mine) {
            PixelButton("Used up or lost", { log(LoggedEvent.Item(w, seen = false, gone = true)); onDismiss() }, Modifier.fillMaxWidth())
            return@LogSheetFrame
        }
        PixelFilterChip("It's gone now (used up or knocked off)", gone, { gone = !gone })
        fun pick(id: String?) { log(LoggedEvent.Item(w, id, gone = gone)); onDismiss() }
        st.opp?.get(w.index)?.belief?.itemShares().orEmpty().filter { it.value != null && it.p >= 0.01 }.forEach { ChoiceRow(guessItemName(data, it.value), pct(it.p)) { pick(it.value) } }
        ChoiceRow("No item", null) { pick(null) }
        ChoiceRow("Gone, but I didn't see which", null) { log(LoggedEvent.Item(w, seen = false, gone = true)); onDismiss() }
        DashedDivider()
        val all = remember(data) { data.items.sortedBy { it.name }.map { it.id to it.name } }
        SearchList("Search all items", all) { pick(it) }
    }
}

/** "Ability": one of theirs showed its ability (its own, or its Mega's). */
@Composable
internal fun AbilitySheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    var who by remember { mutableStateOf<Ref?>(null) }
    val w = who
    if (w == null) LogSheetFrame("Whose ability?", onDismiss) { WhoChips(data, s, activeRefs(st.read).filter { !it.mine }) { who = it } }
    else LogSheetFrame("${refName(data, s, w)}'s ability", onDismiss, onBack = { who = null }) {
        val id = s.oppPreview[w.index] ?: return@LogSheetFrame
        val shares = st.opp?.get(w.index)?.belief?.abilityShares().orEmpty().associate { it.value to it.p }
        val ids = (listOfNotNull(data.speciesById[id]).flatMap(::abilityIds) + megaForms(data, id).flatMap(::abilityIds)).distinct()
        ids.sortedByDescending { shares[it] ?: 0.0 }.forEach { a ->
            ChoiceRow(abilityName(data, a), shares[a]?.let(::pct)) { log(LoggedEvent.Ability(w, a)); onDismiss() }
        }
    }
}

/** "Switch": who comes in; in Doubles, which one it replaces when both are still out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SwitchSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    val read = st.read
    val n = positions(s.doubles)
    var incoming by remember { mutableStateOf<Ref?>(null) }
    val inc = incoming
    fun occupant(mine: Boolean, p: Int) = (if (mine) read.mine else read.theirs).indexOfFirst { it.position == p && !it.fainted }.takeIf { it >= 0 }
    fun commit(r: Ref, p: Int) { log(LoggedEvent.SwitchIn(r, p)); onDismiss() }
    fun choose(r: Ref) {
        val free = (0 until n).firstOrNull { occupant(r.mine, it) == null }
        if (free != null) commit(r, free) else if (n == 1) commit(r, 0) else incoming = r
    }
    if (inc == null) LogSheetFrame("Who comes in?", onDismiss) {
        val theirs = s.oppPreview.indices.filter { s.oppPreview[it] != null && read.theirs[it].position == null && !read.theirs[it].fainted }.map { Ref(false, it) }
        val mine = s.game.myBrought.filter { read.mine[it].position == null && !read.mine[it].fainted }.map { Ref(true, it) }
        WhoChips(data, s, theirs + mine, ::choose)
    } else LogSheetFrame("${refName(data, s, inc)} replaces", onDismiss, onBack = { incoming = null }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            (0 until n).forEach { p -> occupant(inc.mine, p)?.let { o -> PixelFilterChip(refName(data, s, Ref(inc.mine, o)), false, { commit(inc, p) }) } }
        }
    }
}

/** "Fainted": logs HP 0. */
@Composable
internal fun FaintSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) =
    LogSheetFrame("Who fainted?", onDismiss) { WhoChips(data, st.session, activeRefs(st.read)) { log(LoggedEvent.Hp(it, 0)); onDismiss() } }

/** Every field toggle; each tap logs at once (and can be undone). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldSheet(read: TrackerRead, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Field", onDismiss) {
    @Composable
    fun group(title: String, keys: List<FieldKey>) {
        SubHeading(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            keys.forEach { k -> val on = k in read.field; PixelFilterChip(k.label, on, { log(LoggedEvent.Field(k.key, if (on) null else ON)) }) }
        }
    }
    group("Speed", listOf(FieldKey.MY_TAILWIND, FieldKey.THEIR_TAILWIND, FieldKey.TRICK_ROOM))
    SubHeading("Weather")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        val now = read.field[FieldKey.WEATHER]?.value
        Weather.entries.forEach { w ->
            val label = if (w == Weather.NONE) "None" else fieldLabel(FieldKey.WEATHER, w.name)
            PixelFilterChip(label, (now ?: Weather.NONE.name) == w.name, { log(LoggedEvent.Field(FieldKey.WEATHER.key, w.name.takeIf { w != Weather.NONE })) })
        }
    }
    SubHeading("Terrain")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        val now = read.field[FieldKey.TERRAIN]?.value
        Terrain.entries.forEach { t ->
            val label = if (t == Terrain.NONE) "None" else fieldLabel(FieldKey.TERRAIN, t.name)
            PixelFilterChip(label, (now ?: Terrain.NONE.name) == t.name, { log(LoggedEvent.Field(FieldKey.TERRAIN.key, t.name.takeIf { t != Terrain.NONE })) })
        }
    }
    group("Screens (you)", listOf(FieldKey.MY_REFLECT, FieldKey.MY_LIGHT_SCREEN, FieldKey.MY_VEIL))
    group("Screens (them)", listOf(FieldKey.THEIR_REFLECT, FieldKey.THEIR_LIGHT_SCREEN, FieldKey.THEIR_VEIL))
    HonestyNote("Turns left count from the turn it was set and assume no extenders such as Light Clay.")
    PixelButton("Done", onDismiss, Modifier.fillMaxWidth())
}

/** "End game": result, a note, Save (spec 8.4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EndGameSheet(onSave: (MatchResult, String) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("End game", onDismiss) {
    var result by remember { mutableStateOf<MatchResult?>(null) }
    var note by remember { mutableStateOf("") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        MatchResult.entries.forEach { r -> PixelFilterChip(r.label, result == r, { result = r }) }
    }
    PixelTextBox(note, { note = it.take(500) }, "Note", "Note: what worked, what to change", singleLine = false)
    PixelButton("Save", { result?.let { onSave(it, note) } }, Modifier.fillMaxWidth(), enabled = result != null, spokenText = "Save to the match log")
}

/** "Paste their team": Showdown text or an open team sheet. */
@Composable
internal fun PasteSheet(onUse: (String) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Paste their team", onDismiss) {
    var text by remember { mutableStateOf("") }
    Text("Showdown text or an open team sheet. Items, abilities and moves it lists count as seen.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelTextBox(text, { text = it.take(6000) }, "Their team text", "Garchomp @ Choice Scarf…", singleLine = false)
    PixelButton("Use this text", { onUse(text) }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
}
