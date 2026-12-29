package app.pokihelp.feature.ranked

import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import android.Manifest
import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.EventLine
import app.pokihelp.core.designsystem.components.GoalLine
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalPageBeside
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

private val SeasonHelp = HelpTopic(
    "Season goals",
    listOf(
        "Set the season's dates and a few goals: a rating, a rank, wins, matches or a win rate.",
        "Wins, matches and win rate count the match log between the season's dates.",
        "Rating uses the newest one you logged here or with a match. A win rate counts from $WIN_RATE_MIN_MATCHES matches on.",
        "For a rank a lower number is better. The reminder comes on Sundays at 18:00.",
    ),
    "Wins 18 of 30: 12 wins to go.",
)

const val NOTIFICATIONS_OFF = "Notifications are off for ${AppIdentity.APP_NAME}."

internal const val SEASON_GOALS = "Season goals"

/** The day, which rolls over at local midnight while the screen stays open. */
@Composable
internal fun rememberToday(): LocalDate {
    val today by produceState(LocalDate.now()) {
        while (true) {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((next - System.currentTimeMillis()).coerceAtLeast(1_000))
            value = LocalDate.now()
        }
    }
    return today
}

/** Route SEASONS. Flag: [RANKED_READY]. [onOpenMatches] is null where the match log is on the screen already. */
@Composable
fun SeasonsScreen(onOpenMatches: (() -> Unit)?) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val app = context.applicationContext
    val store = container.seasons
    val state by remember(store) { store.state }.collectAsStateWithLifecycle(null)
    val matchState by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var notifyOff by rememberSaveable { mutableStateOf(false) }
    val today = rememberToday()
    // Notification settings can change while the user is away (the "Open settings" button): read them again on resume.
    var canNotify by remember { mutableStateOf(SeasonReminders.canNotify(app)) }
    LifecycleResumeEffect(Unit) { canNotify = SeasonReminders.canNotify(app); onPauseOrDispose { } }
    val s = state
    suspend fun save(f: (List<Season>) -> List<Season>): Boolean {
        val ok = withContext(NonCancellable) { store.update(f).also { if (it) SeasonReminders.syncStored(app) } } // alarm follows the save
        if (!ok) snackbar.showResult("Couldn't save. Try again.", ResultKind.Failure)
        return ok
    }
    fun change(f: (List<Season>) -> List<Season>) = scope.launch { save(f) }
    // The first visit ever gets this month's season; a stored flag stops it coming back after the user deletes it.
    LaunchedEffect(Unit) { store.seedOnce { defaultSeason(LocalDate.now(), UUID.randomUUID().toString()) } }
    fun setReminder(id: String, on: Boolean) = change { list -> list.map { if (it.id == id) it.copy(reminder = on) else it } }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val id = asking ?: return@rememberLauncherForActivityResult
        asking = null
        canNotify = SeasonReminders.canNotify(app)
        if (granted && canNotify) { notifyOff = false; setReminder(id, true) } else notifyOff = true
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when {
            s == null || matchState == null -> Column { PageBar(SEASON_GOALS, SeasonHelp, LocalPageBeside.current); SkeletonPage(Modifier.padding(screenPadding()), sprite = false) }
            s.error -> Column {
                PageBar(SEASON_GOALS, SeasonHelp, LocalPageBeside.current)
                EmptyState(BittoPose.Error, "Couldn't read your seasons", "Nothing was changed. Try again later.", Modifier.padding(screenPadding())) { StartFreshButton("seasons", "your seasons, their goals and logged ratings", store::startFresh) }
            }
            else -> SeasonsContent(
                s.seasons, matchState?.matches.orEmpty(), today, ZoneId.systemDefault(),
                notifyOff = !canNotify && (notifyOff || s.seasons.any { it.reminder }),
                onOpenSettings = { openNotificationSettings(context) },
                onChange = { change(it) },
                onDelete = { text, f, undo -> scope.launch { if (save(f) && snackbar.showResult(text, ResultKind.Success, "Undo") == SnackbarResult.ActionPerformed) save(undo) } },
                onReminder = { id, on ->
                    when {
                        !on -> { notifyOff = false; setReminder(id, false) }
                        SeasonReminders.needsPermission(app) -> { asking = id; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        SeasonReminders.canNotify(app) -> { canNotify = true; notifyOff = false; setReminder(id, true) }
                        else -> notifyOff = true
                    }
                },
                onOpenMatches = onOpenMatches,
            )
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** The app's notification settings (Android 8+), else its app info page. */
private fun openNotificationSettings(context: Context) {
    val notif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try { context.startActivity(notif) } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
    }
}

/** The open sheet, saved across rotation. Sheets hold ids, so edits apply to the season as it is when saved. */
@Serializable
private sealed interface SeasonSheet
@Serializable private data class EditSeason(val season: Season, val isNew: Boolean) : SeasonSheet
@Serializable private data class LogRating(val seasonId: String) : SeasonSheet
@Serializable private data class PickKind(val seasonId: String) : SeasonSheet
/** [goalId] null: a new goal, which came from [PickKind]. */
@Serializable private data class GoalNumber(val seasonId: String, val kind: GoalKind, val goalId: String? = null) : SeasonSheet
/** A rank goal of an older version whose rank is a word: it is ticked by hand. */
@Serializable private data class WordGoal(val seasonId: String, val goal: Goal) : SeasonSheet

private val SheetSaver = listSaver<SeasonSheet?, String>(
    save = { s -> listOfNotNull(s?.let { GameJson.encodeToString(SeasonSheet.serializer(), it) }) },
    restore = { l -> l.firstOrNull()?.let { runCatching { GameJson.decodeFromString(SeasonSheet.serializer(), it) }.getOrNull() } },
)

/** [onDelete] takes the message, the change and what Undo puts back. */
@Composable
fun SeasonsContent(
    seasons: List<Season>, matches: List<MatchRecord>, today: LocalDate, zone: ZoneId, notifyOff: Boolean, onOpenSettings: () -> Unit,
    onChange: ((List<Season>) -> List<Season>) -> Unit, onDelete: (text: String, change: (List<Season>) -> List<Season>, undo: (List<Season>) -> List<Season>) -> Unit,
    onReminder: (id: String, on: Boolean) -> Unit, onOpenMatches: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val beside = LocalPageBeside.current
    var sheet by rememberSaveable(stateSaver = SheetSaver) { mutableStateOf<SeasonSheet?>(null) }
    val current = currentSeason(seasons, today)
    val inSeason = remember(current, matches, zone) { current?.let { seasonMatches(it, matches, zone) }.orEmpty() }
    val others = seasons.filter { it.id != current?.id }.sortedByDescending { it.startDate }
    fun edit(id: String, f: (Season) -> Season) = onChange { list -> list.map { if (it.id == id) f(it) else it } }
    // Changed goals can be reached once more, so the cheer may show again.
    fun goals(id: String, f: (List<Goal>) -> List<Goal>) = edit(id) { it.copy(goals = f(it.goals), cheered = false) }
    fun deleteGoal(id: String, goal: Goal) = onDelete(
        "${goal.kind.label} goal deleted", { l -> l.map { s -> if (s.id == id) s.copy(goals = s.goals.filter { it.id != goal.id }) else s } },
        { l -> l.map { s -> if (s.id == id && s.goals.none { it.id == goal.id }) s.copy(goals = s.goals + goal) else s } },
    )
    fun newSeason() { sheet = EditSeason(defaultSeason(today, UUID.randomUUID().toString()), isNew = true) }
    // Shown once: the store remembers it, this visit keeps it on the screen.
    var cheering by rememberSaveable { mutableStateOf<String?>(null) }
    val reached = current != null && allGoalsReached(current, inSeason)
    LaunchedEffect(current?.id, reached, current?.cheered) {
        if (current != null && reached && !current.cheered) { cheering = current.id; edit(current.id) { it.copy(cheered = true) } }
    }
    val cheer = current != null && reached && (cheering == current.id || !current.cheered)
    Column(modifier.fillMaxSize().then(if (beside) Modifier.padding(horizontal = 24.dp) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
        PageBar(SEASON_GOALS, SeasonHelp, beside)
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .then(if (beside) Modifier else Modifier.padding(horizontal = screenPadding()).padding(top = 4.dp)).padding(bottom = 16.dp),
        ) {
            when {
                current == null -> EmptyState(BittoPose.Idle, "No season yet", "Set a date and a goal", Modifier.fillMaxWidth().padding(vertical = 8.dp)) { PixelButton("New season", { newSeason() }, icon = appIconVector(IconMeaning.Add, onGold = true)) }
                cheer -> EmptyState(BittoPose.Wave, "All goals reached", current.name, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), room = 0.dp)
                else -> Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(current.name, Modifier.semantics { heading() }, style = t.title)
                        Text("${daysLeftText(current, today)} · ${recordText(inSeason)}", style = t.body, color = c.onSurfaceVariant)
                    }
                    PixelIconButton(Glyphs.pencil.icon, "Edit season", { sheet = EditSeason(current, isNew = false) }, Modifier.offset(x = 12.dp), boxed = false)
                }
            }
            if (current != null) {
                PixelDivider()
                if (current.goals.isEmpty()) Text("No goals yet", Modifier.padding(vertical = 12.dp), style = t.body, color = c.onSurfaceVariant)
                goalsInOrder(current.goals).forEach { g ->
                    val p = goalProgress(g, current, inSeason)
                    GoalLine(
                        g.kind.label, p.value, p.target, p.fraction,
                        Modifier.pixelClickable(role = Role.Button, onClickLabel = "change") { sheet = if (g.kind == GoalKind.RANK && rankTarget(g) == null) WordGoal(current.id, g) else GoalNumber(current.id, g.kind, g.id) },
                        reached = p.done, spoken = p.text + if (p.done) ", reached" else "",
                    )
                    PixelDivider()
                }
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (freeGoalKinds(current.goals).isNotEmpty()) PixelButton("Add goal", { sheet = PickKind(current.id) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                    PixelButton("Log rating", { sheet = LogRating(current.id) }, Modifier.weight(1f))
                }
                PixelDivider()
                // The cheer stands where the season's name and pencil do, so its dates are one line further down.
                if (cheer) OpenLine("Edit season", "${daysLeftText(current, today)} · ${recordText(inSeason)}") { sheet = EditSeason(current, isNew = false) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(current.reminder, role = Role.Switch) { onReminder(current.id, it) },
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Weekly reminder", Modifier.weight(1f), style = t.cardTitle)
                    PixelSwitch(current.reminder, null)
                }
                PixelDivider()
                if (notifyOff) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.WARN)
                    Text(NOTIFICATIONS_OFF, Modifier.weight(1f), style = t.body)
                    TextLink("Open settings", onOpenSettings, spoken = "Open notification settings")
                }
            }
            if (others.isNotEmpty()) {
                SectionLabel("Other seasons", Modifier.padding(top = 12.dp))
                others.forEach { o ->
                    OpenLine(o.name, otherSeasonText(o, seasonMatches(o, matches, zone), today)) { sheet = EditSeason(o, isNew = false) }
                }
            }
            if (current != null) {
                OpenLine("New season", "Start another one") { newSeason() }
                if (onOpenMatches != null) OpenLine("Match log", "The matches behind these goals", onClick = onOpenMatches)
            }
        }
    }

    when (val sh = sheet) {
        null -> {}
        is EditSeason -> SeasonEditSheet(
            sh.season, sh.isNew, { a, b -> plainMatches(seasonMatches(sh.season.copy(start = a, end = b), matches, zone).size) },
            onDelete = { sheet = null; onDelete("Season deleted", { l -> l.filter { it.id != sh.season.id } }, { l -> if (l.any { it.id == sh.season.id }) l else l + sh.season }) },
            onSave = { name, start, end ->
                // Only name and dates come from the sheet, merged into the season as stored now.
                if (sh.isNew) onChange { list -> list + sh.season.copy(name = name, start = start, end = end) }
                else edit(sh.season.id) { it.copy(name = name, start = start, end = end) }
                sheet = null
            },
        ) { sheet = null }
        is LogRating -> {
            val season = seasons.firstOrNull { it.id == sh.seasonId }
            var rank by rememberSaveable(sh) { mutableStateOf(false) }
            val ranked = season?.goals.orEmpty().any { it.kind == GoalKind.RANK && rankTarget(it) != null }
            val now = season?.let { if (rank) latestRank(it) else latestRating(it, seasonMatches(it, matches, zone)) }
            key(rank) {
                NumberSheet(if (rank) "Log rank" else "Log rating", null, now?.let { "Now $it" }, goalRange(if (rank) GoalKind.RANK else GoalKind.RATING), { v ->
                    val point = RatingPoint(System.currentTimeMillis(), v)
                    edit(sh.seasonId) { if (rank) it.copy(ranks = it.ranks + point) else it.copy(ratings = it.ratings + point) }; sheet = null
                }, { sheet = null }, above = if (!ranked) null else ({ SegmentedControl(listOf("Rating", "Rank"), if (rank) 1 else 0, { rank = it == 1 }) }))
            }
        }
        is PickKind -> PixelBottomSheet({ sheet = null }, title = "Add goal") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                freeGoalKinds(seasons.firstOrNull { it.id == sh.seasonId }?.goals.orEmpty()).forEach { k -> OpenLine(k.label, goalDetail(k), minHeight = 52.dp) { sheet = GoalNumber(sh.seasonId, k) } }
            }
        }
        is GoalNumber -> {
            val season = seasons.firstOrNull { it.id == sh.seasonId }
            val goal = season?.goals?.firstOrNull { it.id == sh.goalId }
            val now = season?.let { goalProgress(goal ?: Goal("", sh.kind, goalRange(sh.kind).last), it, seasonMatches(it, matches, zone)).value }?.takeIf { v -> v.any(Char::isDigit) }
            NumberSheet("${sh.kind.label} goal", goal?.let { if (sh.kind == GoalKind.RANK) rankTarget(it) else it.target }, now?.let { "Now $it" }, goalRange(sh.kind), { v ->
                goals(sh.seasonId) { l -> if (goal == null) l + Goal(UUID.randomUUID().toString(), sh.kind, v) else l.map { if (it.id == goal.id) it.copy(target = v, label = "", done = false) else it } }
                sheet = null
            }, { sheet = null }, onBack = if (sh.goalId == null) ({ sheet = PickKind(sh.seasonId) }) else null, percent = sh.kind == GoalKind.WIN_RATE,
                onDelete = goal?.let { { sheet = null; deleteGoal(sh.seasonId, it) } })
        }
        is WordGoal -> ActionSheet("Rank ${sh.goal.label}", listOf(
            SheetAction(if (sh.goal.done) "Mark not done" else "Mark done", PixelIcons.check, null, null) { goals(sh.seasonId) { l -> l.map { if (it.id == sh.goal.id) it.copy(done = !it.done) else it } } },
            SheetAction("Set a number", Glyphs.pencil.icon, "It then ticks itself off", null) { sheet = GoalNumber(sh.seasonId, GoalKind.RANK, sh.goal.id) },
            SheetAction("Delete goal", Glyphs.trash.icon, null, null, destructive = true) { deleteGoal(sh.seasonId, sh.goal) },
        )) { if (sheet == sh) sheet = null }
    }
}

/** A line of a list that opens something. */
@Composable
private fun OpenLine(name: String, caption: String, minHeight: Dp = 48.dp, onClick: () -> Unit) =
    EventLine(name, caption, onClick = onClick, soft = true, captionLines = 2, minHeight = minHeight) { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }

/** "Ended 30 Nov · 41 matches · 22-19 · 53.7% · 2 of 3 goals done"; the goals only when it has some. */
internal fun otherSeasonText(o: Season, played: List<MatchRecord>, today: LocalDate): String =
    listOfNotNull(
        daysLeftText(o, today), headerText(winLoss(played)),
        o.goals.ifEmpty { null }?.let { g -> "${g.count { goalProgress(it, o, played).done }} of ${g.size} ${if (g.size == 1) "goal" else "goals"} done" },
    ).joinToString(" · ")

private fun plainMatches(n: Int) = if (n == 1) "1 match" else String.format(Locale.US, "%,d matches", n)
/** "20 matches · 12-8". */
private fun recordText(l: List<MatchRecord>): String = winLoss(l).let { "${plainMatches(it.games)} · ${it.wins}-${it.losses}" }

private fun goalDetail(k: GoalKind) = when (k) {
    GoalKind.RATING -> "The points you reach"
    GoalKind.RANK -> "Your place in the list"
    GoalKind.WINS -> "Won matches this season"
    GoalKind.MATCHES -> "Played matches this season"
    GoalKind.WIN_RATE -> "Share of won matches"
}

/** One number with the sheet's own keys, so it stays in view above them. A number out of [range] dims Save and says nothing. [now] is the value so far. */
@Composable
internal fun NumberSheet(
    title: String, start: Int?, now: String?, range: IntRange, onSave: (Int) -> Unit, onDismiss: () -> Unit, onBack: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null, percent: Boolean = false, above: (@Composable () -> Unit)? = null,
) = PixelBottomSheet(
    onDismiss, title = title, onTitleBack = onBack,
    titleAction = onDelete?.let { { PixelIconButton(Glyphs.trash.icon, "Delete goal", it, boxed = false) } },
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    var text by rememberSaveable { mutableStateOf(start?.toString().orEmpty()) }
    // The first key replaces the number that stood there.
    var fresh by rememberSaveable { mutableStateOf(true) }
    val v = text.toIntOrNull()?.takeIf { it in range }
    fun type(d: Int) { text = ((if (fresh) "" else text) + d).trimStart('0').take(range.last.toString().length); fresh = false }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        above?.invoke()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clearAndSetSemantics { contentDescription = "$title, ${text.ifEmpty { "empty" }}"; liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (text.isNotEmpty()) Text(text + if (percent) "%" else "", style = t.numberHero)
            Box(Modifier.size(1.dp, 28.dp).background(c.onSurface))
        }
        if (now != null) Text(now, Modifier.fillMaxWidth().offset(y = (-4).dp), style = t.body, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..9).chunked(3).forEach { row -> KeyRow { row.forEach { d -> PixelButton("$d", { type(d) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary) } } }
            KeyRow {
                PixelButton("Clear", { text = ""; fresh = false }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelButton("0", { type(0) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelSurface(
                    Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "Delete one" }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
                    contentColor = c.onSurface, depth = SlabDepth.Raised, onClick = { text = text.dropLast(1); fresh = false },
                ) { PixelGlyph(Glyphs.back, 16.dp, Modifier.align(Alignment.Center)) }
            }
        }
        PixelButton("Save", { v?.let(onSave) }, Modifier.padding(top = 12.dp).fillMaxWidth(), enabled = v != null)
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun SeasonEditSheet(
    initial: Season, isNew: Boolean, count: (start: String, end: String) -> String, onDelete: () -> Unit, onSave: (name: String, start: String, end: String) -> Unit, onDismiss: () -> Unit,
) = PixelBottomSheet(onDismiss, title = if (isNew) "New season" else "Edit season") {
    val context = LocalContext.current
    val t = MaterialTheme.pokiType
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var end by rememberSaveable { mutableStateOf(initial.end) }
    val today = remember { LocalDate.now() }
    val problem = seasonDatesProblem(LocalDate.parse(start), LocalDate.parse(end))
    fun pick(value: String, set: (String) -> Unit) {
        val d = LocalDate.parse(value)
        DatePickerDialog(context, { _, y, m, dd -> set(LocalDate.of(y, m + 1, dd).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        PixelTextField(name, { name = it.take(SEASON_NAME_MAX) }, "Season name")
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectRow("From", dateText(LocalDate.parse(start), today), { pick(start) { start = it } }, Modifier.weight(1f))
            SelectRow("To", dateText(LocalDate.parse(end), today), { pick(end) { end = it } }, Modifier.weight(1f))
        }
        Row(Modifier.padding(top = 8.dp, bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (problem != null) StatusMark(StatusTone.WARN)
            Text(problem ?: "${count(start, end)} in these dates", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isNew) PixelButton("Delete", onDelete, Modifier.weight(1f), style = PixelButtonStyle.Delete, spokenText = "Delete season")
            PixelButton("Save", { onSave(name.trim().ifEmpty { initial.name }, start, end) }, Modifier.weight(1f), enabled = problem == null, disabledReason = problem)
        }
    }
}

private val previewSeason = Season(
    "s", "Season Dec 2026", "2026-12-01", "2026-12-31",
    goals = listOf(Goal("a", GoalKind.RATING, 1_700), Goal("b", GoalKind.WINS, 30), Goal("c", GoalKind.WIN_RATE, 60), Goal("d", GoalKind.RANK, label = "Master", done = true)),
    ratings = listOf(RatingPoint(1, 1_540)), reminder = true,
)

@Composable private fun SeasonsSample(notifyOff: Boolean) = SeasonsContent(
    listOf(previewSeason, previewSeason.copy(id = "o", name = "Season Nov 2026", start = "2026-11-01", end = "2026-11-30")),
    emptyList(), LocalDate.parse("2026-12-19"), ZoneId.of("UTC"), notifyOff, {}, {}, { _, _, _ -> }, { _, _ -> }, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1200) @Composable private fun SeasonsLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SeasonsSample(true) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430, heightDp = 1000) @Composable private fun SeasonsDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SeasonsSample(false) } }
