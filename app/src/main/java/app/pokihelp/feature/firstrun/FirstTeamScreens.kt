package app.pokihelp.feature.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialogMaxWidth
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.builder.GradeRow
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.SpeciesChoice
import app.pokihelp.feature.teams.brainui.TermText

/** First launch, question 2: a Pokémon the first team is built around. One tap answers it; [onPick] null skips it. */
@Composable
fun FirstRunPickScreen(data: GameData, usage: BestUsage?, onPick: (String?) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(SafeBarsInsets)) {
        val side = maxOf(16.dp, (maxWidth - PixelDialogMaxWidth) / 2)
        Column(Modifier.fillMaxSize().padding(top = 24.dp, bottom = 16.dp)) {
            StepSquares(FirstRunStep.PICK.ordinal, FIRST_RUN_QUESTIONS, Modifier.height(16.dp))
            SpeciesChoice(data, usage, onPick, Modifier.weight(1f).padding(top = 16.dp), side = side) {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Pick a Pokémon you like", Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.pokiType.title, textAlign = TextAlign.Center)
                    Text("We build a team around it while you answer the rest.", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    WellKnownGrid(data, onPick)
                }
            }
            PixelButton("Skip", { onPick(null) }, Modifier.fillMaxWidth().padding(start = side, end = side, top = 12.dp), style = PixelButtonStyle.Secondary, spokenText = "Skip, no team for now")
        }
    }
}

/** At most six in a row, each a real 48dp target; the pictures say enough, TalkBack gets the names. */
@Composable
private fun WellKnownGrid(data: GameData, onPick: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val ids = remember(data) { wellKnown(data) }
    val perRow = ((maxWidth + 6.dp) / 54.dp).toInt().coerceIn(1, 6)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ids.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                row.forEach { id ->
                    val s = data.speciesById.getValue(id)
                    Box(Modifier.size(48.dp).pixelClickable(onClickLabel = "Choose", role = Role.Button) { onPick(id) }.semantics { contentDescription = displayName(s) }, contentAlignment = Alignment.Center) {
                        SpriteSlot(s.spriteId, s.types.first(), 48.dp, contentDescription = null, tapRetries = false)
                    }
                }
            }
        }
    }
}

/**
 * First launch, the end: the team around [name], or how far it is. [onKeep] saves it and opens it, [onTour] saves it and starts the guide,
 * [onBasics] saves it and starts the lesson for people new to Pokémon. [onSkip] goes on without it at any time.
 */
@Composable
fun FirstRunTeamScreen(
    name: String, ui: FirstTeamUi, data: GameData, onKeep: () -> Unit, onTour: () -> Unit, onBasics: () -> Unit, onOther: () -> Unit, onSkip: () -> Unit, onRetry: () -> Unit, onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(SafeBarsInsets)) {
        val side = maxOf(16.dp, (maxWidth - PixelDialogMaxWidth) / 2)
        val found = ui as? FirstTeamUi.Found
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(start = side, end = side, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (found == null) BittoImage(BittoPose.NoTeams, 74.dp, Modifier.align(Alignment.CenterHorizontally))
                Text(
                    when (ui) { is FirstTeamUi.Found -> "Your first team is ready"; FirstTeamUi.Failed -> "No team this time"; else -> "Building a team around $name" },
                    Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.pokiType.title, textAlign = TextAlign.Center,
                )
                when (ui) {
                    is FirstTeamUi.Found -> FoundTeam(ui, data)
                    FirstTeamUi.Failed -> Text("Try again, or pick another Pokémon. You can also build one later under Teams.", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, textAlign = TextAlign.Center)
                    is FirstTeamUi.Looking -> {
                        PixelProgressBar(ui.progress.share, Modifier.fillMaxWidth())
                        Text(ui.progress.trying ?: "Looking for partners", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    FirstTeamUi.None -> Unit
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (found != null) {
                    if (found.saveFailed) MarkedLine("Couldn't save the team. Try again.", StatusTone.BAD)
                    PixelButton("Keep this team", onKeep, Modifier.fillMaxWidth(), loading = found.saving)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Show me around", onTour, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = !found.saving, maxLines = 1, shorter = listOf("Tour"), spokenText = "Keep this team and show me around the app")
                        PixelButton("New to Pokémon?", onBasics, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = !found.saving, maxLines = 1, shorter = listOf("Basics"), spokenText = "Keep this team and learn the basics of Pokémon first")
                    }
                } else if (ui == FirstTeamUi.Failed) PixelButton("Try again", onRetry, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("Other Pokémon", onOther, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = found?.saving != true, maxLines = 1, shorter = listOf("Other"), spokenText = "Pick another Pokémon")
                    PixelButton(if (found == null) "Go on without" else "No, thanks", onSkip, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = found?.saving != true, maxLines = 1, shorter = listOf("Skip"), spokenText = "Go on without a team")
                }
            }
        }
    }
}

@Composable
private fun FoundTeam(ui: FirstTeamUi.Found, data: GameData) = Column(Modifier.fillMaxWidth()) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sprite = ((maxWidth - 30.dp) / 6).coerceIn(32.dp, 56.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            ui.team.slots.forEach { s -> battleSpecies(data, s)?.let { SpriteSlot(it.spriteId, it.types.first(), sprite, contentDescription = displayName(it), tapRetries = false) } }
        }
    }
    Box(Modifier.padding(top = 8.dp)) { GradeRow(ui.team.score) }
    howToPlay(ui.team).forEach { (label, line) ->
        SectionLabel(label, Modifier.padding(top = 4.dp))
        TermText(line)
    }
    Text("Tap an underlined word to see what it means.", Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
