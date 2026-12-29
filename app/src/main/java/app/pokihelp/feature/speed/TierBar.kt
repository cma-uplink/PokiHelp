package app.pokihelp.feature.speed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.PinnedBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.displayName

/** What the bar under the table offers, by its words. My team has none: its foe stands in the "Against" row. */
internal fun tierBarActions(teamMode: Boolean, pinned: Boolean): List<String> = when {
    teamMode -> emptyList()
    pinned -> listOf("Change", "Adjust", "Unpin")
    else -> listOf("Compare Pokémon")
}

/** "Outspeeds X%" comes from live or Smogon sets, so where it stands the source is named. */
internal fun tierCreditShown(meta: MetaSpeedShare?, usage: BestUsage?): Boolean = meta != null && usage?.format != null

/** Under the table: "Compare Pokémon" until one is pinned, then who it is, its value and what can be done with it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TiersBottomBar(state: SpeedUiState, onPick: () -> Unit, onAdjust: () -> Unit, onUnpin: () -> Unit) {
    val pin = state.pinned
    val actions = tierBarActions(state.inputs.teamMode, pin != null)
    if (actions.isEmpty()) return
    if (pin == null) {
        BottomActionBar { PixelButton(actions.single(), onPick, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Compare a Pokémon") }
        return
    }
    val name = displayName(pin)
    PinnedBar {
        // A name that does not fit beside the three words gets a line of its own.
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(pin.spriteId, pin.types.first(), 32.dp, contentDescription = null)
                Text(
                    // With large text the sprite stands for the name.
                    if (isLargeText()) "${state.pinnedValue}" else "$name ${state.pinnedValue}",
                    Modifier.clearAndSetSemantics {
                        contentDescription = pinSummary(name, state.inputs.kind, state.inputs.pin ?: PinConfig(pin.id), state.pinnedValue)
                        liveRegion = LiveRegionMode.Polite
                    },
                    style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                )
            }
            Row {
                listOf(onPick to "Change the compared Pokémon", onAdjust to "Adjust $name", onUnpin to "Unpin $name").forEachIndexed { i, (act, spoken) ->
                    TextLink(actions[i], act, spoken = spoken, pad = 8.dp)
                }
            }
        }
    }
}
