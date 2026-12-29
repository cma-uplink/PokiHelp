package app.pokihelp.feature.ranked

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.HISTORY_UNNAMED_MAX
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.data.pro.versionKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Matches saved by 0.51.0 hold only the hash of their exact six. Their version is written into them while the history knows it. */
@OptIn(ExperimentalCoroutinesApi::class)
class VersionLinkTest {
    private val key = stringPreferencesKey("matches_json")
    private fun six(item: String) = listOf(TeamSlot("garchomp", "roughskin", item, moves = listOf("earthquake", "protect", null, null)))
    private val first = six("lifeorb")
    private val now = six("choicescarf")

    /** A match exactly as 0.51.0 wrote it. */
    private fun stored(id: String, at: Int, hash: String, result: String = "WIN") =
        """{"id":"$id","at":$at,"format":"DOUBLES","result":"$result","teamId":"t","teamName":"Rain","teamHash":"$hash","myBrought":["garchomp"],"myLeads":["garchomp"],""" +
            """"oppPreview":["sneasler"],"oppBrought":["sneasler"],"oppLeads":[],"reveals":[{"speciesId":"sneasler","item":"choicescarf","ability":null,"moves":[],"speedMin":null,"speedMax":null}],""" +
            """"oppName":"","rating":1500,"note":"close","source":"TRACKER","setId":"s1","game":2,"replayId":null}"""

    private suspend fun logOf(vararg entries: String, ds: DataStore<Preferences> = MemoryPrefsStore()): DataStore<Preferences> = ds.also { d -> d.edit { it[key] = entries.joinToString(",", "[", "]") } }
    private suspend fun DataStore<Preferences>.matches() = MatchLogStore(this).state.first().matches

    private suspend fun TestScope.history(vararg slots: List<TeamSlot>, team: String = "t") = TeamHistoryStore(MemoryPrefsStore(), flowOf(TeamsState(listOf(Team("t", "Rain")))), backgroundScope)
        .also { h -> h.merge(mapOf(team to slots.mapIndexed { i, s -> TeamVersion("v$i", i.toLong(), Team(team, "Rain", s)) })) }
    private fun teams(slots: List<TeamSlot>?) = flowOf(TeamsState(listOfNotNull(slots?.let { Team("t", "Rain", it) })))

    @Test fun oldMatchesGetTheirVersionAndKeepEverythingElse() = runTest {
        val ds = logOf(stored("a", 1, teamHash(first)), stored("b", 2, teamHash(now)), stored("c", 3, "0123456789ab"))
        val before = ds.matches()
        assertTrue(linkVersions(MatchLogStore(ds), teams(now), history(first)))
        val after = ds.matches().associateBy(MatchRecord::id)
        assertEquals(listOf(versionKey(first), versionKey(now), ""), listOf("a", "b", "c").map { after.getValue(it).versionKey })
        assertEquals("no other field is touched", before, ds.matches().map { it.copy(versionKey = "") })
        val once = ds.data.first()[key]
        assertTrue(linkVersions(MatchLogStore(ds), teams(now), history(first)))
        assertEquals("a second run changes nothing", once, ds.data.first()[key])
    }

    /** The point of it: 40 edits later, or with the team gone, the old wins still count for the version they were won with. */
    @Test fun theRecordOutlivesTheVersion() = runTest {
        val ds = logOf(stored("a", 1, teamHash(now)), stored("b", 2, teamHash(first), "LOSS"))
        val h = history(first)
        assertTrue(linkVersions(MatchLogStore(ds), teams(now), h))
        val later = h.also { x -> x.merge(mapOf("t" to List(HISTORY_UNNAMED_MAX) { TeamVersion("n$it", 100L + it, Team("t", "Rain", six("item$it"))) })) }
        later.dropLost(emptySet()) // the team was deleted: its history goes
        assertTrue(later.all(null).versions.isEmpty())
        val respread = now.map { it.copy(moves = it.moves.reversed()) }
        val v = versionStats("t", null, ds.matches(), respread, emptyList()) { "" }
        assertEquals(WinLoss(1) to WinLoss(0, 1), v.now to v.before)
        assertEquals(listOf(versionKey(first)), v.old.map { it.second.key })
    }

    @Test fun aMatchWithAVersionIsLeftAlone() {
        val m = MatchRecord("a", 1, app.pokihelp.core.data.BattleFormat.DOUBLES, app.pokihelp.core.data.pro.MatchResult.WIN, teamHash = "h", versionKey = "old")
        assertEquals(listOf(m, m.copy(teamHash = "", versionKey = "")), withVersionKeys(listOf(m, m.copy(teamHash = "", versionKey = "")), mapOf("h" to "new", "" to "x")))
    }

    /** A write that fails, or an app stopped in the middle, leaves the log as it was; the next start does the work. */
    @Test fun aFailedWriteLosesNothingAndIsTriedAgain() = runTest {
        val real = logOf(stored("a", 1, teamHash(first)))
        val before = real.data.first()[key]
        assertFalse(linkVersions(MatchLogStore(FlakyStore(real, failWrites = 99)), teams(now), history(first)))
        assertEquals(before, real.data.first()[key])
        assertTrue(linkVersions(MatchLogStore(real), teams(now), history(first)))
        assertEquals(versionKey(first), real.matches().single().versionKey)
    }

    @Test fun aLogThatCannotBeReadIsNotTouched() = runTest {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = "{not json" }
        assertFalse(linkVersions(MatchLogStore(ds), teams(now), history(first)))
        assertEquals("{not json", ds.data.first()[key])
    }
}
