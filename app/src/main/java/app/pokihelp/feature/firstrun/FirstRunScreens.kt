package app.pokihelp.feature.firstrun

import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.selection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.ui.FORMAT_TOGGLE

/** First launch, question 1: doubles or singles. Doubles is pre-selected; system back means Continue with what is shown. */
@Composable
fun FirstRunFormatScreen(onPick: (BattleFormat) -> Unit) {
    var picked by rememberSaveable { mutableIntStateOf(BattleFormat.DOUBLES.ordinal) }
    val choose = { onPick(BattleFormat.entries[picked]) }
    BackHandler(onBack = choose)
    FirstRunColumn {
        Text("Which battles do you play most?", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        val labels = FORMAT_TOGGLE.map { "${it.first} ${it.second}" }
        val groupPixel = labelsFitPixel(labels)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            labels.forEachIndexed { i, label -> FormatChoice(label, FORMAT_TOGGLE[i].second, i == picked, groupPixel) { picked = i } }
        }
        Text("You can change this in Settings any time.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelButton("Continue", choose, Modifier.fillMaxWidth())
    }
}

/** First launch, question 2: save every picture now. System back means Later. */
@Composable
fun FirstRunPicturesScreen(total: Int?, approxMb: Int?, onDownload: () -> Unit, onLater: () -> Unit) {
    BackHandler(onBack = onLater)
    FirstRunColumn {
        Text("Save all Pokémon pictures for offline use?", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        picturesOfferLine(total, approxMb)?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        PixelButton("Download now", onDownload, Modifier.fillMaxWidth())
        PixelButton("Later — Wi-Fi only", onLater, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    }
}

@Composable
internal fun FirstRunColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) { content() }
}

/**
 * One full-width choice: a raised tile, and when chosen the selection's ink fill with its corner notch (wave 3 item 9, the app's
 * one selected look; never gold: Continue is the one gold action).
 */
@Composable
private fun FormatChoice(label: String, spoken: String, selected: Boolean, groupPixel: Boolean, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.RadioButton; this.selected = selected; contentDescription = spoken },
        shape = PixelShapes.c4, color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = null,
    ) {
        if (selected) SelectedNotch(pick.notch)
        // Centred in the surface: the row is often taller (48 dp minimum) than its text.
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(horizontal = Rhythm.block, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.pokiType.label.forLabel(label, groupPixel))
        }
    }
}
