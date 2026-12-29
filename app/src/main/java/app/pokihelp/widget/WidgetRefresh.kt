package app.pokihelp.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Asks the widget to redraw, and says whether one is on a home screen. */
object WidgetRefresh {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** True when at least one Meta now widget is placed. */
    fun placed(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        AppWidgetManager.getInstance(app).getAppWidgetIds(ComponentName(app, MetaNowWidgetReceiver::class.java)).isNotEmpty()
    }.getOrDefault(false)

    /** Counts the redraws asked for: a widget that is still being drawn reads its data again when it moves. */
    internal val turn = MutableStateFlow(0)

    /** True while a tap on an old date loads the ladder. */
    internal val loading = MutableStateFlow(false)

    /** Redraws every placed widget; nothing happens, and nothing is paid, when none is placed. Never throws. */
    fun request(context: Context) {
        val app = context.applicationContext
        if (!placed(app)) return
        turn.update { it + 1 }
        scope.launch { runCatching { MetaNowWidget().updateAll(app) } }
    }
}
