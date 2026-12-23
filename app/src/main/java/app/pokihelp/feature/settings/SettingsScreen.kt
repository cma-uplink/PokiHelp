package app.pokihelp.feature.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.pokihelp.core.notify.Notifier
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.AppIdentity
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.runtime.rememberCoroutineScope
import app.pokihelp.core.data.SettingsDamage
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.feature.teams.StartFreshButton
import kotlinx.coroutines.launch
import app.pokihelp.feature.teams.copyText

import android.os.Build
import androidx.compose.ui.platform.LocalUriHandler

import app.pokihelp.core.data.SHOWDOWN_NAME_MAX
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.replay.REPLAY_READY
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
    val checking by vm.checking.collectAsStateWithLifecycle()
    val update by vm.updates.state.collectAsStateWithLifecycle()
    val pictures by vm.offlinePictures.collectAsStateWithLifecycle()
    val proMode by vm.prefs.proMode.collectAsStateWithLifecycle(false)
    val damage by vm.prefs.damage.collectAsStateWithLifecycle(SettingsDamage.NONE)
    val showdownName by vm.prefs.showdownName.collectAsStateWithLifecycle(null)
    val notifyUpdate by vm.prefs.notifyUpdate.collectAsStateWithLifecycle(false)
    val notifyRegulation by vm.prefs.notifyRegulation.collectAsStateWithLifecycle(false)
    val notifyWatchlist by vm.prefs.notifyWatchlist.collectAsStateWithLifecycle(false)
    val notifyTeams by vm.prefs.notifyTeams.collectAsStateWithLifecycle(false)
    val alerts = rememberAlertsFlow(vm)
    SettingsContent(
        theme = theme, format = format,
        dataText = data?.let { "${it.dataVersion} · ${it.regulation}" } ?: "Loading…",
        checkingData = checking, update = update, updaterEnabled = BuildConfig.UPDATER_ENABLED,
        versionName = BuildConfig.VERSION_NAME,
        onTheme = vm::setTheme, onFormat = vm::setFormat,
        onCheckData = vm::checkData, onCheckApp = { vm.updates.check(force = true); onAppCheckAsked() },
        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,
        haptics = haptics, onHaptics = vm::setHaptics, sounds = sounds, onSounds = vm::setSounds,
        pictures = offlineStatus(pictures), onDownloadPictures = vm::downloadPicturesNow,
        proMode = proMode, onProMode = vm::setProMode, showdownName = showdownName, onShowdownName = vm::setShowdownName,
        onMessage = vm::say, damage = damage, onStartFresh = vm.prefs::startFresh,
        onOpenTerms = onOpenTerms, onOpenPrivacy = onOpenPrivacy,
        mascot = mascot, onMascot = vm::setMascot, onOpenUpdate = onOpenUpdate,
        notifyUpdate = notifyUpdate, notifyRegulation = notifyRegulation, notifyWatchlist = notifyWatchlist, notifyTeams = notifyTeams,
        onNotify = alerts.onChange, notifyBlocked = alerts.blocked(notifyUpdate || notifyRegulation || notifyWatchlist || notifyTeams),
        onOpenNotificationSettings = alerts.openSettings,
    )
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
    theme: ThemeMode, format: BattleFormat, dataText: String, checkingData: Boolean,
    update: UpdateState, updaterEnabled: Boolean, versionName: String,
    onTheme: (ThemeMode) -> Unit, onFormat: (BattleFormat) -> Unit,
    onCheckData: () -> Unit, onCheckApp: () -> Unit,
    reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit,
    haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,
    pictures: OfflineStatus, onDownloadPictures: () -> Unit,
    modifier: Modifier = Modifier,
    proMode: Boolean = false, onProMode: (Boolean) -> Unit = {},
    showdownName: String? = null, onShowdownName: (String) -> Unit = {}, // null until loaded
    onMessage: (String) -> Unit = {},
    damage: SettingsDamage = SettingsDamage.NONE, onStartFresh: suspend () -> Boolean = { false },
    onOpenTerms: () -> Unit = {}, onOpenPrivacy: () -> Unit = {},
    mascot: MascotSetting = MascotSetting.LIVELY, onMascot: (MascotSetting) -> Unit = {},
    onOpenUpdate: () -> Unit,
    notifyUpdate: Boolean = false, notifyRegulation: Boolean = false, notifyWatchlist: Boolean = false, notifyTeams: Boolean = false,
    onNotify: (NotifyKind, Boolean) -> Unit = { _, _ -> }, notifyBlocked: Boolean = false, onOpenNotificationSettings: () -> Unit = {},
) {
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
                ChoiceSettingRow("Theme", themeLabels, theme.ordinal, { onTheme(ThemeMode.entries[it]) })
                PixelDivider()
                ChoiceSettingRow("Default format", listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) })
                PixelDivider()
                SwitchSettingRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", reducedMotion, onReducedMotion)
                PixelDivider()
                SwitchSettingRow("Haptics", "Short taps when you press, switch or pick", haptics, onHaptics)
                PixelDivider()
                SwitchSettingRow("Sounds", "8-bit blips. Follows silent mode", sounds, onSounds)
                PixelDivider()
                ChoiceSettingRow("Mascot", mascotLabels, mascot.ordinal, { onMascot(MascotSetting.entries[it]) }, subtitle = MASCOT_ROW_SUBTITLE)
                PixelDivider()
                OfflinePicturesRow(pictures, onDownloadPictures)
                if (PRO_MODE_READY) {
                    PixelDivider()
                    SwitchSettingRow("Pro mode", "Denser screens with more numbers. Text and buttons keep their size.", proMode, onProMode)
                }
                if (REPLAY_READY && showdownName != null) {
                    PixelDivider()
                    ShowdownNameRow(showdownName, onShowdownName)
                }
            }
        }
        item {
            SettingsGroup("Data", IconMeaning.GameData, wide) {
                ActionSettingRow(
                    "Data version", dataText,
                    SettingButton(
                        if (checkingData) "Checking…" else "Check data", onCheckData, enabled = !checkingData,
                        spokenText = if (checkingData) "Checking…" else "Check for data update",
                    ),
                )
            }
        }
        item {
            SettingsGroup("About", IconMeaning.App, wide) {
                AppUpdateRow(versionName, updaterEnabled, update, onCheckApp, onOpenUpdate)
                PixelDivider()
                ReportProblemRow(versionName, onMessage)
                PixelDivider()
                LinkSettingRow("Terms", "Plain-language terms of use", onOpenTerms)
                PixelDivider()
                LinkSettingRow("Privacy", "What the app sends, and to whom", onOpenPrivacy)
            }
        }
        item {
            SettingsGroup("Alerts", IconMeaning.Update, wide) {
                if (updaterEnabled) { // debug builds have no updater to announce
                    SwitchSettingRow("New version", "When a new Wardeko is out. Tap to update", notifyUpdate) { onNotify(NotifyKind.UPDATE, it) }
                    PixelDivider()
                }
                SwitchSettingRow("New regulation", "When a new regulation starts", notifyRegulation) { onNotify(NotifyKind.REGULATION, it) }
                PixelDivider()
                SwitchSettingRow("Watchlist", "Big rank moves of your favourites and team Pokémon, plus a Monday summary", notifyWatchlist) { onNotify(NotifyKind.WATCHLIST, it) }
                PixelDivider()
                SwitchSettingRow("Team alerts", "When a saved team gets a new top threat it has no answer to", notifyTeams) { onNotify(NotifyKind.TEAMS, it) }
                if (notifyBlocked) {
                    PixelDivider()
                    ActionSettingRow(
                        "Notifications are off for Wardeko", "Allow them in your phone's settings to get alerts.",
                        SettingButton("Open settings", onOpenNotificationSettings, shorter = listOf("Settings"), spokenText = "Open notification settings"),
                    )
                }
                Text(ALERTS_NOTE, Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { SettingsGroup("Backup", IconMeaning.Backup, wide) { ComingLaterNote() } }
        creditsItems()
    }
}

/** Under the Alerts switches: the job is best effort (the system may delay it); it never fetches sets. */
internal const val ALERTS_NOTE = "Checks about every 12 hours for a new version and new rankings. Uses little data."

/** In [MascotSetting] order: the row picks `MascotSetting.entries[index]`. */
internal val mascotLabels = listOf("Lively", "Quiet", "Off")

internal const val MASCOT_ROW_SUBTITLE = "Quiet: blinks only, tips on tap"

/** Your Showdown name, kept on the phone; replay review uses it to find your side. Typed text stays as typed, saved trimmed. */
@Composable
private fun ShowdownNameRow(initial: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Showdown name", style = MaterialTheme.pokiType.body)
        PixelTextBox(text, { v -> text = v.take(SHOWDOWN_NAME_MAX); onSave(text) }, "Showdown name", "Your name on Showdown")
        Text("Your name on Showdown, to find your side in replays", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Status as an icon plus words; the text wraps between words at 320dp/font 1.3 instead of truncating. */
@Composable
private fun OfflinePicturesRow(status: OfflineStatus, onDownload: () -> Unit) {
    ActionSettingRow(
        "Offline pictures", null,
        if (status.canDownload) SettingButton("Download now", onDownload, shorter = listOf("Download")) else null,
        status = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val icon = when (status.icon) {
                    OfflineIcon.Saved -> PixelIcons.check
                    OfflineIcon.Downloading -> PixelIcons.download
                    OfflineIcon.Waiting -> PixelIcons.clock
                }
                PixelIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(status.text, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            status.note?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
    )
}

@Composable
private fun AppUpdateRow(versionName: String, updaterEnabled: Boolean, state: UpdateState, onCheck: () -> Unit, onOpenUpdate: () -> Unit) {
    ActionSettingRow(
        "${AppIdentity.APP_NAME} by 14bit", aboutLine(versionName, updaterEnabled),
        if (updaterEnabled) SettingButton("Check app", onCheck, enabled = state !is UpdateState.Checking, spokenText = "Check for app update") else null,
        below = if (!updaterEnabled || state == UpdateState.Idle) null else ({
            when (state) {
                UpdateState.Idle -> Unit
                UpdateState.Checking -> Text("Checking…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                UpdateState.UpToDate -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.check, null)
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
                    PixelButton("Retry", onCheck, style = PixelButtonStyle.Secondary)
                }
            }
        }),
    )
}

/** Opens a prefilled GitHub issue in the browser: app version, Android version and phone model, nothing personal. */
@Composable
private fun ReportProblemRow(versionName: String, onMessage: (String) -> Unit) {
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    ActionSettingRow(
        "Report a problem",
        "Opens a GitHub issue in your browser with the app version, Android version and phone model. You check it and send it. Needs a GitHub account.",
        SettingButton(
            "Report bug", {
                val url = reportProblemUrl(versionName, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.MODEL)
                // No browser: copy the link so it can still be pasted somewhere that opens it.
                if (runCatching { uri.openUri(url) }.isFailure) scope.launch {
                    runCatching { copyText(clipboard, "${AppIdentity.APP_NAME} problem report", url) }
                    onMessage("No browser found. The report link is copied: paste it into a browser.")
                }
            },
            shorter = listOf("Report"), spokenText = "Report a problem",
        ),
    )
}

private val previewRelease = AppRelease("0.3.0", 300, "", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0")

@Composable
private fun SettingsPreview(update: UpdateState, dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "202612132 · Reg M-D", false, update, true, "0.2.0",
            {}, {}, {}, {},
            reducedMotion = false, onReducedMotion = {},
            haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)), onDownloadPictures = {},
            onOpenUpdate = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1600) @Composable private fun SettingsNarrowLargeText() = SettingsPreview(UpdateState.Idle, false)
@Preview(showBackground = true, widthDp = 360, heightDp = 1400) @Composable private fun SettingsCompact() = SettingsPreview(UpdateState.Idle, false)
@Preview(showBackground = true, widthDp = 411, heightDp = 1100) @Composable private fun SettingsAvailableLight() =
    SettingsPreview(UpdateState.Available(previewRelease), false)
@Preview(showBackground = true, heightDp = 1100, backgroundColor = 0xFF1B1B1F) @Composable private fun SettingsAvailableDark() =
    SettingsPreview(UpdateState.Available(previewRelease), true)

/** What Start fresh removes for [d], in words; null when nothing is damaged. */
fun settingsFreshRemoves(d: SettingsDamage): String? = when (d) {
    SettingsDamage.NONE -> null
    SettingsDamage.SAVED_CALCS -> "your saved calcs"
    SettingsDamage.WHOLE_FILE -> "your saved calcs, favorites, settings, Showdown name, recent calcs, recent Pokémon and recent searches"
}
