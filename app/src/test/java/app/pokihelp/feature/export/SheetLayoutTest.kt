package app.pokihelp.feature.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetLayoutTest {
    /** A wide font: 0.62 em per character (Inter averages nearer 0.5), so wrapping is exercised harder than on paper. */
    private val measure: SheetMeasure = { t, style -> t.length * style.pt * 0.62f }
    private val s = SheetSpec
    private val eps = 0.01f

    private fun member(i: Int, full: Boolean) = SheetMember(
        name = "Necrozma-Dusk-Mane-Long-Form-Name-$i", spriteId = "necrozmaduskmane",
        item = "Very Long Item Name That Wraps Over Two Lines Easily", ability = "An Ability With A Truly Absurdly Long Name",
        moves = List(4) { "Extremely Long Move Name Number $it That Has To Wrap" },
        nature = if (full) "Jolly (+Spe −SpA)" else null, sp = if (full) "32 HP / 2 Atk / 32 Spe" else null,
    )

    private val cheat = CheatPage(
        tiers = List(46) { SpeedTier(if (it % 3 == 0) "Charizard-Mega-Y-Extra-Long" else "Garchomp", 200 - it, 400 - 2 * it, mine = it < 6, scarf = it % 4 == 0) },
        calcs = List(6) { g -> KeyCalcGroup("Necrozma-Dusk-Mane $g", List(8) { KeyCalc("Kommo-o-Totem-Long $it", "Extremely Long Move Name 45–54% · 37.5% 2HKO", if (it == 3) null else "Flare Blitz 60–71% · 2HKO") }) },
        source = "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles", calcNote = "Key calcs are quick estimates for now: the full mass calc is still being built.",
    )

    private fun content(full: Boolean, withCheat: Boolean = true, player: String = "") = SheetContent(
        teamName = "A Very Long Team Name That Will Certainly Need More Than One Line To Fit On The Page At Twenty Points",
        regulation = "Reg M-D", format = "Doubles", date = "15 Dec 2026", player = player, full = full,
        members = List(6) { member(it, full) }, cheat = if (withCheat) cheat else null,
    )

    private fun assertInside(page: SheetPage) {
        for (l in page.lines) {
            val w = measure(l.text, l.style)
            assertTrue("left: $l", l.x >= s.M - eps)
            assertTrue("right: $l (${l.x + w})", l.x + w <= s.W - s.M + eps)
            assertTrue("top: $l", l.y >= s.M - eps)
            assertTrue("bottom: $l", l.y + l.style.lineHeight <= s.H - s.M + eps)
        }
        for (r in page.rects + page.sprites.map { it.box }) {
            assertTrue("rect: $r", r.x >= s.M - eps && r.y >= s.M - eps && r.right <= s.W - s.M + eps && r.bottom <= s.H - s.M + eps)
        }
    }

    @Test fun sixLongNamedPokemonStayInsideTheMargins() {
        for (full in listOf(false, true)) {
            val pages = sheetPages(content(full), measure)
            assertTrue(pages.size >= 2)
            pages.forEach(::assertInside)
        }
    }

    @Test fun everyLineOfABlockStaysInItsBlock() {
        val page = teamPageLayout(content(full = true), measure)
        val frames = page.rects.filter { it.kind == RectKind.FRAME }
        assertEquals(6, frames.size)
        val gridTop = frames.minOf { it.y }
        for (l in page.lines.filter { it.y >= gridTop && it.style != SheetText.Footer }) {
            assertTrue("outside every block: $l", frames.any { f -> l.x >= f.x && l.x + measure(l.text, l.style) <= f.right + eps && l.y >= f.y && l.y + l.style.lineHeight <= f.bottom + eps })
        }
        assertEquals(6, page.sprites.size)
        page.sprites.forEach { sp -> assertTrue(frames.any { f -> sp.box.x >= f.x && sp.box.right <= f.right && sp.box.bottom <= f.bottom }) }
    }

    @Test fun theCheatPagesNeverDropARow() {
        val pages = sheetPages(content(full = false), measure)
        val cheatLines = pages.drop(1).flatMap { it.lines }
        // Every key calc of all six Pokémon, every speed tier (speed and Tailwind numbers), each group's band once.
        assertEquals(6 * 8, cheatLines.count { it.style == SheetText.Table && it.text.startsWith("→ ") })
        assertEquals(6 * 8, cheatLines.count { it.style == SheetText.Table && it.text.startsWith("← ") })
        assertEquals(2 * cheat.tiers.size, cheatLines.count { it.style == SheetText.TableMono })
        (0 until 6).forEach { g -> assertEquals(1, cheatLines.count { it.text == "Necrozma-Dusk-Mane $g" }) }
        // Footers count every page.
        pages.forEachIndexed { i, p -> assertTrue(p.lines.any { it.text == "Page ${i + 1} of ${pages.size}" }) }
        // A continued page says so.
        if (pages.size > 2) assertTrue(pages[2].lines.any { it.text == "CHEAT SHEET, CONTINUED" })
    }

    @Test fun aLongCheatSheetFlowsOntoAThirdPage() {
        val long = cheat.copy(tiers = List(120) { SpeedTier("Mon $it", 300 - it, 600 - it, mine = it < 6, scarf = false) })
        val pages = sheetPages(content(full = false).copy(cheat = long), measure)
        assertTrue(pages.size >= 3)
        pages.forEach(::assertInside)
        assertEquals(120, pages.drop(1).flatMap { it.lines }.count { it.text.startsWith("Mon ") })
        assertTrue(pages.drop(2).any { p -> p.lines.any { it.text == "SPEED TIERS, CONTINUED" } })
    }

    @Test fun openSheetLeavesOutNatureAndSp() {
        val open = teamPageLayout(content(full = false), measure).lines.map { it.text }
        val full = teamPageLayout(content(full = true), measure).lines.map { it.text }
        assertFalse("NATURE" in open)
        assertFalse("SP" in open)
        assertTrue("NATURE" in full)
        assertTrue("SP" in full)
        assertTrue(listOf("ITEM", "ABILITY", "MOVES").all { it in open })
    }

    @Test fun shortTeamKeepsEveryMoveAndTheCheatPageEveryRow() {
        val short = SheetContent(
            "Sun", "Reg M-D", "Doubles", "15 Dec 2026", "Player One", full = true,
            members = listOf(SheetMember("Garchomp", "garchomp", "Choice Scarf", "Rough Skin", listOf("Earthquake", "Dragon Claw", "Protect", "Rock Slide"), "Jolly", "32 Atk / 32 Spe")),
            cheat = CheatPage(List(10) { SpeedTier("Mon $it", 100 - it, 200 - it, it == 0, false) }, listOf(KeyCalcGroup("Garchomp", List(8) { KeyCalc("Threat $it", "Earthquake 45–54% · 2HKO", null) })), null, "Note."),
        )
        val pages = sheetPages(short, measure)
        pages.forEach(::assertInside)
        val p1 = pages[0].lines.map { it.text }
        assertTrue(listOf("• Earthquake", "• Dragon Claw", "• Protect", "• Rock Slide", "Player One", "Page 1 of 2").all { it in p1 })
        val p2 = pages[1].lines.map { it.text }
        assertTrue((0 until 10).all { "Mon $it" in p2 })
        assertTrue((0 until 8).all { "Threat $it" in p2 })
        assertEquals(1, pages[1].rects.count { it.kind == RectKind.SHADE })
        assertTrue(p2.any { it.contains("No meta data loaded") })
    }

    @Test fun noCheatPageMeansOnePage() {
        val pages = sheetPages(content(full = false, withCheat = false), measure)
        assertEquals(1, pages.size)
        assertTrue(pages[0].lines.any { it.text == "Page 1 of 1" })
        // A blank player name leaves a rule to write on.
        assertTrue(pages[0].rects.any { it.kind == RectKind.RULE && it.h < 1f && it.w <= 180f })
    }
}
