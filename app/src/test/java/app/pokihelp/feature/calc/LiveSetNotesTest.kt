package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpShare
import app.pokihelp.core.data.meta.liveSetMon
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Review I4: live sets say when their nature and SP are a guess (LIVE_GUESS_NOTE), never "most used". */
class LiveSetNotesTest {
    private val data = RealData.data
    // Garchomp's ladder rows have a nature and an SP spread (paired); Incineroar's have neither, so it takes a typical build.
    private val chomp = mon(
        "garchomp", 1, 0.0, null, items = listOf(Share("lifeorb", 0.5)), abilities = listOf(Share("roughskin", 0.7)),
        moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.6)),
    ).copy(natures = listOf(Share("jolly", 0.6)), statPoints = listOf(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.5)))
    private val incin = mon(
        "incineroar", 2, 0.0, null, items = listOf(Share("sitrusberry", 0.5)), abilities = listOf(Share("intimidate", 0.9)),
        moves = listOf(Share("flareblitz", 0.8), Share("fakeout", 0.9)),
    )
    private val liveFormat = format(liveSetMon(chomp, null, data), liveSetMon(incin, null, data)).copy(rankOnly = true)
    private val live = BestUsage(liveFormat, BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)
    private val smogon = BestUsage(format(mon("garchomp", 1, 0.3), mon("incineroar", 2, 0.2)), "Smogon")

    @Test fun aLiveSetSaysWhenItsNatureAndSpAreTypical() {
        assertEquals(LIVE_SET_NOTE, liveSetNote(data, live, "garchomp"))
        assertEquals(LIVE_GUESS_NOTE, liveSetNote(data, live, "incineroar"))
        assertNull(liveSetNote(data, smogon, "garchomp")) // Smogon sets carry their own source
        assertNull(liveSetNote(data, live, "pelipper"))
    }

    @Test fun aCalcSideFilledFromALiveSetCarriesItsNote() {
        val d = defaultInputs(data)
        val filled = d.copy(
            attacker = newSpeciesSide(data, d.attacker, data.speciesById.getValue("garchomp"), liveFormat),
            defender = newSpeciesSide(data, d.defender, data.speciesById.getValue("incineroar"), liveFormat),
        ).let { it.copy(field = it.field.copy(doubles = true)) }
        val s = buildState(filled, data, usage = BestUsagePair(live, live))
        assertEquals(LIVE_SET_NOTE, s.meta!!.attackerNote)
        assertEquals(LIVE_GUESS_NOTE, s.meta.defenderNote)
        // Changed by hand after the fill: no longer the ladder's set, so no note.
        val edited = buildState(filled.copy(attacker = filled.attacker.copy(nature = app.pokihelp.core.domain.Nature.ADAMANT)), data, usage = BestUsagePair(live, live))
        assertNull(edited.meta!!.attackerNote)
        // Smogon's sets name their source in the meta set message instead.
        assertNull(buildState(filled, data, usage = BestUsagePair(smogon, smogon)).meta!!.attackerNote)
    }

    @Test fun theMetaSpeedSheetSaysHowLiveSpeedsAreRead() {
        val m = MetaSpeed.outspeedShare(100, data, liveFormat)!!
        assertEquals("Each uses the most common choices on the ladder, with no boosts. Some have a typical nature and SP instead.", metaSpeedSetsNote(data, live, m))
        val paired = BestUsage(format(liveSetMon(chomp, null, data)).copy(rankOnly = true), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)
        assertEquals("Each uses the most common choices on the ladder, with no boosts.", metaSpeedSetsNote(data, paired, MetaSpeed.outspeedShare(100, data, paired.format)!!))
        assertEquals("Each uses its most used nature and Speed SP, with no boosts.", metaSpeedSetsNote(data, smogon, MetaSpeed.outspeedShare(100, data, smogon.format)!!))
    }
}
