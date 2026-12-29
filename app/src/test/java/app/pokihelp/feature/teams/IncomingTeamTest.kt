package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.SlowStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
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
    @After fun tearDown() = releaseMain()

    private val data = RealData.data
    private val team = "=== [gen9] Rain ===\n\nGarchomp @ Life Orb\nAbility: Rough Skin\n- Earthquake\n\nIncineroar\n- Fake Out"
    private fun classify(text: String?) = classifyIncoming(text, { skippedSpeciesNames(it, data) }) { readShowdownTeam(it, data) }

    @Test fun pasteLinksParse() {
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", pokepasteRawUrl("https://pokepast.es/5c46f9ec443664cb/raw"))
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", pokepasteRawUrl("http://www.PokePast.es/5c46f9ec443664cb/"))
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", pokepasteRawUrl("My team: https://pokepast.es/5c46f9ec443664cb good luck"))
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", pokepasteRawUrl("https://pokepast.es/5c46f9ec443664cb?x=1#top"))
    }

    @Test fun lookAlikesAndOtherSitesAreNotPasteLinks() {
        listOf(
            "https://pokepast.es/", "https://pokepast.es.example.com/abc", "https://example.com/pokepast.es/abc",
            "https://evil.pokepast.es/abc", "https://pokepastes/abc", "pokepast.es/abc", "https://pokepast.es/../etc",
            "https://pokepast.es/${"a".repeat(33)}", "ftp://pokepast.es/5c46f9ec443664cb", "https://pokepast.es/create",
            "https://pokepast.es/about", "https://pokepast.es/abc", "https://pokepast.es/5c46f9ec443664zz",
        ).forEach { assertNull(it, pokepasteRawUrl(it)) }
    }

    @Test fun classification() {
        val t = classify(team) as Incoming.TeamFound
        assertEquals("Rain", t.result.name)
        assertEquals(2, t.result.slots.size)
        assertEquals(Incoming.PasteLink("https://pokepast.es/5c46f9ec443664cb/raw"), classify("https://pokepast.es/5c46f9ec443664cb"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("Hello, how are you?"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("https://example.com/team"))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("   "))
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify(null))
        assertTrue((classify(team + "\n".repeat(INCOMING_MAX_CHARS)) as Incoming.NotATeam).message.contains("too long"))
    }

    @Test fun allUnknownPokemonSaySoInsteadOfNotATeam() {
        val r = classify("Amoonguss @ Sitrus Berry\nAbility: Regenerator\n- Spore\n\nFakemon\n- Tackle") as Incoming.NotATeam
        assertEquals("None of these Pokémon are in Champions yet: Amoonguss, Fakemon.", r.message)
        val many = (1..8).joinToString("\n\n") { "Nope$it\n- Tackle" }
        assertEquals(
            "None of these Pokémon are in Champions yet: Nope1, Nope2, Nope3, Nope4, Nope5, Nope6 and 2 more.",
            (classify(many) as Incoming.NotATeam).message,
        )
    }

    @Test fun aMixOfKnownAndUnknownStillImportsTheKnown() {
        val t = classify("Garchomp\n- Earthquake\n\nFakemon\n- Tackle") as Incoming.TeamFound
        assertEquals(1, t.result.slots.size)
    }

    @Test fun chatTextWithColonsOrDashesStaysNotATeam() {
        assertEquals(Incoming.NotATeam(NOT_A_TEAM), classify("Hey, check this out!\nSee you later"))
    }

    @Test fun chattyTextAroundALinkIsTheLinkNotAMisreadTeam() {
        val link = Incoming.PasteLink("https://pokepast.es/5c46f9ec443664cb/raw")
        assertEquals(link, classify("my Garchomp team: https://pokepast.es/5c46f9ec443664cb"))
        assertEquals(link, classify("Garchomp\nhttps://pokepast.es/5c46f9ec443664cb")) // would parse as a one-Pokémon team
    }

    @Test fun intentTextIsReadDefensively() {
        val send = android.content.Intent.ACTION_SEND
        val view = android.content.Intent.ACTION_VIEW
        assertEquals("team", incomingText(send, 0, { "team" }, { null }))
        assertEquals("https://pokepast.es/x", incomingText(view, 0, { null }, { "https://pokepast.es/x" }))
        assertNull(incomingText("android.intent.action.MAIN", 0, { "x" }, { "y" }))
        assertNull(incomingText(send, 0, { throw RuntimeException("bad parcel") }, { null }))
        assertNull(incomingText(send, android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY, { "team" }, { null }))
    }

    @Test fun importedTeamsAreAlwaysSixSlotsWithAFreeName() {
        val r = readShowdownTeam(team, data)!!
        val t = teamFromImport(r, "id", listOf("Rain"))
        assertEquals("Rain copy", t.name)
        assertEquals(6, t.slots.size)
        assertEquals("Team 1", teamFromImport(r.copy(name = null), "id", emptyList()).name)
    }

    /** As the host wires it: [incoming] is consumed for the view model while the test runs. */
    private fun vm(incoming: MutableStateFlow<String?>, store: TeamsStore = TeamsStore(FlakyStore()), fetch: suspend (String) -> PasteFetch = { PasteFetch.Failed }) =
        IncomingTeamViewModel(store, fetch).also { vm -> CoroutineScope(Dispatchers.Unconfined).launch { withTimeoutOrNull(5_000) { consumeIncoming(incoming) { vm.handle(it, data) } } } }

    @Test fun aRecreatedViewModelGetsTheShareAndTheOldOneNever() = runBlocking<Unit> {
        val incoming = MutableStateFlow<String?>(null)
        val old = IncomingTeamViewModel(TeamsStore(FlakyStore())) { PasteFetch.Failed }
        val oldHost = launch(Dispatchers.Unconfined) { consumeIncoming(incoming) { old.handle(it, data) } }
        oldHost.cancel() // a data update recomposes the host with a new view model; the old collector stops
        val fresh = IncomingTeamViewModel(TeamsStore(FlakyStore())) { PasteFetch.Failed }
        val host = launch(Dispatchers.Unconfined) { consumeIncoming(incoming) { fresh.handle(it, data) } }
        incoming.value = team
        assertTrue(fresh.settled() is IncomingState.Preview)
        assertEquals(IncomingState.Idle, old.state.value)
        assertNull(incoming.value)
        host.cancel()
    }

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

    /** Teams' "Paste" hands the clipboard over as it is: with nothing in it, the sheet says so instead of nothing happening. */
    @Test fun anEmptyClipboardIsNotATeam() = runBlocking<Unit> {
        assertEquals(IncomingState.Problem(NOT_A_TEAM_TITLE, NOT_A_TEAM), vm(MutableStateFlow("")).settled())
    }

    /** A quick second tap on Import while the first is saving saves one team. */
    @Test fun aSecondTapOnImportSavesOneTeam() = runBlocking<Unit> {
        val slow = SlowStore()
        val store = TeamsStore(slow)
        val vm = vm(MutableStateFlow(team), store)
        vm.settled()
        val opened = CompletableDeferred<String>()
        vm.import { opened.complete(it) }
        vm.import { error("a second save opened a team") }
        slow.gate.complete(Unit)
        assertEquals(withTimeout(5_000) { opened.await() }, store.teams.first().teams.single().id)
    }

    @Test fun pasteLinkIsFetchedFromRawUrl() = runBlocking<Unit> {
        var asked: String? = null
        val vm = vm(MutableStateFlow("https://pokepast.es/5c46f9ec443664cb")) { asked = it; PasteFetch.Text(team) }
        assertTrue(vm.settled() is IncomingState.Preview)
        assertEquals("https://pokepast.es/5c46f9ec443664cb/raw", asked)
    }

    @Test fun failedMissingAndNonTeamPastesExplainThemselves() = runBlocking<Unit> {
        val failed = vm(MutableStateFlow("https://pokepast.es/0123456789abcdef")).settled() as IncomingState.Problem
        assertEquals("https://pokepast.es/0123456789abcdef", failed.retry)
        assertTrue("Couldn't get the paste" in failed.title + failed.message)
        val missing = vm(MutableStateFlow("https://pokepast.es/0123456789abcdef")) { PasteFetch.NotFound }.settled() as IncomingState.Problem
        assertNull(missing.retry)
        assertTrue("wasn't found" in missing.message)
        val notTeam = vm(MutableStateFlow("https://pokepast.es/0123456789abcdef")) { PasteFetch.Text("just words") }.settled() as IncomingState.Problem
        assertTrue("isn't a Showdown team" in notTeam.message)
        val other = vm(MutableStateFlow("hello")).settled() as IncomingState.Problem
        assertEquals(NOT_A_TEAM, other.message)
    }

    /** The site can't be reached: said in a few words, with the same link to try again. */
    @Test fun noConnectionSaysSoAndKeepsTheLink() = runBlocking<Unit> {
        var calls = 0
        val vm = vm(MutableStateFlow("https://pokepast.es/0123456789abcdef")) { if (calls++ == 0) PasteFetch.Offline else PasteFetch.Text(team) }
        val p = vm.settled() as IncomingState.Problem
        assertEquals(IncomingState.Problem(NO_CONNECTION_TITLE, NO_CONNECTION, "https://pokepast.es/0123456789abcdef"), p)
        vm.retry()
        assertTrue(withTimeout(5_000) { vm.state.first { it is IncomingState.Preview } } is IncomingState.Preview)
    }

    @Test fun anUnreachableSiteIsNoConnectionNotAFailedPaste() = runBlocking<Unit> {
        val http = okhttp3.OkHttpClient.Builder().addInterceptor { throw java.io.IOException("no route") }.build()
        assertEquals(PasteFetch.Offline, fetchPaste(http, "https://pokepast.es/0123456789abcdef/raw"))
    }

    @Test fun aNewNameIsTheOneImported() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore())
        val vm = vm(MutableStateFlow(team), store)
        vm.settled()
        vm.rename("  My rain  ")
        assertEquals("My rain", (vm.state.value as IncomingState.Preview).result.name)
        val opened = CompletableDeferred<String>()
        vm.import { opened.complete(it) }
        withTimeout(5_000) { opened.await() }
        assertEquals("My rain", store.teams.first().teams.first().name)
    }

    @Test fun retryRefetches() = runBlocking<Unit> {
        var calls = 0
        val vm = vm(MutableStateFlow("https://pokepast.es/0123456789abcdef")) { if (calls++ == 0) PasteFetch.Failed else PasteFetch.Text(team) }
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
