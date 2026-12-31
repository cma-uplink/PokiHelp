package app.pokihelp.feature.dex

import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.TeamSlot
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

    private fun share(id: String, p: Double) = Share(id, p)
    private val used = mon("garchomp", 4, 0.21).copy(
        abilities = listOf(share("roughskin", 0.9)), items = listOf(share("lifeorb", 0.4), share("choicescarf", 0.2)),
        moves = listOf(share("earthquake", 0.9), share("dragonclaw", 0.8), share("protect", 0.7), share("rockslide", 0.6), share("swordsdance", 0.1)),
    )
    private fun shown(m: UsageMon) = ShownUsage(MetaFixtures.format(m), live = false, updated = null)

    @Test fun weakToWhatItsPageSays() {
        val c = peekCard(garchomp, data, null, null, doubles = true)
        assertEquals(listOf("Ice"), c.weak4)
        assertEquals(setOf("Dragon", "Fairy"), c.weak2.toSet())
        assertEquals("Weak to Ice, four times the damage. ${c.weak2.joinToString()}, double damage", peekWeakSpoken(c))
        assertEquals(NO_WEAKNESS, peekWeakSpoken(c.copy(weak4 = emptyList(), weak2 = emptyList())))
    }

    @Test fun theUsualSetIsTheMostUsedOne() {
        val s = peekCard(garchomp, data, shown(used), "Smogon", doubles = true).set!!
        assertFalse(s.yours)
        assertEquals("Usual set", peekSetTitle(s))
        assertEquals("Life Orb · Rough Skin", peekSetLine(s))
        assertEquals(listOf("Earthquake", "Dragon Claw", "Protect", "Rock Slide"), s.moves)
        assertEquals("Usual set: Life Orb, Rough Skin. Earthquake, Dragon Claw, Protect, Rock Slide", peekSetSpoken(s))
    }

    @Test fun noUsualSetWithoutRealUse() {
        assertNull(peekCard(garchomp, data, null, null, doubles = true).set)
        assertNull(peekCard(garchomp, data, shown(used), SAMPLE_LABEL, doubles = true).set)
        assertNull(peekCard(garchomp, data, shown(mon("garchomp", 4, 0.21)), "Smogon", doubles = true).set) // a live rank whose set is not read yet
        assertNull(peekCard(garchomp, data, shown(used.copy(abilities = emptyList())), "Smogon", doubles = true).set!!.ability) // not named, not guessed
    }

    @Test fun yourOwnSetStandsInItsPlace() {
        val own = TeamSlot("garchomp", ability = "roughskin", item = "choicescarf", moves = listOf("earthquake", null, "rockslide", null))
        val s = peekCard(garchomp, data, shown(used), "Smogon", doubles = true, own = own).set!!
        assertEquals("Your set", peekSetTitle(s))
        assertEquals("Choice Scarf · Rough Skin", peekSetLine(s))
        assertEquals(listOf("Earthquake", "Rock Slide"), s.moves)
        // Nothing chosen yet: the usual one, and it says so.
        assertFalse(peekCard(garchomp, data, shown(used), "Smogon", doubles = true, own = TeamSlot("garchomp")).set!!.yours)
    }

    @Test fun aMegaShowsItsOwnAbility() {
        val mega = data.speciesById.getValue("garchompmega")
        val own = TeamSlot("garchomp", ability = "roughskin", item = mega.megaItem, moves = listOf("earthquake", null, null, null))
        val s = peekCard(mega, data, null, null, doubles = true, own = own).set!!
        assertEquals(data.abilitiesById.getValue(mega.abilities.slot0).name, s.ability)
        assertEquals(data.itemsById.getValue(mega.megaItem!!).name, s.item)
    }

    @Test fun aSpriteFindsItsPokemon() {
        assertEquals("garchomp", speciesForSprite(data, garchomp.spriteId)?.id)
        val form = data.species.first { it.spriteId != it.id }
        assertEquals(form.spriteId, speciesForSprite(data, form.spriteId)?.spriteId)
        assertNull(speciesForSprite(data, "nosuchsprite"))
    }
}
