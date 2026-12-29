package app.pokihelp.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.sprites.AndroidNetworkCheck
import app.pokihelp.core.data.sprites.NetworkKind
import app.pokihelp.core.data.sprites.NetworkState
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Online = any active network; it need not be validated (some working networks never are, see [AndroidNetworkCheck]). */
fun isOnline(state: NetworkState): Boolean = state.kind != NetworkKind.None

/** What [rememberOnline] answers in place of the phone's network, for previews and tests; null in the app. */
val LocalOnline = staticCompositionLocalOf<Boolean?> { null }

/**
 * True while the phone has an active network, following changes while the screen is started (the same
 * ConnectivityManager reading the offline-pictures download uses; ACCESS_NETWORK_STATE is already declared).
 * Previews and a phone that won't answer count as online, so nobody is told they are offline by mistake.
 */
@Composable
fun rememberOnline(): Boolean {
    LocalOnline.current?.let { return it }
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current.applicationContext
    val check = remember(context) { AndroidNetworkCheck(context) }
    val first = remember(check) { runCatching { isOnline(check.current()) }.getOrDefault(true) }
    val flow = remember(check) { check.changes().map(::isOnline).distinctUntilChanged().catch { emit(true) } }
    val online by flow.collectAsStateWithLifecycle(first)
    return online
}
