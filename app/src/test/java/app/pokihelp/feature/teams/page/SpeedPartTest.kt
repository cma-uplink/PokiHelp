package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Speeds worked out by hand: (base + SP + 20), then ×1.1 or ×0.9 for the nature, rounded down.
 * Garchomp Jolly 32 (base 102): 154 × 1.1 = 169. Basculegion Adamant 32 (78): 130. Venusaur Modest 32 (80): 132.
 * Sneasler Jolly 32 (120): 172 × 1.1 = 189. Torkoal Quiet 0 (20): 40 × 0.9 = 36. Snorlax Hardy 0 (30): 50, with its Scarf 75.
 */
class SpeedPartTest {
    private val data = RealData.data
    private fun slot(id: String, ability: String?, nature: Nature, spe: Int = 32, item: String? = null) =
        TeamSlot(id, ability, item, nature, Stats(0, 0, 0, 0, 0, spe), listOf("protect", null, null, null))
    private val garchomp = slot("garchomp", "roughskin", Nature.JOLLY)
    private val basculegion = slot("basculegion", "swiftswim", Nature.ADAMANT)
    private val venusaur = slot("venusaur", "chlorophyll", Nature.MODEST)
    private val torkoal = slot("torkoal", "drought", Nature.QUIET, 0)

    private fun part(mine: List<TeamSlot>, foes: List<TeamSlot>) =
        speedPart(AnalysisInput(data, emptySet(), teamOf(*mine.toTypedArray()).slots, true, null, Foes.Team("Rival", foes)))
    private fun order(p: SpeedPart, s: SpeedSwitches = SpeedSwitches()) = speedOrder(p.lines, s).map { it.line.species.id to it.speed }

    private val six = part(listOf(garchomp, torkoal, snorlaxSlot), listOf(basculegion, venusaur))

    @Test fun oneListByRealSpeedWithAHeldScarf() =
        assertEquals(listOf("garchomp" to 169, "venusaur" to 132, "basculegion" to 130, "snorlax" to 75, "torkoal" to 36), order(six))

    @Test fun trickRoomTurnsTheListRound() =
        assertEquals(listOf("torkoal", "snorlax", "basculegion", "venusaur", "garchomp"), order(six, SpeedSwitches(trickRoom = true)).map { it.first })

    @Test fun tailwindIsPerSide() {
        assertEquals(listOf("venusaur" to 264, "basculegion" to 260, "garchomp" to 169), order(six, SpeedSwitches(foeTailwind = true)).take(3))
        assertEquals(listOf("garchomp" to 338, "snorlax" to 150, "venusaur" to 132), order(six, SpeedSwitches(myTailwind = true)).take(3))
    }

    @Test fun weatherDoublesOnlyTheAbilityItFeeds() {
        assertEquals(listOf("basculegion" to 260, "garchomp" to 169, "venusaur" to 132), order(six, SpeedSwitches(weather = Weather.RAIN)).take(3))
        assertEquals("venusaur" to 264, order(six, SpeedSwitches(weather = Weather.SUN)).first())
        val row = speedOrder(six.lines, SpeedSwitches(weather = Weather.RAIN)).first()
        assertEquals(listOf("Adamant", "32 SP", "Swift Swim"), row.details)
        val unset = part(listOf(venusaur.copy(ability = null)), emptyList()) // no ability picked: nothing to double
        assertEquals(listOf("venusaur" to 132), order(unset, SpeedSwitches(weather = Weather.SUN)))
    }

    @Test fun scarfAsksWhatIfPerSideAndAMegaKeepsItsStone() {
        // 169 × 1.5 = 253.5, half rounds down; 130 × 1.5 = 195. Snorlax already holds one: still 75.
        assertEquals(listOf("garchomp" to 253, "venusaur" to 132, "basculegion" to 130, "snorlax" to 75), order(six, SpeedSwitches(myScarf = true)).take(4))
        assertEquals(195, order(six, SpeedSwitches(foeScarf = true)).toMap()["basculegion"])
        val swampert = data.speciesById.getValue("swampertmega")
        val mega = part(listOf(TeamSlot("swampert", "torrent", swampert.megaItem, Nature.ADAMANT, Stats(0, 0, 0, 0, 0, 32))), emptyList())
        assertEquals(listOf("swampertmega" to 122), order(mega, SpeedSwitches(myScarf = true))) // base 70, the Mega's
        assertEquals(listOf("swampertmega" to 244), order(mega, SpeedSwitches(weather = Weather.RAIN))) // and its Swift Swim
        assertEquals(122, mega.members.single().stats.spe)
    }

    @Test fun equalSpeedIsATieYoursFirst() {
        val p = part(listOf(garchomp), listOf(garchomp, basculegion))
        val rows = speedOrder(p.lines, SpeedSwitches())
        assertEquals(listOf(0, null, null), rows.map { it.line.slot })
        assertEquals(listOf("garchomp"), rows[0].tiedWith.map { it.id })
        assertTrue(rows[2].tiedWith.isEmpty())
        assertEquals("Garchomp, yours, Speed 169, Jolly, 32 SP. Speed tie with Garchomp", speedRowSpoken(rows[0]))
        assertEquals("Moves before 1 of 2 foes, ties with 1.", movesBeforeText(rows, 0, false))
    }

    @Test fun movesBeforeFollowsTrickRoom() {
        fun text(slot: Int, s: SpeedSwitches) = movesBeforeText(speedOrder(six.lines, s), slot, s.trickRoom)
        assertEquals("Moves before 2 of 2 foes.", text(0, SpeedSwitches()))
        assertEquals("Moves before 0 of 2 foes.", text(0, SpeedSwitches(trickRoom = true)))
        assertEquals("Moves before 2 of 2 foes.", text(1, SpeedSwitches(trickRoom = true)))
        assertNull(movesBeforeText(speedOrder(part(listOf(garchomp), emptyList()).lines, SpeedSwitches()), 0, false))
    }

    @Test fun unburdenSaysTheSpeedItHasOnceItsItemIsGone() {
        val p = part(listOf(slot("sneasler", "unburden", Nature.JOLLY, item = "whiteherb")), emptyList())
        val row = speedOrder(p.lines, SpeedSwitches()).single()
        assertEquals(189, row.speed)
        assertEquals("378 with Unburden", row.details.last())
    }

    @Test fun aTopFoeWithNoNumbersIsMarked() {
        val p = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Top(listOf("sneasler"))))
        assertEquals("typical set", speedOrder(p.lines, SpeedSwitches()).first { it.line.slot == null }.details.last())
    }

    @Test fun theSummaryNamesWhatIsOn() {
        assertNull(SpeedSwitches().summary())
        assertEquals("Trick Room, Rain, your Tailwind, foe Choice Scarf", SpeedSwitches(myTailwind = true, foeScarf = true, trickRoom = true, weather = Weather.RAIN).summary())
    }

    @Test fun surgeSurferDoublesInElectricTerrain() {
        val raichu = part(listOf(slot("raichualola", "surgesurfer", Nature.JOLLY)), emptyList()) // (110 + 32 + 20) × 1.1 = 178
        assertEquals(listOf("raichualola" to 178), order(raichu))
        val rows = speedOrder(raichu.lines, SpeedSwitches(terrain = Terrain.ELECTRIC))
        assertEquals(356, rows.single().speed)
        assertEquals("Surge Surfer", rows.single().details.last())
    }

    @Test fun rillaboomStartsGrassyTerrainAndMarksGrassyGlide() {
        val rilla = TeamSlot("rillaboom", "grassysurge", null, Nature.ADAMANT, Stats(0, 0, 0, 0, 0, 8), listOf("grassyglide", "woodhammer", "fakeout", "protect"))
        val p = part(listOf(rilla, garchomp), emptyList())
        assertEquals(Terrain.GRASSY, p.turnOne.terrain)
        assertEquals("Turn 1: Rillaboom sets Grassy Terrain", p.turnOne.line)
        assertEquals("Grassy Terrain", SpeedSwitches().summary(p.turnOne))
        assertTrue("Grassy Glide moves first" in speedOrder(p.lines, SpeedSwitches(), p.turnOne).first { it.line.species.id == "rillaboom" }.details)
        val off = SpeedSwitches(terrain = Terrain.NONE) // one tap turns it off
        assertNull(off.summary(p.turnOne))
        assertTrue(speedOrder(p.lines, off, p.turnOne).none { "Grassy Glide moves first" in it.details })
    }

    @Test fun whenBothSidesSetWeatherTheSlowerSettersStays() {
        // Torkoal 36 (Drought) against Pelipper, Modest 0 SP: 65 + 20 = 85 (Drizzle). Torkoal's Sun comes up last.
        val p = part(listOf(torkoal), listOf(slot("pelipper", "drizzle", Nature.MODEST, 0)))
        assertEquals(Weather.SUN, p.turnOne.weather)
        assertEquals("Turn 1: Torkoal sets Sun", p.turnOne.line)
        assertEquals(listOf("Torkoal and Pelipper both set weather: Torkoal is the slowest setter, so Sun stays."), p.turnOne.notes)
        val top = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Top(listOf("pelipper"))))
        assertEquals(TurnOne.NONE, top.turnOne) // a top list is not who leads
    }

    @Test fun speedRowWhoSaysYoursOrFoe() {
        val p = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Top(listOf("sneasler"))))
        val rows = speedOrder(p.lines, SpeedSwitches(), p.turnOne)
        val mine = rows.first { it.line.slot != null }
        val foe = rows.first { it.line.species.id == "sneasler" }
        assertTrue(speedRowWho(mine).startsWith("Yours"))
        assertTrue(speedRowWho(foe).startsWith("Foe"))
        assertEquals("Foe", speedRowWho(mine.copy(line = mine.line.copy(slot = null), details = emptyList())))
    }
}
