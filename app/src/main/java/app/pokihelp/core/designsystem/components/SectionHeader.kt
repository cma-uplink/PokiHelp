package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import androidx.compose.material3.MaterialTheme
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning

/**
 * Screen section header: optional voxel identity icon, then the eyebrow style in caps (grows to 1.3x); one TalkBack
 * heading; [Rhythm.header] below (Pro mode: [Dense.headerGap]). Wraps at words, never truncates. [trailing] is the section's one small action, at the end of
 * the row. Put it and its content in one Column, so a list's own spacing does not add to the gap.
 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, icon: IconMeaning? = null, trailing: (@Composable () -> Unit)? = null) =
    Row(
        // A 48dp action target already carries 6dp of air under its 36dp tile.
        modifier.then(if (trailing != null) Modifier.fillMaxWidth() else Modifier).padding(bottom = headerBottomGap(LocalProMode.current, trailing != null)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            Modifier.weight(1f, fill = trailing != null).semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (icon != null) AppIcon(icon, null, size = AppIconSize.tile)
            text.uppercase().let { caps -> PixelText(caps, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = text) }
        }
        trailing?.invoke()
    }

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SectionHeaderNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionHeader("Recent and favourites", icon = IconMeaning.Dex) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SectionHeaderDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionHeader("My teams", icon = IconMeaning.Teams) } }

/** Air under a header. A trailing 48dp action already carries 6dp under its tile; never below zero (Pro mode's gap is only 4dp). */
internal fun headerBottomGap(pro: Boolean, hasTrailing: Boolean): Dp =
    ((if (pro) Dense.headerGap else Rhythm.header) - if (hasTrailing) 6.dp else 0.dp).coerceAtLeast(0.dp)
