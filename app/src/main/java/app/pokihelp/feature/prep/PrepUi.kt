package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.decodeLastCalc
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

/** Gates the prep tools (Vs the meta and KO odds). */
const val PREP_READY = true

/** Where a prep screen starts: the set (team slot, else the calc's attacker) and the last calc for its defender and field. */
data class PrepStart(val set: PrepSet, val calc: CalcInputs)

/** Reads the team slot (or LastCalc) once; null while reading. The field takes the app's Doubles/Singles. */
@Composable
internal fun rememberPrepStart(data: GameData, teamId: String?, slot: Int?): PrepStart? {
    val container = LocalAppContainer.current
    val start by produceState<PrepStart?>(null, data, teamId, slot) {
        val doubles = container.preferences.format.first() == BattleFormat.DOUBLES
        val saved = decodeLastCalc(runCatching { container.preferences.lastCalc.firstOrNull() }.getOrNull(), data) ?: defaultInputs(data)
        val calc = saved.copy(field = saved.field.copy(doubles = doubles))
        val team: Team? = teamId?.let { id -> runCatching { savedTeams(container.teams.teams, container.teamSaver.pending).first() }.getOrNull()?.firstOrNull { it.id == id } }
        value = PrepStart(team?.let { t -> slot?.let { prepSetFromTeam(data, t, it) } } ?: prepSetFromCalc(data, calc), calc)
    }
    return start
}

/** The app's battle format, live; null until the saved one is read, so a Singles user never gets a Doubles run first. */
@Composable
internal fun rememberDoubles(): Boolean? {
    val format by LocalAppContainer.current.preferences.format.collectAsStateWithLifecycle(null)
    return format?.let { it == BattleFormat.DOUBLES }
}

/**
 * The set a prep page works on (C14, C15): 56dp with the sprite and its item, the name, [caption] ("Life Orb · Adamant · 32 Atk 32 Spe")
 * and a compact "Change".
 */
@Composable
internal fun PrepSetRow(data: GameData, side: Side, onChange: () -> Unit, modifier: Modifier = Modifier, caption: String = setCaption(data, side)) {
    val species = data.speciesById[side.speciesId] ?: return
    val name = displayName(species)
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(species.spriteId, species.types.first(), 40.dp, contentDescription = null, itemId = side.item)
        Column(Modifier.weight(1f).padding(start = 4.dp).semantics(mergeDescendants = true) {}) {
            Text(name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Change $name")
    }
}

/** The small cross at the end of a row on the prep pages: 48dp to touch, reaching 12dp into the page's margin so the cross ends near the edge. */
@Composable
internal fun RemoveCross(spoken: String, onClick: () -> Unit) = Box(Modifier.width(36.dp).height(48.dp).wrapContentWidth(Alignment.Start, unbounded = true)) {
    Box(Modifier.size(48.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics { contentDescription = spoken }, contentAlignment = Alignment.Center) { PixelGlyph(Glyphs.clear, 12.dp) }
}
