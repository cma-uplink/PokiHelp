package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.feature.pro.monthText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokemonPeekTest {
    private val data = RealData.data
    private val garchomp = data.speciesById.getValue("garchomp")
    private fun mon(id: String, rank: Int, usage: Double) = UsageMon(id, rank, usage, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
    private val format = MetaFixtures.format(mon("incineroar", 1, 0.5), mon("garchomp", 4, 0.21))

    @Test fun speedIsLevelFiftyNeutralAndMax() {
        val card = peekCard(garchomp, data, null, null, doubles = true)
        val spe = garchomp.baseStats.spe
        assertEquals(spe + 32 + 20, card.neutralSpeed) // 32 SP, neutral nature
        assertEquals((spe + 32 + 20) * 110 / 100, card.maxSpeed) // and a +Speed nature
        assertEquals(data.rules.maxSpPerStat, card.maxSp)
        assertEquals(garchomp.baseStats.total, card.total)
        assertEquals(garchomp.types, card.types)
        assertEquals("Level 50, 32 SP. Max adds a +Speed nature.", peekSpeedNote(card.maxSp))
    }

    @Test fun liveRanksComeFirstAndCreditTheirSite() {
        val r = peekRank("garchomp", ShownUsage(format.copy(rankOnly = true), live = true, updated = "22 Dec 2026"), "Smogon", doubles = true)!!
        assertEquals(4, r.rank)
        assertTrue(r.live)
        assertEquals(BATTLE_DATA_CREDIT, r.source)
        assertEquals("Rank 4", peekRankText(r))
        assertEquals("Rank 4 in Doubles", peekRankSpoken(r))
        assertFalse(peekRankText(r).contains("%")) // live data: a rank only, never a share
        assertFalse(r.source.contains("battles"))
    }

    @Test fun smogonIsTheFallbackAndNamesItsFile() {
        val r = peekRank("garchomp", ShownUsage(format, live = false, updated = null), "Smogon", doubles = false)!!
        assertFalse(r.live)
        assertEquals("Smogon · M-D · ${monthText("2026-11")}", r.source)
        assertEquals("Rank 4 · 21.0%", peekRankText(r))
        assertEquals("Rank 4 in Singles, on 21.0% of teams", peekRankSpoken(r))
    }

    @Test fun noRankWithoutRealNumbers() {
        assertNull(peekRank("garchomp", null, "Smogon", true))
        assertNull(peekRank("garchomp", ShownUsage(null, live = false, updated = null), "Smogon", true))
        assertNull(peekRank("garchomp", ShownUsage(format, live = false, updated = null), SAMPLE_LABEL, true)) // sample numbers are not real use
        assertNull(peekRank("garchomp", ShownUsage(format, live = false, updated = null), null, true))
        assertNull(peekRank("pikachu", ShownUsage(format, live = false, updated = null), "Smogon", true)) // not in the list
    }

    @Test fun aSpriteFindsItsPokemon() {
        assertEquals("garchomp", speciesForSprite(data, garchomp.spriteId)?.id)
        val form = data.species.first { it.spriteId != it.id }
        assertEquals(form.spriteId, speciesForSprite(data, form.spriteId)?.spriteId)
        assertNull(speciesForSprite(data, "nosuchsprite"))
    }
}
