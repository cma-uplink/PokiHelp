package app.pokihelp.feature.dex

import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTextTest {
    @Test fun usageHeadlines() {
        assertEquals("On about 1 in 5 ladder teams", usageHeadline(18.7)) // usage mock headline
        assertEquals("On about 1 in 2 ladder teams", usageHeadline(50.2))
        assertEquals("On fewer than 1 in 100 ladder teams", usageHeadline(0.4))
    }

    @Test fun spTexts() {
        // The SP spent, as the team slot editor's Stat Points label says it (no "left", no "Atk 150 → 150" repeat of the bar).
        assertEquals("32 of 66 SP", spSpent(32, 66))
        assertEquals("0 of 66 SP", spSpent(0, 66))
        // What the Stat Points label's "?" opens: a sheet titled "Stat Points", the old paragraph's sentences, and a worked example.
        val help = spHelp(32, 66)
        assertEquals("Stat Points", help.title)
        assertEquals("Champions' version of EVs.", help.lines.first())
        assertTrue(help.lines.any { "66 SP" in it && "up to 32" in it })
        assertTrue(help.lines.any { "HP = base + SP + 75" in it })
        assertEquals("This preview isn't saved.", help.lines.last())
        assertEquals("Base 100 Speed and 32 SP: 100 + 32 + 20 = 152 at level 50, or 167 with a nature that raises Speed.", help.example)
    }

    // Item 15: the Matchups rules sentence moves behind the "Damage taken" label's "?", with the first listed hit as the example.
    @Test fun damageTakenHelp() {
        val groups = listOf(4.0 to listOf("Ice"), 2.0 to listOf("Dragon", "Fairy"), 0.5 to listOf("Fire", "Poison", "Rock"), 0.25 to emptyList(), 0.0 to listOf("Electric"))
        val help = matchupHelp(groups, "Garchomp")
        assertEquals("Damage taken", help.title)
        assertEquals(listOf("Neutral (×1) from the other 11 types.", ABILITY_RULE_NOTE), help.lines)
        assertEquals("Ice hits Garchomp for ×4.", help.example)
        assertEquals("Fire hits Garchomp for ×½.", matchupHelp(listOf(4.0 to emptyList(), 0.5 to listOf("Fire")), "Garchomp").example)
        assertEquals("Every type hits Garchomp for ×1.", matchupHelp(emptyList(), "Garchomp").example)
    }

    // Item 16: "Level 50" once in the header (the Lv 50 column), and the Total row says "total" once (aloud in full).
    @Test fun statBlockSaysEachThingOnce() {
        assertEquals(listOf("Base", "Champions", "Lv 50"), STAT_BLOCK_HEAD)
        assertEquals(1, STAT_BLOCK_HEAD.count { "50" in it })
        assertEquals("Base stat total 525", totalSpoken(525))
    }
}
