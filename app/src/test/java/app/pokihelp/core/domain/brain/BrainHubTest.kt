package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.sample.MetaTeam
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BrainHubTest {
    private val data = RealData.data
    private val meta = listOf(MetaTeam("Sun", emptyList()))

    @Test fun brainCarriesOwnedFormatAndMetaTeamsAndIsShared() = runBlocking {
        val owned = MutableStateFlow(CollectionState(listOf(OwnedEntry("garchomp"))))
        val hub = BrainHub(owned, flowOf(BattleFormat.SINGLES), flowOf(meta))
        val a = hub.brains(data).first()
        assertEquals(BrainContext(data, false, listOf(OwnedEntry("garchomp")), meta), a.context)
        assertSame("same inputs, same brain", a, hub.brains(data).first())
        owned.value = CollectionState(listOf(OwnedEntry("garchomp"), OwnedEntry("incineroar")))
        val b = hub.brains(data).first()
        assertNotSame(a, b)
        assertEquals(2, b.context.owned.size)
    }

    @Test fun ownedChangeGivesANewBrainToACollector() = runBlocking {
        val owned = MutableStateFlow(CollectionState(emptyList()))
        val hub = BrainHub(owned, flowOf(BattleFormat.DOUBLES), flowOf(meta))
        val two = async { hub.brains(data).take(2).toList() }
        while (owned.subscriptionCount.value == 0) yield()
        owned.value = CollectionState(listOf(OwnedEntry("garchomp")))
        val (first, second) = two.await()
        assertEquals(emptyList<OwnedEntry>(), first.context.owned)
        assertEquals(listOf(OwnedEntry("garchomp")), second.context.owned)
    }

    @Test fun aNewMetaTeamsListGivesANewBrain() = runBlocking {
        val teams = MutableStateFlow(meta)
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), teams)
        val two = async { hub.brains(data).take(2).toList() }
        while (teams.subscriptionCount.value == 0) yield()
        teams.value = listOf(MetaTeam("1st · Cup", emptyList()))
        val (first, second) = two.await()
        assertEquals(meta, first.context.metaTeams)
        assertEquals(listOf("1st · Cup"), second.context.metaTeams.map { it.name })
    }

    @Test fun metaTeamsTheDataCantUseAreDropped() = runBlocking {
        val bad = MetaTeam("Bad", listOf(app.pokihelp.core.data.TeamSlot("missingno")))
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(meta + bad))
        assertEquals(meta, hub.brains(data).first().context.metaTeams)
    }

    @Test fun failingSourcesFallBackToDoublesAndNoMetaTeams() = runBlocking {
        val hub = BrainHub(
            flowOf(CollectionState(emptyList(), error = true)),
            flow { throw IOException("settings unreadable") },
            flow { throw IllegalStateException("bad sample file") },
        )
        val c = hub.brains(data).first().context
        assertTrue(c.doubles)
        assertEquals(emptyList<MetaTeam>(), c.metaTeams)
        assertFalse(c.owned.isNotEmpty())
    }

    @Test fun threatsFollowTheFormat() = runBlocking {
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.SINGLES), flowOf(meta)) { _, doubles -> flowOf(BrainThreats(emptyList(), "T-$doubles", "", false)) }
        assertEquals("T-false", hub.brains(data).first().context.threats!!.short)
    }

    @Test fun aNewThreatSourceGivesANewBrain() = runBlocking {
        val source = MutableStateFlow(BrainThreats(emptyList(), "Limitless top 8", "", false))
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(meta)) { _, _ -> source }
        val two = async { hub.brains(data).take(2).toList() }
        while (source.subscriptionCount.value == 0) yield()
        source.value = BrainThreats(emptyList(), "Battle Data top 12", "", false, liveUpdated = "2026-12-22")
        val (first, second) = two.await()
        assertEquals("Limitless top 8", first.context.threats!!.short)
        assertEquals("Battle Data top 12", second.context.threats!!.short)
    }

    private val now = 100 * 86_400_000L
    private fun lost(i: Int, foe: String) = MatchRecord("l$i", now, BattleFormat.DOUBLES, MatchResult.LOSS, oppPreview = listOf(foe))
    private val games = List(5) { lost(it, "sneasler") } + List(5) { lost(it + 5, "kingambit").copy(result = MatchResult.WIN) }

    @Test fun aSavedMatchGivesANewBrainWithItsWeights() = runBlocking {
        val log = MutableStateFlow(games.drop(1))
        val asked = ArrayList<Collection<String>>()
        val hub = BrainHub(
            flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(meta), games = log, now = { now },
            foeSets = { _, _, ids -> asked += ids; listOf(TeamSlot("sneasler")) },
        )
        val first = hub.brains(data).first()
        log.value = games
        val second = hub.brains(data).first()
        assertEquals("nine games teach nothing: the plain context", BrainContext(data, true, emptyList(), meta), first.context)
        assertEquals(mapOf("sneasler" to 1.5), second.context.learned)
        assertEquals(listOf(setOf("sneasler")), asked.map { it.toSet() })
        assertSame("the duels are kept", (first as DefaultTeamBrain).duels, (second as DefaultTeamBrain).duels)
    }

    @Test fun anUnreadableMatchLogTeachesNothing() = runBlocking {
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(meta), games = flow { throw IOException("log unreadable") })
        assertEquals(BrainContext(data, true, emptyList(), meta), hub.brains(data).first().context)
    }
}
