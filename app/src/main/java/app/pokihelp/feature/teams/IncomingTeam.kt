package app.pokihelp.feature.teams

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.feature.teams.share.decodeTeamCode
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Six full sets are about 2,000 characters; far more is not one team. */
const val INCOMING_MAX_CHARS = 20_000
private const val PASTE_MAX_BYTES = 100_000L

const val NOT_A_TEAM_TITLE = "This is not a team"
const val NOT_A_TEAM = "Paste Showdown text or a team code"
const val NO_CONNECTION_TITLE = "No connection"
const val NO_CONNECTION = "A link needs the internet, a code does not"

/** What a share or link handed us. */
sealed interface Incoming {
    data class TeamFound(val result: ImportResult) : Incoming
    /** A pokepast.es paste; [rawUrl] is always https://pokepast.es/<id>/raw, built by us. */
    data class PasteLink(val rawUrl: String) : Incoming
    data class NotATeam(val message: String) : Incoming
}

// Host must follow "://" directly (www. allowed) and end at "/", so look-alikes such as pokepast.es.example.com don't match.
// Paste ids are hex (16 characters today); 8 to 32 allows for others, and keeps pages like /create and /about out.
private val PASTE_LINK = Regex("""https?://(?:www\.)?pokepast\.es/([0-9a-f]{8,32})(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)

/** The raw-text URL of the first pokepast.es paste link in [text], or null. */
fun pokepasteRawUrl(text: String): String? = PASTE_LINK.find(text)?.groupValues?.get(1)?.let { "https://pokepast.es/$it/raw" }

/**
 * [readTeam] parses the text and returns null when it holds no Pokémon we know. Order: a Bitto QR code is unpacked
 * (once, here), then size, a paste link, then team text: chatty text around a link ("my Garchomp team: <link>") is the
 * link, never a misread team.
 */
fun classifyIncoming(raw: String?, unknownNames: (String) -> List<String> = { emptyList() }, readTeam: (String) -> ImportResult?): Incoming {
    if (raw.isNullOrBlank()) return Incoming.NotATeam(NOT_A_TEAM)
    val tooLong = Incoming.NotATeam("That text is too long to be one team.")
    if (raw.length > INCOMING_MAX_CHARS) return tooLong
    val text = decodeTeamCode(raw) ?: return Incoming.NotATeam(NOT_A_TEAM)
    if (text.length > INCOMING_MAX_CHARS) return tooLong
    pokepasteRawUrl(text)?.let { return Incoming.PasteLink(it) }
    readTeam(text)?.let { return Incoming.TeamFound(it) }
    return Incoming.NotATeam(noneInGameMessage(unknownNames(text)) ?: NOT_A_TEAM)
}

private const val MAX_NAMES_SHOWN = 6

/** "None of these Pokémon are in Champions yet: A, B and 2 more.", or null when there are no names. */
internal fun noneInGameMessage(names: List<String>): String? {
    if (names.isEmpty()) return null
    val shown = names.take(MAX_NAMES_SHOWN).joinToString(", ")
    val more = names.size - MAX_NAMES_SHOWN
    return "None of these Pokémon are in Champions yet: $shown" + if (more > 0) " and $more more." else "."
}

// shortcut: a single bare name ("Amoonguss") has no set lines, so it still reads as not a team; fine for real shares.
private val SET_LINE = Regex("""(?m)^\s*(- |Ability:|EVs:)|^[^\n]* @ """)
private val SKIPPED = Regex("""^Skipped "(.*)": not a Pokémon""")

/** Names of the Pokémon in Showdown-looking [text] that the game data doesn't have; empty if the text has no set lines. */
fun skippedSpeciesNames(text: String, data: GameData): List<String> =
    if (!SET_LINE.containsMatchIn(text)) emptyList()
    else parseShowdownTeam(text, data).notes.mapNotNull { SKIPPED.find(it)?.groupValues?.get(1) }.distinct()

fun readShowdownTeam(text: String, data: GameData): ImportResult? = parseShowdownTeam(text, data).takeIf { it.slots.isNotEmpty() }

/** What "Paste team" reads: a team code (unpacked first) or Showdown text; null when it holds no Pokémon we know. */
fun readPastedTeam(raw: String, data: GameData): ImportResult? = decodeTeamCode(raw)?.let { readShowdownTeam(it, data) }

/** A new team from a parsed paste: its own name unless taken ("copy" then), else "Team N"; empty slots fill it to six. */
fun teamFromImport(result: ImportResult, id: String, names: List<String>): Team {
    val name = result.name?.takeIf { it !in names } ?: result.name?.let { copyName(it, names) } ?: newTeamName(names)
    return Team(id, name, result.slots.take(TEAM_SIZE) + List(TEAM_SIZE - result.slots.size.coerceAtMost(TEAM_SIZE)) { TeamSlot() })
}

/** The text of a share (ACTION_SEND) or link (ACTION_VIEW), or null. */
fun incomingText(intent: Intent?): String? =
    intent?.let { incomingText(it.action, it.flags, { it.getCharSequenceExtra(Intent.EXTRA_TEXT) }, { it.dataString }) }

/** Split from the Intent so it can be unit tested. Another app's extras are read defensively: a bad parcel throws. */
internal fun incomingText(action: String?, flags: Int, extraText: () -> CharSequence?, dataString: () -> String?): String? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null // reopened from Recents: already handled
    return runCatching {
        when (action) {
            Intent.ACTION_SEND -> extraText()?.toString()
            Intent.ACTION_VIEW -> dataString()
            else -> null
        }
    }.getOrNull()
}

/**
 * Hands each incoming text to [handle] once, clearing it so no other collector (or a later one) sees it again.
 */
suspend fun consumeIncoming(incoming: MutableStateFlow<String?>, handle: (String) -> Unit) =
    incoming.filterNotNull().collect { incoming.value = null; handle(it) }

sealed interface PasteFetch {
    data class Text(val text: String) : PasteFetch
    data object NotFound : PasteFetch
    /** The site wasn't reached. */
    data object Offline : PasteFetch
    data object Failed : PasteFetch
}

/**
 * GETs [url] on OkHttp's own threads. Redirects are not followed, so only pokepast.es is ever read; cancelling the
 * coroutine (Cancel, a newer share) cancels the call; the body is capped so a huge response can't fill memory.
 */
suspend fun fetchPaste(http: OkHttpClient, url: String): PasteFetch {
    val call = try {
        http.newBuilder().followRedirects(false).followSslRedirects(false).build().newCall(Request.Builder().url(url).build())
    } catch (e: IllegalArgumentException) {
        return PasteFetch.Failed
    }
    return suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resume(PasteFetch.Offline)
            override fun onResponse(call: Call, response: Response) = cont.resume(
                try { response.use(::readPaste) } catch (e: IOException) { PasteFetch.Failed },
            )
        })
    }
}

private fun readPaste(r: Response): PasteFetch = when {
    r.code == 404 -> PasteFetch.NotFound
    !r.isSuccessful -> PasteFetch.Failed // a redirect lands here too
    else -> {
        val src = r.body.source()
        src.request(PASTE_MAX_BYTES + 1)
        if (src.buffer.size > PASTE_MAX_BYTES) PasteFetch.Failed else PasteFetch.Text(src.buffer.readUtf8())
    }
}

sealed interface IncomingState {
    data object Idle : IncomingState
    data object Loading : IncomingState
    data class Preview(val result: ImportResult, val pokemon: List<Species>, val saveFailed: Boolean = false) : IncomingState
    /** [retry] is the text to try again with, for network failures. */
    data class Problem(val title: String, val message: String, val retry: String? = null) : IncomingState
}

/**
 * Turns shared text and pokepast.es links into an import preview. Activity-scoped with one fixed key, so a game-data
 * update doesn't leave an older copy behind; the host feeds it through [consumeIncoming] while it is on screen.
 */
class IncomingTeamViewModel(
    private val store: TeamsStore,
    private val fetch: suspend (String) -> PasteFetch,
) : ViewModel() {
    private val _state = MutableStateFlow<IncomingState>(IncomingState.Idle)
    val state: StateFlow<IncomingState> = _state.asStateFlow()
    /** What a scan started for this preview read; kept here so it survives a rotation. The app-wide preview uses its own flow. */
    val scanned = MutableStateFlow<String?>(null)
    private var job: Job? = null
    private var importing = false
    private var last: Pair<String, GameData>? = null // for Try again

    /** Shows the preview, or why there is none, for [text] read against [data] (the newest game data). */
    fun handle(text: String, data: GameData) {
        last = text to data
        fun readTeam(t: String) = readShowdownTeam(t, data)
        fun preview(r: ImportResult) = IncomingState.Preview(r, r.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get) })
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = when (val c = withContext(Dispatchers.Default) { classifyIncoming(text, { skippedSpeciesNames(it, data) }, ::readTeam) }) {
                is Incoming.TeamFound -> preview(c.result)
                is Incoming.NotATeam -> IncomingState.Problem(NOT_A_TEAM_TITLE, c.message)
                is Incoming.PasteLink -> {
                    _state.value = IncomingState.Loading
                    when (val f = fetch(c.rawUrl)) {
                        is PasteFetch.Text -> withContext(Dispatchers.Default) { f.text.takeIf { it.length <= INCOMING_MAX_CHARS }?.let(::readTeam) }
                            ?.let(::preview) ?: IncomingState.Problem(NOT_A_TEAM_TITLE, "That paste isn't a Showdown team.")
                        PasteFetch.NotFound -> IncomingState.Problem("Paste not found", "That pokepast.es paste wasn't found. It may have been deleted.")
                        PasteFetch.Offline -> IncomingState.Problem(NO_CONNECTION_TITLE, NO_CONNECTION, retry = text)
                        PasteFetch.Failed -> IncomingState.Problem("Couldn't get the paste", "pokepast.es didn't send it.", retry = text)
                    }
                }
            }
        }
    }

    /** Changes the previewed team's name before it is imported; a blank one keeps the old. */
    fun rename(name: String) {
        val p = _state.value as? IncomingState.Preview ?: return
        if (name.isNotBlank()) _state.value = p.copy(result = p.result.copy(name = name.trim()))
    }

    fun retry() {
        if ((_state.value as? IncomingState.Problem)?.retry == null) return
        last?.let { (text, data) -> handle(text, data) }
    }

    fun dismiss() { job?.cancel(); _state.value = IncomingState.Idle }

    /** Saves the previewed team at the top of My Teams, then [onOpen] gets its id. A failed save keeps the preview. */
    fun import(onOpen: (String) -> Unit) {
        val p = _state.value as? IncomingState.Preview ?: return
        if (importing) return
        importing = true
        val id = UUID.randomUUID().toString()
        viewModelScope.launch {
            try {
                val ok = try { store.update { listOf(teamFromImport(p.result, id, it.map(Team::name))) + it } }
                    catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                if (ok) { _state.value = IncomingState.Idle; onOpen(id) } else _state.value = p.copy(saveFailed = true)
            } finally {
                importing = false
            }
        }
    }
}
