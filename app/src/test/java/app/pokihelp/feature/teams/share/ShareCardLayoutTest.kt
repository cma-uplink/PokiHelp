package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.art.DataOrbIcon
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.pixels
import app.pokihelp.core.designsystem.contrast
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Sprites
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCardLayoutTest {
    /**
     * The pixel face is monospace at 7/11 em; the condensed sans of move names about 0.5 em; wide characters (CJK, emoji) a full em,
     * as a fallback font draws them. The renderer passes Paint.measureText.
     */
    private fun ems(t: String, mono: Double): Float = t.codePoints().toArray().sumOf { if (it >= 0x2E80) 1.0 else mono }.toFloat()
    private val adv: CardMeasure = { t, style -> ems(t, if (style.pixel) 7.0 / 11 else 0.5) * style.px }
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

    /** A panel's frame with its hard shadow. */
    private fun CardRect.withShadow() = CardRect(x, y, w + CardSpec.SHADOW, h + CardSpec.SHADOW)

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
            for (b in boxes) {
                assertTrue("$n: inside the card", b.x >= CardSpec.MARGIN && b.withShadow().right <= CardSpec.WIDTH - CardSpec.MARGIN + CardSpec.SHADOW)
                assertTrue("$n: under the header", b.y >= l.header.bottom + CardSpec.SHADOW)
                assertEquals(CardSpec.COLUMN, b.w)
            }
            for (i in boxes.indices) for (j in i + 1 until boxes.size) assertFalse("$n: $i and $j overlap", boxes[i].withShadow().overlaps(boxes[j].withShadow()))
            // Two to a row, in team order; a lone last one is centred.
            boxes.chunked(2).forEach { row -> assertTrue(row.all { it.y == row[0].y && it.h == row[0].h }) }
            if (n % 2 == 1) assertEquals(CardSpec.WIDTH / 2, boxes.last().x + boxes.last().w / 2)
            if (n >= 2) assertTrue(boxes[0].x < boxes[1].x)
            assertTrue(l.height > boxes.maxOf { it.bottom } + CardText.Name.lineHeight)
            assertTrue(l.lines.any { it.text == CardSpec.FOOTER && it.y > boxes.maxOf { b -> b.bottom } })
        }
    }

    @Test fun everythingInAPanelStaysInIt() {
        val long = member(name = "Tatsugiri-Stretchy-Mega", item = "Booster Energy Capsule", moves = listOf(
            CardMove("Stomping Tantrum", "Ground", "Physical"), CardMove("Electric Terrain", "Electric", "Status"),
            CardMove("Population Bomb", "Normal", "Physical"), CardMove("Burning Jealousy", "Fire", "Special"),
        ))
        val l = layout(listOf(long, member(shiny = true), member(moves = fourMoves.take(1)), member(moves = emptyList())))
        val texts = l.lines
        for (p in l.panels) {
            val inner = CardRect(p.box.x + CardSpec.BORDER, p.box.y + CardSpec.BORDER, p.box.w - 2 * CardSpec.BORDER, p.box.h - 2 * CardSpec.BORDER)
            for (r in listOfNotNull(p.sprite, p.item) + p.chips + p.pills) assertTrue("$r in ${p.box}", inner.contains(r))
            for (i in p.pills.indices) for (j in i + 1 until p.pills.size) assertFalse(p.pills[i].overlaps(p.pills[j]))
            assertFalse("the moves sit under the sprite", p.pills.any { it.overlaps(p.sprite) })
        }
        for (t in texts) {
            val r = CardRect(t.x, t.y, kotlin.math.ceil(width(t)).toInt(), t.style.lineHeight)
            val p = l.panels.firstOrNull { it.box.contains(r) }
            if (t.y > l.header.bottom && t.y < l.panels.maxOf { it.box.bottom }) assertNotNull("${t.text} sits in a panel", p)
            assertTrue(t.text, r.right <= CardSpec.WIDTH - CardSpec.MARGIN)
        }
        assertEquals(1, l.panels[2].pills.size)
        assertTrue(l.panels[3].pills.isEmpty() && texts.any { it.text == CardSpec.NO_MOVES })
        assertTrue("a long name drops to the small face", texts.any { it.text.startsWith("Tatsugiri") && it.style == CardText.Label })
    }

    @Test fun movePillsFitTheLongestRealMoveNamesOrShrinkThenEllipsize() {
        val moves = RealData.data.moves.sortedByDescending { it.name.length }.take(8).map { CardMove(it.name, it.type, it.category) }
        assertEquals(16, moves.first().name.length)
        val l = layout(moves.chunked(4).map { member(moves = it) })
        for (p in l.panels) for (pill in p.pills) {
            val t = l.lines.single { it.style == CardText.Move && it.x > pill.x && it.x < pill.right && it.y >= pill.y && it.y < pill.bottom }
            assertTrue("${t.text} at ${t.scale}", t.scale in 0.8f..1f)
            // Clear of the category badge on the right.
            assertTrue(t.text, t.x + width(t) <= pill.right - CardSpec.FRAME - CardSpec.PILL_PAD - CardSpec.GLYPH - CardSpec.PILL_PAD)
            assertFalse("${t.text} keeps its whole name at about half an em", t.text.endsWith("…"))
        }
        // A name that can't fit even at the floor ends in an ellipsis, at 80%.
        val (shown, scale) = fitMoveName("Gigantamax Thunderclap Overdrive", 150f, adv)
        assertEquals(0.8f, scale)
        assertTrue(shown.endsWith("…") && adv(shown, CardText.Move) * scale <= 150f)
        assertEquals("Protect" to 1f, fitMoveName("Protect", 150f, adv))
    }

    @Test fun naturePicksTheRaisedAndLoweredStats() {
        assertEquals(listOf("Jolly" to NaturePart.Name, "\u25B2Spe" to NaturePart.Up, "\u25BCSpA" to NaturePart.Down), natureParts(Nature.JOLLY))
        assertEquals(listOf("Hardy" to NaturePart.Name), natureParts(Nature.HARDY))
        for (dark in listOf(false, true)) {
            val pal = cardPalette(dark)
            val l = layout(listOf(member(nature = Nature.MODEST)), dark = dark)
            assertEquals(pal.up.toArgb(), l.lines.single { it.text == "\u25B2SpA" }.color)
            assertEquals(pal.down.toArgb(), l.lines.single { it.text == "\u25BCAtk" }.color)
        }
        // The stat block's colours: amber up, the error red down.
        assertEquals(Color(0xFF7A5300), cardPalette(false).up)
        assertEquals(PokiLightColors.error, cardPalette(false).down)
        assertEquals(PokiDarkColors.error, cardPalette(true).down)
    }

    @Test fun spLineListsOnlyTheStatsWithPoints() {
        assertEquals(listOf("HP 2", "Atk 32", "Spe 32"), spParts(Stats(2, 32, 0, 0, 0, 32)))
        assertEquals(emptyList<String>(), spParts(Stats.ZERO))
        val l = layout(listOf(member(), member(sp = Stats.ZERO)))
        assertEquals(1, l.lines.count { it.text == "SP" })
        assertTrue(l.lines.any { it.text == "HP 2 · Atk 32 · Spe 32" })
        // Spread over every stat: wrapped between stats, never inside one.
        val all = layout(listOf(member(sp = Stats(11, 11, 11, 11, 11, 11))))
        val parts = all.lines.filter { it.text.contains("11") }
        assertTrue(parts.all { line -> line.text.split(" · ").all { Regex("(HP|Atk|Def|SpA|SpD|Spe) 11").matches(it) } })
        assertEquals(6, parts.sumOf { it.text.split(" · ").size })
    }

    @Test fun qrGoesInTheFooterWhenTheCodeIsSmallEnough() {
        val small = QrCode.encode("PKH1:abc")
        val l = layout(listOf(member()), qr = small)
        assertNotNull(l.qr)
        val qr = l.qr!!
        val cell = qrCell(small.size)!!
        assertEquals(cell * (small.size + 2 * CardSpec.QR_QUIET), qr.w)
        assertTrue(qr.y > l.panels.maxOf { it.box.bottom } && qr.bottom < l.height - CardSpec.MARGIN && qr.right <= CardSpec.WIDTH - CardSpec.MARGIN)
        assertTrue(l.lines.any { it.text == CardSpec.QR_CAPTION })
        for (t in l.lines.filter { it.y > l.panels.maxOf { p -> p.box.bottom } }) assertTrue(t.text, t.x + width(t) < qr.x)
        // A full team's code (about version 20) still gets 3 px modules; past that the QR and its caption stay off.
        assertEquals(3, qrCell(97))
        assertEquals(3, qrCell(102))
        assertNull(qrCell(103))
        val big = QrCode.encode(ByteArray(1400) { (it * 7).toByte() })
        assertTrue(big.size > 102)
        val none = layout(listOf(member()), qr = big)
        assertNull(none.qr)
        assertTrue(none.lines.none { it.text == CardSpec.QR_CAPTION } && none.ops.none { it is CardOp.Qr })
        assertTrue(none.lines.any { it.text == CardSpec.FOOTER })
    }

    @Test fun theThemePassesThrough() {
        val light = layout(listOf(member()))
        val dark = layout(listOf(member()), dark = true)
        assertFalse(light.dark)
        assertTrue(dark.dark)
        assertEquals(PokiLightColors.background.toArgb(), (light.ops.first() as CardOp.Box).fill)
        assertEquals(PokiDarkColors.background.toArgb(), (dark.ops.first() as CardOp.Box).fill)
        assertEquals(panelFill("Dragon", true).toArgb(), dark.ops.filterIsInstance<CardOp.Box>().first { it.r == dark.panels[0].box }.fill)
        assertEquals(light.panels, dark.panels) // same geometry, other colours
    }

    @Test fun textKeepsItsContrastInBothThemes() {
        for (dark in listOf(false, true)) {
            val p = cardPalette(dark)
            val tc = pokiTypeColors(dark)
            fun check(what: String, fg: Color, bg: Color) = assertTrue("$what (dark=$dark): ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5)
            check("title", p.headerText, p.header)
            check("sub-line", p.headerSub, p.header)
            check("footer", p.text, p.page)
            check("caption", p.muted, p.page)
            for (t in ALL_TYPES) {
                val fill = panelFill(t, dark)
                check("$t text", p.text, fill)
                check("$t muted", p.muted, fill)
                check("$t nature up", p.up, fill)
                check("$t nature down", p.down, fill)
                check("$t chip and pill label", tc[t].onChip, tc[t].chip)
            }
        }
    }

    @Test fun pixelArtAndThePixelFaceStayOnTheirGrids() {
        for (s in CardText.entries.filter { it.pixel }) assertEquals("$s", 0, s.px % 11)
        val l = layout(listOf(member(shiny = true), member()), qr = QrCode.encode("PKH1:abc"))
        val pixels = l.ops.filterIsInstance<CardOp.Pixels>()
        assertTrue(pixels.size >= 2 * (2 + 4 + 4) + 1) // type badges, move glyphs and badges, the shiny mark
        for (p in pixels) {
            assertEquals(0, p.r.w % p.w)
            assertEquals(p.r.w / p.w, p.r.h / p.h)
            assertEquals(p.w * p.h, p.argb.size)
        }
        // The Data orb icon at 3 px a cell in the header and 2 px in the footer.
        assertEquals(listOf(3, 2), pixels.filter { it.argb === DataOrbIcon.pixels }.map { it.r.w / DataOrbIcon.SIZE })
        val panel = l.panels.first()
        assertEquals(0, panel.sprite.w % Sprites.GEN5_PX)
        assertEquals(2, Sprites.integerScale(Sprites.GEN5_PX, panel.sprite.w))
        assertEquals(0, panel.item!!.w % ItemIcons.FALLBACK.viewportWidth.toInt())
        assertEquals(0, panel.sprite.w % SpriteSlotArt.silhouette.viewportWidth.toInt())
        for (t in l.lines) assertTrue(t.text, t.scale == 1f || t.style == CardText.Move)
    }

    @Test fun subLineShowsOnlyWhatTheAppKnows() {
        assertEquals("Doubles · Reg M-D · 24 Dec 2026", cardSubLine(BattleFormat.DOUBLES, "Reg M-D", "24 Dec 2026"))
        assertEquals("Singles · 24 Dec 2026", cardSubLine(BattleFormat.SINGLES, " ", "24 Dec 2026"))
        assertEquals("", cardSubLine(null, null, null))
        val l = cardLayout(input(listOf(member())).copy(subLine = ""), adv)
        assertEquals(1, l.lines.count { it.y < l.header.bottom })
    }

    @Test fun wideTextWrapsByItsMeasuredWidthWithoutSplittingAnEmoji() {
        val cjk = "ガブリアスとなかまたちのとてもながいチームのなまえ"
        val emoji = "🔥🔥🔥 Fire 👨‍👩‍👧 team 🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥"
        for (name in listOf(cjk, emoji)) {
            val l = layout(listOf(member(name = name, moves = listOf(CardMove(name, "Fire", "Special")))), name = name)
            for (line in l.lines) {
                assertTrue(line.text, line.x + width(line) <= CardSpec.WIDTH - CardSpec.MARGIN)
                assertTrue("no lone surrogate in ${line.text}", line.text.indices.none { i ->
                    val c = line.text[i]
                    (c.isHighSurrogate() && (i + 1 >= line.text.length || !line.text[i + 1].isLowSurrogate())) ||
                        (c.isLowSurrogate() && (i == 0 || !line.text[i - 1].isHighSurrogate()))
                })
            }
            val p = l.panels[0]
            assertEquals("the name wraps to two lines", 2, l.lines.count { it.x == p.sprite.right + CardSpec.PAD && it.y < p.chips[0].y })
        }
        assertTrue(layout(emptyList(), name = emoji).lines.none { "\u200D" in it.text.takeLast(1) }) // a family emoji stays whole
    }

    @Test fun titleStopsAtTwoLinesWithAnEllipsis() {
        val l = layout(listOf(member()), name = List(40) { "Rain" }.joinToString(" "))
        val title = l.lines.filter { it.style == CardText.Title }
        assertEquals(TITLE_MAX_LINES, title.size)
        assertTrue(title.last().text.endsWith("…"))
        assertTrue(title.all { it.x + width(it) <= l.header.right - CardSpec.BORDER - CardSpec.HEADER_PAD })
        assertEquals("Untitled team", layout(listOf(member()), name = "  ").lines.first { it.style == CardText.Title }.text)
    }

    @Test fun noItemMeansNoIcon() {
        val l = layout(listOf(member().copy(itemId = null, itemName = "No item")))
        assertEquals(null, l.panels.single().item)
        assertEquals(cardPalette(false).muted.toArgb(), l.lines.first { it.text == "No item" }.color)
    }

    @Test fun vectorPixelsMatchTheArtRaster() {
        val v = ItemIcons.forItem("lifeorb")
        assertArrayEquals(v.pixels().flatMap { it.toList() }.toIntArray(), vectorPixels(v))
    }

    /** The real layout drawn with AWT (real art and pixel font, a stand-in sans) for the controller's eyes: build/art-preview/share-card*.png. */
    @Test fun writesAPreview() {
        val data = RealData.data
        val team = app.pokihelp.feature.teams.parseShowdownTeam(SAMPLE, data)
        val full = Team("t", "Sample: Rain Balance", team.slots.mapIndexed { i, s -> if (i == 1) s.copy(shiny = true) else s })
        val code = QrCode.encode(encodeTeamCode(full, data))
        val sub = cardSubLine(BattleFormat.DOUBLES, data.regulation, "24 Dec 2026")
        val preview = SharePreview()
        val light = preview.draw(CardInput(full.name, cardMembers(full, data), sub, false, code), "share-card.png")
        preview.draw(CardInput(full.name, cardMembers(full, data), sub, true, code), "share-card-dark.png")
        val three = full.copy(slots = full.slots.take(3))
        preview.draw(CardInput(three.name, cardMembers(three, data), sub, false, QrCode.encode(encodeTeamCode(three, data))), "share-card-3.png")
        assertEquals(6, light.panels.size)
        assertNotNull("a full team's code fits", light.qr)
        for (line in light.lines) {
            assertTrue(line.text, line.x >= CardSpec.MARGIN && line.x + preview.measure(line.text, line.style) * line.scale <= light.width - CardSpec.MARGIN)
            assertTrue(line.text, line.y >= 0 && line.y + line.style.lineHeight <= light.height)
        }
        assertEquals(listOf("Garchomp", "Incineroar", "Sinistcha", "Kingambit", "Whimsicott", "Archaludon"), light.panels.map { cardMembers(full, data)[it.member].name })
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

    private companion object {
        val SAMPLE = """
            Garchomp @ Life Orb
            Ability: Rough Skin
            EVs: 2 HP / 32 Atk / 32 Spe
            Jolly Nature
            - Earthquake
            - Dragon Claw
            - Protect
            - Stomping Tantrum

            Incineroar @ Sitrus Berry
            Ability: Intimidate
            EVs: 32 HP / 32 Def / 2 SpD
            Careful Nature
            - Fake Out
            - Flare Blitz
            - Parting Shot
            - Knock Off

            Sinistcha @ Leftovers
            Ability: Hospitality
            EVs: 32 HP / 2 Def / 32 SpD
            Bold Nature
            - Matcha Gotcha
            - Rage Powder
            - Trick Room
            - Strength Sap

            Kingambit @ Black Glasses
            Ability: Defiant
            EVs: 32 HP / 32 Atk / 2 Spe
            Adamant Nature
            - Kowtow Cleave
            - Sucker Punch
            - Iron Head
            - Protect

            Whimsicott @ Focus Sash
            Ability: Prankster
            EVs: 2 HP / 32 SpA / 32 Spe
            Timid Nature
            - Tailwind
            - Moonblast
            - Encore
            - Light Screen

            Archaludon @ Assault Vest
            Ability: Stamina
            EVs: 32 HP / 32 SpA / 2 SpD
            Modest Nature
            - Electro Shot
            - Draco Meteor
            - Flash Cannon
            - Electric Terrain
        """.trimIndent()
    }
}
