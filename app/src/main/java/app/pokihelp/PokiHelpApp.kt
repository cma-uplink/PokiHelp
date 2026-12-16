package app.pokihelp

import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.art.TypeIcons
import android.app.Activity
import android.app.Application
import android.os.Bundle
import app.pokihelp.core.data.sprites.SpriteFileMapper
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

class PokiHelpApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    private var resumedCount = 0
    private var startedCount = 0
    val isInForeground: Boolean get() = resumedCount > 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Painted before the first list needs them, so scrolling never paints one.
        container.appScope.launch(Dispatchers.Default) { TypeIcons.warm(resources.displayMetrics.density, ChipSize.entries.map { it.symbol.value }) }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) { resumedCount++ }
            override fun onActivityPaused(activity: Activity) { resumedCount-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) { container.appOpen.value = ++startedCount > 0 }
            override fun onActivityStopped(activity: Activity) { container.appOpen.value = --startedCount > 0 }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Coil's default loader plus one mapper: saved Pokémon pictures load from disk before the network. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context).components { add(SpriteFileMapper(container.spriteStore)) }.build()
}
