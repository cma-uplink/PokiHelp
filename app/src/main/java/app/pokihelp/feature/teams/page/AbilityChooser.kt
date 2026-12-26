package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PinnedChoice
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.PickRow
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
 * A team member's ability (wave 4): one-tap chips for the species' abilities, and under them one line with what the chosen one
 * does (its short effect, shrinking then ending in "…") and its share of the Pokémon's sets. A long press on a chip shows that
 * ability's whole effect in the line, wrapped. With four abilities or more, or when the chips would not fit one row (360 dp at
 * large text), the chips become one select row that opens [AbilityPickSheet]. [recommended] wears a small star. [onPick] null
 * (a foe's set): the chosen ability and its line only, nothing to tap.
 */
@Composable
internal fun AbilityChooser(
    abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: ((String) -> Unit)?, modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    var peek by rememberSaveable(abilities.map { it.id }) { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val chosen = abilities.firstOrNull { it.id == selected }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onPick == null) chosen?.let { Text(it.name, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        else ChipsOrSelect(
            abilityChipsAllowed(abilities.size),
            chips = {
                LabelGroup(pixel = false) { // the editor's option chips are all the body face (see MostUsedChips)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        abilities.forEach { a ->
                            PixelFilterChip(
                                a.name, a.id == selected, { peek = null; onPick(a.id) },
                                Modifier.longPressAction(SHOW_ABILITY_EFFECT) { peek = if (peek == a.id) null else a.id },
                                leading = if (a.id == recommended) { { RecommendedStar() } } else null, role = Role.RadioButton,
                            )
                        }
                    }
                }
            },
            select = { AbilitySelectRow(chosen, a = recommended == selected) { sheet = true } },
        )
        val shown = abilities.firstOrNull { it.id == peek } ?: chosen
        shown?.let { a -> AbilityLine(a, share[a.id], open = a.id == peek) }
    }
    if (sheet && onPick != null) AbilityPickSheet(abilities, selected, share, recommended, { onPick(it); sheet = false }) { sheet = false }
}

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
private fun RecommendedStar() = PixelIcon(PixelIcons.star, "Recommended", size = 16.dp, tint = LocalContentColor.current)

/** The chosen ability as one 48 dp select row ("Rough Skin ▾") that opens the sheet; "Choose an ability" when none is. */
@Composable
private fun AbilitySelectRow(chosen: Ability?, a: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).semantics { contentDescription = "Ability: ${chosen?.name ?: "none"}. Choose ability" },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 10.dp, vertical = 4.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (a) RecommendedStar()
            FitText(chosen?.name ?: "Choose an ability", MaterialTheme.pokiType.body, Modifier.weight(1f), color = if (chosen != null) c.onSurface else c.onSurfaceVariant)
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/**
 * The line under the chips: the ability's short effect (one line; [open] after a long press: "Name: effect", wrapped) and its
 * share at the end. "Not in Champions yet" for one the game lacks.
 */
@Composable
private fun AbilityLine(a: Ability, share: Double?, open: Boolean) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = abilityLineSpoken(a, share) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val text = if (a.desc.isEmpty()) a.name else a.desc
            if (open) Text("${a.name}: ${a.desc.ifEmpty { "no description" }}", Modifier.weight(1f), style = t.body, color = muted)
            else FitText(text, t.body, Modifier.weight(1f), color = muted)
            share?.let { Text("${sharePercent(it)}%", style = t.numberMid, color = valueInk(onSelection = false), maxLines = 1, softWrap = false) }
        }
        if (!a.champions) NotInChampionsNote(muted, Modifier.clearAndSetSemantics {}, text = "${a.name}: not in Champions yet")
    }
}

/**
 * The ability sheet for a Pokémon with many abilities: the same frame as the item picker (search, the chosen one pinned, then
 * the rest, each with its one-line effect and its share). An ability is always needed, so the pinned block has no ×.
 */
@Composable
internal fun AbilityPickSheet(
    abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: (String) -> Unit, onDismiss: () -> Unit,
) = PickerDialog("Choose ability", onDismiss) { AbilityPickBody(abilities, selected, share, recommended, onPick) }

/** [AbilityPickSheet]'s content without the sheet, so a preview can show it. */
@Composable
internal fun ColumnScope.AbilityPickBody(abilities: List<Ability>, selected: String?, share: Map<String, Double>, recommended: String?, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val rest = remember(abilities, selected, query) {
        filterByName(abilities.filter { it.id != selected }, query) { it.name }.sortedWith(compareBy({ !it.champions }, { -(share[it.id] ?: 0.0) }))
    }
    val chosen = abilities.firstOrNull { it.id == selected }
    PickerSheetBody(
        PickerControls(query, { query = it }, "Search ${abilities.size} abilities"), listOf<Pair<String?, List<Ability>>>(null to rest),
        { it.id }, noMatchText("ability", false),
        pinned = {
            chosen?.let { a ->
                PinnedChoice("Chosen: " + abilityLineSpoken(a, share[a.id]), Modifier.padding(top = 4.dp, bottom = 8.dp)) { muted ->
                    AbilityRowText(a, share[a.id], a.id == recommended, muted, onSelection = true)
                }
            }
        },
    ) { a ->
        PickRow(false, { onPick(a.id) }, minHeight = 56.dp, spoken = abilityLineSpoken(a, share[a.id]), role = Role.RadioButton) { muted ->
            AbilityRowText(a, share[a.id], a.id == recommended, muted, onSelection = false)
        }
    }
}

/** An ability row's two lines: the name (star, share at the end), then its one-line effect. */
@Composable
private fun AbilityRowText(a: Ability, share: Double?, recommended: Boolean, muted: Color, onSelection: Boolean) {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText(a.name, t.body, Modifier.weight(1f, fill = false), color = if (a.champions) Color.Unspecified else muted, fontWeight = FontWeight.SemiBold)
            if (recommended) RecommendedStar()
        }
        share?.let { Text("${sharePercent(it)}%", style = t.numberMid, color = valueInk(onSelection), maxLines = 1, softWrap = false) }
    }
    if (!a.champions) NotInChampionsNote(muted)
    else if (a.desc.isNotEmpty()) FitText(a.desc, t.body, color = muted)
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
