package app.pokihelp.boards

import android.content.Context
import android.content.res.Configuration
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import app.pokihelp.R
import app.pokihelp.creature
import app.pokihelp.widget.MetaNowContent
import app.pokihelp.widget.WidgetBody
import app.pokihelp.widget.WidgetDate
import app.pokihelp.widget.WidgetRow
import app.pokihelp.widget.WidgetState
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Batch 1: what Android draws for the app: the launch picture and the home-screen widget, from the real drawable and RemoteViews. */
class LaunchBoardsTest(look: String) : BoardTest(look) {
    @Test @Board("H9a-launch") fun launch() = board {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.splash_crest), null) }
    }

    private val rows = listOf(Triple("sneasler", "Fighting", 3), Triple("rillaboom", "Grass", -1), Triple("kingambit", "Dark", 4), Triple("incineroar", "Fire", -2), Triple("pelipper", "Water", 1))
        .mapIndexed { i, (id, type, places) -> WidgetRow(i + 1, id, id, id, type, places) }

    private fun themed(context: Context): Context = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { uiMode = Configuration.UI_MODE_TYPE_NORMAL or if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO },
    )

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Composable private fun Widget(name: String, height: Int, date: WidgetDate?) = Column {
        Text(name, Modifier.padding(bottom = 4.dp), color = if (dark) Color.White else Color(0xFF1B1B1F), fontSize = 11.sp, lineHeight = 14.sp)
        val context = themed(LocalContext.current)
        AndroidView({
            FrameLayout(context).apply {
                if (date == null) LayoutInflater.from(context).inflate(R.layout.widget_loading, this)
                else runBlocking {
                    val views = GlanceRemoteViews().compose(context, DpSize(328.dp, height.dp)) { MetaNowContent(context, WidgetState("Doubles", "Reg M-D", WidgetBody.Ranked(rows, date)), rows.associate { it.id to creature(shiny = false) }) }.remoteViews
                    addView(views.apply(context, this@apply))
                }
            }
        }, Modifier.fillMaxWidth().height(height.dp))
    }

    @Test @Board("H9c-widget") fun widget() = board {
        Column(Modifier.fillMaxSize().background(if (dark) Color(0xFF2B313D) else Color(0xFF9FB0BF)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Widget("4 × 2", 112, WidgetDate("26 Dec"))
            Widget("4 × 1", 68, WidgetDate("26 Dec"))
            Widget("Loading", 112, null)
            Widget("Loading", 68, null)
            Widget("Old data", 112, WidgetDate("3 days old", old = true))
            Widget("Old data", 68, WidgetDate("3 days old", old = true))
        }
    }
}
