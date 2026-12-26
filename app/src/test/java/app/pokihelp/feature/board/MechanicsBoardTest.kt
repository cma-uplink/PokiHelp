package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 1 (2026-12-26): the Board's weather war agrees with the match notes, and a partner's Cloud Nine cancels the weather. */
class MechanicsBoardTest {
    private val data = RealData.data
    private fun mon(species: String, ability: String, spe: Int, vararg moves: String) =
        BoardMon(Side(species, Nature.MODEST, Stats(0, 0, 0, 32, 0, spe), item = null, moveId = null, ability = ability), moves.toList(), move = moves.firstOrNull())
    private val torkoal = mon("torkoal", "drought", 0, "heatwave")
    private val pelipper = mon("pelipper", "drizzle", 32, "hurricane")

    @Test fun theSlowerSetterKeepsItsWeatherWhoeverIsPlacedLast() {
        val mons = mapOf(Spot.YOU_1 to torkoal, Spot.FOE_1 to pelipper)
        assertEquals(Weather.SUN, withSettersOf(data, mons, BoardField(), listOf(Spot.YOU_1, Spot.FOE_1)).weather)
        assertEquals(Weather.SUN, withSettersOf(data, mons, BoardField(), listOf(Spot.FOE_1, Spot.YOU_1)).weather)
        // Under Trick Room the order turns: the faster setter goes last.
        assertEquals(Weather.RAIN, withSettersOf(data, mons, BoardField(trickRoom = true), listOf(Spot.YOU_1, Spot.FOE_1)).weather)
    }

    @Test fun aPartnersCloudNineCancelsTheWeatherForEveryHit() {
        val drampa = mon("drampa", "cloudnine", 0, "dragonpulse")
        val target = mon("garchomp", "roughskin", 0, "earthquake")
        val sun = BoardField(weather = Weather.SUN)
        val plain = boardHits(data, mapOf(Spot.YOU_1 to torkoal, Spot.FOE_1 to target), sun, Spot.YOU_1, "heatwave").single().damage.max
        val cancelled = boardHits(data, mapOf(Spot.YOU_1 to torkoal, Spot.YOU_2 to drampa, Spot.FOE_1 to target), sun, Spot.YOU_1, "heatwave")
            .single { it.target == Spot.FOE_1 }.damage.max
        assertTrue("$plain vs $cancelled", cancelled < plain)
    }
}
