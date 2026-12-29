package app.pokihelp.feature.guide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

/** The page's name in the top bar, in Settings and in All tools. */
const val GUIDE_TITLE = "Guide"

/** Every lesson, one row each: its icon, what it teaches, and a check once it was read to the end. */
@Composable
fun GuideListPage(finished: Set<String>, onLesson: (String) -> Unit, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(bottom = Spacing.lg)) {
        Text(
            "Each lesson shows you the real pages, one part at a time. Nothing you have is changed.", Modifier.padding(vertical = Spacing.sm),
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LESSONS.forEachIndexed { i, l ->
            NameCaptionRow(
                l.title, l.caption, { onLesson(l.id) }, arrow = true, divider = i < LESSONS.lastIndex, captionLines = 2, nameLines = 2,
                leading = { Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { AppIcon(l.icon, null, size = AppIconSize.header) } },
                trailing = if (l.id in finished) ({ StatusMark(StatusTone.GOOD, spoken = "Finished") }) else null,
            )
        }
    }
