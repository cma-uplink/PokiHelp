package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.liveNatures
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.designsystem.components.GREYED_NATURES_NOTE
import app.pokihelp.core.designsystem.components.natureButtonLabel
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.inChampions
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.filledFromMostUsed
import app.pokihelp.feature.teams.page.leftToDo
import app.pokihelp.feature.teams.page.mostUsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import app.pokihelp.core.designsystem.components.natureSpoken as gridSpoken

/** Champions has 21 natures: the four removed neutral ones show greyed, are never picked, and old saves read as Serious. */
class ChampionsNaturesUiTest {
    private val data = RealData.data
    private val legacy = listOf(Nature.HARDY, Nature.DOCILE, Nature.BASHFUL, Nature.QUIRKY)

    @Test fun sheetListsTheFourLastInNoChangeAndCountsOnlyThePickableOnes() {
        assertEquals(listOf(Nature.SERIOUS) + legacy, natureGroups().last().second)
        assertEquals(25, PICKER_NATURES.size)
        assertEquals(legacy, PICKER_NATURES.takeLast(4))
        assertTrue(PICKER_NATURES.dropLast(4).all { it.inChampions })
        assertEquals("Search 21 natures", natureSearchHint())
    }

    @Test fun gridSpeaksAndLabelsTheGreyedOnes() {
        assertEquals("Hardy, neutral, not in Champions", gridSpoken(Nature.HARDY))
        assertEquals("Serious, neutral", gridSpoken(Nature.SERIOUS))
        assertEquals("Nature: Serious · neutral", natureButtonLabel(null))
        assertTrue("one short line", GREYED_NATURES_NOTE.length <= 30)
    }

    @Test fun showdownHardyImportsAsSeriousAndRoundTrips() {
        val r = parseShowdownTeam("Snorlax\nAbility: Thick Fat\nHardy Nature\n- Protect", data)
        assertEquals(Nature.SERIOUS, r.slots.single().nature)
        assertTrue(r.notes.none { "nature" in it }) // same stats: nothing to warn about
        val text = formatShowdownSet(r.slots.single(), data)
        assertTrue("Serious Nature" in text)
        assertEquals(r.slots.single(), parseShowdownTeam(text, data).slots.single())
        // No nature line: the default, Serious.
        assertEquals(Nature.SERIOUS, parseShowdownTeam("Snorlax\nAbility: Thick Fat\n- Protect", data).slots.single().nature)
    }

    @Test fun noNatureChosenHoldsForSeriousAndAnOldHardy() {
        val roster = data.species.mapTo(HashSet()) { it.id }
        fun natureTodo(n: Nature) = leftToDo(data, roster, listOf(TeamSlot("snorlax", "thickfat", null, n, Stats.ZERO, listOf("protect", null, null, null))))
            .any { it.field == SheetField.NATURE }
        assertTrue(natureTodo(Nature.SERIOUS))
        assertTrue(natureTodo(Nature.HARDY))
        assertFalse(natureTodo(Nature.ADAMANT))

        val used = MostUsed(emptyList(), emptyList(), emptyList(), listOf(Nature.CAREFUL to 0.5), listOf(Nature.CAREFUL to Stats(32, 0, 0, 0, 32, 0)))
        listOf(Nature.SERIOUS, Nature.HARDY).forEach { n ->
            val filled = filledFromMostUsed(TeamSlot("incineroar", nature = n), used, emptySet())
            assertEquals(Nature.CAREFUL, filled.nature)
        }
    }

    @Test fun usageThatListsHardyCountsAsSerious() {
        assertEquals(Nature.SERIOUS, parseSpread("Hardy:0/0/0/0/0/0", data.rules)?.first)
        val mon = UsageMon(
            "incineroar", 1, 0.5, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList(),
            natures = listOf(Share("careful", 0.3), Share("hardy", 0.2), Share("serious", 0.15), Share("quirky", 0.1)),
        )
        val live = liveNatures(mon)
        assertEquals(listOf(Nature.SERIOUS, Nature.CAREFUL), live.map { it.first })
        assertEquals(0.45, live.first().second, 1e-9)
        val smogon = mostUsed(
            mon.copy(natures = emptyList(), spreads = listOf(SpreadShare("Hardy:0/0/0/0/0/0", 0.2), SpreadShare("Serious:0/0/0/0/0/0", 0.1))),
            data, data.speciesById.getValue("incineroar"),
        )
        assertEquals(listOf(Nature.SERIOUS), smogon.natures.map { it.first })
        assertTrue(mostUsed(mon, data, data.speciesById.getValue("incineroar"), live = true).natures.all { it.first.inChampions })
    }
}
