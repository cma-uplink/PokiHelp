package app.pokihelp.feature.teams.page

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.feature.teams.valueInk

/** Four abilities or more never fit one chip row at 360 dp: they open a sheet instead. */
internal const val ABILITY_CHIPS_MAX = 3

/** What TalkBack calls a chip's long press. */
internal const val SHOW_ABILITY_EFFECT = "Show what it does"

/** Whether the abilities can show as chips at all; one row that still overflows the width also switches to the select row. */
internal fun abilityChipsAllowed(count: Int): Boolean = count in 1..ABILITY_CHIPS_MAX

/**
 * The line under the ability chips, read aloud as one sentence: "Rough Skin: Pokemon making contact … 92% of its sets."
 * Abilities Champions lacks say so.
 */
internal fun abilityLineSpoken(a: Ability, share: Double?): String = buildString {
    append(a.name)
    if (!a.champions) append(", not in Champions yet")
    if (a.desc.isNotEmpty()) append(": ").append(a.desc.trimEnd('.')).append('.')
    share?.let { append(" ${sharePercent(it)}% of its sets.") }
}

/**
 * A team member's ability (T10): one chip for each of the species' abilities, and under them one caption with what the chosen one does.
 * A long press on a chip shows that ability's whole effect there, with its share of the Pokémon's sets and what [note] adds. With four
 * abilities or more, or when the chips would not fit one row (360 dp at large text), the chips become one select row that opens
 * [AbilityPickSheet], where [recommended] wears its star. [source]: whose numbers the shares are.
 */
@Composable
internal fun AbilityChooser(
    abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier,
    source: String? = null, note: (Ability) -> String? = { null },
) {
    var peek by rememberSaveable(abilities.map { it.id }) { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val chosen = abilities.firstOrNull { it.id == selected }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ChipsOrSelect(
            abilityChipsAllowed(abilities.size),
            chips = {
                LabelGroup(pixel = false) {
                    Row(Modifier.heightIn(min = 44.dp).drawnHeight(CHIP_LINE), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        abilities.forEach { a ->
                            PixelFilterChip(
                                a.name, a.id == selected, { peek = null; onPick(a.id) },
                                Modifier.longPressAction(SHOW_ABILITY_EFFECT) { peek = if (peek == a.id) null else a.id }, role = Role.RadioButton,
                            )
                        }
                    }
                }
            },
            select = { AbilitySelectRow(chosen) { sheet = true } },
        )
        val open = abilities.firstOrNull { it.id == peek }
        (open ?: chosen)?.let { a -> AbilityLine(a, share[a.id], open != null, source, if (open != null) note(a) else null) }
    }
    if (sheet) AbilityPickSheet(abilities, selected, share, recommended, { onPick(it); sheet = false }, { sheet = false }, source)
}
/** The chips' line, less than their 48dp targets. */
private val CHIP_LINE = 44.dp

/** The chip row when it fits the width on one line ([allowed]), else [select]: measured, never guessed. */
@Composable
private fun ChipsOrSelect(allowed: Boolean, chips: @Composable () -> Unit, select: @Composable () -> Unit) = SubcomposeLayout { constraints ->
    if (allowed) {
        val row = subcompose("chips", chips).map { it.measure(Constraints(maxHeight = constraints.maxHeight)) }
        val width = row.maxOfOrNull { it.width } ?: 0
        if (width <= constraints.maxWidth) return@SubcomposeLayout layout(width, row.maxOfOrNull { it.height } ?: 0) { row.forEach { it.place(0, 0) } }
    }
    val full = constraints.copy(minWidth = constraints.maxWidth)
    val rows = subcompose("select", select).map { it.measure(full) }
    layout(constraints.maxWidth, rows.maxOfOrNull { it.height } ?: 0) { rows.forEach { it.place(0, 0) } }
}

/** The small star on the recommended ability (most used, else the one that boosts most of its moves). */
@Composable
private fun RecommendedStar() = PixelIcon(PixelIcons.starFilled, "Recommended", size = 16.dp, fine = false)

/** The chosen ability as one select row ("Rough Skin ▾") that opens the sheet; "Choose an ability" when none is. */
@Composable
private fun AbilitySelectRow(chosen: Ability?, onClick: () -> Unit) = SelectRow(
    "Ability", chosen?.name ?: "Choose an ability", onClick,
    Modifier.clearAndSetSemantics { contentDescription = "Ability: ${chosen?.name ?: "none"}. Choose ability"; role = Role.Button; onClick { onClick(); true } },
    labelShown = false, empty = chosen == null,
)

/**
 * The caption under the chips: the ability's short effect ([open] after a long press: "Name: effect", whole, with its share and the
 * [note]). "Not in Champions yet" for one the game lacks.
 */
@Composable
private fun AbilityLine(a: Ability, share: Double?, open: Boolean, source: String?, note: String?) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = abilityLineSpoken(a, share) + (note?.let { " $it." } ?: "") }) {
        val text = if (open) "${a.name}: ${a.desc.ifEmpty { "no description" }}" else shortEffect(a.desc).ifEmpty { a.name }
        Text(text, Modifier.clearAndSetSemantics {}, style = t.caption, color = soft, maxLines = if (open) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
        if (open) listOfNotNull(share?.let { "${sharePercent(it)}% of its sets" }, source.takeIf { share != null }, note).takeIf { it.isNotEmpty() }?.let {
            Text(it.joinToString(" · "), Modifier.clearAndSetSemantics {}, style = t.caption, color = soft)
        }
        if (!a.champions) NotInChampionsNote(soft, Modifier.clearAndSetSemantics {}, text = "${a.name}: not in Champions yet")
    }
}

/** The ability pop-up (T17): the chosen one in ink, then the others, each with its whole effect, its share and the star on the best one. */
@Composable
internal fun AbilityPickSheet(
    abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: (String) -> Unit, onDismiss: () -> Unit, source: String? = null,
) = PickerDialog("Choose ability", onDismiss) { AbilityPickBody(abilities, selected, share, recommended, onPick, source) }

/** From this many abilities on, the list has a search. */
internal const val ABILITY_SEARCH_FROM = 7

/** [AbilityPickSheet]'s content without the sheet, so a preview can show it. */
@Composable
internal fun ColumnScope.AbilityPickBody(abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: (String) -> Unit, source: String? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    val rest = remember(abilities, selected, query) {
        filterByName(abilities.filter { it.id != selected }, query) { it.name }.sortedWith(compareBy({ !it.champions }, { -(share[it.id] ?: 0.0) }))
    }
    if (abilities.size >= ABILITY_SEARCH_FROM) PixelSearchBar(query, { query = it }, "Search ${abilities.size} abilities", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).hideKeyboardOnDrag().selectableGroup(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        abilities.firstOrNull { it.id == selected }?.let { a ->
            item(key = "chosen") {
                SelectedRow(abilityRowSpoken(a, share[a.id], a.id == recommended), onClick = { onPick(a.id) }, padding = PaddingValues(start = 8.dp, top = 8.dp, end = 16.dp, bottom = 10.dp)) {
                    AbilityRowText(a, share[a.id], a.id == recommended, onSelection = true)
                }
            }
        }
        itemsIndexed(rest, key = { _, a -> a.id }) { i, a ->
            Column(
                Modifier.fillMaxWidth().heightIn(min = 55.dp).pixelClickable(role = Role.RadioButton) { onPick(a.id) }
                    .clearAndSetSemantics { contentDescription = abilityRowSpoken(a, share[a.id], a.id == recommended); role = Role.RadioButton; this.selected = false; onClick { onPick(a.id); true } }
                    .padding(top = 7.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) { AbilityRowText(a, share[a.id], a.id == recommended, onSelection = false) }
            if (i < rest.lastIndex) PixelDivider()
        }
        if (source != null && share.isNotEmpty()) item(key = "source") { ShareCaption("Share of its sets · $source", Modifier.padding(top = 8.dp)) }
        if (rest.isEmpty() && query.isNotBlank()) item(key = "empty") {
            Text(noMatchText("ability", false), Modifier.padding(top = 16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** An ability's row for TalkBack: the chooser's line, and whether it is the recommended one. */
private fun abilityRowSpoken(a: Ability, share: Double?, recommended: Boolean): String = (if (recommended) "Recommended. " else "") + abilityLineSpoken(a, share)

/** An ability row: the name with "★ Recommended" and its share at the end, then its effect, never cut. */
@Composable
private fun AbilityRowText(a: Ability, share: Double?, recommended: Boolean, onSelection: Boolean) {
    val t = MaterialTheme.pokiType
    val soft = if (onSelection) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(a.name, Modifier.weight(1f, fill = false), style = t.cardTitle, color = if (a.champions) Color.Unspecified else soft)
            if (recommended) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                RecommendedStar()
                Text("Recommended", style = t.caption, maxLines = 1, softWrap = false)
            }
        }
        share?.let { Text("${sharePercent(it)}%", style = t.numberDense, fontWeight = FontWeight.SemiBold, color = if (onSelection) LocalContentColor.current else valueInk(false), maxLines = 1, softWrap = false) }
    }
    if (!a.champions) NotInChampionsNote(soft)
    if (a.desc.isNotEmpty()) Text(a.desc, style = t.body, color = soft)
}

@Composable
internal fun AbilityPickerPreview(dark: Boolean) {
    run {
        val two = listOf(
            Ability("sandveil", "Sand Veil", "If Sandstorm is active, this Pokemon's evasiveness is 1.25×; immunity to Sandstorm."),
            Ability("roughskin", "Rough Skin", "Pokemon making contact with this Pokemon lose 1/8 of their max HP."),
        )
        val four = listOf(
            Ability("innerfocus", "Inner Focus", "This Pokemon cannot be made to flinch. Immune to Intimidate."),
            Ability("steadfast", "Steadfast", "If this Pokemon flinches, its Speed is raised by 1 stage."),
            Ability("justified", "Justified", "This Pokemon's Attack is raised by 1 stage after it is damaged by a Dark-type move."),
            Ability("prankster", "Prankster", "This Pokemon's non-damaging moves have their priority increased by 1.", champions = false),
        )
        val share = mapOf("roughskin" to 0.92, "sandveil" to 0.08, "innerfocus" to 0.71, "justified" to 0.29)
        // The page: the chooser for two abilities and the one for four, dimmed under the picker the second one opens.
        PickerDialogPreview("Choose ability", dark, page = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AbilityChooser(two, "roughskin", share, "roughskin", {})
                AbilityChooser(four, "innerfocus", share, "innerfocus", {})
            }
        }) { AbilityPickBody(four, "innerfocus", share, "innerfocus", {}) }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f) @Composable private fun AbilityPickerSmall() = AbilityPickerPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun AbilityPickerSmallDark() = AbilityPickerPreview(true)
