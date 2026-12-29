package app.pokihelp.feature.teams.weakness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.BoxedRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.TypeChip

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.brain.ThreatUse
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.realUsage
import app.pokihelp.feature.dex.rememberUsageAtHand
import app.pokihelp.feature.dex.shareText
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.page.FIX_WEAKNESS

import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest

/** Gates the weakness drill-down and matchup finder (H11-H12). SP3 sets it to true in its last commit. */
const val WEAKNESS_READY = true

/** Rows of a list before "Show more". */
private const val THREAT_ROWS = 5

val WeaknessHelp = HelpTopic(
    "Weak to a type",
    listOf(
        "The top shows who on your team is weak to the type, who takes it as it is and who resists it. Abilities count.",
        "Threats that carry it are the Pokémon you meet most that have a move of this type. Tap one to see what the move does to your team.",
        "Fix this weakness opens your team with that question filled in: you get the best changes, what each adds to the score and why, and you choose.",
    ),
)

/** H11, route WEAKNESS; opened from a type on the Defense tab and from "Weak to" on Home. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun WeaknessScreen(data: GameData, teamId: String, type: String, onFix: (BuilderProblem) -> Unit, onOpenMatchFinder: (types: List<String>, teamId: String) -> Unit, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: WeaknessViewModel = viewModel(
        key = "weakness-$teamId-$type",
        factory = viewModelFactory {
            initializer {
                // Not keyed by the data version: new game data comes in with its brain and the page is worked out again.
                val brains = container.repository.data.filterNotNull().flatMapLatest { container.brainHub.brains(it, teamId) }
                WeaknessViewModel(container.teams.teams, container.teamSaver.pending, brains, teamId, type)
            }
        },
    )
    SuggestionsForTeam(teamId)
    val state by vm.state.collectAsStateWithLifecycle()
    val usage = rememberUsageAtHand(data)
    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            WeaknessUi.Loading -> SkeletonPage(Modifier.padding(screenPadding()))
            WeaknessUi.NotFound -> NotFoundPage()
            is WeaknessUi.Problem -> EmptyState(BittoPose.Error, s.title, s.body, Modifier.fillMaxWidth().padding(screenPadding()))
            is WeaknessUi.Ready -> WeaknessContent(
                data, s, usage, vm::onType, onFix = { onFix(BuilderProblem.Type(s.detail.type)) },
                // The open type first; the finder pre-selects only that one (resisting every weak type at once rarely fits anyone).
                onBrowse = { onOpenMatchFinder((listOf(s.detail.type) + s.detail.teamWeakTypes).distinct(), teamId) },
                onOpenPokemon = onOpenPokemon,
            )
        }
    }
}

/** [onFix]: the builder, asked about this type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeaknessContent(
    data: GameData, s: WeaknessUi.Ready, usage: BestUsage?, onType: (String) -> Unit, onFix: () -> Unit, onBrowse: () -> Unit, onOpenPokemon: (String) -> Unit,
) {
    val type = s.detail.type
    TitleInTopBar("Weak to $type")
    HelpInTopBar(WeaknessHelp)
    var allThreats by rememberSaveable(type) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(bottom = Spacing.lg)) {
        TypeLine(s)
        exposureGroups(s.detail.members).forEach { ExposureRow(data, s, it, onOpenPokemon) }
        val format = remember(usage) { realUsage(usage) }
        val threats = remember(s.detail.threats, format) { s.detail.threats.map { it to carryShare(it, format) } }
        val shares = threats.any { it.second != null }
        SectionLabel("Threats that carry it", Modifier.padding(top = Spacing.sm)) {
            if (s.threats?.isSample != false) SampleTag(label = threatsTagLabel(s.threats))
            else if (shares) Text("share of its sets", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            !s.hasMeta -> Body(if (s.threats?.isSample == false) "No threat usage to check yet." else "No sample teams to check.")
            threats.isEmpty() -> Body("No threat carries a $type move.")
            else -> {
                (if (allThreats) threats else threats.take(THREAT_ROWS)).forEach { (use, share) -> ThreatRow(data, s, use, share, onOpenPokemon) }
                if (threats.size > THREAT_ROWS) FoldRow(if (allThreats) "Show less" else "Show more", allThreats) { allThreats = !allThreats }
            }
        }
        terrainLine(data, s.team, s.detail)?.let { n ->
            SectionLabel("You have already", Modifier.padding(top = Spacing.md))
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val sp = n.speciesId?.let(data.speciesById::get)
                SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "Normal", 32.dp, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(n.name, style = MaterialTheme.pokiType.cardTitle)
                    Text(n.note, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusMark(StatusTone.GOOD)
            }
        }
        if (s.detail.members.any { it.multiplier > 1.0 }) PixelButton(FIX_WEAKNESS, onFix, Modifier.fillMaxWidth().padding(top = Spacing.md), spokenText = "$FIX_WEAKNESS: $type")
        BoxedRow("All Pokémon that resist $type", onBrowse, Modifier.padding(top = Spacing.md))
        val others = s.chips.filter { it != type }
        if (others.isNotEmpty()) {
            SectionLabel("Also weak to", Modifier.padding(top = Spacing.md))
            FlowRow {
                others.forEach { t ->
                    Box(Modifier.pixelClickable(role = Role.Button, onClickLabel = "Show $t") { onType(t) }.sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(end = Spacing.sm), Alignment.CenterStart) { TypeChip(t) }
                }
            }
        }
        if (usage != null && shares) BestSourceLine(usage, Modifier.padding(top = Spacing.md))
    }
}

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun GameData.name(speciesId: String?) = speciesId?.let { displayName(this, it) }.orEmpty()

/** The type, how many are weak to it, and the team. */
@Composable
private fun TypeLine(s: WeaknessUi.Ready) {
    val weak = s.detail.members.count { it.multiplier > 1.0 }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        TypeChip(s.detail.type)
        if (weak > 0) StatusBadge("$weak weak", StatusTone.WARN)
        Text(teamLabel(s.team.name), Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    PixelDivider()
}

/** "Weak", its Pokémon and how many. ×4 and ×0 stand under their sprites. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExposureRow(data: GameData, s: WeaknessUi.Ready, g: ExposureGroup, onOpenPokemon: (String) -> Unit) = Column {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.widthIn(min = 88.dp).semantics { heading() }) {
            if (g.tone == StatusTone.NEUTRAL) PixelText(g.word, color = MaterialTheme.colorScheme.onSurfaceVariant) else StatusText(g.word, g.tone)
        }
        FlowRow(Modifier.weight(1f)) {
            g.members.forEach { m ->
                val name = data.name(m.speciesId)
                val sp = data.speciesById[m.speciesId]
                Column(
                    Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open Pokémon") { onOpenPokemon(m.speciesId) }.clearAndSetSemantics { contentDescription = exposureSpoken(name, m) }.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "Normal", Dense.listSprite, shiny = s.team.slots.any { it.speciesId == m.speciesId && it.shiny }, contentDescription = null)
                    if (m.multiplier >= 4.0 || m.multiplier == 0.0) Text(timesText(m.multiplier), style = t.caption)
                }
            }
        }
        Text("${g.members.size}", Modifier.clearAndSetSemantics {}, style = t.numberMid)
    }
    PixelDivider()
}

/** A threat with its move and how often it runs it; a tap opens what the move does to the members weak to it. */
@Composable
private fun ThreatRow(data: GameData, s: WeaknessUi.Ready, use: ThreatUse, share: Double?, onOpenPokemon: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val threat = use.threat.speciesId?.let(data.speciesById::get)
    val name = threat?.let(::displayName) ?: use.threat.speciesId.orEmpty()
    val move = data.movesById[use.moveId]?.name ?: use.moveId
    var open by rememberSaveable(use.threat.speciesId, use.moveId) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { open = !open }.clearAndSetSemantics {
            contentDescription = listOfNotNull(name, move, share?.let { "on ${shareText(it)} of its sets" }, "from ${use.from}").joinToString(", "); stateDescription = if (open) "Open" else "Closed"
        },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(threat?.spriteId, threat?.types?.first() ?: "Normal", 28.dp, contentDescription = null)
        Text(name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(move, style = t.body, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (share != null) Text(shareText(share), Modifier.widthIn(min = 40.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, color = MaterialTheme.pokiColors.value, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
    if (open) Column(Modifier.padding(start = 38.dp, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (use.hits.isEmpty()) Body("Nobody on your team is weak to it.")
        use.hits.forEach { hit ->
            val member = data.name(s.team.slots.getOrNull(hit.slot)?.let { battleSpecies(data, it)?.id ?: it.speciesId })
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$member: ${hit.text}, ${hitRange(hit)}" },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(member, Modifier.weight(1f), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                KoVerdictBadge(badgeText(hit.ko), hit.kind, compact = true, hits = hit.ko?.hits)
                Text(hitRange(hit), Modifier.widthIn(min = 96.dp), style = t.numberDense, color = soft, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            }
        }
        if (threat != null) TextLink("Open $name", { onOpenPokemon(threat.id) }, atEnd = false)
    }
    PixelDivider()
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun WeaknessEmptyPreview() =
    PokiHelpTheme(darkTheme = false) { Surface { NotFoundPage() } }
