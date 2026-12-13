package app.pokihelp.core.designsystem

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.settingsDataStore

/** True when the system animator scale is 0 or the in-app "Reduce motion" setting is on. */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    val system = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val pref by remember { Preferences(context.applicationContext.settingsDataStore).reducedMotion }.collectAsState(false)
    return system || pref
}
