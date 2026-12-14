package app.pokihelp.feature.typechart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.WeaknessGroup
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.designsystem.art.VoxelIcons

/** Type chart sub-screen. The selection survives rotation; the lists are Serializable, so they save to the Bundle. */
@Composable
fun TypeChartScreen(chart: TypeChart, modifier: Modifier = Modifier) {
    var attackingMode by rememberSaveable { mutableStateOf(false) }
    var defending by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var attacking by rememberSaveable { mutableStateOf<String?>(null) }
    TypeChartContent(
        chart, attackingMode, defending, attacking,
        onMode = { attackingMode = it },
        onPick = { t -> if (attackingMode) attacking = toggleAttacking(attacking, t) else defending = toggleDefending(defending, t) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypeChartContent(
    chart: TypeChart, attackingMode: Boolean, defending: List<String>, attacking: String?,
    onMode: (Boolean) -> Unit, onPick: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val picker: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            SectionHeader(if (attackingMode) "Attacking type" else "Defending types", icon = VoxelIcons.types)
            // PixelFilterChip: 48dp target, check icon + gold when picked, so the state is never color alone.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ALL_TYPES.forEach { t -> PixelFilterChip(t, if (attackingMode) t == attacking else t in defending, { onPick(t) }) }
            }
        }
    }
    val results: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionHeader(if (attackingMode) "Damage dealt" else "Damage taken", icon = VoxelIcons.shield)
            val none = if (attackingMode) attacking == null else defending.isEmpty()
            if (none) {
                Text(
                    if (attackingMode) "Pick a type" else "Pick up to 2 types",
                    style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val groups = if (attackingMode) attackingGroups(chart, attacking!!) else defendingGroups(chart, defending)
                groups.forEach { (m2, types) ->
                    WeaknessGroup(m2, types, word = if (attackingMode) attackWord(m2) else weaknessLabel(m2).second)
                }
            }
        }
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SegmentedControl(listOf("Defending", "Attacking"), if (attackingMode) 1 else 0, { onMode(it == 1) }, Modifier.fillMaxWidth())
        if (LocalWidthClass.current == WidthClass.Compact) {
            picker(Modifier)
            results(Modifier)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                picker(Modifier.weight(1f))
                results(Modifier.weight(1f))
            }
        }
    }
}

// Preview-only chart: two rows are enough to show the groups.
private val previewChart: TypeChart = mapOf("Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0), "Electric" to mapOf("Ground" to 0.0))

@Preview(showBackground = true, heightDp = 1100) @Composable private fun TypeChartDefendingLight() = PokiHelpTheme(darkTheme = false) {
    Surface { TypeChartContent(previewChart, false, listOf("Dragon", "Ground"), null, {}, {}) }
}
@Preview(showBackground = true, heightDp = 1100, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun TypeChartEmptyDarkNarrow() =
    PokiHelpTheme(darkTheme = true) { Surface { TypeChartContent(previewChart, true, emptyList(), null, {}, {}) } }
