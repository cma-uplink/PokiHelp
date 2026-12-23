package app.pokihelp.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import app.pokihelp.PokiHelpApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MetaNowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MetaNowWidget()

    // The first widget placed starts the periodic job; the last one removed lets it stop when no alert is on.
    override fun onEnabled(context: Context) { super.onEnabled(context); syncJobs(context) }
    override fun onDisabled(context: Context) { super.onDisabled(context); syncJobs(context) }

    private fun syncJobs(context: Context) {
        val container = (context.applicationContext as? PokiHelpApp)?.container ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { container.syncNotifyJobs() } finally { pending.finish() }
        }
    }
}
