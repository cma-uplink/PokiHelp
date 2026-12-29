package app.pokihelp

import app.pokihelp.core.notify.Notifier
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import app.pokihelp.core.data.whatsNewSeenAtStart
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.art.TypeIcons
import android.app.Activity
import android.app.Application
import android.os.Bundle
import app.pokihelp.core.crash.CrashHandler
import app.pokihelp.core.data.sprites.SpriteFileMapper
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import androidx.work.Configuration

class PokiHelpApp : Application(), SingletonImageLoader.Factory, Configuration.Provider {
    lateinit var container: AppContainer
        private set

    private var startedCount = 0

    /** The versionCode the previous run stored (null before the first record); this run's code is stored at start. The update receiver reads it. */
    lateinit var versionBefore: Deferred<Int?>
        private set

    override fun onCreate() {
        super.onCreate()
        // First: a crash anywhere after this leaves a log on the phone (nothing is sent). Sets a handler only, no file work.
        CrashHandler.install(this, BuildConfig.VERSION_NAME)
        container = AppContainer(this)
        // Game data starts loading now, off the main thread, so it is usually ready by the first frame. The view model's
        // load() then returns this copy (or waits for it) instead of parsing again.
        container.appScope.launch(Dispatchers.IO) { runCatching { container.repository.load() } }
        container.appScope.launch(Dispatchers.IO) { Notifier.dropDeadDownload(this@PokiHelpApp) }
        // The after-update notice compares against this, so a downgrade or reinstall never posts one.
        versionBefore = container.appScope.async { container.preferences.swapLastSeenVersion(BuildConfig.VERSION_CODE) }
        // What's new: a first install counts this version's notes as seen; an update from before the bell keeps its dot.
        container.appScope.launch {
            val prefs = container.preferences
            whatsNewSeenAtStart(prefs.whatsNewSeen.first(), BuildConfig.VERSION_NAME, versionBefore.await())?.let { prefs.setWhatsNewSeen(it) }
        }
        // Painted before the first list needs them, so scrolling never paints one.
        container.appScope.launch(Dispatchers.Default) { TypeIcons.warm(resources.displayMetrics.density, ChipSize.entries.map { it.symbol.value }) }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) { container.appOpen.value = ++startedCount > 0 }
            override fun onActivityStopped(activity: Activity) { container.appOpen.value = --startedCount > 0 }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /**
     * WorkManager (only Glance uses it) starts on demand from here, on its first use, instead of at every app start: the
     * manifest removes its startup initializer. Same default configuration that initializer used.
     */
    override fun getWorkManagerConfiguration(): Configuration = Configuration.Builder().build()

    /** Coil's default loader plus one mapper: saved Pokémon pictures load from disk before the network. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context).components { add(SpriteFileMapper(container.spriteStore)) }.build()
}
