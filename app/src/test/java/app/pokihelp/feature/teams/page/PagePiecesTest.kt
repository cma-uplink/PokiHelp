package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.pro.usageSourceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PagePiecesTest {
    private val ids = listOf("garchomp", "incineroar")
    private val smogon = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!

    @Test fun againstReadsTopNOrTheTeamsName() {
        assertEquals("Top 2", foesShort(Foes.Top(ids, BATTLE_DATA_NAME, null, updated = "2026-12-22")))
        assertEquals("Top 2", foesShort(Foes.Top(ids, "Smogon", smogon)))
        assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
    }

    @Test fun liveFoesCarryTheCreditAndTheLink() = assertEquals(
        SourceParts("Pokémon Champions Battle Data", "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026", "https://championsbattledata.com/"),
        foesSource(Foes.Top(ids, BATTLE_DATA_NAME, null, updated = "2026-12-22")),
    )

    @Test fun smogonAndSampleFillTheCreditSpot() {
        assertEquals(SourceParts("Smogon", usageSourceText("Smogon", smogon), null), foesSource(Foes.Top(ids, "Smogon", smogon)))
        assertEquals(SourceParts("Sample", "Sample", null), foesSource(Foes.Top(ids)))
    }

    @Test fun aTeamHasNoSourceLine() = assertNull(foesSource(Foes.Team("Rain Balance", emptyList())))

    @Test fun theEditorNamesSmogonOrSample() {
        assertEquals(SourceParts("Smogon", "Smogon, Nov 2026", null), usedSource(false, "Smogon, Nov 2026"))
        assertEquals(SourceParts("Smogon", "Smogon · Reg M-C · Nov 2026", null), usedSource(false, "Smogon · Reg M-C · Nov 2026"))
        assertEquals(SourceParts("Sample", "Sample", null), usedSource(false, "Sample"))
        val live = sourceLabel(live = true, updated = "22 Dec 2026")
        assertEquals(SourceParts("Pokémon Champions Battle Data", live, "https://championsbattledata.com/"), usedSource(true, live))
    }

    @Test fun bandsFollowTheTone() {
        assertEquals(KoBand.SURVIVES, toneBand(StatusTone.GOOD)); assertEquals(KoBand.TWO_HKO, toneBand(StatusTone.WARN))
        assertEquals(KoBand.OHKO, toneBand(StatusTone.BAD)); assertNull(toneBand(StatusTone.NEUTRAL))
    }

    @Test fun theHeaderShrinksOnScrollAndGrowsAtTheTop() {
        assertFalse(compactHeader(scroll = 0, maxScroll = 2000, wasCompact = false, startPx = 24, savedPx = 100))
        assertTrue(compactHeader(30, 2000, false, 24, 100))
        assertTrue(compactHeader(10, 2000, true, 24, 100)) // stays shrunk until the top
        assertFalse(compactHeader(0, 2000, true, 24, 100))
    }

    @Test fun noShrinkWhenThePageCannotScrollPastIt() = assertFalse(compactHeader(30, 110, false, 24, 100))
}
