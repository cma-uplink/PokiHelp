package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StatusMark
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.pokihelp.core.notify.Notifier
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.SettingsDamage
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.datastatus.DATA_STATUS_TITLE
import app.pokihelp.feature.datastatus.LocalOpenDataStatus
import app.pokihelp.feature.firstrun.SHOW_TOUR_AGAIN
import app.pokihelp.feature.firstrun.SHOW_TOUR_AGAIN_SUBTITLE


import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.teams.PixelTextBox
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.widthIn
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.pokiType

import app.pokihelp.core.designsystem.components.PixelButtonStyle

import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.feature.ranked.OneLineText
import kotlinx.coroutines.flow.map
import app.pokihelp.ui.LocalAppContainer

import androidx.compose.foundation.layout.Arrangement
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.BuildConfig
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.feature.home.UPDATE_HOW_TO
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding

private val themeLabels = listOf("System", "Light", "Dark")

@Composable
fun SettingsScreen(
    vm: SettingsViewModel, data: GameData?, modifier: Modifier = Modifier, onOpenTerms: () -> Unit = {}, onOpenPrivacy: () -> Unit = {},
    onOpenUpdate: () -> Unit, onAppCheckAsked: () -> Unit,
) {
    val theme by vm.prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val format by vm.prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val reducedMotion by vm.prefs.reducedMotion.collectAsStateWithLifecycle(false)
    val haptics by vm.prefs.haptics.collectAsStateWithLifecycle(true)
    val sounds by vm.prefs.sounds.collectAsStateWithLifecycle(false)
    val mascot by vm.prefs.mascot.collectAsStateWithLifecycle(MascotSetting.LIVELY)
    val dataCheck by vm.dataCheck.collectAsStateWithLifecycle()
    val container = LocalAppContainer.current
    val blocks by container.blocks.state.collectAsStateWithLifecycle(null)
    var listOpen by rememberSaveable { mutableStateOf(false) }
    val update by vm.updates.state.collectAsStateWithLifecycle()
    val pictures by vm.offlinePictures.collectAsStateWithLifecycle()
    val proMode by vm.prefs.proMode.collectAsStateWithLifecycle(false)
    val damage by vm.prefs.damage.collectAsStateWithLifecycle(SettingsDamage.NONE)
    val notifyUpdate by vm.prefs.notifyUpdate.collectAsStateWithLifecycle(false)
    val notifyRegulation by vm.prefs.notifyRegulation.collectAsStateWithLifecycle(false)
    val notifyWatchlist by vm.prefs.notifyWatchlist.collectAsStateWithLifecycle(false)
    val notifyTeams by vm.prefs.notifyTeams.collectAsStateWithLifecycle(false)
    val alerts = rememberAlertsFlow(vm)
    SettingsContent(
        theme = theme, format = format,
        dataText = data?.let { dataVersionText(it.dataVersion, it.regulation) } ?: "Loading…",
        dataCheck = dataCheck, update = update, updaterEnabled = BuildConfig.UPDATER_ENABLED,
        versionName = BuildConfig.VERSION_NAME,
        onTheme = vm::setTheme, onFormat = vm::setFormat,
        onCheckData = vm::checkData, onCheckApp = { vm.updates.check(force = true); onAppCheckAsked() },
        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,
        haptics = haptics, onHaptics = vm::setHaptics, sounds = sounds, onSounds = vm::setSounds,
        pictures = offlineStatus(pictures), onDownloadPictures = vm::downloadPicturesNow, onStopPictures = vm::stopPictures,
        proMode = proMode, onProMode = vm::setProMode,
        onMessage = vm::say, damage = damage, onStartFresh = vm.prefs::startFresh,
        onOpenTerms = onOpenTerms, onOpenPrivacy = onOpenPrivacy,
        mascot = mascot, onMascot = vm::setMascot, onOpenUpdate = onOpenUpdate,
        notifyUpdate = notifyUpdate, notifyRegulation = notifyRegulation, notifyWatchlist = notifyWatchlist, notifyTeams = notifyTeams,
        onNotify = alerts.onChange, notifyBlocked = alerts.blocked(notifyUpdate || notifyRegulation || notifyWatchlist || notifyTeams),
        onOpenNotificationSettings = alerts.openSettings,
        onOpenDataStatus = LocalOpenDataStatus.current, onShowTour = vm::showTourAgain,
        blocksLine = blocks?.let(::blocksLine), onOpenBlocks = { listOpen = true },
    )
    val list = blocks
    if (listOpen && list != null) {
        val names by remember(container) { container.teams.teams.map { l -> l.takeUnless { it.error }?.teams?.associate { it.id to it.name } } }.collectAsStateWithLifecycle(null)
        BlocksDialog(data, list, names, container.blocks, vm::say) { listOpen = false }
    }
}

/** What the Alerts group needs from the system: the permission flow, and whether notifications are blocked. */
internal class AlertsFlow(val onChange: (NotifyKind, Boolean) -> Unit, val blocked: (anyOn: Boolean) -> Boolean, val openSettings: () -> Unit)

/**
 * Turning a switch on asks for POST_NOTIFICATIONS first (Android 13+). Denied, or notifications blocked in system settings: the
 * switch stays off and the group says why, with a way to open the system's notification settings. Reads the state again on resume,
 * so coming back from there clears the note.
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
        if (kind != null) { if (granted && canNotify) { denied = false; apply(kind, true) } else denied = true }
    }
    return AlertsFlow(
        onChange = { kind, on ->
            when {
                !on -> apply(kind, false)
                Notifier.needsPermission(context) -> { asking = kind.name; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                Notifier.canNotify(context) -> { canNotify = true; denied = false; apply(kind, true) }
                else -> denied = true // blocked in the system's settings: the switch stays off
            }
        },
        blocked = { anyOn -> denied || (anyOn && !canNotify) },
        openSettings = { Notifier.openSettings(context) },
    )
}

@Composable
fun SettingsContent(
    theme: ThemeMode, format: BattleFormat, dataText: String, dataCheck: DataCheckState,
    update: UpdateState, updaterEnabled: Boolean, versionName: String,
    onTheme: (ThemeMode) -> Unit, onFormat: (BattleFormat) -> Unit,
    onCheckData: () -> Unit, onCheckApp: () -> Unit,
    reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit,
    haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,
    pictures: OfflineStatus, onDownloadPictures: () -> Unit,
    modifier: Modifier = Modifier,
    proMode: Boolean = false, onProMode: (Boolean) -> Unit = {},
    onMessage: (String) -> Unit = {},
    damage: SettingsDamage = SettingsDamage.NONE, onStartFresh: suspend () -> Boolean = { false },
    onOpenTerms: () -> Unit = {}, onOpenPrivacy: () -> Unit = {},
    mascot: MascotSetting = MascotSetting.LIVELY, onMascot: (MascotSetting) -> Unit = {},
    onStopPictures: () -> Unit = {},
    onOpenUpdate: () -> Unit,
    notifyUpdate: Boolean = false, notifyRegulation: Boolean = false, notifyWatchlist: Boolean = false, notifyTeams: Boolean = false,
    onNotify: (NotifyKind, Boolean) -> Unit = { _, _ -> }, notifyBlocked: Boolean = false, onOpenNotificationSettings: () -> Unit = {},
    onOpenDataStatus: (() -> Unit)? = null, onShowTour: () -> Unit = {},
    /** Settings › Suggestions: what the "Don't suggest" list holds; null hides the group. */
    blocksLine: String? = null, onOpenBlocks: () -> Unit = {},
) {
    HelpInTopBar(SETTINGS_HELP) // wave 3 item 6: the rows keep one line each; the detail is behind the top bar's "?"
    LazyColumn(
        modifier, contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val wide = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()
        settingsFreshRemoves(damage)?.let { removes -> item {
            SettingsCard(wide) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (damage == SettingsDamage.SAVED_CALCS) "Your saved calcs can't be read, so calcs can't be saved." else "Your settings can't be read, so changes can't be saved.",
                        style = MaterialTheme.pokiType.body,
                    )
                    StartFreshButton(if (damage == SettingsDamage.SAVED_CALCS) "saved calcs" else "settings", removes, onStartFresh)
                }
            }
        } }
        item {
            SettingsGroup("Appearance", IconMeaning.Appearance, wide) {
                // B36: Pro mode changes every screen, so it leads the group.
                if (PRO_MODE_READY) {
                    SwitchSettingRow("Pro mode", PRO_MODE_SUBTITLE, proMode, onProMode)
                    PixelDivider()
                }
                ChoiceSettingRow("Theme", themeLabels, theme.ordinal, { onTheme(ThemeMode.entries[it]) })
                PixelDivider()
                ChoiceSettingRow("Default format", listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) })
                PixelDivider()
                SwitchSettingRow("Reduce motion", REDUCE_MOTION_SUBTITLE, reducedMotion, onReducedMotion)
                PixelDivider()
                SwitchSettingRow("Haptics", "Short taps when you press, switch or pick", haptics, onHaptics)
                PixelDivider()
                SwitchSettingRow("Sounds", "8-bit blips. Follows silent mode", sounds, onSounds)
                PixelDivider()
                ChoiceSettingRow("Mascot", mascotLabels, mascot.ordinal, { onMascot(MascotSetting.entries[it]) })
                PixelDivider()
                OfflinePicturesRow(pictures, onDownloadPictures, onStopPictures)
            }
        }
        // Wave 3 review §19: Appearance, Alerts, Data, About.
        item {
            SettingsGroup("Alerts", IconMeaning.Backup, wide) {
                if (updaterEnabled) { // debug builds have no updater to announce
                    SwitchSettingRow("New version", "When a new ${AppIdentity.APP_NAME} is out", notifyUpdate) { onNotify(NotifyKind.UPDATE, it) }
                    PixelDivider()
                }
                SwitchSettingRow("New regulation", "When a new regulation starts", notifyRegulation) { onNotify(NotifyKind.REGULATION, it) }
                PixelDivider()
                SwitchSettingRow("Watchlist", "Big rank moves, plus a Monday summary", notifyWatchlist) { onNotify(NotifyKind.WATCHLIST, it) }
                PixelDivider()
                SwitchSettingRow("Team alerts", "A new top threat a team can't answer", notifyTeams) { onNotify(NotifyKind.TEAMS, it) }
                if (notifyBlocked) {
                    PixelDivider()
                    ActionSettingRow(
                        "Notifications are off for ${AppIdentity.APP_NAME}", "Allow them in your phone's settings to get alerts.",
                        SettingButton("Open settings", onOpenNotificationSettings, shorter = listOf("Settings"), spokenText = "Open notification settings"),
                        wrapSubtitle = true, // what to do about it: never cut
                    )
                }
            }
        }
        if (blocksLine != null) item {
            SettingsGroup("Suggestions", IconMeaning.BestSix, wide) { LinkSettingRow(DONT_SUGGEST, blocksLine, onOpenBlocks) }
        }
        item {
            SettingsGroup("Data", IconMeaning.GameData, wide) {
                DataCheckRow(dataText, dataCheck, onCheckData)
                // Wave 2 item 5: every source, live or saved, how old, with a Retry that keeps the load limits.
                if (onOpenDataStatus != null) {
                    PixelDivider()
                    LinkSettingRow(DATA_STATUS_TITLE, DATA_STATUS_SUBTITLE, onOpenDataStatus)
                }
            }
        }
        item {
            SettingsGroup("About", IconMeaning.App, wide) {
                AppUpdateRow(versionName, updaterEnabled, update, onCheckApp, onOpenUpdate)
                PixelDivider()
                SendFeedbackRow(versionName, onMessage) // review §19: one GitHub row; its sheet's Problem carries the phone details
                LastCrashRow(rememberIssueOpener(onMessage), onMessage) // only while a crash log is on the phone
                PixelDivider()
                LinkSettingRow("Terms", "Plain-language terms of use", onOpenTerms)
                PixelDivider()
                LinkSettingRow("Privacy", "What the app sends, and to whom", onOpenPrivacy)
                PixelDivider()
                LinkSettingRow(SHOW_TOUR_AGAIN, SHOW_TOUR_AGAIN_SUBTITLE, onShowTour)
            }
        }
        item { SettingsGroup("Backup", IconMeaning.TeamSheet, wide) { ComingLaterNote() } }
        creditsItems()
    }
}

/** In the Settings help (wave 3 item 6, it was under the Alerts switches): the job is best effort (the system may delay it); it never fetches sets. */
internal const val ALERTS_NOTE = "Checks about every 12 hours for a new version, a new regulation and new rankings. Uses little data."

/** Settings › Data › Data status: the row's second line. */
internal const val DATA_STATUS_SUBTITLE = "What is live, what is saved, and how old"

/** In [MascotSetting] order: the row picks `MascotSetting.entries[index]`. */
internal val mascotLabels = listOf("Lively", "Quiet", "Off")

internal const val MASCOT_ROW_SUBTITLE = "Quiet: still, tips on tap"

/** B36: which wins, this or the top bar's pill (one line; the help says the rest). */
internal const val DEFAULT_FORMAT_SUBTITLE = "The format the app opens in"
internal const val PRO_MODE_SUBTITLE = "Denser screens, more numbers"
internal const val REDUCE_MOTION_SUBTITLE = "No bobbing, count-up or slides"
/** Review §19: the one GitHub row (it was "Report a problem" and "Send feedback"); the sheet title stays [SEND_FEEDBACK]. */
internal const val FEEDBACK_ROW_TITLE = "Send feedback or a bug"
internal const val FEEDBACK_ROW_SUBTITLE = "A bug, an idea or what you like"

/**
 * Review §19: "Reg M-D · built 13 Dec" for the data version, read from its leading yyyymmdd (202612132 is built 13 Dec 2026);
 * the raw number and the regulation when it doesn't start with a date.
 */
internal fun dataVersionText(version: Long, regulation: String): String {
    val raw = version.toString()
    val date = raw.takeIf { it.length >= 8 }?.let { runCatching { java.time.LocalDate.parse(it.take(8), java.time.format.DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull() }
        ?: return "$raw · $regulation"
    val month = date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
    return "$regulation · built ${date.dayOfMonth} $month"
}

/**
 * Wave 3 item 6: what the rows' one-line subtitles leave out, behind the top bar's "?". The long forms of the alert lines stay
 * here, word for word, so nothing the rows said before is lost.
 */
internal val SETTINGS_HELP = HelpTopic(
    "Settings",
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
    ),
)

/**
 * Status as an icon plus words. While pictures are still to come, the bar, the progress line (one line: it shrinks, then ends
 * in an ellipsis), the time left or "Waiting for Wi-Fi" and the note sit under the title at the card's full width. The note
 * wraps between words. Stop while a pass runs, Download now when one can start.
 */
@Composable
private fun OfflinePicturesRow(status: OfflineStatus, onDownload: () -> Unit, onStop: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable
    fun Status() {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Wave 3: Saved is the status ✓ drawn to its box (the coloured check overhung the title); the others are plain glyphs.
            when (status.icon) {
                OfflineIcon.Saved -> StatusMark(StatusTone.GOOD)
                OfflineIcon.Downloading -> PixelIcon(PixelIcons.download, null, tint = muted)
                OfflineIcon.Waiting -> PixelIcon(PixelIcons.clock, null, tint = muted)
            }
            OneLineText(status.text, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = muted)
        }
    }
    val progress = status.progress
    // B36: with the pixel sprites saved, the status is one line and the large pictures get their own row: "Large pictures · 16 MB" and Download.
    val large = status.large
    if (large != null && progress == null) {
        ActionSettingRow("Offline pictures", null, null, status = { Status() })
        ActionSettingRow(
            large, null,
            if (status.canStop) SettingButton("Stop", onStop, spokenText = "Stop downloading pictures")
            else SettingButton("Download", onDownload, spokenText = "Download the large pictures"),
        )
        return
    }
    ActionSettingRow(
        "Offline pictures", null,
        when {
            status.canStop -> SettingButton("Stop", onStop, spokenText = "Stop downloading pictures")
            status.canDownload -> SettingButton("Download now", onDownload, shorter = listOf("Download"))
            else -> null
        },
        status = if (progress != null) null else ({
            Status()
            status.note?.let { Text(it, style = MaterialTheme.pokiType.body, color = muted) }
        }),
        below = if (progress == null) null else ({
            PixelProgressBar(progress.fraction)
            Status()
            progress.detail?.let { OneLineText(it, style = MaterialTheme.pokiType.body, color = muted) }
            status.note?.let { Text(it, style = MaterialTheme.pokiType.body, color = muted) }
        }),
    )
}

/** Check data always ends in words on the row: Up to date, Updated, or a failure with Try again. */
@Composable
private fun DataCheckRow(dataText: String, state: DataCheckState, onCheck: () -> Unit) {
    val checking = state == DataCheckState.Checking
    ActionSettingRow(
        "Data version", dataText,
        SettingButton(
            if (checking) "Checking…" else "Check data", onCheck, enabled = !checking,
            spokenText = if (checking) "Checking…" else "Check for data update",
        ),
        below = if (state == DataCheckState.Idle || checking) null else ({
            if (state == DataCheckState.Failed) {
                Text(dataCheckText(state), style = MaterialTheme.pokiType.body)
                PixelButton("Try again", onCheck, style = PixelButtonStyle.Secondary, spokenText = "Check for data update again")
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusMark(StatusTone.GOOD)
                Text(dataCheckText(state), style = MaterialTheme.pokiType.body)
            }
        }),
    )
}

/** The row's words for each end state; empty while idle or checking (the button says "Checking…"). */
internal fun dataCheckText(state: DataCheckState): String = when (state) {
    DataCheckState.Idle, DataCheckState.Checking -> ""
    DataCheckState.UpToDate -> "Up to date"
    DataCheckState.Updated -> "Updated"
    DataCheckState.Failed -> "Couldn't check for new data"
}

@Composable
private fun AppUpdateRow(versionName: String, updaterEnabled: Boolean, state: UpdateState, onCheck: () -> Unit, onOpenUpdate: () -> Unit) {
    ActionSettingRow(
        "${AppIdentity.APP_NAME} by 14bit", aboutLine(versionName, updaterEnabled),
        if (updaterEnabled) SettingButton("Check app", onCheck, enabled = state !is UpdateState.Checking, spokenText = "Check for app update") else null,
        wrapSubtitle = !updaterEnabled, // the debug build's note is a sentence
        below = if (!updaterEnabled || state == UpdateState.Idle) null else ({
            when (state) {
                UpdateState.Idle -> Unit
                UpdateState.Checking -> Text("Checking…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                UpdateState.UpToDate -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.GOOD)
                    Text("Up to date", style = MaterialTheme.pokiType.body)
                }
                is UpdateState.Available -> {
                    Text("${AppIdentity.APP_NAME} ${state.release.versionName} is available", style = MaterialTheme.pokiType.body)
                    // Gold: the one main action on this screen. It opens the update dialog, which downloads and installs here.
                    PixelButton("Update now", onOpenUpdate, style = PixelButtonStyle.Primary, spokenText = "Update ${AppIdentity.APP_NAME} now")
                    Text(UPDATE_HOW_TO, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is UpdateState.Failed -> {
                    Text(state.message, style = MaterialTheme.pokiType.body)
                    PixelButton("Try again", onCheck, style = PixelButtonStyle.Secondary, spokenText = "Check for app update again")
                }
            }
        }),
    )
}

/** "Send feedback or a bug": opens [FeedbackSheet] (Problem, Idea or Love it), each a prefilled GitHub issue. */
@Composable
private fun SendFeedbackRow(versionName: String, onMessage: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val openIssue = rememberIssueOpener(onMessage) // here, not in the sheet: the sheet closes before the link opens
    LinkSettingRow(FEEDBACK_ROW_TITLE, FEEDBACK_ROW_SUBTITLE, { open = true })
    if (open) FeedbackSheet(versionName, openIssue) { open = false }
}

private val previewRelease = AppRelease("0.3.0", 300, "", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0")

@Composable
private fun SettingsPreview(
    update: UpdateState, dark: Boolean,
    pictures: SpriteProgress = SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591),
    dataCheck: DataCheckState = DataCheckState.Idle,
) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "202612132 · Reg M-D", dataCheck, update, true, "0.2.0",
            {}, {}, {}, {},
            reducedMotion = false, onReducedMotion = {},
            haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(pictures), onDownloadPictures = {},
            onOpenUpdate = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1600) @Composable private fun SettingsNarrowLargeText() = SettingsPreview(UpdateState.Idle, false)
@Preview(showBackground = true, widthDp = 360, heightDp = 1400) @Composable private fun SettingsCompact() = SettingsPreview(UpdateState.Idle, false)
/** The 0.16.0 phone's row as it should have looked: bar, percent, count, size, time left and Stop; Check data failed. */
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, heightDp = 1600) @Composable private fun SettingsPicturesDownloading() = SettingsPreview(
    UpdateState.Idle, false, SpriteProgress(835, 1600, 10_276_045, running = true, bytesPerSec = 60_000, metered = true), DataCheckState.Failed,
)
@Preview(showBackground = true, widthDp = 360, heightDp = 1400, backgroundColor = 0xFF1B1B1F) @Composable private fun SettingsPicturesWaitingDark() = SettingsPreview(
    UpdateState.Idle, true, SpriteProgress(418, 800, 700_000, running = false, waitingForWifi = true, metered = true), DataCheckState.UpToDate,
)
@Preview(showBackground = true, widthDp = 411, heightDp = 1100) @Composable private fun SettingsAvailableLight() =
    SettingsPreview(UpdateState.Available(previewRelease), false)
@Preview(showBackground = true, heightDp = 1100, backgroundColor = 0xFF1B1B1F) @Composable private fun SettingsAvailableDark() =
    SettingsPreview(UpdateState.Available(previewRelease), true)

/** What Start fresh removes for [d], in words; null when nothing is damaged. */
fun settingsFreshRemoves(d: SettingsDamage): String? = when (d) {
    SettingsDamage.NONE -> null
    SettingsDamage.SAVED_CALCS -> "your saved calcs"
    SettingsDamage.WHOLE_FILE -> "your saved calcs, favorites, settings, recent calcs, recent Pokémon and recent searches"
}
