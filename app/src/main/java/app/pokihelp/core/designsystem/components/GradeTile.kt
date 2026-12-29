package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppFont
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType

/** The two grade tiles: Small in a list row or a card, Large as a page's anchor. [letter] is the pixel letter, a whole step of its font. */
enum class GradeSize(val side: Dp, val letter: Dp) { Small(40.dp, 22.dp), Large(56.dp, 33.dp) }

/**
 * A team's grade in its tone's fill, ink and edge (S and A good, B and C watch, D problem; never gold). The letter is the pixel face,
 * sized to the tile and not to the font scale, so it always fills it; a team without a grade shows its count ("4/6") as a number.
 * Decorative to TalkBack: the score beside it speaks the whole grade.
 */
@Composable
fun GradeTile(text: String, tone: StatusTone, size: GradeSize, modifier: Modifier = Modifier) {
    // A count is no grade: it stands on the quiet tile the empty slots have.
    val count = tone == StatusTone.NEUTRAL && text.length > 1
    val k = if (count) MaterialTheme.colorScheme.let { ToneColors(it.surfaceContainer, it.onSurface, it.outlineVariant) } else toneColors(tone)
    val sp = with(LocalDensity.current) { size.letter.toSp() }
    Box(
        modifier.sizeIn(minWidth = size.side, minHeight = size.side)
            .pixelSurface(shape = if (size == GradeSize.Small) PixelShapes.c2 else PixelShapes.c4, fill = k.fill, borderColor = k.edge)
            .padding(horizontal = Spacing.xs).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (text.length == 1) Text(text, style = TextStyle(fontFamily = AppFont.Pixel, fontSize = sp, lineHeight = sp, fontSynthesis = FontSynthesis.None), color = k.ink, maxLines = 1, softWrap = false)
        else Text(text, style = if (size == GradeSize.Small) MaterialTheme.pokiType.label else MaterialTheme.pokiType.numberMid, color = k.ink, maxLines = 1, softWrap = false)
    }
}
