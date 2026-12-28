package app.pokihelp.feature.ranked

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.TeamChoiceRow
import androidx.compose.ui.text.style.TextOverflow
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.BottomActionBar
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.canFixLoss
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.history.rememberTimeLabel
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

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
 * The record to save. Same team as before: its name and hash at the time stay (a deleted team keeps them too). Another
 * team: today's name and the hash of its slots now. No team: neither.
 */
fun withTeam(draft: MatchRecord, original: MatchRecord?, team: Team?): MatchRecord = when {
    draft.teamId == null -> draft.copy(teamName = "", teamHash = "")
    original != null && draft.teamId == original.teamId -> draft.copy(teamName = original.teamName, teamHash = original.teamHash)
    team != null -> draft.copy(teamName = team.name, teamHash = teamHash(team.slots))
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

/** What saving [rec] does to a full log, worked out as MatchLogStore.update does it: newest first, room = cap less unreadable. */
/**
 * Undo of deleting a match (item 32): [rec] goes back at [index] in the stored list (clamped), unless a match with its id is there
 * already (Undo tapped twice, or saved again since), so it never shows twice.
 */
fun restoredMatches(list: List<MatchRecord>, rec: MatchRecord, index: Int): List<MatchRecord> =
    if (list.any { it.id == rec.id }) list else list.toMutableList().apply { add(index.coerceIn(0, size), rec) }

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

private val LogHelp = HelpTopic(
    "Match log",
    listOf("Log each battle after you play it.", "Tap a match to change or delete it.", "Stats and season goals read this log. It stays on this phone and in backups you make."),
    "Win with Rain vs Garchomp and Rotom-Wash: both count it in Their Pokémon.",
)

private fun names(data: GameData, ids: List<String>) = ids.joinToString(", ") { displayName(data, it) }

/** P8, route MATCHES. */
@Composable
fun MatchLogScreen(
    data: GameData, teamId: String?, onOpenMatch: (String) -> Unit, onOpenStats: (String?) -> Unit, onOpenSeasons: () -> Unit, onTrack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    var team by rememberSaveable { mutableStateOf(teamId) }
    var allFormats by rememberSaveable { mutableStateOf(false) }
    val s = state
    val f = format
    if (s == null || f == null) { SkeletonPage(Modifier.padding(screenPadding()), sprite = false); return }
    val saved = remember(teamsState) { teamsState?.teams.orEmpty().associate { it.id to it.name } }
    MatchLogContent(
        data, s, f, team, allFormats, rememberTimeLabel(), saved,
        onTeam = { team = it }, onAllFormats = { allFormats = it }, onOpenMatch = onOpenMatch, onAdd = { onOpenMatch("new") },
        onStats = { onOpenStats(team) }, onSeasons = onOpenSeasons, onTrack = onTrack.takeIf { TRACKER_READY }, onStartFresh = container.matches::startFresh,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchLogContent(
    data: GameData, state: MatchLogState, format: BattleFormat, team: String?, allFormats: Boolean, time: (Long) -> String,
    savedNames: Map<String, String>, onTeam: (String?) -> Unit, onAllFormats: (Boolean) -> Unit, onOpenMatch: (String) -> Unit, onAdd: () -> Unit,
    onStats: () -> Unit, onSeasons: () -> Unit, onTrack: (() -> Unit)?, modifier: Modifier = Modifier,
    onStartFresh: suspend () -> Boolean = { false },
) {
    val inFormat = remember(state.matches, format, allFormats) { inFormat(state.matches, format.takeUnless { allFormats }) }
    val chips = remember(inFormat, team, savedNames) {
        teamChipKeys(byTeam(inFormat), team).map { k -> k to breakAfterHyphen(teamNameOf(state.matches, k, savedNames[k])) }
    }
    val shown = remember(inFormat, team) { (if (team == null) inFormat else inFormat.filter { it.teamId.orEmpty() == team }).distinctBy { it.id } }
    val header = remember(shown) { headerText(winLoss(shown)) }
    val total = state.matches.size + state.unreadable
    HelpInTopBar(LogHelp)
    val itemMotion = rememberItemMotion() // item 13: a deleted match steps out, and back in on Undo
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth(),
            contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            item(key = "head") {
                PixelCard(
                    Modifier.fillMaxWidth(), kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant,
                    contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 12.dp), contentGap = 8.dp,
                ) {
                    Text(header, style = MaterialTheme.pokiType.headline)
                    if (total >= NEAR_CAP) StatusBadge(nearCapText(total), PixelIcons.warn, StatusTone.WARN)
                    if (state.error) StatusBadge("Couldn't read the log. Nothing was changed.", PixelIcons.warn, StatusTone.BAD)
                    if (state.error) StartFreshButton("match log", "your logged matches", onStartFresh)
                    if (state.unreadable > 0) StatusBadge("${state.unreadable} unreadable, kept as they are", PixelIcons.info, StatusTone.NEUTRAL)
                    SegmentedControl(listOf(formatWord(format), "All formats"), if (allFormats) 1 else 0, { onAllFormats(it == 1) })
                    if (chips.isNotEmpty()) MatchTeamRow(chips, team, onTeam)
                    PixelButton("Add match", onAdd, Modifier.fillMaxWidth(), icon = PixelIcons.plus, shorter = listOf("Add"))
                }
            }
            item(key = "links") {
                PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), contentGap = 0.dp) {
                    ToolLinkRow(IconMeaning.MatchStats, "Stats", "Stats", onStats)
                    PixelDivider()
                    ToolLinkRow(IconMeaning.Seasons, "Season goals", "Season goals", onSeasons)
                    if (onTrack != null) {
                        PixelDivider()
                        ToolLinkRow(IconMeaning.Tracker, "Track battle", "Track a battle", onTrack)
                    }
                }
            }
            if (shown.isEmpty() && !state.error) item(key = "empty") {
                EmptyState(BittoPose.Happy, NO_MATCHES_TITLE, NO_MATCHES_BODY)
            }
            items(shown, key = { it.id }) { m ->
                Box(Modifier.animateItem(itemMotion.fadeIn, itemMotion.placement, itemMotion.fadeOut)) { MatchRow(data, m, time(m.at)) { onOpenMatch(m.id) } }
            }
        }
    }
}

/** The team filter of the log and its stats: "All teams", then each team in [chips] (its key and name). */
@Composable
internal fun MatchTeamRow(chips: List<Pair<String, String>>, team: String?, onTeam: (String?) -> Unit) = TeamChoiceRow(
    listOf("All teams") + chips.map { teamLabel(it.second) }, matchTeamIndex(chips, team), { onTeam(matchTeamAt(chips, it)) },
)

/** Where [team] sits in the filter, whose first entry is "All teams" (null). */
internal fun matchTeamIndex(chips: List<Pair<String, String>>, team: String?): Int = chips.indexOfFirst { it.first == team } + 1
internal fun matchTeamAt(chips: List<Pair<String, String>>, index: Int): String? = chips.getOrNull(index - 1)?.first

@Composable
fun ResultTag(r: MatchResult) = when (r) {
    MatchResult.WIN -> StatusBadge(r.label, PixelIcons.check, StatusTone.GOOD)
    MatchResult.LOSS -> StatusBadge(r.label, PixelIcons.warn, StatusTone.BAD)
    MatchResult.TIE -> StatusBadge(r.label, PixelIcons.minus, StatusTone.NEUTRAL)
}

/** The row's team line says it is yours, so the six sprites under it (behind "vs") read as theirs. */
internal fun matchTeamLine(m: MatchRecord): String = "Your team: " + if (m.teamName.isBlank() && m.teamId == null) "none" else teamLabel(m.teamName)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchRow(data: GameData, m: MatchRecord, time: String, onClick: () -> Unit) = PixelCard(onClick = onClick) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        ResultTag(m.result)
        Text(time, Modifier.weight(1f), style = t.numberDense)
        m.rating?.let {
            val rating = String.format(Locale.US, "%,d", it)
            Text(rating, Modifier.semantics { contentDescription = "Rating $rating" }, style = t.numberDense, color = c.onSurfaceVariant)
        }
    }
    Text(breakAfterHyphen(matchTeamLine(m)), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (m.oppPreview.isNotEmpty()) FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("vs", Modifier.semantics { contentDescription = "Their team" }, style = t.body, color = c.onSurfaceVariant)
        m.oppPreview.forEach { id ->
            val sp = data.speciesById[id]
            SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", Sprites.inline, contentDescription = sp?.let(::displayName) ?: id)
        }
    }
    val leads = listOfNotNull(
        m.myLeads.takeIf { it.isNotEmpty() }?.let { "Led ${names(data, it)}" },
        m.oppLeads.takeIf { it.isNotEmpty() }?.let { "they led ${names(data, it)}" },
    )
    if (leads.isNotEmpty()) Text(leads.joinToString(" · ").replaceFirstChar { it.uppercase() }, style = t.body, color = c.onSurfaceVariant)
}

// ---------- Add or change one match ----------

private val EditHelp = HelpTopic(
    "Log a match",
    listOf("Pick the result, your team and their six from team preview.", "Brought and leads are optional but feed the stats.", "Nothing leaves this phone."),
    "Their six: Garchomp, Rotom-Wash, Incineroar… Brought: the four they sent out.",
)

private val DraftSaver = listSaver<MatchRecord?, String>(
    save = { r -> listOfNotNull(r?.let { GameJson.encodeToString(MatchRecord.serializer(), it) }) },
    restore = { l -> l.firstOrNull()?.let { runCatching { GameJson.decodeFromString(MatchRecord.serializer(), it) }.getOrNull() } },
)

/**
 * P8, route MATCH_EDIT; [id] is "new" to add a match. Delete goes at once (item 32): [onDeleted] gets the stored match and its
 * place, and the shell offers Undo on its snackbar, which outlives this screen.
 */
@Composable
fun MatchEditScreen(data: GameData, id: String, onDone: () -> Unit, onDeleted: (MatchRecord, Int) -> Unit = { _, _ -> }) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<MatchRecord?>(null) }
    var start by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<MatchRecord?>(null) } // what the draft opened as
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var fullWarning by rememberSaveable { mutableStateOf(false) }
    var barHeight by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val s = state
    val f = format
    val original = s?.matches?.firstOrNull { it.id == id }
    LaunchedEffect(s != null, f) {
        if (draft == null && s != null && f != null && (id == "new" || original != null)) {
            draft = original ?: MatchRecord(UUID.randomUUID().toString(), System.currentTimeMillis(), f, MatchResult.WIN)
            start = draft
        }
    }
    // Back (the gesture or the bar's arrow, which goes through the same dispatcher) asks before an edit is thrown away.
    BackHandler(enabled = unsavedMatchEdit(draft, start)) { askDiscard = true }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val d = draft
        when {
            s == null || f == null || teamsState == null -> SkeletonPage(Modifier.padding(screenPadding()), sprite = false)
            s.error -> EmptyState(BittoPose.Error, "Couldn't read your matches", "Nothing was changed. Go back to the match log to start fresh.", Modifier.padding(screenPadding()))
            id != "new" && original == null && d == null ->
                EmptyState(BittoPose.Error, "Match not found", "It may have been deleted.", Modifier.padding(screenPadding()))
            d == null -> SkeletonPage(Modifier.padding(screenPadding()), sprite = false)
            else -> {
                val teams = teamsState?.teams.orEmpty()
                fun write(change: (List<MatchRecord>) -> List<MatchRecord>, failed: String, written: () -> Unit = {}) = scope.launch {
                    // The write finishes even if the screen goes away mid-save.
                    val ok = withContext(NonCancellable) { container.matches.update(change) }
                    if (ok) { written(); onDone() } else snackbar.showResult(failed, ResultKind.Failure)
                }
                fun save() {
                    val rec = withTeam(d, original, teams.firstOrNull { it.id == d.teamId })
                    write({ list -> list.filter { it.id != rec.id } + rec }, "Couldn't save the match. Try again.")
                }
                MatchEditContent(
                    data, d, teams, original != null, onChange = { draft = it },
                    onSave = {
                        when (capOutcome(s.matches, s.unreadable, d)) {
                            CapOutcome.FITS -> save()
                            CapOutcome.DROPS_OLDEST -> fullWarning = true
                            CapOutcome.TOO_OLD -> scope.launch { snackbar.showResult(FULL_TOO_OLD, ResultKind.Failure, duration = SnackbarDuration.Long) }
                        }
                    },
                    onDelete = {
                        // The stored match, not the draft's unsaved edits, is what Undo puts back, at the place it had.
                        var removed: Pair<MatchRecord, Int>? = null
                        write({ list ->
                            val at = list.indexOfFirst { it.id == d.id }
                            if (at >= 0) removed = list[at] to at
                            list.filter { it.id != d.id }
                        }, "Couldn't delete the match. Try again.") { removed?.let { (rec, at) -> onDeleted(rec, at) } }
                    },
                    onBarHeight = { barHeight = it },
                    // On the match as it is stored: an unsaved edit is not a battle yet.
                    afterLoss = original?.takeIf { m -> canFixLoss(data, m) }?.let { m -> teams.firstOrNull { it.id == m.teamId }?.let { m to it } }?.let { (m, team) ->
                        { AfterLoss(data, m, team, versionRecord(s.matches, m)) { scope.launch { snackbar.showResult("Couldn't change the team. Try again.", ResultKind.Failure) } } }
                    },
                )
                if (fullWarning) ActionSheet("The log is full", listOf(
                    SheetAction("Save and remove the oldest", PixelIcons.check, FULL_DROPS_OLDEST) { save() },
                )) { fullWarning = false }
                if (askDiscard) ActionSheet("Discard your changes to this match?", listOf(
                    SheetAction("Discard", PixelIcons.cross, null, onDone),
                    SheetAction("Keep editing", PixelIcons.back) {},
                )) { askDiscard = false }
            }
        }
        // Above the pinned Save bar, by its measured height.
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = with(LocalDensity.current) { barHeight.toDp() }))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchEditContent(
    data: GameData, d: MatchRecord, teams: List<Team>, existing: Boolean,
    onChange: (MatchRecord) -> Unit, onSave: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier,
    /** The pinned bar's height in px, 0 once the form is gone, so the screen can lift its snackbar clear of Save and Delete. */
    onBarHeight: (Int) -> Unit = {},
    /** "Fix what beat you", on a stored loss. */
    afterLoss: (@Composable () -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val zone = ZoneId.systemDefault()
    var picking by rememberSaveable { mutableStateOf(-1) } // their slot being picked
    var slotMenu by rememberSaveable { mutableStateOf(-1) }
    val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(d.at), zone)
    fun setTime(l: LocalDateTime) = onChange(d.copy(at = l.atZone(zone).toInstant().toEpochMilli()))
    val team = teams.firstOrNull { it.id == d.teamId }
    // My species: the team's slots; a deleted team still shows what was logged.
    val mine = team?.slots?.mapNotNull { it.speciesId }?.distinct() ?: (d.myBrought + d.myLeads).distinct()
    @Composable
    fun ChipRow(label: String, ids: List<String>, cap: Int, on: (String) -> Boolean, can: (String) -> Boolean, pick: (String) -> Unit) {
        Text("$label (up to $cap)", style = t.body, color = c.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            LabelGroup(ids.map { displayName(data, it) }) { ids.forEach { id -> PixelFilterChip(breakAfterHyphen(displayName(data, id)), on(id), { pick(id) }, enabled = on(id) || can(id)) } }
        }
    }
    /** Brought and Leads chips for one side; a lead is always one of the brought (picking it adds it there). */
    @Composable
    fun Side(ids: List<String>, brought: List<String>, leads: List<String>, onPick: (Pair<List<String>, List<String>>) -> Unit) {
        val bc = broughtCap(d.format)
        val lc = leadCap(d.format)
        ChipRow("Brought", ids, bc, { it in brought }, { brought.size < bc }) { onPick(pickBrought(brought, leads, it, bc)) }
        ChipRow("Leads", ids, lc, { it in leads }, { leads.size < lc && (it in brought || brought.size < bc) }) { onPick(pickLead(brought, leads, it, bc, lc)) }
    }
    HelpInTopBar(EditHelp)
    var barHeight by remember { mutableIntStateOf(0) } // the pinned bar's measured height, so the form never hides under it
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onBarHeight(0) } }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = with(LocalDensity.current) { barHeight.toDp() } + Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        // Choices first, typing last, under one Optional line (X16).
        val results = MatchResult.entries
        SegmentedControl(results.map { it.label }, results.indexOf(d.result), { onChange(d.copy(result = results[it])) })
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val day = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(local)
            val clock = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", Locale.ENGLISH).format(local)
            PixelButton(day, {
                DatePickerDialog(context, { _, y, mo, dd -> setTime(local.withYear(y).withMonth(mo + 1).withDayOfMonth(dd)) }, local.year, local.monthValue - 1, local.dayOfMonth).show()
            }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.calendar, spokenText = "Date: $day. Change")
            PixelButton(clock, {
                TimePickerDialog(context, { _, h, mi -> setTime(local.withHour(h).withMinute(mi)) }, local.hour, local.minute, is24h).show()
            }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.clock, spokenText = "Time: $clock. Change")
        }
        val formats = listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES)
        SegmentedControl(formats.map(::formatWord), formats.indexOf(d.format), { onChange(d.fitFormat(formats[it])) })
        Text("Your team", style = t.body, color = c.onSurfaceVariant)
        // "No team", the saved teams, then the match's own team when it was deleted since.
        val deleted = d.teamId != null && team == null
        val ids = listOf(null) + teams.map { it.id } + if (deleted) listOf(d.teamId) else emptyList()
        TeamChoiceRow(
            listOf("No team") + teams.map { teamLabel(it.name) } + if (deleted) listOf(teamLabel(d.teamName.ifBlank { "Deleted team" }) + " (deleted)") else emptyList(),
            ids.indexOf(d.teamId),
            { i -> if (ids[i] != d.teamId) onChange(d.copy(teamId = ids[i], myBrought = emptyList(), myLeads = emptyList())) },
        )
        if (mine.isNotEmpty()) {
            Side(mine, d.myBrought, d.myLeads) { (b, l) -> onChange(d.copy(myBrought = b, myLeads = l)) }
        }
        Text("Their six at team preview", style = t.body)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            (0 until 6).forEach { i ->
                val id = d.oppPreview.getOrNull(i)
                val sp = id?.let { data.speciesById[it] }
                val enabled = id != null || i == d.oppPreview.size
                Box(
                    Modifier.width(52.dp).heightIn(min = 52.dp).semantics { contentDescription = if (id == null) "Add their Pokémon ${i + 1}" else "${sp?.let(::displayName) ?: id}, change or remove" }
                        .pixelClickable(enabled = enabled, role = Role.Button) { if (id == null) picking = i else slotMenu = i },
                    contentAlignment = Alignment.Center,
                ) { SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", Sprites.row, contentDescription = null) }
            }
        }
        if (d.oppPreview.isNotEmpty()) {
            Side(d.oppPreview, d.oppBrought, d.oppLeads) { (b, l) -> onChange(d.copy(oppBrought = b, oppLeads = l)) }
        }
        PixelDivider()
        afterLoss?.let { it(); PixelDivider() }
        Text("Optional. Kept on this phone and in backups you make.", style = t.body, color = c.onSurfaceVariant)
        PixelTextBox(
            d.rating?.toString().orEmpty(), { v -> onChange(d.copy(rating = parseRating(v))) },
            "Your rating after the battle", "Rating after the battle (optional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        PixelTextBox(d.oppName, { onChange(d.copy(oppName = it.take(OPP_NAME_MAX))) }, "Opponent name", "Opponent name")
        PixelTextBox(d.note, { onChange(d.copy(note = it.take(MATCH_NOTE_MAX))) }, "Note", "Note: what won or lost it", Modifier.heightIn(min = 96.dp), singleLine = false)
    }
    BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height; onBarHeight(it.height) }) {
        PixelButton("Save", onSave, Modifier.weight(1f), icon = PixelIcons.check)
        if (existing) PixelButton("Delete", onDelete, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.cross, spokenText = "Delete this match")
    }
    }
    if (picking >= 0) {
        val roster = remember(data, d.oppPreview) { calcRoster(data).filter { it.id !in d.oppPreview } }
        SpeciesPickerSheet(roster, { sid ->
            val list = d.oppPreview.toMutableList()
            if (picking < list.size) list[picking] = sid else list += sid
            val old = d.oppPreview.getOrNull(picking)
            onChange(d.copy(oppPreview = list.take(6), oppBrought = d.oppBrought - listOfNotNull(old), oppLeads = d.oppLeads - listOfNotNull(old)))
            picking = -1
        }, { picking = -1 })
    }
    if (slotMenu >= 0) {
        val i = slotMenu
        val name = d.oppPreview.getOrNull(i)?.let { displayName(data, it) }.orEmpty()
        ActionSheet(name, listOf(
            SheetAction("Change", PixelIcons.swap) { picking = i },
            SheetAction("Remove", PixelIcons.cross, null, null, destructive = true) {
                val id = d.oppPreview[i]
                onChange(d.copy(oppPreview = d.oppPreview - id, oppBrought = d.oppBrought - id, oppLeads = d.oppLeads - id))
            },
        )) { slotMenu = -1 }
    }
}

private val previewMatches = listOf(
    MatchRecord("a", 1_765_549_920_000, BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp", "incineroar", "rotomwash"),
        myLeads = listOf("pelipper"), oppLeads = listOf("garchomp", "incineroar"), rating = 1540),
    MatchRecord("b", 1_765_540_000_000, BattleFormat.DOUBLES, MatchResult.LOSS, oppPreview = listOf("charizard")),
)

@Composable private fun LogSample() = MatchLogContent(
    previewDetailData, MatchLogState(previewMatches), BattleFormat.DOUBLES, null, false, { "Today 14:32" }, emptyMap(), {}, {}, {}, {}, {}, {}, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 800) @Composable private fun MatchLogLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LogSample() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MatchLogDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LogSample() } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1200) @Composable private fun MatchEditLight() =
    PokiHelpTheme(darkTheme = false) { Surface { MatchEditContent(previewDetailData, previewMatches[0], emptyList(), true, {}, {}, {}) } }
