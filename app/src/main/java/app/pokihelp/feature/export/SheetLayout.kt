package app.pokihelp.feature.export

import app.pokihelp.feature.teams.share.capLines
import app.pokihelp.feature.teams.share.wrap

/** Text styles in points. [mono]: Departure Mono (labels, numbers), else Inter; [semi]: weight 600. */
enum class SheetText(val pt: Float, val mono: Boolean = false, val semi: Boolean = false, val muted: Boolean = false) {
    Eyebrow(8f, mono = true, muted = true),
    Title(20f, semi = true),
    Name(11f, semi = true),
    Label(7f, mono = true, muted = true),
    Body(9.5f),
    Heading(9f, mono = true),
    Table(7.5f),
    TableSemi(7.5f, semi = true),
    TableMono(7.5f, mono = true),
    Footer(7f, muted = true);

    val lineHeight: Float get() = pt * 1.3f
}

/** [y] is the top of the line box ([SheetText.lineHeight] tall). */
data class SheetLine(val text: String, val x: Float, val y: Float, val style: SheetText)

/** FRAME: 0.75 pt ink outline; BAND: light grey fill (block headers); SHADE: lighter fill (my rows); RULE: solid ink. */
enum class RectKind { FRAME, BAND, SHADE, RULE }
data class SheetRect(val x: Float, val y: Float, val w: Float, val h: Float, val kind: RectKind) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
}

/** Where an offline sprite goes; the renderer draws it at a whole-number scale inside [box], or nothing. */
data class SheetSprite(val spriteId: String, val box: SheetRect)

data class SheetPage(val lines: List<SheetLine>, val rects: List<SheetRect>, val sprites: List<SheetSprite>)

/** Width in points of a text drawn in a style: the renderer passes Paint.measureText. */
typealias SheetMeasure = (text: String, style: SheetText) -> Float

/** A4 in points, 36 pt margins (spec 8.8). */
object SheetSpec {
    const val W = 595f
    const val H = 842f
    const val M = 36f
    const val INNER = W - 2 * M
    const val GAP = 12f
    const val PAD = 8f
    const val SPRITE = 64f
    const val LABEL_W = 44f
    const val SPEED_W = 150f
    const val FOOTER = "Made with PokiHelp"
}

private class PageBuilder(val measure: SheetMeasure) {
    val lines = mutableListOf<SheetLine>()
    val rects = mutableListOf<SheetRect>()
    val sprites = mutableListOf<SheetSprite>()

    /** [text] wrapped to [width], at most [maxLines] (a cut last line ends in "…"). */
    fun wrapped(text: String, width: Float, style: SheetText, maxLines: Int = Int.MAX_VALUE): List<String> {
        val fits = { t: String -> measure(t, style) }
        return capLines(wrap(text, width, fits), maxLines.coerceAtLeast(1), width, fits)
    }

    fun emit(ls: List<String>, x: Float, y: Float, style: SheetText): Float {
        ls.forEachIndexed { i, t -> lines += SheetLine(t, x, y + i * style.lineHeight, style) }
        return y + ls.size * style.lineHeight
    }

    /** Wraps [text] at (x, y), never past [bottom] (no line at all when not even one fits); returns the y under it. */
    fun text(text: String, x: Float, y: Float, width: Float, style: SheetText, bottom: Float, maxLines: Int = Int.MAX_VALUE): Float {
        val room = ((bottom - y) / style.lineHeight).toInt()
        if (room < 1) return y
        return emit(wrapped(text, width, style, minOf(room, maxLines)), x, y, style)
    }

    /** One line ending at [right]; cut to [maxWidth] first. */
    fun right(text: String, right: Float, y: Float, style: SheetText, maxWidth: Float) {
        val t = wrapped(text, maxWidth, style, 1).first()
        lines += SheetLine(t, right - measure(t, style), y, style)
    }

    fun page() = SheetPage(lines.toList(), rects.toList(), sprites.toList())
}

/** Eyebrow line (left and right words), the title, and returns the y under them. */
private fun PageBuilder.header(eyebrow: String, aside: String, title: String, titleLines: Int): Float {
    val s = SheetSpec
    var y = s.M
    val leftW = measure(eyebrow, SheetText.Eyebrow)
    emit(listOf(eyebrow), s.M, y, SheetText.Eyebrow)
    right(aside, s.W - s.M, y, SheetText.Eyebrow, s.INNER - leftW - s.GAP)
    y += SheetText.Eyebrow.lineHeight + 2f
    return emit(wrapped(title, s.INNER, SheetText.Title, titleLines), s.M, y, SheetText.Title)
}

/** Footer lines from the bottom margin up: [left] wraps beside "Page n of m"; returns the y of its top. */
private fun PageBuilder.footer(left: String, page: Int, pages: Int): Float {
    val s = SheetSpec
    val pageText = "Page $page of $pages"
    val pageW = measure(pageText, SheetText.Footer)
    val ls = wrapped(left, s.INNER - pageW - s.GAP, SheetText.Footer, 4)
    val top = s.H - s.M - ls.size * SheetText.Footer.lineHeight
    emit(ls, s.M, top, SheetText.Footer)
    lines += SheetLine(pageText, s.W - s.M - pageW, s.H - s.M - SheetText.Footer.lineHeight, SheetText.Footer)
    rects += SheetRect(s.M, top - 6f, s.INNER, 0.5f, RectKind.RULE)
    return top - 6f
}

/** Page 1: the team list. Six blocks in 2 columns x 3 rows; every line stays inside its block. */
fun teamPageLayout(c: SheetContent, measure: SheetMeasure): SheetPage = PageBuilder(measure).run {
    val s = SheetSpec
    val pages = if (c.cheat != null) 2 else 1
    var y = header("TEAM SHEET", "${c.regulation} · ${c.format}", c.teamName, 2) + 6f

    // Player and date, as on a printed tournament team list; a blank player name leaves a line to write on.
    emit(listOf("PLAYER"), s.M, y + 2f, SheetText.Label)
    val dateText = c.date
    val dateW = measure(dateText, SheetText.Body)
    val nameX = s.M + s.LABEL_W
    val nameW = s.INNER - s.LABEL_W - dateW - measure("DATE", SheetText.Label) - 3 * s.GAP
    if (c.player.isNotEmpty()) emit(wrapped(c.player, nameW, SheetText.Body, 1), nameX, y, SheetText.Body)
    else rects += SheetRect(nameX, y + SheetText.Body.lineHeight - 1f, minOf(180f, nameW), 0.5f, RectKind.RULE)
    lines += SheetLine(dateText, s.W - s.M - dateW, y, SheetText.Body)
    lines += SheetLine("DATE", s.W - s.M - dateW - s.GAP / 2 - measure("DATE", SheetText.Label), y + 2f, SheetText.Label)
    y += SheetText.Body.lineHeight + 6f
    rects += SheetRect(s.M, y, s.INNER, 1f, RectKind.RULE)
    val gridTop = y + s.GAP

    val sheetKind = if (c.full) "Full team sheet" else "Open team sheet: species, item, ability and moves"
    val gridBottom = footer("${s.FOOTER} · $sheetKind", 1, pages) - s.GAP
    val colW = (s.INNER - s.GAP) / 2
    val rowH = (gridBottom - gridTop - 2 * s.GAP) / 3

    c.members.take(6).forEachIndexed { i, m ->
        val bx = s.M + (i % 2) * (colW + s.GAP)
        val by = gridTop + (i / 2) * (rowH + s.GAP)
        val bottom = by + rowH - s.PAD / 2
        rects += SheetRect(bx, by, colW, rowH, RectKind.FRAME)

        // Header band: slot number and name (wraps to two lines at most).
        val num = "${i + 1}"
        val numW = measure("0", SheetText.Name) + s.PAD
        val nameLines = wrapped(m.name, colW - 2 * s.PAD - numW, SheetText.Name, 2)
        val bandH = nameLines.size * SheetText.Name.lineHeight + s.PAD
        rects += SheetRect(bx, by, colW, bandH, RectKind.BAND)
        emit(listOf(num), bx + s.PAD, by + s.PAD / 2, SheetText.Name)
        emit(nameLines, bx + s.PAD + numW, by + s.PAD / 2, SheetText.Name)

        val top = by + bandH + s.PAD
        sprites += SheetSprite(m.spriteId, SheetRect(bx + s.PAD, top, s.SPRITE, s.SPRITE, RectKind.FRAME))

        // Fields beside the sprite: a mono label and the value, which wraps under itself.
        val fx = bx + s.PAD + s.SPRITE + s.PAD
        val vx = fx + s.LABEL_W
        val vw = bx + colW - s.PAD - vx
        var fy = top
        val fields = listOfNotNull("ITEM" to m.item, "ABILITY" to m.ability, m.nature?.let { "NATURE" to it }, m.sp?.let { "SP" to it })
        for ((label, value) in fields) {
            if (fy + SheetText.Body.lineHeight > bottom) break
            emit(listOf(label), fx, fy + 2f, SheetText.Label)
            fy = text(value, vx, fy, vw, SheetText.Body, bottom, maxLines = 2) + 2f
        }

        // Moves, full width under the sprite.
        var my = maxOf(top + s.SPRITE, fy) + 6f
        if (my + SheetText.Label.lineHeight + SheetText.Body.lineHeight <= bottom) {
            rects += SheetRect(bx + s.PAD, my - 3f, colW - 2 * s.PAD, 0.5f, RectKind.RULE)
            my = emit(listOf("MOVES"), bx + s.PAD, my, SheetText.Label)
            for (move in m.moves.ifEmpty { listOf("No moves") }) my = text("• $move", bx + s.PAD, my, colW - 2 * s.PAD, SheetText.Body, bottom, maxLines = 2)
        }
    }
    page()
}

/** Page 2: speed tiers on the left, key calcs on the right, the data source and calc note in the footer. */
fun cheatPageLayout(c: SheetContent, cheat: CheatPage, measure: SheetMeasure): SheetPage = PageBuilder(measure).run {
    val s = SheetSpec
    var y = header("CHEAT SHEET", "${c.regulation} · ${c.format} · Level 50", c.teamName, 1) + 6f
    rects += SheetRect(s.M, y, s.INNER, 1f, RectKind.RULE)
    val top = y + s.GAP
    val source = cheat.source?.let { "Threats and speeds: $it" } ?: "No meta data loaded: speeds show your team only."
    val bottom = footer("$source · Made ${c.date}. ${cheat.calcNote}", 2, 2) - s.GAP

    // Speed tiers: Spe, Tailwind, name; my rows shaded and in semibold.
    val lx = s.M
    val numW = measure("000", SheetText.TableMono) + 6f
    val nameX = lx + 2 * numW
    val nameW = s.SPEED_W - 2 * numW
    y = text("SPEED TIERS", lx, top, s.SPEED_W, SheetText.Heading, bottom)
    y = text("Shaded rows are your team. TW is Tailwind (x2).", lx, y, s.SPEED_W, SheetText.Footer, bottom) + 3f
    if (y + SheetText.Label.lineHeight <= bottom) {
        emit(listOf("SPE"), lx, y, SheetText.Label)
        emit(listOf("TW"), lx + numW, y, SheetText.Label)
        y = emit(listOf("POKÉMON"), nameX, y, SheetText.Label) + 1f
    }
    for (t in cheat.tiers) {
        val style = if (t.mine) SheetText.TableSemi else SheetText.Table
        val name = wrapped(if (t.scarf) "${t.name} (Scarf)" else t.name, nameW, style, 2)
        val h = name.size * style.lineHeight
        if (y + h > bottom) break
        if (t.mine) rects += SheetRect(lx, y, s.SPEED_W, h, RectKind.SHADE)
        emit(listOf("${t.speed}"), lx, y, SheetText.TableMono)
        emit(listOf("${t.tailwind}"), lx + numW, y, SheetText.TableMono)
        y = emit(name, nameX, y, style)
    }

    // Key calcs: per Pokémon of mine, a band and one row per threat (threat, my hit, its hit).
    val rx = s.M + s.SPEED_W + 2 * s.GAP
    val rw = s.W - s.M - rx
    val threatW = 78f
    val hitW = (rw - 4f - threatW - 2 * 6f) / 2
    y = text("KEY CALCS", rx, top, rw, SheetText.Heading, bottom)
    y = text("→ your best hit on it   ← its best hit on you", rx, y, rw, SheetText.Footer, bottom) + 3f
    if (cheat.calcs.isEmpty()) text("No meta threats to calc against yet.", rx, y, rw, SheetText.Body, bottom)
    groups@ for (g in cheat.calcs) {
        val bandH = SheetText.TableSemi.lineHeight + 2f
        if (y + bandH + SheetText.Table.lineHeight > bottom) break
        rects += SheetRect(rx, y, rw, bandH, RectKind.BAND)
        emit(wrapped(g.name, rw - 2 * 4f, SheetText.TableSemi, 1), rx + 4f, y + 1f, SheetText.TableSemi)
        y += bandH + 1f
        for (r in g.rows) {
            val cells = listOf(
                wrapped(r.threat, threatW, SheetText.Table, 2),
                wrapped("→ ${r.mine ?: "No damaging move"}", hitW, SheetText.Table, 2),
                wrapped("← ${r.theirs ?: "No damaging move"}", hitW, SheetText.Table, 2),
            )
            val h = cells.maxOf { it.size } * SheetText.Table.lineHeight
            if (y + h > bottom) break@groups
            emit(cells[0], rx + 4f, y, SheetText.Table)
            emit(cells[1], rx + 4f + threatW + 6f, y, SheetText.Table)
            emit(cells[2], rx + 4f + threatW + 6f + hitW + 6f, y, SheetText.Table)
            y += h + 1f
        }
        y += 4f
    }
    page()
}

/** Page 1, then page 2 when the cheat page is on. */
fun sheetPages(c: SheetContent, measure: SheetMeasure): List<SheetPage> =
    listOfNotNull(teamPageLayout(c, measure), c.cheat?.let { cheatPageLayout(c, it, measure) })
