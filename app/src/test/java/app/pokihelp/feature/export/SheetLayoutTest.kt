package app.pokihelp.feature.export

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.feature.settings.shortDisclaimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetLayoutTest {
    /** A wide font: 0.62 em per character (the phone's sans averages nearer 0.5), so wrapping is exercised harder than on paper. */
    private val measure: SheetMeasure = { t, style -> t.length * style.px * 0.62f }
    private val s = SheetSpec
    private val eps = 0.01f

    private fun member(i: Int, full: Boolean) = SheetMember(
        name = "Necrozma-Dusk-Mane-Long-Form-Name-$i",
        item = "Very Long Item Name That Wraps Over Two Lines Easily", ability = "An Ability With A Truly Absurdly Long Name",
        moves = List(4) { "Extremely Long Move Name Number $it That Has To Wrap" },
        nature = if (full) "Jolly" else null, sp = if (full) "32 HP 2 Atk 32 Spe" else null, stats = if (full) Stats(180, 222, 115, 90, 105, 169) else null,
    )

    private val cheat = CheatPage(
        plan = listOf("Lead", "Or lead", "Back").map { PlanLine(it, "Necrozma-Dusk-Mane + Farigiraf", "Fake Out + Trick Room on turn 1; Kingambit beats 12 of the top 20 under it · best lead vs 9 of 27 top teams") },
        hits = BestHits(List(6) { "Necrozma-Dusk-Mane $it" }, List(6) { t -> "Kommo-o-Totem-Long $t" to List(6) { BestHit(GridTone.entries[(t + it) % 5], "Extremely Long Move Name 45–54%") } }),
        tiers = List(28) { SpeedTier(if (it % 3 == 0) "Mega Charizard Y Extra Long $it" else "Garchomp $it", 200 - it, 400 - 2 * it, mine = it < 6, scarf = it % 4 == 0) },
        source = "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles", calcNote = "Hits use each threat's most used set and spread, at level 50.",
        theirs = TheirHits(List(6) { "Necrozma-Dusk-Mane $it" }, List(8) { t -> "Kommo-o-Totem-Long $t" to List(6) { "Extremely Long Move Name 45–54% · 43.8% 2HKO · charges first" } }),
    )

    private fun content(full: Boolean, withCheat: Boolean = true, player: String = "") = SheetContent(
        teamName = "A Very Long Team Name That Will Certainly Need More Than One Line To Fit On The Page At Twenty Points",
        regulation = "Reg M-D", format = "Doubles", date = "15 Dec 2026", player = player, full = full,
        members = List(6) { member(it, full) }, cheat = if (withCheat) cheat else null,
    )

    private fun SheetPage.has(text: String) = lines.any { it.text == text }

    private fun assertInside(page: SheetPage) {
        for (l in page.lines) {
            val w = measure(l.text, l.style)
            assertTrue("left: $l", l.x >= s.M - eps)
            assertTrue("right: $l (${l.x + w})", l.x + w <= s.W - s.M + eps)
            assertTrue("top: $l", l.y >= s.M - eps)
            assertTrue("bottom: $l", l.y + l.style.lineHeight <= s.H - s.M + eps)
        }
        for (r in page.rects) assertTrue("rect: $r", r.x >= s.M - eps && r.y >= s.M - eps && r.right <= s.W - s.M + eps && r.bottom <= s.H - s.M + eps)
        // No two lines of text over each other.
        for (i in page.lines.indices) for (j in i + 1 until page.lines.size) {
            val (a, b) = page.lines[i] to page.lines[j]
            val apart = a.x + measure(a.text, a.style) <= b.x + eps || b.x + measure(b.text, b.style) <= a.x + eps || a.y + a.style.lineHeight <= b.y + eps || b.y + b.style.lineHeight <= a.y + eps
            assertTrue("$a over $b", apart || a.style == SheetText.StatName || a.style == SheetText.StatValue) // three-figure stats at 0.62 em still fit, their names just touch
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
        for (full in listOf(false, true)) {
            val page = teamPageLayout(content(full), measure)
            val frames = page.rects.filter { it.kind == RectKind.FRAME }
            assertEquals(6, frames.size)
            val gridTop = frames.minOf { it.y }
            for (l in page.lines.filter { it.y >= gridTop && it.style != SheetText.Footer }) {
                assertTrue("outside every block: $l", frames.any { f -> l.x >= f.x && l.x + measure(l.text, l.style) <= f.right + eps && l.y >= f.y && l.y + l.style.lineHeight <= f.bottom + eps })
            }
        }
    }

    @Test fun theCheatPagesNeverDropARow() {
        val pages = sheetPages(content(full = false), measure)
        val lines = pages.drop(1).flatMap { it.lines }
        // Every hit of all six Pokémon, and every speed, whatever the page it lands on.
        assertEquals(36, lines.count { it.style == SheetText.Cell && it.text.take(2) in listOf("✓ ", "= ", "▲ ") })
        for (t in cheat.tiers) assertEquals(1, lines.count { it.text == "${t.speed}" && (it.style == SheetText.TierSemi) == t.mine && it.style != SheetText.Cell })
        assertEquals(3, lines.count { it.text in listOf("Lead", "Or lead", "Back") })
        // The table's head stands on top of every part of it.
        pages.forEachIndexed { i, p -> assertTrue(p.lines.any { "Page ${i + 1} of ${pages.size}" in it.text }) }
        if (pages.size > 2) assertTrue(pages[2].has("Cheat sheet, continued"))
    }

    @Test fun theirHitsAndTheTailwindSpeedsAreAllThere() {
        val pages = sheetPages(content(full = false), measure)
        val lines = pages.drop(1).flatMap { it.lines }
        assertTrue(lines.any { it.text == "Their best hit on yours" })
        for (t in 0 until 8) assertTrue(lines.any { it.text.startsWith("Kommo-o-Totem-Long $t") })
        assertEquals(48, lines.count { it.style == SheetText.Cell && it.text.endsWith("first") })
        for (t in cheat.tiers) assertTrue(lines.any { it.text == "${t.tailwind}" })
        // Without usage there are no foes: no page for them.
        val without = sheetPages(content(full = false).copy(cheat = cheat.copy(theirs = null)), measure)
        assertTrue(without.size < pages.size && without.none { it.has("Their best hit on yours") })
    }

    @Test fun aLongCheatSheetFlowsOntoAThirdPage() {
        val long = cheat.copy(tiers = List(240) { SpeedTier("Mon $it", 300 - it, 600 - 2 * it, mine = it < 6, scarf = false) })
        val pages = sheetPages(content(full = false).copy(cheat = long), measure)
        assertTrue(pages.size >= 3)
        pages.forEach(::assertInside)
        assertEquals(240, pages.drop(1).flatMap { it.lines }.count { it.text.startsWith("Mon ") })
        assertTrue(pages[2].has("Cheat sheet, continued"))
    }

    @Test fun openSheetLeavesOutNatureSpAndStats() {
        val open = teamPageLayout(content(full = false), measure)
        val full = teamPageLayout(content(full = true), measure)
        for (t in listOf("Nature", "SP", "HP", "Spe", "169")) { assertFalse(t, open.has(t)); assertTrue(t, full.has(t)) }
        assertTrue(listOf("Item", "Ability").all { open.has(it) })
        assertTrue(open.has("Doubles · Regulation M-D · Open sheet"))
        assertTrue(full.has("Doubles · Regulation M-D · Full sheet"))
    }

    private val short = SheetContent(
        "Sun", "Reg M-D", "Doubles", "15 Dec 2026", "Player One", full = true,
        members = listOf(SheetMember("Garchomp", "Choice Scarf", "Rough Skin", listOf("Earthquake", "Dragon Claw", "Protect", "Rock Slide"), "Jolly", "32 Atk 32 Spe", Stats(183, 182, 115, 90, 105, 169))),
        cheat = CheatPage(emptyList(), BestHits(listOf("Garchomp"), List(6) { "Threat $it" to listOf(BestHit(GridTone.GOOD, "Earthquake 45–54%")) }), List(10) { SpeedTier("Mon $it", 100 - it, 200 - 2 * it, it == 0, false) }, null, "Note."),
    )

    @Test fun shortTeamKeepsEveryMoveAndTheCheatPageEveryRow() {
        val pages = sheetPages(short, measure)
        assertEquals(2, pages.size)
        pages.forEach(::assertInside)
        assertTrue(listOf("1. Earthquake", "2. Dragon Claw", "3. Protect", "4. Rock Slide", "Player One", "Sun", "15 Dec 2026").all { pages[0].has(it) })
        assertTrue((0 until 10).all { pages[1].has("Mon $it") })
        assertTrue((0 until 6).all { pages[1].has("Threat $it") })
        assertTrue(pages[1].lines.any { it.text.contains("No meta data loaded") })
        assertFalse("no plan, no heading", pages[1].has("Game plan"))
        assertTrue("the rest is for notes", pages[1].has("Notes") && pages[1].rects.any { it.kind == RectKind.FRAME && it.h > 200f })
    }

    @Test fun everyPageNamesTheAppAndKeepsTheLegalLine() {
        for (p in sheetPages(content(full = true), measure)) {
            val foot = p.lines.filter { it.style == SheetText.Footer }.joinToString(" ") { it.text }
            assertTrue(foot, SheetSpec.FOOTER in foot && shortDisclaimer(AppIdentity.APP_NAME) in foot)
        }
    }

    @Test fun noCheatPageMeansOnePageWithALineForTheName() {
        val pages = sheetPages(content(full = false, withCheat = false), measure)
        assertEquals(1, pages.size)
        assertTrue(pages[0].lines.any { "Page 1 of 1" in it.text })
        // The three lines to write on, the first one empty: a name is only there when it was typed.
        assertEquals(3, pages[0].rects.count { it.kind == RectKind.RULE && it.h == 1f && it.w < 220f })
        assertEquals(2, pages[0].lines.count { it.style == SheetText.Field })
    }
}
