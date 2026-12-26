package app.pokihelp

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import app.pokihelp.feature.teams.incomingText
import app.pokihelp.ui.LaunchTarget
import app.pokihelp.ui.PokiHelpAppUi
import app.pokihelp.ui.Shortcut
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    // Launcher shortcuts; conflated so one that arrives before the UI collects still runs once.
    private val shortcuts = Channel<Shortcut>(Channel.CONFLATED)
    // Notification taps (alerts); conflated the same way, and they wait for first run like shortcuts do.
    private val targets = Channel<LaunchTarget>(Channel.CONFLATED)

    private fun targetOf(intent: Intent?): LaunchTarget? = intent?.let {
        LaunchTarget.fromLaunch(it.action, it.flags, it.getStringExtra(LaunchTarget.EXTRA_TEAM), it.getStringExtra(LaunchTarget.EXTRA_THREAT), it.getStringExtra(LaunchTarget.EXTRA_SPECIES), it.getIntExtra(LaunchTarget.EXTRA_VERSION, 0))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingText(intent)?.let { (application as PokiHelpApp).container.incoming.value = it }
        Shortcut.fromLaunch(intent.action, intent.flags)?.let(shortcuts::trySend) // fallback: static shortcuts start fresh
        targetOf(intent)?.let(targets::trySend)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PokiHelpApp).container
        // Static shortcuts always arrive here (the system adds NEW_TASK and CLEAR_TASK). Only a fresh start: a recreated activity
        // keeps its intent, and rotating must not jump tabs again.
        if (savedInstanceState == null) intent?.let { Shortcut.fromLaunch(it.action, it.flags) }?.let(shortcuts::trySend)
        if (savedInstanceState == null) targetOf(intent)?.let(targets::trySend)
        // A shared team or pokepast.es link; not again after rotation (the preview already has it).
        if (savedInstanceState == null) incomingText(intent)?.let { container.incoming.value = it }
        // An update over an older install skips the first-run screens: the UI checks these times where it loads the flags.
        val info = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull()
        val firstInstall = info?.firstInstallTime ?: 0L
        val lastUpdate = info?.lastUpdateTime ?: 0L
        val shortcutFlow = shortcuts.receiveAsFlow()
        val targetFlow = targets.receiveAsFlow()
        // No theme flash: the first frame paints with the saved theme and format, so nothing composes until they are read
        // (usually already, the app start reads them off the main thread). The splash stays up meanwhile, see holdSplash.
        val look = mutableStateOf(container.look.value)
        if (look.value == null) lifecycleScope.launch {
            look.value = withTimeoutOrNull(SPLASH_HOLD_CAP_MS) { container.look.filterNotNull().first() } ?: StartupLook.DEFAULT
        }
        var firstRunKnown = false
        holdSplash(lookKnown = { look.value != null }, firstRunKnown = { firstRunKnown }, onFirstFrame = { container.firstFrame.complete(Unit) })
        setContent {
            look.value?.let { PokiHelpAppUi(container, shortcutFlow, firstInstall, lastUpdate, targetFlow, it, onFirstRunKnown = { firstRunKnown = true }) }
        }
    }

    /**
     * Holds the first draw, and with it the system splash (Android 12+) or the splash window background (8-11), until the saved
     * look and the first-run answer are known, so the app never shows a light first frame or a loading skeleton before the
     * welcome or Home. Capped at [SPLASH_HOLD_CAP_MS]. A cancelled draw is retried at the next frame, so this is asked again.
     */
    private fun holdSplash(lookKnown: () -> Boolean, firstRunKnown: () -> Boolean, onFirstFrame: () -> Unit) {
        val content = findViewById<View>(android.R.id.content)
        val holdUntil = SystemClock.uptimeMillis() + SPLASH_HOLD_CAP_MS
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val go = splashMayEnd(lookKnown(), firstRunKnown(), SystemClock.uptimeMillis(), holdUntil)
                if (go) { content.viewTreeObserver.removeOnPreDrawListener(this); onFirstFrame() }
                return go
            }
        })
    }
}
