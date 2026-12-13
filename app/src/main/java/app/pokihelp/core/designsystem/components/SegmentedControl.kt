package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme

@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    showCheck: Boolean = true,
) {
    SingleChoiceSegmentedButtonRow(modifier) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = selectedContainerColor,
                    activeContentColor = selectedContentColor,
                ),
                icon = if (!showCheck) ({}) else ({
                    SegmentedButtonDefaults.Icon(active = i == selected, activeContent = {
                        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(SegmentedButtonDefaults.IconSize))
                    })
                }),
                label = { Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (i == selected) FontWeight.Bold else null, maxLines = 1) },
            )
        }
    }
}

@Preview(showBackground = true) @Composable private fun SegLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { SegmentedControl(listOf("Singles", "Doubles"), 0, {}, Modifier.fillMaxWidth()) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SegDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { SegmentedControl(listOf("Singles", "Doubles"), 1, {}, Modifier.fillMaxWidth()) } }
