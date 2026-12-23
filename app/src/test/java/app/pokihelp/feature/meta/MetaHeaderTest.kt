package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.feature.pro.sourceNote
import app.pokihelp.feature.pro.usageSourceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Meta tabs' source header and the sheet behind its info button keep every note the old header opened. */
class MetaHeaderTest {
    private val data = RealData.data
    private val smogon = MetaFixtures.usageFile(doubles = format(mon("garchomp", 1, 0.30, 0.28)))
    private val tournamentFile = MetaFixtures.tournamentFile()

    @Test fun usageInfoKeepsEveryNote() {
        val s = buildMetaState(data, smogon, null, doubles = true)
        val i = usageInfo(s)!!
        assertEquals(usageSourceText(s.file!!.label, s.format!!), i.full)
        assertEquals(listOfNotNull(sourceNote(i.full!!), LADDER_NOTE, s.regulationNote), i.notes)
        assertEquals(dateText(s.file!!.generatedAt), i.updated)
        assertEquals(listOf(WATCH_RULE), usageInfo(s, listOf(WATCH_RULE))!!.notes.takeLast(1))
    }

    @Test fun usageInfoIsNullWithoutAFile() = assertNull(usageInfo(buildMetaState(data, null, null, doubles = true)))

    @Test fun liveInfoCarriesTheRankNote() {
        assertEquals(listOf(RANK_ONLY_NOTE, WATCH_RULE), liveInfo(listOf(WATCH_RULE)).notes)
        assertNull(liveInfo().url) // the credit block is the link
    }

    @Test fun tournamentInfoKeepsTheSpNote() {
        val i = tournamentInfo(tournamentFile, 18)
        assertEquals("${tournamentFile.source} · ${tournamentFile.regulation} · 18 tournaments · top 8 teams", i.full)
        assertEquals(listOf(SP_NOTE), i.notes)
    }
}
