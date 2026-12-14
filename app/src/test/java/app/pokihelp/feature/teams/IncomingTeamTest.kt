package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IncomingTeamTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = Dispatchers.resetMain()

    private val data = RealData.data
    private val team = "=== [gen9] Rain ===\n\nGarchomp @ Life Orb\nAbility: Rough Skin\n- Earthquake\n\nIncineroar\n- Fake Out"
    private fun classify(text: String?) = classifyIncoming(text) { readShowdownTeam(it, data) }

    @Test fun pasteLinksParse() {
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", pokepasteRawUrl("https://pokepast.es/5c46f9ec443664cb"))
        assertEquals("https://pokepast.es/abc123/raw", pokepasteRawUrl("https://pokepast.es/abc123/raw"))
        assertEquals("https://pokepast.es/abc123/raw", pokepasteRawUrl("http://www.PokePast.es/abc123/"))
        assertEquals("https://pokepast.es/abc123/raw", pokepasteRawUrl("My team: https://pokepast.es/abc123 good luck"))
        assertEquals("https://pokepast.es/abc123/raw", pokepasteRawUrl("https://pokepast.es/abc123?x=1#top"))
    }

    @Test fun lookAlikesAndOtherSitesAreNotPasteLinks() {
        listOf(
            "https://pokepast.es/", "https://pokepast.es.example.com/abc", "https://example.com/pokepast.es/abc",
            "https://evil.pokepast.es/abc", "https://pokepastes/abc", "pokepast.es/abc", "https://pokepast.es/../etc",
            "https://pokepast.es/${"a".repeat(65)}", "ftp://pokepast.es/abc",
        ).forEach { assertNull(it, pokepasteRawUrl(it)) }
    }

    @Test fun classification() {
        val t = classify(team) as Incoming.TeamFound
        assertEquals("Rain", t.result.name)
        assertEquals(2, t.result.slots.size)
        assertEquals(Incoming.PasteLink("https://pokepast.es/abc123/raw"), classify("https://pokepast.es/abc123"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("Hello, how are you?"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("https://example.com/team"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("   "))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify(null))
        assertTrue((classify(team + "\n".repeat(INCOMING_MAX_CHARS)) as Incoming.NotATeam).message.contains("too long"))
    }

    @Test fun importedTeamsAreAlwaysSixSlotsWithAFreeName() {
        val r = readShowdownTeam(team, data)!!
        val t = teamFromImport(r, "id", listOf("Rain"))
        assertEquals("Rain copy", t.name)
        assertEquals(6, t.slots.size)
        assertEquals("Team 1", teamFromImport(r.copy(name = null), "id", emptyList()).name)
    }

    private fun vm(incoming: MutableStateFlow<String?>, store: TeamsStore = TeamsStore(FlakyStore()), fetch: suspend (String) -> PasteFetch = { PasteFetch.Failed }) =
        IncomingTeamViewModel(data, incoming, store, fetch)

    private suspend fun IncomingTeamViewModel.settled() = withTimeout(5_000) { state.first { it !is IncomingState.Idle && it !is IncomingState.Loading } }

    @Test fun sharedTeamTextPreviewsThenImportsAndOpens() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore())
        store.update { listOf(Team("x", "Mine")) }
        val incoming = MutableStateFlow<String?>(team)
        val vm = vm(incoming, store)
        val p = vm.settled() as IncomingState.Preview
        assertNull(incoming.value) // taken, so it isn't shown twice
        assertEquals(listOf("Garchomp", "Incineroar"), p.pokemon.map { it.name })
        val opened = CompletableDeferred<String>()
        vm.import { opened.complete(it) }
        val id = withTimeout(5_000) { opened.await() }
        val saved = store.teams.first().teams
        assertEquals(listOf(id, "x"), saved.map { it.id }) // on top, existing team kept
        assertEquals(IncomingState.Idle, vm.state.value)
    }

    @Test fun pasteLinkIsFetchedFromRawUrl() = runBlocking<Unit> {
        var asked: String? = null
        val vm = vm(MutableStateFlow("https://pokepast.es/abc123")) { asked = it; PasteFetch.Text(team) }
        assertTrue(vm.settled() is IncomingState.Preview)
        assertEquals("https://pokepast.es/abc123/raw", asked)
    }

    @Test fun offlineNotFoundAndNonTeamPastesExplainThemselves() = runBlocking<Unit> {
        val offline = vm(MutableStateFlow("https://pokepast.es/abc")).settled() as IncomingState.Problem
        assertEquals("https://pokepast.es/abc", offline.retry)
        assertTrue("connection" in offline.message)
        val missing = vm(MutableStateFlow("https://pokepast.es/abc")) { PasteFetch.NotFound }.settled() as IncomingState.Problem
        assertNull(missing.retry)
        assertTrue("wasn't found" in missing.message)
        val notTeam = vm(MutableStateFlow("https://pokepast.es/abc")) { PasteFetch.Text("just words") }.settled() as IncomingState.Problem
        assertTrue("isn't a Showdown team" in notTeam.message)
        val other = vm(MutableStateFlow("hello")).settled() as IncomingState.Problem
        assertEquals(NOT_A_TEAM, other.message)
    }

    @Test fun retryRefetches() = runBlocking<Unit> {
        var calls = 0
        val vm = vm(MutableStateFlow("https://pokepast.es/abc")) { if (calls++ == 0) PasteFetch.Failed else PasteFetch.Text(team) }
        assertTrue(vm.settled() is IncomingState.Problem)
        vm.retry()
        assertTrue(withTimeout(5_000) { vm.state.first { it is IncomingState.Preview } } is IncomingState.Preview)
    }

    @Test fun failedSaveKeepsThePreview() = runBlocking<Unit> {
        val vm = vm(MutableStateFlow(team), TeamsStore(FlakyStore(failWrites = 1)))
        vm.settled()
        vm.import { error("must not open") }
        assertTrue(withTimeout(5_000) { vm.state.first { (it as? IncomingState.Preview)?.saveFailed == true } } is IncomingState.Preview)
    }
}
