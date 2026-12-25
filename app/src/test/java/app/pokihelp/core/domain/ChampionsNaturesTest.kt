package app.pokihelp.core.domain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChampionsNaturesTest {
    private val legacy = listOf(Nature.HARDY, Nature.DOCILE, Nature.BASHFUL, Nature.QUIRKY)

    @Test fun championsHasTwentyOneNaturesAndSeriousIsTheOnlyNeutralOne() {
        assertEquals(21, CHAMPIONS_NATURES.size)
        assertEquals(listOf(Nature.SERIOUS), CHAMPIONS_NATURES.filter { it.isNeutral })
        legacy.forEach { assertFalse(it.inChampions) }
        assertTrue(Nature.SERIOUS.inChampions)
        assertTrue(Nature.JOLLY.inChampions)
    }

    @Test fun defaultIsSerious() {
        assertEquals(Nature.SERIOUS, DEFAULT_NATURE)
        assertEquals(Nature.SERIOUS, TeamSlot().nature)
    }

    @Test fun legacyNeutralsBecomeSeriousWithTheSameStats() {
        val base = Stats(108, 130, 95, 80, 85, 102)
        val sp = Stats(2, 32, 0, 0, 0, 32)
        legacy.forEach {
            assertEquals(Nature.SERIOUS, it.inGame())
            assertEquals(statsAt50(base, sp, it), statsAt50(base, sp, it.inGame()))
        }
        assertEquals(Nature.JOLLY, Nature.JOLLY.inGame())
    }

    @Test fun namesParseToTheGameNature() {
        assertEquals(Nature.SERIOUS, natureNamed("Hardy"))
        assertEquals(Nature.SERIOUS, natureNamed(" quirky "))
        assertEquals(Nature.JOLLY, natureNamed("jolly"))
        assertNull(natureNamed("Bossy"))
    }

    @Test fun aSavedHardyTeamLoadsAsSerious() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val saved = """{"id":"t","name":"Old","slots":[{"speciesId":"snorlax","nature":"HARDY"},{"speciesId":"garchomp","nature":"JOLLY"},{"nature":"DOCILE"}]}"""
        val team = json.decodeFromString(Team.serializer(), saved)
        assertEquals(listOf(Nature.SERIOUS, Nature.JOLLY, Nature.SERIOUS), team.slots.map { it.nature })
        // Written back as the game's name, and read again unchanged.
        val again = json.decodeFromString(Team.serializer(), json.encodeToString(Team.serializer(), team))
        assertEquals(team, again)
        assertTrue("\"SERIOUS\"" in json.encodeToString(Team.serializer(), team))
    }
}
