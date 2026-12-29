package app.pokihelp.feature.dex

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.feature.pro.percentText
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.ActionRow
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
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
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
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
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.meta.shortSourceText
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A usage rank for the peek card and where it comes from, named in full: live ranks credit their site, Smogon names its file and has a usage [share]. */
internal data class PeekRank(val rank: Int, val doubles: Boolean, val live: Boolean, val source: String, val share: Double? = null)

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
    return PeekRank(mon.rank, doubles, shown.live, if (shown.live) label else shortSourceText(label, f), mon.usage.takeIf { !shown.live && !f.rankOnly })
}

/** "Rank 7 · 17.3%"; live data has the rank only. */
internal fun peekRankText(r: PeekRank): String = "Rank ${r.rank}" + r.share?.let { " · ${percentText(it)}" }.orEmpty()

/** "Rank 7 in Doubles, on 17.3% of teams". */
internal fun peekRankSpoken(r: PeekRank): String = "Rank ${r.rank} in ${if (r.doubles) "Doubles" else "Singles"}" + r.share?.let { ", on ${percentText(it)} of teams" }.orEmpty()

/** What the two Speeds assume, said to TalkBack after them. */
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

/** The menu of a held Pokémon row (Z8), by species id and what opening the row does. Null (previews, tests) leaves the row its peek card. */
val LocalPokemonMenu = staticCompositionLocalOf<((speciesId: String, onOpen: () -> Unit) -> List<SheetAction>)?> { null }

/** The rows of that menu; what is null can't be done with this Pokémon. Don't suggest stands last, under a line. */
internal fun pokemonMenu(onOpen: () -> Unit, onAdd: (() -> Unit)?, onCompare: (() -> Unit)?, onCalc: (() -> Unit)?, onDontSuggest: (() -> Unit)?): List<SheetAction> = listOfNotNull(
    SheetAction("Open", IconMeaning.Dex, onClick = onOpen),
    onAdd?.let { SheetAction("Add to team", IconMeaning.Add, onClick = it) },
    onCompare?.let { SheetAction("Compare", PixelIcons.compare, onClick = it) },
    onCalc?.let { SheetAction("Open in Calc", IconMeaning.Calc, onClick = it) },
    onDontSuggest?.let { SheetAction(DONT_SUGGEST, Glyphs.ban.icon, onClick = it).apart() },
)

/**
 * App root: gives every [SpriteSlot] below a long press that opens the peek card for its Pokémon, over whatever screen or sheet
 * is open. Nothing to peek until [data] is loaded. [shownUsage] is the usage the app shows for a format (live first, then Smogon);
 * [usageFile] names the Smogon file.
 */
@Composable
fun ProvidePokemonPeek(
    data: GameData?, doubles: Boolean, shownUsage: (Boolean) -> Flow<ShownUsage>, usageFile: StateFlow<UsageFile?>, onOpenPage: (String) -> Unit,
    onMessage: (String) -> Unit = {}, onAdded: (AddedToTeam) -> Unit = { onMessage(it.message) }, // B8: what "Add to team" did
    onCompare: ((String) -> Unit)? = null, // item 23: opens Compare with this Pokémon on side A and side B empty
    onOpenInCalc: ((String) -> Unit)? = null, // the held row's menu
    content: @Composable () -> Unit,
) {
    var peeking by rememberSaveable { mutableStateOf<String?>(null) }
    var peekingShiny by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    val open = remember { { spriteId: String, shiny: Boolean -> peekingShiny = shiny; peeking = spriteId } }
    val dont = LocalDontSuggest.current
    val dontSuggest: (GameData, String) -> (() -> Unit)? = { d, id -> dont?.let { x -> newMemberSlot(d, id)?.speciesId?.let { own -> { x.ask(listOf(BlockTarget(BlockKind.POKEMON, own, displayName(d, own)))) } } } }
    val compare by rememberUpdatedState(onCompare)
    val calc by rememberUpdatedState(onOpenInCalc)
    val menu = remember(data, dont) {
        data?.let { d -> { id: String, onOpen: () -> Unit ->
            pokemonMenu(
                onOpen, newMemberSlot(d, id)?.let { { adding = id } }, compare?.let { go -> { go(id) } },
                calc?.takeIf { id in Rosters.of(d).attackerIds }?.let { go -> { go(id) } }, dontSuggest(d, id),
            )
        } }
    }
    CompositionLocalProvider(LocalSpritePeek provides if (data != null) open else null, LocalPokemonMenu provides menu, content = content)
    // B8: the team list replaces the peek card; it outlives it, so it is drawn before the card's own early returns.
    adding?.let { add -> data?.let { AddToTeamSheet(it, add, onMessage, onAdded) { adding = null } } }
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
        onDontSuggest = dontSuggest(data, species.id)?.let { ask -> { peeking = null; ask() } },
        openShiny = peekingShiny,
    )
}

/**
 * The peek card, a centred pop-up with the shiny toggle before its Close; a tap on the picture opens it big ([SpriteViewer]) in the
 * same colours. It opens in the colours of the row that was held ([openShiny]). Its body: sprite, types and rank; the six base stats
 * with the total; the level-50 Speeds; Add to team (null for a Pokémon no team can hold), the page and Compare; and Don't suggest.
 */
@Composable
internal fun PokemonPeekSheet(
    data: GameData, card: PeekCard, onOpenPage: () -> Unit, onDismiss: () -> Unit, onAddToTeam: (() -> Unit)? = null, onCompare: (() -> Unit)? = null,
    openShiny: Boolean = false, onDontSuggest: (() -> Unit)? = null,
) {
    var shiny by rememberSaveable(card.speciesId, openShiny) { mutableStateOf(openShiny) }
    var viewing by rememberSaveable(card.speciesId) { mutableStateOf(false) }
    PickerDialog(card.name, onDismiss, actions = { ShinyToggleButton(shiny) { shiny = it } }) {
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
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = if (onDontSuggest != null) 4.dp else 16.dp)) {
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                ShinySprite(
                    card.spriteId, card.types.firstOrNull() ?: "normal", Sprites.hero, shiny, card.name,
                    Modifier.pixelClickable(onClickLabel = SEE_BIGGER, role = Role.Button, onClick = onOpenPicture), tapRetries = false,
                ) { picture = it }
                ZoomMark(Modifier.align(Alignment.BottomEnd))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { card.types.forEach { TypeChip(it) } }
                card.rank?.let { r ->
                    Text(peekRankText(r), Modifier.semantics { contentDescription = peekRankSpoken(r) }, style = t.body, color = muted, maxLines = 1)
                    Text(r.source, style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                shinyNote(shiny, picture)?.let { Text(it, style = t.caption, color = muted) }
            }
        }
        Stat.entries.forEach { s -> PeekStatLine(s.short, card.base[s], bar = true, spoken = "${statName(s)} ${card.base[s]}") }
        PeekStatLine("Total", card.total, bar = false, spoken = totalSpoken(card.total))
        PixelDivider()
        PeekSpeeds(card)
        if (onAddToTeam != null) PixelButton(
            "Add to team", onAddToTeam, Modifier.fillMaxWidth().padding(top = 4.dp), icon = PixelIcons.plus, maxLines = 1, spokenText = "Add ${card.name} to a team",
        )
        ButtonPair(Modifier.padding(top = 8.dp, bottom = 8.dp)) { m ->
            PixelButton("Open page", onOpenPage, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.dex, maxLines = 1, shorter = listOf("Page"), spokenText = "Open ${card.name}'s page")
            if (onCompare != null) PixelButton(
                "Compare", onCompare, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.compare, maxLines = 1, spokenText = "Compare ${card.name} with another Pokémon",
            )
        }
        if (onDontSuggest != null) {
            PixelDivider()
            ActionRow(SheetAction(DONT_SUGGEST, Glyphs.ban.icon, "This team or every team", selected = null, opensList = true) {}, onClick = onDontSuggest)
        }
    }
}

/** The mark that says the picture opens big: a 16dp corner tile, as an item stands on a sprite. */
@Composable
private fun ZoomMark(modifier: Modifier) = Box(
    modifier.offset(4.dp, 4.dp).size(16.dp).pixelSurface(shape = PixelShapes.c2, fill = MaterialTheme.pokiColors.raisedFill, borderColor = MaterialTheme.colorScheme.outline),
    contentAlignment = Alignment.Center,
) { PixelGlyph(Glyphs.search, 10.dp) }

/** What TalkBack says a tap on the peek card's picture does. */
internal const val SEE_BIGGER = "See it bigger"

/** "Atk  130  [bar]", 20dp; the total has no bar. Read as one line ("Attack 130"). */
@Composable
private fun PeekStatLine(label: String, value: Int, bar: Boolean, spoken: String) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (bar) 20.dp else 24.dp).clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        val large = isLargeText()
        Text(label, Modifier.width(if (large) 48.dp else 32.dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        Text(value.toString(), Modifier.width(if (large) 40.dp else 28.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        if (bar) StatBar(value, Modifier.weight(1f))
    }
}

/** Both Speeds on one line, or the label above them where large text leaves no room. */
@Composable
private fun PeekSpeeds(card: PeekCard) = FlowRow(
    Modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics {
        contentDescription = "Speed at level 50: neutral ${card.neutralSpeed}, max ${card.maxSpeed}. ${peekSpeedNote(card.maxSp)}"
    },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text("Speed at level 50, ${card.maxSp} SP", Modifier.weight(1f), style = t.caption, color = soft, maxLines = 2)
    Text("Neutral", style = t.caption, color = soft, maxLines = 1)
    Text("${card.neutralSpeed}", style = t.numberMid, maxLines = 1, softWrap = false)
    Text("Max", Modifier.padding(start = 8.dp), style = t.caption, color = soft, maxLines = 1)
    Text("${card.maxSpeed}", style = t.numberMid, maxLines = 1, softWrap = false)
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
