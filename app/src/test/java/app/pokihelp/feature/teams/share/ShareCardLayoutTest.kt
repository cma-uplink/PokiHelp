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
    private val adv = 0.6f // a typical monospace advance; the renderer passes the font's own

    private fun member(name: String = "Garchomp", item: String = "Life Orb", moves: List<String> = listOf("Earthquake", "Dragon Claw", "Protect", "Rock Slide")) =
        CardMember(name, "garchomp", "Dragon", "lifeorb", null, item, "Rough Skin", "Jolly Nature", moves)

    @Test fun wrapsByWordsWithinTheLimit() {
        assertEquals(listOf("Parting", "Shot"), wrap("Parting Shot", 8))
        assertEquals(listOf("Parting Shot"), wrap("Parting Shot", 12))
        assertEquals(listOf("Necrozma-", "Dusk-Mane"), wrap("Necrozma-Dusk-Mane", 10))
        assertEquals(listOf("Abcdefghij", "klm"), wrap("Abcdefghijklm", 10)) // only an unbreakable word splits mid-word
        assertEquals(listOf(""), wrap("  ", 10))
        for (t in listOf("Choice Scarf", "Draining Kiss Expanding Force", "Necrozma-Dusk-Mane")) assertTrue(wrap(t, 9).all { it.length <= 9 })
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
        for (line in l.lines) assertTrue(line.text, line.x + textWidth(line.text, line.style, adv) <= CardSpec.WIDTH - CardSpec.MARGIN - CardSpec.PAD)
        // Lines of one panel stay in that panel.
        for (line in l.lines.filter { it.style == CardText.Body || it.style == CardText.Name }) {
            assertTrue(line.text, l.panels.any { line.y >= it.box.y && line.y + line.style.lineHeight <= it.box.bottom })
        }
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
        val em = img0.createGraphics().getFontMetrics(font.deriveFont(100f)).charWidth('M') / 100f
        val data = RealData.data
        val team = app.pokihelp.feature.teams.parseShowdownTeam(
            "Garchomp @ Life Orb\nAbility: Rough Skin\n- Earthquake\n- Dragon Claw\n- Protect\n- Rock Slide\n\n" +
                "Incineroar @ Sitrus Berry\nAbility: Intimidate\n- Fake Out\n- Flare Blitz\n- Parting Shot\n- Knock Off\n\nWhimsicott\n- Tailwind", data,
        )
        val members = cardMembers(Team("t", "Sample: Rain Balance", team.slots), data)
        val l = cardLayout("Sample: Rain Balance", members, em)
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
    }
}
