package app.pokihelp.feature.export

import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.settings.shortDisclaimer
import app.pokihelp.feature.teams.share.capLines
import app.pokihelp.feature.teams.share.wrap

/** Text styles in CSS pixels (96 to an inch), in the phone's sans-serif. [semi]: the medium weight. */
enum class SheetText(val px: Float, val lineHeight: Float, val semi: Boolean = false, val muted: Boolean = false) {
    Title(24f, 30f, semi = true),
    Aside(13f, 18f),
    Label(11f, 14f, muted = true),
    Field(14f, 22f, semi = true),
    Name(16f, 24f, semi = true),
    Key(13f, 20f, muted = true),
    Value(13f, 20f, semi = true),
    Move(13f, 21f),
    StatName(11f, 15f),
    StatValue(13f, 15f, semi = true),
    Heading(14f, 20f, semi = true),
    Cell(11f, 15f),
    CellSemi(11f, 15f, semi = true),
    Tier(12f, 20f),
    TierSemi(12f, 20f, semi = true),
    Note(11f, 16f),
    Footer(9f, 13f),
}

/** [y] is the top of the line box ([SheetText.lineHeight] tall). */
data class SheetLine(val text: String, val x: Float, val y: Float, val style: SheetText)

/** FRAME: a 1 px black outline; CELL: a 1 px grey outline; RULE: solid black; HAIR: solid light grey. */
enum class RectKind { FRAME, CELL, RULE, HAIR }
data class SheetRect(val x: Float, val y: Float, val w: Float, val h: Float, val kind: RectKind) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
}

data class SheetPage(val lines: List<SheetLine>, val rects: List<SheetRect>)

/** Width in CSS pixels of a text drawn in a style: the renderer passes Paint.measureText. */
typealias SheetMeasure = (text: String, style: SheetText) -> Float

/** A4 at 96 dpi with 48 px margins (V10a). */
object SheetSpec {
    const val W = 794f
    const val H = 1123f
    const val M = 48f
    const val INNER = W - 2 * M
    const val GAP = 12f
    const val PAD = 12f
    const val KEY_W = 64f
    const val FOOTER = "Made with ${AppIdentity.APP_NAME}"
}

private class PageBuilder(val measure: SheetMeasure) {
    val lines = mutableListOf<SheetLine>()
    val rects = mutableListOf<SheetRect>()

    /** [text] wrapped to [width], at most [maxLines] (a cut last line ends in "…"). */
    fun wrapped(text: String, width: Float, style: SheetText, maxLines: Int = Int.MAX_VALUE): List<String> {
        val fits = { t: String -> measure(t, style) }
        return capLines(wrap(text, width, fits), maxLines.coerceAtLeast(1), width, fits)
    }

    fun emit(ls: List<String>, x: Float, y: Float, style: SheetText): Float {
        ls.forEachIndexed { i, t -> lines += SheetLine(t, x, y + i * style.lineHeight, style) }
        return y + ls.size * style.lineHeight
    }

    /** One line ending at [right]; cut to [maxWidth] first. */
    fun right(text: String, right: Float, y: Float, style: SheetText, maxWidth: Float) {
        val t = wrapped(text, maxWidth, style, 1).first()
        lines += SheetLine(t, right - measure(t, style), y, style)
    }

    fun page() = SheetPage(lines.toList(), rects.toList())
}

/** The page's [title] with [aside] at the end of the same line; returns the y under them. */
private fun PageBuilder.header(title: String, aside: String): Float {
    val s = SheetSpec
    emit(listOf(title), s.M, s.M, SheetText.Title)
    right(aside, s.W - s.M, s.M + SheetText.Title.lineHeight - SheetText.Aside.lineHeight, SheetText.Aside, s.INNER - measure(title, SheetText.Title) - 24f)
    return s.M + SheetText.Title.lineHeight
}

private const val LEGAL_GAP = 8f

/** Who made it and the page number at the start, the legal line at the end, under a rule; returns the y of the rule. */
private fun PageBuilder.footer(page: Int, pages: Int): Float {
    val s = SheetSpec
    val left = "${s.FOOTER} · Page $page of $pages"
    val legal = wrapped(shortDisclaimer(AppIdentity.APP_NAME), s.INNER - measure(left, SheetText.Footer) - LEGAL_GAP, SheetText.Footer)
    val top = footerTop()
    rects += SheetRect(s.M, top, s.INNER, 1f, RectKind.RULE)
    emit(listOf(left), s.M, top + 9f, SheetText.Footer)
    legal.forEachIndexed { i, t -> right(t, s.W - s.M, top + 9f + i * SheetText.Footer.lineHeight, SheetText.Footer, s.INNER) }
    return top
}

/** The same place on every page: measured with the widest page number this sheet prints. */
private fun PageBuilder.footerTop(): Float {
    val s = SheetSpec
    val room = s.INNER - measure("${s.FOOTER} · Page 9 of 9", SheetText.Footer) - LEGAL_GAP
    return s.H - s.M - wrapped(shortDisclaimer(AppIdentity.APP_NAME), room, SheetText.Footer).size * SheetText.Footer.lineHeight - 9f
}

/** Page 1: the team list. Six blocks in 2 columns x 3 rows; every line stays inside its block. */
fun teamPageLayout(c: SheetContent, measure: SheetMeasure, pages: Int = 1): SheetPage = PageBuilder(measure).run {
    val s = SheetSpec
    var y = header("Team sheet", "${c.format} · ${sheetRegulation(c.regulation)} · ${if (c.full) "Full sheet" else "Open sheet"}") + 16f

    // Name, team and date as on a tournament's own list; a blank name leaves the line to write on.
    val fieldW = (s.INNER - 2 * 24f) / 3
    listOf("Name" to c.player, "Team" to c.teamName, "Date" to c.date).forEachIndexed { i, (label, value) ->
        val x = s.M + i * (fieldW + 24f)
        emit(listOf(label), x, y, SheetText.Label)
        if (value.isNotEmpty()) emit(wrapped(value, fieldW, SheetText.Field, 1), x, y + 14f, SheetText.Field)
        rects += SheetRect(x, y + 37f, fieldW, 1f, RectKind.RULE)
    }
    val gridTop = y + 38f + 20f
    val gridBottom = footer(1, pages) - 14f
    val colW = (s.INNER - s.GAP) / 2
    // As tall as the full block needs; long names then have the rest of the page to grow into.
    val rowH = minOf((gridBottom - gridTop - 2 * s.GAP) / 3, if (c.full) 288f else 236f)

    c.members.take(6).forEachIndexed { i, m ->
        val bx = s.M + (i % 2) * (colW + s.GAP)
        val by = gridTop + (i / 2) * (rowH + s.GAP)
        val x = bx + s.PAD
        val w = colW - 2 * s.PAD
        rects += SheetRect(bx, by, colW, rowH, RectKind.FRAME)
        val num = "${i + 1}"
        val nameW = w - measure(num, SheetText.Name) - 8f
        val fields = listOfNotNull("Ability" to m.ability, "Item" to m.item, m.nature?.let { "Nature" to it }, m.sp?.let { "SP" to it })
        val moves = m.moves.ifEmpty { listOf("No moves") }.mapIndexed { n, t -> if (m.moves.isEmpty()) t else "${n + 1}. $t" }

        // The words wrap to two lines where the block has the room for it, else they keep to one.
        fun lay(max: Int): Triple<List<String>, List<Pair<String, List<String>>>, List<List<String>>> = Triple(
            wrapped(m.name, nameW, SheetText.Name, max), fields.map { (k, v) -> k to wrapped(v, w - s.KEY_W, SheetText.Value, max) },
            moves.map { wrapped(it, w, SheetText.Move, max) },
        )
        fun height(l: Triple<List<String>, List<Pair<String, List<String>>>, List<List<String>>>): Float =
            2 * s.PAD + l.first.size * SheetText.Name.lineHeight + 11f + l.second.sumOf { it.second.size * 20.0 + 2.0 }.toFloat() +
                (if (m.stats != null) STATS_H + 16f else 2f) + l.third.sumOf { it.size * 21.0 }.toFloat()
        val (name, values, moveLines) = lay(2).takeIf { height(it) <= rowH } ?: lay(1)

        var ly = emit(name, x, by + s.PAD, SheetText.Name)
        right(num, x + w, by + s.PAD, SheetText.Name, w)
        rects += SheetRect(x, ly + 4f, w, 1f, RectKind.RULE)
        ly += 13f
        for ((label, value) in values) {
            emit(listOf(label), x, ly, SheetText.Key)
            ly = emit(value, x + s.KEY_W, ly, SheetText.Value) + 2f
        }
        m.stats?.let { st ->
            ly += 7f
            rects += SheetRect(x, ly, w, STATS_H, RectKind.CELL)
            Stat.entries.forEachIndexed { n, stat ->
                fun centred(t: String, y: Float, style: SheetText) { lines += SheetLine(t, x + (n + 0.5f) * w / 6 - measure(t, style) / 2, y, style) }
                centred(stat.short, ly + 4f, SheetText.StatName)
                centred("${st[stat]}", ly + 19f, SheetText.StatValue)
            }
            ly += STATS_H + 9f
        }
        for (t in moveLines) ly = emit(t, x, ly, SheetText.Move)
    }
    page()
}

private const val STATS_H = 38f

/** "Reg M-D" in words, as a judge reads it. */
private fun sheetRegulation(reg: String) = if (reg.startsWith("Reg ")) "Regulation ${reg.removePrefix("Reg ")}" else reg

private class Cell(val text: String, val semi: Boolean = false)

private const val TIER_COLS = 4
/** The room of one of the two speeds in the speed order. */
private const val TIER_NUMBER = 28f
/** My Pokémon beside each other in one table of best hits. */
private const val HIT_COLS = 3
private const val NOTES_MIN = 40f

/**
 * The cheat sheet: game plan, my best hits, speed order and room for notes, then their best hits on a page of their own. What doesn't fit
 * goes on on another page, so no row is ever dropped. [firstPage] and [pages] number the footers.
 */
fun cheatPagesLayout(c: SheetContent, cheat: CheatPage, measure: SheetMeasure, firstPage: Int = 2, pages: Int? = null): List<SheetPage> {
    val s = SheetSpec
    val built = mutableListOf<PageBuilder>()
    var y = 0f
    fun newPage() {
        built += PageBuilder(measure).apply { y = header(if (built.isEmpty()) "Cheat sheet" else "Cheat sheet, continued", c.teamName) + 4f }
    }
    newPage()
    val bottom = built[0].footerTop() - 12f
    /** The page an item [h] tall goes on. */
    fun room(h: Float): PageBuilder {
        if (y + h > bottom) newPage()
        return built.last()
    }
    /** A heading that never stands alone: [next] is the height of what must follow it. */
    fun heading(text: String, next: Float) {
        room(16f + 20f + 6f + next).emit(listOf(text), s.M, y + 16f, SheetText.Heading)
        y += 42f
    }
    fun note(text: String, gap: Float) {
        val ls = built[0].wrapped(text, s.INNER, SheetText.Note)
        val p = room(gap + ls.size * SheetText.Note.lineHeight)
        y = p.emit(ls, s.M, y + gap, SheetText.Note)
    }
    fun rowOf(cells: List<Cell>, widths: List<Float>) = cells.mapIndexed { i, cell ->
        val style = if (cell.semi) SheetText.CellSemi else SheetText.Cell
        style to built[0].wrapped(cell.text, widths[i] - 13f, style)
    }
    fun height(row: List<Pair<SheetText, List<String>>>) = row.maxOf { it.second.size } * SheetText.Cell.lineHeight + 9f
    /** A ruled table; its [head] stands again on top of what goes on on another page. */
    fun table(head: List<Cell>, rows: List<List<Cell>>, widths: List<Float>) {
        fun draw(row: List<Pair<SheetText, List<String>>>, kind: RectKind) {
            val h = height(row)
            var x = s.M
            row.forEachIndexed { i, (style, ls) ->
                // One pixel wider and taller, so neighbours share their line.
                built.last().rects += SheetRect(x, y, widths[i] + if (i < row.lastIndex) 1f else 0f, h + 1f, kind)
                built.last().emit(ls, x + 7f, y + 5f, style)
                x += widths[i]
            }
            y += h
        }
        val top = rowOf(head, widths)
        val all = rows.map { rowOf(it, widths) }
        room(height(top) + (all.firstOrNull()?.let(::height) ?: 0f) + 1f)
        draw(top, RectKind.FRAME)
        for (row in all) {
            if (y + height(row) + 1f > bottom) { newPage(); draw(top, RectKind.FRAME) }
            draw(row, RectKind.CELL)
        }
        y += 1f
    }

    if (cheat.plan.isNotEmpty()) {
        heading("Game plan", 48f)
        table(
            listOf("Part", "Pokémon", "Why").map { Cell(it, semi = true) }, cheat.plan.map { listOf(Cell(it.part, semi = true), Cell(it.names), Cell(it.why)) },
            listOf(0.16f, 0.36f, 0.48f).map { it * s.INNER },
        )
    }
    cheat.hits?.let { hits ->
        heading("Your best hit, against their most used sets", 48f)
        hits.names.indices.chunked(HIT_COLS).forEachIndexed { n, cols ->
            if (n > 0) y += 8f
            table(
                listOf(Cell("", semi = true)) + cols.map { Cell(hits.names[it], semi = true) },
                hits.rows.map { (threat, cells) -> listOf(Cell(threat, semi = true)) + cols.map { Cell("${toneMark(cells[it].tone)} ${cells[it].text}") } },
                listOf(0.22f * s.INNER) + cols.map { 0.26f * s.INNER },
            )
        }
        note("✓ you win · = even · ▲ they win. ${cheat.calcNote}", 4f)
    }
    if (cheat.tiers.isNotEmpty()) {
        heading("Speed order", 21f)
        val w = (s.INNER - (TIER_COLS - 1) * 16f) / TIER_COLS
        for (row in cheat.tiers.chunked(TIER_COLS)) {
            val names = row.map { t ->
                val style = if (t.mine) SheetText.TierSemi else SheetText.Tier
                built[0].wrapped(if (t.scarf) "${t.name} (Scarf)" else t.name, w - 2 * TIER_NUMBER - 4f, style)
            }
            val h = names.maxOf { it.size } * SheetText.Tier.lineHeight + 1f
            val p = room(h)
            row.forEachIndexed { i, t ->
                val style = if (t.mine) SheetText.TierSemi else SheetText.Tier
                val x = s.M + i * (w + 16f)
                p.emit(names[i], x, y, style)
                p.right("${t.speed}", x + w - TIER_NUMBER, y, style, w)
                p.right("${t.tailwind}", x + w, y, SheetText.Tier, w)
                p.rects += SheetRect(x, y + h - 1f, w, 1f, RectKind.HAIR)
            }
            y += h
        }
        note("Yours are bold. The second number is the Speed with Tailwind. Choice Scarf is counted where it says so.", 4f)
    }
    note(cheat.source?.let { "Sets and speeds: $it" } ?: "No meta data loaded: speeds show your team only.", 0f)

    // The rest of the page is for the pen.
    fun notes(): Boolean {
        if (bottom - y < 42f + NOTES_MIN) return false
        heading("Notes", NOTES_MIN)
        built.last().rects += SheetRect(s.M, y, s.INNER, bottom - y, RectKind.FRAME)
        return true
    }
    val noted = notes()
    cheat.theirs?.let { theirs ->
        newPage()
        heading("Their best hit on yours", 48f)
        theirs.names.indices.chunked(HIT_COLS).forEachIndexed { n, cols ->
            if (n > 0) y += 8f
            table(
                listOf(Cell("", semi = true)) + cols.map { Cell(theirs.names[it], semi = true) },
                theirs.rows.map { (threat, cells) -> listOf(Cell(threat, semi = true)) + cols.map { Cell(cells[it]) } },
                listOf(0.22f * s.INNER) + cols.map { 0.26f * s.INNER },
            )
        }
        note(cheat.calcNote, 4f)
        if (!noted) notes()
    }

    val total = pages ?: (firstPage - 1 + built.size)
    return built.mapIndexed { i, b -> b.footer(firstPage + i, total); b.page() }
}

/** Page 1, then the cheat pages when the cheat page is on; footers count every page. */
fun sheetPages(c: SheetContent, measure: SheetMeasure): List<SheetPage> {
    val cheat = c.cheat?.let { cheatPagesLayout(c, it, measure) }.orEmpty()
    return listOf(teamPageLayout(c, measure, pages = 1 + cheat.size)) + cheat
}
