package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.CategoryBadge
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import app.pokihelp.core.designsystem.pokiType

/**
 * Shaded pixel badge, drawn on a pixel grid like the type icons ([CategoryBadge]): 1-cell outline, lit top and left, dark
 * bottom and right, and the category glyph (sword Physical / wizard's hat Special / scroll Status) in ink. Our own drawing.
 * One set for both themes: the badge's colours are fixed ([app.pokihelp.core.designsystem.MoveCategoryColors]), never the theme's.
 * The big badge, spoken as its category: the category key (Moves tab "Key ?"). Move rows show the category small after the
 * name instead ([MoveCategorySymbol]) and the type big at their start ([MoveTypeTile]).
 */
@Composable
fun MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Box(modifier.size(size).semantics { contentDescription = category }, contentAlignment = Alignment.Center) {
        CategoryBadge(category, size = size)
    }
}

/**
 * The big icon at the start of a move row: the move's type symbol ([TypeIcon]) in a [size] box, 32dp by default (28dp in the
 * search results and the move sheet). A long press shows the type's name, as on every type icon. Silent for TalkBack: the row
 * speaks the type itself, after the move's name ([moveSpoken]).
 */
@Composable
fun MoveTypeTile(type: String, modifier: Modifier = Modifier, size: Dp = 32.dp, nameOnLongPress: Boolean = true) {
    Box(modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { TypeIcon(type, size = size, nameOnLongPress = nameOnLongPress) }
}

/** The small category badge's size after a move's name: the 16dp a type symbol had there. */
internal val MOVE_CATEGORY_SYMBOL = ChipSize.Symbol.symbol

/**
 * The small badge after a move's name: its category (sword Physical / wizard's hat Special / scroll Status, [CategoryBadge]) at
 * 16dp, on the badge's own 16 grid at a whole-number scale, so it is as crisp as a type symbol. A long press shows the category's
 * name in the type icons' tip. Silent for TalkBack: the row speaks the category itself ([moveSpoken]).
 */
@Composable
fun MoveCategorySymbol(category: String, modifier: Modifier = Modifier, nameOnLongPress: Boolean = true) {
    var tip by remember { mutableStateOf(false) }
    val fire = rememberFeedback()
    // One node, like [TypeIcon]: the tip's popup is a child of the badge's own box.
    Box(modifier.clearAndSetSemantics {}.then(if (nameOnLongPress) Modifier.longPressReveal { fire(Feedback.LongPress); tip = true } else Modifier)) {
        CategoryBadge(category, size = MOVE_CATEGORY_SYMBOL)
        if (tip) NameTip(category) { tip = false }
    }
}

/** What a move row says before its numbers, in order: "Iron Head, Steel, Physical". */
internal fun moveSpokenParts(name: String, type: String, category: String): List<String> = listOf(name, typeTipLabel(type), category)

/** Puts the move's name, type and category on this node as its only texts ([moveSpokenParts]); the icons beside it are silent. */
internal fun Modifier.moveSpoken(name: String, type: String, category: String): Modifier =
    clearAndSetSemantics { this[SemanticsProperties.Text] = moveSpokenParts(name, type, category).map { AnnotatedString(it) } }

/**
 * 48dp move row: the move's type symbol (big, [MoveTypeTile]), the name with its small category badge ([MoveCategorySymbol]) on
 * the same line, then BP / Acc / PP in 36dp columns ("—" when the move has none). TalkBack reads "Iron Head, Steel, Physical,
 * Power 80, accuracy 100, 15 PP".
 * [stacked]: the numbers move to a second line under the name, so a narrow row gives the name its full width.
 * [columns]: how many of BP / Acc / PP show (3, 2 drops PP, 1 keeps BP), for a one-line row that is narrow; all are still read aloud.
 * [iconTips] false: no name tips on the two icons, where a long press on the row means something else (drag to reorder).
 * [under]: a small tag under the name, inside the row's 48dp (the Pokémon page's "Common"), so the row keeps its height.
 */
@Composable
fun MoveRow(
    name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    stacked: Boolean = false, columns: Int = 3, iconTips: Boolean = true, under: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoveTypeTile(type, nameOnLongPress = iconTips)
        val nameAndCategory: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // One line, never split mid-word ("Flamethrow/er" at 360 dp x 1.3): shrink to the caption size, then "…".
                Text(
                    name, Modifier.weight(1f, fill = false).moveSpoken(name, type, category), style = t.bodyLarge, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.bodyLarge.fontSize, stepSize = 0.5.sp),
                )
                MoveCategorySymbol(category, nameOnLongPress = iconTips)
            }
        }
        val label = moveNumbersSpoken(power, accuracy, pp)
        val numbers: @Composable (Modifier) -> Unit = { m ->
            // A text, not a description, so TalkBack keeps the order: name, type, category, then the numbers.
            Row(m.clearAndSetSemantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(label)) }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val w = Modifier.width(moveNumberCell())
                Text(if (power > 0) power.toString() else "—", w, style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                if (columns >= 2) Text(accuracy?.toString() ?: "—", w, style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                if (columns >= 3) Text(pp.toString(), w, style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            }
        }
        if (stacked) Column(Modifier.weight(1f)) {
            nameAndCategory(Modifier)
            under?.invoke()
            numbers(Modifier.align(Alignment.End))
        } else {
            if (under == null) nameAndCategory(Modifier.weight(1f))
            else Column(Modifier.weight(1f)) {
                nameAndCategory(Modifier)
                under()
            }
            numbers(Modifier)
        }
    }
}

/** What a move row says for its BP / Acc / PP columns: "Power 80, accuracy 100, 15 PP" ("Power none", "never misses"). */
internal fun moveNumbersSpoken(power: Int, accuracy: Int?, pp: Int): String =
    "Power ${if (power > 0) power.toString() else "none"}, accuracy ${accuracy ?: "never misses"}, $pp PP"

/** The column heads over the BP / Acc / PP columns of [MoveRow]; a screen adds it above its move list. [columns] as the rows'. */
/**
 * A move row's number column: 36dp up to the project's 1.3× text, then wider in step with the text, so "100" never breaks into "10"
 * over "0" at 2× (the wave 2 large-text check).
 */
@Composable
internal fun moveNumberCell(): Dp = 36.dp * maxOf(1f, LocalDensity.current.fontScale / 1.3f)

@Composable
fun MoveListHeader(modifier: Modifier = Modifier, columns: Int = 3) {
    val t = MaterialTheme.pokiType.caption
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // Same columns ([moveNumberCell]) and 4dp gaps as the rows, so the heads sit over their numbers.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("BP", "Acc", "PP").take(columns.coerceIn(1, 3)).forEach { Text(it, Modifier.width(moveNumberCell()), style = t, color = ink, textAlign = TextAlign.End, maxLines = 1, softWrap = false) }
        }
    }
}

@Composable
internal fun MoveRowSamples() = Column(Modifier.padding(16.dp)) {
    MoveRow("Earthquake", "Ground", "Physical", 100, 100, 10)
    PixelDivider()
    MoveRow("Draco Meteor", "Dragon", "Special", 130, 90, 5)
    PixelDivider()
    MoveRow("Protect", "Normal", "Status", 0, null, 10)
}

@Preview(showBackground = true) @Composable private fun MoveRowLight() = PokiHelpTheme(darkTheme = false) { Surface { MoveRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MoveRowDark() = PokiHelpTheme(darkTheme = true) { Surface { MoveRowSamples() } }
