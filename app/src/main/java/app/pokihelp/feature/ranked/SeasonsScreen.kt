package app.pokihelp.feature.ranked

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.core.designsystem.components.PixelIconButton
import android.Manifest
import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.listSaver
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.pokihelp.core.data.GameJson
import app.pokihelp.feature.teams.StartFreshButton
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.home.seasonGoalParts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private val SeasonHelp = HelpTopic(
    "Season goals",
    listOf(
        "Set the season's dates and a few goals: a rating, a rank, wins, matches or a win rate.",
        "Wins, matches and win rate count the match log between the season's dates.",
        "Rating uses the newest one you logged here or with a match.",
    ),
    "Wins 18 of 30: 12 wins to go.",
)

const val NOTIFICATIONS_OFF = "Notifications are off for ${AppIdentity.APP_NAME}."

/** P8, route SEASONS. Flag: [RANKED_READY]. */
@Composable
fun SeasonsScreen(data: GameData, onOpenMatches: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val app = context.applicationContext
    val store = container.seasons
    val state by remember(store) { store.state }.collectAsStateWithLifecycle(null)
    val matchState by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var notifyOff by rememberSaveable { mutableStateOf(false) }
    // Rolls over at local midnight while the screen stays open.
    val today by produceState(LocalDate.now()) {
        while (true) {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((next - System.currentTimeMillis()).coerceAtLeast(1_000))
            value = LocalDate.now()
        }
    }
    // Notification settings can change while the user is away (the "Open settings" button): read them again on resume.
    var canNotify by remember { mutableStateOf(SeasonReminders.canNotify(app)) }
    LifecycleResumeEffect(Unit) { canNotify = SeasonReminders.canNotify(app); onPauseOrDispose { } }
    val s = state
    fun change(f: (List<Season>) -> List<Season>) = scope.launch {
        val ok = withContext(NonCancellable) { store.update(f).also { if (it) SeasonReminders.syncStored(app) } } // alarm follows the save
        if (!ok) snackbar.showResult("Couldn't save. Try again.", ResultKind.Failure)
    }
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
            s == null || matchState == null -> SkeletonPage(Modifier.padding(screenPadding()), sprite = false)
            s.error -> EmptyState(BittoPose.Error, "Couldn't read your seasons", "Nothing was changed. Try again later.", Modifier.padding(screenPadding())) { StartFreshButton("seasons", "your seasons, their goals and logged ratings", store::startFresh) }
            else -> SeasonsContent(
                s.seasons, matchState?.matches.orEmpty(), today, ZoneId.systemDefault(),
                notifyOff = !canNotify && (notifyOff || s.seasons.any { it.reminder }),
                onOpenSettings = { openNotificationSettings(context) },
                onChange = { change(it) },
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
@Serializable private data class AddGoal(val seasonId: String, val kind: GoalKind?) : SeasonSheet
@Serializable private data class GoalMenu(val seasonId: String, val goal: Goal) : SeasonSheet
@Serializable private data class SeasonMenu(val season: Season) : SeasonSheet
@Serializable private data class DeleteGoal(val seasonId: String, val goal: Goal) : SeasonSheet
@Serializable private data class DeleteSeason(val season: Season) : SeasonSheet

private val SheetSaver = listSaver<SeasonSheet?, String>(
    save = { s -> listOfNotNull(s?.let { GameJson.encodeToString(SeasonSheet.serializer(), it) }) },
    restore = { l -> l.firstOrNull()?.let { runCatching { GameJson.decodeFromString(SeasonSheet.serializer(), it) }.getOrNull() } },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeasonsContent(
    seasons: List<Season>, matches: List<MatchRecord>, today: LocalDate, zone: ZoneId, notifyOff: Boolean, onOpenSettings: () -> Unit,
    onChange: ((List<Season>) -> List<Season>) -> Unit, onReminder: (id: String, on: Boolean) -> Unit, onOpenMatches: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    var sheet by rememberSaveable(stateSaver = SheetSaver) { mutableStateOf<SeasonSheet?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }
    var showOthers by rememberSaveable { mutableStateOf(false) }
    val current = currentSeason(seasons, today)
    val others = seasons.filter { it.id != current?.id }.sortedByDescending { it.startDate }
    fun edit(id: String, f: (Season) -> Season) = onChange { list -> list.map { if (it.id == id) f(it) else it } }
    fun newSeason() { sheet = EditSeason(defaultSeason(today, UUID.randomUUID().toString()), isNew = true) }
    Column(
        modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        HelpInTopBar(SeasonHelp)
        if (current == null) SectionCard("No season running") {
            Text("Start a season to set goals for it.", style = t.body)
            PixelButton("New season", { newSeason() }, Modifier.fillMaxWidth(), icon = PixelIcons.plus)
        } else PixelCard(
            Modifier.fillMaxWidth(), kind = CardKind.Hero, band = MaterialTheme.pokiColors.value,
            contentPadding = PaddingValues(start = 18.dp, top = 8.dp, end = 12.dp, bottom = 12.dp), contentGap = 8.dp,
        ) {
            val inSeason = seasonMatches(current, matches, zone)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(current.name, Modifier.semantics { heading() }, style = t.title)
                    Text("${daysLeftText(current, today)} · ${dateText(current.startDate, today)} to ${dateText(current.endDate, today)}", style = t.body, color = c.onSurfaceVariant)
                }
                PixelIconButton(ShareIcons.more, "More for ${current.name}", { more = true })
            }
            if (current.goals.isEmpty()) Text("No goals yet. Add one to track it here.", style = t.body, color = c.onSurfaceVariant)
            current.goals.forEach { g ->
                val p = goalProgress(g, current, inSeason)
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { sheet = GoalMenu(current.id, g) }
                        .semantics(mergeDescendants = true) { contentDescription = p.text + if (p.done) ", Done" else "" },
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    // The label, then its value with the number big (Q119); the whole text stays for TalkBack.
                    val (label, rest) = seasonGoalParts(p.text)
                    val (number, tail) = goalValueParts(rest)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Bottom) {
                        OneLineText(label, Modifier.weight(1f), t.body.copy(fontWeight = FontWeight.SemiBold))
                        if (rest.isNotEmpty()) Text(
                            buildAnnotatedString {
                                if (number.isNotEmpty()) withStyle(t.numberMid.toSpanStyle()) { append(number) }
                                if (tail.isNotEmpty()) withStyle(t.body.toSpanStyle().copy(color = c.onSurfaceVariant)) { append(if (number.isNotEmpty()) " " else ""); append(tail) }
                            },
                            Modifier.weight(1.5f, fill = false), textAlign = TextAlign.End,
                        )
                    }
                    if (p.done) StatusBadge("Done", PixelIcons.check, StatusTone.GOOD)
                    PixelProgressBar(p.fraction, Modifier.fillMaxWidth())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Log rating", { sheet = LogRating(current.id) }, Modifier.weight(1f), shorter = listOf("Rating"))
                PixelButton("Add goal", { sheet = AddGoal(current.id, null) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, shorter = listOf("Goal"))
            }
            if (more) ActionSheet(current.name, listOf(
                SheetAction("Edit season", PixelIcons.calendar, "Its name and dates") { sheet = EditSeason(current, isNew = false) },
                SheetAction("New season", PixelIcons.plus, "Start another one") { newSeason() },
            )) { more = false }
        }
        if (current != null) SectionCard(null) {
            SwitchRow("Weekly reminder", "Sundays at 18:00 with what is left to do.", current.reminder) { onReminder(current.id, it) }
            if (notifyOff) {
                StatusBadge(NOTIFICATIONS_OFF, PixelIcons.warn, StatusTone.WARN)
                PixelButton("Open settings", onOpenSettings, style = PixelButtonStyle.Secondary, spokenText = "Open notification settings")
            }
        }
        PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), contentGap = 0.dp) {
            ToolLinkRow(IconMeaning.MatchLog, "Match log", "Match log", onOpenMatches)
        }
        if (others.isNotEmpty()) SectionCard("Other seasons") {
            PixelButton(
                if (showOthers) "Hide" else "Show ${others.size}", { showOthers = !showOthers }, Modifier.fillMaxWidth(),
                style = PixelButtonStyle.Secondary, icon = if (showOthers) PixelIcons.chevronUp else PixelIcons.chevronDown,
                spokenText = if (showOthers) "Hide other seasons" else "Show ${others.size} other seasons",
            )
            if (showOthers) others.forEach { o ->
                val inSeason = seasonMatches(o, matches, zone)
                val done = o.goals.count { goalProgress(it, o, inSeason).done }
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { sheet = SeasonMenu(o) }.semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(o.name, style = t.body)
                    Text(
                        "${daysLeftText(o, today)} · ${headerText(winLoss(inSeason))}" + if (o.goals.isNotEmpty()) " · $done of ${o.goals.size} goals done" else "",
                        style = t.numberDense, color = c.onSurfaceVariant,
                    )
                }
            }
        }
    }

    when (val sh = sheet) {
        null -> {}
        is EditSeason -> SeasonEditSheet(sh.season, sh.isNew, { name, start, end ->
            // Only name and dates come from the sheet, merged into the season as stored now.
            if (sh.isNew) onChange { list -> list + sh.season.copy(name = name, start = start, end = end) }
            else edit(sh.season.id) { it.copy(name = name, start = start, end = end) }
            sheet = null
        }) { sheet = null }
        is LogRating -> NumberSheet("Log rating", "Rating", "Your rating now", 1..99_999, { v ->
            edit(sh.seasonId) { it.copy(ratings = it.ratings + RatingPoint(System.currentTimeMillis(), v)) }; sheet = null
        }) { sheet = null }
        is AddGoal -> if (sh.kind == null) ActionSheet("Add goal", GoalKind.entries.map { k ->
            SheetAction(k.label, if (k == GoalKind.RANK) PixelIcons.starFilled else PixelIcons.trophy, goalDetail(k)) { sheet = AddGoal(sh.seasonId, k) }
        }) { sheet = null }
        else if (sh.kind == GoalKind.RANK) TextSheet("Reach rank", "Rank, as the game shows it", { text ->
            edit(sh.seasonId) { it.copy(goals = it.goals + Goal(UUID.randomUUID().toString(), GoalKind.RANK, label = text)) }; sheet = null
        }) { sheet = null }
        else NumberSheet(sh.kind.label, goalHint(sh.kind), goalHint(sh.kind), goalRange(sh.kind), { v ->
            edit(sh.seasonId) { it.copy(goals = it.goals + Goal(UUID.randomUUID().toString(), sh.kind, target = v)) }; sheet = null
        }) { sheet = null }
        is GoalMenu -> ActionSheet(goalTitle(sh.goal), listOfNotNull(
            if (sh.goal.kind == GoalKind.RANK) SheetAction(if (sh.goal.done) "Mark not done" else "Mark done", PixelIcons.check) {
                edit(sh.seasonId) { s -> s.copy(goals = s.goals.map { if (it.id == sh.goal.id) it.copy(done = !it.done) else it }) }
            } else null,
            SheetAction("Delete goal", PixelIcons.cross, null, null, destructive = true) { sheet = DeleteGoal(sh.seasonId, sh.goal) },
        )) { sheet = null }
        is DeleteGoal -> ActionSheet("Delete this goal?", listOf(
            SheetAction("Delete", PixelIcons.cross, goalTitle(sh.goal), null, destructive = true) { edit(sh.seasonId) { s -> s.copy(goals = s.goals.filter { it.id != sh.goal.id }) } },
        )) { sheet = null }
        is DeleteSeason -> ActionSheet("Delete ${sh.season.name}?", listOf(
            SheetAction("Delete", PixelIcons.cross, "Its goals and logged ratings go too. Matches stay in the log.", null, destructive = true) { onChange { list -> list.filter { it.id != sh.season.id } } },
        )) { sheet = null }
        is SeasonMenu -> ActionSheet(sh.season.name, listOf(
            SheetAction("Edit season", PixelIcons.calendar) { sheet = EditSeason(sh.season, isNew = false) },
            SheetAction("Delete season", PixelIcons.cross, "Asks first. Matches stay in the log.", null, destructive = true) { sheet = DeleteSeason(sh.season) },
        )) { sheet = null }
    }
}

private fun goalDetail(k: GoalKind) = when (k) {
    GoalKind.RATING -> "A rating to reach this season."
    GoalKind.RANK -> "A rank name; tick it when you get there."
    GoalKind.WINS -> "Wins logged this season."
    GoalKind.MATCHES -> "Matches logged this season."
    GoalKind.WIN_RATE -> "A win rate over at least $WIN_RATE_MIN_MATCHES matches."
}
private fun goalHint(k: GoalKind) = when (k) {
    GoalKind.RATING -> "Rating, for example 1700"
    GoalKind.WINS -> "Wins, for example 30"
    GoalKind.MATCHES -> "Matches, for example 50"
    GoalKind.WIN_RATE -> "Percent, for example 60"
    GoalKind.RANK -> "Rank"
}
private fun goalRange(k: GoalKind) = if (k == GoalKind.WIN_RATE) 1..100 else 1..99_999
private fun goalTitle(g: Goal) = if (g.kind == GoalKind.RANK) "Rank ${g.label}" else if (g.kind == GoalKind.WIN_RATE) "Win rate ${g.target}%" else "${g.kind.label} ${g.target}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetBody(title: String, content: @Composable () -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    content()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NumberSheet(title: String, label: String, placeholder: String, range: IntRange, onSave: (Int) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    var text by rememberSaveable { mutableStateOf("") }
    val v = text.toIntOrNull()?.takeIf { it in range }
    SheetBody(title) {
        PixelTextBox(text, { text = it.filter(Char::isDigit).take(5) }, label, placeholder, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (text.isNotEmpty() && v == null) Text("Enter ${range.first} to ${String.format(java.util.Locale.US, "%,d", range.last)}.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.error)
        PixelButton("Save", { v?.let(onSave) }, Modifier.fillMaxWidth(), enabled = v != null, icon = PixelIcons.check)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextSheet(title: String, label: String, onSave: (String) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    var text by rememberSaveable { mutableStateOf("") }
    SheetBody(title) {
        PixelTextBox(text, { text = it.take(RANK_TEXT_MAX) }, label, label)
        PixelButton("Save", { onSave(text.trim()) }, Modifier.fillMaxWidth(), enabled = text.isNotBlank(), icon = PixelIcons.check)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeasonEditSheet(initial: Season, isNew: Boolean, onSave: (name: String, start: String, end: String) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var end by rememberSaveable { mutableStateOf(initial.end) }
    val today = remember { LocalDate.now() }
    val problem = seasonDatesProblem(LocalDate.parse(start), LocalDate.parse(end))
    fun pick(value: String, set: (String) -> Unit) {
        val d = LocalDate.parse(value)
        DatePickerDialog(context, { _, y, m, dd -> set(LocalDate.of(y, m + 1, dd).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
    SheetBody(if (isNew) "New season" else "Edit season") {
        PixelTextBox(name, { name = it.take(SEASON_NAME_MAX) }, "Season name", "Season name")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            Text("Starts", style = MaterialTheme.pokiType.body)
            PixelButton(dateText(LocalDate.parse(start), today), { pick(start) { start = it } }, style = PixelButtonStyle.Secondary, icon = PixelIcons.calendar, spokenText = "Starts ${dateText(LocalDate.parse(start), today)}. Change")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            Text("Ends", style = MaterialTheme.pokiType.body)
            PixelButton(dateText(LocalDate.parse(end), today), { pick(end) { end = it } }, style = PixelButtonStyle.Secondary, icon = PixelIcons.calendar, spokenText = "Ends ${dateText(LocalDate.parse(end), today)}. Change")
        }
        if (problem != null) StatusBadge(problem, PixelIcons.warn, StatusTone.BAD)
        HonestyNote("Use the dates the game shows. Both days count.")
        PixelButton("Save", { onSave(name.trim().ifEmpty { initial.name }, start, end) }, Modifier.fillMaxWidth(), enabled = problem == null, icon = PixelIcons.check)
    }
}

private val previewSeason = Season(
    "s", "Season Dec 2026", "2026-12-01", "2026-12-31",
    goals = listOf(Goal("a", GoalKind.RATING, 1_700), Goal("b", GoalKind.WINS, 30), Goal("c", GoalKind.WIN_RATE, 60), Goal("d", GoalKind.RANK, label = "Master", done = true)),
    ratings = listOf(RatingPoint(1, 1_540)), reminder = true,
)

@Composable private fun SeasonsSample(notifyOff: Boolean) = SeasonsContent(
    listOf(previewSeason, previewSeason.copy(id = "o", name = "Season Nov 2026", start = "2026-11-01", end = "2026-11-30")),
    emptyList(), LocalDate.parse("2026-12-19"), ZoneId.of("UTC"), notifyOff, {}, {}, { _, _ -> }, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1200) @Composable private fun SeasonsLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SeasonsSample(true) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430, heightDp = 1000) @Composable private fun SeasonsDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SeasonsSample(false) } }
