package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.domain.displayName
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frame 51: mover rows fit 360dp at 1.3x text, and the top riser is the hero, never repeated in the list. */
class MoverRowsTest {
    private val data = RealData.data
    private val roboto = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/Roboto-Regular.ttf"))
    private val frc = FontRenderContext(null, true, true)

    /** Roboto Regular is the only weight AWT draws; SemiBold is at most 5.2% wider, so 6% is added (as UsageRowFitTest does). */
    private fun dp(text: String, scale: Float) = roboto.deriveFont(14f * scale).getStringBounds(text, frc).width.toFloat() * 1.06f

    @Test fun moverRowFitPerScreen() {
        assertEquals(MoverRowFit(MoverLayout.COLUMNS, true), moverRowFit(355f, 1f, showRank = false))   // 411dp, in a card
        assertEquals(MoverRowFit(MoverLayout.COLUMNS, false), moverRowFit(304f, 1f, showRank = false))  // 360dp
        assertEquals(MoverRowFit(MoverLayout.COLUMNS, false), moverRowFit(355f, 1.3f, showRank = false))
        assertEquals(MoverRowFit(MoverLayout.END, false), moverRowFit(304f, 1.3f, showRank = false))
        assertEquals(MoverRowFit(MoverLayout.UNDER, false), moverRowFit(284f, 1.5f, showRank = false))
        assertEquals(MoverRowFit(MoverLayout.END, false), moverRowFit(304f, 1f, showRank = true))
    }

    @Test fun everyNameWordFitsTheMoverRow() {
        val words = RealData.data.species.flatMap { nameWords(glueShortTail(displayName(it))) }.distinct()
        for (rank in listOf(false, true)) for ((content, scale) in listOf(355f to 1f, 304f to 1f, 355f to 1.3f, 304f to 1.3f, 284f to 1.5f, 304f to 2f)) {
            val room = moverNameRoom(content, scale, rank)
            for (w in words) assertTrue("$w is ${dp(w, scale)}dp of ${room}dp at $content x$scale rank=$rank", dp(w, scale) <= room)
        }
    }

    private val f = format(
        mon("garchomp", 1, 0.40, 0.30), mon("incineroar", 2, 0.30, 0.25), mon("rillaboom", 3, 0.20, 0.17), mon("sneasler", 4, 0.10, 0.15),
    )
    private val sections get() = moverSections(usageRows(f, data), f)

    @Test fun heroIsTheTopRiserTakenFromTheList() {
        val m = sections
        assertTrue(m.rising.size >= 3)
        val h = heroOf(m)!!
        assertEquals(m.rising.first().id, h.row.id)
        assertEquals(m.rising.drop(1).map { it.id }, h.rest.rising.map { it.id })
        assertEquals(m.falling, h.rest.falling)
    }

    @Test fun noRiserNoHero() = assertNull(heroOf(MoverSections(emptyList(), sections.falling, emptyList())))

    private fun liveRow(rank: Int, places: Double): UsageRow {
        val m = mon("garchomp", rank, 0.0, null)
        return UsageRow(m, data.speciesById.getValue("garchomp"), "Garchomp", MoverRow(m, Mover.RISING, places, places = true), rankOnly = true)
    }

    @Test fun liveHeroLineSaysPlaces() {
        assertEquals("#4 · ▲ 6 places", liveHeroLine(liveRow(rank = 4, places = 6.0)))
        assertEquals("#9 · ▲ 1 place", liveHeroLine(liveRow(rank = 9, places = 1.0)))
    }

    @Test fun heroLineOnlyWhenItFits() {
        assertTrue(heroSparkFits(349f, 1f))   // 411dp: 379 less 18 + 12 padding
        assertFalse(heroSparkFits(298f, 1f))  // 360dp
        assertFalse(heroSparkFits(349f, 1.3f))
    }

    // Gate finding: a fixed 56 sp column cut "▲ +5.8" to "▲ +5." at 360 dp x 1.3; it is a minimum now.
    @Test fun theChangeColumnGrowsToItsText() {
        val src = File("src/main/java/app/pokihelp/feature/meta/MoverRows.kt").readText()
        assertTrue("Row(Modifier.widthIn(min = with(density) { 56.sp.toDp() })" in src)
        assertFalse("Row(Modifier.width(with(density) { 56.sp.toDp() })" in src)
    }
}
