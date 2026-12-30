package app.pokihelp.feature.guide

import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.teamSetsOwnWeather
import app.pokihelp.feature.dex.abilityIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideLogicTest {
    /** A new install is offered the guide once first run is over; an update over an older install never is, and nobody twice. */
    @Test fun whoIsOfferedTheFirstLesson() {
        assertFalse(shouldOfferGuide(firstRunDone = false, seen = null, upgrade = false))
        assertTrue(shouldOfferGuide(firstRunDone = true, seen = null, upgrade = false))
        assertFalse(shouldOfferGuide(firstRunDone = true, seen = null, upgrade = true))
        assertFalse(shouldOfferGuide(firstRunDone = true, seen = true, upgrade = false))
        assertFalse(shouldOfferGuide(firstRunDone = true, seen = true, upgrade = true))
    }

    @Test fun theLessonsAndTheirCards() {
        assertEquals(listOf("way", "build", "hand", "improve", "basics", "dex", "calc"), LESSONS.map { it.id }) // saved ids: never change them
        assertEquals(LESSON_BUILD, lessonById(LESSON_WAY)?.then)
        assertEquals("3 of 9", stepText(2, 9))
        assertEquals("Example · 5 of 26", cardCaption(lessonById(LESSON_BUILD)!!, 4))
        assertTrue("the most in depth", LESSONS.maxByOrNull { it.cards.size }?.id == LESSON_BUILD)
    }

    /** One to three short sentences, plain words, no em dash. */
    @Test fun theCardsAreShort() = LESSONS.flatMap { it.cards }.forEach { c ->
        assertTrue(c.title, c.title.length <= 26)
        assertTrue(c.body, c.body.length <= 170)
        assertTrue(c.body, Regex("[.?!](\\s|$)").findAll(c.body.replace("Sp. ", "Sp ")).count() in 1..3)
        assertFalse(c.body, '\u2014' in c.title + c.body)
    }

    @Test fun nextAndBackStayInsideTheLesson() {
        val g = GuideRunner()
        assertFalse(g.running)
        g.start(LESSON_CALC)
        assertFalse(g.back()) // the first card: back closes
        repeat(20) { g.next() }
        assertTrue(g.last)
        assertEquals(TourSpot.CalcReverse, g.card?.spot)
        assertTrue(g.back())
        assertEquals(TourSpot.CalcResult, g.card?.spot)
        g.close()
        assertNull(g.card)
        g.start("no such lesson")
        assertFalse(g.running)
    }

    /** The example is a real team: the game has every Pokémon, item, ability and move of it, and the points are within the rules. */
    @Test fun theExampleIsLegal() {
        val d: GameData = MetaBrainFixture.brain.data
        GuideExample.sets.forEach { s ->
            val species = d.speciesById.getValue(s.speciesId!!)
            assertEquals(s.speciesId, "legal", species.status)
            assertTrue("${s.speciesId}: ${s.ability}", s.ability in abilityIds(species.abilities))
            assertTrue("${s.speciesId}: ${s.item}", d.itemsById[s.item] != null && s.item !in d.notInChampionsItems)
            assertEquals(4, s.moves.toSet().size)
            s.moves.forEach { m -> assertTrue("${s.speciesId}: $m", m in species.learnset && m in d.movesById) }
            assertTrue("${s.speciesId}: ${s.sp.total}", s.sp.total <= d.rules.maxSpTotal)
            assertTrue(listOf(s.sp.hp, s.sp.atk, s.sp.def, s.sp.spa, s.sp.spd, s.sp.spe).all { it <= d.rules.maxSpPerStat })
        }
        assertEquals(6, GuideExample.six.mapNotNull { it.item }.toSet().size) // no item twice
    }

    /** The guide shows only what the app itself would suggest today: nobody without the weather it is made for, no weak Pokémon without its Mega. */
    @Test fun theExampleTeamsMakeSense() {
        val b = MetaBrainFixture.brain
        for (t in GuideExample.teams) {
            val ms = b.membersOf(t)
            for (m in ms) {
                assertTrue("${m.name} without its weather", m.ownWeather == null || teamSetsOwnWeather(m, ms))
                assertFalse("${m.name} without its Mega", !m.isMega && m.species.baseStats.total < 500 && b.megaOnly(m.id))
            }
            assertEquals("no item twice", ms.mapNotNull { it.slot.item }.size, ms.mapNotNullTo(HashSet()) { it.slot.item }.size)
        }
    }

    /** What the basics say about the example's sets is on them. */
    @Test fun theMovesACardNamesAreThere() {
        fun moves(p: GuidePage) = GuideExample.six[GuideExample.slotOf(p)!!].moves
        assertTrue("rockslide" in moves(GuidePage.SLOT_GARCHOMP) && "earthquake" in moves(GuidePage.SLOT_GARCHOMP))
        assertTrue("fakeout" in moves(GuidePage.SLOT_INCINEROAR))
        assertTrue("protect" in moves(GuidePage.SLOT_MILOTIC))
        assertEquals("focussash", GuideExample.six[GuideExample.slotOf(GuidePage.SLOT_WHIMSICOTT)!!].item)
    }

    // A 360 x 800 phone, 24 px status bar and 48 px nav bar; a 336 x 200 card.
    private val phone = CardRoom(360, 800, safeTop = 24, safeBottom = 752, gap = 16, margin = 12, inset = 20)
    private fun place(vararg hole: Int, room: CardRoom = phone, w: Int = 336, h: Int = 200) = placeCard(hole.toList().ifEmpty { null }, room, w, h)

    @Test fun noTargetCentresTheCard() {
        val p = place()
        assertEquals(CardSide.CENTRED, p.side)
        assertEquals(24 + (728 - 200) / 2, p.cardY)
        assertNull(p.pointer)
        assertNull(p.hole)
    }

    @Test fun underTheTargetElseOverIt() {
        val high = place(20, 100, 180, 148)
        assertEquals(CardSide.BELOW to 164, high.side to high.cardY)
        assertEquals(100, high.pointer)
        val tab = place(144, 690, 216, 752)
        assertEquals(CardSide.ABOVE to 690 - 16 - 200, tab.side to tab.cardY)
        assertEquals(180, tab.pointer)
    }

    @Test fun thePointerStaysOnTheCard() = assertEquals(12 + 336 - 20, place(330, 690, 360, 752).pointer)

    /** Too tall for the card on either side: the lit part is cut short, so the card never stands on it. */
    @Test fun theCardNeverCoversWhatIsLit() {
        for (top in 0..600 step 40) for (height in 40..700 step 60) for (cardH in listOf(160, 220, 320)) {
            val p = place(10, top, 350, minOf(800, top + height), h = cardH)
            val (_, litTop, _, litBottom) = p.hole!!
            if (litBottom > litTop) assertTrue("$top+$height card $cardH: $p", if (p.side == CardSide.BELOW) p.cardY >= litBottom else p.cardY + cardH <= litTop)
            assertTrue("$p", p.cardY >= 24 && p.cardY + cardH <= 752)
        }
    }

    /** On its side a phone has no room over or under a target: the card stands beside it, on the side with more room. */
    @Test fun besideTheTargetOnALowWindow() {
        val low = CardRoom(800, 360, safeTop = 0, safeBottom = 360, gap = 16, margin = 12, inset = 20)
        val rail = listOf(0, 200, 80, 256)
        assertEquals(360, besideWidth(rail, low, low = true, least = 280, most = 360))
        assertNull(besideWidth(rail, low, low = false, least = 280, most = 360))
        assertNull(besideWidth(listOf(200, 0, 600, 300), low, low = true, least = 280, most = 360))
        val p = placeCard(rail, low, 360, 200, beside = true)
        assertEquals(CardSide.RIGHT to 96, p.side to p.cardX)
        assertEquals(228, p.pointer)
        val bell = placeCard(listOf(740, 4, 788, 52), low, 360, 200, beside = true)
        assertEquals(CardSide.LEFT to 740 - 16 - 360, bell.side to bell.cardX)
    }

    @Test fun aWideTargetOnALowWindowKeepsItsNamesLit() {
        val low = CardRoom(800, 360, safeTop = 0, safeBottom = 360, gap = 16, margin = 12, inset = 20, aside = 160)
        val p = placeCard(listOf(16, 60, 784, 340), low, 410, 150)
        assertEquals(CardSide.RIGHT to 378, p.side to p.cardX)
        assertEquals(listOf(16, 60, 362, 340), p.hole)
        // Too little would stay lit beside the card: over or under it again.
        assertEquals(CardSide.BELOW, placeCard(listOf(300, 60, 784, 340), low, 410, 150).side)
    }
}
