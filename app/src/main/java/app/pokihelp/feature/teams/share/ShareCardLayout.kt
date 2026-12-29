package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.art.IconColouring
import app.pokihelp.core.designsystem.art.TypeIcons
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.megaTypesByItem
import java.text.BreakIterator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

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

/** The picture's text styles, in px of the 1080 px page: three times the sizes of the design. [weight] of the phone's own face, or the pixel face. */
enum class CardText(val px: Int, val lineHeight: Int, val weight: Int = 400) {
    Title(54, 66, 600), Label(39, 45, 600), Row(36, 54, 600), Number(39, 54, 600), Cap(33, 42, 500), Section(33, 42, 600),
    Name(33, 39, 600), Small(27, 36), Move(27, 36, 500), Legal(21, 27),
    // The pixel face is drawn on an 11 px grid: multiples of 11 stay crisp.
    Grade(66, 66, PIXEL), Tag(33, 42, PIXEL);

    val pixel: Boolean get() = weight == PIXEL
}

/** [CardText.weight] of the pixel face. */
private const val PIXEL = 0

data class CardRect(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h
    fun overlaps(o: CardRect) = x < o.right && o.x < right && y < o.bottom && o.y < bottom
    fun contains(o: CardRect) = o.x >= x && o.y >= y && o.right <= right && o.bottom <= bottom
}

/** What the renderer draws, in order. Colours are ARGB; every pixel-art op is placed at a whole-number scale of its art. */
sealed interface CardOp {
    /** A stepped pixel frame: an [edge] line [border] px thick, [fill] inside, and corners cut in [corner] steps of [border] px. */
    data class Box(val r: CardRect, val fill: Int, val edge: Int, val border: Int, val corner: Int) : CardOp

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

    /** [y] is the top of the line box ([CardText.lineHeight] tall); [scale] shrinks a line that is too long for its place. */
    data class Text(val text: String, val x: Int, val y: Int, val style: CardText, val color: Int, val scale: Float = 1f) : CardOp
}

/** Any picture the renderer draws: its ops in order, on the 1080 x 1350 px page. */
interface CardPage {
    val ops: List<CardOp>
    val lines: List<CardOp.Text> get() = ops.filterIsInstance<CardOp.Text>()
}

/** [box]: one member's block; [sprite] its frame. */
data class CardPanel(val member: Int, val box: CardRect, val sprite: CardRect)

data class CardLayout(val panels: List<CardPanel>, val qr: CardRect?, val footTop: Int, override val ops: List<CardOp>) : CardPage

/** The team's grade as the picture shows it: its letter with the verdict's colours, and "82". */
data class CardGrade(val letter: String, val tone: StatusTone, val score: String)

/** [score]'s letter and points for a picture; null while the team has no grade. */
internal fun cardGrade(score: TeamScore): CardGrade? = gradeView(score).let { v -> score.grade?.let { CardGrade(v.square, v.tone, "${score.total.roundToInt()}") } }

/** What the team picture shows: [subLine] from [cardSubLine]; [grade] null for a team without one; [qr] the team code's QR, null when it couldn't be made. */
data class CardInput(val teamName: String, val members: List<CardMember>, val subLine: String, val dark: Boolean, val qr: QrCode? = null, val grade: CardGrade? = null)

/** The page every shared picture is drawn on (V7): 360 x 450 dp of the design at three px a dp. */
object CardSpec {
    const val U = 3
    const val WIDTH = 360 * U
    const val HEIGHT = 450 * U
    const val EDGE = 16 * U
    const val LINE = U
    const val COLUMNS = 2
    const val GLYPH = 24 // type art on its 24 grid
    const val QR_QUIET = 4
    /** Below 3 px a module a shared (often recompressed) picture stops scanning reliably. */
    const val QR_MIN_CELL = 3
    /** The code stays smaller than this, however short the team code is. */
    const val QR_MAX = 112 * U
    const val FOOTER = "Made with ${AppIdentity.APP_NAME}"
    const val QR_CAPTION = "Scan in ${AppIdentity.APP_NAME} to copy this team"
    const val NO_MOVES = "No moves"
}

/** "Doubles · Regulation M-D · 24 Dec 2026": only the parts the app knows. */
fun cardSubLine(format: BattleFormat?, regulation: String?, date: String?): String =
    listOfNotNull(
        when (format) { BattleFormat.DOUBLES -> "Doubles"; BattleFormat.SINGLES -> "Singles"; null -> null },
        regulation?.trim()?.replaceFirst("Reg ", "Regulation ")?.takeIf { it.isNotEmpty() }, date?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")

/** "Bold · 32 HP 32 Def 2 SpD": the nature and the Stat Points, in stat order; "Bold · no SP" without any. */
fun cardSpread(nature: Nature, sp: Stats): String =
    nature.displayName + " · " + Stat.entries.filter { sp[it] > 0 }.joinToString(" ") { "${sp[it]} ${it.short}" }.ifEmpty { "no SP" }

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
internal val LINE_SCALES = listOf(1f, 0.95f, 0.9f, 0.85f, 0.8f)

/** [text] for a place [maxPx] wide, and the scale it is drawn at. */
internal fun fitLine(text: String, maxPx: Float, style: CardText, measure: CardMeasure): Pair<String, Float> {
    for (k in LINE_SCALES) if (measure(text, style) * k <= maxPx) return text to k
    val k = LINE_SCALES.last()
    return ellipsize(text, maxPx / k) { measure(it, style) } to k
}

/** The title never takes more than two lines. */
const val TITLE_MAX_LINES = 2

// Painted art is the same every time: keep it for the next card.
private val art = ConcurrentHashMap<String, IntArray>()

private fun rows(a: Array<IntArray>): IntArray = IntArray(a.size * a[0].size) { a[it / a[0].size][it % a[0].size] }
internal fun typeGlyph(type: String): IntArray = art.getOrPut("type:${type.lowercase()}") { rows(TypeIcons.paint(type, CardSpec.GLYPH)) }
internal fun shinyArt(dark: Boolean): ImageVector = WardekoIcons.vector("mark-shiny", if (dark) IconColouring.Dark else IconColouring.Light)

/** The space in and between the members' blocks: [Roomy] as designed; [Tight] leaves room for the code of a full team. */
private enum class BlockSpace(val pad: Int, val small: Int, val gap: Int, val headGap: Int) { Roomy(21, 36, 18, 30), Tight(12, 33, 12, 18) }

/**
 * The team's picture (V7): the grade, the name and the score, then a block a member (two to a row: sprite, name, item, ability, moves,
 * nature and SP), then the foot with the team's QR code. The code keeps at least [CardSpec.QR_MIN_CELL] px a module: the blocks move
 * closer for it, and only a team whose code doesn't fit even then goes without.
 */
fun cardLayout(input: CardInput, measure: CardMeasure): CardLayout {
    fun side(cell: Int) = cell * ((input.qr?.size ?: 0) + 2 * CardSpec.QR_QUIET)
    for (qr in listOf(input.qr, null).distinct()) for (space in BlockSpace.entries) {
        val pen = CardPen(input.dark, measure)
        val (panels, bottom) = blocks(pen, input, space)
        val room = CardSpec.HEIGHT - CardSpec.EDGE - bottom - 4 * CardSpec.U
        val notes = if (qr != null) listOf(CardSpec.QR_CAPTION) else emptyList()
        val cell = if (qr == null) 0 else (6 downTo CardSpec.QR_MIN_CELL).firstOrNull { side(it) <= CardSpec.QR_MAX && pen.footerHeight(notes, side(it)) <= room } ?: continue
        if (qr == null && space != BlockSpace.entries.last() && pen.footerHeight(notes) > room) continue
        val code = pen.footer(notes, qr, cell)
        return CardLayout(panels, code, CardSpec.HEIGHT - CardSpec.EDGE - pen.footerHeight(notes, code?.w ?: 0), pen.ops.toList())
    }
    error("the tight page without a code is always drawn")
}

/** The header and the members' blocks; returns the blocks and where they end. */
private fun blocks(pen: CardPen, input: CardInput, space: BlockSpace): Pair<List<CardPanel>, Int> {
    val s = CardSpec
    var y = pen.header(input.teamName.trim().ifEmpty { "Untitled team" }, input.subLine, input.grade?.let { it.letter to it.tone }, input.grade?.score) + space.headGap
    val gap = 6 * s.U
    val column = (pen.right - pen.left - gap) / s.COLUMNS
    val inner = column - 2 * (8 * s.U)
    val panels = mutableListOf<CardPanel>()
    for (row in input.members.indices.chunked(s.COLUMNS)) {
        val spreads = row.map { i -> input.members[i].let { pen.wrapped(cardSpread(it.nature, it.sp), inner, CardText.Small, 2) } }
        val sprite = 32 * s.U
        val head = maxOf(sprite, CardText.Name.lineHeight + 2 * space.small)
        val h = 2 * space.pad + head + 9 + 2 * space.small + 6 + spreads.maxOf { it.size } * space.small
        row.forEachIndexed { col, i ->
            val m = input.members[i]
            val box = CardRect(pen.left + col * (column + gap), y, column, h)
            pen.panel(box)
            val x = box.x + 8 * s.U
            var ty = y + space.pad
            val frame = CardRect(x, ty + (head - sprite) / 2, sprite, sprite)
            pen.sprite(frame, i, m.type, m.shiny)
            val tx = frame.right + 8 * s.U
            val room = box.right - 8 * s.U - tx
            // A line box is [BlockSpace.small] high here; the text keeps its size and stands in its middle.
            val lift = (CardText.Small.lineHeight - space.small) / 2
            pen.line(m.name, tx, ty, room, CardText.Name, pen.pal.text)
            pen.line(m.itemName, tx, ty + CardText.Name.lineHeight - lift, room, CardText.Small, pen.pal.muted)
            pen.line(m.ability, tx, ty + CardText.Name.lineHeight + space.small - lift, room, CardText.Small, pen.pal.muted)
            ty += head + 9
            moves(pen, m.moves.map { it.name }, x, ty - lift, inner, space.small)
            ty += 2 * space.small + 6
            for (t in spreads[col]) { pen.text(t, x, ty - lift, CardText.Small, pen.pal.muted); ty += space.small }
            panels += CardPanel(i, box, frame)
        }
        y += h + space.gap
    }
    return panels to y - space.gap
}

/** Up to four moves in two columns, the second one against the end; both shrink alike when the names are long. */
private fun moves(pen: CardPen, names: List<String>, x: Int, y: Int, w: Int, step: Int) {
    if (names.isEmpty()) return pen.text(CardSpec.NO_MOVES, x, y, CardText.Move, pen.pal.muted)
    val style = CardText.Move
    fun widest(col: Int) = names.filterIndexed { i, _ -> i % 2 == col }.maxOfOrNull { pen.w(it, style) } ?: 0
    val a = widest(0)
    val b = widest(1)
    val room = w - 12
    val k = LINE_SCALES.firstOrNull { (a + b) * it <= room } ?: LINE_SCALES.last()
    val second = minOf((b * k).toInt() + 1, room - room * a / maxOf(1, a + b))
    names.take(4).forEachIndexed { i, n ->
        val max = if (i % 2 == 0) room - second else second
        pen.text(ellipsize(n, max / k) { pen.measure(it, style) }, if (i % 2 == 0) x else x + w - second, y + i / 2 * step, style, pen.pal.text, k)
    }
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
