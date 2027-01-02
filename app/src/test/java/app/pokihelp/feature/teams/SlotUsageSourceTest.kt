package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SlotUsageSourceTest {
    private val data = RealData.data
    private val smogon = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())
    private val credit = "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"

    private fun farigiraf(natures: List<Share> = emptyList(), sp: List<SpShare> = emptyList()) = UsageMon(
        "farigiraf", 3, 0.0, abilities = listOf(Share("armortail", 0.99)), items = listOf(Share("sitrusberry", 0.70)),
        moves = listOf(Share("trickroom", 0.91), Share("helpinghand", 0.55), Share("protect", 0.48)), spreads = emptyList(), teammates = emptyList(),
        natures = natures, statPoints = sp,
    )

    /** 30 ranked ids without sets, and Farigiraf with them. */
    private fun liveWith(mon: UsageMon): LiveRankings {
        val bare = (1..30).map { MetaFixtures.mon("incineroar".takeIf { _ -> it == 1 } ?: "bare$it", it + 3, 0.0) }
        return LiveRankings(MetaFixtures.format(*(bare + mon).toTypedArray()).copy(rankOnly = true), "2026-12-22", 0L)
    }
    private val live = liveWith(farigiraf())

    @Test fun perSpeciesLiveWhenOnlyThatSpeciesHasSets() {
        val f = slotUsageOf("farigiraf", live, smogon, true, data)!!
        assertTrue(f.live); assertEquals(credit, f.source)
        assertEquals(listOf("trickroom" to 0.91, "helpinghand" to 0.55, "protect" to 0.48), f.moves.map { it.first.id to it.second })
        val inc = slotUsageOf("incineroar", live, smogon, true, data)!! // ranked, no live sets: its Smogon row
        assertFalse(inc.live); assertEquals("Smogon · Reg M-C · Nov 2026", inc.source)
        assertEquals(credit, mostUsedFor(TeamSlot("farigiraf"), live, smogon, true, data)!!.second) // the chips agree
    }

    @Test fun aCardNeverMixesSourcesAndNamesItsSourceAndDate() {
        val f = slotUsageOf("farigiraf", live, smogon, true, data)!!
        // Smogon has natures and paired spreads for Farigiraf; the live card has none and must not borrow them.
        assertTrue(f.natures.isEmpty()); assertTrue(f.spreads.isEmpty()); assertFalse(f.pairingGuessed)
        val liveMon = live.format.pokemon.single { it.id == "farigiraf" }
        assertTrue(f.moves.all { (m, p) -> liveMon.moves.any { it.id == m.id && it.p == p } })
        assertTrue(f.items.all { (i, p) -> liveMon.items.any { it.id == i.id && it.p == p } })
        assertTrue(f.abilities.all { (a, p) -> liveMon.abilities.any { it.id == a.id && it.p == p } })
        for (u in listOf(f, slotUsageOf("incineroar", live, smogon, true, data)!!)) {
            val named = listOf(BATTLE_DATA_CREDIT, "Smogon", SAMPLE_LABEL).filter { it in u.source }
            assertEquals(u.source, 1, named.size) // exactly one source
            assertTrue(u.source, Regex("""(updated \d{1,2} [A-Z][a-z]{2} \d{4}|[A-Z][a-z]{2} \d{4})$""").containsMatchIn(u.source)) // and its date
        }
    }

    @Test fun livePairingIsLabelledAGuess() {
        val paired = liveWith(farigiraf(listOf(Share("calm", 0.4)), listOf(SpShare(listOf(32, 0, 20, 0, 14, 0), 0.3))))
        val f = slotUsageOf("farigiraf", paired, smogon, true, data)!!
        assertEquals(listOf(Nature.CALM to Stats(32, 0, 20, 0, 14, 0)), f.spreads)
        assertTrue(f.pairingGuessed)
    }

    @Test fun absentSpeciesHasNoUsage() {
        assertNull(slotUsageOf("clawitzer", null, smogon, true, data))
        assertNull(slotUsageOf("farigiraf", null, smogon, false, data))
    }

    @Test fun megaReadsItsOwnRowFirst() {
        val learn = data.speciesById.getValue("golurk").learnset.filter { it in data.movesById }
        val movesA = learn.take(2); val movesB = learn.drop(2).take(2)
        fun row(id: String, ids: List<String>, base: String? = null) =
            MetaFixtures.mon(id, 1, 0.3, base = base, moves = ids.mapIndexed { i, m -> Share(m, 0.9 - i * 0.1) })
        val file = MetaFixtures.usageFile(doubles = MetaFixtures.format(row("golurkmega", movesA, "golurk"), row("golurk", movesB)))
        assertEquals(movesA, mostUsedFor(TeamSlot("golurk", item = "golurkite"), live = null, file, true, data)!!.first.moves.map { it.first.id })
        assertEquals(movesB, mostUsedFor(TeamSlot("golurk"), live = null, file, true, data)!!.first.moves.map { it.first.id })
        val onlyBase = MetaFixtures.usageFile(doubles = MetaFixtures.format(row("golurk", movesB))) // no Mega row: the base row, whole
        assertEquals(movesB, mostUsedFor(TeamSlot("golurk", item = "golurkite"), live = null, onlyBase, true, data)!!.first.moves.map { it.first.id })
    }
}
