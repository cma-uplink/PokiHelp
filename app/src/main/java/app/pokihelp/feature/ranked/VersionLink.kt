package app.pokihelp.feature.ranked

import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Matches without a version key get the one [known] has for their team hash. Nothing else changes; a second run changes nothing. */
fun withVersionKeys(matches: List<MatchRecord>, known: Map<String, String>): List<MatchRecord> = matches.map { m ->
    if (m.versionKey.isNotBlank() || m.teamHash.isBlank()) m else known[m.teamHash]?.let { m.copy(versionKey = it) } ?: m
}

/**
 * Matches saved before the version key existed know only the hash of their exact six, and the version behind it is found in the
 * team's history. The history keeps the newest versions and goes with its team, so the key is written into the match once, while
 * the version is still there. One edit of the log: interrupted, it leaves the log as it was, and the next app start does it.
 * False when the log or the history couldn't be read or written.
 */
suspend fun linkVersions(matches: MatchLogStore, teams: Flow<TeamsState>, history: TeamHistoryStore): Boolean = withContext(Dispatchers.Default) {
    try {
        val log = matches.state.first()
        if (log.error) return@withContext false
        if (log.matches.none { it.versionKey.isBlank() && it.teamHash.isNotBlank() }) return@withContext true
        val saved = history.all(null)
        // A version that can't be read any more never will be: only a history that gave nothing at all is tried again.
        val read = saved.complete || saved.versions.isNotEmpty()
        val six = teams.first().teams.map { it.slots } + saved.versions.values.flatten().map { it.team.slots }
        val known = knownVersions(six, log.matches)
        if (withVersionKeys(log.matches, known) == log.matches) return@withContext read
        matches.update { withVersionKeys(it, known) } && read
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}
