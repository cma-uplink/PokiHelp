package app.pokihelp.feature.prep

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.decodeLastCalc
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.itemName
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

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

/** The usage file and the format for [doubles], live; null until loaded or when there is none. */
@Composable
internal fun rememberUsage(doubles: Boolean): Pair<UsageFile, UsageFormat>? {
    val file by LocalAppContainer.current.meta.usage.collectAsStateWithLifecycle()
    val f = file ?: return null
    return (if (doubles) f.doubles else f.singles)?.let { f to it }
}

/** Sprite, name, build line and where it came from, with an optional "Change" button. */
@Composable
internal fun SetHeader(data: GameData, side: Side, source: String, onChange: (() -> Unit)?) {
    val species = data.speciesById[side.speciesId] ?: return
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${side.nature.displayName} · ${itemName(data, side.item)}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(source, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val title: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, contentDescription = null)
            Text(breakAfterHyphen(displayName(species)), style = MaterialTheme.pokiType.cardTitle)
        }
    }
    if (onChange != null) ActionRow("Change", onChange, spokenButton = "Change ${displayName(species)}", stackUnder = 200.dp, below = body) { title() }
    else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { title(); body() }
}
