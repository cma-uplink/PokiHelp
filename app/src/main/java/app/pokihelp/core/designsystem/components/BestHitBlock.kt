package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales

/**
 * A side's best hit in a matchup's detail (P5, C14): the move with its type and category, the range, the bar in the KO colour with its
 * roll part striped, how it ends in words and the HP it is taken from. [low] and [high] are fractions of max HP.
 */
@Composable
fun BestHitBlock(
    title: String, move: String, type: String, category: String, range: String, low: Float, high: Float, word: String, band: KoBand, hp: String, modifier: Modifier = Modifier, note: String? = null,
) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    SectionLabel(title)
    Column(Modifier.padding(top = 4.dp, bottom = 12.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(type)
                Text(move, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MoveCategorySymbol(category)
            }
            Text(range, style = t.numberDense, maxLines = 1, softWrap = false)
        }
        RollBar(low, high, MaterialTheme.scales.ko.getValue(band).band)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            KoWord(word, band)
            Text(hp, Modifier.weight(1f), style = t.caption, color = soft, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (note != null) Text(note, style = t.caption, color = soft)
    }
    PixelDivider()
}

/** A side with no damaging move that lands, where [BestHitBlock] would stand. */
@Composable
fun NoHitBlock(title: String, text: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    SectionLabel(title)
    Text(text, Modifier.padding(top = 4.dp, bottom = 12.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelDivider()
}
