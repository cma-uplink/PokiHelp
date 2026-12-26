package app.pokihelp.feature.meta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.R
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.designsystem.spriteFrameFill
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.LanternGlowArt
import app.pokihelp.feature.teams.share.SHARE_FAILED
import app.pokihelp.feature.teams.share.SPRITE_TIMEOUT_MS
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.capLines
import app.pokihelp.feature.teams.share.cardPalette
import app.pokihelp.feature.teams.share.drawPixels
import app.pokihelp.feature.teams.share.drawSprite
import app.pokihelp.feature.teams.share.ellipsize
import app.pokihelp.feature.teams.share.loadSprite
import app.pokihelp.feature.teams.share.shareTeamCard
import app.pokihelp.feature.teams.share.steppedBox
import app.pokihelp.feature.teams.share.toRect
import app.pokihelp.feature.teams.share.wrap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil

/** One sprite on the tiers card. */
data class TierCardMember(val spriteId: String, val type: String)

/** One tier on the card: its letter, the sprites shown and how many more were left off ([TIER_CARD_D_MAX]). */
data class TierCardTier(val name: String, val members: List<TierCardMember>, val more: Int = 0)

/** What the tiers card shows: [subLine] under the title, [source] the footer's source line (the live credit, or the battles). */
data class TierCardInput(val subLine: String, val tiers: List<TierCardTier>, val source: String, val dark: Boolean) {
    /** Every sprite in drawing order; [CardOp.Sprite.member] indexes this list. */
    val members: List<TierCardMember> get() = tiers.flatMap { it.members }
}

/** The rest of a long list stays in the app: the card shows this many of tier D, then "+N more". */
const val TIER_CARD_D_MAX = 14

fun tierCardInput(tiers: List<Tier>, subLine: String, source: String, dark: Boolean): TierCardInput = TierCardInput(
    subLine,
    tiers.map { t ->
        val shown = if (t.name == TIER_NAMES.last()) t.rows.take(TIER_CARD_D_MAX) else t.rows
        TierCardTier(t.name, shown.map { TierCardMember(it.species.spriteId, it.species.types.first()) }, t.rows.size - shown.size)
    },
    source, dark,
)

/** "+12 more". */
fun moreText(n: Int): String = "+$n more"

/** The card's sub-line: "Doubles · Smogon · M-C · Nov 2026", or "Doubles · updated 22 Dec 2026" for live ranks. */
fun tierCardSubLine(s: MetaState): String {
    val format = if (s.doubles) "Doubles" else "Singles"
    s.live?.let { return "$format · updated ${dateText(it.updated)}" }
    val f = s.format ?: return format
    return "$format · ${shortSourceText(s.file?.label.orEmpty().ifEmpty { "Smogon" }, f)}"
}

/** The card's source line: the live credit with the site, as their API rules ask, else "From N battles · <month>". */
fun tierCardSource(s: MetaState): String =
    if (s.live != null) "$BATTLE_DATA_CREDIT · championsbattledata.com" else s.format?.let(::battlesLine) ?: s.file?.label.orEmpty()

/** Card geometry in bitmap px, in the team card's style: a header band, one framed panel per tier, a footer with the lantern. */
object TierCardSpec {
    const val WIDTH = 1080
    const val MARGIN = 24
    const val GAP = 24
    const val BORDER = 6
    const val SHADOW = 6
    const val PAD = 12
    const val FRAME = 3
    const val TILE = 104 // a 96 px gen5 sprite at 1x, inside its frame
    const val TILE_GAP = 8
    const val APP_ICON = 108
    const val FOOTER_ICON = 72
    val FOOTER = "Made with ${AppIdentity.APP_NAME}"
}

/** A laid-out tiers card: [panels] are the tier boxes (for tests), [ops] what the renderer draws in order. */
data class TierCardLayout(val width: Int, val height: Int, val panels: List<CardRect>, val sprites: List<CardRect>, val ops: List<CardOp>) {
    val lines: List<CardOp.Text> get() = ops.filterIsInstance<CardOp.Text>()
}

fun tierCardLayout(input: TierCardInput, measure: CardMeasure): TierCardLayout {
    val s = TierCardSpec
    val pal = cardPalette(input.dark)
    val types = pokiTypeColors(input.dark)
    val label = CardText.Label
    val lh = label.lineHeight
    val labelFits = { t: String -> measure(t, label) }
    val ops = mutableListOf<CardOp>()
    fun text(t: String, x: Int, y: Int, style: CardText, color: Color) { ops += CardOp.Text(t, x, y, style, color.toArgb()) }
    fun lantern(x: Int, y: Int, side: Int) {
        val tile = CardRect(x, y, side + 2 * s.FRAME, side + 2 * s.FRAME)
        ops += CardOp.Box(tile, pal.edge.toArgb(), pal.edge.toArgb(), s.FRAME)
        val k = side / LanternGlowArt.SIZE
        ops += CardOp.Pixels(CardRect(tile.x + s.FRAME, tile.y + s.FRAME, LanternGlowArt.SIZE * k, LanternGlowArt.SIZE * k), LanternGlowArt.SIZE, LanternGlowArt.SIZE, LanternGlowArt.pixels)
    }
    ops += CardOp.Box(CardRect(0, 0, 0, 0), 0, 0, 0) // the card's own edge, sized once the height is known

    // Header: the lantern, the heading, the sub-line; a gold trim on its bottom row, as on the team card.
    val hx = s.MARGIN
    val hw = s.WIDTH - 2 * s.MARGIN
    val inset = s.BORDER + 18
    val iconTile = s.APP_ICON + 2 * s.FRAME
    val textX = hx + inset + iconTile + 18
    val textW = (hx + hw - inset - textX).toFloat()
    val title = ellipsize(TIERS_HEADING, textW) { measure(it, CardText.Title) }
    val sub = input.subLine.takeIf { it.isNotBlank() }?.let { ellipsize(it, textW, labelFits) }
    val textH = CardText.Title.lineHeight + (if (sub != null) 4 + lh else 0)
    val content = maxOf(iconTile, textH)
    val header = CardRect(hx, s.MARGIN, hw, 2 * inset + content + s.BORDER)
    ops += CardOp.Box(header, pal.header.toArgb(), pal.edge.toArgb(), s.BORDER, s.SHADOW, pal.shadow.toArgb())
    ops += CardOp.Fill(CardRect(hx + 2 * s.BORDER, header.bottom - 2 * s.BORDER, hw - 4 * s.BORDER, s.BORDER), pal.trim.toArgb())
    lantern(hx + inset, header.y + inset + (content - iconTile) / 2, s.APP_ICON)
    var ty = header.y + inset + (content - textH) / 2
    text(title, textX, ty, CardText.Title, pal.headerText); ty += CardText.Title.lineHeight
    if (sub != null) text(sub, textX, ty + 4, label, pal.headerSub)

    // One panel per tier: the letter tile, then the sprites in rows.
    val panelFill = if (input.dark) PokiDarkExtended.cardFill else PokiLightExtended.cardFill
    val pin = s.BORDER + s.PAD
    val spriteX = s.MARGIN + pin + s.TILE + s.PAD
    val perRow = maxOf(1, (s.WIDTH - s.MARGIN - pin - spriteX + s.TILE_GAP) / (s.TILE + s.TILE_GAP))
    val panels = mutableListOf<CardRect>()
    val sprites = mutableListOf<CardRect>()
    var y = header.bottom + s.SHADOW + s.GAP
    var member = 0
    for (t in input.tiers) {
        val rows = ceil(t.members.size / perRow.toDouble()).toInt()
        val gridH = rows * s.TILE + maxOf(0, rows - 1) * s.TILE_GAP + (if (t.more > 0) s.TILE_GAP + lh else 0)
        val box = CardRect(s.MARGIN, y, s.WIDTH - 2 * s.MARGIN, 2 * pin + maxOf(s.TILE, gridH))
        ops += CardOp.Box(box, panelFill.toArgb(), pal.edge.toArgb(), s.BORDER, s.SHADOW, pal.shadow.toArgb())
        val letter = CardRect(box.x + pin, box.y + pin, s.TILE, s.TILE)
        val swatch = tierSwatch(t.name, input.dark) // the same graded ramp as the app's tier letters
        ops += CardOp.Box(letter, swatch.fill.toArgb(), pal.edge.toArgb(), s.FRAME)
        text(t.name, letter.x + (s.TILE - ceil(measure(t.name, CardText.Title)).toInt()) / 2, letter.y + (s.TILE - CardText.Title.lineHeight) / 2, CardText.Title, swatch.ink)
        t.members.forEachIndexed { i, m ->
            val r = CardRect(spriteX + (i % perRow) * (s.TILE + s.TILE_GAP), box.y + pin + (i / perRow) * (s.TILE + s.TILE_GAP), s.TILE, s.TILE)
            val fill = spriteFrameFill(m.type, input.dark)
            ops += CardOp.Box(r, fill.toArgb(), pal.edge.toArgb(), s.FRAME)
            ops += CardOp.Sprite(r, member++, types[m.type].onTint.copy(alpha = 0.45f).compositeOver(fill).toArgb())
            sprites += r
        }
        if (t.more > 0) text(moreText(t.more), spriteX, box.y + pin + rows * (s.TILE + s.TILE_GAP), label, pal.muted)
        panels += box
        y = box.bottom + s.SHADOW + s.GAP
    }

    // Footer: the lantern, "Made with", and the source (the live credit in full, wrapped, never cut).
    val footIcon = s.FOOTER_ICON + 2 * s.FRAME
    val fx = s.MARGIN + footIcon + 16
    val fw = (s.WIDTH - s.MARGIN - fx).toFloat()
    val made = ellipsize(s.FOOTER, fw) { measure(it, CardText.Name) }
    val source = input.source.takeIf { it.isNotBlank() }?.let { capLines(wrap(it, fw, labelFits), 3, fw, labelFits) }.orEmpty()
    val footTextH = CardText.Name.lineHeight + source.size * lh
    val fh = maxOf(footIcon, footTextH)
    lantern(s.MARGIN, y + (fh - footIcon) / 2, s.FOOTER_ICON)
    var fy = y + (fh - footTextH) / 2
    text(made, fx, fy, CardText.Name, pal.text); fy += CardText.Name.lineHeight
    for (line in source) { text(line, fx, fy, label, pal.muted); fy += lh }
    val height = y + fh + s.SHADOW + s.MARGIN
    ops[0] = CardOp.Box(CardRect(0, 0, s.WIDTH, height), pal.page.toArgb(), pal.edge.toArgb(), s.BORDER)
    return TierCardLayout(s.WIDTH, height, panels, sprites, ops.toList())
}

/** The tiers card as a bitmap, off the main thread; a sprite that doesn't load in time draws the silhouette. */
suspend fun renderTierCard(context: Context, input: TierCardInput): Bitmap {
    val members = input.members
    val sprites = withContext(Dispatchers.IO) {
        coroutineScope { members.map { async { withTimeoutOrNull(SPRITE_TIMEOUT_MS) { loadSprite(context, it.spriteId, false) } } }.awaitAll() }
    }
    return withContext(Dispatchers.Default) {
        val pixel = Paint().apply { typeface = context.resources.getFont(R.font.app_pixel); isAntiAlias = false }
        val sans = Paint().apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); isAntiAlias = true }
        fun paint(style: CardText) = if (style.pixel) pixel else sans
        val layout = tierCardLayout(input) { t, style -> paint(style).run { textSize = style.px.toFloat(); measureText(t) } }
        val bmp = try {
            Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            throw IllegalStateException("not enough memory for the card", e)
        }
        val c = Canvas(bmp)
        val fill = Paint()
        for (op in layout.ops) when (op) {
            is CardOp.Box -> steppedBox(c, fill, op)
            is CardOp.Fill -> { fill.color = op.color; c.drawRect(op.r.toRect(), fill) }
            is CardOp.Pixels -> drawPixels(c, op.argb, op.w, op.h, op.r, tint = null)
            is CardOp.Sprite -> drawSprite(c, op.r, sprites.getOrNull(op.member), op.silhouette)
            is CardOp.Qr -> Unit // the tiers card has no code
            is CardOp.Text -> {
                val p = paint(op.style)
                p.textSize = op.style.px * op.scale
                p.color = op.color
                val fm = p.fontMetricsInt
                c.drawText(op.text, op.x.toFloat(), (op.y + (op.style.lineHeight - (fm.descent - fm.ascent)) / 2 - fm.ascent).toFloat(), p)
            }
        }
        bmp
    }
}

/** "Share tiers": the card's preview with Share (the sheet's one gold action) and Close; it follows the app's theme. */
@Composable
internal fun TierShareSheet(s: MetaState, tiers: List<Tier>, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val input = remember(s, tiers, dark) { tierCardInput(tiers, tierCardSubLine(s), tierCardSource(s), dark) }
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(input) {
        failed = false
        card = try { renderTierCard(context, input) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true; null }
    }
    PixelBottomSheet(onDismiss) {
        BoxWithConstraints {
            val cardMax = maxHeight * 0.6f
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(SHARE_TIERS, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
                val bmp = card
                when {
                    failed -> NoteRow("Couldn't make the picture. Close this and try again.")
                    bmp != null -> Image(
                        bmp.asImageBitmap(), "$TIERS_HEADING picture: " + tiers.joinToString("; ") { t -> "${t.name}: " + t.rows.joinToString(", ") { it.name } },
                        Modifier.fillMaxWidth().heightIn(max = cardMax), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
                    )
                    else -> SkeletonBlock(Modifier.align(Alignment.CenterHorizontally).heightIn(max = cardMax).aspectRatio(0.6f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelButton("Share", {
                        val b = bmp ?: return@PixelButton
                        scope.launch {
                            try {
                                shareTeamCard(context, b, TIERS_HEADING, chooser = "Share tiers picture")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                onMessage(SHARE_FAILED)
                            } catch (e: OutOfMemoryError) {
                                onMessage(SHARE_FAILED)
                            }
                        }
                    }, Modifier.weight(1f), enabled = bmp != null, icon = ShareIcons.image)
                    PixelButton("Close", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                }
            }
        }
    }
}
