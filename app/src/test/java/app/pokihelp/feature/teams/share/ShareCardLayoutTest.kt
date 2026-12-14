package app.pokihelp.feature.teams.share

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.pixels
import app.pokihelp.core.domain.Sprites
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCardLayoutTest {
    /** Monospace at 0.6 em, wide characters (CJK, emoji) a full em, as a fallback font draws them; the renderer passes Paint.measureText. */
    private fun ems(t: String): Float = t.codePoints().toArray().sumOf { if (it >= 0x2E80) 1.0 else 0.6 }.toFloat()
    private val adv: CardMeasure = { t, style -> ems(t) * style.px }
    private fun w(t: String, n: Int) = wrap(t, n.toFloat()) { it.length.toFloat() }

    private fun member(name: String = "Garchomp", item: String = "Life Orb", moves: List<String> = listOf("Earthquake", "Dragon Claw", "Protect", "Rock Slide")) =
        CardMember(name, "garchomp", "Dragon", "lifeorb", null, item, "Rough Skin", "Jolly Nature", moves)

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
        assertEquals(listOf("Triple Axel", "Ice Shard"), members[0].moves)
    }

    @Test fun panelsStackInOrderInsideTheCard() {
        val l = cardLayout("Rain Balance", List(6) { member() }, adv)
        assertEquals(CardSpec.WIDTH, l.width)
        assertEquals(6, l.panels.size)
        var prevBottom = l.header.bottom
        for (p in l.panels) {
            assertTrue(p.box.y >= prevBottom + CardSpec.SHADOW)
            assertTrue(p.box.x >= CardSpec.MARGIN && p.box.right <= CardSpec.WIDTH - CardSpec.MARGIN)
            prevBottom = p.box.bottom
        }
        assertTrue(l.height > prevBottom + CardText.Footer.lineHeight)
        assertEquals(CardSpec.FOOTER, l.lines.last().text)
    }

    @Test fun pixelArtDrawsAtWholeNumberScales() {
        val p = cardLayout("T", listOf(member()), adv).panels.single()
        assertEquals(0, p.sprite.w % Sprites.GEN5_PX)
        assertEquals(2, Sprites.integerScale(Sprites.GEN5_PX, p.sprite.w))
        assertEquals(0, p.item!!.w % ItemIcons.FALLBACK.viewportWidth.toInt())
        assertEquals(0, p.sprite.w % SpriteSlotArt.silhouette.viewportWidth.toInt())
    }

    @Test fun everyLineFitsItsPanel() {
        val long = member(name = "Necrozma-Dusk-Mane", item = "Booster Energy Capsule", moves = listOf("Expanding Force", "Population Bomb", "Draining Kiss", "Matcha Gotcha"))
        val l = cardLayout("A very long team name that needs two lines", listOf(long, member()), adv)
        assertTrue(l.lines.count { it.style == CardText.Title } >= 2)
        for (line in l.lines) assertTrue(line.text, line.x + adv(line.text, line.style) <= CardSpec.WIDTH - CardSpec.MARGIN - CardSpec.PAD)
        // Lines of one panel stay in that panel.
        for (line in l.lines.filter { it.style == CardText.Body || it.style == CardText.Name }) {
            assertTrue(line.text, l.panels.any { line.y >= it.box.y && line.y + line.style.lineHeight <= it.box.bottom })
        }
    }

    @Test fun wideTextWrapsByItsMeasuredWidthWithoutSplittingAnEmoji() {
        val cjk = "ガブリアスとなかまたちのとてもながいチームのなまえ"
        val emoji = "🔥🔥🔥 Fire 👨‍👩‍👧 team 🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥"
        for (name in listOf(cjk, emoji)) {
            val l = cardLayout(name, listOf(member(name = name, moves = listOf(name))), adv)
            for (line in l.lines) {
                assertTrue(line.text, line.x + adv(line.text, line.style) <= CardSpec.WIDTH - CardSpec.MARGIN - CardSpec.PAD)
                assertTrue("no lone surrogate in ${line.text}", line.text.indices.none { i ->
                    val c = line.text[i]
                    (c.isHighSurrogate() && (i + 1 >= line.text.length || !line.text[i + 1].isLowSurrogate())) ||
                        (c.isLowSurrogate() && (i == 0 || !line.text[i - 1].isHighSurrogate()))
                })
            }
            assertTrue(l.lines.count { it.style == CardText.Name } >= 2)
        }
        assertTrue(cardLayout(emoji, emptyList(), adv).lines.none { "\u200D" in it.text.takeLast(1) }) // a family emoji stays whole
    }

    @Test fun titleStopsAtTwoLinesWithAnEllipsis() {
        val l = cardLayout(List(40) { "Rain" }.joinToString(" "), listOf(member()), adv)
        val title = l.lines.filter { it.style == CardText.Title }
        assertEquals(TITLE_MAX_LINES, title.size)
        assertTrue(title.last().text.endsWith("…"))
        assertTrue(adv(title.last().text, CardText.Title) <= CardSpec.WIDTH - 2 * CardSpec.MARGIN - 2 * CardSpec.PAD)
        assertEquals(l.header.h, 2 * CardSpec.PAD + TITLE_MAX_LINES * CardText.Title.lineHeight)
    }

    @Test fun noItemMeansNoIconAndNoIndent() {
        val l = cardLayout("T", listOf(member().copy(itemId = null, itemName = "No item")), adv)
        assertEquals(null, l.panels.single().item)
        val name = l.lines.first { it.text == "Garchomp" }
        assertEquals(name.x, l.lines.first { it.text == "No item" }.x)
    }

    @Test fun longTextMakesItsPanelTaller() {
        val short = cardLayout("T", listOf(member()), adv).panels.single().box.h
        val tall = cardLayout("T", listOf(member(moves = List(4) { "Very Long Move Name Here" })), adv).panels.single().box.h
        val leftColumn = CardText.Name.lineHeight + CardSpec.ICON + 2 * CardText.Body.lineHeight // name, item, ability, nature
        assertEquals(2 * CardSpec.PAD + maxOf(CardSpec.SPRITE, leftColumn), short)
        assertTrue(tall > short)
    }

    @Test fun vectorPixelsMatchTheArtRaster() {
        val v = ItemIcons.forItem("lifeorb")
        assertArrayEquals(v.pixels().flatMap { it.toList() }.toIntArray(), vectorPixels(v))
    }

    /** A rough AWT drawing of the real layout, item art and font for the controller's eyes: build/art-preview/share-card.png. */
    @Test fun writesAPreview() {
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, java.io.File("src/main/res/font/departure_mono.otf"))
        val img0 = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g0 = img0.createGraphics()
        val measure: CardMeasure = { t, style -> g0.getFontMetrics(font.deriveFont(style.px.toFloat())).stringWidth(t).toFloat() }
        val data = RealData.data
        val team = app.pokihelp.feature.teams.parseShowdownTeam(
            "Garchomp @ Life Orb\nAbility: Rough Skin\n- Earthquake\n- Dragon Claw\n- Protect\n- Rock Slide\n\n" +
                "Incineroar @ Sitrus Berry\nAbility: Intimidate\n- Fake Out\n- Flare Blitz\n- Parting Shot\n- Knock Off\n\nWhimsicott\n- Tailwind", data,
        )
        val members = cardMembers(Team("t", "Sample: Rain Balance", team.slots), data)
        val l = cardLayout("Sample: Rain Balance", members, measure)
        val img = java.awt.image.BufferedImage(l.width, l.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        fun box(r: CardRect, fill: Int) {
            g.color = java.awt.Color(0x2A1F35); g.fillRect(r.x, r.y, r.w, r.h)
            g.color = java.awt.Color(fill); g.fillRect(r.x + 6, r.y + 6, r.w - 12, r.h - 12)
        }
        g.color = java.awt.Color(0xFBF6EA); g.fillRect(0, 0, l.width, l.height)
        box(l.header, 0xFFC83D)
        for (p in l.panels) {
            box(p.box, 0xFFFDF7); box(p.sprite, 0xD9E8F0)
            members[p.member].itemId?.let { id ->
                val r = p.item!!; val v = ItemIcons.forItem(id); val px = vectorPixels(v); val w = v.viewportWidth.toInt(); val k = r.w / w
                for (i in px.indices) if (px[i] != 0) { g.color = java.awt.Color(px[i], true); g.fillRect(r.x + (i % w) * k, r.y + (i / w) * k, k, k) }
            }
        }
        g.color = java.awt.Color(0x2A1F35)
        for (line in l.lines) {
            g.font = font.deriveFont(line.style.px.toFloat())
            val fm = g.fontMetrics
            g.drawString(line.text, line.x, line.y + (line.style.lineHeight - fm.height) / 2 + fm.ascent)
        }
        g.dispose()
        java.io.File("build/art-preview").mkdirs()
        javax.imageio.ImageIO.write(img, "png", java.io.File("build/art-preview/share-card.png"))
        assertEquals(3, members.size)
        // With the real font's widths: panels stack without overlapping, everything sits inside the card.
        assertEquals(3, l.panels.size)
        var prevBottom = l.header.bottom
        for (p in l.panels) {
            assertTrue(p.box.y >= prevBottom + CardSpec.SHADOW)
            assertTrue(p.box.x >= CardSpec.MARGIN && p.box.right <= l.width - CardSpec.MARGIN)
            for (r in listOfNotNull(p.sprite, p.item)) assertTrue(r.x >= p.box.x && r.right <= p.box.right && r.y >= p.box.y && r.bottom <= p.box.bottom)
            prevBottom = p.box.bottom
        }
        for (line in l.lines) {
            assertTrue(line.text, line.x >= CardSpec.MARGIN && line.x + measure(line.text, line.style) <= l.width - CardSpec.MARGIN - CardSpec.PAD)
            assertTrue(line.text, line.y >= 0 && line.y + line.style.lineHeight <= l.height)
        }
        assertEquals(listOf("Garchomp", "Incineroar", "Whimsicott"), l.panels.map { members[it.member].name })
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
