package app.pokihelp.feature.teams.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.MarkedTypeChip
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.DefenseGroups
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.abilityImmunityNote
import app.pokihelp.feature.teams.countWords
import app.pokihelp.feature.teams.coverageSentence
import app.pokihelp.feature.teams.defenseGroups
import app.pokihelp.feature.teams.defenseSummary
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY

/** The team's weak, even and resisted types; a row opens the weakness screen (who walls it, fixes, the whole-Dex type filter). */
@Composable
internal fun DefenseTab(part: DefensePart, updating: Boolean, onOpenWeakness: (type: String) -> Unit) = PixelCard {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Team weaknesses", Modifier.weight(1f))
        UpdatingText(updating)
    }
    Text(defenseSummary(part.types), style = MaterialTheme.pokiType.body)
    if (part.types.any { it.weakSpot }) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.warn, null, tint = MaterialTheme.colorScheme.error)
        Text("Weak spot: 2 or more members weak, few answers.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
    Text("Counts types and abilities like Levitate. Items are not counted.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (part.types.any { !it.neutral }) DefenseSections(defenseGroups(part.types), onOpenWeakness.takeIf { WEAKNESS_READY })
}

/** Weak to (one row each), Even and Resisted (chip rows), then Neutral; empty sections are left out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefenseSections(g: DefenseGroups, onOpen: ((String) -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    if (g.weakTo.isNotEmpty()) DefenseSection("Weak to") {
        val chipWidth = typeChipWidth(g.weakTo.map { it.type })
        g.weakTo.forEach { cov -> WeakToRow(cov, chipWidth, onOpen?.let { { it(cov.type) } }) }
    }
    // The shield key shows once, above the first chip row that uses it.
    val keyIn = listOf(g.even, g.resisted).firstOrNull { list -> list.any { it.immune > 0 } }
    val shield: @Composable (TypeCoverage) -> Unit = { if (it.immune > 0) PixelIcon(PixelIcons.immune, null, tint = MaterialTheme.pokiColors.success) }
    if (g.even.isNotEmpty()) DefenseSection("Even") {
        Text("Hit as many members hard as they resist.", style = t.body, color = c.onSurfaceVariant)
        // With the weakness screen, Even types become rows too, so each is a 48dp target.
        if (onOpen != null) {
            val chipWidth = typeChipWidth(g.even.map { it.type })
            g.even.forEach { cov -> WeakToRow(cov, chipWidth) { onOpen(cov.type) } }
        } else {
            if (keyIn === g.even) ImmuneKey()
            ChipFlow(g.even, ::coverageSentence, shield)
        }
    }
    if (g.resisted.isNotEmpty()) DefenseSection("Resisted") {
        if (keyIn === g.resisted) ImmuneKey()
        ChipFlow(g.resisted, ::coverageSentence, shield)
    }
    abilityImmunityNote(g.weakTo + g.even + g.resisted)?.let { Text(it, style = t.body, color = c.onSurfaceVariant) }
    NeutralRow(g.neutral.map { it.type })
}

/** Shield + "A member is immune.": the key for the shield after a chip. */
@Composable
private fun ImmuneKey() = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(PixelIcons.immune, null, tint = MaterialTheme.pokiColors.success)
    Text("A member is immune.", Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A small heading over its rows, which sit closer together than the card's sections. */
@Composable
private fun DefenseSection(title: String, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PixelText(title, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }

/** Width of the widest chip among [types], so the chips in a column line up (2dp extra for the chip's slab). */
@Composable
private fun typeChipWidth(types: List<String>): Dp {
    val label = MaterialTheme.pokiType.label
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val chipPad = narrowPad(8.dp, 6.dp) // TypeChip's own side padding
    val key = types.joinToString(",") // a String key: the caller's list is rebuilt every recomposition
    return remember(key, measurer, label, density, chipPad) {
        with(density) { types.maxOf { measurer.measure(it.uppercase(), label, softWrap = false, maxLines = 1).size.width }.toDp() } + chipPad * 2 + 2.dp
    }
}

/** Chip, then "2 weak · 1 resist" coloured by kind; a weak spot adds the warn icon and word, which wrap under the counts when short of room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeakToRow(cov: TypeCoverage, chipWidth: Dp, onOpen: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val words = countWords(cov)
    // Non-breaking spaces inside each count, so the line only wraps after a "·".
    val counts = buildAnnotatedString {
        words.forEachIndexed { i, w ->
            if (i > 0) append("\u00A0· ")
            withStyle(SpanStyle(color = if (w.endsWith(" weak")) c.error else x.success)) { append(w.replace(' ', '\u00A0')) }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onOpen != null) Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open details", onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = coverageSentence(cov) + (if (cov.weakSpot) ", weak spot" else "") + if (onOpen != null) ". Open details" else ""
                if (onOpen != null) { role = Role.Button; onClick("Open details") { onOpen(); true } }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(chipWidth)) { TypeChip(cov.type, symbol = false) } // the counts and the weak-spot tag need the line
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(counts, style = MaterialTheme.pokiType.body)
            if (cov.weakSpot) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.warn, null, tint = c.error)
                Text("Weak\u00A0spot", style = MaterialTheme.pokiType.body, color = c.error)
            }
        }
        if (onOpen != null) PixelIcon(PixelIcons.chevronRight, null)
    }
}

/** Wrapping chips for [list]; [spoken] names each for TalkBack (the row reads as one sentence), [after] draws a mark after a chip. */
@Composable
private fun ChipFlow(list: List<TypeCoverage>, spoken: (TypeCoverage) -> String, after: @Composable (TypeCoverage) -> Unit = {}) =
    TypeChipFlow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = list.joinToString("; ") { spoken(it) } },
        gap = Spacing.sm, lineGap = Spacing.sm,
    ) {
        list.forEach {
            MarkedTypeChip(it.type) { after(it) }
        }
    }

/** Types nobody is weak to, resists or is immune to: one wrapping row of small chips instead of tiles. Nothing when empty. */
@Composable
private fun NeutralRow(types: List<String>) {
    if (types.isEmpty()) return
    TypeChipFlow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Neutral: ${types.joinToString(", ")}" },
        gap = Spacing.xs, lineGap = Spacing.xs,
    ) {
        Text("Neutral", Modifier.padding(end = Spacing.xs), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        types.forEach { TypeChip(it, size = ChipSize.Sm) }
    }
}
