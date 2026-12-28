package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.MoveTypeTile
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.formatRange

/** The thin bar's height under an attack: flat, square ends, our pixel look. */
internal val DAMAGE_BAR = 8.dp

/** The share of the bar the sure part ([min]) and the roll ([max]) fill, each 0..1: a hit past 100% fills the bar. */
internal fun barFill(minPercent: Double, maxPercent: Double): Pair<Float, Float> =
    (minPercent / 100.0).coerceIn(0.0, 1.0).toFloat() to (maxPercent / 100.0).coerceIn(0.0, 1.0).toFloat()

/**
 * One direction's attacks under its eyebrow ("GARCHOMP → INCINEROAR"), every attack of the set, most damage first. A tap on a row opens
 * the calc with that attack and both sets ([onOpen]).
 */
@Composable
internal fun MoveSection(eyebrow: String, spoken: String, lines: List<DamageLine>, onOpen: (CalcInputs) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        eyebrow.uppercase(), Modifier.heightIn(min = 24.dp).clearAndSetSemantics { contentDescription = spoken; heading() },
        style = t.eyebrow, color = dim, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), contentGap = 0.dp) {
        if (lines.isEmpty()) Text("No attack in its set.", Modifier.padding(vertical = 12.dp), style = t.body, color = dim)
        lines.forEachIndexed { i, l ->
            if (i > 0) PixelDivider()
            MoveDamageRow(l, onOpen)
        }
    }
}

/**
 * Type tile, name and category mark, the range at the end; under them the bar in its KO colour ([koBand]), then the KO words and
 * what else to know, with "spread ×0.75" at the end. An attack that does nothing says why instead of a range. TalkBack: one sentence.
 */
@Composable
internal fun MoveDamageRow(l: DamageLine, onOpen: (CalcInputs) -> Unit) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val d = l.hit.damage
    val move = l.hit.move
    val band = koBand(l.hit)
    val calc = l.calc
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (calc != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open in Calc") { onOpen(calc) } else Modifier)
            .clearAndSetSemantics {
                contentDescription = moveRowSpoken(l)
                if (calc != null) { role = Role.Button; onClick("Open in Calc") { onOpen(calc); true } }
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        MoveTypeTile(move.type, size = 28.dp, nameOnLongPress = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // The name takes what the range leaves; it shrinks to the caption size, then ends in "…".
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        move.name, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                        overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.body.fontSize, stepSize = 0.5.sp),
                    )
                    MoveCategorySymbol(move.category, nameOnLongPress = false)
                }
                if (band != null) Text(formatRange(d.minPercent, d.maxPercent), style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
            if (band != null) DamageBar(d.minPercent, d.maxPercent, band)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(rowNotes(l).joinToString(" · "), Modifier.weight(1f), style = t.caption, color = dim, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                if (l.spread && band != null) Text(SPREAD_NOTE, style = t.caption, color = dim, maxLines = 1, softWrap = false)
            }
            l.hurt?.let { h ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.WARN)
                    Text(
                        "At ${l.hurtHp}% HP when it moves second: ${formatRange(h.damage.minPercent, h.damage.maxPercent)}", Modifier.weight(1f),
                        style = t.caption, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The flat bar: the sure damage solid in the KO band's colour, the roll beyond it at half strength, on a quiet track. */
@Composable
internal fun DamageBar(minPercent: Double, maxPercent: Double, band: KoBand, modifier: Modifier = Modifier) {
    val (sure, roll) = barFill(minPercent, maxPercent)
    val colour = MaterialTheme.scales.ko.getValue(band).band
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Box(modifier.fillMaxWidth().height(DAMAGE_BAR).background(track)) {
        if (roll > 0f) Box(Modifier.fillMaxWidth(roll).height(DAMAGE_BAR).background(colour.copy(alpha = 0.5f)))
        if (sure > 0f) Box(Modifier.fillMaxWidth(sure).height(DAMAGE_BAR).background(colour))
    }
}
