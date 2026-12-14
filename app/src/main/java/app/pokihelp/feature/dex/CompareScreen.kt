package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.statName

/** Compare [aId] with [bId]. Swap and Change act in place, so Back always returns to the Pokémon page. */
@Composable
fun CompareScreen(data: GameData, aId: String, bId: String, modifier: Modifier = Modifier) {
    var a by rememberSaveable { mutableStateOf(aId) }
    var b by rememberSaveable { mutableStateOf(bId) }
    var picking by rememberSaveable { mutableStateOf<CompareSide?>(null) }
    val sa = data.speciesById[a]
    val sb = data.speciesById[b]
    if (sa == null || sb == null) {
        EmptyState(BittoPose.NoResults, "Pokémon not found", "It isn't in the current game data.", modifier)
        return
    }
    CompareContent(data, sa, sb, onSwap = { a = b.also { b = a } }, onChange = { picking = it }, modifier = modifier)
    picking?.let { side ->
        val other = if (side == CompareSide.A) b else a
        val roster = remember(data, other) { compareRoster(data, exclude = other) }
        SpeciesPickerSheet(roster, { id -> if (side == CompareSide.A) a = id else b = id; picking = null }, { picking = null })
    }
}

@Composable
fun CompareContent(data: GameData, a: Species, b: Species, onSwap: () -> Unit, onChange: (CompareSide) -> Unit, modifier: Modifier = Modifier) {
    val aName = displayName(a)
    val bName = displayName(b)
    val wide = LocalWidthClass.current != WidthClass.Compact
    val colors = LocalPokiTypeColors.current
    val aColor = colors[a.types.first()].accent
    val bColor = colors[b.types.first()].accent
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SideCard(a, aName, { onChange(CompareSide.A) }, Modifier.weight(1f))
                PixelIconButton(PixelIcons.compare, "Swap sides", onSwap)
                SideCard(b, bName, { onChange(CompareSide.B) }, Modifier.weight(1f))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SideCard(a, aName, { onChange(CompareSide.A) })
                PixelIconButton(PixelIcons.swap, "Swap sides", onSwap)
                SideCard(b, bName, { onChange(CompareSide.B) })
            }
        }

        SectionCard("Base stats", icon = VoxelIcons.tiers) {
            Legend(a, aName, b, bName)
            statDiffs(a, b).forEach { d ->
                val label = d.stat?.let(::statName) ?: "Total"
                val verdict = when (d.winner) {
                    CompareSide.A -> "$aName +${d.diff}"
                    CompareSide.B -> "$bName +${-d.diff}"
                    null -> "Equal"
                }
                PairBlock(label, d.a, d.b, if (d.stat == null) maxOf(780, d.a, d.b) else 255, d.winner, verdict, aName, bName, aColor, bColor)
            }
        }

        val speed = remember(a, b) { speedCompare(a, b) }
        SectionCard("Speed at level 50", icon = VoxelIcons.tiers) {
            Text(speedSummaryText(speed.summary, aName, bName), style = MaterialTheme.typography.titleMedium)
            val max = maxOf(255, speed.lines.maxOf { maxOf(it.a, it.b) })
            speed.lines.forEach { l ->
                val winner = when (l.order) { Order.FIRST -> CompareSide.A; Order.LAST -> CompareSide.B; Order.TIE -> null }
                val label = if (l.label == "Max") "Max (32 SP, +Speed nature)" else "${l.label}, neutral nature"
                PairBlock(label, l.a, l.b, max, winner, speedLineVerdict(l, aName, bName), aName, bName, aColor, bColor)
            }
            Note("No items or stat boosts. Trick Room makes the slower one move first.")
        }

        SectionCard("Abilities", icon = VoxelIcons.meta) {
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Abilities(data, a, aName, Modifier.weight(1f))
                Abilities(data, b, bName, Modifier.weight(1f))
            } else {
                Abilities(data, a, aName)
                Abilities(data, b, bName)
            }
        }

        val table = remember(data, a, b) { matchupTable(data, a, b) }
        SectionCard("Damage taken", icon = VoxelIcons.types) {
            Matchups(table, aName, bName)
            Note(
                (if (table.neutral > 0) "Both take normal damage (×1) from the other ${table.neutral} types. " else "") +
                    ABILITY_RULE_NOTE,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SideCard(s: Species, name: String, onChange: () -> Unit, modifier: Modifier = Modifier) {
    PixelCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SpriteSlot(s.spriteId, s.types.first(), 48.dp, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                // FlowRow: a long name keeps the whole width (never a mid-word break) and Change drops below it.
                FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(breakAfterHyphen(name), Modifier.padding(end = Spacing.sm).realName(name), style = MaterialTheme.typography.titleMedium)
                    PixelButton(
                        "Change", onChange, style = PixelButtonStyle.Secondary, spokenText = "Change $name",
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.types.forEach { TypeChip(it, size = ChipSize.Sm) }
                }
            }
        }
    }
}

/** Which bar is whose: first side on top, in the same order as the cards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(a: Species, aName: String, b: Species, bName: String) {
    FlowRow(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(a to "Top: $aName", b to "Bottom: $bName").forEach { (s, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SpriteSlot(s.spriteId, s.types.first(), 24.dp, contentDescription = null)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A label and verdict, then both values as bars (A on top). The winner's value is bold with an up arrow; TalkBack hears one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PairBlock(
    label: String, a: Int, b: Int, max: Int, winner: CompareSide?, verdict: String,
    aName: String, bName: String, aColor: Color, bColor: Color,
) {
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label: $aName $a, $bName $b. $verdict." },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.padding(end = Spacing.sm), style = MaterialTheme.typography.bodyLarge)
            StatusTag(verdict, if (winner == null) PixelIcons.compare else PixelIcons.arrowUp, StatusTone.NEUTRAL)
        }
        BarLine(a, max, aColor, winner == CompareSide.A)
        BarLine(b, max, bColor, winner == CompareSide.B)
    }
}

@Composable
private fun BarLine(value: Int, max: Int, color: Color, higher: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "$value", Modifier.widthIn(min = 40.dp),
            style = NumberStyle.copy(fontSize = 16.sp, fontWeight = if (higher) FontWeight.Bold else FontWeight.Normal),
        )
        StatBar(value, value, Modifier.weight(1f), max = max, color = color)
        if (higher) PixelIcon(PixelIcons.arrowUp, null) else Spacer(Modifier.width(16.dp))
    }
}

@Composable
private fun Abilities(data: GameData, s: Species, name: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(breakAfterHyphen(name), Modifier.realName(name), style = MaterialTheme.typography.titleMedium)
        abilityRows(data, s).forEach { r ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text("${r.name} · ${r.slot.label}", style = MaterialTheme.typography.labelLarge)
                if (r.desc.isNotEmpty()) Text(r.desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Space a type chip takes beside its cells: the widest type name plus the chip's padding. */
private val CHIP_CHROME = 16.dp
/** A cell's chrome: tag padding, icon and gap. */
private val CELL_CHROME = 6.dp * 2 + 16.dp + 4.dp

/** One row per type that is not neutral for both. When the chip and two cells don't fit one line, the chip sits above them. */
@Composable
private fun Matchups(table: MatchupTable, aName: String, bName: String) {
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.pokiType.label
    val density = LocalDensity.current
    val widths = remember(measurer, label, table) {
        val chip = table.rows.maxOfOrNull { measurer.measure(it.type.uppercase(), label, maxLines = 1).size.width } ?: 0
        val texts = listOf("×¼ Resists", "×1 Neutral") + table.rows.flatMap { listOf(cellText(it.a, it.aAbility), cellText(it.b, it.bAbility)) }
        val cell = texts.maxOf { measurer.measure(it, label, maxLines = 1).size.width }
        chip to cell
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val (chipPx, cellPx) = widths
        val chipW = with(density) { chipPx.toDp() } + CHIP_CHROME
        val stacked = chipW + Spacing.sm + (with(density) { cellPx.toDp() } + CELL_CHROME + Spacing.sm) * 2 > maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (!stacked) Spacer(Modifier.width(chipW))
                Text(breakAfterHyphen(aName), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text(breakAfterHyphen(bName), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            }
            table.rows.forEach { r ->
                val spoken = "${r.type}: $aName ${spokenMatchup(r.a, r.aAbility)}, $bName ${spokenMatchup(r.b, r.bAbility)}"
                val cells: @Composable (Modifier) -> Unit = { m ->
                    Row(m, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        MatchupCell(r.a, r.aAbility, Modifier.weight(1f))
                        MatchupCell(r.b, r.bAbility, Modifier.weight(1f))
                    }
                }
                if (stacked) Column(Modifier.clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    TypeChip(r.type)
                    cells(Modifier.fillMaxWidth())
                } else Row(
                    Modifier.clearAndSetSemantics { contentDescription = spoken },
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(chipW)) { TypeChip(r.type) }
                    cells(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun spokenMatchup(m: Double, ability: String?): String =
    matchupWord(m).let { (x, word) -> "$word, ${x.replace("×", "times ")}" + (ability?.let { " ($it)" } ?: "") }

/** "×0 Immune (Levitate)": the ability in brackets when one is counted. */
private fun cellText(m: Double, ability: String?): String = matchupWord(m).let { (x, word) -> "$x $word" } + (ability?.let { " ($it)" } ?: "")

/** "×0 Immune (Levitate)": the ability in brackets when one is counted. */
@Composable
private fun MatchupCell(m: Double, ability: String?, modifier: Modifier) {
    val text = cellText(m, ability)
    Box(modifier) {
        when {
            m > 1.0 -> StatusTag(text, PixelIcons.warn, StatusTone.BAD)
            m < 1.0 -> StatusTag(text, PixelIcons.shield, StatusTone.GOOD)
            else -> Text(text, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun PreviewCompare(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val d = previewDetailData
        CompareContent(d, d.speciesById.getValue("garchomp"), d.speciesById.getValue("zeraoramega"), {}, {})
    }
}

@Preview(showBackground = true, heightDp = 2200) @Composable private fun CompareLight() = PreviewCompare(false)
@Preview(showBackground = true, heightDp = 2200, backgroundColor = 0xFF1B1B1F) @Composable private fun CompareDark() = PreviewCompare(true)
@Preview(showBackground = true, heightDp = 2600, widthDp = 320, fontScale = 1.3f) @Composable private fun CompareNarrowLargeText() = PreviewCompare(false)
