package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.AppIdentity
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.art.DataOrbIcon
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.pixels
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.contrast
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Sprites
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.settings.shortDisclaimer
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nothing on [page] leaves its margins, measured with [measure]. */
internal fun assertPageHolds(page: CardPage, measure: CardMeasure) {
    for (t in page.lines) {
        assertTrue(t.text, t.x >= CardSpec.EDGE && t.x + measure(t.text, t.style) * t.scale <= CardSpec.WIDTH - CardSpec.EDGE + 1)
        assertTrue(t.text, t.y >= CardSpec.EDGE && t.y + t.style.lineHeight <= CardSpec.HEIGHT - CardSpec.EDGE + 1)
    }
    val whole = CardRect(0, 0, CardSpec.WIDTH, CardSpec.HEIGHT)
    for (op in page.ops) {
        val r = when (op) { is CardOp.Box -> op.r; is CardOp.Fill -> op.r; is CardOp.Pixels -> op.r; is CardOp.Sprite -> op.r; is CardOp.Qr -> op.r; is CardOp.Text -> continue }
        assertTrue("$r", whole.contains(r))
    }
}

class ShareCardLayoutTest {
    /**
     * The pixel face is monospace at 7/11 em; the condensed sans of move names about 0.5 em; wide characters (CJK, emoji) a full em,
     * as a fallback font draws them. The renderer passes Paint.measureText.
     */
    private fun ems(t: String, mono: Double): Float = t.codePoints().toArray().sumOf { if (it >= 0x2E80) 1.0 else mono }.toFloat()
    private val adv: CardMeasure = { t, style -> ems(t, if (style.pixel) 7.0 / 11 else 0.52) * style.px }
    private fun w(t: String, n: Int) = wrap(t, n.toFloat()) { it.length.toFloat() }

    private val fourMoves = listOf(
        CardMove("Earthquake", "Ground", "Physical"), CardMove("Dragon Claw", "Dragon", "Physical"),
        CardMove("Protect", "Normal", "Status"), CardMove("Rock Slide", "Rock", "Physical"),
    )

    private fun member(
        name: String = "Garchomp", item: String = "Life Orb", moves: List<CardMove> = fourMoves,
        nature: Nature = Nature.JOLLY, sp: Stats = Stats(2, 32, 0, 0, 0, 32), shiny: Boolean = false,
    ) = CardMember(name, "garchomp", listOf("Dragon", "Ground"), "lifeorb", null, item, "Rough Skin", nature, sp, moves, shiny)

    private fun input(members: List<CardMember>, name: String = "Rain Balance", dark: Boolean = false, qr: QrCode? = null) =
        CardInput(name, members, cardSubLine(BattleFormat.DOUBLES, "Reg M-D", "24 Dec 2026"), dark, qr)

    private fun layout(members: List<CardMember>, name: String = "Rain Balance", dark: Boolean = false, qr: QrCode? = null) =
        cardLayout(input(members, name, dark, qr), adv)

    private fun width(t: CardOp.Text) = adv(t.text, t.style) * t.scale

    @Test fun wrapsByWordsWithinTheLimit() {
        assertEquals(listOf("Parting", "Shot"), w("Parting Shot", 8))
        assertEquals(listOf("Parting Shot"), w("Parting Shot", 12))
        assertEquals(listOf("Necrozma-", "Dusk-Mane"), w("Necrozma-Dusk-Mane", 10))
        assertEquals(listOf("Abcdefghij", "klm"), w("Abcdefghijklm", 10)) // only an unbreakable word splits mid-word
        assertEquals(listOf(""), w("  ", 10))
        for (t in listOf("Choice Scarf", "Draining Kiss Expanding Force", "Necrozma-Dusk-Mane")) assertTrue(w(t, 9).all { it.length <= 9 })
    }

    @Test fun emptySlotsAreSkipped() {
        val members = cardMembers(Team("t", "Pair", listOf(weavileSlot, TeamSlot(), snorlaxSlot)), RealData.data)
        assertEquals(listOf("Weavile", "Snorlax"), members.map { it.name })
        assertEquals("Choice Scarf", members[1].itemName)
        assertEquals("No item", members[0].itemName)
        assertEquals(listOf(CardMove("Triple Axel", "Ice", "Physical"), CardMove("Ice Shard", "Ice", "Physical")), members[0].moves)
        assertEquals(Nature.JOLLY, members[0].nature)
        assertEquals(Stats(0, 32, 0, 0, 0, 32), members[0].sp)
        assertEquals(listOf("Dark", "Ice"), members[0].types)
        // A move the data doesn't know keeps its id and draws without a type glyph or category badge.
        val odd = cardMembers(Team("t", "x", listOf(TeamSlot("weavile", moves = listOf("notamove", null, null, null)))), RealData.data).single()
        assertEquals(CardMove("notamove", null, null), odd.moves.single())
    }

    @Test fun oneToSixMembersFillTheTwoColumnGridWithoutOverlap() {
        for (n in 1..6) {
            val l = layout(List(n) { member() })
            assertEquals(n, l.panels.size)
            val boxes = l.panels.map { it.box }
            for (i in boxes.indices) for (j in i + 1 until boxes.size) assertFalse("$n: $i and $j overlap", boxes[i].overlaps(boxes[j]))
            // Two to a row, in team order.
            boxes.chunked(2).forEach { row -> assertTrue(row.all { it.y == row[0].y && it.h == row[0].h }) }
            if (n >= 2) assertTrue(boxes[0].x < boxes[1].x)
            assertTrue(boxes.all { it.bottom < l.footTop })
            assertPageHolds(l, adv)
        }
    }

    @Test fun everythingInABlockStaysInIt() {
        val long = member(name = "Tatsugiri-Stretchy-Mega", item = "Booster Energy Capsule", moves = listOf(
            CardMove("Stomping Tantrum", "Ground", "Physical"), CardMove("Electric Terrain", "Electric", "Status"),
            CardMove("Population Bomb", "Normal", "Physical"), CardMove("Burning Jealousy", "Fire", "Special"),
        ), sp = Stats(11, 11, 11, 11, 11, 11))
        val l = layout(listOf(long, member(shiny = true), member(moves = fourMoves.take(1)), member(moves = emptyList())))
        assertTrue(l.panels.all { it.box.contains(it.sprite) })
        val top = l.panels.minOf { it.box.y }
        for (t in l.lines.filter { it.y in top until l.footTop }) {
            val r = CardRect(t.x, t.y + 6, kotlin.math.ceil(width(t)).toInt(), t.style.lineHeight - 12) // the line box is higher than its letters
            val p = l.panels.firstOrNull { it.box.contains(r) }
            assertNotNull("${t.text} sits in a block", p)
            assertFalse("${t.text} is clear of the sprite", r.overlaps(p!!.sprite))
        }
        assertTrue(l.lines.any { it.text == CardSpec.NO_MOVES })
    }

    @Test fun theLongestRealMoveNamesShrinkBeforeTheyEnd() {
        val moves = RealData.data.moves.sortedByDescending { it.name.length }.take(8).map { CardMove(it.name, it.type, it.category) }
        val l = layout(moves.chunked(4).map { member(moves = it) })
        for (m in moves) assertTrue("${m.name} is whole", l.lines.any { it.text == m.name && it.scale >= 0.8f })
        val (shown, scale) = fitLine("Gigantamax Thunderclap Overdrive", 150f, CardText.Move, adv)
        assertEquals(0.8f, scale)
        assertTrue(shown.endsWith("…") && adv(shown, CardText.Move) * scale <= 150f)
        assertEquals("Protect" to 1f, fitLine("Protect", 250f, CardText.Move, adv))
    }

    @Test fun theSpreadLineHasTheNatureAndOnlyTheStatsWithPoints() {
        assertEquals("Jolly · 2 HP 32 Atk 32 Spe", cardSpread(Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32)))
        assertEquals("Serious · no SP", cardSpread(Nature.SERIOUS, Stats.ZERO))
        assertTrue(layout(listOf(member())).lines.any { it.text == "Jolly · 2 HP 32 Atk 32 Spe" })
    }

    @Test fun theHeaderHasTheGradeAndTheScoreWhenTheTeamHasOne() {
        val l = cardLayout(input(listOf(member())).copy(grade = CardGrade("A", StatusTone.GOOD, "82")), adv)
        assertTrue(listOf("A", "82", CardPen.OF_100).all { t -> l.lines.any { it.text == t } })
        assertPageHolds(l, adv)
        assertTrue(layout(listOf(member())).lines.none { it.text == CardPen.OF_100 })
    }

    @Test fun theCodeStandsInTheFootAtThreePixelsAModuleOrMore() {
        val small = layout(listOf(member()), qr = QrCode.encode("PKH1:abc"))
        val qr = small.ops.filterIsInstance<CardOp.Qr>().single()
        assertEquals(qr.cell * (qr.code.size + 2 * CardSpec.QR_QUIET), qr.r.w)
        assertTrue(qr.cell >= CardSpec.QR_MIN_CELL && qr.r.w <= CardSpec.QR_MAX && qr.r.y > small.footTop)
        assertTrue(small.lines.any { it.text == CardSpec.QR_CAPTION })
        assertPageHolds(small, adv)
        // Too big even for the tight page: the code and its caption stay off.
        val none = layout(listOf(member()), qr = QrCode.encode(ByteArray(1400) { (it * 7).toByte() }))
        assertNull(none.qr)
        assertTrue(none.lines.none { it.text == CardSpec.QR_CAPTION } && none.ops.none { it is CardOp.Qr })
        assertTrue(none.lines.any { it.text == CardSpec.FOOTER })
    }

    @Test fun everyPictureKeepsTheLegalLine() {
        for (qr in listOf(null, QrCode.encode("PKH1:abc"))) {
            val legal = layout(List(6) { member() }, qr = qr).lines.filter { it.style == CardText.Legal }.joinToString(" ") { it.text }
            assertEquals(shortDisclaimer(AppIdentity.APP_NAME), legal)
        }
    }

    @Test fun theThemePassesThrough() {
        val light = layout(listOf(member()))
        val dark = layout(listOf(member()), dark = true)
        assertEquals(PokiLightColors.background.toArgb(), (light.ops.first() as CardOp.Fill).color)
        assertEquals(PokiDarkColors.background.toArgb(), (dark.ops.first() as CardOp.Fill).color)
        assertEquals(light.panels, dark.panels) // same geometry, other colours
    }

    @Test fun textKeepsItsContrastInBothThemes() {
        for (dark in listOf(false, true)) {
            val p = CardPalette(dark)
            fun check(what: String, fg: Color, bg: Color) = assertTrue("$what (dark=$dark): ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5)
            for (bg in listOf(p.page, p.panel)) { check("text", p.text, bg); check("muted", p.muted, bg) }
            check("share", p.value, p.page); check("up", p.up, p.page); check("down", p.down, p.page)
            for (t in listOf(StatusTone.GOOD, StatusTone.WARN, StatusTone.BAD, StatusTone.NEUTRAL)) p.tone(t).let { (fill, _, ink) -> check("$t grade", ink, fill) }
            for (t in ALL_TYPES) pokiTypeColors(dark)[t].let { check("$t tag", it.onChip, it.chip) }
        }
    }

    @Test fun pixelArtStaysOnItsGrid() {
        for (s in CardText.entries.filter { it.pixel }) assertEquals("$s", 0, s.px % 11)
        val l = layout(listOf(member(shiny = true), member()), qr = QrCode.encode("PKH1:abc"))
        val pixels = l.ops.filterIsInstance<CardOp.Pixels>()
        for (p in pixels) {
            assertEquals(0, p.r.w % p.w)
            assertEquals(p.r.w / p.w, p.r.h / p.h)
            assertEquals(p.w * p.h, p.argb.size)
        }
        // The Data orb by itself, without the icon's ground, at one px a cell.
        val orb = pixels.single { it.argb === DataOrbIcon.ball }
        assertEquals(DataOrbIcon.SIZE, orb.r.w)
        assertEquals(0, orb.argb[0] ushr 24)
        assertEquals(1, Sprites.integerScale(Sprites.GEN5_PX, l.panels.first().sprite.w))
    }

    @Test fun subLineShowsOnlyWhatTheAppKnows() {
        assertEquals("Doubles · Regulation M-D · 24 Dec 2026", cardSubLine(BattleFormat.DOUBLES, "Reg M-D", "24 Dec 2026"))
        assertEquals("Singles · 24 Dec 2026", cardSubLine(BattleFormat.SINGLES, " ", "24 Dec 2026"))
        assertEquals("", cardSubLine(null, null, null))
    }

    @Test fun wideTextWrapsByItsMeasuredWidthWithoutSplittingAnEmoji() {
        val cjk = "ガブリアスとなかまたちのとてもながいチームのなまえ"
        val emoji = "🔥🔥🔥 Fire 👨‍👩‍👧 team 🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥"
        for (name in listOf(cjk, emoji)) {
            val l = layout(listOf(member(name = name, moves = listOf(CardMove(name, "Fire", "Special")))), name = name)
            assertPageHolds(l, adv)
            for (line in l.lines) assertTrue("no lone surrogate in ${line.text}", line.text.indices.none { i ->
                val c = line.text[i]
                (c.isHighSurrogate() && (i + 1 >= line.text.length || !line.text[i + 1].isLowSurrogate())) ||
                    (c.isLowSurrogate() && (i == 0 || !line.text[i - 1].isHighSurrogate()))
            })
        }
        assertTrue(layout(emptyList(), name = emoji).lines.none { "\u200D" in it.text.takeLast(1) }) // a family emoji stays whole
    }

    @Test fun titleStopsAtTwoLinesWithAnEllipsis() {
        val l = layout(listOf(member()), name = List(40) { "Rain" }.joinToString(" "))
        val title = l.lines.filter { it.style == CardText.Title }
        assertEquals(TITLE_MAX_LINES, title.size)
        assertTrue(title.last().text.endsWith("…"))
        assertEquals("Untitled team", layout(listOf(member()), name = "  ").lines.first { it.style == CardText.Title }.text)
    }

    @Test fun vectorPixelsMatchTheArtRaster() {
        val v = ItemIcons.forItem("lifeorb")
        assertArrayEquals(v.pixels().flatMap { it.toList() }.toIntArray(), vectorPixels(v))
    }

    @Test fun everySharedPictureGetsItsOwnFileAndOldOnesGo() {
        val dir = java.nio.file.Files.createTempDirectory("shared").toFile()
        val a = newShareFile(dir)
        val b = newShareFile(dir)
        assertTrue(a.name != b.name && a.name.startsWith("team-card-") && a.name.endsWith(".png"))
        val now = System.currentTimeMillis()
        val files = List(5) { i -> newShareFile(dir).apply { setLastModified(now - i * 1000L) } }
        a.setLastModified(now - 2 * 60 * 60 * 1000L); b.setLastModified(now - 3 * 60 * 60 * 1000L)
        val stale = staleShareFiles(dir, now).toSet()
        assertEquals(files.take(SHARE_FILES_KEPT).toSet(), dir.listFiles()!!.toSet() - stale)
        assertTrue(a in stale && b in stale)
        dir.deleteRecursively()
    }
}
