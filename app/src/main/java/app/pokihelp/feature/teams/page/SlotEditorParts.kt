package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.LocalLabelGroupPixel
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiColors
import androidx.compose.ui.semantics.onClick
import app.pokihelp.core.designsystem.components.buttonIconSize
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.Feedback

/** The move lock, shut: a padlock with its shackle down. Our own drawing, single colour (tinted where it is drawn). */
internal val LockShut: ImageVector by lazy {
    PixelArt.icon(
        "lock-shut",
        listOf(
            "....######....", "...########...", "...##....##...", "...##....##...", "...##....##...",
            ".############.", ".############.", ".##........##.", ".##...##...##.", ".##...##...##.",
            ".##...##...##.", ".##........##.", ".############.", ".############.",
        ),
    )
}

/** The move lock, open: the shackle's right leg lifted out of the body. */
internal val LockOpen: ImageVector by lazy {
    PixelArt.icon(
        "lock-open",
        listOf(
            "....######....", "...########...", "...##....##...", "...##....##...", "...##.........",
            ".############.", ".############.", ".##........##.", ".##...##...##.", ".##...##...##.",
            ".##...##...##.", ".##........##.", ".############.", ".############.",
        ),
    )
}

/** What the lock does, said aloud with the move's name: Fit team and the tips leave a locked move where it is. */
internal fun lockSpoken(moveName: String): String = "Lock $moveName: Fit team won't change it"

/** The word under the padlock. */
internal const val LOCK_LABEL = "Lock"

/**
 * The 48 dp lock toggle beside a move (B25): a padlock over the word "Lock". On, it is the selected look (an ink tile with
 * cream ink, the padlock shut); off, a quiet open padlock. Replaces the old "Keep" chip, which took 64 dp and read unclearly.
 */
@Composable
internal fun LockToggle(locked: Boolean, moveName: String, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val fire = rememberFeedback()
    val ink = if (locked) c.inverseOnSurface else c.onSurfaceVariant
    Box(
        modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp) // grows with very large text, so "Lock" is never cut to "Loc"
            .toggleable(locked, role = Role.Checkbox) { fire(Feedback.Tap); onToggle(it) }
            .semantics { contentDescription = lockSpoken(moveName) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(min = 40.dp).then(if (locked) Modifier.background(c.inverseSurface, PixelShapes.c4) else Modifier).padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelIcon(if (locked) LockShut else LockOpen, null, size = 16.dp, tint = ink)
            Text(LOCK_LABEL, style = MaterialTheme.pokiType.caption, color = ink, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * A header action as an outline chip (wave 3, item 10): the unselected filter chip's look (cream raised fill, border, c4, the chip
 * tile height), icon and label on one line, so "Change" and "Calc" match the Mega and Shiny chips beside them. A plain button to
 * TalkBack; never gold, so the one gold button below stays Fit team.
 */
@Composable
internal fun HeaderChipButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, spoken: String = label) {
    PixelSurface(
        modifier.clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onClick(); true } }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = onClick,
        role = Role.Button, tileHeight = LocalDenseTokens.current.chipTile,
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(icon, null, size = buttonIconSize(icon))
            PixelText(label, style = MaterialTheme.pokiType.tag.forLabel(label, LocalLabelGroupPixel.current), maxLines = 1)
        }
    }
}

/** The recommended card's badge (A1): a small check and "Pick" in an ink-edged tag, on the card's cream. */
@Composable
internal fun PickBadge(modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier.pixelBorder(width = 1.dp, color = ink, shape = PixelShapes.c2).padding(horizontal = 4.dp, vertical = 1.dp)
            .semantics { contentDescription = PICK_SPOKEN },
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.check, null, size = 12.dp, tint = ink)
        Text(PICK_LABEL, Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.caption, color = ink, maxLines = 1, softWrap = false)
    }
}

internal const val PICK_LABEL = "Pick"
internal const val PICK_SPOKEN = "Recommended"

/** The recommended card's 4 dp gold edge down its left side (A1): the card stays cream, so its text keeps its contrast. */
internal fun Modifier.recommendedEdge(color: Color, width: Dp = 4.dp): Modifier = drawBehind {
    drawRect(color, size = Size(width.toPx(), size.height))
}

/** A selected option card's look (A1): an ink 2 dp edge; selection never fills with gold. */
@Composable
internal fun Modifier.selectedCard(selected: Boolean): Modifier {
    val c = MaterialTheme.colorScheme
    return pixelBorder(width = if (selected) 2.dp else 1.dp, color = if (selected) c.outline else c.outlineVariant, shape = PixelShapes.c4)
}

/** Expanded or not, for a row that opens in place. */
internal fun Modifier.expandState(open: Boolean): Modifier = semantics { stateDescription = if (open) "Expanded" else "Collapsed" }

