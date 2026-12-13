package app.pokihelp.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.BuildConfig
import app.pokihelp.R
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.components.SegmentedControl

private val themeLabels = listOf("System", "Light", "Dark")

@Composable
fun SettingsScreen(vm: SettingsViewModel, data: GameData?, showMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    val theme by vm.prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val dynamic by vm.prefs.dynamicColor.collectAsStateWithLifecycle(true)
    val format by vm.prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val checking by vm.checking.collectAsStateWithLifecycle()
    val update by vm.updates.state.collectAsStateWithLifecycle()

    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        section("Appearance")
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(themeLabels, theme.ordinal, { vm.setTheme(ThemeMode.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) item {
            SwitchRow("Dynamic color", "Colors from your wallpaper (Android 12+)", dynamic, vm::setDynamicColor)
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Default format", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(listOf("Doubles", "Singles"), format.ordinal, { vm.setFormat(BattleFormat.entries[it]) }, Modifier.fillMaxWidth())
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        section("Data")
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Data version", style = MaterialTheme.typography.bodyLarge)
                Text(
                    data?.let { "${it.dataVersion} · ${it.regulation}" } ?: "Loading…",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = { vm.checkData(showMessage) }, enabled = !checking) {
                    Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(18.dp))
                    Text(if (checking) "Checking…" else "Check for data update", Modifier.padding(start = 8.dp))
                }
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

        section("About")
        item { AppUpdateRow(vm.updates, update) }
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
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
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
private fun AppUpdateRow(updates: UpdateController, state: UpdateState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("App version", style = MaterialTheme.typography.bodyLarge)
        Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!BuildConfig.UPDATER_ENABLED) {
            Text("Updates are only available in release builds", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing || state is UpdateState.AwaitingConfirmation
        FilledTonalButton(onClick = { updates.check(force = true) }, enabled = !busy) {
            Icon(painterResource(R.drawable.ic_system_update), null, Modifier.size(18.dp))
            Text("Check for app update", Modifier.padding(start = 8.dp))
        }
        when (state) {
            UpdateState.Idle -> Unit
            UpdateState.Checking -> Text("Checking…")
            UpdateState.UpToDate -> StatusLine(R.drawable.ic_check, "Up to date")
            is UpdateState.Available -> ActionLine("Version ${state.release.versionName} available", "Update", updates::startUpdate)
            is UpdateState.Downloading -> Text("Downloading ${(state.progress * 100).toInt()}%")
            is UpdateState.Installing -> Text("Installing…")
            is UpdateState.AwaitingConfirmation -> ActionLine("Ready to install", "Finish installing", updates::confirmInstall)
            is UpdateState.Failed -> ActionLine(state.message, "Retry", updates::startUpdate)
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
