package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.art.CategoryBadge
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback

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
 * The icon at the start of a move row: the move's type symbol ([TypeIcon]) in a [size] box, 16dp in lists (A9-12) and bigger where
 * the move is the subject (the move sheet). A long press shows the type's name, as on every type icon. Silent for TalkBack: the row
 * speaks the type itself, after the move's name ([moveSpoken]).
 */
@Composable
fun MoveTypeTile(type: String, modifier: Modifier = Modifier, size: Dp = Dense.glyph, nameOnLongPress: Boolean = true, inBox: Boolean = false) {
    Box(modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { TypeIcon(type, size = size, nameOnLongPress = nameOnLongPress, inBox = inBox) }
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
 * 48dp move row (A9-12): the move's type symbol, the name with its small category badge ([MoveCategorySymbol]) on the same line over
 * one [caption], then BP / Acc / PP right-aligned in columns ([moveNumberCell]; "–" when the move has none). [used] ("98%") takes
 * the place of PP. TalkBack reads "Iron Head, Steel, Physical, Power 80, accuracy 100, 15 PP".
 * [stacked]: the numbers move to a second line under the name, so a narrow row gives the name its full width.
 * [columns]: how many of BP / Acc / PP show (3, 2 drops PP, 1 keeps BP, 0 none), for a one-line row that is narrow; all are still read aloud.
 * [iconTips] false: no name tips on the two icons, where a long press on the row means something else (drag to reorder).
 * [typeSize]: the type symbol, 32dp where a whole list is moves (the Dex).
 * [endRoom]: room kept free after the numbers, inside the row (a drag grip).
 * [tight]: the slot editor's row, with 8dp gaps and the narrower number columns ([tightNumberCell]).
 * [under]: a small tag under the name, inside the row's 48dp (the Pokémon page's "Common"), so the row keeps its height.
 */
@Composable
fun MoveRow(
    name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    stacked: Boolean = false, columns: Int = 3, iconTips: Boolean = true, caption: String? = null, used: String? = null, under: (@Composable () -> Unit)? = null,
    typeSize: Dp = Dense.glyph, endRoom: Dp = 0.dp, tight: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = if (tight) 48.dp else 47.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(top = if (tight) 5.dp else 7.dp, bottom = if (tight) 6.dp else 8.dp, end = endRoom),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 12.dp),
    ) {
        MoveTypeTile(type, Modifier.size(typeSlot(typeSize)), size = typeSize, nameOnLongPress = iconTips)
        val twoLines = tight && isLargeText() // the slot editor lets a long name take a second line instead of shrinking it
        val nameAndCategory: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // One line, never split mid-word ("Flamethrow/er" at 360 dp x 1.3): shrink to the caption size, then "…".
                Text(
                    name, Modifier.weight(1f, fill = false).moveSpoken(name, type, category), style = t.cardTitle,
                    maxLines = if (twoLines) 2 else 1, softWrap = twoLines, overflow = TextOverflow.Ellipsis,
                    autoSize = if (twoLines) null else TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.cardTitle.fontSize, stepSize = 0.5.sp),
                )
                MoveCategorySymbol(category, nameOnLongPress = iconTips)
            }
        }
        val label = listOfNotNull(if (columns > 0) moveNumbersSpoken(power, accuracy, pp) else null, used?.let { "used $it" }).joinToString()
        val numbers: @Composable (Modifier) -> Unit = { m ->
            // A text, not a description, so TalkBack keeps the order: name, type, category, then the numbers.
            Row(m.clearAndSetSemantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(label)) }, horizontalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 12.dp)) {
                val w = Modifier.width(if (tight) tightNumberCell() else moveNumberCell())
                if (columns >= 1) Text(if (power > 0) power.toString() else "–", w, style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                if (columns >= 2) Text(accuracy?.toString() ?: "–", w, style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                if (used != null) Text(used, Modifier.width(moveUsedCell()), style = t.numberDense, color = MaterialTheme.pokiColors.value, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                else if (columns >= 3) Text(pp.toString(), Modifier.width(movePpCell()), style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            }
        }
        Column(Modifier.weight(1f)) {
            nameAndCategory(Modifier)
            if (caption != null) Text(caption, style = t.caption, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            under?.invoke()
            if (stacked) numbers(Modifier.align(Alignment.End))
        }
        if (!stacked) numbers(Modifier)
    }
}

/** What a move row says for its BP / Acc / PP columns: "Power 80, accuracy 100, 15 PP" ("Power none", "never misses"). */
internal fun moveNumbersSpoken(power: Int, accuracy: Int?, pp: Int): String =
    "Power ${if (power > 0) power.toString() else "none"}, accuracy ${accuracy ?: "never misses"}, $pp PP"

/** A move row's number column: 28dp, wider in step with large text, so "100" never breaks into "10" over "0". */
@Composable
internal fun moveNumberCell(): Dp = 28.dp * maxOf(1f, LocalDensity.current.fontScale)

/** The number column of a tight row: 24dp, and 32dp at large text. */
@Composable
internal fun tightNumberCell(): Dp = if (isLargeText()) 32.dp else 24.dp

/** The PP column: 24dp, for two digits. */
@Composable
internal fun movePpCell(): Dp = 24.dp * maxOf(1f, LocalDensity.current.fontScale)

/** The "Used" column: 36dp, for "100%". */
@Composable
internal fun moveUsedCell(): Dp = 36.dp * maxOf(1f, LocalDensity.current.fontScale)

/** The column heads over the BP / Acc / PP columns of [MoveRow]; a screen adds it above its move list. [columns] as the rows', [used] when the rows show it. */
@Composable
fun MoveListHeader(modifier: Modifier = Modifier, columns: Int = 3, used: Boolean = false) {
    val t = MaterialTheme.pokiType.caption
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // Same columns and gaps as the rows, so the heads sit over their numbers.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
        @Composable fun head(text: String, width: Dp) = Text(text, Modifier.width(width), style = t, color = ink, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        head("BP", moveNumberCell())
        if (columns >= 2) head("Acc", moveNumberCell())
        if (used) head("Used", moveUsedCell()) else if (columns >= 3) head("PP", movePpCell())
    }
}

/** The width the type symbol takes: a bigger one gets all it draws, so the names keep their gap. */
@Composable
private fun typeSlot(typeSize: Dp): Dp = if (typeSize > Dense.glyph) typeIconSide(typeSize) else typeSize

/** The heads over a whole list of [MoveRow]s, on their line: "Name" where the names start, after a [typeSize] symbol, then BP, Acc and PP. */
@Composable
fun MoveRowHeads(typeSize: Dp = Dense.glyph, modifier: Modifier = Modifier) = ColumnHead(modifier) {
    Spacer(Modifier.width(typeSlot(typeSize)))
    Text("Name", Modifier.weight(1f), maxLines = 1, softWrap = false)
    listOf("BP" to moveNumberCell(), "Acc" to moveNumberCell(), "PP" to movePpCell()).forEach { (head, w) ->
        Text(head, Modifier.width(w), textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
}
