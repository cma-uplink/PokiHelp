package app.pokihelp.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Asks the widget to redraw, and says whether one is on a home screen. */
object WidgetRefresh {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** True when at least one Meta now widget is placed. */
    fun placed(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        AppWidgetManager.getInstance(app).getAppWidgetIds(ComponentName(app, MetaNowWidgetReceiver::class.java)).isNotEmpty()
    }.getOrDefault(false)

    /** Redraws every placed widget; nothing happens, and nothing is paid, when none is placed. Never throws. */
    fun request(context: Context) {
        val app = context.applicationContext
        if (!placed(app)) return
        scope.launch { runCatching { MetaNowWidget().updateAll(app) } }
    }
}
