package app.pokihelp.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.sample.MetaSnapshot
import app.pokihelp.core.data.sample.SampleTeam
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.UsageBar
import app.pokihelp.core.domain.QuizQuestion

internal fun UpdateState.shownRelease(): AppRelease? = when (this) {
    is UpdateState.Available -> release
    is UpdateState.Downloading -> release
    is UpdateState.Installing -> release
    is UpdateState.AwaitingConfirmation -> release
    is UpdateState.Failed -> release
    else -> null
}

@Composable
fun UpdateCard(
    update: UpdateState, onUpdate: () -> Unit, onConfirmInstall: () -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val release = update.shownRelease() ?: return
    var expanded by remember { mutableStateOf(false) }
    val title = when (update) {
        is UpdateState.AwaitingConfirmation -> "Ready to install"
        is UpdateState.Installing -> "Installing…"
        is UpdateState.Downloading -> "Downloading PokiHelp ${release.versionName}"
        else -> "PokiHelp ${release.versionName} is available"
    }
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)) {
        Column(Modifier.padding(start = 14.dp, top = 4.dp, end = 4.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_system_update), null, Modifier.size(24.dp))
                Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                IconButton(onDismiss) { Icon(painterResource(R.drawable.ic_close), "Dismiss") }
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (release.notes.isNotBlank() && (update is UpdateState.Available || update is UpdateState.Failed)) {
                    Text(release.notes, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
                    TextButton({ expanded = !expanded }) { Text(if (expanded) "Show less" else "What's new") }
                }
                when (update) {
                    is UpdateState.Available -> Button(onUpdate) { Text("Update") }
                    is UpdateState.Downloading -> {
                        LinearProgressIndicator({ update.progress }, Modifier.fillMaxWidth())
                        Text("${(update.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    }
                    is UpdateState.Installing -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is UpdateState.AwaitingConfirmation -> Button(onConfirmInstall) { Text("Finish installing") }
                    is UpdateState.Failed -> {
                        Text(update.message, style = MaterialTheme.typography.bodyMedium)
                        Button(onUpdate) { Text("Retry") }
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun RegulationCard(regulation: String, rules: Rules, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val short = regulation.removePrefix("Reg ")
    Card(
        onClick, modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                Text(short, color = MaterialTheme.colorScheme.onTertiary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            Column(Modifier.weight(1f)) {
                Text("ACTIVE REGULATION", style = MaterialTheme.typography.labelMedium)
                Text("Regulation $short", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Champions · Level ${rules.level} · ${rules.maxSpTotal} SP", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ic_info), null, Modifier.size(16.dp))
                    Text("End date not announced yet", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Icon(painterResource(R.drawable.ic_chevron_right), null)
        }
    }
}

@Composable
fun MetaCard(
    meta: MetaSnapshot, source: MetaSource, onSource: (MetaSource) -> Unit,
    speciesById: Map<String, Species>, modifier: Modifier = Modifier,
) {
    SectionCard(null, modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Meta snapshot", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text("Sample data", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SegmentedControl(
                listOf("Tournament", "Ladder"), source.ordinal, { onSource(MetaSource.entries[it]) },
                Modifier.width(200.dp), showCheck = false,
            )
        }
        val rows = if (source == MetaSource.TOURNAMENT) meta.tournament else meta.ladder
        rows.take(3).forEachIndexed { i, e ->
            val sp = speciesById[e.speciesId] ?: return@forEachIndexed
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", Modifier.width(16.dp), style = MaterialTheme.typography.labelLarge)
                SpriteDisc(sp.spriteId, sp.types.first(), 40.dp, contentDescription = null)
                UsageBar(sp.name, e.percent, Modifier.weight(1f), LocalPokiTypeColors.current[sp.types.first()].accent)
            }
        }
        Text(
            "Risers and fallers appear once live meta data is connected.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun optionLabel(m: Double) = "×" + when (m) { 0.25 -> "¼"; 0.5 -> "½"; else -> m.toInt().toString() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizCard(quiz: QuizQuestion, answer: Double?, onAnswer: (Double) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Daily quiz", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(painterResource(R.drawable.ic_quiz), null, Modifier.size(16.dp))
                        Text("Today", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Text(
                buildAnnotatedString {
                    append("How effective is ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(quiz.attackType) }
                    append(" against ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(quiz.defender.name) }
                    append(" (${quiz.defender.types.joinToString("/")})?")
                },
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quiz.options.forEach { o ->
                    val correct = answer != null && o == quiz.answer
                    val wrong = answer == o && o != quiz.answer
                    val container = when {
                        correct -> MaterialTheme.colorScheme.primaryContainer
                        wrong -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Surface(
                        onClick = { onAnswer(o) }, enabled = answer == null,
                        modifier = Modifier.heightIn(min = 44.dp).width(60.dp).semantics {
                            if (correct) stateDescription = "Correct answer" else if (wrong) stateDescription = "Your answer, not quite"
                        },
                        shape = MaterialTheme.shapes.small, color = container,
                        contentColor = if (correct) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (correct) 2.dp else 1.dp, if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (correct) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp))
                            if (wrong) Icon(painterResource(R.drawable.ic_cancel), null, Modifier.size(16.dp))
                            Text(optionLabel(o), Modifier.padding(start = if (correct || wrong) 2.dp else 0.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (answer != null) {
                val ok = answer == quiz.answer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_cancel), null, Modifier.size(20.dp))
                    Text(if (ok) "Correct" else "Not quite", style = MaterialTheme.typography.titleMedium)
                }
                Text(quiz.explanation, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun TeamsRow(team: SampleTeam?, speciesById: Map<String, Species>, onClick: () -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)) {
        if (team != null) item {
            Card(onClick, Modifier.width(260.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(team.name, style = MaterialTheme.typography.titleMedium)
                        Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                            Text("Sample", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        team.members.forEach { id ->
                            val sp = speciesById[id]
                            SpriteDisc(sp?.spriteId, sp?.types?.first() ?: "normal", 32.dp, contentDescription = sp?.name)
                        }
                    }
                }
            }
        }
        item {
            Card(onClick, Modifier.width(140.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(painterResource(R.drawable.ic_add), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("New team", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private class LearnTile(val title: String, val icon: Int)

private val learnTiles = listOf(
    LearnTile("Doubles basics", R.drawable.ic_groups), LearnTile("Stat Points (SP)", R.drawable.ic_calculate),
    LearnTile("Natures", R.drawable.ic_school), LearnTile("Mega Evolution", R.drawable.ic_bolt),
    LearnTile("Speed control", R.drawable.ic_insights), LearnTile("Reading a calc", R.drawable.ic_quiz),
)

@Composable
fun LearnGrid(onTap: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        learnTiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { LearnTileCard(it, onTap, Modifier.weight(1f)) }
            }
        }
        LearnTileCard(LearnTile("Glossary", R.drawable.ic_menu_book), onTap, Modifier.fillMaxWidth())
    }
}

@Composable
private fun LearnTileCard(t: LearnTile, onTap: () -> Unit, modifier: Modifier) {
    Card(onTap, modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(t.icon), null, tint = MaterialTheme.colorScheme.primary)
            Text(t.title, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
fun TournamentCard() {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        EmptyState(R.drawable.ic_trophy, "No tournament results yet", "Live tournament results arrive with the Meta tab.")
    }
}
