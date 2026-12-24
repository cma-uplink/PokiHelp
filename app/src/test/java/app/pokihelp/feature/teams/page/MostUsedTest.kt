package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SpShare
import app.pokihelp.core.data.meta.liveSetMon
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.mostUsedFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MostUsedTest {
    private val data = RealData.data
    private val incineroar = data.speciesById.getValue("incineroar")
    private val mon = UsageMon(
        "incineroar", 1, 0.5,
        abilities = listOf(Share("blaze", 0.02), Share("intimidate", 0.98), Share("nosuch", 0.5)),
        items = listOf(Share("sitrusberry", 0.4), Share("", 0.3), Share("safetygoggles", 0.25), Share("leftovers", 0.2), Share("nosuch", 0.1)), // Safety Goggles is not in Champions yet
        moves = listOf(Share("partingshot", 0.8), Share("fakeout", 0.99), Share("earthpower", 0.7), Share("flareblitz", 0.9), Share("protect", 0.3), Share("knockoff", 0.6)),
        spreads = listOf(
            SpreadShare("Careful:32/0/2/0/32/0", 0.2), SpreadShare("Adamant:2/32/0/0/0/32", 0.25), SpreadShare("Careful:32/0/32/0/2/0", 0.15), SpreadShare("bad", 0.9),
        ),
        teammates = emptyList(),
    )
    private val used = mostUsed(mon, data, incineroar)

    @Test fun optionsAreLegalAndMostUsedFirst() {
        val moves = used.moves.map { it.first.id }
        assertEquals(listOf("fakeout", "flareblitz", "partingshot"), moves.take(3))
        assertEquals(false, "earthpower" in moves) // Incineroar can't learn it
        assertEquals(listOf("sitrusberry", "leftovers"), used.items.map { it.first.id })
        assertEquals(listOf("intimidate" to 0.98, "blaze" to 0.02), used.abilities.map { it.first.id to it.second })
        assertEquals(listOf(Nature.CAREFUL, Nature.ADAMANT), used.natures.map { it.first }) // 0.20 + 0.15 beats 0.25
        assertEquals(0.35, used.natures.first().second, 1e-9)
    }

    @Test fun theSourceReadsLikeEverywhereElse() {
        val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
        assertEquals("Smogon · Reg M-C · ${monthText(usage.doubles!!.month)}", mostUsedFor(TeamSlot("sneasler"), usage, true, data)!!.second) // as the tips card names it
        assertEquals("Sample", mostUsedFor(TeamSlot("sneasler"), usage.copy(label = "Sample"), true, data)!!.second)
        assertNull(mostUsedFor(TeamSlot(), usage, true, data))
        assertNull(mostUsedFor(TeamSlot("sneasler"), null, true, data))
    }

    @Test fun fillTouchesOnlyTheEmptyParts() {
        val mine = TeamSlot("incineroar", "blaze", null, Nature.HARDY, Stats.ZERO, listOf(null, "fakeout", null, "protect"))
        val filled = filledFromMostUsed(mine, used, otherItems = setOf("sitrusberry"))
        assertEquals("blaze", filled.ability) // chosen, so kept
        assertEquals("leftovers", filled.item) // another member holds the Sitrus Berry
        assertEquals(listOf("flareblitz", "fakeout", "partingshot", "protect"), filled.moves)
        assertEquals(Nature.ADAMANT to Stats(2, 32, 0, 0, 0, 32), filled.nature to filled.sp) // the most used spread
        assertEquals(filled, filledFromMostUsed(filled, used, emptySet())) // nothing left to fill
    }

    /** A live ladder entry: natures and SP listed apart (the API never pairs them); its one spread is the paired guess. */
    private val ladderMon = liveSetMon(
        mon.copy(rank = 3, usage = 0.0, spreads = emptyList(), natures = listOf(Share("careful", 0.30), Share("adamant", 0.62)), statPoints = listOf(SpShare(listOf(32, 0, 2, 0, 32, 0), 0.21))),
        null, data,
    )
    private val ladder = app.pokihelp.core.data.meta.MetaFixtures.format(ladderMon).copy(rankOnly = true)
    private val liveBest = BestUsage(ladder, BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)

    @Test fun liveNaturesAreTheLaddersOwnShares() {
        val (live, source) = mostUsedFor(TeamSlot("incineroar"), liveBest, null, true, data)!!
        assertTrue(live.live)
        assertEquals(listOf(Nature.ADAMANT to 0.62, Nature.CAREFUL to 0.30), live.natures) // never min(nature, SP) of the paired guess
        assertTrue(live.spreads.isEmpty()) // the pairing is a guess: never offered as "most used"
        assertEquals("$BATTLE_DATA_CREDIT · updated 22 Dec 2026", source) // the credit in full; the sheet links it
        // Autofill takes only what the ladder lists: the most common nature, never the guessed SP.
        val filled = filledFromMostUsed(TeamSlot("incineroar"), live, emptySet())
        assertEquals(Nature.ADAMANT to Stats.ZERO, filled.nature to filled.sp)
        assertEquals(Nature.CAREFUL, filledFromMostUsed(TeamSlot("incineroar", nature = Nature.CAREFUL), live, emptySet()).nature) // a chosen nature stays
    }

    @Test fun noLadderNaturesMeansNoNatureChips() {
        // No nature rows: liveSetMon falls back to a Smogon spread for maths, but the sheet never shows Smogon shares as live.
        val smogon = mon.copy(spreads = listOf(SpreadShare("Careful:32/0/2/0/32/0", 0.4)))
        val bare = liveSetMon(mon.copy(spreads = emptyList(), natures = emptyList()), smogon, data)
        assertEquals("Careful:32/0/2/0/32/0", bare.spreads.single().spread)
        val best = liveBest.copy(format = ladder.copy(pokemon = listOf(bare)))
        val live = mostUsedFor(TeamSlot("incineroar"), best, null, true, data)!!.first
        assertTrue(live.natures.isEmpty())
        assertTrue(live.spreads.isEmpty())
        assertEquals(Nature.HARDY to Stats.ZERO, filledFromMostUsed(TeamSlot("incineroar"), live, emptySet()).let { it.nature to it.sp })
    }

    @Test fun aChosenNatureIsKeptAndChosenStatPointsToo() {
        val careful = filledFromMostUsed(TeamSlot("incineroar", nature = Nature.CAREFUL), used, emptySet())
        assertEquals(Nature.CAREFUL to Stats(32, 0, 2, 0, 32, 0), careful.nature to careful.sp) // the best spread with that nature
        val own = Stats(10, 0, 0, 0, 0, 0)
        assertEquals(own, filledFromMostUsed(TeamSlot("incineroar", sp = own), used, emptySet()).sp)
        assertEquals(Nature.BOLD to Stats.ZERO, filledFromMostUsed(TeamSlot("incineroar", nature = Nature.BOLD), used, emptySet()).let { it.nature to it.sp }) // no spread has it
    }

    // Owner, 0.21: "Autofill: nothing left to fill" was clutter. The button shows only while it has something to fill.
    @Test fun autofillShowsOnlyWithSomethingToFill() {
        val mine = TeamSlot("incineroar", "blaze", null, Nature.HARDY, Stats.ZERO, listOf(null, "fakeout", null, "protect"))
        val filled = autofillFor(mine, used, otherItems = setOf("sitrusberry"))!!
        assertEquals(filledFromMostUsed(mine, used, setOf("sitrusberry")), filled)
        assertNull(autofillFor(filled, used, emptySet())) // nothing left to fill: no button
        // Nothing the numbers can give: no button either, though the slot has gaps.
        val none = MostUsed(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertNull(autofillFor(TeamSlot("incineroar"), none, emptySet()))
    }

    // Owner, 0.21: "Leftovers 0%, Life Orb 0%, Light Clay 0%" read as noise. Shares that round to 0% go; the current pick stays.
    @Test fun zeroPercentChipsGoButTheCurrentPickStays() {
        fun o(name: String, share: Double, on: Boolean = false) = MostUsedOption(name, share, on) {}
        val shown = shownOptions(listOf(o("Sitrus Berry", 0.62), o("Leftovers", 0.004), o("Life Orb", 0.0), o("Light Clay", 0.001, on = true), o("Choice Scarf", 0.005)))
        assertEquals(listOf("Sitrus Berry", "Light Clay", "Choice Scarf"), shown.map { it.name }) // 0.5% rounds to 1%, like its label
        assertEquals(emptyList<String>(), shownOptions(listOf(o("Leftovers", 0.0), o("Life Orb", 0.001))).map { it.name }) // no caption, no chips
        assertEquals(35, sharePercent(0.349))
    }

    // chipsThatFit: widths 100,100,100 with gap 10 and a 50 arrow.
    @Test fun allFitNeedsNoArrowRoom() = assertEquals(3, chipsThatFit(listOf(100, 100, 100), 10, 320, 50))
    @Test fun noneFitIsZero() = assertEquals(0, chipsThatFit(listOf(100, 100), 10, 40, 50))
    @Test fun exactFitWithArrow() = assertEquals(2, chipsThatFit(listOf(100, 100, 100), 10, 100 + 10 + 100 + 10 + 50, 50))
    @Test fun gapBeforeArrowIsCounted() = assertEquals(1, chipsThatFit(listOf(100, 100, 100), 10, 100 + 10 + 100 + 10 + 50 - 1, 50))
    @Test fun gapsBetweenChipsAreCounted() = assertEquals(1, chipsThatFit(listOf(100, 100, 100), 10, 219, 0))
    @Test fun emptyListIsZero() = assertEquals(0, chipsThatFit(emptyList(), 10, 500, 50))
}
