package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.ShiftNote
import app.pokihelp.core.domain.brain.metaShiftNote
import app.pokihelp.core.domain.brain.recordShift
import app.pokihelp.core.domain.brain.shiftFix
import app.pokihelp.core.domain.brain.shiftHead
import app.pokihelp.core.domain.brain.shiftSnapshot
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.meta.dateText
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
 * The meta shift note on the Summary (coach item 6): when live data has a new day and the saved team's score moved by at least
 * SHIFT_MIN since the last day it was seen, the change, the cause in duel terms, and for a drop one suggested fix with "Apply fix"
 * (one Undo step through [onApply]). Nothing without live data, before a second day, or for an edited team.
 */
@Composable
internal fun MetaShiftCard(b: DefaultTeamBrain?, teamId: String, slots: List<TeamSlot>, onApply: (List<TeamSlot>) -> Unit) {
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
    val s = shown ?: return
    MetaShiftBody(s, "Live ranks: ${b?.context?.threatSource()?.line.orEmpty()}") { c ->
        onApply(slots.mapIndexed { i, slot -> if (i == c.slot) c.apply(slot) else slot })
    }
}

/** The card without the brain, for screenshots. */
@Composable
internal fun MetaShiftBody(s: ShiftShown, source: String, onApply: (Change) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val drop = s.note.delta < 0
    PixelCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            StatusMark(if (drop) StatusTone.WARN else StatusTone.GOOD)
            Text("$META_SHIFT: score ${shiftHead(s.note) { dateText(it) }}", Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(s.note.cause, style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
        when {
            s.fixing -> Text("Looking for a fix…", style = t.body, color = muted)
            s.fix != null -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // A fix that names the cause answers it; else it is said plainly that the best change found is not an answer to it.
                val answers = s.note.threatName.isNotEmpty() && s.note.threatName in s.fix.reason
                val head = if (answers) "Fix: " else "No change answers ${s.note.threatName.ifEmpty { "it" }}. Best change: "
                Text(head + changeLine(s.fix), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                s.fix.reason.lineSequence().firstOrNull()?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                PixelButton(SET_FIX, { onApply(s.fix) }, Modifier.padding(top = 4.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.check, spokenText = "Apply fix: ${changeLine(s.fix)}")
            }
            drop -> Text("Improve team found no single change that wins the points back.", style = t.body, color = muted)
        }
        Text(source, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
