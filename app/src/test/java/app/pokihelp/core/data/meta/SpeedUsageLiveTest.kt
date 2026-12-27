package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.fallbackSetNote
import app.pokihelp.feature.calc.metaSourceText
import app.pokihelp.feature.calc.metaSpeedSetsNote
import app.pokihelp.feature.calc.newSpeciesSide
import app.pokihelp.feature.calc.sourcedMetaSet
import app.pokihelp.feature.teams.page.SMOGON_SPREADS
import app.pokihelp.feature.teams.page.TYPICAL_SPREADS
import app.pokihelp.feature.teams.page.speedSourceLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Data policy: live first, Smogon fallback, a typical build only when neither exists. The speed tiers (team page hint line, Speed
 * screen, Calc) read the live ladder as soon as its ranks show (the bug: they asked for all of the top 50's sets, and fell back to
 * the whole Smogon file until then). A ranked Pokémon whose live set is not held yet takes its Smogon set and spread, labelled.
 */
class SpeedUsageLiveTest {
    private val data = RealData.data
    private val withSets = mon("garchomp", 1, 0.0, moves = listOf(Share("earthquake", 0.9)), items = listOf(Share("lifeorb", 0.5)))
    private val live = LiveRankings(
        format(withSets, mon("incineroar", 2, 0.0), mon("sneasler", 3, 0.0), mon("amoonguss", 4, 0.0)).copy(rankOnly = true),
        "2026-12-27", 0L,
    )
    // Smogon has Incineroar's whole set (no live set yet) and Garchomp's spread; Sneasler is in neither.
    private val smogonIncineroar = mon(
        "incineroar", 2, 0.5, items = listOf(Share("sitrusberry", 0.6)), abilities = listOf(Share("intimidate", 0.9)),
        moves = listOf(Share("fakeout", 0.9), Share("flareblitz", 0.8), Share("knockoff", 0.7), Share("partingshot", 0.6)),
        spreads = listOf(SpreadShare("Careful:32/0/0/0/32/2", 0.3)),
    )
    private val smogonFormat = format(mon("garchomp", 1, 0.3, spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.4))), smogonIncineroar)
    private val smogon = BestUsage(smogonFormat, "Smogon")
    private fun best() = liveSpeedUsage(live, smogonFormat, data, 3)!!.copy(fallback = smogon)

    @Test fun theOldReadFellBackWhileSetsWereMissing() = assertNull(liveUsage(live, smogonFormat, data, 3))

    @Test fun speedTiersAreLiveAsSoonAsRanksShow() {
        val best = best()
        assertTrue(best.live)
        assertEquals(BATTLE_DATA_NAME, best.label)
        val share = MetaSpeed.outspeedShare(200, data, best.format, 3)!!
        val ids = (share.outspeeds + share.ties + share.outspedBy).map { it.id }
        assertEquals(setOf("garchomp", "incineroar", "sneasler"), ids.toSet()) // the ladder's own top 3, rank 4 left out
        // Incineroar's speed reads its Smogon spread, Sneasler (in neither) a typical one; the label says both.
        assertEquals(setOf(SpreadFrom.SMOGON), spreadSources(data, best, listOf("incineroar")))
        assertEquals(setOf(SpreadFrom.TYPICAL), spreadSources(data, best, listOf("sneasler")))
        assertEquals("Battle Data · $SMOGON_SPREADS · $TYPICAL_SPREADS", speedSourceLabel("Battle Data", data, best, share))
        assertTrue(metaSpeedSetsNote(data, best, share).endsWith("Some use their Smogon spread or a typical nature and SP instead."))
    }

    // Live rank present, live set missing, Smogon set present: the Smogon set is used, labelled Smogon.
    @Test fun aMissingLiveSetTakesTheSmogonSetLabelled() {
        val best = best()
        val set = sourcedMetaSet(data, best, Side("incineroar", Nature.SERIOUS, Stats.ZERO, null, "fakeout"))
        assertNotNull(set)
        assertSame(smogon, set!!.from)
        assertEquals("sitrusberry" to Nature.CAREFUL, set.side.item to set.side.nature)
        // Picking it in the calc fills that set, not the plain default build.
        val picked = newSpeciesSide(data, defaultInputs(data).defender, data.speciesById.getValue("incineroar"), best)
        assertEquals("sitrusberry" to Nature.CAREFUL, picked.item to picked.nature)
        // The card names Smogon for that side.
        val meta = buildState(defaultInputs(data).copy(defender = picked), data, usage = BestUsagePair(best, best)).meta!!
        assertEquals(metaSourceText(smogon), meta.defenderSource)
        assertEquals(fallbackSetNote(smogon), meta.defenderNote)
        assertEquals("Smogon, Nov 2026 set: its live set isn't loaded yet", fallbackSetNote(smogon))
    }

    @Test fun withNeitherItIsTheTypicalBuild() = assertNull(sourcedMetaSet(data, best(), Side("sneasler", Nature.SERIOUS, Stats.ZERO, null, null)))

    @Test fun withoutLiveRanksItIsSmogon() = assertNull(liveSpeedUsage(null, smogonFormat, data, 3))

    @Test fun allLadderSpreadsNeedNoNote() {
        // The ladder's own nature and SP rows: the spread is live.
        val own = withSets.copy(natures = listOf(Share("jolly", 0.6)), statPoints = listOf(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.5)))
        val full = LiveRankings(format(own).copy(rankOnly = true), "2026-12-27", 0L)
        val best = liveSpeedUsage(full, smogonFormat, data, 1)!!.copy(fallback = smogon)
        assertEquals("Battle Data", speedSourceLabel("Battle Data", data, best, MetaSpeed.outspeedShare(200, data, best.format, 1)))
    }

    @Test fun setReadersTakeTheSmogonSetForAMissingLiveOne() {
        val f = setsWithFallback(best())!!
        assertEquals(listOf("garchomp", "incineroar"), f.pokemon.sortedBy { it.rank }.map { it.id }) // Sneasler has no set anywhere
        assertEquals(2, f.pokemon.first { it.id == "incineroar" }.rank) // its live rank kept
    }
}
