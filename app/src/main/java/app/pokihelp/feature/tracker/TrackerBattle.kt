package app.pokihelp.feature.tracker

import androidx.compose.runtime.produceState
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.TrackerIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.BattleTile
import app.pokihelp.core.designsystem.components.ChoiceTile
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.LogButton
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.bottomBarRoom
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.pro.Action
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.TurnIdea
import app.pokihelp.core.domain.pro.live.PairNumbers
import app.pokihelp.core.domain.pro.live.pairNumbers
import app.pokihelp.core.domain.pro.myForm
import app.pokihelp.core.domain.pro.topGuess
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.brainui.ReasonList
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The battle itself: the field, the live numbers, the turn ideas and the fixed log bar.

private const val UPDATING = "Updating for your latest log"

/** What the advisor can't do (spec 8.4, PT2 report): behind a link under the ideas. */
const val ADVISOR_NOTE = "Ideas, not a simulator: a one-turn guess with a fixed foe model. Each foe stays in, uses its strongest likely move " +
    "on the target it hurts most, and Protects 1 time in 4 when it can. In this model foes never switch or use status moves, " +
    "and most abilities are not counted."

/** Which part of the middle is open on a phone. Closed live calcs still show the strongest four. */
private enum class OpenPart { CALCS, IDEAS, SEEN }

/** "Game 1 · Turn 4", without the game in a single battle. */
internal fun turnTitle(s: TrackerSession): String = (if (s.bestOf3) "Game ${s.gameNumber} · " else "") + "Turn ${s.game.turns.size}"

/** The narrowest window with the battle and its numbers side by side, and the width of the battle's side there. */
private val TWO_PANES_FROM = 1000.dp
private val FIELD_PANE = 640.dp

/** Room to type and to tap: a window lower than this (a phone held sideways) has the log bar beside the battle instead of under it. */
private val LOW_WINDOW = 480.dp

/**
 * The battle: the top line and the log bar stay, only the middle scrolls. [saved]: this game has its result, and [savedBar] takes the log
 * bar's place. Everything it does goes through [calls].
 */
@Composable
internal fun BattlePage(
    data: GameData, st: TrackerState, live: LiveState?, ideas: IdeasState, usage: BestUsagePair?, calls: TrackerCalls, onEnd: () -> Unit, modifier: Modifier = Modifier,
    savedBar: (@Composable () -> Unit)? = null,
) {
    val s = st.session
    // Keyed on the battle: a sheet saved open when Android stopped the app never opens in the next one.
    var sheet by rememberSaveable(s.id) { mutableStateOf<BattleSheet?>(null) }
    var out by remember(s.id) { mutableStateOf<FieldPlace?>(null) }
    var openMon by rememberSaveable(s.id, stateSaver = RefSaver) { mutableStateOf<Ref?>(null) }
    var pair by rememberSaveable(s.id) { mutableStateOf<Int?>(null) }
    var discarding by rememberSaveable(s.id) { mutableStateOf(false) }
    fun switchTo(p: FieldPlace?) { out = p; sheet = BattleSheet.SWITCH }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val low = maxHeight < LOW_WINDOW && maxWidth > maxHeight
        val panes = maxWidth >= TWO_PANES_FROM && !low
        val side = if (panes) 24.dp else screenPadding()
        val tiles: @Composable (Boolean) -> Unit = { labels ->
            FieldTiles(data, st, labels, { openMon = it }, { switchTo(it) })
        }
        val bar: @Composable () -> Unit = {
            if (savedBar != null) savedBar() else LogBar(s.canUndo, side, calls, { switchTo(null) }, { sheet = it })
        }
        Column {
            TopLine(st, side, { sheet = BattleSheet.FIELD }, onEnd)
            if (panes) Row(Modifier.weight(1f)) {
                Column(Modifier.width(FIELD_PANE)) {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = side)) {
                        item { tiles(true); Notes(data, st) }
                        item { SectionLabel("Log", Modifier.padding(top = 4.dp)) { TextLink("Change", { sheet = BattleSheet.LOG }, spoken = "Change the log") } }
                        items(logEntries(s), key = { it.turn * 1_000 + it.index }) { EntryRow(data, st, it, 36.dp, null) }
                    }
                    bar()
                }
                Box(Modifier.fillMaxHeight().width(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = side).padding(bottom = 16.dp)) {
                    var calcs by rememberSaveable { mutableStateOf(true) }
                    var seen by rememberSaveable { mutableStateOf(true) }
                    val ideasOpen = ideas != IdeasState.Closed
                    LaunchedEffect(s.id) { calls.ideas(true) }
                    CalcSection(data, st, live, usage, if (calcs) CalcsShown.ALL else CalcsShown.NONE, grouped = false, { calcs = !calcs }) { pair = it }
                    Spacer(Modifier.height(12.dp))
                    IdeasSection(data, st, ideas, ideasOpen) { calls.ideas(!ideasOpen) }
                    SeenSection(data, st, seen) { seen = !seen }
                }
            } else {
                var open by rememberSaveable(s.id) { mutableStateOf<OpenPart?>(null) }
                fun toggle(p: OpenPart) { open = p.takeIf { it != open }; calls.ideas(open == OpenPart.IDEAS) }
                val middle: @Composable (Modifier) -> Unit = { m ->
                    Column(m.verticalScroll(key(s.gameNumber) { rememberScrollState() }).padding(horizontal = side).padding(bottom = 8.dp)) {
                        tiles(false)
                        Notes(data, st)
                        val shown = when { open == OpenPart.CALCS -> CalcsShown.ALL; open == null && !isLargeText() -> CalcsShown.TOP; else -> CalcsShown.NONE }
                        CalcSection(data, st, live, usage, shown, grouped = true, { toggle(OpenPart.CALCS) }) { pair = it }
                        IdeasSection(data, st, ideas, open == OpenPart.IDEAS) { toggle(OpenPart.IDEAS) }
                        SeenSection(data, st, open == OpenPart.SEEN) { toggle(OpenPart.SEEN) }
                    }
                }
                if (low) Row(Modifier.weight(1f)) { middle(Modifier.weight(1f)); Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { bar() } }
                else { middle(Modifier.weight(1f).fillMaxWidth()); bar() }
            }
        }
    }
    val close = { sheet = null }
    when (sheet) {
        BattleSheet.MOVE -> MoveSheet(data, st, calls::log, close)
        BattleSheet.SWITCH -> SwitchSheet(data, st, out, calls::log, calls::addFoe, { out = null; close() })
        BattleSheet.ITEM -> ItemSheet(data, st, calls::log, close)
        BattleSheet.ABILITY -> AbilitySheet(data, st, calls::log, close)
        BattleSheet.FAINTED -> LogSheetFrame("Who fainted?", close) {
            WhoGrid(data, st, activeRefs(st.read), hp = true) { r ->
                calls.log(LoggedEvent.Hp(r, 0))
                // Somebody can take the place: who comes in is the next thing to log.
                val place = monNow(st, r).position
                if (place != null && benchRefs(st, r.mine).isNotEmpty()) switchTo(FieldPlace(r.mine, place)) else close()
            }
        }
        BattleSheet.STAGES, BattleSheet.STATUS -> LogSheetFrame(if (sheet == BattleSheet.STAGES) "Stat stages" else "Status", close) { WhoGrid(data, st, activeRefs(st.read)) { openMon = it; close() } }
        BattleSheet.MEGA -> MegaSheet(data, st, calls::log, close)
        BattleSheet.FIELD -> FieldSheet(st.read, calls::log, close)
        BattleSheet.LOG -> LogListSheet(data, st, calls, close)
        BattleSheet.PASTE -> PasteSheet(data, { calls.paste(it); close() }, onDismiss = close)
        // The menu closes itself before its row's action runs, so a row can open the next sheet.
        BattleSheet.MORE -> MoreSheet({ sheet = it }, { discarding = true }) { if (sheet == BattleSheet.MORE) close() }
        null -> Unit
    }
    openMon?.let { r -> MonCard(data, st, r, calls) { openMon = null } }
    pair?.let { k -> live?.let { PairSheet(data, it, k / 10, k % 10, calls::openCalc) { pair = null } } }
    if (discarding) ConfirmDialog("End without saving?", "End", { discarding = false; calls.discard() }, { discarding = false }, "This game does not go to the match log.", delete = true, deleteIcon = false)
}

/** 56dp: the game and turn, what is on the field with its turns left, and "End". */
@Composable
private fun TopLine(st: TrackerState, side: Dp, onField: () -> Unit, onEnd: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = side, end = side - 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val read = st.read
    Text(turnTitle(st.session), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title, maxLines = 1, softWrap = false)
    Row(
        Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change the field", onClick = onField).clearAndSetSemantics {
            contentDescription = "Field: ${fieldSummary(read)}"; role = Role.Button; onClick("Change the field") { onField(); true }
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically,
    ) {
        val on = read.field.entries.sortedBy { it.key != FieldKey.WEATHER }
        if (on.isEmpty()) Text("Field", style = MaterialTheme.pokiType.label)
        on.take(FIELD_ICONS).forEach { (k, e) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                fieldIcon(k, e.value)?.let { FieldIcon(it, size = 24.dp, snug = true) }
                Text("${read.turnsLeft(k)}", style = MaterialTheme.pokiType.label)
            }
        }
        if (on.size > FIELD_ICONS) Text("+${on.size - FIELD_ICONS}", style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelGlyph(Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PixelButton("End", onEnd, style = PixelButtonStyle.Secondary, spokenText = "End the game")
}

private const val FIELD_ICONS = 2

/** Everyone out, foes above mine; an empty place asks for a switch. [labels]: "Foes" and "Yours" over them (tablets). */
@Composable
private fun FieldTiles(data: GameData, st: TrackerState, labels: Boolean, onMon: (Ref) -> Unit, onPlace: (FieldPlace) -> Unit) = Column {
    listOf(false to "Foes", true to "Yours").forEachIndexed { i, (mine, label) ->
        if (labels) SectionLabel(label, Modifier.padding(top = if (i == 0) 0.dp else 12.dp)) else if (i > 0) Spacer(Modifier.height(8.dp))
        TileGrid(fieldPlaces(st).filter { it.mine == mine }) { place, m ->
            val at = (if (mine) st.read.mine else st.read.theirs).indexOfFirst { it.position == place.position }
            if (at < 0) ChoiceTile("Empty place", { onPlace(place) }, m, caption = "Log a Switch", height = 108.dp) { EmptySlot(40.dp) }
            else MonTile(data, st, Ref(mine, at), m) { onMon(Ref(mine, at)) }
        }
    }
}

@Composable
private fun MonTile(data: GameData, st: TrackerState, r: Ref, modifier: Modifier, onClick: () -> Unit) {
    val sp = shownSpecies(data, st, r)
    val m = monNow(st, r)
    val hp = hpPercent(m)
    BattleTile(
        sp?.let(::displayName) ?: "?", itemLine(data, st, r) ?: "…", sp?.types?.first() ?: "normal", sp?.spriteId, hp / 100f, "$hp%", onClick, modifier,
        tags = stageTags(m), warnings = if (m.fainted) listOf("Fainted") else listOfNotNull(statusTag(m.status)), shiny = r.mine && st.session.slots[r.index].shiny,
    )
}

/** What makes the guesses or numbers less sure, right under the tiles. */
@Composable
private fun Notes(data: GameData, st: TrackerState) {
    if (st.error) HonestyNote(ENGINE_ERROR)
    st.opp?.forEach { (j, o) -> if (o.misfit) HonestyNote("${name(data, st.session.oppPreview[j])}: $MISFIT_TEXT") }
}

/** A part of the middle that opens and closes: 40dp, its title and a chevron. */
@Composable
private fun PartHead(title: String, open: Boolean, onToggle: () -> Unit, badge: (@Composable () -> Unit)? = null) = Row(
    Modifier.drawnHeight(40.dp).fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onToggle)
        .semantics(mergeDescendants = true) { heading(); stateDescription = if (open) "Open" else "Closed" },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    badge?.invoke()
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

private enum class CalcsShown { NONE, TOP, ALL }

/** Live calcs: the best hit of each Pokémon on each foe. Closed it keeps the strongest four, as long as nothing else is open. */
@Composable
private fun CalcSection(data: GameData, st: TrackerState, live: LiveState?, usage: BestUsagePair?, shown: CalcsShown, grouped: Boolean, onToggle: () -> Unit, onPair: (Int) -> Unit) {
    PartHead("Live calcs", shown == CalcsShown.ALL, onToggle)
    if (shown == CalcsShown.NONE || st.error) return
    if (live?.error == true) { HonestyNote(ENGINE_ERROR); return }
    val ms = live?.matchups ?: return SkeletonRows(count = 4)
    if (ms.isEmpty()) return Text("Nothing to compare: one side has no Pokémon out.", Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.body)
    // Worked out for an earlier log: dimmed until the new numbers arrive. Names always come from the same moment as the numbers.
    val stale = live.session != st.session
    val lines = calcLines(ms)
    @Composable fun Rows(l: List<CalcLine>) = l.forEach { CalcRow(data, live, it, stale) { onPair(it.matchup.mine * 10 + it.matchup.theirs) } }
    Column(Modifier.alpha(if (stale) STALE_ALPHA else 1f)) {
        if (shown == CalcsShown.TOP) Rows(strongest(lines))
        else if (!grouped) Rows(strongest(lines).let { top -> top + (lines - top.toSet()) })
        else listOf(true to "Yours", false to "Theirs").forEachIndexed { i, (mine, label) ->
            SectionLabel(label, Modifier.padding(top = if (i == 0) 0.dp else 8.dp))
            val side = lines.filter { it.mine == mine }.sortedWith(compareBy({ if (mine) it.matchup.mine else it.matchup.theirs }, { if (mine) it.matchup.theirs else it.matchup.mine }))
            if (side.isEmpty()) Text("No damaging move known.", style = MaterialTheme.pokiType.body) else Rows(side)
        }
    }
    if (shown == CalcsShown.ALL) {
        NoUsageNote(usage, st.session.doubles)
        statusWarnings(data, st.session, st.read).forEach { HonestyNote(it) }
        SourceRow(usage, st.session.doubles, data.regulation)
    }
}

private const val STALE_ALPHA = 0.45f

/** The two Pokémon as they look in the live numbers, mine first: Mega forms once they evolved. */
private fun pairForms(data: GameData, live: LiveState, mu: LiveMatchup): Pair<Species?, Species?> {
    val mine = live.view.mine.getOrNull(mu.mine)?.let { myForm(data, it) }
    val theirs = live.view.theirs.getOrNull(mu.theirs)?.let { t -> data.speciesById[if (t.state.mega) t.belief.topGuess().formId else t.speciesId] }
    return mine to theirs
}

/** 40dp: who, the move, on whom, the percent and what it comes to against the HP that is left. */
@Composable
private fun CalcRow(data: GameData, live: LiveState, line: CalcLine, stale: Boolean, onClick: () -> Unit) {
    val (me, foe) = pairForms(data, live, line.matchup)
    val (from, to) = if (line.mine) me to foe else foe to me
    val h = line.hit
    val (word, band) = hitWord(h)
    val t = MaterialTheme.pokiType
    Column {
        Row(
            Modifier.drawnHeight(39.dp).fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open the numbers", onClick = onClick).clearAndSetSemantics {
                contentDescription = (if (stale) "$UPDATING. " else "") + "${from?.name ?: "?"}, ${moveName(data, h.moveId)} on ${to?.name ?: "?"}: ${rangeText(h)}, $word" + if (h.charges) ", charges first" else ""
                role = Role.Button; onClick("Open the numbers") { onClick(); true }
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(from?.spriteId, from?.types?.first() ?: "normal", 24.dp, contentDescription = null, peekable = false, tapRetries = false)
            Text(moveName(data, h.moveId), Modifier.weight(1f), style = t.body, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            SpriteSlot(to?.spriteId, to?.types?.first() ?: "normal", 24.dp, contentDescription = null, peekable = false, tapRetries = false)
            Text(rangeText(h), Modifier.widthIn(min = 68.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            KoWord(word, band, Modifier.widthIn(min = 60.dp), dense = true)
        }
        PixelDivider()
    }
}

/** "Turn ideas": at most three, each with its reason. A tap on one shows the rest of what is known about it. */
@Composable
private fun IdeasSection(data: GameData, st: TrackerState, ideas: IdeasState, open: Boolean, onToggle: () -> Unit) {
    var how by rememberSaveable { mutableStateOf(false) }
    PartHead("Turn ideas", open, onToggle, if (open) ({ StatusBadge("Ideas", StatusTone.WARN) }) else null)
    if (how) PixelBottomSheet({ how = false }, title = "How turn ideas work") { Text(ADVISOR_NOTE, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), style = MaterialTheme.pokiType.body) }
    if (!open) return
    // Ideas for an earlier log are hidden, never shown as advice for this turn.
    val now = (ideas as? IdeasState.Ready)?.takeIf { it.live.session == st.session }
    when {
        ideas == IdeasState.Failed -> HonestyNote("Turn ideas are unavailable right now.")
        now == null -> SkeletonRows(count = 3)
        now.ideas.isEmpty() -> Text("No ideas: none of yours is out.", style = MaterialTheme.pokiType.body)
        else -> now.ideas.take(3).forEach { IdeaRow(data, now.live, it) }
    }
    TextLink("How turn ideas work", { how = true }, atEnd = false)
}

/** "Earthquake", "Hurricane on Sneasler", "Switch Garchomp out for Archaludon". */
internal fun actionText(data: GameData, live: LiveState, a: Action): String {
    val s = live.session
    fun mine(i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
    return when (a) {
        is Action.UseMove -> moveName(data, a.moveId) + (a.target?.let { live.theirsAt.getOrNull(it) }?.let { " on ${name(data, s.oppPreview[it])}" } ?: "")
        is Action.Switch -> "Switch ${mine(live.mineAt.getOrNull(a.user))} out for ${mine(live.bench.getOrNull(a.benchIndex))}"
    }
}

@Composable
private fun IdeaRow(data: GameData, live: LiveState, idea: TurnIdea) {
    var open by rememberSaveable(idea.actions.toString()) { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val users = idea.actions.mapNotNull { live.mineAt.getOrNull(it.user) }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 51.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide details" else "Show details") { open = !open }.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                users.forEach { i ->
                    val slot = live.session.slots[i]
                    val sp = slot.speciesId?.let(data.speciesById::get)
                    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 32.dp, shiny = slot.shiny, contentDescription = sp?.let(::displayName), peekable = false, tapRetries = false)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(idea.actions.joinToString(" · ") { actionText(data, live, it) }, style = t.cardTitle)
                idea.reasons.firstOrNull()?.let { Text(it.text, style = t.caption, color = soft) }
            }
        }
        if (open) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ReasonList(idea.reasons.drop(1), max = 3)
            Text("${idea.risk.label} · One of yours faints first: ${pct(idea.lossChance)}", style = t.caption, color = soft)
        }
        PixelDivider()
    }
}

/** "Seen in game 1": what theirs showed in the games before. Facts, so there is no percent. Not drawn in the first game. */
@Composable
private fun SeenSection(data: GameData, st: TrackerState, open: Boolean, onToggle: () -> Unit) {
    val past = st.read.history
    if (past.isEmpty()) return
    PartHead(seenTitle(past.size), open, onToggle)
    if (open) SeenRows(data, st)
}

internal fun seenTitle(games: Int): String = if (games == 1) "Seen in game 1" else "Seen in games 1 and 2"

/** Each Pokémon they brought, with the moves and item it showed. */
@Composable
internal fun SeenRows(data: GameData, st: TrackerState) = st.read.history.flatMap { it.oppLeads + it.oppBrought }.distinct().forEach { j ->
    val f = st.read.facts[j]
    val moves = f.moves.joinToString(", ") { moveName(data, it) }.ifEmpty { "No move seen" }
    val item = if (!f.itemKnown) "Not seen" else if (f.item == null) "No item" else guessItemName(data, f.item)
    val speed = observedSpeed(st.read, j, st.opp?.get(j)?.speedBase)?.let { "Speed ${speedRangeText(it)}" }
    val sp = st.session.oppPreview[j]?.let { previewSpecies(data, it, null, f) }
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 39.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 28.dp, contentDescription = sp?.let(::displayName))
            Column(Modifier.weight(1f)) {
                Text(moves, style = MaterialTheme.pokiType.label)
                Text(listOfNotNull(item, f.ability?.let { abilityName(data, it) }, speed).joinToString(" · "), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PixelDivider()
    }
}

/** Fixed under the battle: what to log, then Undo and the gold Next turn. It never scrolls. */
@Composable
private fun LogBar(canUndo: Boolean, side: Dp, calls: TrackerCalls, onSwitch: () -> Unit, onOpen: (BattleSheet) -> Unit) = Column(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).bottomBarRoom(),
) {
    PixelDivider(color = MaterialTheme.colorScheme.outline)
    Column(Modifier.padding(start = side, end = side, top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogButton("Move", { onOpen(BattleSheet.MOVE) }, Modifier.weight(1f)) { LogMark { PixelGlyph(Glyphs.sword) } }
            LogButton("Switch", onSwitch, Modifier.weight(1f)) { LogMark { PixelImage(TrackerIcons.switch, 16.dp, null) } }
            LogButton("Item", { onOpen(BattleSheet.ITEM) }, Modifier.weight(1f)) { LogMark { PixelGlyph(Glyphs.gem) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogButton("Ability", { onOpen(BattleSheet.ABILITY) }, Modifier.weight(1f)) { LogMark { PixelImage(TrackerIcons.ability, 16.dp, null) } }
            LogButton("Fainted", { onOpen(BattleSheet.FAINTED) }, Modifier.weight(1f)) { LogMark { PixelGlyph(Glyphs.cross) } }
            LogButton("More", { onOpen(BattleSheet.MORE) }, Modifier.weight(1f)) { LogMark { PixelGlyph(Glyphs.dots) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Undo", calls::undo, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = canUndo, spokenText = "Undo the last log")
            PixelButton("Next turn", calls::nextTurn, Modifier.weight(2f))
        }
    }
}

/** A log button's picture in the middle of its 18dp column. */
@Composable
private fun LogMark(picture: @Composable () -> Unit) = Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) { picture() }

/** Both ways in full, against the HP that is left, who moves first, and the way into the calculator. */
@Composable
private fun PairSheet(data: GameData, live: LiveState, mine: Int, theirs: Int, onOpenCalc: (CalcInputs) -> Unit, onDismiss: () -> Unit) {
    val mu = live.matchups?.firstOrNull { it.mine == mine && it.theirs == theirs } ?: return
    val (me, foe) = pairForms(data, live, mu)
    val read by produceState<Result<PairNumbers?>?>(null, live.view, mine, theirs) { value = withContext(Dispatchers.Default) { runCatching { pairNumbers(data, live.view, mine, theirs) } } }
    val n = read?.getOrNull()
    val myHp = live.view.mine[mine]?.let { (it.hp * 100.0 / it.maxHp).roundToInt() } ?: 100
    val foeHp = live.view.theirs[theirs]?.hpPercent?.roundToInt() ?: 100
    val names = (me?.let(::displayName) ?: "?") to (foe?.let(::displayName) ?: "?")
    PixelBottomSheet(onDismiss, title = "${names.first} and ${names.second}") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            if (read != null && n == null) Text("These numbers couldn't be worked out.", Modifier.padding(vertical = 12.dp), style = MaterialTheme.pokiType.body)
            else {
                PairSide(data, me, foe, names.first, foeHp, n?.mine)
                PairSide(data, foe, me, names.second, myHp, n?.theirs)
            }
            n?.let { FirstLine(data, names, mu, it) }
            Text("The likeliest set of the foe, one use of each move. Misses and healing are left out.", Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PixelButton("Open in Calc", { n?.let { onDismiss(); onOpenCalc(it.calc) } }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, enabled = n != null)
        }
    }
}

/** One side's moves on the other: [hits] null while they are worked out. [hpLeft]: the target's HP, in percent. */
@Composable
private fun PairSide(data: GameData, from: Species?, to: Species?, who: String, hpLeft: Int, hits: List<LiveHit>?) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(from?.spriteId, from?.types?.first() ?: "normal", 32.dp, contentDescription = null)
        PixelGlyph(Glyphs.arrowRight)
        SpriteSlot(to?.spriteId, to?.types?.first() ?: "normal", 32.dp, contentDescription = null)
        Text(who, Modifier.weight(1f), style = t.label)
        Text("$hpLeft% HP left", style = t.caption, color = soft)
    }
    if (hits == null) return SkeletonRows(count = 4, sprite = false)
    if (hits.isEmpty()) return Text("No damaging move known.", Modifier.heightIn(min = 36.dp), style = t.body)
    hits.forEach { h ->
        var open by rememberSaveable(who, h.moveId) { mutableStateOf(false) }
        val (word, band) = hitWord(h)
        Row(
            Modifier.drawnHeight(35.dp).fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide details" else "Show details") { open = !open },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            data.movesById[h.moveId]?.let { TypeIcon(it.type) }
            Text(moveName(data, h.moveId), Modifier.weight(1f), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(rangeText(h), style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            KoWord(word, band, Modifier.widthIn(min = 60.dp), dense = true)
        }
        if (open) Text(
            listOfNotNull(
                "Hits ${pct(h.accuracy)}", "KO chance ${koWords(h)}", "over their likely sets ${h.min.roundToInt()}–${h.max.roundToInt()}%", "charges first".takeIf { h.charges },
            ).joinToString(" · "),
            Modifier.padding(bottom = 6.dp), style = t.caption, color = soft,
        )
        PixelDivider()
    }
}

/** "Garchomp moves first" and both Speeds; "probably" while their sets disagree. A move that jumps ahead of a faster foe is named. */
@Composable
private fun FirstLine(data: GameData, names: Pair<String, String>, mu: LiveMatchup, n: PairNumbers) {
    val (text, mine) = firstText(names, mu.theyFirstChance)
    val speeds = if (mine != false) n.mySpeed to n.theirSpeed else n.theirSpeed to n.mySpeed
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusMark(when (mine) { true -> StatusTone.GOOD; false -> StatusTone.BAD; null -> StatusTone.WARN })
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        Text("${speeds.first} to ${speeds.second}", style = MaterialTheme.pokiType.numberDense)
    }
}

/** The words, and whether it is mine that moves first (null: nobody knows). */
internal fun firstText(names: Pair<String, String>, theyFirst: Double): Pair<String, Boolean?> {
    val mine = 1 - theyFirst
    if (pct(mine) == "50%") return "Either can move first" to null
    val first = mine > 0.5
    val sure = maxOf(mine, theyFirst) >= 0.95
    return "${if (first) names.first else names.second} ${if (sure) "moves" else "probably moves"} first" to first
}
