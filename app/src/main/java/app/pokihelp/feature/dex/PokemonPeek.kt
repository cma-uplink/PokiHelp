package app.pokihelp.feature.dex

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.ShinySprite
import app.pokihelp.core.designsystem.components.ShinyToggleButton
import app.pokihelp.core.designsystem.components.SlotPicture
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.shinyNote
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.meta.shortSourceText
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A usage rank for the peek card and where it comes from, named in full: live ranks credit their site, Smogon names its file. */
internal data class PeekRank(val rank: Int, val doubles: Boolean, val live: Boolean, val source: String)

/** What the peek card shows for one Pokémon: base stats and total, its level-50 Speed (neutral, max) and its usage rank when known. */
internal data class PeekCard(
    val speciesId: String, val spriteId: String, val name: String, val types: List<String>, val base: Stats,
    val neutralSpeed: Int, val maxSpeed: Int, val maxSp: Int, val rank: PeekRank?,
) {
    val total: Int get() = base.total
}

/** The Pokémon a sprite tile shows: the species whose sprite id it is (a form's own sprite names that form). */
internal fun speciesForSprite(data: GameData, spriteId: String): Species? =
    data.speciesById[spriteId] ?: data.species.firstOrNull { it.spriteId == spriteId }

/**
 * [speciesId]'s rank in [shown], the usage the app shows for this format: live ranks first, the Smogon file ([fileLabel] names it)
 * when live data is not fit to show. Live data gives its rank only (never a share or a battle count). Sample numbers are not real
 * use, and a file with no label can't be named: no rank.
 */
internal fun peekRank(speciesId: String, shown: ShownUsage?, fileLabel: String?, doubles: Boolean): PeekRank? {
    val f = shown?.format ?: return null
    val label = if (shown.live) BATTLE_DATA_CREDIT else fileLabel?.takeIf { it != SAMPLE_LABEL } ?: return null
    val mon = f.pokemon.firstOrNull { it.id == speciesId } ?: return null
    return PeekRank(mon.rank, doubles, shown.live, if (shown.live) label else shortSourceText(label, f))
}

/** "#4 in Doubles". */
internal fun peekRankText(r: PeekRank): String = "#${r.rank} in ${if (r.doubles) "Doubles" else "Singles"}"

/** The line under the two Speeds: what they assume. */
internal fun peekSpeedNote(maxSp: Int): String = "Level 50, $maxSp SP. Max adds a +Speed nature."

/** The card for [species]: Speed at level 50 with full Speed SP, neutral nature and +Speed nature. */
internal fun peekCard(species: Species, data: GameData, shown: ShownUsage?, fileLabel: String?, doubles: Boolean): PeekCard {
    val max = data.rules.maxSpPerStat
    val sp = Stats(0, 0, 0, 0, 0, max)
    return PeekCard(
        species.id, species.spriteId, displayName(species), species.types, species.baseStats,
        neutralSpeed = statsAt50(species.baseStats, sp, null, null, max).spe,
        maxSpeed = statsAt50(species.baseStats, sp, Stat.SPE, null, max).spe,
        maxSp = max, rank = peekRank(species.id, shown, fileLabel, doubles),
    )
}

/**
 * App root: gives every [SpriteSlot] below a long press that opens the peek card for its Pokémon, over whatever screen or sheet
 * is open. Nothing to peek until [data] is loaded. [shownUsage] is the usage the app shows for a format (live first, then Smogon);
 * [usageFile] names the Smogon file.
 */
@Composable
fun ProvidePokemonPeek(
    data: GameData?, doubles: Boolean, shownUsage: (Boolean) -> Flow<ShownUsage>, usageFile: StateFlow<UsageFile?>, onOpenPage: (String) -> Unit,
    onMessage: (String) -> Unit = {}, // B8: what "Add to team" did
    onCompare: ((String) -> Unit)? = null, // item 23: opens Compare with this Pokémon on side A and side B empty
    content: @Composable () -> Unit,
) {
    var peeking by rememberSaveable { mutableStateOf<String?>(null) }
    var peekingShiny by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    val open = remember { { spriteId: String, shiny: Boolean -> peekingShiny = shiny; peeking = spriteId } }
    CompositionLocalProvider(LocalSpritePeek provides if (data != null) open else null, content = content)
    // B8: the team list replaces the peek card; it outlives it, so it is drawn before the card's own early returns.
    adding?.let { add -> data?.let { AddToTeamSheet(it, add, onMessage) { adding = null } } }
    val dont = LocalDontSuggest.current
    val id = peeking ?: return
    val species = data?.let { d -> remember(d, id) { speciesForSprite(d, id) } }
    if (data == null || species == null) {
        LaunchedEffect(id) { peeking = null }
        return
    }
    val usage = remember(doubles) { shownUsage(doubles) }
    val shown by usage.collectAsStateWithLifecycle(null)
    val file by usageFile.collectAsStateWithLifecycle()
    val card = remember(species, data, shown, file, doubles) { peekCard(species, data, shown, file?.label, doubles) }
    PokemonPeekSheet(
        data, card, onOpenPage = { peeking = null; onOpenPage(species.id) }, onDismiss = { peeking = null },
        onAddToTeam = newMemberSlot(data, species.id)?.let { { peeking = null; adding = species.id } },
        onCompare = onCompare?.let { go -> { peeking = null; go(species.id) } },
        onDontSuggest = dont?.let { d -> newMemberSlot(data, species.id)?.speciesId?.let { id -> { peeking = null; d.ask(listOf(BlockTarget(BlockKind.POKEMON, id, displayName(data, id)))) } } },
        openShiny = peekingShiny,
    )
}

/**
 * The peek card, with the shiny toggle before its Close; a tap on the picture opens it big ([SpriteViewer]) in the same colours.
 * It opens in the colours of the row that was held ([openShiny]). Its body: sprite, types and rank; the six base stats as small bars with the total; the level-50 Speeds; a way to the page
 * and (B8) "Add to team", which opens the team list. [onAddToTeam] is null for a Pokémon no team can hold.
 */
@Composable
internal fun PokemonPeekSheet(
    data: GameData, card: PeekCard, onOpenPage: () -> Unit, onDismiss: () -> Unit, onAddToTeam: (() -> Unit)? = null, onCompare: (() -> Unit)? = null,
    openShiny: Boolean = false, onDontSuggest: (() -> Unit)? = null,
) {
    var shiny by rememberSaveable(card.speciesId, openShiny) { mutableStateOf(openShiny) }
    var viewing by rememberSaveable(card.speciesId) { mutableStateOf(false) }
    PixelBottomSheet(onDismiss, title = card.name, titleAction = { ShinyToggleButton(shiny) { shiny = it } }) {
        PeekBody(card, onOpenPage, onAddToTeam, onCompare, shiny, onDontSuggest) { viewing = true }
    }
    if (viewing) data.speciesById[card.speciesId]?.let { SpriteViewer(data, it, shiny) { viewing = false } }
}

@Composable
internal fun PeekBody(
    card: PeekCard, onOpenPage: () -> Unit, onAddToTeam: (() -> Unit)? = null, onCompare: (() -> Unit)? = null,
    shiny: Boolean = false, onDontSuggest: (() -> Unit)? = null, onOpenPicture: () -> Unit = {},
) {
    var picture by remember(card.spriteId) { mutableStateOf(SlotPicture.Loading) }
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShinySprite(
                card.spriteId, card.types.firstOrNull() ?: "normal", Sprites.hero, shiny, card.name,
                Modifier.pixelClickable(onClickLabel = SEE_BIGGER, role = Role.Button, onClick = onOpenPicture), tapRetries = false,
            ) { picture = it }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { card.types.forEach { TypeChip(it) } }
                card.rank?.let { r ->
                    OneLineText(peekRankText(r), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                    OneLineText(r.source, style = t.caption, color = muted)
                }
                shinyNote(shiny, picture)?.let { OneLineText(it, style = t.caption, color = muted) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Base stats")
            Stat.entries.forEach { s -> PeekStatLine(s.short, card.base[s], bar = true, spoken = "${statName(s)} ${card.base[s]}") }
            PeekStatLine("Total", card.total, bar = false, spoken = totalSpoken(card.total))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            SectionLabel("Speed at level 50")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PeekSpeed("Neutral", card.neutralSpeed, Modifier.weight(1f))
                PeekSpeed("Max", card.maxSpeed, Modifier.weight(1f))
            }
            OneLineText(peekSpeedNote(card.maxSp), style = t.caption, color = muted)
        }
        PeekButtons(card.name, onOpenPage, onAddToTeam, onCompare, onDontSuggest)
    }
}

/**
 * B8 and item 23: "Add to team" (the card's one gold action), "Open page" and "Compare". One row when every full label fits
 * ([peekButtonsOneRow]); else Add to team across the width above the other two, side by side. Labels never wrap.
 */
@Composable
private fun PeekButtons(name: String, onOpenPage: () -> Unit, onAddToTeam: (() -> Unit)?, onCompare: (() -> Unit)?, onDontSuggest: (() -> Unit)? = null) {
    val dont: (@Composable (Modifier) -> Unit)? = onDontSuggest?.let { go ->
        { m -> PixelButton(DONT_SUGGEST, go, m, style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = "Don't suggest $name") }
    }
    val add: (@Composable (Modifier) -> Unit)? = onAddToTeam?.let { go ->
        { m -> PixelButton("Add to team", go, m, icon = PixelIcons.plus, maxLines = 1, shorter = listOf("Add"), spokenText = "Add $name to a team") }
    }
    val page: @Composable (Modifier) -> Unit = { m ->
        PixelButton("Open page", onOpenPage, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.dex, maxLines = 1, shorter = listOf("Page"), spokenText = "Open $name's page")
    }
    val compare: (@Composable (Modifier) -> Unit)? = onCompare?.let { go ->
        { m -> PixelButton(PEEK_COMPARE, go, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.compare, maxLines = 1, spokenText = "Compare $name with another Pokémon") }
    }
    val labels = listOfNotNull(add?.let { "Add to team" }, "Open page", compare?.let { PEEK_COMPARE })
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.label
    val density = LocalDensity.current
    val labelDps = remember(labels, style, density) { labels.map { with(density) { measurer.measure(it, style, maxLines = 1).size.width.toDp().value } } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val all = listOfNotNull(add, page, compare)
        if (dont != null) Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            // Four: two rows of two, so the card grows by nothing over three on a phone.
            if (add != null) ButtonPair(Modifier) { m -> add(m); page(m) }
            ButtonPair(Modifier) { m -> if (add == null) page(m); compare?.invoke(m); dont(m) }
        }
        else if (all.size < 3 || peekButtonsOneRow(maxWidth.value, labelDps)) ButtonPair(Modifier) { m -> all.forEach { it(m) } }
        else Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            add!!(Modifier.fillMaxWidth())
            ButtonPair(Modifier) { m -> page(m); compare!!(m) }
        }
    }
}

/** What TalkBack says a tap on the peek card's picture does. */
internal const val SEE_BIGGER = "See it bigger"

/** Item 23: the peek card's Compare button. */
internal const val PEEK_COMPARE = "Compare"

/**
 * Item 23: whether the peek card's buttons fit one row of [availableDp]: each takes its label ([labelDps]), a 16 dp icon, an 8 dp
 * gap, 14 dp padding each side and 4 dp of edge; [between] apart.
 */
internal fun peekButtonsOneRow(availableDp: Float, labelDps: List<Float>, between: Float = 8f): Boolean =
    labelDps.sumOf { (it + 16f + 8f + 28f + 4f).toDouble() } + between * (labelDps.size - 1).coerceAtLeast(0) <= availableDp

/** "Atk  130  [bar]"; the total row has no bar. Read as one line ("Attack 130"). */
@Composable
private fun PeekStatLine(label: String, value: Int, bar: Boolean, spoken: String) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 20.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        OneLineText(label, Modifier.width(STAT_NAME_WIDTH), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.toString(), Modifier.width(36.dp), style = t.numberDense.copy(fontWeight = if (bar) FontWeight.Normal else FontWeight.SemiBold), textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        if (bar) StatBar(value, value, Modifier.weight(1f))
    }
}

/** One Speed: its label beside the number, on one line (owner rule, 2026-12-26: a label doesn't take a line of its own). */
@Composable
private fun PeekSpeed(label: String, value: Int, modifier: Modifier) = Row(
    modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    OneLineText(label, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value.toString(), style = MaterialTheme.pokiType.numberMid, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
}

@Composable
private fun PeekPreview(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        Column {
            PeekBody(
                PeekCard(
                    "garchomp", "garchomp", "Garchomp", listOf("dragon", "ground"), Stats(108, 130, 95, 80, 85, 102),
                    neutralSpeed = 154, maxSpeed = 169, maxSp = 32, rank = PeekRank(4, doubles = true, live = true, source = BATTLE_DATA_CREDIT),
                ),
                {}, onAddToTeam = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun PeekSmall() = PeekPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun PeekSmallDark() = PeekPreview(true)
