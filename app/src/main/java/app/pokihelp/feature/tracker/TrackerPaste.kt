package app.pokihelp.feature.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SixRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PASTE_MAX = 6_000

internal fun foundText(n: Int): String = "$n Pokémon found"

/**
 * "Paste their team": Showdown text, a team code or six names, filled from the clipboard when that holds a team. What it holds is counted as
 * it is typed. [start]: the text it opens with (null reads the clipboard).
 */
@Composable
internal fun PasteSheet(data: GameData, onUse: (PasteResult) -> Unit, start: String? = null, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Paste their team") {
    var text by rememberSaveable { mutableStateOf(start.orEmpty()) }
    var asked by rememberSaveable { mutableStateOf(start != null) }
    val clipboard = LocalClipboard.current
    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        val copied = runCatching { clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString() }.getOrNull()?.take(PASTE_MAX) ?: return@LaunchedEffect
        // A few copied words can look like names: a team has four or more.
        if (text.isEmpty() && withContext(Dispatchers.Default) { readTheirTeam(copied, data).preview.count { it != null } } >= 4) text = copied
    }
    val read by produceState<PasteResult?>(if (start != null) readTheirTeam(start, data) else null, text) { value = withContext(Dispatchers.Default) { readTheirTeam(text, data) } }
    val six = read?.preview.orEmpty()
    val found = six.count { it != null }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        PixelTextField(text, { text = it.take(PASTE_MAX) }, "Their team as text", "Showdown text, a team code, or six names", singleLine = false, minHeight = 168.dp, code = true)
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (text.isNotBlank()) {
                StatusMark(if (found > 0) StatusTone.GOOD else StatusTone.WARN)
                Column(Modifier.weight(1f)) {
                    Text(foundText(found), style = MaterialTheme.pokiType.body)
                    read?.notes.orEmpty().take(2).forEach { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        SixRow { i ->
            val sp = six.getOrNull(i)?.let(data.speciesById::get)
            if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, contentDescription = displayName(sp)) else EmptySlot(48.dp)
        }
        PixelButton("Use", { read?.let(onUse) }, Modifier.padding(top = 12.dp).fillMaxWidth(), enabled = found > 0, spokenText = "Use this team")
    }
}
