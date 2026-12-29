package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.SmallSwitch
import app.pokihelp.feature.calc.SwitchRow

/** One attack that can be tested. */
internal data class TestMove(val id: String, val name: String, val type: String, val power: Int)

/** "Test against" (C14a): the changes count when "Test" is tapped, which closes the sheet. [skipped]: moves of the set the calc can't test, and why. */
@Composable
internal fun VsMetaSetupSheet(setup: VsMetaSetup, moves: List<TestMove>, enabled: Set<String>, skipped: String?, onDismiss: () -> Unit, onTest: (VsMetaSetup, Set<String>) -> Unit) =
    PixelBottomSheet(onDismiss, title = "Test against") {
        val t = MaterialTheme.pokiType
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        var s by rememberSaveable(stateSaver = VsMetaSetup.Saver) { mutableStateOf(setup) }
        var on by rememberSaveable(saver = listSaver({ it.value.toList() }, { mutableStateOf(it.toSet()) })) { mutableStateOf(enabled) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            SectionLabel("Foes")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Top", Modifier.widthIn(min = 28.dp), style = t.body, color = soft)
                SegmentedControl(
                    VsMetaSetup.TOPS.map { "$it" }, VsMetaSetup.TOPS.indexOf(s.top), { s = s.copy(top = VsMetaSetup.TOPS[it]) }, Modifier.weight(1f),
                    contentDescriptions = VsMetaSetup.TOPS.map { "Top $it" }, allowStack = false,
                )
            }
            SwitchRow("Their top 3 spreads", null, s.topSpreads, oneLineTitle = true, strong = true) { s = s.copy(topSpreads = it) }
            SwitchRow("Worst matchups first", null, s.worstFirst, oneLineTitle = true, strong = true) { s = s.copy(worstFirst = it) }
            PixelDivider()
            SectionLabel("Stat drops", Modifier.padding(top = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SmallSwitch("Intimidate", "Intimidate, Attack minus 1", s.intimidate, { s = s.copy(intimidate = it) }, Modifier.weight(1f))
                SmallSwitch("Icy Wind", "Icy Wind, Speed minus 1", s.icyWind, { s = s.copy(icyWind = it) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SmallSwitch("Snarl", "Snarl, Special Attack minus 1", s.snarl, { s = s.copy(snarl = it) }, Modifier.weight(1f))
                SmallSwitch("Parting Shot", "Parting Shot, Attack and Special Attack minus 1", s.partingShot, { s = s.copy(partingShot = it) }, Modifier.weight(1f))
            }
            // Whose stats drop is asked only once a drop is on.
            if (s.anyDrop) Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("On", Modifier.widthIn(min = 28.dp), style = t.body, color = soft)
                SegmentedControl(DropsOn.entries.map { it.label }, s.dropsOn.ordinal, { s = s.copy(dropsOn = DropsOn.entries[it]) }, Modifier.weight(1f), allowStack = false)
            }
            PixelDivider()
            SectionLabel("Attacks to test", Modifier.padding(top = 12.dp))
            if (moves.isEmpty()) Text("No damaging moves in this set.", Modifier.padding(vertical = 15.dp), style = t.body, color = soft)
            moves.forEach { m -> AttackRow(m, m.id in on) { on = toggleMove(on, m.id) } }
            skipped?.let { Text(it, Modifier.padding(vertical = 4.dp), style = t.caption, color = soft) }
            PixelButton("Test", { onTest(s, on) }, Modifier.fillMaxWidth().padding(top = 12.dp), maxLines = 1)
        }
    }

@Composable
private fun AttackRow(m: TestMove, on: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox) { onToggle() }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    PixelCheckbox(on, null)
    TypeIcon(m.type)
    Text(m.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text("${m.power} BP", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
}
