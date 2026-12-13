package app.pokihelp.feature.calc

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.ui.LocalAppContainer

@Composable
fun CalcScreen(data: GameData, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: CalcViewModel = viewModel(
        key = "calc-${data.dataVersion}",
        factory = viewModelFactory { initializer { CalcViewModel(data, container.preferences.format) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    CalcContent(state, vm, onMessage, modifier)
}

private val TOOLS = listOf("Damage", "SP Optimizer", "Speed tiers", "Threat matrix", "Benchmarks")

@Composable
internal fun ToolsRow(onMessage: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TOOLS.forEachIndexed { i, name ->
            FilterChip(
                selected = i == 0,
                onClick = { if (i > 0) onMessage("$name arrives soon") },
                label = { Text(name) },
                leadingIcon = if (i == 0) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,
            )
        }
    }
}

@Composable
fun CalcContent(state: CalcUiState, actions: CalcActions, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ToolsRow(onMessage)
        ResultCard(state, Modifier.padding(horizontal = 16.dp))
        ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
    }
}

@Preview(showBackground = true, heightDp = 1400) @Composable private fun CalcLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
@Preview(showBackground = true, heightDp = 1400, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
