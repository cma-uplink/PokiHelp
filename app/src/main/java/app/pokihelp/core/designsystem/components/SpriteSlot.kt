package app.pokihelp.core.designsystem.components

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.MegaBadge
import app.pokihelp.core.designsystem.art.OwnSprites
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.groundShadowSpan
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.spriteFrameFill
import app.pokihelp.core.domain.Sprites
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.network.HttpException
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Pixel = Showdown gen5 pixel sprites, integer-scaled and unfiltered (HOME fallback); Smooth = HOME renders. */
enum class SpriteStyle { Pixel, Smooth }

/** TalkBack's action on a picture that failed to load. */
internal const val RETRY_PICTURE = "Retry picture"

/**
 * Type-tinted tile + sprite with a cast shadow, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot).
 * UI audit A9: while a picture loads, the whole frame shimmers for at most [SPRITE_SHIMMER_MS], then it shows the quiet
 * silhouette; when every source has failed, the frame holds only a retry glyph, and a tap on the slot tries again (TalkBack: the
 * "Retry picture" action). Not a second clickable: a slot inside a tappable row or header would else be two stops at the same spot (ATF DuplicateClickableBounds), so the tap is a gesture and TalkBack gets an action.
 * [bobUp] set (the detail hero only): the sprite lifts 2dp whenever it returns true, over a flat pixel ground shadow that
 * replaces the cast shadow. A graphicsLayer translation in whole pixels, so the layout never moves.
 */
@Composable
fun SpriteSlot(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
    style: SpriteStyle = SpriteStyle.Pixel,
    bobUp: (() -> Boolean)? = null,
    uncropped: Boolean = false, // the sprite viewer: at large sizes the ground margin would cut rows off the sprite
    framed: Boolean = true, // false where the caller draws the frame itself (the picture viewer, whose picture moves inside it)
    peekable: Boolean = true, // false where a long press already means something (a drag, a long-click action)
    tapRetries: Boolean = true, // false where a tap means something else: no retry gesture and no retry glyph
    onPicture: ((SlotPicture) -> Unit)? = null, // told what became of the picture asked for
    itemId: String? = null, // the held item, 16dp in the bottom end corner, 4dp outside; keep 8dp to the next thing
    itemMegaTypes: List<String>? = null,
    watch: Boolean = false, // the "!" mark in the top start corner, 4dp outside; say why in words nearby
) {
    val t = LocalPokiTypeColors.current[primaryType]
    val marked = itemId != null || watch
    // A long press opens the peek card (LocalSpritePeek); a tap stays the parent's.
    val peek = LocalSpritePeek.current.takeIf { peekable && spriteId != null }
    val fire by rememberUpdatedState(rememberFeedback())
    val latestPeek by rememberUpdatedState(peek)
    val latestShiny by rememberUpdatedState(shiny)
    val pressName = LocalLongPressName.current
    val peekModifier = if (peek == null) Modifier else remember(spriteId, pressName) {
        Modifier.peekOnLongPress(pressName) { latestPeek?.let { open -> fire(Feedback.LongPress); open(spriteId!!, latestShiny) } }
    }
    // A form with no gen5 file (spec J §9, controller ruling) falls back in [standInStage] order: its own ani still, then
    // its base form's sprite under a Mega badge, then the crystal drawn in code.
    val base = remember(spriteId) { spriteId?.let(OwnSprites::baseOf) }
    val ownUrl = spriteId?.let { Sprites.gen5(it, shiny) }
    val aniUrl = spriteId?.let { Sprites.animated(it, shiny) }
    // A 404 moves down a step; any other failure does too, but only until [Sprites.retries] says to start over from the top.
    var attempt by remember(ownUrl) { mutableIntStateOf(0) }
    var passing by remember(ownUrl, attempt) { mutableStateOf(false) }
    if (passing) LaunchedEffect(ownUrl, attempt) { Sprites.retries.drop(1).first(); attempt++ }
    val failed = { url: String, e: AsyncImagePainter.State.Error ->
        // 404s are remembered for gen5 and ani only: the HOME picture is asked for wherever one shows.
        if ((e.result.throwable as? HttpException)?.response?.code != 404) passing = true else if (!url.startsWith("${Sprites.BASE}/home")) Sprites.markGen5Missing(url)
    }
    // A shiny form whose gen5-shiny file is only the plain sprite (Sprites.hasGen5Shiny) stands in with its own ani-shiny still.
    val shinyCopy = shiny && spriteId != null && !Sprites.hasGen5Shiny(spriteId)
    var stage by remember(ownUrl, attempt) { mutableIntStateOf(standInStage(base != null || shinyCopy, ownUrl?.let(Sprites::isGen5Missing) == true, aniUrl?.let(Sprites::isGen5Missing) == true)) }
    val ownFailed = { stage = standInStage(true, gen5Missing = true, aniMissing = aniUrl?.let(Sprites::isGen5Missing) == true) }
    val id = if (stage == STAGE_BASE && base != null) base else spriteId
    val url = id?.let { Sprites.gen5(it, shiny) }
    var useHome by remember(url, attempt) { mutableStateOf(url != null && Sprites.isGen5Missing(url)) }
    var homeFailed by remember(url, attempt) { mutableStateOf(id != null && !Sprites.hasHome(id)) }
    // The viewer has no crop, so its picture takes nearly the whole tile: a whole step or two larger than on the ground line.
    val box = size * (if (uncropped) 0.96f else 0.8f)
    val boxPx = with(LocalDensity.current) { box.roundToPx() }
    val scale = Sprites.pixelScale(Sprites.GEN5_PX, boxPx)
    // The base sprite failed live on every source it tries: the crystal drawn in code replaces today's fallback (spec J §3).
    val own = remember(spriteId) { spriteId?.let(OwnSprites::forId) }
    val crystal = own != null && showCrystal(stage, gen5Failed = useHome, homeFailed = homeFailed)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shadow = if (dark) Color(0xFF04051A).copy(alpha = 0.45f) else Color(0xFF2A1F35).copy(alpha = 0.30f)
    // A9: nothing left to try (a network failure waiting for a retry, or both the pixel sprite and the HOME render failed).
    val dead = spriteId != null && !crystal && spriteFailed(passing, gen5Failed = useHome, homeFailed = homeFailed)
    var shown by remember(ownUrl, attempt) { mutableStateOf(false) }
    if (onPicture != null) {
        val picture = if (shown) SlotPicture.Shown else if (!dead && !crystal) SlotPicture.Loading else if (passing) SlotPicture.Offline else SlotPicture.Missing
        val tell by rememberUpdatedState(onPicture)
        LaunchedEffect(picture) { tell(picture) }
    }
    val retry = if (!dead || !tapRetries) Modifier else Modifier.pointerInput(Unit) { detectTapGestures { attempt++ } }
        .semantics { customActions = listOf(CustomAccessibilityAction(RETRY_PICTURE) { attempt++; true }) }
    val c = MaterialTheme.colorScheme
    val waiting = spriteId != null && !shown && !dead && !crystal
    // Most pictures are there at once: the shimmer starts only when one is not (SKELETON_WAIT_MS), so a scrolled list never flickers.
    var phase by remember(ownUrl, attempt) { mutableIntStateOf(0) }
    if (waiting) LaunchedEffect(ownUrl, attempt) { delay(SKELETON_WAIT_MS); phase = 1; delay(SPRITE_SHIMMER_MS - SKELETON_WAIT_MS); phase = 2 }
    val blank = waiting && phase == 1
    val shape = spriteFrameShape(size)
    val pulse = if (blank) rememberSkeletonAlpha() else null
    val frame: @Composable (Modifier) -> Unit = { outer -> Box(
        outer.size(size).semantics { if (contentDescription != null) this.contentDescription = contentDescription }.then(peekModifier).then(retry)
            .then(if (pulse == null) Modifier else Modifier.graphicsLayer { alpha = pulse() })
            .then(if (!framed) Modifier else Modifier.pixelSurface(
                shape = shape, fill = if (blank) MaterialTheme.pokiColors.track else containerColor ?: spriteFrameFill(primaryType, dark),
                borderColor = if (blank) c.outlineVariant else c.outline, depth = SlabDepth.Raised, ramp = SlabRamp(if (blank) c.outlineVariant else t.chip),
            ).clip(shape)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val quiet: @Composable () -> Unit = {
            PixelImage(SpriteSlotArt.silhouette, size * 0.5f, null, tint = t.onTint.copy(alpha = 0.45f))
        }
        // Loading: the frame itself shimmers (at most SPRITE_SHIMMER_MS), then the quiet silhouette.
        val silhouette: @Composable () -> Unit = {
            // With a retry glyph the frame is otherwise empty; too small for the glyph, the silhouette says "no picture".
            if (dead) { if (!retryGlyph(size, tapRetries)) PixelImage(SpriteSlotArt.silhouette, size * 0.5f, null, tint = t.accent) }
            else if (phase == 2) quiet()
        }
        val ground = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        // The shadow is drawn outside the layer, so it stays on the ground while the sprite lifts.
        val living = if (uncropped) Modifier.requiredSize(box) else if (bobUp == null) Modifier else Modifier
            .drawBehind { groundShadow(ground, bobUp()) }
            .graphicsLayer { translationY = if (bobUp()) -PokiMotion.bobDp.dp.snapPx(density) else 0f }
        // The picture's own middle goes to the middle of the tile's face (over its coloured foot). The page header and the viewer keep the ground line.
        val centred = if (uncropped || bobUp != null) null else with(LocalDensity.current) { (size * 0.4f + FOOT / 2).toPx() }
        // An ani still has no margin left to crop, so it may stand up into the tile's own margin (the tile still clips it).
        val clip = if (stage == STAGE_ANI || centred != null) Modifier else Modifier.clip(RectangleShape)
        Box(
            // The viewer's picture stands just clear of the tile's lower edge; elsewhere the ground margin is cropped off.
            (if (uncropped) Modifier.padding(bottom = size * 0.02f).size(box) else Modifier.size(box).padding(bottom = size * 0.1f))
                .then(living).then(clip),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (spriteId == null || id == null || url == null) { quiet(); return@Box }
            if (stage == STAGE_ANI && aniUrl != null) {
                key(aniUrl, attempt) { AniStill(aniUrl, size * 0.8f, loading = silhouette, onLoaded = { shown = true }, onError = { failed(aniUrl, it); stage = if (base != null) STAGE_BASE else STAGE_OWN }) }
                return@Box
            }
            val homeUrl = Sprites.home(id, shiny)
            val smooth: @Composable () -> Unit = {
                SpriteLayers(
                    homeUrl, Modifier.size(box), ContentScale.Fit, FilterQuality.Low, shadow,
                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, castShadow = bobUp == null,
                    centred = centred, onLoaded = { shown = true }, onError = { failed(homeUrl, it); if (stage == STAGE_OWN && base != null) ownFailed() else homeFailed = true }, loadingContent = { silhouette() },
                )
            }
            var loaded by remember(url, attempt) { mutableStateOf(false) }
            if (crystal && own != null) { PixelImage(own, box, null); return@Box }
            // Smooth style, tiles too small to crop safely, or no gen5 art (e.g. new Champions forms) -> HOME render;
            // a failed HOME (offline, not saved) tries the gen5 picture, which loads from disk once saved.
            // Keyed by picture, so a slot moving from a Mega's 404 to its base form never reuses the old request's state.
            val source = slotSource(style == SpriteStyle.Smooth, scale, gen5Failed = useHome, homeFailed = homeFailed)
            val gen5Failed = { e: AsyncImagePainter.State.Error -> failed(url, e); if (stage == STAGE_OWN && base != null) ownFailed() else useHome = true }
            key(url, source, attempt) { if (source == SlotSource.Home) { if (Sprites.hasHome(id)) smooth() else silhouette() } else if (scale == 0) {
                // Too small for whole pixels, and no HOME render to show (offline, or Showdown has none): the pixel sprite, fitted smoothly.
                SpriteLayers(
                    url, Modifier.size(box), ContentScale.Fit, FilterQuality.Low, shadow, dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() },
                    castShadow = bobUp == null, centred = centred, onLoaded = { shown = true }, onError = gen5Failed, loadingContent = { silhouette() },
                )
            } else {
                if (!loaded) silhouette() // outside the requiredSize image so it keeps its own size
                val drawDp = with(LocalDensity.current) { (Sprites.GEN5_PX * scale).toDp() }
                // Whole-number scale, no filtering; a box smaller than 96px crops the sprite's transparent margin.
                SpriteLayers(
                    url, Modifier.requiredSize(drawDp), ContentScale.FillBounds, FilterQuality.None, shadow,
                    dxPx = (2 * scale).toFloat(), castShadow = bobUp == null, centred = centred, onLoaded = { loaded = true; shown = true }, loadingContent = {},
                    onError = gen5Failed,
                )
            } }
        }
        if (stage == STAGE_BASE && !crystal && spriteId != null) MegaBadge(spriteId, size * 0.3f, Modifier.align(Alignment.BottomEnd).padding(size * 0.04f))
        if (dead && retryGlyph(size, tapRetries)) PixelGlyph(Glyphs.retry, Modifier.align(Alignment.Center), tint = if (containerColor == c.inverseSurface) c.inverseOnSurface else c.onSurface) // readable on a selected tile too
    } }
    if (!marked) { frame(modifier); return }
    Box(modifier.size(size)) {
        frame(Modifier)
        if (itemId != null) ItemTile(itemId, itemMegaTypes, Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 2.dp), size = 16.dp, edge = c.outline)
        if (watch) Box(
            Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp).size(16.dp)
                .pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.warningContainer, MaterialTheme.pokiColors.onWarningContainer),
            contentAlignment = Alignment.Center,
        ) { PixelGlyph(Glyphs.watch, tint = MaterialTheme.pokiColors.onWarningContainer) }
    }
}

/** A sprite frame's corners: c2 up to the 40dp list size, c4 above. */
internal fun spriteFrameShape(size: Dp): PixelCornerShape = if (size <= app.pokihelp.core.designsystem.Sprites.row) PixelShapes.c2 else PixelShapes.c4

/**
 * A slot with no Pokémon in it: the raised fill with a step, and a green plus. The caller makes it a button and says what it adds.
 */
@Composable
fun EmptySlot(size: Dp, modifier: Modifier = Modifier, plus: Boolean = true, quiet: Boolean = false) {
    val x = MaterialTheme.pokiColors
    val c = MaterialTheme.colorScheme
    if (quiet) Box(modifier.size(size).pixelSurface(PixelShapes.c2, c.surfaceContainer, c.outlineVariant))
    else Box(
        modifier.size(size).pixelSurface(spriteFrameShape(size), x.raisedFill, MaterialTheme.colorScheme.outline, depth = SlabDepth.Raised, ramp = SlabRamp(x.slabStep)),
        contentAlignment = Alignment.Center,
    ) { if (plus) PixelIcon(PixelIcons.plus, null) }
}

/** How long a loading sprite shows the pixel shimmer before the quiet silhouette (UI audit A9: about a second at most). */
internal const val SPRITE_SHIMMER_MS = 1000L

/** Slots smaller than this show no retry glyph; a tap still retries. */
internal val RETRY_GLYPH_MIN_SLOT = 32.dp

private fun retryGlyph(slot: Dp, tapRetries: Boolean): Boolean = tapRetries && slot >= RETRY_GLYPH_MIN_SLOT

/**
 * Whether a slot has nothing left to try: a failure other than a 404 that waits for the next retry ([passing]), or the pixel
 * sprite and the HOME render both failed (the crystal, when a form has one, is drawn instead and is not a failure).
 */
internal fun spriteFailed(passing: Boolean, gen5Failed: Boolean, homeFailed: Boolean): Boolean = passing || (gen5Failed && homeFailed)

internal const val STAGE_OWN = 0
internal const val STAGE_ANI = 1
internal const val STAGE_BASE = 2

/**
 * Where a slot starts: its own sprite, unless it [hasStandIn] and its gen5 file is known missing; then its ani still unless
 * that is known missing too; then the base form (which falls to the crystal when its own sprite fails).
 */
internal fun standInStage(hasStandIn: Boolean, gen5Missing: Boolean, aniMissing: Boolean): Int = when {
    !hasStandIn || !gen5Missing -> STAGE_OWN
    !aniMissing -> STAGE_ANI
    else -> STAGE_BASE
}

/** The crystal only once the base form's picture has really failed: its gen5 file and its HOME render. */
internal fun showCrystal(stage: Int, gen5Failed: Boolean, homeFailed: Boolean): Boolean = stage == STAGE_BASE && gen5Failed && homeFailed

/**
 * The first frame of a Showdown ani GIF (the platform decoder reads only that frame; no GIF decoder is added), cut to its
 * opaque area and stood on the slot's ground line at [aniScale], so it matches the gen5 sprites around it.
 */
@Composable
private fun AniStill(url: String, box: Dp, loading: @Composable () -> Unit, onLoaded: () -> Unit, onError: (AsyncImagePainter.State.Error) -> Unit) {
    val context = LocalPlatformContext.current
    // The same AsyncImage path as the gen5 sprites (network, disk cache, saved files), at the original size; a software
    // bitmap, because the opaque area is read from its pixels.
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(coil3.size.Size.ORIGINAL).allowHardware(false).build() }
    var loaded by remember(url) { mutableStateOf<coil3.Image?>(null) }
    var still by remember(url) { mutableStateOf<Pair<Bitmap, Rect>?>(null) }
    LaunchedEffect(loaded) {
        val image = loaded ?: return@LaunchedEffect
        still = withContext(Dispatchers.Default) { image.toBitmap().let { b -> b to (opaqueBounds(b) ?: Rect(0, 0, b.width, b.height)) } }
    }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val (bitmap, cut) = still ?: run {
            loading()
            // Laid out (invisibly) while it loads, so it is measured like any other slot picture.
            AsyncImage(
                model = request, contentDescription = null, modifier = Modifier.size(box).graphicsLayer { alpha = 0f },
                onState = {
                    if (it is AsyncImagePainter.State.Success) { loaded = it.result.image; onLoaded() }
                    if (it is AsyncImagePainter.State.Error) onError(it)
                },
            )
            return@Box
        }
        val scale = aniScale(cut.width(), cut.height(), with(density) { box.roundToPx() })
        val painter = remember(bitmap, scale) {
            BitmapPainter(
                bitmap.asImageBitmap(), IntOffset(cut.left, cut.top), IntSize(cut.width(), cut.height()),
                filterQuality = if (scale < 1f) FilterQuality.Low else FilterQuality.None,
            )
        }
        Image(
            painter, null,
            Modifier.wrapContentSize(Alignment.BottomCenter, unbounded = true)
                .size(with(density) { (cut.width() * scale).toDp() }, with(density) { (cut.height() * scale).toDp() }),
            contentScale = ContentScale.FillBounds,
        )
    }
}

/**
 * The scale of a [w]x[h] trimmed still in a slot whose picture box is [boxPx] (80% of the tile): the gen5 sprites' whole
 * number, or the largest one under it that fits the tile. Tiles too small for 1x fit it smoothly (below 1), as they do the
 * HOME renders they show in place of gen5 art.
 */
internal fun aniScale(w: Int, h: Int, boxPx: Int): Float {
    val side = maxOf(w, h, 1)
    return (Sprites.integerScale(Sprites.GEN5_PX, boxPx) downTo 1).firstOrNull { side * it * 4 <= boxPx * 5 }?.toFloat() ?: (boxPx.toFloat() / side)
}

/** The opaque bounding box, so a sprite fills its box instead of the sprite's empty margin; null when fully clear. */
internal fun opaqueBounds(b: Bitmap): Rect? {
    val w = b.width
    val h = b.height
    val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    var l = w; var t = h; var r = -1; var bt = -1
    for (y in 0 until h) for (x in 0 until w) if (px[y * w + x] ushr 24 != 0) {
        if (x < l) l = x
        if (x > r) r = x
        if (y < t) t = y
        if (y > bt) bt = y
    }
    return if (r < 0) null else Rect(l, t, r + 1, bt + 1)
}

/** The tile's coloured foot, which its face stops above. */
private val FOOT = 3.dp

/** Where the middle of each loaded picture's visible part is, by address: the files leave uneven margins around the Pokémon. */
private val spriteMiddles = java.util.concurrent.ConcurrentHashMap<String, Offset>()

/** The middle of [b]'s visible part, as parts of its width and height; the plain middle when nothing shows. */
internal fun spriteMiddle(b: Bitmap): Offset =
    opaqueBounds(b)?.let { Offset((it.left + it.right) / 2f / b.width, (it.top + it.bottom) / 2f / b.height) } ?: Offset(0.5f, 0.5f)

/** Sprite plus a decorative cast shadow: the same (memory-cached) image tinted, squashed to 1/4 height on the sprite's ground line. */
@Composable
private fun SpriteLayers(
    model: String, modifier: Modifier, contentScale: ContentScale, filterQuality: FilterQuality, shadow: Color, dxPx: Float, castShadow: Boolean,
    centred: Float?, // how far over the ground line the picture's middle goes, in px; null: it stands on the line, centred across only
    onLoaded: () -> Unit, onError: (AsyncImagePainter.State.Error) -> Unit, loadingContent: @Composable () -> Unit,
) {
    var loaded by remember(model) { mutableStateOf(false) }
    // The loaded picture's own painter: the shadow draws it again instead of asking for the image a second time.
    var picture by remember(model) { mutableStateOf<Painter?>(null) }
    var middle by remember(model) { mutableStateOf(spriteMiddles[model]) }
    fun moveX(w: Float) = middle?.let { ((0.5f - it.x) * w).roundToInt().toFloat() } ?: 0f
    fun moveY(h: Float) = middle?.let { m -> centred?.let { ((1f - m.y) * h - it).roundToInt().toFloat() } } ?: 0f
    val context = LocalPlatformContext.current
    // A software bitmap, because the middle is read from its pixels.
    val request = remember(model) { ImageRequest.Builder(context).data(model).allowHardware(false).build() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val shadowModifier = modifier.graphicsLayer { scaleY = 0.25f; translationX = dxPx + moveX(size.width); translationY = moveY(size.height); transformOrigin = TransformOrigin(0.5f, 1f) }
        val p = picture
        // A bitmap painter takes the tint per draw. Anything else (a drawable) would be re-tinted by both draws in turn, so it
        // keeps its own request as before.
        if (loaded && castShadow && p is BitmapPainter) Image(
            p, null, shadowModifier, alignment = Alignment.BottomCenter, contentScale = contentScale,
            colorFilter = ColorFilter.tint(shadow, BlendMode.SrcIn),
        ) else if (loaded && castShadow) AsyncImage(
            model = request, contentDescription = null, modifier = shadowModifier,
            contentScale = contentScale, alignment = Alignment.BottomCenter, filterQuality = filterQuality,
            colorFilter = ColorFilter.tint(shadow, BlendMode.SrcIn),
        ) else if (!loaded) loadingContent()
        AsyncImage(
            model = request, contentDescription = null, modifier = modifier.graphicsLayer { translationX = moveX(size.width); translationY = moveY(size.height) }, contentScale = contentScale,
            alignment = Alignment.BottomCenter, filterQuality = filterQuality,
            onState = {
                if (it is AsyncImagePainter.State.Success) {
                    if (middle == null) middle = spriteMiddle(it.result.image.toBitmap()).also { m -> spriteMiddles[model] = m }
                    picture = it.painter; loaded = true; onLoaded()
                }
                if (it is AsyncImagePainter.State.Error) onError(it)
            },
        )
    }
}

/** Flat pixel ground shadow (spec §5): two 2dp rows on the box's ground line, the top row stepped in one pixel at each end. */
private fun DrawScope.groundShadow(color: Color, up: Boolean) {
    val px = 2.dp.snapPx(density)
    val (left, w) = groundShadowSpan(size.width, px, up)
    val top = size.height - 2 * px
    drawRect(color, Offset(left + px, top), Size(w - 2 * px, px))
    drawRect(color, Offset(left, top + px), Size(w, px))
}

internal enum class SlotSource { Gen5, Home }

/**
 * Which picture a slot draws. Gen5 pixel art when it fits at a whole-number scale and hasn't failed; HOME for the Smooth style,
 * small boxes or failed gen5. When HOME fails (offline: only the pixel sprites are saved by default) every slot tries gen5.
 */
internal fun slotSource(smooth: Boolean, scale: Int, gen5Failed: Boolean, homeFailed: Boolean): SlotSource = when {
    gen5Failed -> SlotSource.Home
    (smooth || scale == 0) && !homeFailed -> SlotSource.Home
    else -> SlotSource.Gen5
}
