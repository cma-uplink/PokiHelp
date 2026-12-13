package app.pokihelp

import android.app.Activity
import android.app.Application
import android.os.Bundle

class PokiHelpApp : Application() {
    lateinit var container: AppContainer
        private set

    private var resumedCount = 0
    val isInForeground: Boolean get() = resumedCount > 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) { resumedCount++ }
            override fun onActivityPaused(activity: Activity) { resumedCount-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
