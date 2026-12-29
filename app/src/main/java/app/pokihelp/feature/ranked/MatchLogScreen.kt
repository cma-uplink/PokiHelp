package app.pokihelp.feature.ranked

import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Stable
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.mayShowPageBeside
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Gates the match log, match stats and season goals (P8) and their entry points. */
const val RANKED_READY = true

const val OPP_NAME_MAX = 40
const val MATCH_NOTE_MAX = 500
const val RATING_DIGITS = 5

fun formatWord(f: BattleFormat) = if (f == BattleFormat.DOUBLES) "Doubles" else "Singles"
/** Champions brings 4 of 6 in Doubles and 3 in Singles; leads are 2 and 1. */
fun broughtCap(f: BattleFormat) = if (f == BattleFormat.DOUBLES) 4 else 3
fun leadCap(f: BattleFormat) = if (f == BattleFormat.DOUBLES) 2 else 1

/** Adds [id] when there is room, removes it when present; a full list is left alone. */
fun toggleCapped(list: List<String>, id: String, cap: Int): List<String> = when {
    id in list -> list - id
    list.size < cap -> list + id
    else -> list
}

/**
 * The record to save. Same team as before: its name, hash and version at the time stay (a deleted team keeps them too). Another
 * team: today's name and the hash and version of its slots now. No team: none of them.
 */
fun withTeam(draft: MatchRecord, original: MatchRecord?, team: Team?): MatchRecord = when {
    draft.teamId == null -> draft.copy(teamName = "", teamHash = "", versionKey = "", fixedVersion = "")
    original != null && draft.teamId == original.teamId -> draft.copy(teamName = original.teamName, teamHash = original.teamHash, versionKey = original.versionKey, fixedVersion = original.fixedVersion)
    team != null -> draft.copy(teamName = team.name, teamHash = teamHash(team.slots), versionKey = versionKey(team.slots), fixedVersion = "")
    else -> draft
}

/** Leaving would lose something: the draft is no longer what the page opened with ([start]). */
fun unsavedMatchEdit(draft: MatchRecord?, start: MatchRecord?): Boolean = draft != null && start != null && draft != start

/** Brought chip: unticking one also takes it out of the leads (a lead is always brought). */
fun pickBrought(brought: List<String>, leads: List<String>, id: String, cap: Int): Pair<List<String>, List<String>> {
    val b = toggleCapped(brought, id, cap)
    return b to leads.filter { it in b }
}

/** Lead chip: a lead is always brought, so picking one adds it to brought when there is room; refused when brought is full without it. */
fun pickLead(brought: List<String>, leads: List<String>, id: String, broughtCap: Int, leadCap: Int): Pair<List<String>, List<String>> = when {
    id in leads -> brought to leads - id
    leads.size >= leadCap -> brought to leads
    id in brought -> brought to leads + id
    brought.size < broughtCap -> brought + id to leads + id
    else -> brought to leads
}

/** Keeps the lists inside [f]'s caps, leads inside brought. */
fun MatchRecord.fitFormat(f: BattleFormat): MatchRecord {
    val mine = myBrought.take(broughtCap(f))
    val theirs = oppBrought.take(broughtCap(f))
    return copy(
        format = f, myBrought = mine, oppBrought = theirs,
        myLeads = myLeads.filter { it in mine }.take(leadCap(f)), oppLeads = oppLeads.filter { it in theirs }.take(leadCap(f)),
    )
}

/** A rating of 0 (or "00000") is not a rating. */
fun parseRating(text: String): Int? = text.filter(Char::isDigit).take(RATING_DIGITS).toIntOrNull()?.takeIf { it > 0 }

enum class CapOutcome { FITS, DROPS_OLDEST, TOO_OLD }

/**
 * Undo of deleting a match (item 32): [rec] goes back at [index] in the stored list (clamped), unless a match with its id is there
 * already (Undo tapped twice, or saved again since), so it never shows twice.
 */
fun restoredMatches(list: List<MatchRecord>, rec: MatchRecord, index: Int): List<MatchRecord> =
    if (list.any { it.id == rec.id }) list else list.toMutableList().apply { add(index.coerceIn(0, size), rec) }

/** What saving [rec] does to a full log, worked out as MatchLogStore.update does it: newest first, room = cap less unreadable. */
fun capOutcome(readable: List<MatchRecord>, unreadable: Int, rec: MatchRecord, cap: Int = MAX_MATCHES): CapOutcome {
    val changed = (readable.filter { it.id != rec.id } + rec).sortedByDescending { it.at }
    val dropped = changed.drop((cap - unreadable).coerceAtLeast(0))
    return when {
        dropped.isEmpty() -> CapOutcome.FITS
        dropped.any { it.id == rec.id } -> CapOutcome.TOO_OLD
        else -> CapOutcome.DROPS_OLDEST
    }
}

/** The log warns from here on that the oldest matches will go. */
const val NEAR_CAP = 2_900
private val CAP_TEXT = String.format(Locale.US, "%,d", MAX_MATCHES)
val FULL_DROPS_OLDEST = "The log keeps $CAP_TEXT matches. Saving this one removes your oldest match."
val FULL_TOO_OLD = "The log is full ($CAP_TEXT matches) and this match is older than all of them, so it can't be kept. Delete old matches to make room."
fun nearCapText(total: Int) = String.format(Locale.US, "%,d of %,d matches. When the log is full, saving removes the oldest.", total, MAX_MATCHES)

/** Takes the match [id] out of the log; gives it back with the place it had, for Undo. Null when nothing was saved or it was gone. */
suspend fun MatchLogStore.remove(id: String): Pair<MatchRecord, Int>? {
    var removed: Pair<MatchRecord, Int>? = null
    // The write finishes even if the screen goes away.
    val ok = withContext(NonCancellable) {
        update { list ->
            val at = list.indexOfFirst { it.id == id }
            if (at >= 0) removed = list[at] to at
            list.filter { it.id != id }
        }
    }
    return removed.takeIf { ok }
}

/** "20 matches · 12-8 · 60.0%"; [short] leaves the word "matches" out, for large text. */
internal fun summaryText(w: WinLoss, short: Boolean): String =
    headerText(w).let { if (short) it.replaceFirst(Regex(" match(es)?"), "") else it }

/** Guards an unsaved edit beside the log: what would close it waits in [waiting] until the user said so. */
@Stable
internal class PaneGuard {
    /** The page beside the log holds changes that are not saved; that page keeps this up to date. */
    var unsaved by mutableStateOf(false)
    var waiting by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** Does [action] at once when nothing is lost by it, else asks first. */
    fun leave(action: () -> Unit) { if (unsaved) waiting = action else action() }
    fun discard() { val go = waiting; waiting = null; unsaved = false; go?.invoke() }
    fun keep() { waiting = null }
}

/** Beside the log on a wide window: its list is this wide. */
private val LOG_PANE = 480.dp
private const val PANE_STATS = "stats"
private const val PANE_SEASONS = "seasons"

/**
 * Route MATCHES. On a wide window the log stays at the left; its stats, a tapped match and the season goals open beside it.
 * [onDeleted] gets a deleted match and its place: the shell offers Undo on its snackbar, which outlives this screen.
 */
@Composable
fun MatchLogScreen(
    data: GameData, teamId: String?, onOpenMatch: (String) -> Unit, onOpenStats: (String?) -> Unit, onOpenSeasons: () -> Unit, onTrack: () -> Unit,
    onOpenTeam: (String) -> Unit = {}, onOpenPokemon: (String) -> Unit = {}, onDeleted: (MatchRecord, Int) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var team by rememberSaveable { mutableStateOf(teamId) }
    var allFormats by rememberSaveable { mutableStateOf(false) }
    var fixing by rememberSaveable { mutableStateOf<String?>(null) }
    var pane by rememberSaveable { mutableStateOf(PANE_STATS) }
    val guard = remember { PaneGuard() }
    val today = rememberToday()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val s = state
        val f = format
        if (s == null || f == null) { Column { PageBar("Match log"); SkeletonPage(Modifier.padding(screenPadding()), sprite = false) }; return@BoxWithConstraints }
        val two = mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current) && maxWidth >= LOG_PANE + 360.dp && s.matches.isNotEmpty()
        val teams = teamsState?.teams.orEmpty()
        val saved = remember(teams) { teams.associate { it.id to it.name } }
        // Null for the first moment only; after a change the last ones stay until the new ones are there.
        val extras by produceState<LogExtras?>(null, data, s.matches, saved) { value = withContext(Dispatchers.Default) { logExtras(data, s.matches, saved.keys) } }
        val x = extras
        if (x == null) { Column { PageBar("Match log"); SkeletonPage(Modifier.padding(screenPadding()), sprite = false) }; return@BoxWithConstraints }
        fun show(page: String) { if (page != pane) guard.leave { pane = page } }
        val list: @Composable (Dp) -> Unit = { start ->
            MatchLogContent(
                data, s, f, team, allFormats, today, ZoneId.systemDefault(), saved,
                onTeam = { team = it }, onAllFormats = { allFormats = it }, onOpenMatch = { if (two) show(it) else onOpenMatch(it) }, onAdd = { if (two) show("new") else onOpenMatch("new") },
                onStats = { if (two) show(PANE_STATS) else onOpenStats(team) }, onSeasons = { if (two) show(PANE_SEASONS) else onOpenSeasons() }, onTrack = onTrack.takeIf { TRACKER_READY },
                onStartFresh = container.matches::startFresh, onFix = { fixing = it.id }, startPadding = start, extras = x,
                onDelete = { m ->
                    scope.launch {
                        val gone = container.matches.remove(m.id)
                        if (gone == null) snackbar.showResult("Couldn't delete the match. Try again.", ResultKind.Failure)
                        else {
                            // Its open page goes with it: saving that would bring the match back. Undo does that.
                            if (pane == m.id) { guard.keep(); guard.unsaved = false; pane = PANE_STATS }
                            onDeleted(gone.first, gone.second)
                        }
                    }
                },
            )
        }
        if (!two) list(screenPadding()) else MatchLogPanes({ list(24.dp) }) {
            // Only the stats follow the team filter; an open match or the goals stay as they are.
            key(pane, team.takeIf { pane == PANE_STATS }) {
                when (pane) {
                    PANE_STATS -> MatchStatsScreen(data, team, onOpenPokemon)
                    PANE_SEASONS -> SeasonsScreen(onOpenMatches = null)
                    else -> MatchEditScreen(data, pane, onDone = { pane = PANE_STATS }, onDeleted = onDeleted, onUnsaved = { guard.unsaved = it })
                }
            }
        }
        if (guard.waiting != null) DiscardDialog(guard::discard, guard::keep)
        val lost = s.matches.firstOrNull { it.id == fixing }
        val lostTeam = lost?.let { m -> teams.firstOrNull { it.id == m.teamId } }
        if (lost != null && lostTeam != null) AfterLossSheet(
            data, lost, s.matches, lostTeam, onOpenTeam = { fixing = null; onOpenTeam(lostTeam.id) }, onDismiss = { fixing = null },
            onResult = { text, undo ->
                fixing = null
                scope.launch {
                    if (undo == null) snackbar.showResult(text, ResultKind.Failure)
                    else if (snackbar.showResult(text, ResultKind.Success, "Undo") == SnackbarResult.ActionPerformed && !undo()) snackbar.showResult(CHANGE_FAILED, ResultKind.Failure)
                }
            },
        )
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** The log and, beside it, the page it opened. */
@Composable
internal fun MatchLogPanes(list: @Composable () -> Unit, page: @Composable () -> Unit) = Row(Modifier.fillMaxSize()) {
    Box(Modifier.width(LOG_PANE).fillMaxHeight()) { list() }
    PixelVerticalDivider()
    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { CompositionLocalProvider(LocalPageBeside provides true) { page() } }
}

@Composable
fun MatchLogContent(
    data: GameData, state: MatchLogState, format: BattleFormat, team: String?, allFormats: Boolean, today: LocalDate, zone: ZoneId,
    savedNames: Map<String, String>, onTeam: (String?) -> Unit, onAllFormats: (Boolean) -> Unit, onOpenMatch: (String) -> Unit, onAdd: () -> Unit,
    onStats: () -> Unit, onSeasons: () -> Unit, onTrack: (() -> Unit)?, modifier: Modifier = Modifier,
    onStartFresh: suspend () -> Boolean = { false }, onFix: (MatchRecord) -> Unit = {}, onDelete: (MatchRecord) -> Unit = {}, startPadding: Dp = screenPadding(),
    /** The screen works these out off the main thread; a preview or a test does it here. */
    extras: LogExtras = remember(state.matches, savedNames) { logExtras(data, state.matches, savedNames.keys) },
) {
    val inFormat = remember(state.matches, format, allFormats) { inFormat(state.matches, format.takeUnless { allFormats }) }
    val chips = remember(inFormat, team, savedNames) { teamChipKeys(byTeam(inFormat), team).map { k -> k to teamNameOf(state.matches, k, savedNames[k]) } }
    val shown = remember(inFormat, team) { (if (team == null) inFormat else inFormat.filter { it.teamId.orEmpty() == team }).distinctBy { it.id } }
    val record = remember(shown) { winLoss(shown) }
    val days = remember(shown, zone) { byDay(shown, zone) }
    val total = state.matches.size + state.unreadable
    val none = state.matches.isEmpty() && !state.error
    val itemMotion = rememberItemMotion() // a deleted match steps out, and back in on Undo
    Column(modifier.fillMaxSize()) {
        PageBar("Match log")
        LazyColumn(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = startPadding, end = screenPadding(), top = 4.dp, bottom = 16.dp),
        ) {
            if (state.unreadable > 0 || state.error || total >= NEAR_CAP) item(key = "notes") {
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (total >= NEAR_CAP) StatusBadge(nearCapText(total), StatusTone.WARN)
                    if (state.error) StatusBadge("Couldn't read the log. Nothing was changed.", StatusTone.BAD)
                    if (state.error) StartFreshButton("match log", "your logged matches", onStartFresh)
                    if (state.unreadable > 0) StatusBadge("${state.unreadable} unreadable, kept as they are", PixelIcons.info, StatusTone.NEUTRAL)
                }
            }
            if (none) item(key = "none") {
                EmptyState(BittoPose.Idle, NO_MATCHES_TITLE, NO_MATCHES_BODY, Modifier.padding(vertical = 8.dp)) {
                    Column(Modifier.width(200.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Add match", onAdd, Modifier.fillMaxWidth(), icon = appIconVector(IconMeaning.Add, onGold = true))
                        if (onTrack != null) PixelButton("Track battle", onTrack, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
                    }
                }
            } else item(key = "head") {
                Summary(record, chips, team, allFormats, format, onTeam, onAllFormats)
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Add match", onAdd, Modifier.weight(1f), icon = appIconVector(IconMeaning.Add, onGold = true), shorter = listOf("Add"))
                        PixelButton("Stats", onStats, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Season goals", onSeasons, Modifier.weight(1f), style = PixelButtonStyle.Secondary, shorter = listOf("Goals"))
                        if (onTrack != null) PixelButton("Track battle", onTrack, Modifier.weight(1f), style = PixelButtonStyle.Secondary, shorter = listOf("Track"))
                    }
                }
            }
            if (!none && shown.isEmpty() && !state.error) item(key = "empty") { EmptyState(BittoPose.NoResults, "No matches here", "Choose another team or format") }
            days.forEachIndexed { i, (day, played) ->
                item(key = "day $day") { SectionLabel(dayHeading(day, today), Modifier.padding(top = if (i == 0) 6.dp else 14.dp, bottom = 2.dp)) }
                items(played, key = { it.id }) { m ->
                    DeletableRow({ onDelete(m) }, Modifier.animateItem(itemMotion.fadeIn, itemMotion.placement, itemMotion.fadeOut)) {
                        MatchRow(data, m, extras.changes[m.id], { onOpenMatch(m.id) }, { onDelete(m) }, if (m.id in extras.fixable) ({ onFix(m) }) else null)
                    }
                }
            }
        }
    }
}

/** The record of what is shown, and the team filter at its end. The filter's list also holds "All formats". */
@Composable
private fun Summary(
    record: WinLoss, chips: List<Pair<String, String>>, team: String?, allFormats: Boolean, format: BattleFormat, onTeam: (String?) -> Unit, onAllFormats: (Boolean) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            summaryText(record, isLargeText()), Modifier.weight(1f).semantics { contentDescription = headerText(record) }, style = MaterialTheme.pokiType.cardTitle,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (team != null || allFormats) TextLink("Clear", { onTeam(null); onAllFormats(false) }, Modifier.padding(end = 8.dp), spoken = "Clear the filter")
        PixelFilterChip(
            "Team", team != null || allFormats, { open = true }, opensList = true, role = Role.Button,
            spoken = "Team: ${chips.firstOrNull { it.first == team }?.second ?: "All teams"}, ${if (allFormats) "all formats" else formatWord(format)}",
        )
    }
    if (open) ActionSheet("Team", buildList {
        add(choiceAction("All teams", team == null) { onTeam(null) })
        chips.forEach { (k, n) -> add(choiceAction(teamLabel(n), k == team) { onTeam(k) }) }
        add(choiceAction("${formatWord(format)} only", !allFormats) { onAllFormats(false) }.apart())
        add(choiceAction("All formats", allFormats) { onAllFormats(true) })
    }) { open = false }
}

/** A row that a swipe to either side deletes. The match comes back in its place on Undo, so the row always settles again. */
@Composable
private fun DeletableRow(onDelete: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipe.currentValue) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) { onDelete(); swipe.snapTo(SwipeToDismissBoxValue.Settled) }
    }
    SwipeToDismissBox(swipe, backgroundContent = {
        if (swipe.dismissDirection != SwipeToDismissBoxValue.Settled) Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End,
        ) { PixelGlyph(Glyphs.trash, tint = MaterialTheme.colorScheme.onErrorContainer) }
    }, modifier) { Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() } }
}

@Composable
fun ResultTag(r: MatchResult) = when (r) {
    MatchResult.WIN -> StatusBadge(r.label, StatusTone.GOOD)
    MatchResult.LOSS -> StatusBadge(r.label, StatusTone.BAD)
    MatchResult.TIE -> StatusBadge(r.label, Glyphs.minus.icon, StatusTone.NEUTRAL)
}

/** The team a match was played with, as its row names it. */
internal fun matchTeamName(m: MatchRecord): String = if (m.teamName.isBlank() && m.teamId == null) "No team" else teamLabel(m.teamName)

/** "+14" or "−15". */
internal fun signed(n: Int): String = if (n < 0) "\u2212${-n}" else "+$n"

/** The whole row for TalkBack: result, team, rating, their six and both leads. */
internal fun matchSpoken(data: GameData, m: MatchRecord, change: Int?): String {
    fun names(ids: List<String>) = ids.joinToString(", ") { displayName(data, it) }
    return listOfNotNull(
        m.result.label, matchTeamName(m), m.rating?.let { "rating $it" + if (change != null) ", ${signed(change)}" else "" },
        m.oppPreview.ifEmpty { null }?.let { "against ${names(it)}" }, m.myLeads.ifEmpty { null }?.let { "you led ${names(it)}" }, m.oppLeads.ifEmpty { null }?.let { "they led ${names(it)}" },
    ).joinToString(". ")
}

/** Before the leads: whose they are, when only theirs were noted. */
internal fun leadsLabel(m: MatchRecord) = if (m.myLeads.isEmpty()) "They led" else "Leads"

@Composable
private fun MatchRow(data: GameData, m: MatchRecord, change: Int?, onClick: () -> Unit, onDelete: () -> Unit, onFix: (() -> Unit)?) = Column {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    @Composable
    fun Mon(id: String, size: Dp) {
        val sp = data.speciesById[id]
        SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", size, contentDescription = null, peekable = false, tapRetries = false)
    }
    Column(
        Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClick = onClick).longPressAction("Delete", onDelete)
            .semantics(mergeDescendants = true) { contentDescription = matchSpoken(data, m, change); customActions = listOf(CustomAccessibilityAction("Delete") { onDelete(); true }) }
            .padding(top = 10.dp, bottom = if (onFix != null) 4.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ResultTag(m.result)
            Text(matchTeamName(m), Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            m.rating?.let { Text("$it", style = t.numberDense, fontWeight = FontWeight.SemiBold) }
            if (m.rating != null) Box(Modifier.widthIn(min = 44.dp), contentAlignment = Alignment.CenterEnd) { change?.let { ChangeNumber(signed(it), if (it == 0) null else it > 0) } }
        }
        if (m.oppPreview.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { m.oppPreview.forEach { Mon(it, 28.dp) } }
        if (m.myLeads.isNotEmpty() || m.oppLeads.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(leadsLabel(m), Modifier.padding(end = 4.dp), style = t.caption, color = c.onSurfaceVariant)
            m.myLeads.forEach { Mon(it, 20.dp) }
            if (m.myLeads.isNotEmpty() && m.oppLeads.isNotEmpty()) Text("against", Modifier.padding(horizontal = 4.dp), style = t.caption, color = c.onSurfaceVariant)
            m.oppLeads.forEach { Mon(it, 20.dp) }
        }
    }
    if (onFix != null) Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onFix).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(AFTER_LOSS, Modifier.weight(1f), style = t.label, color = c.primary)
        PixelGlyph(Glyphs.chevronRight, tint = c.onSurfaceVariant)
    }
    PixelDivider()
}

private val previewMatches = listOf(
    MatchRecord("a", 1_765_549_920_000, BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp", "incineroar", "rotomwash"),
        myLeads = listOf("pelipper"), oppLeads = listOf("garchomp", "incineroar"), rating = 1540),
    MatchRecord("b", 1_765_540_000_000, BattleFormat.DOUBLES, MatchResult.LOSS, oppPreview = listOf("charizard")),
)

@Composable private fun LogSample() = MatchLogContent(
    previewDetailData, MatchLogState(previewMatches), BattleFormat.DOUBLES, null, false, LocalDate.parse("2025-12-12"), ZoneId.of("UTC"), emptyMap(), {}, {}, {}, {}, {}, {}, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 800) @Composable private fun MatchLogLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LogSample() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MatchLogDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LogSample() } }
