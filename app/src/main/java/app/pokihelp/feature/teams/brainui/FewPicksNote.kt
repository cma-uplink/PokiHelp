package app.pokihelp.feature.teams.brainui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.fewPicksLine
import app.pokihelp.ui.LocalAppContainer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest

/** Said before a build when the "Don't suggest" list leaves fewer than six Pokémon to pick from. */
@Composable
internal fun FewPicksNote(data: GameData) {
    if (LocalInspectionMode.current) return // screenshots draw without the app
    val container = LocalAppContainer.current
    val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val line = remember(brain) { brain?.let(::fewPicksLine) } ?: return
    FewPicksLine(line)
}

/** The note itself: a tap opens the list, where blocks are lifted. */
@Composable
internal fun FewPicksLine(line: String, onOpen: () -> Unit = LocalDontSuggest.current?.openList ?: {}) =
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open the $DONT_SUGGEST list", onClick = onOpen), contentAlignment = Alignment.CenterStart) {
        ReasonLine(Reason("few-picks", line), oneLine = false)
    }
