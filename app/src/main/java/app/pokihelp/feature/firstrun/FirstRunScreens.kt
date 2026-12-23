package app.pokihelp.feature.firstrun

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
import app.pokihelp.core.designsystem.components.SegmentedControl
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
        SegmentedControl(
            FORMAT_TOGGLE.map { "${it.first} ${it.second}" }, picked, { picked = it }, Modifier.fillMaxWidth(),
            contentDescriptions = FORMAT_TOGGLE.map { it.second },
        )
        Text("You can change this in Settings any time.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelButton("Continue", choose, Modifier.fillMaxWidth())
    }
}

/** First launch, question 2: save every picture now. System back means Later. */
@Composable
fun FirstRunPicturesScreen(total: Int, approxMb: Int?, onDownload: () -> Unit, onLater: () -> Unit) {
    BackHandler(onBack = onLater)
    FirstRunColumn {
        Text("Save all Pokémon pictures for offline use?", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        Text(
            "$total pictures" + (approxMb?.let { " · about $it MB" } ?: ""),
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PixelButton("Download now", onDownload, Modifier.fillMaxWidth())
        PixelButton("Later — Wi-Fi only", onLater, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    }
}

@Composable
private fun FirstRunColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) { content() }
}
