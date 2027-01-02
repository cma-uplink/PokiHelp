package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.AppContainer
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SkeletonPopUpBody
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.builder.FunTech
import app.pokihelp.core.domain.builder.finishTech
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.builder.BuildEngine
import app.pokihelp.feature.builder.BuildUi
import app.pokihelp.feature.builder.buildRequest
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.EngineApply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal const val TECHS_TITLE = "Fun techs"
internal const val TECH_BUILD = "Build this team"
/** Over the techs that win too little to count on. */
internal const val JUST_FOR_FUN = "Just for fun"

/** The Pokémon a team from [t] is built around: the form it fights in. */
internal fun techMain(t: FunTech, data: GameData): String = battleSpecies(data, t.slots[t.star])?.id ?: t.slots[t.star].speciesId.orEmpty()

/** [t] as a begun team: its sets locked as far as the plan needs them, the other places free. */
internal fun techTeam(t: FunTech): List<TeamSlot> = t.slots + List(TEAM_SIZE - t.slots.size) { TeamSlot() }

/** Starts filling in the rest around [t]; the builder's page for [techMain] shows it. */
internal fun buildTech(container: AppContainer, data: GameData, t: FunTech) {
    val from = BuildUi(techMain(t, data), techTeam(t))
    container.buildSearch.start(from) { onProgress ->
        val e = container.builderHub.builders(data).first().let { BuildEngine(data, it) }
        withContext(Dispatchers.Default) { finishTech(e.builder, buildRequest(e.data, from), t, { ensureActive() }, onProgress) }
    }
}

/** The techs, one line each, the ones that work first. A tap opens one in place: what to do each turn, what it wins, what stops it and the one button. */
@Composable
internal fun FunTechsBody(all: List<FunTech>?, data: GameData, enabled: Boolean = true, onClose: () -> Unit = {}, startOpen: String? = null, onPick: (FunTech) -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val t = MaterialTheme.pokiType
    when {
        all == null -> SkeletonPopUpBody(onClose)
        all.isEmpty() -> Text("No tech works with this regulation's Pokémon.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> all.forEachIndexed { i, tech ->
            if (!tech.works && (i == 0 || all[i - 1].works)) Text(JUST_FOR_FUN, Modifier.padding(top = Spacing.md, bottom = Spacing.xs).semantics { heading() }, style = t.title)
            TechRow(tech, data, open == tech.id, enabled, { open = if (open == tech.id) null else tech.id }) { onPick(tech) }
        }
    }
}

@Composable
private fun TechRow(tech: FunTech, data: GameData, open: Boolean, enabled: Boolean, onOpen: () -> Unit, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val large = isLargeText()
    val sprites: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { tech.slots.forEach { s -> battleSpecies(data, s)?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, contentDescription = null) } } }
    }
    Column(if (open) Modifier.fillMaxWidth().drawBehind { val over = 8.dp.toPx(); drawRect(c.surfaceContainer, Offset(-over, 0f), Size(size.width + 2 * over, size.height)) } else Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onOpen).padding(top = 8.dp, bottom = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tech.name, style = t.cardTitle)
                Text(tech.does, style = t.caption, color = c.onSurfaceVariant)
                if (large) sprites()
            }
            if (!large) sprites()
        }
        if (open) Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tech.turns.forEachIndexed { i, line -> Fact("Turn ${i + 1}", line) }
            Fact("Result", tech.gain)
            Fact("Stops it", tech.stops)
            if (tech.also.isNotEmpty()) Fact("Also", tech.also.joinToString(", ") { displayName(data, it) })
            EngineApply(onPick, Modifier.padding(top = 4.dp), label = TECH_BUILD, blocked = "Getting the sets ready".takeUnless { enabled })
        }
        PixelDivider()
    }
}

@Composable
private fun Fact(label: String, text: String) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (isLargeText()) Column(Modifier.semantics(mergeDescendants = true) {}) { Text(label, style = t.caption, color = muted); Text(text, style = t.body) }
    else Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.fillMaxWidth(0.2f).alignByBaseline(), style = t.caption, color = muted)
        Text(text, Modifier.weight(1f).alignByBaseline(), style = t.body)
    }
}
