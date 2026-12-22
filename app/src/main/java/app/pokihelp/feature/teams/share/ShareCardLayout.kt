package app.pokihelp.feature.teams.share

import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.displayName
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.feature.teams.megaTypesByItem
import java.text.BreakIterator
import kotlin.math.ceil

/** One filled slot as the share card shows it, names already looked up. */
data class CardMember(
    val name: String, val spriteId: String, val type: String,
    val itemId: String?, val itemMegaTypes: List<String>?, val itemName: String,
    val ability: String, val nature: String, val moves: List<String>, val shiny: Boolean = false,
)

fun cardMembers(team: Team, data: GameData): List<CardMember> {
    val mega = megaTypesByItem(data.species)
    return team.slots.mapNotNull { slot ->
        val sp = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        CardMember(
            name = displayName(sp), spriteId = sp.spriteId, type = sp.types.first(),
            itemId = slot.item, itemMegaTypes = slot.item?.let(mega::get),
            itemName = slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item",
            ability = slot.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability",
            nature = "${slot.nature.displayName} Nature",
            moves = slot.moves.filterNotNull().map { data.movesById[it]?.name ?: it }, shiny = slot.shiny,
        )
    }
}

enum class CardText(val px: Int) {
    // Departure Mono is drawn on an 11 px grid: multiples of 11 stay crisp.
    Title(55), Name(44), Body(33), Footer(22);

    val lineHeight: Int get() = px + px / 3
}

data class CardRect(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h
}

/** [y] is the top of the line box ([CardText.lineHeight] tall). */
data class CardLine(val text: String, val x: Int, val y: Int, val style: CardText)

/** [item]: where the item icon goes; null when the Pokémon holds nothing. */
data class CardPanel(val member: Int, val box: CardRect, val sprite: CardRect, val item: CardRect?)

data class CardLayout(val width: Int, val height: Int, val header: CardRect, val panels: List<CardPanel>, val lines: List<CardLine>)

/** Card geometry in bitmap px: one full-width panel per Pokémon, name and build on the left, moves on the right. */
object CardSpec {
    const val WIDTH = 1080
    const val MARGIN = 36
    const val PAD = 24
    const val GAP = 24
    const val BORDER = 6
    const val SHADOW = 6
    const val SPRITE = 192 // a 96 px gen5 sprite at 2x
    const val ICON = 64 // a 32-grid item icon at 2x
    const val ICON_GAP = 12
    const val FOOTER = "Made with ${AppIdentity.APP_NAME}"
}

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

/** The title never takes more than two lines. */
const val TITLE_MAX_LINES = 2

fun cardLayout(teamName: String, members: List<CardMember>, measure: CardMeasure): CardLayout {
    val s = CardSpec
    val lines = mutableListOf<CardLine>()
    val innerW = s.WIDTH - 2 * s.MARGIN
    var y = s.MARGIN

    val titleW = (innerW - 2 * s.PAD).toFloat()
    val titleFits = { t: String -> measure(t, CardText.Title) }
    val title = capLines(wrap(teamName.trim().ifEmpty { "Untitled team" }, titleW, titleFits), TITLE_MAX_LINES, titleW, titleFits)
    val header = CardRect(s.MARGIN, y, innerW, 2 * s.PAD + title.size * CardText.Title.lineHeight)
    title.forEachIndexed { i, t -> lines += CardLine(t, s.MARGIN + s.PAD, y + s.PAD + i * CardText.Title.lineHeight, CardText.Title) }
    y = header.bottom + s.GAP

    val textX = s.MARGIN + s.PAD + s.SPRITE + s.PAD
    val colW = (innerW - s.SPRITE - 4 * s.PAD) / 2
    val panels = members.mapIndexed { index, m ->
        val top = y + s.PAD
        fun block(text: String, x: Int, startY: Int, width: Int, style: CardText): Int {
            val wrapped = wrap(text, width.toFloat()) { measure(it, style) }
            wrapped.forEachIndexed { i, t -> lines += CardLine(t, x, startY + i * style.lineHeight, style) }
            return startY + wrapped.size * style.lineHeight
        }
        var ly = block(m.name, textX, top, colW, CardText.Name)
        // Item: icon, then its name beside it, centred on the icon when it fits one line. No item: just the words.
        val item = if (m.itemId == null) null else CardRect(textX, ly, s.ICON, s.ICON)
        if (item == null) ly = block(m.itemName, textX, ly, colW, CardText.Body) else {
            val itemTextW = colW - s.ICON - s.ICON_GAP
            val itemLines = wrap(m.itemName, itemTextW.toFloat()) { measure(it, CardText.Body) }.size
            val itemTextY = if (itemLines == 1) ly + (s.ICON - CardText.Body.lineHeight) / 2 else ly
            block(m.itemName, textX + s.ICON + s.ICON_GAP, itemTextY, itemTextW, CardText.Body)
            ly += maxOf(s.ICON, itemLines * CardText.Body.lineHeight)
        }
        ly = block(m.ability, textX, ly, colW, CardText.Body)
        ly = block(m.nature, textX, ly, colW, CardText.Body)
        var ry = top
        for (move in m.moves.ifEmpty { listOf("No moves") }) ry = block(move, textX + colW + s.PAD, ry, colW, CardText.Body)
        val h = 2 * s.PAD + maxOf(s.SPRITE, ly - top, ry - top)
        CardPanel(index, CardRect(s.MARGIN, y, innerW, h), CardRect(s.MARGIN + s.PAD, top, s.SPRITE, s.SPRITE), item).also { y += h + s.GAP }
    }

    val footerX = (s.WIDTH - ceil(measure(s.FOOTER, CardText.Footer)).toInt()) / 2
    lines += CardLine(s.FOOTER, footerX, y, CardText.Footer)
    return CardLayout(s.WIDTH, y + CardText.Footer.lineHeight + s.MARGIN, header, panels, lines)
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
