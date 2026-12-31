package app.pokihelp.feature.firstrun

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.TypeIcon
import androidx.compose.foundation.layout.windowInsetsPadding
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.feature.settings.SwitchSettingRow
import app.pokihelp.core.designsystem.components.OptionCard
import app.pokihelp.core.designsystem.components.PixelDialogMaxWidth
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RankMove
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.listRowHeight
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.FORMAT_NAMES

/** First launch, question 1: doubles or singles. Doubles is chosen at the start; system back leaves the app. */
@Composable
fun FirstRunFormatScreen(onPick: (BattleFormat) -> Unit, chosen: BattleFormat = BattleFormat.DOUBLES) {
    var picked by rememberSaveable { mutableStateOf(chosen) }
    FirstRunPage(FirstRunStep.FORMAT, BittoPose.Wave, "Which battles do you play most?", { PixelButton("Next", { onPick(picked) }, Modifier.fillMaxWidth()) }) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BattleFormat.entries.forEach { f ->
                val each = if (f == BattleFormat.DOUBLES) 2 else 1
                OptionCard(FORMAT_NAMES[f.ordinal], picked == f, { picked = f }, Modifier.weight(1f).fillMaxHeight(), if (each == 2) "Two against two" else "One against one") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Side(NEAR.take(each))
                        Text("vs", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Side(FAR.take(each))
                    }
                }
            }
        }
    }
}

/** The Pokémon on the format cards, with the type of their frame. */
private val NEAR = listOf("garchomp" to "dragon", "incineroar" to "fire")
private val FAR = listOf("venusaur" to "grass", "blastoise" to "water")

@Composable
private fun Side(mons: List<Pair<String, String>>) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    mons.forEach { (id, type) -> SpriteSlot(id, type, 32.dp, contentDescription = null, peekable = false, tapRetries = false) }
}

/** First launch, question 3: Default or Pro view, each card with two real rows ([samples]). Default is chosen at the start. */
@Composable
fun FirstRunViewScreen(samples: List<DetailSample>, onPick: (pro: Boolean) -> Unit, onBack: () -> Unit, chosen: Boolean = false) {
    var pro by rememberSaveable { mutableStateOf(chosen) }
    BackHandler(onBack = onBack)
    FirstRunPage(FirstRunStep.VIEW, BittoPose.NoTeams, "How much detail do you want?", { PixelButton("Next", { onPick(pro) }, Modifier.fillMaxWidth()) }) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OptionCard("Default", !pro, { pro = false }, Modifier.fillMaxWidth(), "Name, types and place in the ranking") { SampleRows(samples, false) }
            OptionCard("Pro", pro, { pro = true }, Modifier.fillMaxWidth(), "Also base stats, the top item and the change") { SampleRows(samples, true) }
        }
    }
}

@Composable
private fun SampleRows(samples: List<DetailSample>, pro: Boolean) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    if (samples.isEmpty()) SkeletonRows(count = SAMPLE_IDS.size) // the game data is still being read
    samples.forEachIndexed { i, s ->
        if (i > 0) PixelDivider()
        Row(Modifier.fillMaxWidth().heightIn(min = listRowHeight() + 1.dp).padding(vertical = if (pro) 8.dp else 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpriteSlot(s.id, s.types.firstOrNull() ?: "normal", 40.dp, contentDescription = null, peekable = false, tapRetries = false)
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    s.types.forEach { TypeIcon(it) }
                }
                if (pro) {
                    // Each number under its stat's name, so nobody has to know the order.
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        s.stats.forEachIndexed { n, v ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(STAT_LABELS[n], style = t.caption, color = soft, maxLines = 1, softWrap = false)
                                Text("$v", style = t.caption, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    s.item?.let { Text(it, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
            if (s.rank != null) Column(horizontalAlignment = Alignment.End) {
                Text("#${s.rank}", style = t.numberDense, maxLines = 1, softWrap = false)
                if (pro && s.places != null) RankMove(s.places)
            }
        }
    }
}

/** First launch, question 2: light or dark. A tap changes the whole app at once ([onLook]); until one is picked it follows the phone. */
@Composable
fun FirstRunLookScreen(dark: Boolean, onLook: (dark: Boolean) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    FirstRunPage(FirstRunStep.LOOK, BittoPose.Wave, "Light or dark?", { PixelButton("Next", onNext, Modifier.fillMaxWidth()) }) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false, true).forEach { d ->
                OptionCard(if (d) "Dark" else "Light", dark == d, { onLook(d) }, Modifier.weight(1f).fillMaxHeight()) { LookSample(d) }
            }
        }
    }
}

/** A piece of the app in its own colours, whatever the page around it has. */
@Composable
private fun LookSample(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    PixelSurface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SpriteSlot("garchomp", "dragon", 40.dp, contentDescription = null, peekable = false, tapRetries = false)
            Text("Garchomp", style = MaterialTheme.pokiType.cardTitle, maxLines = 1, softWrap = false)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { TypeIcon("dragon"); TypeIcon("ground") }
        }
    }
}

/** First launch, question 4: music and sound effects. Each switch is heard at once. */
@Composable
fun FirstRunSoundsScreen(music: Boolean, effects: Boolean, silent: Boolean, onMusic: (Boolean) -> Unit, onEffects: (Boolean) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    FirstRunPage(FirstRunStep.SOUNDS, BittoPose.Wave, "Do you want sounds?", { PixelButton("Next", onNext, Modifier.fillMaxWidth()) }) {
        Column(Modifier.fillMaxWidth()) {
            SwitchSettingRow("Music", "Quiet, and it stops for your own music and for calls", music, onMusic)
            SwitchSettingRow("Sound effects", "Soft sounds when you tap, switch or pick", effects, onEffects)
        }
        if (silent) Text("Your phone is on silent, so nothing plays now.", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** First launch, question 5: which notifications. All off until one is turned on; [rows] are the switches Settings has. */
@Composable
fun FirstRunAlertsScreen(anyOn: Boolean, onNext: () -> Unit, onBack: () -> Unit, rows: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    FirstRunPage(FirstRunStep.ALERTS, BittoPose.Wave, "Which notifications do you want?", { PixelButton(if (anyOn) "Next" else "No notifications", onNext, Modifier.fillMaxWidth()) }) {
        Column(Modifier.fillMaxWidth()) { rows() }
    }
}

/** First launch, question 6: save every picture now ([mb]: the download's size). */
@Composable
fun FirstRunPicturesScreen(mb: Int, onDownload: () -> Unit, onLater: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    FirstRunPage(
        FirstRunStep.PICTURES, BittoPose.NoTeams, "Save all Pokémon pictures for offline use?",
        {
            PixelButton("Download now", onDownload, Modifier.fillMaxWidth())
            PixelButton("Later", onLater, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        },
    ) {
        Text("$mb MB", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** The frame of the questions: below the status bar and the camera, the step squares, the scout with the question in the middle, the note and the buttons at the bottom. It scrolls when it is taller than the window. */
@Composable
private fun FirstRunPage(step: FirstRunStep, pose: BittoPose, question: String, buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(SafeBarsInsets)) {
    val side = maxOf(16.dp, (maxWidth - PixelDialogMaxWidth) / 2)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(start = side, top = 24.dp, end = side, bottom = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
        StepSquares(step.ordinal, FIRST_RUN_QUESTIONS, Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BittoImage(pose, 74.dp, Modifier.align(Alignment.CenterHorizontally))
            Text(question, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.pokiType.title.copy(lineBreak = LineBreak.Heading), textAlign = TextAlign.Center)
            content()
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("You can change this in Settings any time.", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            buttons()
        }
    }
}

/** Which step this is: its square is filled with ink, the others are hollow. Spoken as "Step 1 of 6". */
@Composable
private fun StepSquares(index: Int, total: Int, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.selection.fill
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Step ${index + 1} of $total" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) { repeat(total) { i -> Box(Modifier.size(8.dp).then(if (i == index) Modifier.background(ink) else Modifier.border(1.dp, ink))) } }
}
