package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.statusGlyph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SixRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.ranked.FULL_TOO_OLD
import app.pokihelp.feature.ranked.MATCH_NOTE_MAX

// The end of a game and of a set: the result, the rating and a note, then where the set stands.

/** "End game 1", or "End game" in a single battle. */
internal fun endTitle(s: TrackerSession): String = if (s.bestOf3) "End game ${s.gameNumber}" else "End game"

/** A rating as it is typed: at most five digits. */
internal fun ratingTyped(text: String): String = text.filter { it.isDigit() }.take(5)

/**
 * K5 and K5c: result, rating and note. Nothing is chosen unless the field already shows who won. It keeps its text until the save worked;
 * a full log says so and the battle stays on the phone.
 */
@Composable
internal fun EndGameSheet(data: GameData, st: TrackerState, state: EndState, lastRating: Int?, onSave: (MatchResult, String, Int?, Boolean) -> Unit, onMatchLog: () -> Unit, onDismiss: () -> Unit) {
    val s = st.session
    val results = MatchResult.entries
    var picked by rememberSaveable(s.id, s.gameNumber) { mutableStateOf(shownResult(s, st.read)) }
    var rating by rememberSaveable(s.id, s.gameNumber) { mutableStateOf<String?>(null) }
    var note by rememberSaveable(s.id, s.gameNumber) { mutableStateOf("") }
    val rated = rating ?: lastRating?.toString().orEmpty()
    fun save(dropOldest: Boolean) { picked?.let { onSave(it, note, rated.toIntOrNull(), dropOldest) } }
    val full = state == EndState.ConfirmDrop || (state as? EndState.Failed)?.message == FULL_TOO_OLD
    PixelBottomSheet(onDismiss, title = endTitle(s)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            if (full) {
                SheetStatus(StatusTone.WARN, "The match log is full", "This game is not saved yet")
                TwoButtons("Open match log", onMatchLog, "Try again", { save(false) })
                // Only where the oldest match may go: a battle older than every saved one would be the one to drop.
                if (state == EndState.ConfirmDrop) PixelButton("Replace the oldest match", { save(true) }, Modifier.padding(top = 8.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Save and remove your oldest match")
                return@Column
            }
            val foes = s.oppPreview.map { it?.let(data.speciesById::get) }
            if (foes.any { it != null }) SixRow(Modifier.padding(bottom = 12.dp)) { i ->
                val sp = foes.getOrNull(i)
                if (sp == null) Box(Modifier.size(48.dp)) else SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, contentDescription = displayName(sp))
            }
            SegmentedControl(results.map { it.label }, picked?.let(results::indexOf) ?: -1, { picked = results[it] }, Modifier.fillMaxWidth())
            PixelTextField(rated, { rating = ratingTyped(it) }, "Rating (optional)", modifier = Modifier.padding(top = 12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            PixelTextField(note, { note = it.take(MATCH_NOTE_MAX) }, "Note (optional)", modifier = Modifier.padding(top = 12.dp))
            (state as? EndState.Failed)?.let { HonestyNote(it.message) }
            PixelButton(
                "Save to the match log", { save(false) }, Modifier.padding(top = 16.dp).fillMaxWidth(), enabled = picked != null && state != EndState.Saving,
                disabledReason = if (picked == null) "Choose Win, Loss or Tie" else null, loading = state == EndState.Saving,
            )
        }
    }
}

/** A mark, what happened, and a line about it; with [onClick] the row opens something. */
@Composable
private fun SheetStatus(tone: StatusTone, title: String, line: String, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open the match", onClick = onClick) else Modifier.semantics(mergeDescendants = true) {}),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    statusGlyph(tone)?.let { PixelGlyph(it, tint = statusInk(tone), scale = 1.5f) }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.pokiType.cardTitle)
        Text(line, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (onClick != null) PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TwoButtons(left: String, onLeft: () -> Unit, right: String, onRight: () -> Unit, modifier: Modifier = Modifier) = Row(modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    PixelButton(left, onLeft, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
    PixelButton(right, onRight, Modifier.weight(1f))
}

/** Game 1, 2 and 3 with their results. */
@Composable
private fun GameResults(s: TrackerSession) = Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    repeat(3) { i ->
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Game ${i + 1}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val r = s.games.getOrNull(i)?.result
            if (r != null) StatusBadge(r.label, when (r) { MatchResult.WIN -> StatusTone.GOOD; MatchResult.LOSS -> StatusTone.BAD; MatchResult.TIE -> StatusTone.NEUTRAL }, Modifier.fillMaxWidth())
            else Text("Not played", Modifier.heightIn(min = 24.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** K5a: the game is saved and the set goes on. */
@Composable
internal fun SetSheet(s: TrackerSession, onEndSet: () -> Unit, onNextGame: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = setTitle(s, ended = false)) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        SheetStatus(StatusTone.GOOD, "Saved", setLine(s))
        GameResults(s)
        TwoButtons("End set", onEndSet, "Next game", onNextGame)
    }
}

/** K5b: the set is over. */
@Composable
internal fun SetEndSheet(s: TrackerSession, onMatchLog: () -> Unit, onDone: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = setTitle(s, ended = true)) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        SheetStatus(StatusTone.GOOD, "Saved", setLine(s))
        GameResults(s)
        TwoButtons("Match log", onMatchLog, "Done", onDone)
    }
}

/** A single battle is saved: its line opens the match, "New battle" starts over. */
@Composable
internal fun SavedSheet(r: SavedResult, onOpenMatch: () -> Unit, onDone: () -> Unit, onNew: () -> Unit) = PixelBottomSheet(onNew, title = "Battle ended") {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        SheetStatus(StatusTone.GOOD, "Saved", listOfNotNull(r.result.label, r.battle.teamName.ifBlank { null }).joinToString(" · "), onOpenMatch)
        TwoButtons("Done", onDone, "New battle", onNew)
    }
}

/** While the sheet over a saved game is closed, its two buttons stand where the log bar was. */
@Composable
internal fun SavedBar(s: TrackerSession, onEndSet: () -> Unit, onNextGame: () -> Unit, onSetEnd: () -> Unit) = BottomActionBar {
    if (setOver(s)) PixelButton("End set", onSetEnd, Modifier.weight(1f))
    else {
        PixelButton("End set", onEndSet, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
        PixelButton("Next game", onNextGame, Modifier.weight(1f))
    }
}
