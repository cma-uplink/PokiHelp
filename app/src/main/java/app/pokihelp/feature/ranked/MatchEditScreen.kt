package app.pokihelp.feature.ranked

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.BringMark
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SixRow
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.tracker.PasteSheet
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalPageBeside
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val DraftSaver = listSaver<MatchRecord?, String>(
    save = { r -> listOfNotNull(r?.let { GameJson.encodeToString(MatchRecord.serializer(), it) }) },
    restore = { l -> l.firstOrNull()?.let { runCatching { GameJson.decodeFromString(MatchRecord.serializer(), it) }.getOrNull() } },
)

/** "Bring 4 of 4 · Lead 2 of 2". */
fun bringLine(brought: Int, leads: Int, format: BattleFormat): String = "Bring $brought of ${broughtCap(format)} · Lead $leads of ${leadCap(format)}"

/** [record]'s six replaced by a pasted team: who was brought and led stays marked where that Pokémon is still among them. */
fun withPastedSix(record: MatchRecord, six: List<String>): MatchRecord {
    val ids = six.distinct().take(6)
    return record.copy(oppPreview = ids, oppBrought = record.oppBrought.filter { it in ids }, oppLeads = record.oppLeads.filter { it in ids })
}

/**
 * Route MATCH_EDIT; [id] is "new" to add a match, whose result has to be chosen. Delete goes at once: [onDeleted] gets the stored match
 * and its place, and the shell offers Undo on its snackbar, which outlives this screen.
 */
@Composable
fun MatchEditScreen(data: GameData, id: String, onDone: () -> Unit, onDeleted: (MatchRecord, Int) -> Unit = { _, _ -> }, onUnsaved: (Boolean) -> Unit = {}) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<MatchRecord?>(null) }
    var start by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<MatchRecord?>(null) } // what the draft opened as
    var resultChosen by rememberSaveable { mutableStateOf(id != "new") }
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
    val unsaved = unsavedMatchEdit(draft, start) || (id == "new" && resultChosen)
    BackHandler(enabled = unsaved) { askDiscard = true }
    // Beside the log other taps can close this page too: the log asks before they do.
    val tell by rememberUpdatedState(onUnsaved)
    LaunchedEffect(unsaved) { tell(unsaved) }
    DisposableEffect(Unit) { onDispose { tell(false) } }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val d = draft
        @Composable fun Titled(content: @Composable () -> Unit) = Column { PageBar(if (id == "new") "Add match" else "Edit match", beside = LocalPageBeside.current); content() }
        when {
            s == null || f == null || teamsState == null -> Titled { SkeletonPage(Modifier.padding(screenPadding()), sprite = false) }
            s.error -> Titled { EmptyState(BittoPose.Error, "Couldn't read your matches", "Nothing was changed. Go back to the match log to start fresh.") }
            id != "new" && original == null && d == null -> Column { PageBar(AppIdentity.APP_NAME, beside = LocalPageBeside.current); NotFoundPage() }
            d == null -> Titled { SkeletonPage(Modifier.padding(screenPadding()), sprite = false) }
            else -> {
                val teams = teamsState?.teams.orEmpty()
                fun save() {
                    val rec = withTeam(d, original, teams.firstOrNull { it.id == d.teamId })
                    scope.launch {
                        // The write finishes even if the screen goes away mid-save.
                        val ok = withContext(NonCancellable) { container.matches.update { list -> list.filter { it.id != rec.id } + rec } }
                        if (ok) onDone() else snackbar.showResult("Couldn't save the match. Try again.", ResultKind.Failure)
                    }
                }
                MatchEditContent(
                    data, d, teams, original != null, resultChosen,
                    onChange = { if (it.result != d.result) resultChosen = true; draft = it }, onResult = { resultChosen = true; draft = d.copy(result = it) },
                    onSave = {
                        when (capOutcome(s.matches, s.unreadable, d)) {
                            CapOutcome.FITS -> save()
                            CapOutcome.DROPS_OLDEST -> fullWarning = true
                            CapOutcome.TOO_OLD -> scope.launch { snackbar.showResult(FULL_TOO_OLD, ResultKind.Failure, duration = SnackbarDuration.Long) }
                        }
                    },
                    onDelete = {
                        scope.launch {
                            // The stored match, not the draft's unsaved edits, is what Undo puts back, at the place it had.
                            val gone = container.matches.remove(d.id)
                            if (gone == null) snackbar.showResult("Couldn't delete the match. Try again.", ResultKind.Failure)
                            else { onDeleted(gone.first, gone.second); onDone() }
                        }
                    },
                    onBarHeight = { barHeight = it },
                )
                if (fullWarning) ConfirmDialog("The match log is full", "Save", { fullWarning = false; save() }, { fullWarning = false }, FULL_DROPS_OLDEST)
                if (askDiscard) DiscardDialog({ askDiscard = false; onDone() }) { askDiscard = false }
            }
        }
        // Above the pinned Save bar, by its measured height.
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = with(LocalDensity.current) { barHeight.toDp() }))
    }
}

/** Neither way out is gold: both are possible, and one loses the edit. */
@Composable
internal fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) =
    ConfirmDialog("Discard changes?", "Discard", onDiscard, onKeep, delete = true, cancel = "Keep editing", bin = false)

@Composable
fun MatchEditContent(
    data: GameData, d: MatchRecord, teams: List<Team>, existing: Boolean, resultChosen: Boolean,
    onChange: (MatchRecord) -> Unit, onResult: (MatchResult) -> Unit, onSave: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier,
    /** The pinned bar's height in px, 0 once the form is gone, so the screen can lift its snackbar clear of Save. */
    onBarHeight: (Int) -> Unit = {},
    today: LocalDate = LocalDate.now(),
) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val zone = ZoneId.systemDefault()
    var picking by rememberSaveable { mutableStateOf(-1) } // their slot being picked
    var slotMenu by rememberSaveable { mutableStateOf(-1) }
    var choosingTeam by rememberSaveable { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(d.at), zone)
    fun setTime(l: LocalDateTime) = onChange(d.copy(at = l.atZone(zone).toInstant().toEpochMilli()))
    val team = teams.firstOrNull { it.id == d.teamId }
    // My species: the team's slots; a deleted team still shows what was logged.
    val mine = team?.slots?.mapNotNull { it.speciesId }?.distinct() ?: (d.myBrought + d.myLeads).distinct()
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onBarHeight(0) } }
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        PageBar(if (existing) "Edit match" else "Add match", beside = LocalPageBeside.current) {
            if (existing) CompositionLocalProvider(LocalContentColor provides c.error) { PixelIconButton(Glyphs.trash.icon, "Delete match", onDelete, boxed = false) }
        }
        Column(
            Modifier.weight(1f).widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = if (LocalPageBeside.current) 24.dp else screenPadding()).padding(top = 4.dp, bottom = 16.dp),
        ) {
            val results = MatchResult.entries
            SegmentedControl(results.map { it.label }, if (resultChosen) results.indexOf(d.result) else -1, { onResult(results[it]) }, Modifier.fillMaxWidth())
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val clock = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", Locale.ENGLISH).format(local)
                SelectRow("Date", dateText(local.toLocalDate(), today), {
                    DatePickerDialog(context, { _, y, mo, dd -> setTime(local.withYear(y).withMonth(mo + 1).withDayOfMonth(dd)) }, local.year, local.monthValue - 1, local.dayOfMonth).show()
                }, Modifier.weight(1f))
                SelectRow("Time", clock, { TimePickerDialog(context, { _, h, mi -> setTime(local.withHour(h).withMinute(mi)) }, local.hour, local.minute, is24h).show() }, Modifier.weight(1f))
            }
            // The match's own team stays in the list when it was deleted since.
            val deleted = d.teamId != null && team == null
            SelectRow(
                "Team", team?.let { teamLabel(it.name) } ?: if (deleted) teamLabel(d.teamName.ifBlank { "Deleted team" }) + " (deleted)" else "No team",
                { choosingTeam = true }, Modifier.padding(top = 8.dp), empty = d.teamId == null,
            )
            if (mine.isNotEmpty()) {
                SectionLabel("Your team", Modifier.padding(top = 8.dp)) { Text(bringLine(d.myBrought.size, d.myLeads.size, d.format), style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant) }
                SixRow { i -> mine.getOrNull(i).let { id -> if (id == null) Box(Modifier.size(48.dp)) else Mon(data, id) } }
                Marks(data, mine, d.myBrought, d.myLeads, d.format) { (b, l) -> onChange(d.copy(myBrought = b, myLeads = l)) }
            }
            SectionLabel("Their six", Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                PixelButton("Paste", { pasting = true }, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, size = PixelButtonSize.Compact, spokenText = "Paste their team")
            }
            SixRow { i ->
                val id = d.oppPreview.getOrNull(i)
                Box(
                    Modifier.size(48.dp).semantics { contentDescription = if (id == null) "Add their Pokémon ${i + 1}" else "${displayName(data, id)}, change or remove" }
                        .pixelClickable(role = Role.Button) { if (id == null) picking = d.oppPreview.size else slotMenu = i },
                ) { if (id == null) EmptySlot(48.dp) else Mon(data, id) }
            }
            if (d.oppPreview.isNotEmpty()) Marks(data, d.oppPreview, d.oppBrought, d.oppLeads, d.format) { (b, l) -> onChange(d.copy(oppBrought = b, oppLeads = l)) }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelTextField(d.rating?.toString().orEmpty(), { v -> onChange(d.copy(rating = parseRating(v))) }, "Rating", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                PixelTextField(d.oppName, { onChange(d.copy(oppName = it.take(OPP_NAME_MAX))) }, "Opponent name", modifier = Modifier.weight(1f))
            }
            PixelTextField(d.note, { onChange(d.copy(note = it.take(MATCH_NOTE_MAX))) }, "Note", modifier = Modifier.padding(top = 12.dp), singleLine = false, minHeight = 48.dp)
        }
        BottomActionBar(Modifier.onSizeChanged { onBarHeight(it.height) }) {
            PixelButton("Save", onSave, Modifier.weight(1f), enabled = resultChosen, disabledReason = "Choose Win, Loss or Tie")
        }
    }
    if (choosingTeam) ActionSheet("Team", buildList {
        fun pick(id: String?) { if (id != d.teamId) onChange(d.copy(teamId = id, myBrought = emptyList(), myLeads = emptyList())) }
        add(choiceAction("No team", d.teamId == null) { pick(null) })
        teams.forEach { t -> add(choiceAction(teamLabel(t.name), t.id == d.teamId) { pick(t.id) }) }
        BattleFormat.entries.sortedBy { it != BattleFormat.DOUBLES }.forEachIndexed { i, f ->
            add(choiceAction("${formatWord(f)} match", d.format == f) { onChange(d.fitFormat(f)) }.let { if (i == 0) it.apart() else it })
        }
    }) { choosingTeam = false }
    if (pasting) PasteSheet(data, { pasted -> onChange(withPastedSix(d, pasted.preview.filterNotNull())); pasting = false }) { pasting = false }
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

@Composable
private fun Mon(data: GameData, id: String) {
    val sp = data.speciesById[id]
    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 48.dp, contentDescription = null, peekable = false, tapRetries = false)
}

/** "Bring" and "Lead" under each of [ids]; a lead is always one of the brought, so picking it adds it there. */
@Composable
private fun Marks(data: GameData, ids: List<String>, brought: List<String>, leads: List<String>, format: BattleFormat, onPick: (Pair<List<String>, List<String>>) -> Unit) {
    val bc = broughtCap(format)
    val lc = leadCap(format)
    SixRow(Modifier.padding(top = 4.dp)) { i ->
        val id = ids.getOrNull(i)
        if (id == null) Box(Modifier.size(48.dp)) else BringMark("Bring", id in brought, { onPick(pickBrought(brought, leads, id, bc)) }, "Bring ${displayName(data, id)}")
    }
    SixRow(Modifier.padding(top = 4.dp)) { i ->
        val id = ids.getOrNull(i)
        if (id == null) Box(Modifier.size(48.dp)) else BringMark("Lead", id in leads, { onPick(pickLead(brought, leads, id, bc, lc)) }, "Lead ${displayName(data, id)}")
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1200) @Composable private fun MatchEditLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MatchEditContent(previewDetailData, MatchRecord("a", 1_765_549_920_000, BattleFormat.DOUBLES, MatchResult.WIN, oppPreview = listOf("garchomp", "incineroar")), emptyList(), true, true, {}, {}, {}, {}) }
}
