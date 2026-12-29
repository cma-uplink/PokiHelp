package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.ShiftNote
import app.pokihelp.core.domain.brain.ShiftSnapshot
import app.pokihelp.core.domain.brain.metaShiftNote
import app.pokihelp.core.domain.brain.recordShift
import app.pokihelp.core.domain.brain.shiftFix
import app.pokihelp.core.domain.brain.shiftSnapshot
import app.pokihelp.core.domain.brain.threatSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The note's label (coach item 6). */
internal const val META_SHIFT = "Meta shift"

/** One file for every team's snapshots, under no-backup files (it is rebuilt from the next data day). */
private val shiftLock = Mutex()

private suspend fun recordInStore(dir: File, teamId: String, now: app.pokihelp.core.domain.brain.ShiftSnapshot) = shiftLock.withLock {
    withContext(Dispatchers.IO) {
        val file = File(dir, "meta-shift.txt")
        val lines = runCatching { file.readLines() }.getOrDefault(emptyList())
        val (out, prev) = recordShift(lines, teamId, now)
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "meta-shift.txt.tmp")
            tmp.writeText(out.joinToString("\n"))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
        prev
    }
}

/** What the card shows: the note and, for a drop, the fix once found ([fixing] while it is looked for). */
internal data class ShiftShown(val note: ShiftNote, val fix: Change?, val fixing: Boolean)

/**
 * The meta shift note for the Summary (coach item 6): when live data has a new day and the saved team's score moved by at least
 * SHIFT_MIN since the last day it was seen, the change, the cause in duel terms, and for a drop one suggested fix. Null without live
 * data, before a second day, or for an edited team.
 */
@Composable
internal fun rememberMetaShift(b: DefaultTeamBrain?, teamId: String, slots: List<TeamSlot>): ShiftShown? {
    val dir = File(LocalContext.current.noBackupFilesDir, "coach")
    val day = b?.context?.threatSource()?.liveUpdated?.take(10)
    val shown by produceState<ShiftShown?>(null, b, teamId, slots, day) {
        value = null
        if (b == null || day == null || slots.count { it.speciesId != null } < 4) return@produceState
        val now = withContext(Dispatchers.Default) { runCatching { shiftSnapshot(b, slots, day) }.getOrNull() } ?: return@produceState
        val prev = recordInStore(dir, teamId, now)
        val note = withContext(Dispatchers.Default) { runCatching { metaShiftNote(b, slots, prev, now) }.getOrNull() } ?: return@produceState
        value = ShiftShown(note, null, note.delta < 0)
        if (note.delta < 0) {
            val ctx = currentCoroutineContext()
            val fix = withContext(Dispatchers.Default) { runCatching { shiftFix(b, slots, note) { ctx.ensureActive() } }.getOrNull() }
            value = ShiftShown(note, fix, false)
        }
    }
    return shown
}
