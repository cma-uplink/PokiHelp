package app.pokihelp.feature.settings

import android.os.Build
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.BuildConfig
import app.pokihelp.R
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.SegmentedControl

private val themeLabels = listOf("System", "Light", "Dark")

@Composable
fun SettingsScreen(vm: SettingsViewModel, data: GameData?, modifier: Modifier = Modifier) {
    val theme by vm.prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val dynamic by vm.prefs.dynamicColor.collectAsStateWithLifecycle(true)
    val format by vm.prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val reducedMotion by vm.prefs.reducedMotion.collectAsStateWithLifecycle(false)
    val checking by vm.checking.collectAsStateWithLifecycle()
    val update by vm.updates.state.collectAsStateWithLifecycle()
    SettingsContent(
        theme = theme, dynamicColor = dynamic, format = format,
        dataText = data?.let { "${it.dataVersion} · ${it.regulation}" } ?: "Loading…",
        checkingData = checking, update = update, updaterEnabled = BuildConfig.UPDATER_ENABLED,
        versionName = BuildConfig.VERSION_NAME,
        onTheme = vm::setTheme, onDynamicColor = vm::setDynamicColor, onFormat = vm::setFormat,
        onCheckData = vm::checkData, onCheckApp = { vm.updates.check(force = true) },
        onStartUpdate = vm.updates::startUpdate, onConfirmInstall = vm.updates::confirmInstall, onDismissUpdate = vm.updates::dismiss,
        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,
    )
}

@Composable
fun SettingsContent(
    theme: ThemeMode, dynamicColor: Boolean, format: BattleFormat, dataText: String, checkingData: Boolean,
    update: UpdateState, updaterEnabled: Boolean, versionName: String,
    onTheme: (ThemeMode) -> Unit, onDynamicColor: (Boolean) -> Unit, onFormat: (BattleFormat) -> Unit,
    onCheckData: () -> Unit, onCheckApp: () -> Unit, onStartUpdate: () -> Unit, onConfirmInstall: () -> Unit, onDismissUpdate: () -> Unit,
    modifier: Modifier = Modifier, reducedMotion: Boolean = false, onReducedMotion: (Boolean) -> Unit = {},
) {
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        section("Appearance")
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(themeLabels, theme.ordinal, { onTheme(ThemeMode.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) item {
            SwitchRow("Dynamic color", "Colors from your wallpaper (Android 12+)", dynamicColor, onDynamicColor)
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Default format", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        item {
            SwitchRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", reducedMotion, onReducedMotion)
        }
        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        section("Data")
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Data version", style = MaterialTheme.typography.bodyLarge)
                Text(dataText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = onCheckData, enabled = !checkingData) {
                    Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(18.dp))
                    Text(if (checkingData) "Checking…" else "Check for data update", Modifier.padding(start = 8.dp))
                }
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

        section("About")
        item { AppUpdateRow(versionName, updaterEnabled, update, onCheckApp, onStartUpdate, onConfirmInstall, onDismissUpdate) }
        item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

        section("Notifications & backup")
        item { DisabledRow("Notifications", "Regulation and data alerts") }
        item { DisabledRow("Backup & sync", "Keep your teams across devices") }
        item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

        section("Credits & licenses")
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pokémon Showdown data (MIT)")
                Text("Roboto Flex and Roboto Mono (SIL OFL 1.1)")
                Text("Material Symbols (Apache 2.0)")
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

private fun LazyListScope.section(title: String) = item {
    Text(
        title, Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun DisabledRow(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
        Text("Coming later", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AppUpdateRow(
    versionName: String, updaterEnabled: Boolean, state: UpdateState,
    onCheck: () -> Unit, onUpdate: () -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("App version", style = MaterialTheme.typography.bodyLarge)
        Text(versionName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!updaterEnabled) {
            Text("Updates are only available in release builds", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing || state is UpdateState.AwaitingConfirmation
        FilledTonalButton(onClick = onCheck, enabled = !busy) {
            Icon(painterResource(R.drawable.ic_system_update), null, Modifier.size(18.dp))
            Text("Check for app update", Modifier.padding(start = 8.dp))
        }
        when (state) {
            UpdateState.Idle -> Unit
            UpdateState.Checking -> Text("Checking…")
            UpdateState.UpToDate -> StatusLine(R.drawable.ic_check, "Up to date")
            is UpdateState.Available -> ActionLine("Version ${state.release.versionName} available", "Update", onUpdate)
            is UpdateState.Downloading -> Text("Downloading ${(state.progress * 100).toInt()}%")
            is UpdateState.Installing -> Text("Installing…")
            is UpdateState.AwaitingConfirmation -> ActionLine("Ready to install", "Finish installing", onConfirm)
            is UpdateState.Failed -> ActionLine(state.message, "Retry", onUpdate)
        }
        if (state is UpdateState.Installing || state is UpdateState.AwaitingConfirmation) {
            TextButton(onDismiss) { Text("Cancel") }
        }
    }
}

@Composable
private fun StatusLine(icon: Int, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(painterResource(icon), null, Modifier.size(18.dp))
    Text(text)
}

@Composable
private fun ActionLine(text: String, action: String, onClick: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f))
    Button(onClick) { Text(action) }
}

private val previewRelease = AppRelease("0.3.0", 300, "", "", 0, null)

@Composable
private fun SettingsPreview(update: UpdateState, dark: Boolean) = PokiHelpTheme(darkTheme = dark, dynamicColor = false) {
    Surface {
        SettingsContent(
            ThemeMode.SYSTEM, true, BattleFormat.DOUBLES, "202612132 · Reg M-D", false, update, true, "0.2.0",
            {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}

@Preview(showBackground = true, heightDp = 1100) @Composable private fun SettingsDownloadingLight() =
    SettingsPreview(UpdateState.Downloading(previewRelease, 0.42f), false)
@Preview(showBackground = true, heightDp = 1100, backgroundColor = 0xFF1B1B1F) @Composable private fun SettingsAwaitingDark() =
    SettingsPreview(UpdateState.AwaitingConfirmation(previewRelease), true)
