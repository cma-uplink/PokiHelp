package app.pokihelp.feature.teams.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.gainText
import kotlin.math.abs

/** Which Pokémon the picker keeps by My Pokémon (T12b). */
internal enum class MineFilter(val label: String) { ANY("Any"), ONLY("Only mine"), NOT("Not mine") }

/** What the points at the end of a row say: up, down or no change. */
internal fun pointsUp(value: String): Boolean? = when { value.startsWith("+") && value.any { it in '1'..'9' } -> true; value.startsWith("−") || value.startsWith("-") -> false; else -> null }

/** How many filters are on: My Pokémon, the types, and the move and ability filters. */
internal fun pickerFilterCount(mine: Boolean, types: Int, queryFilters: Int): Int = (if (mine) 1 else 0) + types + queryFilters

/** A row's one reason: the first good one, else the warning, so a row that only costs says what. */
internal fun rowReason(notes: List<Reason>): Reason? = notes.firstOrNull { !it.isWarning } ?: notes.firstOrNull()

/** What a row says: its [text], and the [warning] behind it when the Pokémon also costs the team something. */
internal data class RowReason(val text: String?, val warning: String?)

/** The rows' reasons by id, from the top: each takes its first good one that no row above says already, so neighbours don't all read the same. */
internal fun rowReasons(rows: List<Pair<String, List<Reason>>>): Map<String, RowReason> {
    val said = HashSet<String>()
    return rows.associate { (id, notes) ->
        val text = (notes.firstOrNull { !it.isWarning && it.text !in said } ?: rowReason(notes))?.text
        if (text != null) said += text
        id to RowReason(text, notes.firstOrNull { it.isWarning }?.text)
    }
}

private val Reason.isWarning: Boolean get() = tone == Tone.WARN || tone == Tone.BAD

/** What the "Why" pop-up says under its bars: the reason for the biggest fall first, then what the row had no room for. */
internal fun whyLines(notes: List<Reason>, shown: String? = rowReason(notes)?.text): List<String> {
    val (warn, good) = notes.partition { it.isWarning }
    return (warn + good.filter { it.text != shown }).map { it.text }
}

/** "2 more forms", "1 more form". */
internal fun formsLabel(count: Int): String = "$count more form${if (count == 1) "" else "s"}"

/** The parts of a score that change it, biggest first: what would read "+0" is left out. */
internal fun whyParts(parts: List<PartDelta>): List<PartDelta> = parts.filter { abs(it.points) >= 0.05 }

/** How far a part's bar reaches from the middle, 0..1: the biggest part fills most of its half. */
internal fun whyBar(points: Double, parts: List<PartDelta>): Float {
    val top = parts.maxOfOrNull { abs(it.points) } ?: return 0f
    return if (top == 0.0) 0f else (WHY_BAR_FULL * abs(points) / top).toFloat()
}

private const val WHY_BAR_FULL = 0.88

/** How many rows the picker's first view holds before "Show more". */
internal const val FIRST_PICKS = 7

/** The first view of a list nobody has searched or filtered; the whole list once [all] is asked for. */
internal fun <T> firstPicks(rows: List<T>, all: Boolean, narrowed: Boolean): List<T> = if (all || narrowed || rows.size <= FIRST_PICKS) rows else rows.take(FIRST_PICKS)

/** "Garchomp is already on your team (Species Clause).", or for another form of one that is. */
internal fun takenLine(name: String, onTeam: Boolean): String =
    if (onTeam) "$name is already on your team (Species Clause)." else "Your team already has a form of $name (Species Clause)."

/**
 * The picker's filters (T12b): five select rows, each with a list of its own, then Clear and the gold "Show 24", which counts live.
 */
@Composable
internal fun PickerFiltersBody(
    order: PickSort, onOrder: () -> Unit, mine: MineFilter, onMine: () -> Unit, types: List<String>, onTypes: () -> Unit,
    moveLabel: String, onMove: () -> Unit, abilityLabel: String, onAbility: () -> Unit, count: Int, onClear: (() -> Unit)?, onShow: () -> Unit,
) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SelectRow("Order", order.label, onOrder)
    SelectRow("My Pokémon", mine.label, onMine)
    SelectRow("Type", onTypes) { colour ->
        if (types.isEmpty()) SelectValue("Any", colour)
        else Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            types.forEach { TypeIcon(it, size = 16.dp, nameOnLongPress = false) }
            SelectValue(types.joinToString(", ") { it.replaceFirstChar(Char::uppercase) }, colour)
        }
    }
    SelectRow("Move", moveLabel, onMove)
    SelectRow("Ability", abilityLabel, onAbility)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton("Clear", onClear ?: {}, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = onClear != null, spokenText = "Clear all filters")
        PixelButton("Show $count", onShow, Modifier.weight(1f), spokenText = "Show $count Pokémon")
    }
}

/** One choice of several as a list (T12c): the chosen one in ink with a check, the rest under it 48 high. A tap applies at once. */
@Composable
internal fun <T> ChoiceListBody(options: List<T>, chosen: T, label: (T) -> String, note: (T) -> String? = { null }, onPick: (T) -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp).selectableGroup(),
) {
    options.forEachIndexed { i, o ->
        val text = @Composable { colour: Color ->
            Text(label(o), style = MaterialTheme.pokiType.cardTitle)
            note(o)?.let { Text(it, style = MaterialTheme.pokiType.caption, color = colour) }
        }
        if (o == chosen) SelectedRow(
            label(o), onClick = { onPick(o) }, padding = PaddingValues(start = 8.dp, end = 12.dp), minHeight = 48.dp, trailing = { PixelGlyph(Glyphs.check) },
        ) { muted -> text(muted) }
        else {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.RadioButton) { onPick(o) }.semantics(mergeDescendants = true) { selected = false },
                verticalAlignment = Alignment.CenterVertically,
            ) { Column(Modifier.weight(1f)) { text(MaterialTheme.colorScheme.onSurfaceVariant) } }
            if (i < options.lastIndex && options[i + 1] != chosen) PixelDivider()
        }
    }
}

/**
 * "Why +4.2" (T12a): the Pokémon, one bar per part of the score that changes (right of the middle is good, left costs), the reasons the row
 * had no room for, its other forms, and the gold button that adds it.
 */
@Composable
internal fun PickWhyBody(
    s: Species, shown: String?, usage: String?, notOwned: Boolean, number: PickNumber, forms: List<Pair<String, String?>>, onForm: (Int) -> Unit, onAdd: () -> Unit,
) = Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(s.spriteId, s.types.firstOrNull() ?: "normal", Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(displayName(s), style = t.cardTitle)
            if (usage != null || notOwned) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                usage?.let { Text(it, style = t.caption, color = soft) }
                if (notOwned) MiniTag("Not owned", dense = true)
            }
        }
    }
    val parts = whyParts(number.parts)
    PixelDivider(Modifier.padding(top = 4.dp))
    Column(Modifier.padding(vertical = 4.dp)) {
        parts.forEach { p ->
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.part.label, Modifier.weight(1f), style = t.body)
                MiddleBar(whyBar(p.points, parts), p.points > 0)
                Text(
                    gainText(p.points), Modifier.widthIn(min = 36.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                    color = if (p.points > 0) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error,
                )
            }
        }
        if (parts.isEmpty()) Text("It changes no part of the score.", Modifier.padding(vertical = 4.dp), style = t.body, color = soft)
    }
    PixelDivider()
    val lines = whyLines(number.notes, shown ?: rowReason(number.notes)?.text)
    Column(Modifier.padding(top = if (lines.isEmpty()) 4.dp else 8.dp, bottom = if (lines.isEmpty()) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { Text(it, style = t.body, color = soft) }
    }
    if (forms.isNotEmpty()) {
        var open by rememberSaveable { mutableStateOf(false) }
        LeadRow(formsLabel(forms.size), { open = !open }, open = open)
        if (open) forms.forEachIndexed { i, (name, value) ->
            NameCaptionRow(name, null, { onForm(i) }, trailing = value?.let { v -> { ChangeNumber(v, pointsUp(v), style = t.label) } })
        }
    }
    PixelButton("Add ${displayName(s)}", onAdd, Modifier.fillMaxWidth())
}

/** A 112 by 8 bar that starts in the middle: [share] of its half to the right in green ([good]) or to the left in red. The number beside it says it. */
@Composable
private fun MiddleBar(share: Float, good: Boolean) {
    val track = MaterialTheme.pokiColors.track
    val fill = if (good) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(112.dp, 8.dp)) {
        drawRect(track)
        val half = size.width / 2
        val w = kotlin.math.round(half * share)
        drawRect(fill, Offset(if (good) half else half - w, 0f), Size(w, size.height))
        drawRect(ink, Offset(kotlin.math.round(half), 0f), Size(1.dp.toPx(), size.height))
    }
}
