package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Board: turn order by priority bracket then Speed, and each move's damage against what it hits. */
class BoardLogicTest {
    private val data = RealData.data

    private fun mon(species: String, ability: String, spe: Int = 0, nature: Nature = Nature.ADAMANT, moves: List<String> = emptyList(), move: String? = null) = BoardMon(
        Side(species, nature, Stats(0, 32, 0, 0, 0, spe), item = null, moveId = null, ability = ability), moves, move = move,
    )

    private val chomp = mon("garchomp", "roughskin", spe = 32, nature = Nature.JOLLY, moves = listOf("earthquake", "rockslide", "dragonclaw", "protect"))
    private val roar = mon("incineroar", "blaze", moves = listOf("fakeout", "flareblitz", "knockoff", "protect"))
    private val rilla = mon("rillaboom", "overgrow", moves = listOf("fakeout", "knockoff", "earthquake", "protect"))
    private val ttar = mon("tyranitar", "unnerve", moves = listOf("rockslide", "knockoff", "dragonclaw", "protect"))

    private fun order(mons: Map<Spot, BoardMon>, field: BoardField = BoardField()) = boardOrder(data, mons, field).map { it.spot }

    @Test fun fasterMovesFirstWithNoPriority() {
        val mons = mapOf(Spot.YOU_1 to roar, Spot.YOU_2 to chomp, Spot.FOE_1 to ttar, Spot.FOE_2 to rilla)
        // Garchomp (Jolly 32) > Rillaboom > Tyranitar > Incineroar (no Speed SP)
        assertEquals(listOf(Spot.YOU_2, Spot.FOE_2, Spot.FOE_1, Spot.YOU_1), order(mons))
    }

    @Test fun aPriorityBracketGoesBeforeAnySpeed() {
        val mons = mapOf(Spot.YOU_1 to roar.copy(move = "fakeout"), Spot.YOU_2 to chomp.copy(move = "earthquake"), Spot.FOE_1 to ttar.copy(move = "protect"))
        val o = boardOrder(data, mons, BoardField())
        // Protect (+4), then Fake Out (+3), then the fastest at 0.
        assertEquals(listOf(Spot.FOE_1, Spot.YOU_1, Spot.YOU_2), o.map { it.spot })
        assertEquals(listOf(4, 3, 0), o.map { it.priority })
    }

    @Test fun trickRoomReversesSpeedOnlyWithinABracket() {
        val mons = mapOf(Spot.YOU_1 to roar, Spot.YOU_2 to chomp.copy(move = "protect"), Spot.FOE_1 to ttar, Spot.FOE_2 to rilla)
        // Garchomp's Protect still goes first; the rest go slowest first.
        assertEquals(listOf(Spot.YOU_2, Spot.YOU_1, Spot.FOE_1, Spot.FOE_2), order(mons, BoardField(trickRoom = true)))
    }

    @Test fun tailwindDoublesOnlyItsOwnSide() {
        val mons = mapOf(Spot.YOU_1 to rilla, Spot.FOE_1 to chomp)
        val plain = boardOrder(data, mons, BoardField())
        assertEquals(listOf(Spot.FOE_1, Spot.YOU_1), plain.map { it.spot })
        val mine = boardOrder(data, mons, BoardField(myTailwind = true))
        assertEquals(listOf(Spot.YOU_1, Spot.FOE_1), mine.map { it.spot })
        assertEquals(plain.first { it.spot == Spot.YOU_1 }.speed * 2, mine.first { it.spot == Spot.YOU_1 }.speed)
        // The foes' Tailwind leaves your Speed alone.
        val theirs = boardOrder(data, mons, BoardField(foeTailwind = true))
        assertEquals(plain.first { it.spot == Spot.YOU_1 }.speed, theirs.first { it.spot == Spot.YOU_1 }.speed)
    }

    @Test fun equalSpeedInOneBracketIsATie() {
        val twin = chomp.copy(side = chomp.side.copy())
        val o = boardOrder(data, mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to twin, Spot.FOE_2 to roar), BoardField())
        assertEquals(listOf(Spot.FOE_1), o.first { it.spot == Spot.YOU_1 }.tiesWith)
        assertEquals(listOf(Spot.YOU_1), o.first { it.spot == Spot.FOE_1 }.tiesWith)
        assertTrue(o.first { it.spot == Spot.FOE_2 }.tiesWith.isEmpty())
        // Same Speed in different brackets is no tie.
        val split = boardOrder(data, mapOf(Spot.YOU_1 to chomp.copy(move = "protect"), Spot.FOE_1 to twin), BoardField())
        assertTrue(split.all { it.tiesWith.isEmpty() })
    }

    @Test fun speedStageAndParalysisCount() {
        val base = boardOrder(data, mapOf(Spot.YOU_1 to roar), BoardField()).single().speed
        assertEquals(base * 3 / 2, boardOrder(data, mapOf(Spot.YOU_1 to roar.copy(speStage = 1)), BoardField()).single().speed)
        val para = roar.copy(side = roar.side.copy(status = Status.PARALYSIS))
        assertEquals(base / 2, boardOrder(data, mapOf(Spot.YOU_1 to para), BoardField()).single().speed)
    }

    @Test fun pranksterRaisesAStatusMoveABracket() {
        val cott = mon("whimsicott", "prankster", moves = listOf("tailwind", "protect"), move = "tailwind")
        val o = boardOrder(data, mapOf(Spot.YOU_1 to cott, Spot.FOE_1 to chomp), BoardField())
        assertEquals(1, o.first { it.spot == Spot.YOU_1 }.priority)
        assertEquals(Spot.YOU_1, o.first().spot)
    }

    // --- Damage ---

    private fun calc(attacker: BoardMon, move: String, defender: BoardMon, field: Field) =
        damageOf(data, CalcInputs(attacker.side.copy(moveId = move), defender.side, field))

    @Test fun aSingleTargetHitMatchesTheCalc() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar, Spot.FOE_2 to ttar)
        val hits = boardHits(data, mons, BoardField(), Spot.YOU_1, "dragonclaw")
        assertEquals(listOf(Spot.FOE_1, Spot.FOE_2), hits.map { it.target })
        assertEquals(calc(chomp, "dragonclaw", roar, Field()).hits.map { it.rolls }, hits[0].damage.hits.map { it.rolls })
        assertEquals(calc(chomp, "dragonclaw", ttar, Field()).hits.map { it.rolls }, hits[1].damage.hits.map { it.rolls })
        assertTrue(hits.none { it.spread })
    }

    @Test fun aSpreadMoveTakesThreeQuartersAgainstTwoTargets() {
        val both = boardHits(data, mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar, Spot.FOE_2 to ttar), BoardField(), Spot.YOU_1, "rockslide")
        val alone = boardHits(data, mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar), BoardField(), Spot.YOU_1, "rockslide")
        assertTrue(both.all { it.spread })
        assertTrue(alone.none { it.spread })
        assertEquals(calc(chomp, "rockslide", roar, Field(spreadHitsMultiple = true)).hits.map { it.rolls }, both.first { it.target == Spot.FOE_1 }.damage.hits.map { it.rolls })
        assertEquals(calc(chomp, "rockslide", roar, Field(spreadHitsMultiple = false)).hits.map { it.rolls }, alone.single().damage.hits.map { it.rolls })
        assertTrue(both.first { it.target == Spot.FOE_1 }.damage.max < alone.single().damage.max)
    }

    @Test fun earthquakeAlsoHitsTheAllyAndCountsAsTwoTargets() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.YOU_2 to roar, Spot.FOE_1 to ttar)
        val hits = boardHits(data, mons, BoardField(), Spot.YOU_1, "earthquake")
        assertEquals(setOf(Spot.FOE_1, Spot.YOU_2), hits.map { it.target }.toSet())
        assertTrue(hits.all { it.spread })
    }

    @Test fun screensCountOnTheTargetsSideOnly() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.YOU_2 to rilla, Spot.FOE_1 to roar)
        val plain = boardHits(data, mons, BoardField(), Spot.YOU_1, "dragonclaw").single()
        val foeReflect = boardHits(data, mons, BoardField(foeReflect = true), Spot.YOU_1, "dragonclaw").single()
        val myReflect = boardHits(data, mons, BoardField(myReflect = true), Spot.YOU_1, "dragonclaw").single()
        assertTrue(foeReflect.damage.max < plain.damage.max)
        assertEquals(plain.damage.hits.map { it.rolls }, myReflect.damage.hits.map { it.rolls })
        // Earthquake into the ally goes through your own Reflect, not the foes'.
        val quake = boardHits(data, mons, BoardField(foeReflect = true), Spot.YOU_1, "earthquake").first { it.target == Spot.YOU_2 }
        val quakeMine = boardHits(data, mons, BoardField(myReflect = true), Spot.YOU_1, "earthquake").first { it.target == Spot.YOU_2 }
        assertTrue(quakeMine.damage.max < quake.damage.max)
    }

    @Test fun weatherReachesTheDamage() {
        val mons = mapOf(Spot.YOU_1 to roar, Spot.FOE_1 to chomp)
        val sun = boardHits(data, mons, BoardField(weather = Weather.SUN), Spot.YOU_1, "flareblitz").single()
        val rain = boardHits(data, mons, BoardField(weather = Weather.RAIN), Spot.YOU_1, "flareblitz").single()
        assertNotEquals(sun.damage.max, rain.damage.max)
        assertTrue(sun.damage.max > rain.damage.max)
    }

    @Test fun statusMovesAndEmptyBoardsHitNothing() {
        assertTrue(boardHits(data, mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar), BoardField(), Spot.YOU_1, "protect").isEmpty())
        assertTrue(boardHits(data, mapOf(Spot.YOU_1 to chomp), BoardField(), Spot.YOU_1, "dragonclaw").isEmpty())
        assertTrue(boardHits(data, mapOf(Spot.YOU_1 to chomp), BoardField(), Spot.YOU_2, "dragonclaw").isEmpty())
    }

    @Test fun foesHitYourSide() {
        val hits = boardHits(data, mapOf(Spot.YOU_1 to chomp, Spot.YOU_2 to roar, Spot.FOE_1 to ttar), BoardField(), Spot.FOE_1, "rockslide")
        assertEquals(setOf(Spot.YOU_1, Spot.YOU_2), hits.map { it.target }.toSet())
    }
}
