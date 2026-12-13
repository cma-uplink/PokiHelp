package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType

/** Silkscreen label: upper-case on screen (as the mocks), the original string for TalkBack so short words aren't spelled out. */
@Composable
fun PixelText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.pixel16, color: Color = Color.Unspecified, maxLines: Int = 1, spokenText: String = text) =
    Text(text.uppercase(), modifier.semantics { contentDescription = spokenText }, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** Pixel icon on the 16x16 art grid: [size] must stay a whole multiple of 16dp (16 = 1x, 32 = 2x). */
@Composable
internal fun PixelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 16.dp, tint: Color = LocalContentColor.current) =
    Icon(icon, contentDescription, modifier.size(size), tint = tint)
