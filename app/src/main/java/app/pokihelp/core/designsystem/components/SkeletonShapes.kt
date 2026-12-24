package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing

/*
 * Skeletons shaped like what is loading (spec item 20): list rows, a card, or a header card over rows. They are all made of
 * SkeletonBlock, so they share its stepped band and its stillness under reduced motion. Screens pick the shape closest to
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
private fun Rows(modifier: Modifier, count: Int, sprite: Boolean) = Column(modifier.fillMaxWidth()) { repeat(count) { i -> SkeletonRow(i, sprite) } }

/** One merged node per skeleton: TalkBack says "Loading" once instead of stepping through every block. */
private fun Modifier.spokenAsLoading() = semantics(mergeDescendants = true) { contentDescription = SKELETON_SPOKEN }

@Composable
private fun SkeletonRow(i: Int, sprite: Boolean) = Row(
    Modifier.fillMaxWidth().heightIn(min = if (sprite) Dense.spriteRowMin else Dense.rowMin),
    horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    if (sprite) SkeletonBlock(Modifier.size(Dense.listSprite))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(skeletonLineWidth(i) * 0.7f).height(14.dp), PixelShapes.c2)
        if (sprite) SkeletonBlock(Modifier.fillMaxWidth(skeletonLineWidth(i + 1) * 0.45f).height(10.dp), PixelShapes.c2)
    }
    SkeletonBlock(Modifier.size(width = 36.dp, height = 14.dp), PixelShapes.c2) // the number cell most rows end with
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

@Composable
internal fun SkeletonShapeSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    SkeletonPage(rows = 3)
    SkeletonCard()
    SkeletonRows(count = 2, sprite = false)
}

@Preview(showBackground = true) @Composable private fun SkeletonShapesLight() = PokiHelpTheme(darkTheme = false) { Surface { SkeletonShapeSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SkeletonShapesDark() = PokiHelpTheme(darkTheme = true) { Surface { SkeletonShapeSamples() } }
