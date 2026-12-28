package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.ThreatUse
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.feature.teams.brainui.NotOwnedTag
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.WIDE_ACTION_ROW
import app.pokihelp.feature.teams.brainui.gainText
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.ui.LocalAppContainer

/** Gates the weakness drill-down and matchup finder (H11-H12). SP3 sets it to true in its last commit. */
const val WEAKNESS_READY = true

/** Rows per "How to fix" sub-section (spec 7.2). */
private const val FIX_ROWS = 3

/** H11, route WEAKNESS; opened from the editor's weakness rows. */
@Composable
fun WeaknessScreen(data: GameData, teamId: String, type: String, onOpenMatchFinder: (types: List<String>, teamId: String) -> Unit, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: WeaknessViewModel = viewModel(
        key = "weakness-$teamId-$type-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                WeaknessViewModel(data, container.teams.teams, container.teamSaver.pending, container.brainHub.brains(data, teamId), teamId, type, container.teamEdits::apply)
            }
        },
    )
    SuggestionsForTeam(teamId)
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            WeaknessUi.Loading -> SkeletonPage(Modifier.padding(screenPadding()))
            is WeaknessUi.Problem -> EmptyState(BittoPose.Error, s.title, s.body, Modifier.fillMaxWidth().padding(screenPadding()))
            is WeaknessUi.Ready -> WeaknessContent(
                data, s, vm::onType, vm::apply,
                // The open type first; the finder pre-selects only that one (resisting every weak type at once rarely fits anyone).
                onBrowse = { onOpenMatchFinder((listOf(s.detail.type) + s.detail.teamWeakTypes).distinct(), teamId) },
                onOpenPokemon = onOpenPokemon,
            )
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun WeaknessContent(
    data: GameData, s: WeaknessUi.Ready, onType: (String) -> Unit, onFix: (Fix) -> Unit, onBrowse: () -> Unit, onOpenPokemon: (String) -> Unit,
) {
    val type = s.detail.type
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        TypeChips(s.chips, type, onType)
        SectionCard("Your team") {
            s.detail.members.forEach { m -> MemberRow(data, m, s.team.slots.any { it.speciesId == m.speciesId && it.shiny }, onOpenPokemon) }
        }
        SectionCard("Threats", trailing = { SampleTag(label = threatsTagLabel(s.threats)) }) {
            when {
                !s.hasMeta -> Body(if (s.threats?.isSample == false) "No threat usage to check yet." else "No sample teams to check.")
                s.detail.threats.isEmpty() -> Body("No threat carries a $type move.")
                else -> s.detail.threats.forEach { ThreatBlock(data, s, it, onOpenPokemon) }
            }
        }
        SectionCard("Fixes") { Fixes(data, s, onFix, onOpenPokemon) }
        PixelButton("Browse all", onBrowse, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.search, spokenText = "Browse all Pokémon that resist $type")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChips(chips: List<String>, selected: String, onType: (String) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        chips.forEach { t -> PixelFilterChip(t, t == selected, { onType(t) }, Modifier.semantics { contentDescription = "Show $t" }) }
    }

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SubTitle(text: String) =
    PixelText(text, Modifier.padding(top = Spacing.xs).semantics { heading() }, style = MaterialTheme.pokiType.label.forLabel(text), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = Int.MAX_VALUE)

private fun GameData.name(speciesId: String?) = speciesId?.let { displayName(this, it) }.orEmpty()

/** Sprite, name and a tappable row that opens the Pokémon; [content] sits beside the name and drops under it when short of room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeciesRow(species: Species?, name: String, spoken: String, onOpen: (() -> Unit)?, modifier: Modifier = Modifier, sub: String? = null, shiny: Boolean = false, content: @Composable () -> Unit = {}) =
    Row(
        modifier.fillMaxWidth().heightIn(min = Dense.rowMin)
            .then(if (onOpen != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open Pokémon", onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (onOpen != null) { role = Role.Button; onClick("Open Pokémon") { onOpen(); true } }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species?.spriteId, species?.types?.first() ?: "Normal", Dense.listSprite, shiny = shiny, contentDescription = null)
        Column(Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(breakAfterHyphen(name), Modifier.realName(name), style = MaterialTheme.pokiType.cardTitle)
                content()
            }
            if (sub != null) Body(sub)
        }
    }

@Composable
private fun MemberRow(data: GameData, m: MemberExposure, shiny: Boolean, onOpenPokemon: (String) -> Unit) {
    val name = data.name(m.speciesId)
    val icon = when {
        m.multiplier == 0.0 -> PixelIcons.shield
        m.multiplier < 1.0 -> PixelIcons.check
        m.multiplier == 1.0 -> PixelIcons.minus
        else -> PixelIcons.warn
    }
    SpeciesRow(data.speciesById[m.speciesId], name, exposureSpoken(name, m), { onOpenPokemon(m.speciesId) }, shiny = shiny) {
        StatusBadge(exposureWords(m), icon, exposureTone(m.multiplier))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatBlock(data: GameData, s: WeaknessUi.Ready, use: ThreatUse, onOpenPokemon: (String) -> Unit) {
    val threat = use.threat.speciesId?.let(data.speciesById::get)
    val move = data.movesById[use.moveId]?.name ?: use.moveId
    val title = "${threat?.let(::displayName) ?: use.threat.speciesId.orEmpty()} · $move"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val from = use.from
        SpeciesRow(threat, title, "$title, from $from", threat?.let { { onOpenPokemon(it.id) } }, sub = from)
        if (use.hits.isEmpty()) Body("Nobody on your team is weak to it.")
        // A tight table: member · short KO badge · damage range (density pass; the full verdict is spoken). On a narrow
        // screen or a large font the badge and range drop under the name, so the name never breaks letter by letter.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val indent = Dense.listSprite + Spacing.sm // under the threat's name, past its sprite
            val table = maxWidth - indent >= 260.dp * LocalDensity.current.fontScale
            Column(Modifier.padding(start = if (table) indent else 0.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                use.hits.forEach { hit ->
                    val member = data.name(s.team.slots.getOrNull(hit.slot)?.let { battleSpecies(data, it)?.id ?: it.speciesId })
                    val range = hitRange(hit)
                    val spoken = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$member: ${hit.text}, $range" }
                    @Composable fun Name(m: Modifier) = Text(breakAfterHyphen(member), m.realName(member), style = MaterialTheme.pokiType.body)
                    @Composable fun Verdict() {
                        KoVerdictBadge(badgeText(hit.ko), hit.kind, compact = true, hits = hit.ko?.hits)
                        Text(range, Modifier.widthIn(min = 96.dp), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                    }
                    if (table) Row(spoken, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Name(Modifier.weight(1f)); Verdict()
                    } else Column(spoken) {
                        Name(Modifier)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) { Verdict() }
                    }
                }
            }
        }
    }
}

/** One fix: the title (wraps by words) with its compact button at the row's end, then up to two before → after reasons. */
@Composable
private fun FixRow(
    title: String, reasons: List<Reason>, button: String, spokenButton: String, onClick: () -> Unit, sub: String? = null, lead: (@Composable () -> Unit)? = null,
) = ActionRow(button, onClick, spokenButton = spokenButton, stackUnder = if (lead != null) WIDE_ACTION_ROW else 0.dp, below = { ReasonList(reasons, max = 2) }) {
    if (lead != null) lead() else Column {
        Text(title, style = MaterialTheme.pokiType.cardTitle)
        if (sub != null) Body(sub)
    }
}

@Composable
private fun ColumnScope.Fixes(data: GameData, s: WeaknessUi.Ready, onFix: (Fix) -> Unit, onOpenPokemon: (String) -> Unit) {
    val f = s.detail.fixes
    val slots = s.team.slots
    val type = s.detail.type
    val hasEmpty = slots.any { it.speciesId == null }
    val swapOut = if (hasEmpty) null else mostExposed(s.detail.members)
    fun member(i: Int) = data.name(slots.getOrNull(i)?.speciesId)
    val why = Reason("weakness:$type", "Takes $type hits well")
    if (f.resisters.isEmpty() && f.berries.isEmpty() && f.moves.isEmpty() && f.abilities.isEmpty() && f.swaps.isEmpty()) {
        Body("No fixes found for $type.")
        return
    }
    if (f.resisters.isNotEmpty() && (hasEmpty || swapOut != null)) {
        SubTitle("Pokémon that resist it")
        f.resisters.take(FIX_ROWS).forEach { sug -> ResisterRow(data, sug, swapOut?.let(::member), { onFix(Fix.AddPokemon(sug, swapOut, why)) }, onOpenPokemon) }
    }
    if (f.berries.isNotEmpty()) {
        SubTitle("Berries")
        f.berries.take(FIX_ROWS).forEach { (slot, item) ->
            val name = data.itemsById[item.itemId]?.name ?: item.itemId
            FixRow("$name on ${member(slot)}", item.reasons, "Give", "Give $name to ${member(slot)}", { onFix(Fix.SetItem(slot, item.itemId, item.reasons.firstOrNull() ?: why)) })
        }
    }
    if (f.moves.isNotEmpty() || f.abilities.isNotEmpty()) {
        SubTitle("Moves and abilities")
        (f.moves + f.abilities).take(FIX_ROWS).forEach { fix ->
            val (slot, what) = when (fix) {
                is Fix.AddMove -> fix.slot to (data.movesById[fix.moveId]?.name ?: fix.moveId)
                is Fix.SetAbility -> fix.slot to (data.abilitiesById[fix.abilityId]?.name ?: fix.abilityId)
                else -> return@forEach
            }
            FixRow("$what on ${member(slot)}", listOf(fix.reason), "Use", "Use $what on ${member(slot)}", { onFix(fix) })
        }
    }
    if (f.swaps.isNotEmpty()) {
        SubTitle("Swaps")
        f.swaps.take(FIX_ROWS).forEach { swap ->
            val incoming = data.name(swap.incoming.candidate.speciesId)
            val out = member(swap.outSlot)
            FixRow(
                "Swap $out for $incoming", swap.incoming.reasons, "Swap", "Swap $out for $incoming, ${gainText(swap.incoming.gain)} team score",
                { onFix(Fix.AddPokemon(swap.incoming, swap.outSlot, swap.incoming.reasons.firstOrNull() ?: why)) }, sub = "${gainText(swap.incoming.gain)} team score",
            )
        }
    }
}

@Composable
private fun ResisterRow(data: GameData, sug: Suggestion, swapOut: String?, onApply: () -> Unit, onOpenPokemon: (String) -> Unit) {
    val sp = data.speciesById[sug.candidate.speciesId]
    val name = sp?.let(::displayName) ?: sug.candidate.speciesId
    val gain = gainText(sug.gain)
    val owned = if (sug.candidate.owned) "" else ", not owned"
    FixRow(
        name, sug.reasons, if (swapOut == null) "Add" else "Swap in",
        if (swapOut == null) "Add $name" else "Swap $name in for $swapOut", onApply,
        lead = {
            SpeciesRow(sp, name, "$name$owned, $gain team score", { onOpenPokemon(sug.candidate.speciesId) }, sub = "$gain team score") {
                if (!sug.candidate.owned) NotOwnedTag()
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun WeaknessEmptyPreview() =
    PokiHelpTheme(darkTheme = false) { Surface { EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.") } }
