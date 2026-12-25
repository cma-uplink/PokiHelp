package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.SharePreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaWeekCardTest {
    private val data = RealData.data
    private val ids = data.species.filter { !it.isMega }.map { it.id }

    /** The pixel face is monospace at 7/11 em, as in the team card's tests. */
    private val adv: CardMeasure = { t, style -> t.length * style.px * 7f / 11 }

    private fun row(i: Int, kind: Mover, delta: Double, live: Boolean, rank: Int = i + 1, id: String = ids[i]): UsageRow {
        val sp = data.speciesById.getValue(id)
        val mon = UsageMon(id, rank, if (live) 0.0 else 0.10 + i / 100.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
        return UsageRow(mon, sp, displayName(sp), MoverRow(mon, kind, delta, places = live), rankOnly = live)
    }

    private fun sections(live: Boolean, rising: Int = 8, falling: Int = 7, new: Int = 6) = MoverSections(
        List(rising) { row(it, Mover.RISING, if (live) 9.0 - it else 0.05 - it / 1000.0, live) },
        List(falling) { row(20 + it, Mover.FALLING, if (live) -(6.0 - it) else -0.03, live) },
        List(new) { row(40 + it, Mover.NEW, 0.0, live, rank = 30 + it) },
    )

    private val format = UsageFormat("gen9championsvgc2026regmd", "Reg M-D", "2026-11", 1630, 1000, listOf("2026-10", "2026-11"), pokemon = emptyList())

    @Test fun sectionsKeepTheTopFiveFiveAndThreeInOrder() {
        val week = weekSections(sections(live = true), live = true)
        assertEquals(listOf(WEEK_RISING, WEEK_FALLING, WEEK_NEW), week.map { it.title })
        assertEquals(listOf(5, 5, 3), week.map { it.entries.size })
        assertEquals(sections(live = true).rising.take(5).map { it.name }, week[0].entries.map { it.name })
    }

    @Test fun emptySectionsAreLeftOut() {
        val week = weekSections(sections(live = true, falling = 0, new = 0), live = true)
        assertEquals(listOf(WEEK_RISING), week.map { it.title })
        assertNull(liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", MoverSections(emptyList(), emptyList(), emptyList())), doubles = true))
    }

    @Test fun liveRowsShowRanksAndPlacesNeverAShare() {
        val week = liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", sections(live = true)), doubles = true)!!
        for (e in week.entries) {
            assertFalse(e.value, "%" in e.value)
            assertFalse(e.change, "%" in e.change)
            assertTrue(e.value, e.value.startsWith("#"))
        }
        assertEquals("▲ 9", week.sections[0].entries[0].change)
        assertEquals("▼ 6", week.sections[1].entries[0].change)
        assertEquals("New", week.sections[2].entries[0].change)
        assertEquals("#31", week.sections[2].entries[1].value)
    }

    @Test fun liveSourceIsTheCreditWordForWordAndTheSiteName() {
        val week = liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", sections(live = true)), doubles = true)!!
        assertEquals(listOf(BATTLE_DATA_CREDIT, "championsbattledata.com · updated 22 Dec 2026"), week.source)
        assertEquals("Battle data provided by Pokémon Champions Battle Data", week.source[0])
        assertEquals("Doubles · 15 Dec – 22 Dec 2026", week.sub)
        assertTrue(week.live)
    }

    @Test fun smogonShowsSharesAndNamesItsMonth() {
        val week = smogonMetaWeek(sections(live = false), "Smogon", format, doubles = true)!!
        assertEquals("10.0%", week.sections[0].entries[0].value)
        assertEquals("▲ +5.0", week.sections[0].entries[0].change)
        assertEquals("▼ \u22123.0", week.sections[1].entries[0].change)
        assertEquals(listOf("Smogon · M-D · Nov 2026", LADDER_NOTE), week.source)
        assertEquals("Doubles · Oct – Nov 2026", week.sub)
        assertFalse(week.live)
    }

    @Test fun rangesSayTheYearOnceUnlessItChanges() {
        assertEquals("15 Dec – 22 Dec 2026", weekRange("15 Dec 2026", "22 Dec 2026"))
        assertEquals("28 Dec 2026 – 4 Jan 2027", weekRange("28 Dec 2026", "4 Jan 2027"))
    }

    @Test fun metaWeekFollowsWhatTheTabShows() {
        val live = LiveMoverState("2026-12-15", "2026-12-22", sections(live = true))
        val state = MetaState(true, null, null, emptyList(), sections(live = false), null, null, liveMovers = live)
        assertTrue(metaWeekOf(state)!!.live)
        assertNull(metaWeekOf(state.copy(liveMovers = null))) // no Smogon file: nothing to share
    }

    @Test fun layoutKeepsEveryLineOnTheCardAndOnOneLine() {
        val week = liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", sections(live = true)), doubles = true)!!
        val l = metaWeekLayout(week, dark = false, adv)
        assertEquals(3, l.panels.size)
        assertEquals(13, l.rows.size)
        assertEquals(13, l.ops.filterIsInstance<CardOp.Sprite>().size)
        for (t in l.lines) {
            assertTrue(t.text, t.x >= CardSpec.MARGIN && t.x + adv(t.text, t.style) <= l.width - CardSpec.MARGIN)
            assertTrue(t.text, t.y >= 0 && t.y + t.style.lineHeight <= l.height)
        }
        // Rising and Falling side by side; New alone in the middle.
        assertEquals(l.panels[0].y, l.panels[1].y)
        assertEquals((CardSpec.WIDTH - CardSpec.COLUMN) / 2, l.panels[2].x)
        for (i in l.panels.indices) for (j in i + 1 until l.panels.size) assertFalse(l.panels[i].overlaps(l.panels[j]))
        assertTrue(l.lines.any { it.text == BATTLE_DATA_CREDIT })
        assertTrue(l.lines.any { it.text == "championsbattledata.com · updated 22 Dec 2026" })
    }

    @Test fun aLongNameShrinksThenEnds() {
        val long = row(0, Mover.RISING, 3.0, live = true).let { it.copy(name = "Urshifu-Rapid-Strike-Gigantamax-Extra") }
        val week = liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", MoverSections(listOf(long), emptyList(), emptyList())), doubles = true)!!
        val l = metaWeekLayout(week, dark = true, adv)
        val name = l.lines.first { it.text.startsWith("Urshifu") }
        assertTrue(name.text, name.text.endsWith("…"))
        assertTrue(name.x + adv(name.text, name.style) <= l.rows.single().right)
    }

    /** The real layout drawn with AWT for the controller's eyes: build/art-preview/meta-week*.png. */
    @Test fun writesAPreview() {
        val preview = SharePreview()
        val real = listOf("sneasler", "incineroar", "kingambit", "garchomp", "sinistcha", "whimsicott", "archaludon", "floette", "amoonguss", "rillaboom", "farigiraf", "pelipper", "basculegion")
            .filter { it in data.speciesById }
        fun r(i: Int, kind: Mover, d: Double, live: Boolean, rank: Int) = row(0, kind, d, live, rank, real[i % real.size])
        val live = MoverSections(
            List(5) { r(it, Mover.RISING, 12.0 - 2 * it, true, 3 + it) },
            List(5) { r(5 + it, Mover.FALLING, -(8.0 - it), true, 14 + it) },
            List(3) { r(10 + it, Mover.NEW, 0.0, true, 31 + it) },
        )
        val week = liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", live), doubles = true)!!
        val l = metaWeekLayout(week, false, preview.measure)
        preview.drawPage(l, "meta-week.png")
        preview.drawPage(metaWeekLayout(week, true, preview.measure), "meta-week-dark.png")
        val smogon = MoverSections(List(5) { r(it, Mover.RISING, 0.05 - it / 100.0, false, it + 1) }, List(2) { r(5 + it, Mover.FALLING, -0.02, false, 9 + it) }, emptyList())
        val month = smogonMetaWeek(smogon, "Smogon", format, true)!!
        preview.drawPage(metaWeekLayout(month, false, preview.measure), "meta-week-smogon.png")
        assertEquals(META_MONTH_TITLE, month.title) // Smogon's numbers are monthly
        assertEquals(SHARE_THIS_MONTH, month.shareLabel)
        assertEquals(SHARE_THIS_WEEK, week.shareLabel)
        for (t in l.lines) assertTrue(t.text, t.x + preview.measure(t.text, t.style) <= l.width - CardSpec.MARGIN)
        assertNotNull(l.lines.firstOrNull { it.text == META_WEEK_TITLE })
    }
}
