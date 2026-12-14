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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** Six full sets are about 2,000 characters; far more is not one team. */
const val INCOMING_MAX_CHARS = 20_000
private const val PASTE_MAX_BYTES = 100_000L

const val NOT_A_TEAM = "This isn't a Showdown team. Share a team's Showdown text or a pokepast.es link."

/** What a share or link handed us. */
sealed interface Incoming {
    data class TeamFound(val result: ImportResult) : Incoming
    /** A pokepast.es paste; [rawUrl] is always https://pokepast.es/<id>/raw, built by us. */
    data class PasteLink(val rawUrl: String) : Incoming
    data class NotATeam(val message: String) : Incoming
}

// Host must follow "://" directly (www. allowed) and end at "/", so look-alikes such as pokepast.es.example.com don't match.
private val PASTE_LINK = Regex("""https?://(?:www\.)?pokepast\.es/([A-Za-z0-9]{1,64})(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)

/** The raw-text URL of the first pokepast.es paste link in [text], or null. */
fun pokepasteRawUrl(text: String): String? = PASTE_LINK.find(text)?.groupValues?.get(1)?.let { "https://pokepast.es/$it/raw" }

/** [readTeam] parses the text and returns null when it holds no Pokémon we know. Order: size, team text, then a paste link. */
fun classifyIncoming(text: String?, readTeam: (String) -> ImportResult?): Incoming {
    if (text.isNullOrBlank()) return Incoming.NotATeam(NOT_A_TEAM)
    if (text.length > INCOMING_MAX_CHARS) return Incoming.NotATeam("That text is too long to be one team.")
    readTeam(text)?.let { return Incoming.TeamFound(it) }
    pokepasteRawUrl(text)?.let { return Incoming.PasteLink(it) }
    return Incoming.NotATeam(NOT_A_TEAM)
}

fun readShowdownTeam(text: String, data: GameData): ImportResult? = parseShowdownTeam(text, data).takeIf { it.slots.isNotEmpty() }

/** A new team from a parsed paste: its own name unless taken ("copy" then), else "Team N"; empty slots fill it to six. */
fun teamFromImport(result: ImportResult, id: String, names: List<String>): Team {
    val name = result.name?.takeIf { it !in names } ?: result.name?.let { copyName(it, names) } ?: newTeamName(names)
    return Team(id, name, result.slots.take(TEAM_SIZE) + List(TEAM_SIZE - result.slots.size.coerceAtMost(TEAM_SIZE)) { TeamSlot() })
}

/** The text of a share (ACTION_SEND) or link (ACTION_VIEW), or null. Another app's extras are read defensively. */
fun incomingText(intent: Intent?): String? {
    intent ?: return null
    if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null // reopened from Recents: already handled
    return runCatching {
        when (intent.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
    }.getOrNull()
}

sealed interface PasteFetch {
    data class Text(val text: String) : PasteFetch
    data object NotFound : PasteFetch
    data object Failed : PasteFetch
}

/** GETs [url] on the IO dispatcher; the body is capped so a huge response can't fill memory. */
suspend fun fetchPaste(http: OkHttpClient, url: String): PasteFetch = withContext(Dispatchers.IO) {
    try {
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            when {
                r.code == 404 -> PasteFetch.NotFound
                !r.isSuccessful -> PasteFetch.Failed
                else -> {
                    val src = r.body.source()
                    src.request(PASTE_MAX_BYTES + 1)
                    if (src.buffer.size > PASTE_MAX_BYTES) PasteFetch.Failed else PasteFetch.Text(src.buffer.readUtf8())
                }
            }
        }
    } catch (e: IOException) {
        PasteFetch.Failed
    } catch (e: IllegalArgumentException) {
        PasteFetch.Failed
    }
}

sealed interface IncomingState {
    data object Idle : IncomingState
    data object Loading : IncomingState
    data class Preview(val result: ImportResult, val pokemon: List<Species>, val saveFailed: Boolean = false) : IncomingState
    /** [retry] is the text to try again with, for network failures. */
    data class Problem(val title: String, val message: String, val retry: String? = null) : IncomingState
}

/** Turns shared text and pokepast.es links into an import preview. Activity-scoped, so a share arriving anywhere in the app lands here. */
class IncomingTeamViewModel(
    private val data: GameData,
    private val incoming: MutableStateFlow<String?>,
    private val store: TeamsStore,
    private val fetch: suspend (String) -> PasteFetch,
) : ViewModel() {
    private val _state = MutableStateFlow<IncomingState>(IncomingState.Idle)
    val state: StateFlow<IncomingState> = _state.asStateFlow()
    private var job: Job? = null
    private var importing = false

    init {
        viewModelScope.launch { incoming.filterNotNull().collect { incoming.value = null; handle(it) } }
    }

    private fun readTeam(text: String) = readShowdownTeam(text, data)

    private fun preview(r: ImportResult) =
        IncomingState.Preview(r, r.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get) })

    private fun handle(text: String) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = when (val c = withContext(Dispatchers.Default) { classifyIncoming(text, ::readTeam) }) {
                is Incoming.TeamFound -> preview(c.result)
                is Incoming.NotATeam -> IncomingState.Problem("Not a team", c.message)
                is Incoming.PasteLink -> {
                    _state.value = IncomingState.Loading
                    when (val f = fetch(c.rawUrl)) {
                        is PasteFetch.Text -> withContext(Dispatchers.Default) { f.text.takeIf { it.length <= INCOMING_MAX_CHARS }?.let(::readTeam) }
                            ?.let(::preview) ?: IncomingState.Problem("Not a team", "That paste isn't a Showdown team.")
                        PasteFetch.NotFound -> IncomingState.Problem("Paste not found", "That pokepast.es paste wasn't found. It may have been deleted.")
                        PasteFetch.Failed -> IncomingState.Problem(
                            "Couldn't get the paste", "Couldn't reach pokepast.es. Check your connection, then try again.", retry = text,
                        )
                    }
                }
            }
        }
    }

    fun retry() { (_state.value as? IncomingState.Problem)?.retry?.let(::handle) }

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
