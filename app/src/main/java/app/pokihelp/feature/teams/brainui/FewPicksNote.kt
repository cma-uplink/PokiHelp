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

/** Said before a build when the "Don't suggest" list leaves fewer than six Pokémon to pick from. */
@Composable
internal fun FewPicksNote(data: GameData) {
    if (LocalInspectionMode.current) return // screenshots draw without the app
    val container = LocalAppContainer.current
    val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val line = remember(brain) { brain?.let(::fewPicksLine) } ?: return
    FewPicksLine(line)
}

/** The note itself: it wraps, as it says what to do. */
@Composable
internal fun FewPicksLine(line: String) = ReasonLine(Reason("few-picks", line), oneLine = false)
