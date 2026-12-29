package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.TextPageMaxWidth
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.SubTopBar

/** The room at the sides of a settings page: the screen's own, or 24dp in the right pane of a tablet. */
@Composable
internal fun settingsEdge(): Dp = if (LocalPageBeside.current) 24.dp else screenPadding()

/** The list padding every settings page shares. */
@Composable
internal fun settingsPadding(top: Dp = 4.dp, bottom: Dp = 16.dp): PaddingValues =
    settingsEdge().let { PaddingValues(start = it, end = it, top = if (LocalPageBeside.current) 0.dp else top, bottom = bottom) }

/**
 * A page of Settings: its own top bar on a phone; on a tablet, beside the settings list ([LocalPageBeside]), a 40dp title line. [onBack]
 * null leaves the arrow out (a section of the list itself). The content is at most [TextPageMaxWidth] wide.
 */
@Composable
internal fun SettingsPage(
    title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, help: HelpTopic? = null, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit,
) = Column(modifier.fillMaxSize()) {
    val beside = LocalPageBeside.current
    if (!beside) SubTopBar(title, help, actions = { if (action != null) Box(Modifier.padding(end = 16.dp)) { action() } }, onBack = onBack ?: {})
    else Row(
        Modifier.widthIn(max = TextPageMaxWidth).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp).heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.drawnHeight(40.dp).offset(x = (-12).dp), boxed = false)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
        if (help != null) HelpButton(help, Modifier.drawnHeight(40.dp).offset(x = 12.dp), boxed = false)
        if (action != null) Box(Modifier.drawnHeight(40.dp)) { action() }
    }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = if (beside) Alignment.TopStart else Alignment.TopCenter) {
        Box(Modifier.widthIn(max = if (beside) TextPageMaxWidth else TextPageMaxWidth + settingsEdge() * 2).fillMaxSize()) { content() }
    }
}
