package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.natureSpoken
import app.pokihelp.feature.teams.page.NATURE_GAP_DP
import app.pokihelp.feature.teams.page.NatureChange
import app.pokihelp.feature.teams.page.natureChangeDp

/*
 * The calc's own Item, Ability and Nature fields. They look like the team editor's PickerFrame (label, value, chevron) but a
 * value always keeps one line: it shrinks to the caption size and past that ends in "…"; the full value stays readable aloud.
 */

/** Smallest size a field value or tile name may shrink to: the type scale's caption size, in the body face. */
internal fun PokiTypography.fieldFloor(style: TextStyle): TextStyle = style.copy(fontSize = caption.fontSize)

private const val FIELD_PAD = 10f
private const val FIELD_LABEL_MIN = 52f
private const val FIELD_GAP = 8f
private const val FIELD_CHEVRON = 16f
internal const val ITEM_ICON = 28f

/**
 * Width a field needs to show [valueDp] on one line: padding, the label (at least [labelMinDp]: 52 dp, so stacked values line up;
 * 0 for a paired field, whose label takes only its own width), an optional [leadingDp] icon, the chevron.
 */
internal fun fieldNeedDp(labelDp: Float, valueDp: Float, leadingDp: Float = 0f, labelMinDp: Float = FIELD_LABEL_MIN): Float =
    FIELD_PAD + maxOf(labelDp, labelMinDp) + FIELD_GAP + (if (leadingDp > 0f) leadingDp + FIELD_GAP else 0f) + valueDp + FIELD_GAP + FIELD_CHEVRON + FIELD_PAD

/** Room a field of [fieldDp] leaves for its value. */
internal fun fieldValueRoomDp(fieldDp: Float, labelDp: Float, leadingDp: Float = 0f): Float = fieldDp - fieldNeedDp(labelDp, 0f, leadingDp)

/** Two fields share a row only when each one's value fits one line, at the floor size, in half of [availableDp]. */
internal fun fieldsPairFit(availableDp: Float, firstNeedDp: Float, secondNeedDp: Float, gapDp: Float = 8f): Boolean {
    val half = (availableDp - gapDp) / 2f
    return firstNeedDp <= half && secondNeedDp <= half
}

/** How the nature's "(+Atk −SpA)" sits: one line at full size, one line at the floor size, or on a short second line. */
internal enum class NatureFit { ONE_LINE, ONE_LINE_SMALL, TWO_LINES }

internal fun natureFit(roomDp: Float, fullDp: Float, floorDp: Float): NatureFit = when {
    fullDp <= roomDp -> NatureFit.ONE_LINE
    floorDp <= roomDp -> NatureFit.ONE_LINE_SMALL
    else -> NatureFit.TWO_LINES
}

/** Measured widths, in dp, of what the fields show. */
internal fun TextMeasurer.widthDp(text: String, style: TextStyle, density: Density): Float =
    with(density) { measure(text, style, softWrap = false, maxLines = 1).size.width.toDp().value }

/** The nature on one line: name, then each changed stat with its arrow ([NatureChange]). A neutral nature is its name only. */
internal fun natureLineDp(m: TextMeasurer, nature: Nature, style: TextStyle, density: Density): Float {
    val name = m.widthDp(nature.displayName, style, density)
    val plus = nature.plus ?: return name
    return name + natureChangeDp(m.widthDp(plus.short, style, density), m.widthDp(nature.minus!!.short, style, density))
}

/** One line of text that shrinks from [style] to the caption size, then ends in "…". */
@Composable
internal fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontWeight: FontWeight? = null) {
    val floor = MaterialTheme.pokiType.caption.fontSize
    Text(
        text, modifier, color = color, style = style, fontWeight = fontWeight, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        autoSize = if (style.fontSize > floor) TextAutoSize.StepBased(minFontSize = floor, maxFontSize = style.fontSize, stepSize = 0.5.sp) else null,
    )
}

/** Label left, value beside it, chevron at the end; 48 dp tall at least. [paired]: the label takes its own width, not the 52 dp column. */
@Composable
private fun CalcFieldFrame(
    label: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null, paired: Boolean = false,
    value: @Composable (Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = Dense.rowMin), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp,
        onClick = onClick, enabled = enabled,
    ) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = FIELD_PAD.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FIELD_GAP.dp),
        ) {
            PixelText(label, Modifier.widthIn(min = if (paired) 0.dp else FIELD_LABEL_MIN.dp), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            leading?.invoke()
            Box(Modifier.weight(1f)) { value(if (enabled) c.onSurface else c.onSurfaceVariant) }
            if (enabled) PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** "Item  [art] Life Orb ▾"; locked (a Mega's stone) it shows the item and does not open. */
@Composable
internal fun CalcItemField(
    itemId: String?, name: String, megaTypes: List<String>?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, paired: Boolean = false,
) = CalcFieldFrame("Item", onClick, modifier, enabled, leading = itemId?.let { id -> { ItemTile(id, megaTypes, size = ITEM_ICON.dp) } }, paired = paired) { colour ->
        FitText(name, MaterialTheme.pokiType.body, color = colour)
    }

/** "Ability  Sand Veil ▾", with the not-in-Champions note under an ability the game does not have yet. */
@Composable
internal fun CalcAbilityField(ability: Ability, onClick: () -> Unit, modifier: Modifier = Modifier, paired: Boolean = false) =
    CalcFieldFrame("Ability", onClick, modifier, paired = paired) { colour ->
        Column {
            FitText(ability.name, MaterialTheme.pokiType.body, color = if (ability.champions) colour else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!ability.champions) NotInChampionsNote()
        }
    }

/** "Nature  Adamant ▲Atk ▼SpA": the name never wraps; the stat change shrinks with it or moves to a short second line ([fit]). */
@Composable
internal fun CalcNatureField(nature: Nature, fit: NatureFit, onClick: () -> Unit, modifier: Modifier = Modifier) =
    CalcFieldFrame("Nature", onClick, modifier) { colour ->
        val body = MaterialTheme.pokiType.body
        val small = MaterialTheme.pokiType.fieldFloor(body)
        val spoken = Modifier.clearAndSetSemantics { contentDescription = natureSpoken(nature) }
        // The nature picker's own rendering (NatureChange): every arrow in its own slot, so none sits on a letter.
        val gap = Arrangement.spacedBy(NATURE_GAP_DP.dp)
        when (fit) {
            NatureFit.ONE_LINE, NatureFit.ONE_LINE_SMALL -> Row(spoken, horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                val style = if (fit == NatureFit.ONE_LINE) body else small
                Text(nature.displayName, style = style, color = colour, maxLines = 1, softWrap = false)
                NatureChange(nature, style)
            }
            NatureFit.TWO_LINES -> Column(spoken) {
                FitText(nature.displayName, body, color = colour)
                Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) { NatureChange(nature, small) }
            }
        }
    }
