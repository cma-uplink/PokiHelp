package app.pokihelp.feature.teams.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LearnRowTest {
    private val foes = listOf("Sneasler" to 1.6, "Kingambit" to 1.4, "Garchomp" to 1.2, "Incineroar" to 1.1)

    @Test fun offSaysNothing() = assertNull(learnLine(LearnState(false, 20, foes)))

    @Test fun underTenGamesSaysHowManySoFar() = assertEquals("Learns after 10 logged games (3 so far)", learnLine(LearnState(true, 3)))

    @Test fun oneFoeReadsAsASentence() = assertEquals("Your games: Sneasler counts 1.6×", learnLine(LearnState(true, 12, foes.take(1))))

    @Test fun threeAreNamedAndTheRestOnRequest() {
        assertEquals("Your games: Sneasler counts 1.6×, Kingambit 1.4×, Garchomp 1.2×", learnLine(LearnState(true, 12, foes)))
        assertEquals("Your games: Sneasler counts 1.6×, Kingambit 1.4×, Garchomp 1.2×, Incineroar 1.1×", learnLine(LearnState(true, 12, foes), all = true))
    }

    @Test fun noFactorAndAnUnreadableLogAreSaid() {
        assertEquals("No Pokémon counts more after 12 games", learnLine(LearnState(true, 12)))
        assertEquals("Your match log couldn't be read", learnLine(LearnState(true, 0, unreadable = true)))
    }
}
