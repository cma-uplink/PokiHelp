package app.pokihelp.core.designsystem.art

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.domain.ItemSprites
import app.pokihelp.core.domain.Sprites
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Showdown's item icon sheet ([Sprites.ITEM_SHEET]): fetched once through Coil, whose disk cache keeps it for offline use,
 * decoded once and shared (about 1.8 MB), and cut into cells on demand. Until it is here, offline with nothing cached, or
 * for an item with no cell, callers draw the own [ItemIcons] art, so an item is never blank.
 */
object ItemSheet {
    private val state = MutableStateFlow<Bitmap?>(null)
    val sheet: StateFlow<Bitmap?> = state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    /** [Sprites.retries] when the last fetch failed: asked again only once it moves (network back, app reopened, retry). */
    private var failedAt = -1
    private val cells = ConcurrentHashMap<Int, ImageBitmap>()

    /** Starts the one fetch, unless the sheet is here, a fetch is running, or the last one failed and nothing changed since. */
    @Synchronized
    fun request(context: Context): Job? {
        if (state.value != null) return null
        job?.let { if (it.isActive) return it }
        if (failedAt == Sprites.retries.value) return null
        val app = context.applicationContext
        return scope.launch {
            val bitmap = fetch(app)
            if (bitmap != null) state.value = bitmap else synchronized(this@ItemSheet) { failedAt = Sprites.retries.value }
        }.also { job = it }
    }

    /** The sheet for an off-screen renderer, waiting for the fetch; wrap it in the caller's timeout. Null when it can't load. */
    suspend fun await(context: Context): Bitmap? {
        state.value?.let { return it }
        request(context)?.join()
        return state.value
    }

    private suspend fun fetch(context: Context): Bitmap? = try {
        // Not in Coil's memory cache: this object holds the one decoded copy.
        val request = ImageRequest.Builder(context).data(Sprites.ITEM_SHEET).size(Size.ORIGINAL).allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED).build()
        (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            ?.takeIf { it.width >= ItemSprites.CELL_PX * ItemSprites.COLUMNS && it.config != Bitmap.Config.HARDWARE }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Item [id]'s cell cut from [sheet], kept once cut; null when the item has no cell or the sheet stops short of it. */
    fun cell(sheet: Bitmap, id: String): ImageBitmap? {
        val n = ItemSprites.cell(id)?.takeIf { ItemSprites.fits(it, sheet.width, sheet.height) } ?: return null
        return cells.getOrPut(n) {
            val (x, y) = ItemSprites.origin(n)
            Bitmap.createBitmap(sheet, x, y, ItemSprites.CELL_PX, ItemSprites.CELL_PX).asImageBitmap()
        }
    }
}

/** The shared item sheet once it has loaded, asking for it (again after a failure, when [Sprites.retries] moves); null until then and in previews. */
@Composable
fun rememberItemSheet(): Bitmap? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    val sheet by ItemSheet.sheet.collectAsState()
    val retries by Sprites.retries.collectAsState()
    val missing = sheet == null
    LaunchedEffect(retries, missing) { if (missing) ItemSheet.request(context) }
    return sheet
}

/**
 * Item [id]'s icon as the game shows it (its cell on Showdown's sheet), unfiltered at a whole-number scale, centred in [size];
 * the own [ItemIcons] art ([megaTypes] for a Mega Stone) as [PixelImage] draws it until the sheet is here, or when the item
 * has no cell. [overhang]: a badge with room round it may draw a step bigger than the box ([ItemSprites.scale]); a framed
 * tile keeps it inside. Decorative unless [contentDescription] is set.
 */
@Composable
fun ItemArt(id: String, megaTypes: List<String>?, size: Dp, modifier: Modifier = Modifier, overhang: Boolean = false, contentDescription: String? = null) {
    val sheet = rememberItemSheet()
    val cell = remember(sheet, id) { sheet?.let { ItemSheet.cell(it, id) } }
    if (cell == null) PixelImage(ItemIcons.forItem(id, megaTypes), size, contentDescription, modifier)
    else SheetCell(cell, size, overhang, modifier, contentDescription)
}

/**
 * An item's icon in a glyph spot (a filter chip's leading icon), where [FieldIcon] draws: Showdown's cell, or the own art as
 * [FieldIcon] draws it until the sheet is here. Decorative unless [contentDescription] is set; keep the item's word beside it.
 */
@Composable
fun ItemGlyph(id: String, modifier: Modifier = Modifier, size: Dp = AppIconSize.tile, contentDescription: String? = null) {
    val sheet = rememberItemSheet()
    val cell = remember(sheet, id) { sheet?.let { ItemSheet.cell(it, id) } }
    if (cell == null) FieldIcon(ItemIcons.forItem(id), modifier, size, contentDescription)
    else SheetCell(cell, size, overhang = true, modifier, contentDescription)
}

@Composable
private fun SheetCell(cell: ImageBitmap, size: Dp, overhang: Boolean, modifier: Modifier, contentDescription: String?) {
    val density = LocalDensity.current
    val k = ItemSprites.scale(size.value * density.density, overhang)
    val side = with(density) { (k * ItemSprites.CELL_PX).toDp() }
    val painter = remember(cell) { BitmapPainter(cell, filterQuality = FilterQuality.None) }
    Box(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image } else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(painter, null, Modifier.requiredSize(side))
    }
}
