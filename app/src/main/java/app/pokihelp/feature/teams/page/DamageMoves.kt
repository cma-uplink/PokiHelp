package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RollBar
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.formatRange

/** The thin bar's height under an attack: flat, square ends, our pixel look. */
internal val DAMAGE_BAR = 8.dp

/** The share of the bar the sure part ([min]) and the roll ([max]) fill, each 0..1: a hit past 100% fills the bar. */
internal fun barFill(minPercent: Double, maxPercent: Double): Pair<Float, Float> =
    (minPercent / 100.0).coerceIn(0.0, 1.0).toFloat() to (maxPercent / 100.0).coerceIn(0.0, 1.0).toFloat()

/**
 * One direction's attacks under its line ("GARCHOMP → INCINEROAR"): those that do damage, the strongest first. What does nothing here is
 * named with its reason in one small line under them. A tap on a row opens the calc with that attack and both sets ([onOpen]); a long
 * press says what else changes it.
 */
@Composable
internal fun MoveSection(from: Species, to: Species, lines: List<DamageLine>, onOpen: (CalcInputs) -> Unit) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val (hits, blanks) = remember(lines) { lines.partition { koBand(it.hit) != null } }
    var notes by remember { mutableStateOf<DamageLine?>(null) }
    val names = displayName(from) to displayName(to)
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Spacing.xs).height(24.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).clearAndSetSemantics { contentDescription = "${names.first} attacks ${names.second}"; heading() },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(names.first.uppercase(), Modifier.weight(1f, fill = false), style = t.eyebrow, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelGlyph(Glyphs.arrowRight, tint = dim)
        Text(names.second.uppercase(), Modifier.weight(1f, fill = false), style = t.eyebrow, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (lines.isEmpty()) Text("No attack in its set.", Modifier.padding(vertical = 12.dp), style = t.body, color = dim)
    hits.forEach { l ->
        MoveDamageRow(l, onOpen) { notes = l }
        PixelDivider()
    }
    if (blanks.isNotEmpty()) Muted(blanks.joinToString(" · ") { "${it.hit.move.name}: ${lineNotes(it).first()}" }, Modifier.padding(vertical = Spacing.sm))
    notes?.let { MoveNotesSheet(it, onOpen) { notes = null } }
}

/**
 * Type, name and category with the range at the end; the bar in its KO colour ([koBand]); then the hits it takes and what matters most
 * about the number ([rowNote]). At a lower HP because it moves second, a line says so. TalkBack: one sentence with everything.
 */
@Composable
internal fun MoveDamageRow(l: DamageLine, onOpen: (CalcInputs) -> Unit, onNotes: () -> Unit = {}) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val d = l.hit.damage
    val move = l.hit.move
    val band = koBand(l.hit) ?: return
    val calc = l.calc
    val (low, high) = barFill(d.minPercent, d.maxPercent)
    Column(
        Modifier.fillMaxWidth()
            .then(if (calc != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open in Calc") { onOpen(calc) } else Modifier)
            .longPressAction(MOVE_NOTES, onNotes)
            .clearAndSetSemantics {
                contentDescription = moveRowSpoken(l)
                if (calc != null) { role = Role.Button; onClick("Open in Calc") { onOpen(calc); true } }
                onLongClick(MOVE_NOTES) { onNotes(); true }
            }
            .padding(top = 7.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TypeIcon(move.type, nameOnLongPress = false)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(move.name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MoveCategorySymbol(move.category, nameOnLongPress = false)
            }
            Text(formatRange(d.minPercent, d.maxPercent), style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        RollBar(low, high, MaterialTheme.scales.ko.getValue(band).band)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            KoWord(hitsWords(l), band)
            Text(rowNote(l), Modifier.weight(1f), style = t.caption, color = dim, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        hurtText(l)?.let { StatusText(it, StatusTone.WARN) }
    }
}

private const val MOVE_NOTES = "What changes it"

/** "At 62% HP when it moves second: 30.1–35.6%"; null when that changes nothing. */
private fun hurtText(l: DamageLine): String? = l.hurt?.let { "At ${l.hurtHp}% HP when it moves second: ${formatRange(it.damage.minPercent, it.damage.maxPercent)}" }

/** The rest about one attack: its KO chance, effectiveness, priority, accuracy and any catch, and every item, ability or field that changed the number. */
@Composable
private fun MoveNotesSheet(l: DamageLine, onOpen: (CalcInputs) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = l.hit.move.name) {
    Column(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        (rowNotes(l) + listOfNotNull(SPREAD_NOTE.takeIf { l.spread }, itemNote(l), hurtText(l))).forEach { Text(it, style = MaterialTheme.pokiType.body) }
        l.calc?.let { calc -> PixelButton("Open in Calc", { onDismiss(); onOpen(calc) }, Modifier.fillMaxWidth().padding(top = Spacing.sm), PixelButtonStyle.Secondary, icon = PixelIcons.calc) }
    }
}
