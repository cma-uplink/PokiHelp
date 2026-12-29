package app.pokihelp.widget

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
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
import androidx.glance.unit.ColorProvider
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

/** "Meta now": the live ladder's top five, how they moved in a week, and the exact credit (more rows of five when it is taller). Live data only, so a missing or old ladder shows a prompt. */
class MetaNowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val turn = WidgetRefresh.turn.value
        val first = loadShown(context)
        provideContent {
            // A redraw asked for while this one is still alive only runs the content again, so it reads the data itself.
            val now by WidgetRefresh.turn.collectAsState()
            val loading by WidgetRefresh.loading.collectAsState()
            val shown by produceState(first, now) { if (now != turn) value = loadShown(context) }
            MetaNowContent(context, shown.first, shown.second, loading)
        }
    }

    /** What to show and the pictures it needs, by species. */
    private suspend fun loadShown(context: Context): Pair<WidgetState, Map<String, Bitmap>> {
        val state = loadState(context)
        val sprites = HashMap<String, Bitmap>()
        val store = (context.applicationContext as PokiHelpApp).container.spriteStore
        val px = (WIDGET_SPRITE_DP * context.resources.displayMetrics.density).toInt()
        (state.body as? WidgetBody.Ranked)?.rows?.forEach { r -> WidgetSprites.load(store, r.spriteId, px)?.let { sprites[r.id] = it } }
        return state to sprites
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
        val rows = live?.let { l ->
            val places = runCatching { withContext(Dispatchers.Default) { widgetPlaces(l, c.meta.rankSnapshots(doubles)) } }.getOrDefault(emptyMap())
            widgetRows(l.format, data.speciesById::get, WIDGET_MAX, places)
        }.orEmpty()
        val body = if (live == null || rows.isEmpty()) WidgetBody.Empty
        else WidgetBody.Ranked(rows, widgetDate(live.updated, LocalDate.now()))
        return WidgetState(format, data.regulation, body)
    }
}

/** A tap on an old date: loads the ladder now, then the widget draws it. Offline or with nothing newer the date stays old. */
class LoadLadder : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (!WidgetRefresh.loading.compareAndSet(expect = false, update = true)) return
        try {
            val c = (context.applicationContext as PokiHelpApp).container
            // Android gives a tap a few seconds.
            withTimeoutOrNull(8.seconds) { c.meta.refreshLive(c.preferences.format.first() == BattleFormat.DOUBLES, force = true) }
        } finally {
            WidgetRefresh.loading.value = false
            WidgetRefresh.request(context)
        }
    }
}

/** The picture inside a 40dp tile. */
private const val WIDGET_SPRITE_DP = 38

/** The widget at the size it has on the home screen. A picture opens its Pokémon, an old date loads new data ([loading] while it does), a fresh one opens the data's status, the credit its site, the rest Meta's Movers. */
@Composable
internal fun MetaNowContent(context: Context, state: WidgetState, sprites: Map<String, Bitmap>, loading: Boolean = false) {
    val fit = widgetFit(LocalSize.current.width.value, LocalSize.current.height.value, context.resources.configuration.fontScale)
    // The card's stepped corners are its own: no launcher radius on top.
    Column(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(horizontal = fit.padH.dp, vertical = fit.padV.dp)
            .clickable(actionStartActivity(WidgetLinks.meta(context))),
    ) {
        if (fit.header) Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(context.getString(R.string.widget_label), style = label(), maxLines = 1)
            Spacer(GlanceModifier.width(8.dp))
            Text(widgetPillText(state.format, state.regulation), style = caption(WidgetColors.muted), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            (state.body as? WidgetBody.Ranked)?.date?.let { DateText(context, it, loading) }
        }
        when (val body = state.body) {
            is WidgetBody.Empty -> Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                Text(context.getString(R.string.widget_empty), style = label())
            }
            is WidgetBody.Ranked -> {
                Column(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    body.rows.take(fit.count).chunked(fit.columns).forEach { line ->
                        Row(GlanceModifier.fillMaxWidth().padding(vertical = if (fit.rows > 1) 3.dp else 0.dp)) {
                            line.forEach { r -> Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) { Ranked(context, r, sprites[r.id], fit) } }
                            repeat(fit.columns - line.size) { Spacer(GlanceModifier.defaultWeight()) }
                        }
                    }
                }
                Text(
                    WIDGET_CREDIT, style = TextStyle(color = WidgetColors.muted, fontSize = 9.sp), // never cut: no line limit; the pictures give way instead
                    modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(Intent(Intent.ACTION_VIEW, BATTLE_DATA_SITE.toUri()))),
                )
            }
        }
    }
}

/** "26 Dec", which opens Data status, or "! 3 days old" once the data is old: a tap then loads new data. */
@Composable
private fun DateText(context: Context, date: WidgetDate, loading: Boolean) = Row(
    GlanceModifier.clickable(if (date.old) actionRunCallback<LoadLadder>() else actionStartActivity(WidgetLinks.dataStatus(context))), verticalAlignment = Alignment.CenterVertically,
) {
    if (date.old && !loading) {
        Image(ImageProvider(R.drawable.widget_watch), null, GlanceModifier.size(4.dp, 9.dp), colorFilter = ColorFilter.tint(WidgetColors.watch))
        Spacer(GlanceModifier.width(4.dp))
    }
    Text(if (loading) context.getString(R.string.widget_refreshing) else date.text, style = caption(if (date.old && !loading) WidgetColors.watch else WidgetColors.muted), maxLines = 1)
}

/** One Pokémon: its picture with the rank and the places moved under it, or beside it in the low widget, where the sign alone says the way. */
@Composable
private fun Ranked(context: Context, r: WidgetRow, bitmap: Bitmap?, fit: WidgetFit) {
    val open = GlanceModifier.clickable(actionStartActivity(WidgetLinks.pokemon(context, r.id)))
    val spoken = context.getString(R.string.widget_cd_row, r.rank, r.name, widgetMoveSpoken(r.places))
    val move = widgetMove(r.places)
    val ink = if ((r.places ?: 0) > 0) WidgetColors.good else WidgetColors.problem
    if (fit.compact) Row(open, verticalAlignment = Alignment.CenterVertically) {
        Tile(context, r, bitmap, spoken, fit.sprite)
        Spacer(GlanceModifier.width(2.dp))
        Column(GlanceModifier.width(23.dp)) {
            Text("${r.rank}", style = label(), maxLines = 1)
            if (move != null && fit.moves) Text(move, style = caption(ink), maxLines = 1)
        }
    } else Column(open, horizontalAlignment = Alignment.CenterHorizontally) {
        Tile(context, r, bitmap, spoken, fit.sprite)
        Spacer(GlanceModifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${r.rank}", style = label(), maxLines = 1)
            if (move != null) {
                Spacer(GlanceModifier.width(4.dp))
                Image(ImageProvider(if (r.places!! > 0) R.drawable.widget_up else R.drawable.widget_down), null, GlanceModifier.size(7.dp, 4.dp), colorFilter = ColorFilter.tint(ink))
                Spacer(GlanceModifier.width(6.dp))
                Text(move, style = caption(ink), maxLines = 1)
            }
        }
    }
}

/** The app's sprite tile: a 1dp edge, the type's tint and its colour as a strip at the foot. */
@Composable
private fun Tile(context: Context, r: WidgetRow, bitmap: Bitmap?, spoken: String, side: Int) =
    Box(tile(side, WidgetColors.edge), contentAlignment = Alignment.Center) {
        Box(tile(side - 2, WidgetColors.tile(r.type)), contentAlignment = Alignment.BottomCenter) {
            Spacer(GlanceModifier.fillMaxWidth().height(3.dp).background(WidgetColors.strip(r.type)))
        }
        if (bitmap == null) Image(ImageProvider(R.drawable.widget_sprite_missing), spoken, GlanceModifier.size((side - 12).dp))
        else {
            // At its own size, so its pixels stay whole; only a smaller tile makes it smaller.
            val d = context.resources.displayMetrics.density
            Image(ImageProvider(bitmap), spoken, GlanceModifier.size(minOf(bitmap.width / d, side - 2f).dp, minOf(bitmap.height / d, side - 2f).dp))
        }
    }

private fun tile(side: Int, colour: ColorProvider) = GlanceModifier.size(side.dp).background(ImageProvider(R.drawable.widget_tile), ContentScale.FillBounds, ColorFilter.tint(colour))

private fun label() = TextStyle(color = WidgetColors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
private fun caption(colour: ColorProvider) = TextStyle(color = colour, fontSize = 11.sp, fontWeight = FontWeight.Medium)
