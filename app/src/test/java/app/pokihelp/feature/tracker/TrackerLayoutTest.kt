package app.pokihelp.feature.tracker

import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.chromeTextScale
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.isNarrowWindow
import app.pokihelp.core.domain.damage.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import kotlin.math.ceil

/** The tracker's fit rules at real widths: text is measured in the app's own fonts (res/font), in dp, against the longest names in the data. */
class TrackerLayoutTest {
    private val data = RealData.data
    private val type = PokiTypography.Default

    private object Fonts {
        private val ctx = FontRenderContext(null, true, true)
        private fun load(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$file"))
        val inter = load("inter.ttf")
        val mono = load("jetbrains_mono.ttf")
        val pixel = load("departure_mono.otf")
        /** [sp]-sized text at [scale], in dp, rounded up as Compose rounds up to whole pixels. */
        fun width(f: Font, text: String, sp: Float, scale: Float) = ceil(f.deriveFont(sp * 10f).getStringBounds(text, ctx).width.toFloat() / 10f * scale * 2.625f) / 2.625f
    }

    /** A phone or tablet: its width in dp and font scale, with the widths the screens get from it. */
    private inner class Screen(val width: Float, val scale: Float) {
        val narrow = isNarrowWindow(width.dp)
        val content = width - 2 * (if (narrow) Spacing.md else Spacing.screen).value
        val cardPad = (if (narrow) Dense.cardPadNarrow else Dense.cardPad).value
        val card = content - 2 * cardPad
        fun body(t: String) = Fonts.width(Fonts.inter, t, type.body.fontSize.value, scale)
        /** Inter 600; AWT only draws the font's regular weight, so 6% is added (SemiBold is about 5% wider). */
        fun title(t: String) = Fonts.width(Fonts.inter, t, type.cardTitle.fontSize.value, scale) * 1.06f
        fun mono(t: String) = Fonts.width(Fonts.mono, t, type.table14.fontSize.value, scale)
        /** Pixel font: chrome, so it stops growing at 1.15; letter spacing 0.01em. */
        fun pixel(t: String, sp: Float) = (Fonts.width(Fonts.pixel, t, sp, 1f) + t.length * sp * 0.01f) * scale * chromeTextScale(scale)

        val logBar = minOf(width, 840f) - 2 * (if (narrow) LOG_PAD_NARROW else LOG_PAD).value
        fun logFit() = logBarFit(logBar, LOG_GAP.value, 48f, LOG_TILE_INSET.value, LOG_LABEL_SP.size) { t, i -> pixel(t, LOG_LABEL_SP[i]) }

        val tile = cellPx(content, 2, GRID_GAP.value) - 2 * cardPad
        val tileBesideSprite = tile - Dense.listSprite.value - Spacing.sm.value
        val tileItemText = tile - ITEM_ICON.value - CELL_GAP.value
        val cell = cellPx(card, 2, CELL_BETWEEN.value)
        fun tiles(names: List<String>, items: List<String>, count: Int = 4) = tileFit(
            content, count, GRID_GAP.value, WIDE_CELL.value, 2 * cardPad, (Dense.listSprite + Spacing.sm).value, (ITEM_ICON + CELL_GAP).value,
            names.flatMap(::nameWords).maxOf(::title), items.flatMap { it.split(' ') }.maxOf(::body),
        )
        fun matchups(moves: List<String>, count: Int = 4) = matchupFit(
            card, count, CELL_BETWEEN.value, WIDE_CELL.value, CELL_GAP.value, (PAIR_SPRITE * 2 + PAIR_GAP).value,
            firstWords.maxOf(::body), moves.flatMap { it.split(' ') }.maxOf(::body), ranges.maxOf(::mono), badges.maxOf(::badge),
        )
        fun badge(t: String) = pixel(t, 12f) + KO_CHROME.value
    }

    private val small = Screen(320f, 1.3f)
    private val mid = Screen(360f, 1f)
    private val phone = Screen(411f, 1f)
    private val all = listOf(small, mid, phone)

    /** Lines [words] take in [width], breaking only between them. */
    private fun lines(words: List<String>, width: Float, measure: (String) -> Float): Int {
        var n = 1
        var line = ""
        for (w in words) {
            val next = line + w
            if (line.isNotEmpty() && measure(next.trimEnd()) > width) { n++; line = w } else line = next
        }
        return n
    }

    private val species = data.species.filter { !it.isUpcoming }.map { it.name }
    private val damaging = data.movesById.values.filter { it.category != "Status" }.map { it.name }

    // ---------- Log bar ----------

    @Test fun logTilesAreWholeWordsInOneRowOfEqualTiles() {
        // Every width from a small phone to a tablet, at every font size the pixel labels follow and beyond.
        for (w in 320..1280 step 8) for (s in listOf(1f, 1.15f, 1.3f, 2f)) {
            val screen = Screen(w.toFloat(), s)
            val fit = screen.logFit()
            val tile = cellPx(screen.logBar, fit.tiles, LOG_GAP.value)
            assertTrue("$w/$s: tile $tile", tile >= 48f)
            fit.order.forEach { a ->
                val label = a?.let(fit::label) ?: MORE
                assertTrue("$w/$s: \"$label\" in $tile", screen.pixel(label, LOG_LABEL_SP[fit.style]) + LOG_TILE_INSET.value <= tile)
                assertFalse("$label wraps", ' ' in label && tile < screen.pixel(label, LOG_LABEL_SP[fit.style]))
            }
            assertTrue("$w/$s", fit.shown.containsAll(listOf(LogAction.MOVE, LogAction.SWITCH, LogAction.NEXT, LogAction.UNDO)))
            assertEquals(LogAction.entries.toSet(), (fit.shown + fit.more).toSet()) // nothing is lost
        }
    }

    @Test fun logBarPerWidth() {
        assertEquals(listOf("Move", "Switch", "More", "Next", "Undo"), small.logFit().let { f -> f.order.map { it?.let(f::label) ?: MORE } })
        for (s in listOf(mid, phone)) assertEquals(listOf("Move", "Switch", "Item", "More", "Next", "Undo"), s.logFit().let { f -> f.order.map { it?.let(f::label) ?: MORE } })
        val tablet = Screen(800f, 1f).logFit()
        assertEquals(LogAction.entries.map { it.label }, tablet.order.map { tablet.label(it!!) })
    }

    // ---------- Tiles and matchups ----------

    private val notes = listOf(1.0, 0.996, 0.97, 0.42, 0.22).map { topGuessText(it) } + listOf("seen", "gone now", "not seen")
    private val everyWidth = all + (320..1280 step 20).flatMap { w -> listOf(Screen(w.toFloat(), 1f), Screen(w.toFloat(), 1.3f)) }

    @Test fun noNameOrItemEverBreaksInsideAWordOnATile() {
        for (s in everyWidth) for (name in species) for (item in listOf("Choice Scarf", "Houndoominite")) {
            val fit = s.tiles(listOf(name), listOf(item) + notes)
            val inner = cellPx(s.content, fit.columns, GRID_GAP.value) - 2 * s.cardPad
            for (w in nameWords(name)) assertTrue("$w at ${s.width}/${s.scale}", s.title(w) <= if (fit.nameBeside) inner - 48f else inner)
            for (w in (item.split(' ') + notes.flatMap { it.split(' ') })) assertTrue("$w at ${s.width}/${s.scale}", s.body(w) <= if (fit.itemBeside) inner - 30f else inner)
        }
        for (s in all) for (st in Status.entries) assertTrue(st.label, s.body(st.label.split(' ').maxBy { it.length }) + 20f <= s.tile)
    }

    @Test fun phonesShowTwoTilesARowAndTabletsFour() {
        val names = listOf("Kingambit", "Incineroar", "Floette-Eternal", "Basculegion")
        val items = listOf("Chople Berry", "Sitrus Berry", "Choice Scarf", "Focus Sash") + notes
        assertEquals(TileFit(2, nameBeside = true, itemBeside = true), phone.tiles(names, items))
        assertEquals(2, mid.tiles(names, items).columns)
        assertEquals(TileFit(2, nameBeside = false, itemBeside = true), small.tiles(names, items))
        assertEquals(4, Screen(800f, 1f).tiles(names, items).columns)
        assertEquals(2, Screen(600f, 1f).tiles(names, items).columns)
        assertEquals(2, phone.tiles(names, items, count = 2).columns) // Singles: theirs beside yours
        // Every item in the data at 411: its picture stays beside it.
        for (i in data.items) assertTrue(i.name, phone.tiles(names, listOf(i.name)).itemBeside)
        // The one word too long for half a 320dp screen at 1.3 gets a tile of its own width instead of breaking.
        assertEquals(1, small.tiles(names, listOf("Houndoominite")).columns)
    }

    private val firstWords = listOf(0.0, 0.004, 0.03, 0.2, 0.5, 0.6, 0.97, 0.996, 1.0).map(::firstRead).flatMap { listOf(it.who, it.percent, it.word) }
    private val ranges = listOf("106-125%+", "212-250%+")
    private val badges = listOf(0.0, 0.004, 0.46, 0.996, 1.0).map { "KO ${pct(it)}" }

    @Test fun matchupCellsNeverBreakAWordOrANumber() {
        for (s in everyWidth) {
            val fit = s.matchups(damaging)
            val cell = cellPx(s.card, fit.columns, CELL_BETWEEN.value)
            val at = "${s.width}/${s.scale}"
            for (m in damaging) for (w in m.split(' ')) assertTrue("$w at $at", s.body(w) <= cell)
            for (w in firstWords) assertTrue("$w at $at", s.body(w) <= if (fit.firstBeside) cell - 72f else cell)
            for (r in ranges) for (b in badges) assertTrue("$r $b at $at", if (fit.badgeBeside) s.mono(r) + 6f + s.badge(b) <= cell else maxOf(s.mono(r), s.badge(b)) <= cell)
        }
        assertEquals(MatchupFit(2, firstBeside = true, badgeBeside = true), phone.matchups(damaging))
        assertEquals(MatchupFit(2, firstBeside = true, badgeBeside = false), mid.matchups(damaging))
        assertEquals(MatchupFit(2, firstBeside = false, badgeBeside = false), small.matchups(damaging))
        assertEquals(MatchupFit(1, firstBeside = true, badgeBeside = true), phone.matchups(damaging, count = 1))
    }

    // ---------- Preview ----------

    @Test fun previewColumnsHoldTheirWords() {
        for (s in all) {
            for (h in listOf("Bring", "Lead")) assertTrue("$h: ${s.body(h)}", s.body(h) <= PICK_COLUMN.value)
            val theirName = s.card - PICK_COLUMN.value - Dense.listSprite.value - Spacing.sm.value
            val myName = s.card - 2 * PICK_COLUMN.value - 32f - 2 * Spacing.sm.value
            for (n in species) for (w in nameWords(n)) {
                assertTrue("$w at ${s.width}", s.title(w) <= theirName)
                assertTrue("$w at ${s.width}", s.body(w) <= myName)
            }
            val itemText = theirName - ITEM_ICON.value - CELL_GAP.value
            for (i in data.items) for (w in i.name.split(' ')) assertTrue("$w at ${s.width}", s.body(w) <= itemText)
            assertTrue(s.body(topGuessText(0.97)) <= itemText) // kept whole by its no-break spaces
        }
    }

    // ---------- Heights at 411 x 890 ----------

    private val line = type.body.lineHeight.value

    /** The battle's height down to the last live calc, for these names ([theirs] then [mine]) and each pair's moves, as the composables stack it. */
    private fun battleHeight(s: Screen, names: List<String>, moves: List<String>, items: List<String>): Float {
        fun nameLines(n: String) = lines(nameWords(n), s.tileBesideSprite, s::title)
        fun head(n: String) = maxOf(Dense.listSprite.value, nameLines(n) * type.cardTitle.lineHeight.value + line)
        fun tile(n: String, item: Float) = 2 * s.cardPad + head(n) + Dense.cardGap.value + METER_HEIGHT.value + Dense.cardGap.value + item
        val theirs = names.take(2).maxOf { tile(it, items.maxOf { i -> lines(i.split(" ").map { w -> "$w " }, s.tileItemText, s::body) } * line + line) }
        val mine = names.drop(2).maxOf { tile(it, ITEM_ICON.value) }
        fun hit(m: String) = lines(listOf("You ") + m.split(" ").map { "$it " }, s.cell, s::body) * line + 2f + 22f
        val first = lines(listOf("Foe first ", ">99%"), s.cell - 66f - CELL_GAP.value, s::body) * line + line
        val cell = maxOf(PAIR_SPRITE.value, first) + 2 * Spacing.xs.value + moves.maxOf(::hit) * 2 + 2f
        val gap = Dense.cardGap.value + 4f
        val card = 2 * s.cardPad + 48f + Dense.cardGap.value + 2 * cell + 2 * Dense.cardGap.value + 2f
        return Spacing.xs.value + 48f + gap + theirs + GRID_GAP.value + mine + gap + card
    }

    @Test fun theWholeBattleShowsWithoutScrollingAt411() {
        // The height less the status bar (52), top bar (56), gesture bar (24) and log bar (2 + 12 + 56).
        fun room(height: Float) = height - 52f - 56f - 24f - (2f + 2 * LOG_PAD_V.value + LOG_TILE_HEIGHT.value)
        val moves = listOf("Iron Head", "Flare Blitz", "High Horsepower")
        val items = listOf("Chople Berry", "Sitrus Berry")
        val usual = battleHeight(phone, listOf("Kingambit", "Incineroar", "Floette-Eternal", "Incineroar"), moves, items)
        assertTrue("$usual in ${room(890f)}", usual <= room(890f))
        // A status row (20 + 6) or a name on two lines may push the card's bottom edge down, never its last numbers.
        val edge = phone.cardPad + 2f
        assertTrue(usual + 26f - edge <= room(890f))
        assertTrue(battleHeight(phone, listOf("Kingambit", "Crabominable-Mega", "Floette-Eternal", "Incineroar"), moves, items) - edge <= room(890f))
        // Pro mode's 48dp switch bar on the 914dp test phone.
        assertTrue(usual - edge <= room(914f) - 48f)
    }
}
