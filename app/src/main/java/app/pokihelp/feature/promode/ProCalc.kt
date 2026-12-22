package app.pokihelp.feature.promode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.feature.calc.BigPercent
import app.pokihelp.feature.calc.CalcUiState
import app.pokihelp.feature.calc.headlinePercentSp
import app.pokihelp.feature.calc.HpRollBar
import app.pokihelp.feature.calc.ItemOption
import app.pokihelp.feature.calc.MetaSpeedRow
import app.pokihelp.feature.calc.RollsList
import app.pokihelp.feature.calc.countUp
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.headline
import app.pokihelp.feature.calc.rollGroups

/** The six stats in table order, from a side's level-50 [stats]. */
fun statCells(stats: Stats): List<Int> = Stat.entries.map { stats[it] }

/**
 * The stats a move uses, bold in the pro table: the attacker's attack stat and the defender's HP and defence stat; Foul Play
 * ([TARGET_ATTACK]) attacks with the defender's Atk, so that cell is bold instead of the attacker's.
 */
fun statsInPlay(moveId: String, offense: Stat, defense: Stat, attacker: Boolean): Set<Stat> = when {
    attacker -> if (moveId in TARGET_ATTACK) emptySet() else setOf(offense)
    moveId in TARGET_ATTACK -> setOf(Stat.HP, defense, Stat.ATK)
    else -> setOf(Stat.HP, defense)
}

/** "Garchomp: HP 183, Atk 182, Def 115, SpA 90, SpD 105, Spe 169", one spoken line per table row. */
fun statsSpoken(name: String, stats: Stats): String = "$name: " + Stat.entries.joinToString(", ") { "${it.short} ${stats[it]}" }

/**
 * True when a stats row fits on one line: the name column ([namePx], the wider name) plus six number cells of [cellPx]
 * each. Otherwise each name sits on its own line above its numbers (spec 10: tables fall back to two-line rows).
 */
fun statsRowFitsOneLine(namePx: Float, cellPx: Float, availablePx: Float): Boolean = namePx + Stat.entries.size * cellPx <= availablePx

/**
 * Pro mode result card (spec 8.10): the range at its normal size, then KO badge, speed and HP numbers in one wrapping row, the bar and the
 * 16 rolls always shown. Notes that change what the number means (accuracy, applied effects, warnings) stay.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProResultCard(state: CalcUiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    val dense = LocalDenseTokens.current
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    Card(
        modifier.fillMaxWidth(), shape = PixelShapes.c8,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
    ) {
        Column(Modifier.padding(narrowPad(dense.cardPad, dense.cardPadNarrow)), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                headline(state.attacker.species.name, state.move.name, state.defender.species.name),
                Modifier.semantics { heading() }, style = MaterialTheme.typography.labelMedium.scaledBy(12f / LabelSp),
            )
            // The range keeps its normal headline size (pro mode never shrinks text); the row is laid out around it.
            BigPercent(formatRange(min, max), formatRange(r.minPercent, r.maxPercent), headlinePercentSp())
            FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                KoVerdictBadge(badgeText(state.ko), state.verdict.kind, announceKo = true, hits = state.ko?.hits)
                Row(
                    Modifier.heightIn(min = 32.dp).semantics(mergeDescendants = true) { contentDescription = "Speed: ${state.speedLine}" },
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelIcon(PixelIcons.bolt, null)
                    Text(state.speedLine, style = MaterialTheme.typography.bodyMedium)
                }
                Text("${r.min}–${r.max} of ${r.defenderHp} HP", style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
            }
            HpRollBar(r, state.sitrus)
            RollsList(rollGroups(r))
            state.accuracyLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            state.applied?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            state.setterNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            state.warning?.let { w ->
                Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.warn, null)
                    Text(w, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
            MetaSpeedRow(state)
        }
    }
}

/** Both sides' level-50 stats in one table; the stats this move uses are SemiBold (attacker's attack stat, defender's HP and defence). */
@Composable
internal fun ProStatsTable(state: CalcUiState, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val rows = listOf(
        Triple(state.attacker.species.name, state.attacker.stats, statsInPlay(state.move.id, offenseStat(state.move), defenseStat(state.move), attacker = true)),
        Triple(state.defender.species.name, state.defender.stats, statsInPlay(state.move.id, offenseStat(state.move), defenseStat(state.move), attacker = false)),
    )
    val cellGap = Spacing.xs
    val (namePx, cellPx) = remember(rows.map { it.first }, t, measurer, density) {
        val name = rows.maxOf { measurer.measure(it.first, t.body, maxLines = 1).size.width }.toFloat()
        val cell = measurer.measure("888", t.numberDense, maxLines = 1).size.width.toFloat()
        name + with(density) { Spacing.sm.toPx() } to cell + with(density) { cellGap.toPx() }
    }
    SectionCard("Level 50 stats", modifier, icon = VoxelIcons.tiers) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val oneLine = statsRowFitsOneLine(namePx, cellPx, constraints.maxWidth.toFloat())
            val nameW = with(density) { namePx.toDp() }
            Column {
                // Header: the stat names over their columns.
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                    if (oneLine) Spacer(Modifier.width(nameW))
                    val header = MaterialTheme.typography.labelMedium.scaledBy(12f / LabelSp).copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Stat.entries.forEach { s -> Cell(s.short, header) }
                }
                rows.forEach { (name, stats, used) ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(vertical = 2.dp).clearAndSetSemantics { contentDescription = statsSpoken(name, stats) }) {
                        if (!oneLine) Text(name, style = t.body)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (oneLine) Text(name, Modifier.width(nameW), style = t.body)
                            Stat.entries.forEach { s ->
                                Cell(stats[s].toString(), t.numberDense.copy(fontWeight = if (s in used) FontWeight.SemiBold else FontWeight.Normal))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Cell(text: String, style: androidx.compose.ui.text.TextStyle) =
    Text(text, Modifier.weight(1f), style = style, textAlign = TextAlign.End, softWrap = false)

/** The "same hit, different item" strip as a table (spec 8.10): one 48dp row per item, name and verdict left, range right. */
@Composable
internal fun ProItemTable(options: List<ItemOption>, selected: String?, onSelect: (String?) -> Unit) {
    if (options.isEmpty()) return // a Mega holds its stone
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = screenPadding())) {
        SectionHeader("Same hit, different item", icon = VoxelIcons.bag)
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            options.forEachIndexed { i, o ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant)
                val on = o.id == selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(on, role = Role.RadioButton) { onSelect(o.id) }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    // The check marks the held item (never colour alone); an empty slot keeps the names aligned.
                    if (on) PixelIcon(PixelIcons.check, null, tint = c.primary) else Spacer(Modifier.size(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(o.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                        Text(o.verdict, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    Text(formatRange(o.minPercent, o.maxPercent), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium, softWrap = false)
                }
            }
        }
    }
}
