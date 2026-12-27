package app.pokihelp.feature.teams.share

import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.displayName
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.art.CategoryBadgeArt
import app.pokihelp.core.designsystem.art.DataOrbIcon
import app.pokihelp.core.designsystem.art.IconColouring
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.TypeIcons
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.designsystem.spriteFrameFill
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.megaTypesByItem
import java.text.BreakIterator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/** One move as the card shows it; [type] and [category] are null when the game data doesn't know the move. */
data class CardMove(val name: String, val type: String?, val category: String?)

/** One filled slot as the share card shows it, names already looked up. */
data class CardMember(
    val name: String, val spriteId: String, val types: List<String>,
    val itemId: String?, val itemMegaTypes: List<String>?, val itemName: String,
    val ability: String, val nature: Nature, val sp: Stats, val moves: List<CardMove>, val shiny: Boolean = false,
) {
    /** The primary type: it tints the panel and the sprite frame. */
    val type: String get() = types.first()
}

fun cardMembers(team: Team, data: GameData): List<CardMember> {
    val mega = megaTypesByItem(data.species)
    return team.slots.mapNotNull { slot ->
        val sp = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        CardMember(
            name = displayName(sp), spriteId = sp.spriteId, types = sp.types,
            itemId = slot.item, itemMegaTypes = slot.item?.let(mega::get),
            itemName = slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item",
            ability = slot.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability",
            nature = slot.nature, sp = slot.sp,
            moves = slot.moves.filterNotNull().map { id -> data.movesById[id]?.let { CardMove(it.name, it.type, it.category) } ?: CardMove(id, null, null) },
            shiny = slot.shiny,
        )
    }
}

enum class CardText(val px: Int, val pixel: Boolean = true) {
    // Departure Mono is drawn on an 11 px grid: multiples of 11 stay crisp.
    Title(55), Name(33), Label(22),
    // Move names use the phone's condensed sans, like the app's body text, so they can shrink in small steps (the pixel face
    // can only jump a whole 11 px) and the longest names in the game still fit a half-panel pill.
    Move(24, pixel = false);

    val lineHeight: Int get() = px + px / 3
}

data class CardRect(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h
    fun overlaps(o: CardRect) = x < o.right && o.x < right && y < o.bottom && o.y < bottom
    fun contains(o: CardRect) = o.x >= x && o.y >= y && o.right <= right && o.bottom <= bottom
}

/** What the renderer draws, in order. Colours are ARGB; every pixel-art op is placed at a whole-number scale of its art. */
sealed interface CardOp {
    /** A stepped pixel frame: hard [shadow] px offset down-right, [edge] line [border] px thick, [fill] inside, one-step corners. */
    data class Box(val r: CardRect, val fill: Int, val edge: Int, val border: Int, val shadow: Int = 0, val shadowColor: Int = 0) : CardOp

    data class Fill(val r: CardRect, val color: Int) : CardOp

    /**
     * [w] x [h] ARGB art (0 is clear) drawn unfiltered into [r], which is exactly k times its size. With [itemId] it is that
     * item's own art: the renderer draws Showdown's icon for the item in [r] instead once the item sheet has loaded.
     */
    class Pixels(val r: CardRect, val w: Int, val h: Int, val argb: IntArray, val itemId: String? = null) : CardOp

    /** Member [member]'s sprite in [r] (its frame), clipped inside the frame line; the silhouette in [silhouette] when it didn't load. */
    data class Sprite(val r: CardRect, val member: Int, val silhouette: Int) : CardOp

    /** [code] with its quiet zone filling [r]: [cell] px a module. */
    class Qr(val r: CardRect, val code: QrCode, val cell: Int, val light: Int, val dark: Int) : CardOp

    /** [y] is the top of the line box ([CardText.lineHeight] tall); [scale] shrinks a [CardText.Move] name. */
    data class Text(val text: String, val x: Int, val y: Int, val style: CardText, val color: Int, val scale: Float = 1f) : CardOp
}

/** [item]: where the item icon goes, null when the Pokémon holds nothing. [chips] are the type badges, [pills] the moves in order. */
data class CardPanel(val member: Int, val box: CardRect, val sprite: CardRect, val item: CardRect?, val chips: List<CardRect>, val pills: List<CardRect>)

/** Any card the renderer draws: its size in px and its ops in order. The team card, Meta this week and Built around are all one. */
interface CardPage {
    val width: Int
    val height: Int
    val ops: List<CardOp>
    val lines: List<CardOp.Text> get() = ops.filterIsInstance<CardOp.Text>()
}

data class CardLayout(
    override val width: Int, override val height: Int, val dark: Boolean, val header: CardRect, val panels: List<CardPanel>, val qr: CardRect?,
    override val ops: List<CardOp>,
) : CardPage

/** What the card shows: [subLine] from [cardSubLine]; [qr] the team code's QR, null when it couldn't be made. */
data class CardInput(val teamName: String, val members: List<CardMember>, val subLine: String, val dark: Boolean, val qr: QrCode? = null)

/** Card geometry in bitmap px: a header band, a 2-column grid of member panels, and a footer with the app icon and the QR. */
object CardSpec {
    const val WIDTH = 1080
    const val MARGIN = 24
    const val GAP = 24 // between columns, between rows, and round the grid
    const val BORDER = 6
    const val SHADOW = 6
    const val PAD = 12 // inside a panel's frame
    const val HEADER_PAD = 18
    const val COLUMNS = 2
    const val COLUMN = (WIDTH - 2 * MARGIN - GAP) / COLUMNS
    const val FRAME = 3 // the line of the small frames: sprite, chips, pills, tiles
    const val SPRITE = 192 // a 96 px gen5 sprite at 2x
    const val ICON = 32 // a 32-grid item icon at 1x
    const val GLYPH = 24 // type and category art on their 24 grid at 1x
    const val SHINY = 32 // the 16-grid shiny mark at 2x
    const val APP_ICON = 108 // the Data orb icon's 36 cells at 3 px
    const val FOOTER_ICON = 72 // the same at 2 px
    const val CHIP_H = 36
    const val PILL_H = 44
    const val PILL_GAP = 8
    const val PILL_PAD = 5 // round the glyph and the badge: tight, so the longest names keep their width
    const val QR_MAX = 330
    const val QR_QUIET = 4
    /** Below 3 px a module a shared (often recompressed) picture stops scanning reliably. */
    const val QR_MIN_CELL = 3
    const val FOOTER = "Made with ${AppIdentity.APP_NAME}"
    const val QR_CAPTION = "Scan in ${AppIdentity.APP_NAME} to copy this team"
    const val NO_MOVES = "No moves"
}

/** The card's own colours, from the app's light (parchment) or dark (night) palette. */
data class CardPalette(
    val page: Color, val edge: Color, val shadow: Color, val header: Color, val headerText: Color, val headerSub: Color, val trim: Color,
    val text: Color, val muted: Color, val up: Color, val down: Color, val qrLight: Color, val qrDark: Color,
)

fun cardPalette(dark: Boolean): CardPalette = if (dark) {
    val c = PokiDarkColors
    val e = PokiDarkExtended
    CardPalette(
        page = c.background, edge = c.outline, shadow = e.shadow.compositeOver(c.background), header = e.navTop, headerText = e.accentHi,
        headerSub = c.onSurfaceVariant, trim = e.navTrim, text = c.onSurface, muted = c.onSurfaceVariant, up = e.warning, down = c.error,
        qrLight = Color.White, qrDark = Color.Black,
    )
} else {
    val c = PokiLightColors
    val e = PokiLightExtended
    CardPalette(
        page = c.background, edge = c.outline, shadow = e.shadow.compositeOver(c.background), header = c.primaryContainer, headerText = c.onPrimaryContainer,
        headerSub = c.onSurfaceVariant, trim = e.accentStep, text = c.onSurface, muted = c.onSurfaceVariant, up = e.warning, down = c.error,
        qrLight = Color.White, qrDark = Color.Black,
    )
}

/**
 * A member panel's fill: the card fill lightly tinted by [type] (half way to the type's own tint; 40% at night, where Electric's
 * olive tint would take the nature-down red under 4.5:1), so text keeps its contrast.
 */
fun panelFill(type: String, dark: Boolean): Color =
    if (dark) lerp(PokiDarkExtended.cardFill, pokiTypeColors(true)[type].tint, 0.4f) else lerp(PokiLightExtended.cardFill, pokiTypeColors(false)[type].tint, 0.5f)

/** "Doubles · Reg M-D · 24 Dec 2026": only the parts the app knows. */
fun cardSubLine(format: BattleFormat?, regulation: String?, date: String?): String =
    listOfNotNull(
        when (format) { BattleFormat.DOUBLES -> "Doubles"; BattleFormat.SINGLES -> "Singles"; null -> null },
        regulation?.trim()?.takeIf { it.isNotEmpty() }, date?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")

enum class NaturePart { Name, Up, Down }

/** The nature line: its name, then the raised stat (▲) and the lowered one (▼), as on the Pokémon page's stat block. */
fun natureParts(n: Nature): List<Pair<String, NaturePart>> =
    listOf(n.displayName to NaturePart.Name) +
        listOfNotNull(n.plus?.let { "\u25B2${it.short}" to NaturePart.Up }, n.minus?.let { "\u25BC${it.short}" to NaturePart.Down })

/** "HP 2", "Atk 32", "Spe 32": the stats with Stat Points, in stat order. Empty when none are set. */
fun spParts(sp: Stats): List<String> = Stat.entries.filter { sp[it] > 0 }.map { "${it.short} ${sp[it]}" }

/** Px a module for a [size]-module code (quiet zone included) in [CardSpec.QR_MAX], or null when it would be under [CardSpec.QR_MIN_CELL]. */
fun qrCell(size: Int): Int? = (CardSpec.QR_MAX / (size + 2 * CardSpec.QR_QUIET)).takeIf { it >= CardSpec.QR_MIN_CELL }

/** Width in px of a text drawn in a style: the renderer passes Paint.measureText, so CJK, emoji and fallback fonts measure true. */
typealias CardMeasure = (text: String, style: CardText) -> Float

/** [text] split into grapheme clusters, so a hard break never cuts a surrogate pair or an emoji sequence. */
private fun graphemes(text: String): List<String> {
    val it = BreakIterator.getCharacterInstance().apply { setText(text) }
    val out = mutableListOf<String>()
    var start = it.first()
    var end = it.next()
    while (end != BreakIterator.DONE) { out += text.substring(start, end); start = end; end = it.next() }
    return out
}

/**
 * Greedy word wrap to [maxPx]. A word too wide for a line breaks after a hyphen, and only past that between graphemes
 * (text with no spaces, like Japanese, breaks between characters).
 */
internal fun wrap(text: String, maxPx: Float, fits: (String) -> Float): List<String> {
    fun ok(t: String) = fits(t) <= maxPx
    val pieces = text.split(' ').filter { it.isNotEmpty() }.flatMap { word -> if (ok(word)) listOf(word) else hardPieces(word, ::ok) }
    val lines = mutableListOf<String>()
    var line = ""
    for (p in pieces) {
        val next = if (line.isEmpty() || line.endsWith('-')) line + p else "$line $p"
        if (line.isNotEmpty() && !ok(next)) { lines += line; line = p } else line = next
    }
    if (line.isNotEmpty()) lines += line
    return lines.ifEmpty { listOf("") }
}

/** "Necrozma-Dusk-Mane" -> "Necrozma-", "Dusk-Mane" (joined back without a space by [wrap]); grapheme chunks only when a part is still too wide. */
private fun hardPieces(word: String, ok: (String) -> Boolean): List<String> {
    val out = mutableListOf<String>()
    var cur = ""
    for (part in Regex("[^-]+-?|-").findAll(word).map { it.value }) {
        if (cur.isNotEmpty() && !ok(cur + part)) { out += cur; cur = "" }
        if (ok(part)) { cur += part; continue }
        for (g in graphemes(part)) {
            if (cur.isNotEmpty() && !ok(cur + g)) { out += cur; cur = "" }
            cur += g
        }
    }
    if (cur.isNotEmpty()) out += cur
    return out
}

/** At most [max] lines; a cut last line ends in "…", shortened by graphemes until it fits. */
internal fun capLines(lines: List<String>, max: Int, maxPx: Float, fits: (String) -> Float): List<String> {
    if (lines.size <= max) return lines
    var last = graphemes(lines[max - 1])
    while (last.isNotEmpty() && fits(last.joinToString("") + "…") > maxPx) last = last.dropLast(1)
    return lines.take(max - 1) + (last.joinToString("").trimEnd() + "…")
}

/** [text] on one line in [maxPx]: as it is, or cut by graphemes and ended in "…". */
internal fun ellipsize(text: String, maxPx: Float, fits: (String) -> Float): String {
    if (fits(text) <= maxPx) return text
    var g = graphemes(text)
    while (g.isNotEmpty() && fits(g.joinToString("").trimEnd() + "…") > maxPx) g = g.dropLast(1)
    return g.joinToString("").trimEnd() + "…"
}

/** The app's one-line rule (OneLineText): shrink in 5% steps to 80%, then end in an ellipsis. */
internal val MOVE_SCALES = listOf(1f, 0.95f, 0.9f, 0.85f, 0.8f)

/** A move name for a pill [maxPx] wide, and the scale it is drawn at. */
internal fun fitMoveName(name: String, maxPx: Float, measure: CardMeasure): Pair<String, Float> {
    for (k in MOVE_SCALES) if (measure(name, CardText.Move) * k <= maxPx) return name to k
    val k = MOVE_SCALES.last()
    return ellipsize(name, maxPx / k) { measure(it, CardText.Move) } to k
}

/** The title never takes more than two lines. */
const val TITLE_MAX_LINES = 2

/**
 * [text] on one line in [maxPx] (the app's one-line rule on a card): in [big] when it fits, else in the label face (the floor),
 * else cut by graphemes in the label face and ended in "…".
 */
internal fun fitOneLine(text: String, maxPx: Float, measure: CardMeasure, big: CardText = CardText.Name): Pair<String, CardText> {
    if (measure(text, big) <= maxPx) return text to big
    val label = CardText.Label
    return ellipsize(text, maxPx) { measure(it, label) } to label
}

/**
 * The header band every card starts with, at the top margin: the Data orb icon tile, [title] in the title face (at most
 * [TITLE_MAX_LINES] lines) and [sub] under it. Its ops go into [ops]; returns its frame.
 */
internal fun cardHeader(ops: MutableList<CardOp>, pal: CardPalette, measure: CardMeasure, title: String, sub: String?): CardRect {
    val s = CardSpec
    val label = CardText.Label
    val lh = label.lineHeight
    val labelFits = { t: String -> measure(t, label) }
    fun text(t: String, x: Int, y: Int, style: CardText, color: Color) { ops += CardOp.Text(t, x, y, style, color.toArgb()) }
    val x = s.MARGIN
    val y = s.MARGIN
    val w = s.WIDTH - 2 * s.MARGIN
    val inset = s.BORDER + s.HEADER_PAD
    val tile = s.APP_ICON + 2 * s.FRAME
    val textX = x + inset + tile + s.HEADER_PAD
    val textW = (x + w - inset - textX).toFloat()
    val titleFits = { t: String -> measure(t, CardText.Title) }
    val lines = capLines(wrap(title, textW, titleFits), TITLE_MAX_LINES, textW, titleFits)
    val subLine = sub?.takeIf { it.isNotBlank() }?.let { ellipsize(it, textW, labelFits) }
    val textH = lines.size * CardText.Title.lineHeight + (if (subLine != null) 4 + lh else 0)
    val content = maxOf(tile, textH)
    // The bottom row inside the border is a gold trim, like the edge under the app's parchment bar.
    val h = 2 * inset + content + s.BORDER
    val r = CardRect(x, y, w, h)
    ops += CardOp.Box(r, pal.header.toArgb(), pal.edge.toArgb(), s.BORDER, s.SHADOW, pal.shadow.toArgb())
    ops += CardOp.Fill(CardRect(x + 2 * s.BORDER, r.bottom - 2 * s.BORDER, w - 4 * s.BORDER, s.BORDER), pal.trim.toArgb())
    val top = y + inset
    val tileR = CardRect(x + inset, top + (content - tile) / 2, tile, tile)
    ops += CardOp.Box(tileR, pal.edge.toArgb(), pal.edge.toArgb(), s.FRAME)
    val k = s.APP_ICON / DataOrbIcon.SIZE
    ops += CardOp.Pixels(CardRect(tileR.x + s.FRAME, tileR.y + s.FRAME, DataOrbIcon.SIZE * k, DataOrbIcon.SIZE * k), DataOrbIcon.SIZE, DataOrbIcon.SIZE, DataOrbIcon.pixels)
    var ty = top + (content - textH) / 2
    for (t in lines) { text(t, textX, ty, CardText.Title, pal.headerText); ty += CardText.Title.lineHeight }
    if (subLine != null) text(subLine, textX, ty + 4, label, pal.headerSub)
    return r
}

/**
 * The footer every card ends with, from [top]: the app icon and "Made with", and [code]'s QR with its caption when the code is
 * small enough. Its ops go into [ops]; returns the QR's frame (null without one) and the card's height.
 */
internal fun cardFooter(ops: MutableList<CardOp>, pal: CardPalette, measure: CardMeasure, top: Int, code: QrCode?): Pair<CardRect?, Int> {
    val s = CardSpec
    val label = CardText.Label
    val lh = label.lineHeight
    val labelFits = { t: String -> measure(t, label) }
    fun text(t: String, x: Int, y: Int, style: CardText, color: Color) { ops += CardOp.Text(t, x, y, style, color.toArgb()) }
    val cell = code?.let { qrCell(it.size) }
    val right = s.WIDTH - s.MARGIN
    val qrSide = if (code != null && cell != null) cell * (code.size + 2 * s.QR_QUIET) else 0
    val qrTile = if (qrSide > 0) qrSide + 2 * s.FRAME else 0
    val iconTile = s.FOOTER_ICON + 2 * s.FRAME
    val textX = s.MARGIN + iconTile + 16
    val textW = (if (qrTile > 0) right - qrTile - s.GAP else right) - textX
    val made = ellipsize(s.FOOTER, textW.toFloat()) { measure(it, CardText.Name) }
    val caption = if (qrTile > 0) capLines(wrap(s.QR_CAPTION, textW.toFloat(), labelFits), 2, textW.toFloat(), labelFits) else emptyList()
    val textH = CardText.Name.lineHeight + caption.size * lh
    val h = maxOf(iconTile, textH, qrTile)
    val iconR = CardRect(s.MARGIN, top + (h - iconTile) / 2, iconTile, iconTile)
    ops += CardOp.Box(iconR, pal.edge.toArgb(), pal.edge.toArgb(), s.FRAME)
    val k = s.FOOTER_ICON / DataOrbIcon.SIZE
    ops += CardOp.Pixels(CardRect(iconR.x + s.FRAME, iconR.y + s.FRAME, DataOrbIcon.SIZE * k, DataOrbIcon.SIZE * k), DataOrbIcon.SIZE, DataOrbIcon.SIZE, DataOrbIcon.pixels)
    var ty = top + (h - textH) / 2
    text(made, textX, ty, CardText.Name, pal.text); ty += CardText.Name.lineHeight
    for (t in caption) { text(t, textX, ty, label, pal.muted); ty += lh }
    var qr: CardRect? = null
    if (code != null && cell != null) {
        val tile = CardRect(right - qrTile, top + (h - qrTile) / 2, qrTile, qrTile)
        ops += CardOp.Box(tile, pal.qrLight.toArgb(), pal.edge.toArgb(), s.FRAME, s.SHADOW, pal.shadow.toArgb())
        qr = CardRect(tile.x + s.FRAME, tile.y + s.FRAME, qrSide, qrSide)
        ops += CardOp.Qr(qr, code, cell, pal.qrLight.toArgb(), pal.qrDark.toArgb())
    }
    return qr to top + h + s.SHADOW + s.MARGIN
}

// Painted art is the same every time: keep it for the next card.
private val art = ConcurrentHashMap<String, IntArray>()

private fun rows(a: Array<IntArray>): IntArray = IntArray(a.size * a[0].size) { a[it / a[0].size][it % a[0].size] }
internal fun typeGlyph(type: String): IntArray = art.getOrPut("type:${type.lowercase()}") { rows(TypeIcons.paint(type, CardSpec.GLYPH)) }
internal fun categoryGlyph(category: String): IntArray = art.getOrPut("cat:$category") { rows(CategoryBadgeArt.paint(category, CardSpec.GLYPH)) }
private fun shinyArt(dark: Boolean): ImageVector = WardekoIcons.vector("mark-shiny", if (dark) IconColouring.Dark else IconColouring.Light)

fun cardLayout(input: CardInput, measure: CardMeasure): CardLayout = CardBuilder(input, measure).build()

private class CardBuilder(val input: CardInput, val measure: CardMeasure) {
    val s = CardSpec
    val dark = input.dark
    val pal = cardPalette(dark)
    val types = pokiTypeColors(dark)
    val ops = mutableListOf<CardOp>()
    val label = CardText.Label
    val lh = label.lineHeight
    val labelFits = { t: String -> measure(t, label) }

    fun w(t: String, style: CardText) = measure(t, style)
    fun cw(t: String, style: CardText) = ceil(measure(t, style)).toInt()

    fun text(out: MutableList<CardOp>, t: String, x: Int, y: Int, style: CardText, color: Color, scale: Float = 1f) {
        out += CardOp.Text(t, x, y, style, color.toArgb(), scale)
    }

    /** Lines of [t] in the label face, at most [max], each within [maxPx]. */
    fun labelLines(t: String, maxPx: Int, max: Int = 2) = capLines(wrap(t, maxPx.toFloat(), labelFits), max, maxPx.toFloat(), labelFits)

    /** A small frame with the app chips' bevel: its bottom inner row in [band]. */
    fun chipBox(out: MutableList<CardOp>, r: CardRect, fill: Color, band: Color) {
        val f = s.FRAME
        out += CardOp.Box(r, fill.toArgb(), pal.edge.toArgb(), f)
        out += CardOp.Fill(CardRect(r.x + 2 * f, r.bottom - 2 * f, r.w - 4 * f, f), band.toArgb())
    }

    fun pixels(out: MutableList<CardOp>, x: Int, y: Int, w: Int, h: Int, k: Int, argb: IntArray, itemId: String? = null) {
        out += CardOp.Pixels(CardRect(x, y, w * k, h * k), w, h, argb, itemId)
    }

    fun vector(out: MutableList<CardOp>, v: ImageVector, x: Int, y: Int, k: Int, itemId: String? = null) =
        pixels(out, x, y, v.viewportWidth.toInt(), v.viewportHeight.toInt(), k, vectorPixels(v), itemId)

    fun build(): CardLayout {
        ops += CardOp.Box(CardRect(0, 0, 0, 0), 0, 0, 0) // the card's own edge, sized once the height is known
        val header = header()
        var y = header.bottom + s.SHADOW + s.GAP
        val panels = mutableListOf<CardPanel>()
        for (row in input.members.indices.chunked(s.COLUMNS)) {
            val h = row.maxOf { panel(it, 0, y, null, mutableListOf()).box.h }
            row.forEachIndexed { col, index ->
                // A lone last panel (odd counts) sits in the middle rather than under the left column.
                val x = if (row.size == 1) (s.WIDTH - s.COLUMN) / 2 else s.MARGIN + col * (s.COLUMN + s.GAP)
                panels += panel(index, x, y, h, ops)
            }
            y += h + s.SHADOW + s.GAP
        }
        val (qr, height) = footer(y)
        ops[0] = CardOp.Box(CardRect(0, 0, s.WIDTH, height), pal.page.toArgb(), pal.edge.toArgb(), s.BORDER)
        return CardLayout(s.WIDTH, height, dark, header, panels, qr, ops.toList())
    }

    fun header(): CardRect = cardHeader(ops, pal, measure, input.teamName.trim().ifEmpty { "Untitled team" }, input.subLine)

    /** Lays out member [index] at ([x], [y]) into [out]; [rowH] is the row's height, null to measure the panel's own. */
    fun panel(index: Int, x: Int, y: Int, rowH: Int?, out: MutableList<CardOp>): CardPanel {
        val m = input.members[index]
        val c = types[m.type]
        val body = mutableListOf<CardOp>()
        val inset = s.BORDER + s.PAD
        val ix = x + inset
        val iy = y + inset
        val iw = s.COLUMN - 2 * inset

        // The sprite in its type-tinted frame, the shiny mark in its top corner.
        val sprite = CardRect(ix, iy, s.SPRITE, s.SPRITE)
        val frameFill = spriteFrameFill(m.type, dark)
        body += CardOp.Box(sprite, frameFill.toArgb(), pal.edge.toArgb(), s.FRAME)
        body += CardOp.Sprite(sprite, index, c.onTint.copy(alpha = 0.45f).compositeOver(frameFill).toArgb())
        if (m.shiny) vector(body, shinyArt(dark), sprite.right - s.FRAME - 4 - s.SHINY, sprite.y + s.FRAME + 4, s.SHINY / 16)

        // Beside it: name, type badges, item, ability.
        val rx = ix + s.SPRITE + s.PAD
        val rw = iw - s.SPRITE - s.PAD
        var ry = iy
        if (w(m.name, CardText.Name) <= rw) {
            text(body, m.name, rx, ry, CardText.Name, pal.text); ry += CardText.Name.lineHeight
        } else {
            for (t in labelLines(m.name, rw)) { text(body, t, rx, ry, label, pal.text); ry += lh }
        }
        ry += 4
        val chips = mutableListOf<CardRect>()
        var cx = rx
        var cy = ry
        for (t in m.types) {
            val name = t.uppercase()
            val tc = types[t]
            val chipW = 2 * s.FRAME + 4 + s.GLYPH + 4 + cw(name, label) + 6 // two six-letter types share a line
            if (cx > rx && cx + chipW > rx + rw) { cx = rx; cy += s.CHIP_H + 6 }
            val r = CardRect(cx, cy, chipW, s.CHIP_H)
            chipBox(body, r, tc.chip, tc.rim)
            // One px up: the bevel row at the bottom makes the visual middle sit higher.
            pixels(body, r.x + s.FRAME + 4, r.y + (s.CHIP_H - s.GLYPH) / 2 - 1, s.GLYPH, s.GLYPH, 1, typeGlyph(t))
            text(body, name, r.x + s.FRAME + 4 + s.GLYPH + 4, r.y + (s.CHIP_H - lh) / 2 - 1, label, tc.onChip)
            chips += r
            cx += chipW + 6
        }
        ry = cy + s.CHIP_H + 8
        val item = if (m.itemId == null) {
            text(body, m.itemName, rx, ry, label, pal.muted); ry += lh
            null
        } else {
            val icon = CardRect(rx, ry, s.ICON, s.ICON)
            vector(body, ItemIcons.forItem(m.itemId, m.itemMegaTypes), icon.x, icon.y, 1, itemId = m.itemId)
            val lines = labelLines(m.itemName, rw - s.ICON - 8)
            var ty = if (lines.size == 1) ry + (s.ICON - lh) / 2 else ry
            for (t in lines) { text(body, t, rx + s.ICON + 8, ty, label, pal.text); ty += lh }
            ry += maxOf(s.ICON, lines.size * lh)
            icon
        }
        ry += 4
        for (t in labelLines(m.ability, rw)) { text(body, t, rx, ry, label, pal.text); ry += lh }
        val topH = maxOf(s.SPRITE, ry - iy)

        // Under them, full width: nature, Stat Points, the moves; kept to the panel's bottom so pills line up across a row.
        val spW = cw("SP  ", label)
        val spLines = spLines(spParts(m.sp), iw - spW)
        val pillRows = (m.moves.size + 1) / 2
        val pillsH = if (m.moves.isEmpty()) lh else pillRows * s.PILL_H + (pillRows - 1) * s.PILL_GAP
        val lowerH = lh + (if (spLines.isEmpty()) 0 else 4 + spLines.size * lh) + 12 + pillsH
        val h = rowH ?: (2 * inset + topH + 12 + lowerH)
        var ly = y + h - inset - lowerH
        var nx = ix
        val gap = cw("  ", label)
        text(body, "Nature", nx, ly, label, pal.muted); nx += cw("Nature", label) + gap
        for ((t, part) in natureParts(m.nature)) {
            val color = when (part) { NaturePart.Name -> pal.text; NaturePart.Up -> pal.up; NaturePart.Down -> pal.down }
            text(body, t, nx, ly, label, color); nx += cw(t, label) + gap
        }
        ly += lh
        if (spLines.isNotEmpty()) {
            ly += 4
            text(body, "SP", ix, ly, label, pal.muted)
            for (t in spLines) { text(body, t, ix + spW, ly, label, pal.text); ly += lh }
        }
        ly += 12
        val pills = mutableListOf<CardRect>()
        if (m.moves.isEmpty()) text(body, s.NO_MOVES, ix, ly, label, pal.muted)
        val pw = (iw - s.PILL_GAP) / 2
        m.moves.forEachIndexed { i, mv ->
            val r = CardRect(ix + (i % 2) * (pw + s.PILL_GAP), ly + (i / 2) * (s.PILL_H + s.PILL_GAP), pw, s.PILL_H)
            val tc = types[mv.type ?: "normal"]
            chipBox(body, r, tc.chip, tc.rim)
            val glyphY = r.y + (s.PILL_H - s.GLYPH) / 2 - 1
            var tx = r.x + s.FRAME + s.PILL_PAD
            if (mv.type != null) { pixels(body, tx, glyphY, s.GLYPH, s.GLYPH, 1, typeGlyph(mv.type)); tx += s.GLYPH + s.PILL_PAD }
            var right = r.right - s.FRAME - s.PILL_PAD
            if (mv.category != null) { pixels(body, right - s.GLYPH, glyphY, s.GLYPH, s.GLYPH, 1, categoryGlyph(mv.category)); right -= s.GLYPH + s.PILL_PAD }
            // 2 px slack: a scaled sans measures a hair differently once hinted.
            val (shown, scale) = fitMoveName(mv.name, (right - tx - 2).toFloat(), measure)
            text(body, shown, tx, r.y + (s.PILL_H - CardText.Move.lineHeight) / 2 - 1, CardText.Move, tc.onChip, scale)
            pills += r
        }

        val box = CardRect(x, y, s.COLUMN, h)
        out += CardOp.Box(box, panelFill(m.type, dark).toArgb(), pal.edge.toArgb(), s.BORDER, s.SHADOW, pal.shadow.toArgb())
        out += body
        return CardPanel(index, box, sprite, item, chips, pills)
    }

    /** "HP 2 · Atk 32 · Spe 32", wrapped between stats (never inside "Atk 32") to [maxPx]. */
    fun spLines(parts: List<String>, maxPx: Int): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        for (p in parts) {
            val next = if (line.isEmpty()) p else "$line · $p"
            if (line.isNotEmpty() && w(next, label) > maxPx) { lines += line; line = p } else line = next
        }
        if (line.isNotEmpty()) lines += line
        return lines
    }

    /** The footer from [top]: the app icon and "Made with", and the team's QR with its caption when the code is small enough. Returns the QR and the card's height. */
    fun footer(top: Int): Pair<CardRect?, Int> = cardFooter(ops, pal, measure, top, input.qr)
}

/** ARGB pixels, row by row, of a [app.pokihelp.core.designsystem.art.PixelArt.grid] vector: one rect per run (MoveTo, then a positive relative H). */
internal fun vectorPixels(v: ImageVector): IntArray {
    val w = v.viewportWidth.toInt()
    val out = IntArray(w * v.viewportHeight.toInt())
    for (p in v.root.filterIsInstance<VectorPath>()) {
        val argb = (p.fill as? SolidColor)?.value?.toArgb() ?: continue
        var x = 0
        var y = 0
        for (n in p.pathData) when (n) {
            is PathNode.MoveTo -> { x = n.x.toInt(); y = n.y.toInt() }
            is PathNode.RelativeHorizontalTo -> {
                val dx = n.dx.toInt()
                if (dx > 0) for (i in x until x + dx) out[y * w + i] = argb
                x += dx
            }
            else -> Unit
        }
    }
    return out
}
