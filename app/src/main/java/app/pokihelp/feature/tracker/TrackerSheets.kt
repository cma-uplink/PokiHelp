package app.pokihelp.feature.tracker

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.Confidence
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.ConfidenceDots
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.confidenceOf
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.ranked.FULL_DROPS_OLDEST
import app.pokihelp.feature.teams.abilityIds

/** Keeps a chosen Pokémon across rotation and a theme change. */
internal val RefSaver: Saver<Ref?, Any> = Saver(save = { r -> r?.let { listOf(it.mine, it.index) } }, restore = { l -> (l as List<*>).let { Ref(it[0] as Boolean, it[1] as Int) } })

/** The sheet frame every log sheet uses: full height, scrolling, a title and an optional Back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogSheetFrame(title: String, onDismiss: () -> Unit, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss) {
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

/** Two labelled groups of rows, "Theirs" then "Yours". */
@Composable
private fun WhoRows(data: GameData, s: TrackerSession, refs: List<Ref>, onPick: (Ref) -> Unit) {
    if (refs.isEmpty()) { HonestyNote("No Pokémon to choose. Log a Switch first."); return }
    listOf(false to "Theirs", true to "Yours").forEach { (mine, label) ->
        val group = refs.filter { it.mine == mine }
        if (group.isEmpty()) return@forEach
        SubHeading(label)
        group.forEach { r -> RefRow(data, s, r) { onPick(r) } }
    }
}

/** A Pokémon to choose: its sprite and name. */
@Composable
private fun RefRow(data: GameData, s: TrackerSession, r: Ref, note: String? = null, onClick: () -> Unit) {
    val sp = (if (r.mine) s.slots.getOrNull(r.index)?.speciesId else s.oppPreview.getOrNull(r.index))?.let(data.speciesById::get)
    ChoiceRow(refName(data, s, r), note, { SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", Sprites.inline, contentDescription = null) }, onClick = onClick)
}

/** A 48dp tappable row: a picture, a name and a short note ("seen", "80%"). */
@Composable
private fun ChoiceRow(label: String, note: String?, picture: (@Composable () -> Unit)? = null, confidence: Confidence? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        picture?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        note?.let { Text(it, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (confidence != null) ConfidenceDots(confidence, showWord = true)
    }
}

/**
 * Item 36: what a tracker search lists for [query]: the shared ranking the Dex and pickers use (exact, prefix, part of the
 * name, then small typos, accents ignored), at most [limit]; nothing until something is typed.
 */
internal fun trackerMatches(names: List<Pair<String, String>>, query: String, limit: Int = 30): List<Pair<String, String>> {
    return if (normalizeForSearch(query).isEmpty()) emptyList() else rankByName(names, query, limit) { it.second }
}

/** A search over [names] (id to name); shows matches only once something is typed. */
@Composable
private fun SearchList(placeholder: String, names: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    PixelSearchBar(query, { query = it }, placeholder, onClear = { query = "" })
    val shown = remember(names, query) { trackerMatches(names, query) }
    shown.forEach { (id, n) -> ChoiceRow(n, null) { onPick(id) } }
}

/**
 * "Move" (spec 8.4): who, then the move (theirs: seen and likely first, then search; mine: the build), then the target, then HP
 * after the hit, exact or by chip; "Log hit" logs it. Moves that deal no damage log as soon as they are chosen. One sheet whose
 * content changes, so it never slides in again between steps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    val read = st.read
    val actives = activeRefs(read)
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    var move by rememberSaveable { mutableStateOf<String?>(null) }
    var hit by remember { mutableStateOf<HitEntry?>(null) }
    fun done(e: HitEntry, missed: Boolean = false) { log(e.event(missed)); onDismiss() }
    fun aimed(user: Ref, id: String, targets: List<Ref>) {
        val e = HitEntry(user, id, targets)
        if (targets.isEmpty() || data.movesById[id]?.category == "Status") done(e) else hit = e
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
    val title = when {
        w == null -> "Who used a move?"
        m == null -> "${refName(data, s, w)} used"
        h == null -> "${moveName(data, m)} on"
        else -> "HP after ${moveName(data, m)}"
    }
    val back: (() -> Unit)? = when {
        w == null -> null
        m == null -> ({ who = null })
        h == null -> ({ move = null })
        else -> ({ hit = null; if (aimOf(data, m, w, actives) !is Aim.Pick) move = null })
    }
    LogSheetFrame(title, onDismiss, back) {
        when {
            w == null -> WhoRows(data, s, actives) { who = it }
            m == null -> if (w.mine) {
                s.slots[w.index].moves.filterNotNull().forEach { id -> ChoiceRow(moveName(data, id), null) { pickMove(w, id) } }
            } else {
                st.opp?.get(w.index)?.belief?.moves.orEmpty().sortedWith(compareBy({ !it.revealed }, { -it.p })).filter { it.revealed || it.p >= 0.05 }.forEach { g ->
                    ChoiceRow(moveName(data, g.moveId), if (g.revealed) "seen" else pct(g.p), confidence = if (g.revealed) null else confidenceOf(g.p)) { pickMove(w, g.moveId) }
                }
                PixelDivider()
                val sp = data.speciesById[s.oppPreview[w.index]]
                val all = remember(sp) { sp?.learnset.orEmpty().mapNotNull(data.movesById::get).sortedBy { it.name }.map { it.id to it.name } }
                SearchList("Search all its moves", all) { pickMove(w, it) }
            }
            h == null -> (aimOf(data, m, w, actives) as? Aim.Pick)?.options.orEmpty().forEach { r ->
                RefRow(data, s, r, if (r.mine) "yours" else "theirs") { aimed(w, m, listOf(r)) }
            }
            else -> {
                h.targets.forEach { t ->
                    val now = (if (t.mine) read.mine else read.theirs)[t.index]
                    val label = refName(data, s, t)
                    SubHeading(label + if (t.mine) ": HP left" else ": HP now")
                    HpEntry(h.hp[t] ?: now.hp, now.maxHp, percent = !t.mine, label, { v -> hit = hit?.set(t, v, now.maxHp) }, { d -> hit = hit?.step(t, d, now.hp, now.maxHp) }, { v -> hit = hit?.type(t, v) }, { hit = hit?.commit(t) })
                }
                Text("The closer the HP, the better the read on their set. Leave it if you didn't see it.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                    PixelFilterChip("Crit", h.crit, { hit = hit?.let { it.copy(crit = !it.crit) } })
                    PixelButton("Missed", { done(h, missed = true) }, style = PixelButtonStyle.Secondary, spokenText = "It missed: log it")
                }
                PixelButton("Log hit", { hit?.let { done(it) } }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** "Item": theirs shows what it holds (Item Clause tells the others); "gone" marks it used up or knocked off. Mine: used up. */
@Composable
internal fun ItemSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    var gone by rememberSaveable { mutableStateOf(false) }
    val w = who
    LogSheetFrame(if (w == null) "Whose item?" else "${refName(data, s, w)}'s item", onDismiss, if (w == null) null else ({ who = null })) {
        if (w == null) { WhoRows(data, s, activeRefs(st.read)) { who = it }; return@LogSheetFrame }
        if (w.mine) {
            PixelButton("Used up", { log(LoggedEvent.Item(w, seen = false, gone = true)); onDismiss() }, Modifier.fillMaxWidth(), spokenText = "Used up or lost")
            return@LogSheetFrame
        }
        PixelFilterChip("It's gone now (used up or knocked off)", gone, { gone = !gone })
        fun pick(id: String?) { log(LoggedEvent.Item(w, id, gone = gone)); onDismiss() }
        st.opp?.get(w.index)?.itemShares.orEmpty().filter { it.value != null && it.p >= 0.01 }.forEach { ChoiceRow(guessItemName(data, it.value), pct(it.p), { ItemIcon(data, it.value) }, confidenceOf(it.p)) { pick(it.value) } }
        ChoiceRow("No item", null) { pick(null) }
        ChoiceRow("Gone, but I didn't see which", null) { log(LoggedEvent.Item(w, seen = false, gone = true)); onDismiss() }
        PixelDivider()
        val all = remember(data) { data.items.sortedBy { it.name }.map { it.id to it.name } }
        SearchList("Search all items", all) { pick(it) }
    }
}

/** "Ability": one of theirs showed its ability (its own, or its Mega's). */
@Composable
internal fun AbilitySheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    var who by rememberSaveable(stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    val w = who
    LogSheetFrame(if (w == null) "Whose ability?" else "${refName(data, s, w)}'s ability", onDismiss, if (w == null) null else ({ who = null })) {
        if (w == null) { WhoRows(data, s, activeRefs(st.read).filter { !it.mine }) { who = it }; return@LogSheetFrame }
        val id = s.oppPreview[w.index] ?: return@LogSheetFrame
        val shares = st.opp?.get(w.index)?.abilityShares.orEmpty().associate { it.value to it.p }
        val ids = (listOfNotNull(data.speciesById[id]).flatMap(::abilityIds) + megaForms(data, id).flatMap(::abilityIds)).distinct()
        ids.sortedByDescending { shares[it] ?: 0.0 }.forEach { a ->
            ChoiceRow(abilityName(data, a), shares[a]?.let(::guess)) { log(LoggedEvent.Ability(w, a)); onDismiss() }
        }
    }
}

/** "Switch": who comes in; in Doubles, which one it replaces when both are still out. */
@Composable
internal fun SwitchSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    val read = st.read
    val n = positions(s.doubles)
    var incoming by rememberSaveable(stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    val inc = incoming
    fun occupant(mine: Boolean, p: Int) = (if (mine) read.mine else read.theirs).indexOfFirst { it.position == p && !it.fainted }.takeIf { it >= 0 }
    fun commit(r: Ref, p: Int) { log(LoggedEvent.SwitchIn(r, p)); onDismiss() }
    fun choose(r: Ref) {
        val free = (0 until n).firstOrNull { occupant(r.mine, it) == null }
        if (free != null) commit(r, free) else if (n == 1) commit(r, 0) else incoming = r
    }
    LogSheetFrame(if (inc == null) "Who comes in?" else "${refName(data, s, inc)} replaces", onDismiss, if (inc == null) null else ({ incoming = null })) {
        if (inc != null) {
            (0 until n).forEach { p -> occupant(inc.mine, p)?.let { o -> RefRow(data, s, Ref(inc.mine, o)) { commit(inc, p) } } }
            return@LogSheetFrame
        }
        val theirs = s.oppPreview.indices.filter { s.oppPreview[it] != null && read.theirs[it].position == null && !read.theirs[it].fainted }.map { Ref(false, it) }
        val mine = s.game.myBrought.filter { read.mine[it].position == null && !read.mine[it].fainted }.map { Ref(true, it) }
        WhoRows(data, s, theirs + mine, ::choose)
    }
}

/** "More": the log tiles that didn't fit the bar. */
@Composable
internal fun MoreSheet(actions: List<LogAction>, onPick: (LogAction) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Log", onDismiss) {
    actions.forEach { a -> ChoiceRow(a.label, null, { PixelIcon(iconOf(a), null, size = 24.dp, tint = Color.Unspecified) }) { onPick(a) } }
}

/** "Fainted": logs HP 0. */
@Composable
internal fun FaintSheet(data: GameData, st: TrackerState, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) =
    LogSheetFrame("Who fainted?", onDismiss) { WhoRows(data, st.session, activeRefs(st.read)) { log(LoggedEvent.Hp(it, 0)); onDismiss() } }

/** A field toggle's glyph (weather and terrain take theirs from the value). */
internal fun fieldIcon(k: FieldKey): ImageVector? = when (k) {
    FieldKey.MY_TAILWIND, FieldKey.THEIR_TAILWIND -> FieldIcons.tailwind
    FieldKey.TRICK_ROOM -> FieldIcons.trickRoom
    FieldKey.MY_REFLECT, FieldKey.THEIR_REFLECT -> FieldIcons.reflect
    FieldKey.MY_LIGHT_SCREEN, FieldKey.THEIR_LIGHT_SCREEN -> FieldIcons.lightScreen
    FieldKey.MY_VEIL, FieldKey.THEIR_VEIL -> FieldIcons.auroraVeil
    FieldKey.WEATHER, FieldKey.TERRAIN -> null
}

/**
 * Every field toggle; each tap logs at once (and can be undone). Owner rule (no wasted space): one labelled line of small chips per
 * group, "+N" for the rest. Weather and terrain: nothing picked is none; a tap on the picked one clears it.
 */
@Composable
internal fun FieldSheet(read: TrackerRead, log: (LoggedEvent) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Field", onDismiss) {
    val w = filterLabelWidth(FIELD_SHEET_ROWS)
    @Composable
    fun group(title: String, keys: List<FieldKey>, short: (FieldKey) -> String = { it.label }) = LabelGroup(keys.map(short)) {
        CompactFilterRow(
            title,
            keys.map { k ->
                val on = k in read.field
                FilterOption(short(k), on, { log(LoggedEvent.Field(k.key, if (on) null else ON)) }, leading = fieldIcon(k)?.let { { FieldIcon(it, size = SmallChipIcon) } }, spoken = k.label.takeIf { it != short(k) })
            },
            labelWidth = w,
        )
    }
    Column {
        group(FIELD_SHEET_ROWS[0], listOf(FieldKey.MY_TAILWIND, FieldKey.THEIR_TAILWIND, FieldKey.TRICK_ROOM))
        val weather = read.field[FieldKey.WEATHER]?.value
        val weathers = Weather.entries.filter { it != Weather.NONE }
        LabelGroup(weathers.map { fieldName(FieldKey.WEATHER, it.name) }) {
            CompactFilterRow(
                FIELD_SHEET_ROWS[1],
                weathers.map { wx ->
                    val on = weather == wx.name
                    FilterOption(fieldName(FieldKey.WEATHER, wx.name), on, { log(LoggedEvent.Field(FieldKey.WEATHER.key, wx.name.takeIf { !on })) }, leading = FieldIcons.of(wx)?.let { { FieldIcon(it, size = SmallChipIcon) } })
                },
                labelWidth = w, single = true,
            )
        }
        val terrain = read.field[FieldKey.TERRAIN]?.value
        val terrains = Terrain.entries.filter { it != Terrain.NONE }
        LabelGroup(terrains.map { fieldName(FieldKey.TERRAIN, it.name) }) {
            CompactFilterRow(
                FIELD_SHEET_ROWS[2],
                terrains.map { t ->
                    val on = terrain == t.name
                    FilterOption(fieldName(FieldKey.TERRAIN, t.name), on, { log(LoggedEvent.Field(FieldKey.TERRAIN.key, t.name.takeIf { !on })) }, leading = FieldIcons.of(t)?.let { { FieldIcon(it, size = SmallChipIcon) } })
                },
                labelWidth = w, single = true,
            )
        }
        val side: (FieldKey) -> String = { it.label.substringBefore(" (") }
        group(FIELD_SHEET_ROWS[3], listOf(FieldKey.MY_REFLECT, FieldKey.MY_LIGHT_SCREEN, FieldKey.MY_VEIL), side)
        group(FIELD_SHEET_ROWS[4], listOf(FieldKey.THEIR_REFLECT, FieldKey.THEIR_LIGHT_SCREEN, FieldKey.THEIR_VEIL), side)
    }
    HonestyNote("Turns left count from the turn it was set and assume no extenders such as Light Clay.")
    PixelButton("Done", onDismiss, Modifier.fillMaxWidth())
}

/** The Field sheet's row labels, in order. */
internal val FIELD_SHEET_ROWS = listOf("Speed", "Weather", "Terrain", "Your screens", "Their screens")

/** "End game": result, a note, Save (spec 8.4). Stays open with its text until the save worked; a full log asks before it drops a match. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EndGameSheet(state: EndState, onSave: (MatchResult, String, Boolean) -> Unit, onDismiss: () -> Unit) {
    var result by rememberSaveable { mutableStateOf<MatchResult?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    LogSheetFrame("End game", onDismiss) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MatchResult.entries.forEach { r -> PixelFilterChip(r.label, result == r, { result = r }) }
        }
        PixelTextField(note, { note = it.take(500) }, "Note", "Note: what worked, what to change", singleLine = false)
        if (state is EndState.Failed) HonestyNote(state.message)
        if (state == EndState.ConfirmDrop) HonestyNote(FULL_DROPS_OLDEST)
        val confirm = state == EndState.ConfirmDrop
        PixelButton(
            if (confirm) "Replace oldest" else "Save", { result?.let { onSave(it, note, confirm) } }, Modifier.fillMaxWidth(),
            enabled = result != null && state != EndState.Saving,
            spokenText = if (confirm) "Save and remove your oldest match" else "Save to the match log",
        )
    }
}

/** "Paste their team": Showdown text or an open team sheet. */
@Composable
internal fun PasteSheet(onUse: (String) -> Unit, onDismiss: () -> Unit) = LogSheetFrame("Paste their team", onDismiss) {
    var text by rememberSaveable { mutableStateOf("") }
    Text("Showdown text or an open team sheet. Items, abilities and moves it lists count as seen.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelTextField(text, { text = it.take(6000) }, "Their team text", "Garchomp @ Choice Scarf…", singleLine = false)
    PixelButton("Use text", { onUse(text) }, Modifier.fillMaxWidth(), enabled = text.isNotBlank(), spokenText = "Use this text")
}
