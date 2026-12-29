package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing

/*
 * Skeletons shaped like what is loading (spec item 20): list rows, a card, or a header card over rows. They are all made of
 * SkeletonBlock, so they share its two-step fade and its stillness under reduced motion. Screens pick the shape closest to
 * their content instead of one tall slab.
 */

/** What TalkBack hears for a skeleton: one word for the whole shape, not one per block. */
internal const val SKELETON_SPOKEN = "Loading"

/** Text-line widths (fractions of the row) so stacked lines read as text, not a striped wall. Cycles every 4 lines. */
internal fun skeletonLineWidth(i: Int): Float = SKELETON_LINE_WIDTHS[Math.floorMod(i, SKELETON_LINE_WIDTHS.size)]

private val SKELETON_LINE_WIDTHS = floatArrayOf(0.9f, 0.7f, 0.82f, 0.55f)

/** [count] list rows: a sprite tile (when [sprite]) beside a name line and a shorter sub line, each row the real row's height. */
@Composable
fun SkeletonRows(modifier: Modifier = Modifier, count: Int = 6, sprite: Boolean = true) = Rows(modifier.spokenAsLoading(), count, sprite)

@Composable
private fun Rows(modifier: Modifier, count: Int, sprite: Boolean) = Column(modifier.fillMaxWidth()) {
    repeat(count) { i -> if (i > 0) PixelDivider(); SkeletonRow(sprite) }
}

/** One merged node per skeleton: TalkBack says "Loading" once instead of stepping through every block. */
private fun Modifier.spokenAsLoading() = semantics(mergeDescendants = true) { contentDescription = SKELETON_SPOKEN }

@Composable
private fun SkeletonRow(sprite: Boolean) = Row(
    Modifier.fillMaxWidth().heightIn(min = (if (sprite) Dense.spriteRowMin else Dense.rowMin) - 1.dp).padding(vertical = 7.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    if (sprite) SkeletonBlock(Modifier.size(Dense.listSprite), PixelShapes.c2)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkeletonBlock(Modifier.widthIn(max = 112.dp).fillMaxWidth().height(12.dp), RectangleShape)
        if (sprite) SkeletonBlock(Modifier.widthIn(max = 160.dp).fillMaxWidth().height(8.dp), RectangleShape)
    }
    SkeletonBlock(Modifier.size(width = 40.dp, height = 12.dp), RectangleShape) // the number cell most rows end with
}

/** A flat card: a title line and [lines] text lines, the way a section card looks before its content arrives. */
@Composable
fun SkeletonCard(modifier: Modifier = Modifier, lines: Int = 3) = Card(modifier.spokenAsLoading(), lines)

@Composable
private fun Card(modifier: Modifier, lines: Int) =
    PixelCard(modifier.fillMaxWidth()) {
        SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(18.dp), PixelShapes.c2)
        repeat(lines) { i ->
            Box(Modifier.heightIn(min = 20.dp), contentAlignment = Alignment.CenterStart) {
                SkeletonBlock(Modifier.fillMaxWidth(skeletonLineWidth(i)).height(12.dp), PixelShapes.c2)
            }
        }
    }

/** A team card before its team is there (Z1b): the grade tile, the name and a line, then the six sprites. The frame is the real card's and waits as its blocks do. */
@Composable
fun SkeletonTeamCard(modifier: Modifier = Modifier) = PixelCard(modifier.spokenAsLoading().alpha(if (skeletonShows()) 1f else 0f), contentPadding = PaddingValues(12.dp), contentGap = 12.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SkeletonBlock(Modifier.size(48.dp), PixelShapes.c4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(Modifier.size(136.dp, 14.dp), RectangleShape)
            SkeletonBlock(Modifier.size(88.dp, 10.dp), RectangleShape)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(6) { SkeletonBlock(Modifier.size(Dense.listSprite), PixelShapes.c2) } }
}

/** The body of a pop-up whose title is known and whose content is not yet (Z1c): a sprite with two lines, then four lines of text, and Close, which works while it loads. */
@Composable
fun SkeletonPopUpBody(onClose: () -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    PopUpLines()
    PixelButton("Close", onClose, Modifier.fillMaxWidth(), PixelButtonStyle.Secondary)
}

@Composable
private fun PopUpLines() = Column(Modifier.fillMaxWidth().spokenAsLoading()) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SkeletonBlock(Modifier.size(56.dp), PixelShapes.c4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(Modifier.size(144.dp, 20.dp), RectangleShape)
            SkeletonBlock(Modifier.size(96.dp, 10.dp), RectangleShape)
        }
    }
    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) { SkeletonBlock(Modifier.widthIn(max = 288.dp).fillMaxWidth().height(12.dp), RectangleShape) }
        SkeletonBlock(Modifier.widthIn(max = 200.dp).fillMaxWidth().height(12.dp), RectangleShape)
    }
}

/** A page: a header card over [rows] list rows. The shell's loading screen and screens whose body is a summary plus a list. */
@Composable
fun SkeletonPage(modifier: Modifier = Modifier, rows: Int = 5, sprite: Boolean = true) =
    Column(
        modifier.fillMaxWidth().spokenAsLoading(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Card(Modifier, lines = 2)
        Rows(Modifier, count = rows, sprite = sprite)
    }
