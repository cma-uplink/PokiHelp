package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.screenPadding

/** The two ways to ask who beats what. */
internal val COUNTER_WAYS = listOf("One Pokémon", "By type")

/** Counters (owner 2026-12-30: one page where there were two): who beats one Pokémon, or which Pokémon resist, hit or are immune to types. */
@Composable
fun CountersPage(startByType: Boolean, onePokemon: @Composable () -> Unit, byType: @Composable () -> Unit) {
    var types by rememberSaveable { mutableStateOf(startByType) }
    Column(Modifier.fillMaxSize()) {
        SegmentedControl(COUNTER_WAYS, if (types) 1 else 0, { types = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.xs), allowStack = false)
        Box(Modifier.weight(1f)) { if (types) byType() else onePokemon() }
    }
}
