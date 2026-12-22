package app.pokihelp.feature.tracker

import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.chromeTextScale
import app.pokihelp.core.designsystem.components.StatusTone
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

    @Test fun leadReasonCountsOnlyWhenPlural() {
        assertEquals("Pick your lead", pickLeadsText(1, "your"))
        assertEquals("Pick their 2 leads", pickLeadsText(2, "their"))
    }

    private object Fonts {
        private val ctx = FontRenderContext(null, true, true)
        private fun load(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$file"))
        private fun test(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/$file"))
        val inter = test("Roboto-Regular.ttf")
        val mono = test("DroidSansMono.ttf")
        val pixel = load("app_pixel.ttf")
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
        /** Body font 600 (Roboto has no static SemiBold); AWT only draws the font's regular weight, so 6% is added (SemiBold is about 5% wider). */
        fun title(t: String) = Fonts.width(Fonts.inter, t, type.cardTitle.fontSize.value, scale) * 1.06f
        fun mono(t: String) = Fonts.width(Fonts.mono, t, type.numberDense.fontSize.value, scale)
        /** Pixel font: chrome, so it stops growing at 1.15; letter spacing 0.01em. */
        fun pixel(t: String, sp: Float) = (Fonts.width(Fonts.pixel, t, sp, 1f) + t.length * sp * 0.01f) * scale * chromeTextScale(scale)

        val logBar = minOf(width, 840f) - 2 * (if (narrow) LOG_PAD_NARROW else LOG_PAD).value
        val next = nextButtonDp(pixel("Next", LOG_LABEL_SP[0]))
        fun logFit() = logBarFit(logBar, LOG_GAP.value, 48f, LOG_TILE_INSET.value, LOG_LABEL_SP.size, next) { t, i -> pixel(t, LOG_LABEL_SP[i]) }

        val asList = battleAsList(content.dp, scale)
        fun columns(count: Int = 4) = tileColumns(content.dp, count, Rhythm.block, scale)
        val tile = cellPx(content, columns(), Rhythm.block.value) - 2 * cardPad
        val tileBesideSprite = tile - (Dense.listSprite + Rhythm.item).value
        /** The calc row's content column at every width, lists and tiles alike. */
        val calcRoom = card - PAIR_SPRITE.value - 10f
        fun badge(t: String, icon: Boolean = true) = body(t) + koChrome(icon).value
        /** The list's row for [names], with the widest item percent and HP. */
        fun row(names: List<String>, percent: String, hp: String): Pair<RowFit, Float> {
            val words = names.flatMap(::nameWords)
            val room = card - 2 * Rhythm.item.value - maxOf(ITEM_ICON.value, body(percent)) - body(hp)
            return rowFit(room, Rhythm.item.value, listOf(words.maxOf(::title), words.maxOf(::bold))) to room
        }
        /** Body text in 600, like [title]. */
        fun bold(t: String) = body(t) * 1.06f
    }

    private fun LogBarFit.labels() = order.map { it?.let(::label) ?: MORE }

    private val small = Screen(320f, 1.3f)
    private val mid = Screen(360f, 1f)
    private val phone = Screen(411f, 1f)
    private val all = listOf(small, mid, phone)

    private val species = data.species.filter { !it.isUpcoming }.map { it.name }
    private val damaging = data.movesById.values.filter { it.category != "Status" }.map { it.name }

    // ---------- Log bar ----------

    @Test fun logTilesAreWholeWordsInOneRowOfEqualTiles() {
        // Every width from a small phone to a tablet, at every font size the pixel labels follow and beyond.
        for (w in 320..1280 step 8) for (s in listOf(1f, 1.15f, 1.3f, 2f)) {
            val screen = Screen(w.toFloat(), s)
            val fit = screen.logFit()
            val tile = cellPx(screen.logBar - screen.next - LOG_GAP.value, fit.tiles, LOG_GAP.value)
            assertTrue("$w/$s: tile $tile", tile >= 48f)
            fit.order.forEach { a ->
                val label = a?.let(fit::label) ?: MORE
                assertTrue("$w/$s: \"$label\" in $tile", screen.pixel(label, LOG_LABEL_SP[fit.style]) + LOG_TILE_INSET.value <= tile)
                assertFalse("$label wraps", ' ' in label && tile < screen.pixel(label, LOG_LABEL_SP[fit.style]))
            }
            assertTrue("$w/$s", fit.shown.containsAll(listOf(LogAction.MOVE, LogAction.SWITCH, LogAction.UNDO)))
            assertFalse(LogAction.NEXT in fit.shown)
            assertEquals(LogAction.entries.toSet(), (fit.shown + fit.more + LogAction.NEXT).toSet()) // nothing is lost
            assertTrue(screen.pixel("Next", LOG_LABEL_SP[0]) + 50f <= screen.next)
        }
    }

    @Test fun everyLogLabelHasAirInsideTheTileBorder() {
        // The 1dp border and 2dp of air each side: a label that touches the border reads as cut off ("Switch" at 411dp and 1.3 did).
        for (w in 320..1280 step 8) for (s in listOf(1f, 1.15f, 1.3f, 2f)) {
            val screen = Screen(w.toFloat(), s)
            val fit = screen.logFit()
            val tile = cellPx(screen.logBar - screen.next - LOG_GAP.value, fit.tiles, LOG_GAP.value)
            fit.order.forEach { a ->
                val label = a?.let(fit::label) ?: MORE
                assertTrue("$w/$s: \"$label\" in $tile", screen.pixel(label, LOG_LABEL_SP[fit.style]) + 6f <= tile)
            }
        }
    }

    @Test fun logBarPerWidth() {
        assertEquals(listOf("Move", "Switch", "Item", "More", "Undo"), phone.logFit().labels()) // design 76
        assertEquals(listOf("Move", "Switch", "Item", "Ability", "Fainted", "Undo"), Screen(800f, 1f).logFit().labels()) // tablets keep Ability and Fainted
        for (s in listOf(small, mid)) s.logFit().labels().let { assertEquals("Move", it.first()); assertEquals("Undo", it.last()); assertTrue(MORE in it) }
    }

    // ---------- Tiles and matchups ----------

    private val everyWidth = all + (320..1280 step 20).flatMap { w -> listOf(1f, 1.15f, 1.3f).map { Screen(w.toFloat(), it) } }

    @Test fun smallPhonesAndLargeTextGetLists() {
        assertTrue(small.asList)
        assertTrue(Screen(320f, 1f).asList)
        assertTrue(Screen(411f, 1.3f).asList)
        assertTrue(mid.asList)
        assertFalse(phone.asList)
        assertEquals(listOf(2, 2, 4), listOf(phone, Screen(600f, 1f), Screen(800f, 1f)).map { it.columns() })
        assertEquals(2, phone.columns(count = 2)) // Singles: theirs beside yours
    }

    @Test fun noTileEverBreaksAWord() {
        val notes = listOf(1.0, 0.996, 0.97, 0.42, 0.22).map { topGuessText(it) } + listOf("seen", "gone now", "not seen")
        for (s in everyWidth.filter { !it.asList }) {
            val at = "${s.width}/${s.scale}"
            for (n in species) for (w in nameWords(n)) assertTrue("$w at $at", s.title(w) <= s.tile) // under the sprite at worst
            for (t in data.items.map { it.name } + notes) for (w in t.split(' ')) assertTrue("$w at $at", s.body(w) <= s.tile - 30f)
            for (st in Status.entries) for (w in st.label.split(' ')) assertTrue(w, s.body(w) + 20f <= s.tile)
        }
        for (n in listOf("Kingambit", "Incineroar", "Floette-Eternal", "Archaludon")) assertTrue(n, nameWords(n).all { phone.title(it) <= phone.tileBesideSprite })
    }

    @Test fun noListRowEverBreaksAWord() {
        for (s in everyWidth.filter { it.asList }) for (n in species) {
            val (fit, room) = s.row(listOf(n), ">99%", "100%")
            if (!fit.above) for (w in nameWords(n)) assertTrue("$w at ${s.width}/${s.scale}", fit.spriteDp + 8f + (if (fit.style == 0) s.title(w) else s.bold(w)) <= room)
            else assertTrue(n, nameWords(n).all { s.title(it) <= s.card })
        }
        // The usual four at 320dp / 1.3 keep the full sprite and name size, each name on one line.
        val names = listOf("Archaludon", "Incineroar", "Kingambit", "Rillaboom")
        val (fit, room) = small.row(names, "86%", "100%")
        assertEquals(RowFit(40, 0), fit)
        assertTrue(names.all { 48f + small.title(it) <= room })
        // Yours have no percent beside the HP, so this one also stays on one line.
        assertTrue(48f + small.title("Floette-Eternal") <= small.card - 2 * Rhythm.item.value - ITEM_ICON.value - small.body("198"))
    }

    private val firstWords = listOf(0.0, 0.004, 0.03, 0.2, 0.5, 0.6, 0.97, 0.996, 1.0).map(::firstRead).flatMap { listOf(it.who, it.percent, it.word) }
    private val ranges = listOf("106-125%+", "212-250%+")
    private val hits = listOf("2-3 hits", "5+ hits")
    private val badges = listOf("KO 5%", "KO 46%", "KO 100%", "KO >90%", "KO likely")
    private val charge = "charges first"

    @Test fun liveCalcRowsNeverBreakAWordOrANumber() {
        for (s in everyWidth) {
            val at = "${s.width}/${s.scale}"
            val label = maxOf(s.body("You"), s.body("Foe")) + 8f
            for (m in damaging) for (w in m.split(' ')) assertTrue("$w at $at", label + s.body(w) <= s.calcRoom)
            for (r in ranges) assertTrue("$r at $at", label + s.mono(r) + 8f + maxOf(54f, hits.maxOf(s::body)) <= s.calcRoom)
            for (w in firstWords) assertTrue("$w at $at", s.badge(w) <= s.calcRoom)
        }
    }

    @Test fun everyKoBadgeKeepsItsIcon() {
        for (s in everyWidth) for (b in badges) assertTrue("$b at ${s.width}/${s.scale}", s.badge(koBadgeText(b, mine = false)) <= s.calcRoom)
    }

    @Test fun aUsualLineHoldsMoveRangeAndHitsAt411() =
        assertFalse(liveLineStacks(phone.calcRoom, phone.body("Foe"), phone.body("Earthquake"), phone.mono("67-80%+"), maxOf(54f, phone.body("2-3 hits"))))

    @Test fun aLongLineStacksAt320WithLargeText() =
        assertTrue(liveLineStacks(small.calcRoom, small.body("Foe"), small.body("Behemoth Blade"), small.mono("212-250%+"), maxOf(54f, small.body("5+ hits"))))

    @Test fun whoMovesFirstIsABadgeWithGlyphAndWord() {
        assertEquals("You first 100%" to StatusTone.GOOD, firstBadge(0.0))
        assertEquals("Foe first 100%" to StatusTone.BAD, firstBadge(1.0))
        assertEquals("Even 50%" to StatusTone.NEUTRAL, firstBadge(0.5))
        assertEquals("KO 46%", koBadgeText("KO 46%", mine = true)); assertEquals("Foe KO 46%", koBadgeText("KO 46%", mine = false))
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

    /** The height under the top bar, less the status bar (52), top bar (56), gesture bar (24) and log bar. */
    private fun room(height: Float) = height - 52f - 56f - 24f - (1f + 6f + 56f + 12f)

    @Test fun theTurnAndBothSidesShowWithoutScrollingAt411() {
        val s = phone
        val eyebrow = type.eyebrow.lineHeight.value
        val tile = 2 * 8f + maxOf(40f, 2 * line) + 6f + 10f + 6f + maxOf(ITEM_ICON.value, line) + 6f + line // sprite row, meter, item, guess
        val total = 48f + Rhythm.block.value + 2 * (eyebrow + 6f + tile) + 6f
        assertTrue("$total in ${room(914f)}", total <= room(914f))
        assertTrue(total <= room(914f) - 48f) // Pro mode's 48dp switch bar too
    }

    @Test fun bothSidesShowAt320WithLargeText() {
        val s = small
        val body = line * s.scale
        val label = type.eyebrow.lineHeight.value * s.scale * chromeTextScale(s.scale)
        val list = 2 * s.cardPad + 2 * label + 2 * (ITEM_ICON.value + body) + 2 * 48f + Dense.cardGap.value
        val total = 48f + Rhythm.block.value + list
        val small320 = 1867f / 2.625f // the test size: 840 x 1867 px
        assertTrue("$total in ${room(small320)}", total <= room(small320))
    }
}
