package app.pokihelp.widget

import androidx.core.net.toUri
import app.pokihelp.AppIdentity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.LocalSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.pokihelp.PokiHelpApp
import app.pokihelp.R
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

private const val MAX_ROWS = 8 // the ladder holds more than fits a small widget; rowsThatFit trims to the height
private const val SPRITE_DP = 22
private val SMALL = DpSize(180.dp, 110.dp)
private val LARGE = DpSize(250.dp, 180.dp)
private val TALL = DpSize(250.dp, 220.dp)   // Responsive renders at the largest preset that fits, so taller presets let a tall widget show more rows
private val TALLER = DpSize(250.dp, 270.dp)

/** "Meta now": the live ladder's top Pokémon with the exact credit. Live data only, so a missing or old ladder shows a prompt. */
class MetaNowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, LARGE, TALL, TALLER))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        val sprites = HashMap<String, Bitmap>()
        val store = (context.applicationContext as PokiHelpApp).container.spriteStore
        val px = (SPRITE_DP * context.resources.displayMetrics.density).toInt()
        (state.body as? WidgetBody.Ranked)?.rows?.forEach { r -> WidgetSprites.load(store, r.spriteId, px)?.let { sprites[r.id] = it } }
        provideContent { Content(context, state, sprites) }
    }

    private suspend fun loadState(context: Context): WidgetState {
        val c = (context.applicationContext as PokiHelpApp).container
        val doubles = runCatching { c.preferences.format.first() }.getOrDefault(BattleFormat.DOUBLES) == BattleFormat.DOUBLES
        val format = if (doubles) "Doubles" else "Singles"
        // A cold process (after an update or a kill) has loaded nothing: load from disk here, off the main thread and bounded.
        val data = c.repository.data.value
            ?: withTimeoutOrNull(5.seconds) { withContext(Dispatchers.IO) { runCatching { c.repository.load() }.getOrNull() } }
            ?: return WidgetState(format, null, WidgetBody.Empty)
        // Never a request here: the app and the background job refresh, then call WidgetRefresh.request. This reads what is held or on disk.
        val live = c.meta.liveNow(doubles) ?: c.meta.cachedLive(doubles)
        val rows = live?.let { widgetRows(it.format, data.speciesById::get, MAX_ROWS) }.orEmpty()
        val body = if (live == null || rows.isEmpty()) WidgetBody.Empty
        else WidgetBody.Ranked(rows, widgetUpdatedLine(live.updated, LocalDate.now()))
        return WidgetState(format, data.regulation, body)
    }

    // The system's widget corner radius is a framework dimen with no public R field; looked up once per draw, API 31+ only.
    @android.annotation.SuppressLint("DiscouragedApi")
    @Composable
    private fun Content(context: Context, state: WidgetState, sprites: Map<String, Bitmap>) {
        val meta = actionStartActivity(WidgetLinks.meta(context))
        var root = GlanceModifier.fillMaxSize()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // follow the launcher's own corner radius
            val radius = context.resources.getIdentifier("system_app_widget_background_radius", "dimen", "android")
            if (radius != 0) root = root.cornerRadius(radius)
        }
        // Inner padding keeps text clear of the rounded corners (about 16 dp radius and up); rowsThatFit budgets it.
        Column(root.background(ImageProvider(R.drawable.widget_bg)).padding(horizontal = WIDGET_PAD_H.dp, vertical = WIDGET_PAD_V.dp).clickable(meta)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${AppIdentity.APP_NAME} · Meta now", style = small(WidgetColors.muted), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                Text(listOfNotNull(state.format, state.regulation).joinToString(" · "), style = small(WidgetColors.accent, bold = true), maxLines = 1)
            }
            Spacer(GlanceModifier.height(2.dp))
            when (val body = state.body) {
                is WidgetBody.Empty -> Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(context.getString(R.string.widget_empty), style = TextStyle(color = WidgetColors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                }
                is WidgetBody.Ranked -> {
                    Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
                        body.rows.take(rowsThatFit(LocalSize.current.height.value, context.resources.configuration.fontScale)).forEach { r -> LadderRow(context, r, sprites[r.id]) }
                    }
                    body.updatedLine?.let { Text(it, style = small(WidgetColors.muted), maxLines = 1) }
                    Text(
                        WIDGET_CREDIT, style = small(WidgetColors.muted), // never cut: no line limit; the rows give way instead
                        modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(Intent(Intent.ACTION_VIEW, BATTLE_DATA_SITE.toUri()))),
                    )
                }
            }
        }
    }

    @Composable
    private fun LadderRow(context: Context, r: WidgetRow, bitmap: Bitmap?) {
        val spoken = context.getString(R.string.widget_cd_row, r.rank, r.name)
        Row(
            GlanceModifier.fillMaxWidth().padding(vertical = 1.dp).clickable(actionStartActivity(WidgetLinks.pokemon(context, r.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("#${r.rank}", style = TextStyle(color = WidgetColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.width(26.dp))
            val side = SPRITE_DP.dp
            Image(
                provider = if (bitmap != null) ImageProvider(bitmap) else ImageProvider(R.drawable.widget_sprite_missing),
                contentDescription = spoken, modifier = GlanceModifier.size(side),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(r.name, style = TextStyle(color = WidgetColors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }

    private fun small(color: androidx.glance.unit.ColorProvider, bold: Boolean = false) =
        TextStyle(color = color, fontSize = 9.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
}
