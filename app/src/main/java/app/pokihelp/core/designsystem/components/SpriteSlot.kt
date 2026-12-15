package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.mutableIntStateOf
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.groundShadowSpan
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.art.MegaBadge
import app.pokihelp.core.designsystem.art.OwnSprites
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.domain.Sprites
import coil3.compose.AsyncImage
import coil3.network.HttpException
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage

/** Pixel = Showdown gen5 pixel sprites, integer-scaled and unfiltered (HOME fallback); Smooth = HOME renders. */
enum class SpriteStyle { Pixel, Smooth }

/**
 * Type-tinted tile + sprite with a cast shadow, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot).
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
) {
    val t = LocalPokiTypeColors.current[primaryType]
    // A form with no gen5 file (spec J §9, controller ruling) falls back in [standInStage] order: its own ani still, then
    // its base form's sprite under a Mega badge, then the crystal drawn in code.
    val base = remember(spriteId) { spriteId?.let(OwnSprites::baseOf) }
    val ownUrl = spriteId?.let { Sprites.gen5(it, shiny) }
    val aniUrl = spriteId?.let { Sprites.animated(it, shiny) }
    var stage by remember(ownUrl) { mutableIntStateOf(standInStage(base != null, ownUrl?.let(Sprites::isGen5Missing) == true, aniUrl?.let(Sprites::isGen5Missing) == true)) }
    val ownFailed = { stage = standInStage(true, gen5Missing = true, aniMissing = aniUrl?.let(Sprites::isGen5Missing) == true) }
    val id = if (stage == STAGE_BASE && base != null) base else spriteId
    val url = id?.let { Sprites.gen5(it, shiny) }
    var useHome by remember(url) { mutableStateOf(url != null && Sprites.isGen5Missing(url)) }
    var homeFailed by remember(url) { mutableStateOf(false) }
    val boxPx = with(LocalDensity.current) { (size * 0.8f).roundToPx() }
    val scale = Sprites.pixelScale(Sprites.GEN5_PX, boxPx)
    // The base sprite failed live on every source it tries: the crystal drawn in code replaces today's fallback (spec J §3).
    val own = remember(spriteId) { spriteId?.let(OwnSprites::forId) }
    val crystal = own != null && showCrystal(stage, gen5Failed = useHome, homeFailed = homeFailed, pixelFits = scale > 0)
    // The base-plus-stone stand-in of a form not in Champions: TalkBack hears the same words the header shows.
    val notInChampions = stage == STAGE_BASE && spriteId != null && OwnSprites.notInChampions(spriteId)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shadow = if (dark) Color(0xFF04051A).copy(alpha = 0.45f) else Color(0xFF2A1F35).copy(alpha = 0.30f)
    Box(
        modifier.size(size).semantics {
            if (contentDescription != null) this.contentDescription = if (notInChampions) "$contentDescription, ${OwnSprites.NOT_IN_CHAMPIONS}" else contentDescription
        }
            .pixelSurface(
                shape = if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4, fill = containerColor ?: t.tint,
                borderColor = MaterialTheme.colorScheme.outline, shadowColor = MaterialTheme.pokiColors.shadow, shadowOffset = 2.dp,
                bevel = false, bevelHi = MaterialTheme.pokiColors.bevelHi, bevelLo = MaterialTheme.pokiColors.bevelLo,
                depth = SlabDepth.Low, ramp = SlabRamp(MaterialTheme.pokiColors.bevelHi, t.accent, t.rim, MaterialTheme.colorScheme.outline),
            ).clip(if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val silhouette: @Composable () -> Unit = {
            PixelImage(SpriteSlotArt.silhouette, size * 0.5f, null, tint = t.onTint.copy(alpha = 0.45f))
        }
        val ground = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        // The shadow is drawn outside the layer, so it stays on the ground while the sprite lifts.
        val living = if (bobUp == null) Modifier else Modifier
            .drawBehind { groundShadow(ground, bobUp()) }
            .graphicsLayer { translationY = if (bobUp()) -PokiMotion.bobDp.dp.snapPx(density) else 0f }
        Box(Modifier.size(size * 0.8f).padding(bottom = size * 0.1f).then(living).clip(RectangleShape), contentAlignment = Alignment.BottomCenter) {
            if (spriteId == null || id == null || url == null) { silhouette(); return@Box }
            if (stage == STAGE_ANI && aniUrl != null) {
                key(aniUrl) {
                    AniStill(aniUrl, size * 0.8f, loading = silhouette, onError = {
                        if ((it.result.throwable as? HttpException)?.response?.code == 404) Sprites.markGen5Missing(aniUrl)
                        stage = STAGE_BASE
                    })
                }
                return@Box
            }
            val smooth: @Composable () -> Unit = {
                SpriteLayers(
                    Sprites.home(id, shiny), Modifier.size(size * 0.8f), ContentScale.Fit, FilterQuality.Low, shadow,
                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, castShadow = bobUp == null,
                    onLoaded = {}, onError = { if (stage == STAGE_OWN && base != null) ownFailed() else homeFailed = true }, loadingContent = { silhouette() },
                )
            }
            var loaded by remember(url) { mutableStateOf(false) }
            if (crystal && own != null) { PixelImage(own, size * 0.8f, null); return@Box }
            // Smooth style, tiles too small to crop safely, or no gen5 art (e.g. new Champions forms) -> HOME render;
            // a failed HOME (offline, not saved) tries the gen5 picture, which loads from disk once saved.
            // Keyed by picture, so a slot moving from a Mega's 404 to its base form never reuses the old request's state.
            val source = slotSource(style == SpriteStyle.Smooth, scale, gen5Failed = useHome, homeFailed = homeFailed)
            key(url, source) { if (source == SlotSource.Home) smooth() else {
                if (!loaded) silhouette() // outside the requiredSize image so it keeps its own size
                val drawDp = with(LocalDensity.current) { (Sprites.GEN5_PX * scale).toDp() }
                // Whole-number scale, no filtering; a box smaller than 96px crops the sprite's transparent margin.
                SpriteLayers(
                    url, Modifier.requiredSize(drawDp), ContentScale.FillBounds, FilterQuality.None, shadow,
                    dxPx = (2 * scale).toFloat(), castShadow = bobUp == null, onLoaded = { loaded = true }, loadingContent = {},
                    onError = {
                        // Only a 404 means "no gen5 art"; offline/transient errors still fall back but aren't remembered.
                        if ((it.result.throwable as? HttpException)?.response?.code == 404) Sprites.markGen5Missing(url)
                        if (stage == STAGE_OWN && base != null) ownFailed() else useHome = true
                    },
                )
            } }
        }
        if (stage == STAGE_BASE && !crystal && spriteId != null) MegaBadge(spriteId, size * 0.3f, Modifier.align(Alignment.BottomEnd).padding(size * 0.04f))
    }
}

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

/**
 * The crystal only once the base form's picture has really failed: its HOME render, and its gen5 file too when the slot
 * can draw pixel art at all ([pixelFits]; smaller slots only ever try HOME).
 */
internal fun showCrystal(stage: Int, gen5Failed: Boolean, homeFailed: Boolean, pixelFits: Boolean): Boolean =
    stage == STAGE_BASE && homeFailed && (gen5Failed || !pixelFits)

/**
 * The first frame of a Showdown ani GIF (the platform decoder reads only that frame; no GIF decoder is added), centred at
 * a whole-number scale with no filtering: the largest multiple that fits [box], or 1/n when the picture is bigger.
 */
@Composable
private fun AniStill(url: String, box: Dp, loading: @Composable () -> Unit, onError: (AsyncImagePainter.State.Error) -> Unit) {
    val context = LocalPlatformContext.current
    // The same AsyncImage path as the gen5 sprites (network, disk cache, saved files); the original size so the whole-number
    // scale is worked out from the picture's real pixels.
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(coil3.size.Size.ORIGINAL).build() }
    var px by remember(url) { mutableStateOf<Pair<Int, Int>?>(null) }
    val density = LocalDensity.current
    val boxPx = with(density) { box.roundToPx() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val drawn = px?.let { (w, h) -> aniDrawPx(w, h, boxPx) }
        if (drawn == null) loading()
        AsyncImage(
            model = request, contentDescription = null,
            // Laid out (invisibly) while it loads, so it is measured and drawn like any other slot picture.
            modifier = if (drawn == null) Modifier.size(box).graphicsLayer { alpha = 0f }
            else Modifier.requiredSize(with(density) { drawn.first.toDp() }, with(density) { drawn.second.toDp() }),
            contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None,
            onState = {
                if (it is AsyncImagePainter.State.Success) px = it.result.image.width to it.result.image.height
                if (it is AsyncImagePainter.State.Error) onError(it)
            },
        )
    }
}

/** An ani picture's drawn size in px: whole-number up-scaled to fit [boxPx], or divided by the smallest whole number that fits. */
internal fun aniDrawPx(w: Int, h: Int, boxPx: Int): Pair<Int, Int> {
    val side = maxOf(w, h, 1)
    return if (side <= boxPx) (boxPx / side).let { k -> w * k to h * k }
    else ((side + boxPx - 1) / boxPx).let { d -> w / d to h / d }
}

/** Sprite plus a decorative cast shadow: the same (memory-cached) image tinted, squashed to 1/4 height on the sprite's ground line. */
@Composable
private fun SpriteLayers(
    model: String, modifier: Modifier, contentScale: ContentScale, filterQuality: FilterQuality, shadow: Color, dxPx: Float, castShadow: Boolean,
    onLoaded: () -> Unit, onError: (AsyncImagePainter.State.Error) -> Unit, loadingContent: @Composable () -> Unit,
) {
    var loaded by remember(model) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        if (loaded && castShadow) AsyncImage(
            model = model, contentDescription = null,
            modifier = modifier.graphicsLayer { scaleY = 0.25f; translationX = dxPx; transformOrigin = TransformOrigin(0.5f, 1f) },
            contentScale = contentScale, alignment = Alignment.BottomCenter, filterQuality = filterQuality,
            colorFilter = ColorFilter.tint(shadow, BlendMode.SrcIn),
        ) else if (!loaded) loadingContent()
        AsyncImage(
            model = model, contentDescription = null, modifier = modifier, contentScale = contentScale,
            alignment = Alignment.BottomCenter, filterQuality = filterQuality,
            onState = {
                if (it is AsyncImagePainter.State.Success) { loaded = true; onLoaded() }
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
 * small boxes or failed gen5. When HOME fails (offline, not saved) a slot tries gen5, which loads if it was saved (spec §2).
 */
internal fun slotSource(smooth: Boolean, scale: Int, gen5Failed: Boolean, homeFailed: Boolean): SlotSource = when {
    scale == 0 || gen5Failed -> SlotSource.Home
    smooth && !homeFailed -> SlotSource.Home
    else -> SlotSource.Gen5
}

@Composable
internal fun SpriteSlotSamples() = Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
    SpriteSlot(null, "dragon", 56.dp, contentDescription = "Garchomp")
    SpriteSlot(null, "fire", 96.dp, contentDescription = "Incineroar")
    SpriteSlot(null, "dragon", 144.dp, contentDescription = "Garchomp")
}

@Preview(showBackground = true) @Composable private fun SlotLight() = PokiHelpTheme(darkTheme = false) { Surface { SpriteSlotSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SlotDark() = PokiHelpTheme(darkTheme = true) { Surface { SpriteSlotSamples() } }
