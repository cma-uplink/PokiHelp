package app.pokihelp.feature.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.pokiType

internal const val ASK_TITLE = "Do you want a tour of the app?"
internal const val WHERE_TITLE = "The guide waits for you"

/**
 * Asked once, after the first-run questions: take the guide now ([onStart]) or not ([onLater]). Who says no, or closes it, is told where the
 * guide is before the pop-up goes.
 */
@Composable
fun GuideAskDialog(onStart: () -> Unit, onLater: () -> Unit) {
    var where by rememberSaveable { mutableStateOf(false) }
    PixelDialog({ if (where) onLater() else where = true }, Modifier.semantics { paneTitle = if (where) WHERE_TITLE else ASK_TITLE }, dismissOnOutside = false) {
        GuideAskBody(where, onStart, { where = true }, onLater)
    }
}

/** The pop-up's content, without the window, for screenshots. */
@Composable
fun GuideAskBody(where: Boolean, onStart: () -> Unit, onNo: () -> Unit, onLater: () -> Unit) = Column {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        BittoImage(BittoPose.Wave, Dense.emptyArt)
        Text(if (where) WHERE_TITLE else ASK_TITLE, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
    }
    Text(
        if (where) "Tap the gear at the top of Home to open Settings. $GUIDE_TITLE is near the bottom, under About. All tools has it too."
        else "The guide shows you the real pages, one part at a time. You can stop whenever you like.",
        Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth().padding(top = 16.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (where) PixelButton("Got it", onLater, Modifier.weight(1f).fillMaxHeight())
        else {
            PixelButton("No, thanks", onNo, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
            PixelButton("Show me", onStart, Modifier.weight(1f).fillMaxHeight())
        }
    }
}
