package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.mostUsedFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("Smogon, ${monthText(usage.doubles!!.month)}", mostUsedFor(TeamSlot("sneasler"), usage, true, data)!!.second)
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

    @Test fun aChosenNatureIsKeptAndChosenStatPointsToo() {
        val careful = filledFromMostUsed(TeamSlot("incineroar", nature = Nature.CAREFUL), used, emptySet())
        assertEquals(Nature.CAREFUL to Stats(32, 0, 2, 0, 32, 0), careful.nature to careful.sp) // the best spread with that nature
        val own = Stats(10, 0, 0, 0, 0, 0)
        assertEquals(own, filledFromMostUsed(TeamSlot("incineroar", sp = own), used, emptySet()).sp)
        assertEquals(Nature.BOLD to Stats.ZERO, filledFromMostUsed(TeamSlot("incineroar", nature = Nature.BOLD), used, emptySet()).let { it.nature to it.sp }) // no spread has it
    }
}
