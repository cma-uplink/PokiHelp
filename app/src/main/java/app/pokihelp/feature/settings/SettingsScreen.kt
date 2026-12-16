package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.runtime.rememberCoroutineScope
import app.pokihelp.core.data.SettingsDamage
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.heightIn

import app.pokihelp.core.designsystem.components.PixelButtonStyle

import app.pokihelp.core.designsystem.components.PixelButton

import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.LocalWidthClass
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SegmentedControl
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback

private val themeLabels = listOf("System", "Light", "Dark")

@Composable
fun SettingsScreen(vm: SettingsViewModel, data: GameData?, modifier: Modifier = Modifier) {
    val theme by vm.prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val format by vm.prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val reducedMotion by vm.prefs.reducedMotion.collectAsStateWithLifecycle(false)
    val haptics by vm.prefs.haptics.collectAsStateWithLifecycle(true)
    val sounds by vm.prefs.sounds.collectAsStateWithLifecycle(false)
    val checking by vm.checking.collectAsStateWithLifecycle()
    val update by vm.updates.state.collectAsStateWithLifecycle()
    val pictures by vm.offlinePictures.collectAsStateWithLifecycle()
    val proMode by vm.prefs.proMode.collectAsStateWithLifecycle(false)
    val damage by vm.prefs.damage.collectAsStateWithLifecycle(SettingsDamage.NONE)
    val showdownName by vm.prefs.showdownName.collectAsStateWithLifecycle(null)
    SettingsContent(
        theme = theme, format = format,
        dataText = data?.let { "${it.dataVersion} · ${it.regulation}" } ?: "Loading…",
        checkingData = checking, update = update, updaterEnabled = BuildConfig.UPDATER_ENABLED,
        versionName = BuildConfig.VERSION_NAME,
        onTheme = vm::setTheme, onFormat = vm::setFormat,
        onCheckData = vm::checkData, onCheckApp = { vm.updates.check(force = true) },
        onStartUpdate = vm.updates::startUpdate, onConfirmInstall = vm.updates::confirmInstall, onDismissUpdate = vm.updates::dismiss,
        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,
        haptics = haptics, onHaptics = vm::setHaptics, sounds = sounds, onSounds = vm::setSounds,
        pictures = offlineStatus(pictures), onDownloadPictures = vm::downloadPicturesNow,
        proMode = proMode, onProMode = vm::setProMode, showdownName = showdownName, onShowdownName = vm::setShowdownName,
        onMessage = vm::say, damage = damage, onStartFresh = vm.prefs::startFresh,
    )
}

@Composable
fun SettingsContent(
    theme: ThemeMode, format: BattleFormat, dataText: String, checkingData: Boolean,
    update: UpdateState, updaterEnabled: Boolean, versionName: String,
    onTheme: (ThemeMode) -> Unit, onFormat: (BattleFormat) -> Unit,
    onCheckData: () -> Unit, onCheckApp: () -> Unit, onStartUpdate: () -> Unit, onConfirmInstall: () -> Unit, onDismissUpdate: () -> Unit,
    reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit,
    haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,
    pictures: OfflineStatus, onDownloadPictures: () -> Unit,
    modifier: Modifier = Modifier,
    proMode: Boolean = false, onProMode: (Boolean) -> Unit = {},
    showdownName: String? = null, onShowdownName: (String) -> Unit = {}, // null until loaded
    onMessage: (String) -> Unit = {},
    damage: SettingsDamage = SettingsDamage.NONE, onStartFresh: suspend () -> Boolean = { false },
) {
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = Spacing.xl)) {
        settingsFreshRemoves(damage)?.let { removes -> item {
            Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    if (damage == SettingsDamage.SAVED_CALCS) "Your saved calcs can't be read, so calcs can't be saved." else "Your settings can't be read, so changes can't be saved.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                StartFreshButton(if (damage == SettingsDamage.SAVED_CALCS) "saved calcs" else "settings", removes, onStartFresh)
            }
        } }
        section("Appearance", VoxelIcons.theme)
        item {
            Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(themeLabels, theme.ordinal, { onTheme(ThemeMode.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        item {
            Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Default format", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        item {
            SwitchRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", reducedMotion, onReducedMotion)
        }
        item { SwitchRow("Haptics", "Short taps when you press, switch or pick", haptics, onHaptics) }
        item { SwitchRow("Sounds", "8-bit blips. Follows silent mode", sounds, onSounds) }
        item { OfflinePicturesRow(pictures, onDownloadPictures) }
        if (PRO_MODE_READY) item { SwitchRow("Pro mode", "Denser screens with more numbers. Text and buttons keep their size.", proMode, onProMode) }
        if (REPLAY_READY && showdownName != null) item { ShowdownNameRow(showdownName, onShowdownName) }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.sm)) }

        section("Data", VoxelIcons.data)
        item {
            Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Data version", style = MaterialTheme.typography.bodyLarge)
                Text(dataText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PixelButton(
                    if (checkingData) "Checking…" else "Check for data update", onCheckData, style = PixelButtonStyle.Secondary,
                    icon = PixelIcons.refresh, enabled = !checkingData, shorter = if (checkingData) emptyList() else listOf("Check data", "Check"),
                )
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.sm)) }

        section("About", VoxelIcons.app)
        item { AppUpdateRow(versionName, updaterEnabled, update, onCheckApp, onStartUpdate, onConfirmInstall, onDismissUpdate) }
        item { ReportProblemRow(versionName, onMessage) }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.sm)) }

        section("Notifications and backup", VoxelIcons.backup)
        item { DisabledRow("Notifications", "Regulation and data alerts") }
        item { DisabledRow("Backup & sync", "Keep your teams across devices") }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.sm)) }

        section("Credits and licenses", VoxelIcons.credits)
        item {
            Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Pokémon Showdown data (MIT)")
                Text("Departure Mono, Copyright 2022-2024 Helena Zhang (SIL OFL 1.1)")
                Text("Inter, Copyright 2020 The Inter Project Authors (SIL OFL 1.1)")
                Text("JetBrains Mono, Copyright 2020 The JetBrains Mono Project Authors (SIL OFL 1.1)")
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(screenPadding()), shape = PixelShapes.c8,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Fan-made app", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.section(title: String, icon: ImageVector) = item {
    SectionHeader(title, Modifier.padding(start = screenPadding(), end = screenPadding(), top = Rhythm.block), icon = icon)
}

/** Your Showdown name, kept on the phone; replay review uses it to find your side. Typed text stays as typed, saved trimmed. */
@Composable
private fun ShowdownNameRow(initial: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("Showdown name", style = MaterialTheme.typography.bodyLarge)
        PixelTextBox(text, { v -> text = v.take(SHOWDOWN_NAME_MAX); onSave(text) }, "Showdown name", "Your name on Showdown")
        Text("Your name on Showdown, to find your side in replays", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Title with the switch (and its ON/OFF word) at the end; the description runs full width underneath. */
@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }
            .padding(horizontal = screenPadding(), vertical = Spacing.sm),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            PixelSwitch(checked, null)
        }
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Status as an icon plus words; the text wraps between words at 320dp/font 1.3 instead of truncating. */
@Composable
private fun OfflinePicturesRow(status: OfflineStatus, onDownload: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text("Offline pictures", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val icon = when (status.icon) {
                OfflineIcon.Saved -> PixelIcons.check
                OfflineIcon.Downloading -> PixelIcons.download
                OfflineIcon.Waiting -> PixelIcons.clock
            }
            PixelIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(status.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (status.note != null) Text(status.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (status.canDownload) PixelButton(
            "Download now", onDownload, Modifier.padding(top = Spacing.xs), style = PixelButtonStyle.Secondary,
            icon = PixelIcons.download, shorter = listOf("Download"),
        )
    }
}

@Composable
private fun DisabledRow(title: String, subtitle: String) {
    val status: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.clock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Coming later", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val text: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
    val pad = Modifier.fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.sm)
    // Compact: the status sits under the text so the description keeps the full width.
    if (LocalWidthClass.current == WidthClass.Compact) Column(pad, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { text(Modifier); status() }
    else Row(pad, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { text(Modifier.weight(1f)); status() }
}

@Composable
private fun AppUpdateRow(
    versionName: String, updaterEnabled: Boolean, state: UpdateState,
    onCheck: () -> Unit, onUpdate: () -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Bitto by 14bit", style = MaterialTheme.typography.bodyLarge)
        Text("Version $versionName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!updaterEnabled) {
            Text("Updates are only available in release builds", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing || state is UpdateState.AwaitingConfirmation
        PixelButton(
            "Check for app update", onCheck, style = PixelButtonStyle.Secondary, icon = PixelIcons.download, enabled = !busy,
            shorter = listOf("Check app", "Check"),
        )
        when (state) {
            UpdateState.Idle -> Unit
            UpdateState.Checking -> Text("Checking…")
            UpdateState.UpToDate -> StatusLine(PixelIcons.check, "Up to date")
            is UpdateState.Available -> ActionLine("Version ${state.release.versionName} available", "Update", onUpdate)
            is UpdateState.Downloading -> Text("Downloading ${(state.progress * 100).toInt()}%")
            is UpdateState.Installing -> Text("Installing…")
            is UpdateState.AwaitingConfirmation -> ActionLine("Ready to install", "Finish installing", onConfirm)
            is UpdateState.Failed -> ActionLine(state.message, "Retry", onUpdate)
        }
        if (state is UpdateState.Installing || state is UpdateState.AwaitingConfirmation) {
            TextButton(onDismiss, shape = PixelShapes.c4) { Text("Cancel") }
        }
    }
}

/** Opens a prefilled GitHub issue in the browser: app version, Android version and phone model, nothing personal. */
@Composable
private fun ReportProblemRow(versionName: String, onMessage: (String) -> Unit) {
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Report a problem", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Opens a GitHub issue in your browser with the app version, Android version and phone model. You check it and send it. Needs a GitHub account.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PixelButton(
            "Report a problem", {
                val url = reportProblemUrl(versionName, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.MODEL)
                // No browser: copy the link so it can still be pasted somewhere that opens it.
                if (runCatching { uri.openUri(url) }.isFailure) scope.launch {
                    runCatching { copyText(clipboard, "Bitto problem report", url) }
                    onMessage("No browser found. The report link is copied: paste it into a browser.")
                }
            },
            style = PixelButtonStyle.Secondary, icon = PixelIcons.warn, shorter = listOf("Report"),
        )
    }
}

@Composable
private fun StatusLine(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    PixelIcon(icon, null)
    Text(text)
}

@Composable
private fun ActionLine(text: String, action: String, onClick: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f))
    Button(onClick, shape = PixelShapes.c4) { Text(action) }
}

private val previewRelease = AppRelease("0.3.0", 300, "", "", 0, null)

@Composable
private fun SettingsPreview(update: UpdateState, dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "202612132 · Reg M-D", false, update, true, "0.2.0",
            {}, {}, {}, {}, {}, {}, {},
            reducedMotion = false, onReducedMotion = {},
            haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)), onDownloadPictures = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1600) @Composable private fun SettingsNarrowLargeText() = SettingsPreview(UpdateState.Idle, false)
@Preview(showBackground = true, widthDp = 360, heightDp = 1400) @Composable private fun SettingsCompact() = SettingsPreview(UpdateState.Idle, false)
@Preview(showBackground = true, widthDp = 411, heightDp = 1100) @Composable private fun SettingsDownloadingLight() =
    SettingsPreview(UpdateState.Downloading(previewRelease, 0.42f), false)
@Preview(showBackground = true, heightDp = 1100, backgroundColor = 0xFF1B1B1F) @Composable private fun SettingsAwaitingDark() =
    SettingsPreview(UpdateState.AwaitingConfirmation(previewRelease), true)

/** What Start fresh removes for [d], in words; null when nothing is damaged. */
fun settingsFreshRemoves(d: SettingsDamage): String? = when (d) {
    SettingsDamage.NONE -> null
    SettingsDamage.SAVED_CALCS -> "your saved calcs"
    SettingsDamage.WHOLE_FILE -> "your saved calcs, favorites, settings, Showdown name, recent calcs, recent Pokémon and recent searches"
}
