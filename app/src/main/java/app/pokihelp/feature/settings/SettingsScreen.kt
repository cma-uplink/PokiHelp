package app.pokihelp.feature.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.AppIdentity
import app.pokihelp.BuildConfig
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.SettingsDamage
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.notify.Notifier
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.feature.datastatus.DATA_STATUS_TITLE
import app.pokihelp.feature.firstrun.SHOW_TOUR_AGAIN
import app.pokihelp.feature.firstrun.SHOW_TOUR_AGAIN_SUBTITLE
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.ui.LocalAppContainer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SettingsLine
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.datastatus.dataStatusLine
import app.pokihelp.feature.datastatus.dayAndTime
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.PANE_MIN_WIDTH
import app.pokihelp.ui.SubTopBar
import app.pokihelp.ui.paneLayoutFor
import app.pokihelp.core.designsystem.components.PixelVerticalDivider






private val themeLabels = listOf("System", "Light", "Dark")

/** The groups of Settings; on a tablet the list at the left. */
enum class SettingsSection(val title: String, val icon: IconMeaning) {
    Appearance("Appearance", IconMeaning.Appearance), Suggestions("Suggestions", IconMeaning.Suggestions), Alerts("Alerts", IconMeaning.Backup),
    Data("Data", IconMeaning.GameData), About("About", IconMeaning.App),
}

/** The pages Settings opens: a page of their own on a phone, the right pane on a tablet. */
enum class SettingsDetail { DontSuggest, DataStatus, LastCrash, Terms, Privacy, Credits }

/** Everything the rows show. */
data class SettingsState(
    val theme: ThemeMode = ThemeMode.SYSTEM, val format: BattleFormat = BattleFormat.DOUBLES, val proMode: Boolean = false,
    val reducedMotion: Boolean = false, val haptics: Boolean = true, val sounds: Boolean = false, val mascot: MascotSetting = MascotSetting.LIVELY,
    val pictures: OfflineStatus = offlineStatus(SpriteProgress()),
    /** What the "Don't suggest" list holds; null while it loads. */
    val blocks: BlocksState? = null,
    val notify: Set<NotifyKind> = emptySet(), val notifyBlocked: Boolean = false,
    val dataText: String = "Loading…", val dataCheck: DataCheckState = DataCheckState.Idle,
    /** The dataVersion of newer data that Load would put in use. */
    val dataFound: Long? = null, val dataStatus: String = "",
    val versionName: String = "", val updaterEnabled: Boolean = true, val update: UpdateState = UpdateState.Idle,
    /** "24 Dec, 21:14"; null without a crash log. */
    val lastCrash: String? = null, val damage: SettingsDamage = SettingsDamage.NONE,
)

/** Everything the rows do. */
class SettingsActions(
    val onTheme: (ThemeMode) -> Unit = {}, val onFormat: (BattleFormat) -> Unit = {}, val onProMode: (Boolean) -> Unit = {},
    val onReducedMotion: (Boolean) -> Unit = {}, val onHaptics: (Boolean) -> Unit = {}, val onSounds: (Boolean) -> Unit = {}, val onMascot: (MascotSetting) -> Unit = {},
    val onDownloadPictures: () -> Unit = {}, val onStopPictures: () -> Unit = {},
    val onNotify: (NotifyKind, Boolean) -> Unit = { _, _ -> }, val onNotificationSettings: () -> Unit = {},
    val onCheckData: () -> Unit = {}, val onBackup: () -> Unit = {}, val onCheckApp: () -> Unit = {}, val onOpenUpdate: () -> Unit = {},
    val onShowTour: () -> Unit = {}, val onFeedback: () -> Unit = {}, val onOpen: (SettingsDetail) -> Unit = {}, val onStartFresh: suspend () -> Boolean = { false },
)

/** Settings: one list on a phone, the groups beside their rows on a tablet. [onOpen] opens a page on a phone; [detail] draws the same page in the right pane. */
@Composable
fun SettingsScreen(
    vm: SettingsViewModel, data: GameData?, modifier: Modifier = Modifier, onBack: () -> Unit, onOpen: (SettingsDetail) -> Unit,
    onOpenUpdate: () -> Unit, onAppCheckAsked: () -> Unit, detail: @Composable (SettingsDetail, () -> Unit) -> Unit,
) {
    val container = LocalAppContainer.current
    val theme by vm.prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val format by vm.prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val reducedMotion by vm.prefs.reducedMotion.collectAsStateWithLifecycle(false)
    val haptics by vm.prefs.haptics.collectAsStateWithLifecycle(true)
    val sounds by vm.prefs.sounds.collectAsStateWithLifecycle(false)
    val mascot by vm.prefs.mascot.collectAsStateWithLifecycle(MascotSetting.LIVELY)
    val dataCheck by vm.dataCheck.collectAsStateWithLifecycle()
    val dataFound by vm.dataFound.collectAsStateWithLifecycle()
    val blocks by container.blocks.state.collectAsStateWithLifecycle(null)
    val update by vm.updates.state.collectAsStateWithLifecycle()
    val pictures by vm.offlinePictures.collectAsStateWithLifecycle()
    val proMode by vm.prefs.proMode.collectAsStateWithLifecycle(false)
    val damage by vm.prefs.damage.collectAsStateWithLifecycle(SettingsDamage.NONE)
    val notifyUpdate by vm.prefs.notifyUpdate.collectAsStateWithLifecycle(false)
    val notifyRegulation by vm.prefs.notifyRegulation.collectAsStateWithLifecycle(false)
    val notifyWatchlist by vm.prefs.notifyWatchlist.collectAsStateWithLifecycle(false)
    val notifyTeams by vm.prefs.notifyTeams.collectAsStateWithLifecycle(false)
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val doubles = format == BattleFormat.DOUBLES
    val dataStatus by produceState("", usage, doubles) { value = dataStatusLine(container.meta.liveCacheInfo(doubles), usage, doubles, System.currentTimeMillis()) }
    val crash = rememberLastCrash().value
    val alerts = rememberAlertsFlow(vm)
    var feedback by rememberSaveable { mutableStateOf(false) }
    val openIssue = rememberIssueOpener(vm::say) // here, not in the sheet: the sheet closes before the link opens
    val on = setOfNotNull(
        NotifyKind.UPDATE.takeIf { notifyUpdate }, NotifyKind.REGULATION.takeIf { notifyRegulation }, NotifyKind.WATCHLIST.takeIf { notifyWatchlist }, NotifyKind.TEAMS.takeIf { notifyTeams },
    )
    SettingsLayout(
        SettingsState(
            theme, format, proMode, reducedMotion, haptics, sounds, mascot, offlineStatus(pictures), blocks, on, alerts.blocked(on.isNotEmpty()),
            data?.let { dataVersionText(it.dataVersion, it.regulation) } ?: "Loading…", dataCheck, dataFound, dataStatus,
            BuildConfig.VERSION_NAME, BuildConfig.UPDATER_ENABLED, update, crash?.let { dayAndTime(it.atMs, System.currentTimeMillis()) }, damage,
        ),
        SettingsActions(
            vm::setTheme, vm::setFormat, vm::setProMode, vm::setReducedMotion, vm::setHaptics, vm::setSounds, vm::setMascot,
            vm::downloadPicturesNow, vm::stopPictures, alerts.onChange, alerts.openSettings,
            vm::checkData, container.backup::open, { vm.updates.check(force = true); onAppCheckAsked() }, onOpenUpdate,
            vm::showTourAgain, { feedback = true }, onOpen, vm.prefs::startFresh,
        ),
        onBack, modifier, detail,
    )
    if (feedback) FeedbackSheet(BuildConfig.VERSION_NAME, openIssue, crash?.text) { feedback = false }
}

/** What the Alerts group needs from the system: the permission flow, and whether notifications are blocked. */
internal class AlertsFlow(val onChange: (NotifyKind, Boolean) -> Unit, val blocked: (anyOn: Boolean) -> Boolean, val openSettings: () -> Unit)

/**
 * Turning a switch on asks for POST_NOTIFICATIONS first (Android 13+). Denied, or notifications blocked in system settings: the
 * switch still keeps what the user chose, and the group's first row says that notifications are off, with a way to open the
 * system's settings. Reads the state again on resume, so coming back from there clears that row.
 */
@Composable
private fun rememberAlertsFlow(vm: SettingsViewModel): AlertsFlow {
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(Notifier.canNotify(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        canNotify = Notifier.canNotify(context)
        if (canNotify) denied = false
        onPauseOrDispose { }
    }
    fun apply(kind: NotifyKind, on: Boolean) = when (kind) {
        NotifyKind.UPDATE -> vm.setNotifyUpdate(on)
        NotifyKind.REGULATION -> vm.setNotifyRegulation(on)
        NotifyKind.WATCHLIST -> vm.setNotifyWatchlist(on)
        NotifyKind.TEAMS -> vm.setNotifyTeams(on)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val kind = asking?.let { n -> NotifyKind.entries.firstOrNull { it.name == n } }
        asking = null
        canNotify = Notifier.canNotify(context)
        denied = !(granted && canNotify)
        if (kind != null) apply(kind, true)
    }
    return AlertsFlow(
        onChange = { kind, on ->
            when {
                !on -> apply(kind, false)
                Notifier.needsPermission(context) -> { asking = kind.name; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                Notifier.canNotify(context) -> { canNotify = true; denied = false; apply(kind, true) }
                else -> { denied = true; apply(kind, true) } // blocked in the system's settings: the first row says so
            }
        },
        blocked = { anyOn -> denied || (anyOn && !canNotify) },
        openSettings = { Notifier.openSettings(context) },
    )
}

/** The list, or on a wide window (as every list with a page beside it) the groups at the left and [detail] or a group's rows at the right. */
@Composable
internal fun SettingsLayout(
    state: SettingsState, actions: SettingsActions, onBack: () -> Unit, modifier: Modifier = Modifier, detail: @Composable (SettingsDetail, () -> Unit) -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    if (!paneLayoutFor(LocalWidthClass.current, maxWidth, LocalWindowHeight.current).two) {
        SettingsPage(SETTINGS_TITLE, onBack, help = SETTINGS_HELP) { SettingsContent(state, actions) }
        return@BoxWithConstraints
    }
    var section by rememberSaveable { mutableStateOf(SettingsSection.Appearance) }
    var open by rememberSaveable { mutableStateOf<SettingsDetail?>(null) }
    val inPane = SettingsActions(
        actions.onTheme, actions.onFormat, actions.onProMode, actions.onReducedMotion, actions.onHaptics, actions.onSounds, actions.onMascot,
        actions.onDownloadPictures, actions.onStopPictures, actions.onNotify, actions.onNotificationSettings, actions.onCheckData, actions.onBackup,
        actions.onCheckApp, actions.onOpenUpdate, actions.onShowTour, actions.onFeedback, { open = it }, actions.onStartFresh,
    )
    BackHandler(enabled = open != null) { open = null }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(PANE_MIN_WIDTH).fillMaxHeight()) {
            SubTopBar(SETTINGS_TITLE, SETTINGS_HELP, onBack = onBack)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup()) {
                SettingsSection.entries.forEach { s -> SectionRow(s, s == section) { section = s; open = null } }
            }
        }
        PixelVerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            CompositionLocalProvider(LocalPageBeside provides true) {
                val shown = open
                if (shown != null) detail(shown) { open = null }
                else SettingsPage(section.title, null) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = settingsPadding()) {
                        damageItem(state, actions)
                        item(key = section) { SectionRows(section, state, inPane) }
                        if (section == SettingsSection.About) item { LegalLine() }
                    }
                }
            }
        }
    }
}

/** A group in the tablet's list: 48dp, the selection's ink with its notch while its rows show. */
@Composable
private fun SectionRow(s: SettingsSection, selected: Boolean, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.fillMaxWidth().semantics { this.selected = selected; role = Role.Tab }, shape = PixelShapes.c4, color = if (selected) pick.fill else Color.Transparent,
        contentColor = if (selected) pick.content else c.onSurface, border = if (selected) pick.fill else Color.Transparent, onClick = onClick, role = null,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { AppIcon(s.icon, null, size = AppIconSize.section, onSelection = selected) }
            Text(s.title, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            if (!selected) PixelGlyph(Glyphs.chevronRight, tint = c.onSurfaceVariant)
        }
        if (selected) SelectedNotch(pick.notch)
    }
}

/** Every group under its label, in one list. */
@Composable
fun SettingsContent(state: SettingsState, actions: SettingsActions, modifier: Modifier = Modifier) = LazyColumn(modifier.fillMaxSize(), contentPadding = settingsPadding()) {
    damageItem(state, actions)
    SettingsSection.entries.forEachIndexed { i, s ->
        item(key = s) {
            Column(Modifier.padding(top = if (i == 0) 4.dp else 16.dp)) {
                SectionLabel(s.title, icon = s.icon)
                SectionRows(s, state, actions)
            }
        }
    }
    item { LegalLine() }
}

/** Settings that can't be read: what that costs, and the way out. */
private fun LazyListScope.damageItem(state: SettingsState, actions: SettingsActions) {
    val removes = settingsFreshRemoves(state.damage) ?: return
    item {
        val calcs = state.damage == SettingsDamage.SAVED_CALCS
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (calcs) "Your saved calcs can't be read, so calcs can't be saved." else "Your settings can't be read, so changes can't be saved.",
                style = MaterialTheme.pokiType.body,
            )
            StartFreshButton(if (calcs) "saved calcs" else "settings", removes, actions.onStartFresh)
        }
    }
}

@Composable
internal fun SectionRows(section: SettingsSection, state: SettingsState, actions: SettingsActions) = Column(Modifier.fillMaxWidth()) {
    when (section) {
        SettingsSection.Appearance -> AppearanceRows(state, actions)
        SettingsSection.Suggestions -> LinkSettingRow(DONT_SUGGEST, state.blocks?.let(::blocksLine) ?: "Loading…") { actions.onOpen(SettingsDetail.DontSuggest) }
        SettingsSection.Alerts -> AlertRows(state, actions)
        SettingsSection.Data -> {
            DataVersionRow(state.dataText, state.dataCheck, state.dataFound, actions.onCheckData)
            // Every source, live or saved, how old, with a Try again that keeps the load limits.
            LinkSettingRow(DATA_STATUS_TITLE, state.dataStatus) { actions.onOpen(SettingsDetail.DataStatus) }
            LinkSettingRow("Backup", "Save or restore your teams", actions.onBackup)
        }
        SettingsSection.About -> {
            VersionRow(state.versionName, state.updaterEnabled, state.update, actions.onCheckApp, actions.onOpenUpdate)
            LinkSettingRow(SHOW_TOUR_AGAIN, null, actions.onShowTour)
            LinkSettingRow(FEEDBACK_ROW_TITLE, FEEDBACK_ROW_SUBTITLE, actions.onFeedback)
            if (state.lastCrash != null) LinkSettingRow(LAST_CRASH_TITLE, state.lastCrash) { actions.onOpen(SettingsDetail.LastCrash) }
            LinkSettingRow("Terms", "Plain-language terms of use") { actions.onOpen(SettingsDetail.Terms) }
            LinkSettingRow("Privacy", "What the app sends, and to whom") { actions.onOpen(SettingsDetail.Privacy) }
            LinkSettingRow(CREDITS_TITLE, "Data, icons and fonts") { actions.onOpen(SettingsDetail.Credits) }
        }
    }
}

@Composable
private fun AppearanceRows(s: SettingsState, a: SettingsActions) {
    // Pro mode changes every screen, so it leads the group.
    if (PRO_MODE_READY) SwitchSettingRow("Pro mode", PRO_MODE_SUBTITLE, s.proMode, a.onProMode)
    ChoiceSettingRow("Theme", themeLabels, s.theme.ordinal, 216.dp) { a.onTheme(ThemeMode.entries[it]) }
    ChoiceSettingRow("Default format", listOf("Doubles", "Singles"), s.format.ordinal, 168.dp) { a.onFormat(BattleFormat.entries[it]) }
    SwitchSettingRow("Reduce motion", REDUCE_MOTION_SUBTITLE, s.reducedMotion, a.onReducedMotion)
    SwitchSettingRow("Haptics", "Short taps when you press, switch or pick", s.haptics, a.onHaptics)
    SwitchSettingRow("Sounds", "8-bit blips. Follows silent mode", s.sounds, a.onSounds)
    ChoiceSettingRow("Mascot", mascotLabels, s.mascot.ordinal, 200.dp) { a.onMascot(MascotSetting.entries[it]) }
    OfflinePicturesRow(s.pictures, a.onDownloadPictures, a.onStopPictures)
}

@Composable
private fun AlertRows(s: SettingsState, a: SettingsActions) {
    if (s.notifyBlocked) ActionSettingRow(
        "Notifications are off", "Allow them in Android", SettingButton("Open settings", a.onNotificationSettings, "Open notification settings"), RowMark.Look,
    )
    @Composable fun row(kind: NotifyKind, title: String, caption: String) = SwitchSettingRow(title, caption, kind in s.notify) { a.onNotify(kind, it) }
    if (s.updaterEnabled) row(NotifyKind.UPDATE, "New version", "When a new ${AppIdentity.APP_NAME} is out") // debug builds have no updater to announce
    row(NotifyKind.REGULATION, "New regulation", "When a new regulation starts")
    row(NotifyKind.WATCHLIST, "Watchlist", "Big rank moves, plus a Monday summary")
    row(NotifyKind.TEAMS, "Team alerts", "A new top threat a team can't answer")
}

/** What is still missing, or how far a download is with its bar. The download itself goes on when Settings closes. */
@Composable
internal fun OfflinePicturesRow(status: OfflineStatus, onDownload: () -> Unit, onStop: () -> Unit) {
    val button = when {
        status.canStop -> SettingButton("Stop", onStop, "Stop downloading pictures")
        status.canDownload -> SettingButton("Download", onDownload, "Download the pictures")
        else -> null
    }
    val p = status.progress
    if (p == null) { ActionSettingRow("Offline pictures", status.text, button, RowMark.Good.takeIf { status.saved }); return }
    SettingsLine("Offline pictures", caption = p.text, under = { PixelProgressBar(p.fraction, Modifier.padding(top = 2.dp, bottom = 8.dp)) }) {
        Text("${p.percent}%", style = MaterialTheme.pokiType.cardTitle)
        if (button != null) SettingButtonView(button)
    }
}

/** Every check ends in words in the row: up to date, new data with Load, or a failure with Try again. */
@Composable
internal fun DataVersionRow(dataText: String, state: DataCheckState, found: Long?, onCheck: () -> Unit) {
    val title = "Data version"
    when {
        state == DataCheckState.Checking -> ActionSettingRow(title, CHECKING, SettingButton(if (found != null) "Load" else "Check data", {}, CHECKING, busy = true))
        state == DataCheckState.Failed -> ActionSettingRow(title, if (found != null) "Could not load" else COULD_NOT_CHECK, SettingButton("Try again", onCheck, "Check for data update again"), RowMark.Look)
        found != null -> ActionSettingRow(title, foundText(found), SettingButton("Load", onCheck, "Load the new data"), RowMark.New)
        else -> ActionSettingRow(title, dataCheckText(state, dataText), SettingButton("Check data", onCheck, "Check for data update"), RowMark.Good.takeIf { state != DataCheckState.Idle })
    }
}

private const val CHECKING = "Checking…"
private const val COULD_NOT_CHECK = "Could not check"

/** The caption while nothing is wrong: the version, with how the last check ended before it. */
internal fun dataCheckText(state: DataCheckState, dataText: String): String = when (state) {
    DataCheckState.UpToDate -> "Up to date · $dataText"
    DataCheckState.Updated -> "Updated · $dataText"
    else -> dataText
}

/** "New data, 27 Dec" from the version's leading date, or "New data". */
internal fun foundText(version: Long): String = listOfNotNull("New data", versionDay(version)).joinToString()

@Composable
internal fun VersionRow(versionName: String, updaterEnabled: Boolean, state: UpdateState, onCheck: () -> Unit, onOpenUpdate: () -> Unit) {
    val title = "Version"
    val check = SettingButton("Check app", onCheck, "Check for app update")
    if (!updaterEnabled) return ActionSettingRow(title, aboutLine(versionName, false), null)
    when (state) {
        UpdateState.Idle -> ActionSettingRow(title, versionName, check)
        UpdateState.Checking -> ActionSettingRow(title, CHECKING, check.copy(spokenText = CHECKING, busy = true))
        UpdateState.UpToDate -> ActionSettingRow(title, "Up to date · $versionName", check, RowMark.Good)
        // Gold: the one main action on this screen. It opens the update dialog, which downloads and installs here.
        is UpdateState.Available -> ActionSettingRow(
            title, "${state.release.versionName} is available", SettingButton("Update now", onOpenUpdate, "Update ${AppIdentity.APP_NAME} now", primary = true), RowMark.New,
        )
        is UpdateState.Failed -> ActionSettingRow(title, COULD_NOT_CHECK, SettingButton("Try again", onCheck, "Check for app update again"), RowMark.Look)
    }
}

/** The end of Settings: what the app is not (the whole text is on the Credits page), and who makes it. */
@Composable
private fun LegalLine() = Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(shortDisclaimer(AppIdentity.APP_NAME), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("${AppIdentity.APP_NAME} by 14bit", style = MaterialTheme.pokiType.label)
}

internal const val SETTINGS_TITLE = "Settings"

/** In the Settings help: the job is best effort (the system may delay it); it never fetches sets. */
internal const val ALERTS_NOTE = "Checks about every 12 hours for a new version, a new regulation and new rankings. Uses little data."

/** In [MascotSetting] order: the row picks `MascotSetting.entries[index]`. */
internal val mascotLabels = listOf("Lively", "Quiet", "Off")

internal const val MASCOT_ROW_SUBTITLE = "Quiet: still, tips on tap"

/** Which wins, this or the top bar's pill: the help says so. */
internal const val DEFAULT_FORMAT_SUBTITLE = "The format the app opens in"
internal const val PRO_MODE_SUBTITLE = "Denser screens, more numbers"
internal const val REDUCE_MOTION_SUBTITLE = "No bobbing, count-up or slides"
/** The one GitHub row; the sheet's title is [SEND_FEEDBACK]. */
internal const val FEEDBACK_ROW_TITLE = "Send feedback or a bug"
internal const val FEEDBACK_ROW_SUBTITLE = "A bug, an idea or what you like"

/** "13 Dec" from a dataVersion's leading yyyymmdd (202612132); null when it doesn't start with a date. */
private fun versionDay(version: Long): String? {
    val date = version.toString().takeIf { it.length >= 8 }?.let { runCatching { java.time.LocalDate.parse(it.take(8), java.time.format.DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull() } ?: return null
    return "${date.dayOfMonth} ${date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)}"
}

/** "Reg M-D · built 13 Dec" for the data version; the raw number and the regulation when it doesn't start with a date. */
internal fun dataVersionText(version: Long, regulation: String): String =
    versionDay(version)?.let { "$regulation · built $it" } ?: "$version · $regulation"

/** What the rows' one-line captions leave out, behind the top bar's "?". */
internal val SETTINGS_HELP = HelpTopic(
    SETTINGS_TITLE,
    listOf(
        "Pro mode: Denser screens with more numbers. Text and buttons keep their size.",
        "Default format: $DEFAULT_FORMAT_SUBTITLE. Change any time from the pill at the top.",
        "Mascot: $MASCOT_ROW_SUBTITLE.",
        "Reduce motion: Off: animations on. On: no bobbing, count-up or slides",
        "$FEEDBACK_ROW_TITLE: Opens a GitHub issue in your browser. A problem report adds the app version, Android version and phone model. You check it and send it. Needs a GitHub account.",
        "Alerts: When a new ${AppIdentity.APP_NAME} is out. Tap to update. Watchlist: Big rank moves of your favourites and team Pokémon, plus a Monday summary. " +
            "Team alerts: When a saved team gets a new top threat it has no answer to.",
        ALERTS_NOTE,
        "$DONT_SUGGEST: The Pokémon, moves and items the app leaves out of its suggestions, for one team or every team. Scores don't change.",
        "Backup: One file with your teams, versions, My Pokémon, matches (with opponent names and notes), seasons, saved calcs, favorites, Don't suggest list and settings. " +
            "Restore only adds: what you saved on this phone stays.",
        "$SHOW_TOUR_AGAIN: $SHOW_TOUR_AGAIN_SUBTITLE",
    ),
)

@Composable
private fun SettingsPreview(state: SettingsState, dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface { SettingsContent(state.copy(dataText = "Reg M-D · built 13 Dec", dataStatus = "Live, updated 26 Dec 2026", versionName = "0.2.0"), SettingsActions()) }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1800) @Composable private fun SettingsNarrowLargeText() =
    SettingsPreview(SettingsState(pictures = offlineStatus(SpriteProgress(835, 1600, 10_276_045, running = true, bytesPerSec = 60_000, metered = true)), dataCheck = DataCheckState.Failed), false)
@Preview(showBackground = true, widthDp = 411, heightDp = 1600, backgroundColor = 0xFF121430) @Composable private fun SettingsDark() =
    SettingsPreview(SettingsState(pictures = offlineStatus(SpriteProgress(800, 800, 18_000_000, running = false))), true)

/** What Start fresh removes for [d], in words; null when nothing is damaged. */
fun settingsFreshRemoves(d: SettingsDamage): String? = when (d) {
    SettingsDamage.NONE -> null
    SettingsDamage.SAVED_CALCS -> "your saved calcs"
    SettingsDamage.WHOLE_FILE -> "your saved calcs, favorites, settings, recent calcs, recent Pokémon and recent searches"
}
