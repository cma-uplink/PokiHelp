package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the table says of itself: the Modifiers summary, the note under it, and what TalkBack reads for a row. */
class TierLayoutTest {
    private val data = RealData.data

    @Test fun modifierSummaryIsShort() {
        assertEquals("None", modifierSummary(SpeedInputs()))
        val i = SpeedInputs(weather = Weather.RAIN, tailwind = true, everyone = SpeedMods(scarf = true, stage = 1))
        assertEquals("Rain · Tailwind · Scarf · +1", modifierSummary(i))
        assertEquals("Rain · Their Tailwind · Trick Room · Scarf · +1", modifierSummary(i.copy(teamMode = true, trickRoom = true)))
        assertEquals("My Tailwind · Para · -1", modifierSummary(SpeedInputs(teamMode = true, myTailwind = true, everyone = SpeedMods(paralyzed = true, stage = -1))))
        // The pin's own stand under Adjust, where they are set and cleared.
        assertEquals("None", modifierSummary(SpeedInputs(pin = PinConfig("garchomp", mods = SpeedMods(scarf = true, stage = 1)))))
    }

    @Test fun theFieldRowNamesTheSideThatHasTailwind() {
        assertEquals("None", fieldText(SpeedInputs()))
        assertEquals("Tailwind", fieldText(SpeedInputs(tailwind = true)))
        assertEquals("My Tailwind", fieldText(SpeedInputs(teamMode = true, myTailwind = true)))
        assertEquals("Their Tailwind", fieldText(SpeedInputs(teamMode = true, tailwind = true)))
        assertEquals(1, Regex("Tailwind").findAll(fieldText(SpeedInputs(teamMode = true, tailwind = true, myTailwind = true))).count())
    }

    @Test fun tailwindGoesIntoMyTeamForBothSides() {
        val both = withTeamMode(SpeedInputs(tailwind = true), true)
        assertEquals(listOf(true, true), listOf(both.tailwind, both.myTailwind))
        assertEquals(listOf(true, false), withTeamMode(both, false).let { listOf(it.tailwind, it.myTailwind) })
        // One side's Tailwind is not everyone's.
        assertEquals(listOf(false, false), withTeamMode(both.copy(tailwind = false), false).let { listOf(it.tailwind, it.myTailwind) })
        assertEquals(both, withTeamMode(both, true))
    }

    @Test fun rowsReadEveryBenchmarkAndTheUnmodifiedValue() {
        val e = SpeedTier(statRow(data.speciesById.getValue("garchomp"), StatKind.SPE, tailwind = true), null)
        assertEquals("Garchomp, Dragon and Ground. Spe: 0 SP 244, 32 SP 308, Max 338. Unmodified 169.", tierSpoken(e, boosted = false))
        val plain = SpeedTier(statRow(data.speciesById.getValue("garchomp"), StatKind.SPE), null)
        assertEquals("Garchomp, Dragon and Ground. Spe: 0 SP 122, 32 SP 154, Max 169. Doubled by its weather ability.", tierSpoken(plain, boosted = true))
    }

    @Test fun modifiersForEveryoneAreInTheSummaryOnce() {
        val i = SpeedInputs(electric = true, everyone = SpeedMods(scarf = true), pin = PinConfig("garchomp", mods = SpeedMods(scarf = true)))
        assertEquals("Electric Terrain · Scarf", modifierSummary(i))
        assertEquals("Tailwind", modifierSummary(SpeedInputs(teamMode = true, tailwind = true, myTailwind = true))) // both sides
    }

    @Test fun theNoteSaysWhatNarrowsOrTurnsTheTable() {
        assertEquals("Level 50", tableNote(SpeedInputs()))
        assertEquals("Level 50 · Dragon · Lowest first", tableNote(SpeedInputs(types = setOf("Dragon"), lowestFirst = true)))
        assertEquals("Level 50 · Slowest first", tableNote(SpeedInputs(trickRoom = true)))
        assertEquals("Level 50", tableNote(SpeedInputs(kind = StatKind.ATK, trickRoom = true))) // Trick Room is about Speed only
        assertEquals("", tableNote(SpeedInputs(kind = StatKind.BST))) // the same at every level
        assertEquals("Dragon", tableNote(SpeedInputs(kind = StatKind.BST, types = setOf("Dragon"))))
    }
}
