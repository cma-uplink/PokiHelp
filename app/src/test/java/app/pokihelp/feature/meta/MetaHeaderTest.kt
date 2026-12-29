package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.feature.pro.sourceNote
import app.pokihelp.feature.pro.usageSourceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Meta tabs' source header and the sheet behind its info button keep every note the old header opened. */
class MetaHeaderTest {
    private val data = RealData.data
    private val smogon = MetaFixtures.usageFile(doubles = format(mon("garchomp", 1, 0.30, 0.28)))
    private val tournamentFile = MetaFixtures.tournamentFile()

    @Test fun usageInfoKeepsEveryNote() {
        val s = buildMetaState(data, smogon, null, doubles = true)
        val i = usageInfo(s)!!
        assertEquals(usageSourceText(s.file!!.label, s.format!!) to s.file!!.sourceUrl, i.source to i.url)
        assertTrue(LADDER_NOTE in i.notes)
        assertTrue(listOfNotNull(sourceNote(usageSourceText(s.file!!.label, s.format!!)), s.regulationNote).all { it in i.notes })
        assertEquals(dateText(s.file!!.generatedAt), i.updated)
        assertEquals(listOf("Usage", "Change", "Rank"), i.means.map { it.first })
        assertEquals(WATCH_RULE, usageInfo(s, listOf(WATCH_RULE))!!.notes.last())
    }

    @Test fun usageInfoIsNullWithoutAFile() = assertNull(usageInfo(buildMetaState(data, null, null, doubles = true)))

    @Test fun liveInfoSaysThereAreNoSharesAndWhatItComparesWith() {
        val i = liveInfo("2026-12-26", doubles = true, since = "2026-12-19", listOf(WATCH_RULE))
        assertEquals(LIVE_USAGE_MEANS, i.means.toMap().getValue("Usage"))
        assertTrue("19 Dec 2026" in i.means.toMap().getValue("Change"))
        assertEquals(WATCH_RULE, i.notes.last())
        assertEquals(listOf(RANK_ONLY_NOTE, WATCH_RULE), i.notes)
        assertEquals("Places, after 7 days of ranks", liveInfo("2026-12-26", doubles = true, since = null).means.toMap().getValue("Change"))
    }

    @Test fun tournamentInfoKeepsTheSpNote() {
        val i = tournamentInfo(tournamentFile, 18)
        assertEquals("${tournamentFile.source} · ${tournamentFile.regulation}", i.source)
        assertTrue(i.notes.toString(), SP_NOTE in i.notes)
    }
}
