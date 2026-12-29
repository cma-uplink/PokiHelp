package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.assertPageHolds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /** The usage list: the first moved up, the second down, the third is new, the rest stood still. */
    private fun list(live: Boolean, n: Int = 14) = List(n) { i ->
        val kind = listOf(Mover.RISING, Mover.FALLING, Mover.NEW).getOrNull(i)
        val r = row(i, kind ?: Mover.RISING, listOf(0.031, -0.024).getOrElse(i) { 0.0 }, live)
        r.copy(mover = r.mover.takeIf { !live && kind != null }, arrow = kind?.takeIf { live }?.let { RankArrow(it, listOf(6, 2).getOrElse(i) { 0 }) })
    }
    private val liveState = LiveMoverState("2026-12-15", "2026-12-22", sections(live = true))
    private fun live(n: Int = 14) = liveMetaWeek(liveState, list(true, n), doubles = true)!!

    @Test fun thePictureHoldsTheFirstTenOfTheList() {
        assertEquals(list(true).take(WEEK_ROWS).map { it.name }, live().entries.map { it.name })
        assertEquals((1..WEEK_ROWS).toList(), live().entries.map { it.rank })
        assertEquals(3, live(3).entries.size)
    }

    @Test fun nothingMovedIsNoPicture() {
        assertNull(liveMetaWeek(LiveMoverState("2026-12-15", "2026-12-22", MoverSections(emptyList(), emptyList(), emptyList())), list(true), doubles = true))
        assertNull(liveMetaWeek(liveState, emptyList(), doubles = true))
    }

    @Test fun liveRowsShowRanksAndPlacesNeverAShare() {
        val week = live()
        assertTrue(week.entries.all { it.share == null })
        assertEquals(listOf("6", "2", "New", null), week.entries.take(4).map { it.change })
        val l = metaWeekLayout(week, dark = false, adv)
        assertTrue(l.lines.none { "%" in it.text })
    }

    @Test fun liveSourceIsTheCreditWordForWordAndTheSiteName() {
        val week = live()
        assertEquals(listOf(BATTLE_DATA_CREDIT, "championsbattledata.com · updated 22 Dec 2026"), week.source)
        assertEquals("Battle data provided by Pokémon Champions Battle Data", week.source[0])
        assertEquals("Doubles · 15 Dec – 22 Dec 2026", week.sub)
        assertTrue(week.live)
    }

    @Test fun smogonShowsSharesAndNamesItsMonth() {
        val week = smogonMetaWeek(sections(live = false), list(false), "Smogon", format, doubles = true)!!
        assertEquals(10.0, week.entries[0].share!!, 1e-9)
        assertEquals(listOf("+3.1", "\u22122.4", "New", null), week.entries.take(4).map { it.change })
        assertEquals(listOf("Smogon · M-D · Nov 2026", LADDER_NOTE), week.source)
        assertEquals("Doubles · Oct – Nov 2026", week.sub)
        assertEquals(META_MONTH_TITLE, week.title) // Smogon's numbers are monthly
        assertFalse(week.live)
    }

    @Test fun rangesSayTheYearOnceUnlessItChanges() {
        assertEquals("15 Dec – 22 Dec 2026", weekRange("15 Dec 2026", "22 Dec 2026"))
        assertEquals("28 Dec 2026 – 4 Jan 2027", weekRange("28 Dec 2026", "4 Jan 2027"))
    }

    @Test fun metaWeekFollowsWhatTheTabShows() {
        val shown = ShownUsage(format.copy(rankOnly = true, pokemon = list(true).map { it.mon }), live = true, updated = "2026-12-22")
        val state = buildMetaState(data, null, null, true, shown).copy(liveMovers = liveState)
        assertTrue(metaWeekOf(state)!!.live)
        assertNull(metaWeekOf(state.copy(liveMovers = null))) // no Smogon file: nothing to share
    }

    @Test fun layoutKeepsEveryLineOnThePageAndOnOneLine() {
        val smogon = smogonMetaWeek(sections(live = false), list(false), "Smogon", format, doubles = true)!!
        for (week in listOf(live(), smogon)) {
            val l = metaWeekLayout(week, dark = false, adv)
            assertEquals(WEEK_ROWS, l.rows.size)
            assertEquals(WEEK_ROWS, l.ops.filterIsInstance<CardOp.Sprite>().size)
            assertPageHolds(l, adv)
            for (i in l.rows.indices) for (j in i + 1 until l.rows.size) assertFalse(l.rows[i].overlaps(l.rows[j]))
            // A source line may wrap in a wide font, but no word of it is cut.
            val text = l.lines.joinToString(" ") { it.text }
            assertTrue(text, week.source.all { it in text })
        }
    }

    @Test fun aShareIsWrittenAsItIsInTheList() {
        val first = list(false).first().let { r -> r.copy(mon = r.mon.copy(usage = 0.414)) }
        val l = metaWeekLayout(smogonMetaWeek(sections(live = false), listOf(first) + list(false).drop(1), "Smogon", format, doubles = true)!!, dark = false, adv)
        assertTrue(l.lines.map { it.text }.toString(), l.lines.any { it.text == "41.4%" })
    }

    /** Two source lines make a taller foot: the tenth row still ends above its line. */
    @Test fun theLastRowEndsAboveTheFoot() {
        for (week in listOf(live(), smogonMetaWeek(sections(live = false), list(false), "Smogon", format, doubles = true)!!)) {
            assertEquals(2, week.source.size)
            val l = metaWeekLayout(week, dark = false, adv)
            val foot = CardSpec.HEIGHT - CardSpec.EDGE - CardPen(false, adv).footerHeight(week.source)
            assertTrue("${l.rows.last().bottom} over $foot", l.rows.last().bottom < foot)
        }
    }

    @Test fun aLongNameShrinksThenEnds() {
        val long = list(true).mapIndexed { i, r -> if (i == 0) r.copy(name = "Urshifu-Rapid-Strike-Gigantamax-Extra-Long-Name-Of-A-Form") else r }
        val l = metaWeekLayout(liveMetaWeek(liveState, long, doubles = true)!!, dark = true, adv)
        val name = l.lines.first { it.text.startsWith("Urshifu") }
        assertTrue(name.text, name.text.endsWith("…"))
        assertPageHolds(l, adv)
    }
}
