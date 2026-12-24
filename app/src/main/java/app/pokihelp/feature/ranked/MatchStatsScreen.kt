package app.pokihelp.feature.ranked

import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.data.HistoryState
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.flowOf
import java.time.ZoneId

private val StatsHelp = HelpTopic(
    "Match stats",
    listOf(
        "Win rate is wins over wins plus losses. Ties are shown but leave it alone.",
        "Worst matchups list their Pokémon you have met 5 or more times.",
        "Under 10 wins plus losses is a small sample: read it as a hint, not a fact.",
    ),
    "26 wins, 16 losses, 2 ties: 61.9% (26-16).",
)

/** Their Pokémon rows shown before "Show all". */
const val THEIR_ROWS = 12

/** P8, route MATCH_STATS. */
@Composable
fun MatchStatsScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    var team by rememberSaveable { mutableStateOf(teamId) }
    var allFormats by rememberSaveable { mutableStateOf(false) }
    // Null until the team's history has loaded: version labels wait for it instead of flashing "Earlier version".
    val history by remember(container, team) { team?.takeIf { it.isNotEmpty() }?.let { container.teamHistory.versions(it) } ?: flowOf(HistoryState(emptyList())) }
        .collectAsStateWithLifecycle(null)
    val s = state
    val f = format
    if (s == null || f == null || teamsState == null) { SkeletonPage(Modifier.padding(screenPadding())); return }
    val is24h = DateFormat.is24HourFormat(LocalContext.current)
    val current = teamsState?.teams?.firstOrNull { it.id == team }?.let { teamHash(it.slots) }
    val saved = remember(teamsState) { teamsState?.teams.orEmpty().associate { it.id to it.name } }
    MatchStatsContent(
        data, s.matches, f, team, allFormats, current, history?.versions, saved, { versionTime(it, ZoneId.systemDefault(), is24h) },
        onTeam = { team = it }, onAllFormats = { allFormats = it }, onOpenPokemon = onOpenPokemon,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchStatsContent(
    data: GameData, matches: List<MatchRecord>, format: BattleFormat, team: String?, allFormats: Boolean,
    currentHash: String?, history: List<TeamVersion>?, savedNames: Map<String, String>, timeText: (Long) -> String,
    onTeam: (String?) -> Unit, onAllFormats: (Boolean) -> Unit, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val formatted = remember(matches, format, allFormats) { inFormat(matches, format.takeUnless { allFormats }) }
    val teams = remember(formatted) { byTeam(formatted) }
    val chips = remember(teams, team, savedNames) { teamChipKeys(teams, team).map { k -> k to breakAfterHyphen(teamNameOf(matches, k, savedNames[k])) } }
    val shown = remember(formatted, team) { if (team == null) formatted else formatted.filter { it.teamId.orEmpty() == team } }
    val overall = remember(shown) { headerText(winLoss(shown)) }
    val preview = remember(shown) { byTheirPreview(shown) }
    val brought = remember(shown) { byTheirBrought(shown).associateBy { it.key } }
    var allTheirs by rememberSaveable { mutableStateOf(false) }
    fun name(id: String) = displayName(data, id)
    HelpInTopBar(StatsHelp)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            PixelCard(
                Modifier.fillMaxWidth(), kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant,
                contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
            ) {
                Text(overall, style = t.headline)
                Text(
                    statsContext(format, allFormats, team?.let { teamNameOf(matches, it, savedNames[it]) }), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedControl(listOf(formatWord(format), "All formats"), if (allFormats) 1 else 0, { onAllFormats(it == 1) })
                if (chips.size > 1 || team != null) MatchTeamRow(chips, team, onTeam)
            }
            if (shown.isEmpty()) {
                EmptyState(BittoPose.Happy, NO_MATCHES_TITLE, NO_MATCHES_BODY)
                return@Column
            }
            if (team == null && teams.size > 1) SectionCard("By team") {
                teams.forEach { r -> StatLine(teamNameOf(matches, r.key, savedNames[r.key]), r) }
            }
            if (team != null && team.isNotEmpty()) SectionCard("By team version") {
                if (history == null) SkeletonBlock(Modifier.fillMaxWidth().height(96.dp))
                else byVersion(shown).forEach { r -> StatLine(versionLabel(r.key, currentHash, history, timeText), r) }
                HonestyNote("Versions come from the team's history. A version edited away and back counts as the same one.")
            }
            val worst = worstMatchups(preview)
            SectionCard("Worst matchups") {
                if (worst.isEmpty()) HonestyNote("Shows once you have met a Pokémon at team preview $WORST_MIN_GAMES or more times.")
                worst.forEach { r -> StatLine(name(r.key), r, sp = data.speciesById[r.key], onClick = { onOpenPokemon(r.key) }) }
            }
            if (preview.isNotEmpty()) SectionCard("Their Pokémon") {
                (if (allTheirs) preview else preview.take(THEIR_ROWS)).forEach { r ->
                    val b = brought[r.key]
                    val more = "Seen ${r.wl.games}" + (b?.let { " · Brought ${it.wl.games}: ${rateText(it.wl)}" } ?: "")
                    StatLine(name(r.key), r, sp = data.speciesById[r.key], detail = more, onClick = { onOpenPokemon(r.key) })
                }
                if (preview.size > THEIR_ROWS) PixelButton(
                    if (allTheirs) "Show fewer" else "Show all ${preview.size}", { allTheirs = !allTheirs }, Modifier.fillMaxWidth(),
                    style = PixelButtonStyle.Secondary, icon = if (allTheirs) PixelIcons.chevronUp else PixelIcons.chevronDown,
                )
            }
            val mine = byMyLeads(shown)
            if (mine.isNotEmpty()) SectionCard("My leads") { mine.forEach { r -> StatLine(r.ids.joinToString(" + ") { name(it) }, r) } }
            val theirs = byTheirLeads(shown)
            if (theirs.isNotEmpty()) SectionCard("Their leads") { theirs.forEach { r -> StatLine(r.ids.joinToString(" + ") { name(it) }, r) } }
        }
    }
}

/** One stats row: the name over its games (or [detail]) at the left, "61.9%" over "26-16" in the right column. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatLine(
    title: String, r: StatRow, sp: Species? = null, detail: String? = null, onClick: (() -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val games = if (r.wl.games == 1) "1 game" else "${r.wl.games} games"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), Sprites.inline, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(breakAfterHyphen(title), style = t.body)
            Text(detail ?: (games + if (r.wl.ties > 0) ", ${r.wl.ties} tied" else ""), style = t.body, color = c.onSurfaceVariant)
            if (r.smallSample) StatusBadge("Small sample", PixelIcons.info, StatusTone.NEUTRAL)
        }
        val (rate, score) = rateText(r.wl).let { it.substringBefore(" (") to it.substringAfter(" (", "").removeSuffix(")") }
        Column(horizontalAlignment = Alignment.End) {
            Text(rate, style = t.numberDense)
            if (score.isNotEmpty()) Text(score, style = t.numberDense, color = c.onSurfaceVariant)
        }
    }
}

private fun previewStats(): List<MatchRecord> = buildList {
    repeat(7) { add(MatchRecord("w$it", it.toLong(), BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp", "incineroar"), myLeads = listOf("pelipper", "kingdra"))) }
    repeat(5) { add(MatchRecord("l$it", 100L + it, BattleFormat.DOUBLES, MatchResult.LOSS, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp"), oppBrought = listOf("garchomp"))) }
}

@Composable private fun StatsSample() =
    MatchStatsContent(previewDetailData, previewStats(), BattleFormat.DOUBLES, null, false, null, emptyList(), emptyMap(), { "12 Dec, 14:32" }, {}, {}, {})

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1400) @Composable private fun StatsLight() =
    PokiHelpTheme(darkTheme = false) { Surface { StatsSample() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430, heightDp = 1400) @Composable private fun StatsDark() =
    PokiHelpTheme(darkTheme = true) { Surface { StatsSample() } }
