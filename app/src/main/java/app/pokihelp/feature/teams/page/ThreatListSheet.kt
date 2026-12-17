package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.meta.THREAT_COUNTS
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.ThreatSource
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

@OptIn(ExperimentalMaterial3Api::class)
/** Spec 7: how many top Pokémon, and from where. Changes apply at once to Threats, Speed, Damage and every suggestion. */
@Composable
internal fun ThreatListSheet(settings: ThreatSettings, onCount: (Int) -> Unit, onSource: (ThreatSource) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text("Threat list", Modifier.semantics { heading() }, style = t.title)
        SegmentedControl(THREAT_COUNTS.map { "Top $it" }, THREAT_COUNTS.indexOf(settings.count), { onCount(THREAT_COUNTS[it]) }, Modifier.fillMaxWidth())
        SegmentedControl(ThreatSource.entries.map { it.label }, ThreatSource.entries.indexOf(settings.source), { onSource(ThreatSource.entries[it]) }, Modifier.fillMaxWidth())
        Text("Tournament teams are Doubles only. Singles uses the ladder.", style = t.body, color = muted)
        Text("Used by Threats, Speed, Damage and every suggestion.", style = t.body, color = muted)
    }
}
