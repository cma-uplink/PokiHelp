package app.pokihelp.feature.ranked

import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.PixelProgressBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.text.format.DateFormat
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.HistoryState
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RollBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalPageBeside
import kotlinx.coroutines.flow.flowOf
import java.time.ZoneId
import kotlin.math.roundToInt

internal val StatsHelp = HelpTopic(
    "Stats",
    listOf(
        "Win rate is wins over wins plus losses. Ties are shown but leave it alone.",
        "Worst matchups list their Pokémon you have met $WORST_MIN_GAMES or more times.",
        "Under $SMALL_SAMPLE wins plus losses is a small sample: read it as a hint, not a fact.",
        "A new team version starts when a Pokémon, move, item or ability changes. Nature and Stat Points do not split the record.",
    ),
    "26 wins, 16 losses, 2 ties: 61.9% (26-16).",
)

/** Their Pokémon rows shown before "Show all". */
const val THEIR_ROWS = 12

/** Route MATCH_STATS. */
@Composable
fun MatchStatsScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val state by remember(container) { container.matches.state }.collectAsStateWithLifecycle(null)
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    var team by rememberSaveable { mutableStateOf(teamId) }
    var shownFormat by rememberSaveable { mutableStateOf<String?>(null) } // null: the app's format; "" all
    var versionTeam by rememberSaveable { mutableStateOf<String?>(null) }
    val s = state
    val f = format
    if (s == null || f == null || teamsState == null) { Column { PageBar("Stats", StatsHelp, LocalPageBeside.current); SkeletonPage(Modifier.padding(screenPadding())) }; return }
    val asked = when (shownFormat) { null -> f; "" -> null; else -> BattleFormat.valueOf(shownFormat!!) }
    val of = team?.ifEmpty { null } ?: versionTeam ?: remember(s.matches, asked) { byTeam(inFormat(s.matches, asked)).firstOrNull { it.key.isNotEmpty() }?.key }
    // Null until the team's history has loaded: old matches find their version through it.
    val history by remember(container, of) { of?.let { container.teamHistory.versions(it) } ?: flowOf(HistoryState(emptyList())) }.collectAsStateWithLifecycle(null)
    val is24h = DateFormat.is24HourFormat(LocalContext.current)
    MatchStatsContent(
        data, s.matches, asked, team, of, teamsState?.teams.orEmpty(), history?.versions, { versionTime(it, ZoneId.systemDefault(), is24h) },
        onFormat = { shownFormat = it?.name.orEmpty() }, onTeam = { team = it; versionTeam = null }, onVersionTeam = { versionTeam = it }, onOpenPokemon = onOpenPokemon,
    )
}

/** [format] and [team] null: all of them. [versionTeam]: the team whose versions show; its [history] is null while it loads. */
@Composable
fun MatchStatsContent(
    data: GameData, matches: List<MatchRecord>, format: BattleFormat?, team: String?, versionTeam: String?, saved: List<Team>, history: List<TeamVersion>?, timeText: (Long) -> String,
    onFormat: (BattleFormat?) -> Unit, onTeam: (String?) -> Unit, onVersionTeam: (String) -> Unit, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val names = remember(saved) { saved.associate { it.id to it.name } }
    val formatted = remember(matches, format) { inFormat(matches, format) }
    val teams = remember(formatted) { byTeam(formatted) }
    fun nameOf(id: String) = teamLabel(teamNameOf(matches, id, names[id]))
    val shown = remember(formatted, team) { if (team == null) formatted else formatted.filter { it.teamId.orEmpty() == team } }
    val overall = remember(shown) { winLoss(shown) }
    val preview = remember(shown) { byTheirPreview(shown) }
    val brought = remember(shown) { byTheirBrought(shown).associateBy { it.key } }
    val seenSix = remember(shown) { shown.count { it.oppPreview.isNotEmpty() } }
    var allTheirs by rememberSaveable { mutableStateOf(false) }
    var allVersions by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf("") } // "format", "team", "version" or a species id
    fun pokemon(id: String) = displayName(data, id)
    val beside = LocalPageBeside.current
    Column(modifier.fillMaxSize().then(if (beside) Modifier.padding(horizontal = 24.dp) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
        PageBar("Stats", StatsHelp, beside)
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .then(if (beside) Modifier else Modifier.padding(horizontal = screenPadding()).padding(top = 4.dp)).padding(bottom = 16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectRow("Format", format?.let(::formatWord) ?: "All", { open = "format" }, Modifier.weight(1f))
                SelectRow("Team", team?.let(::nameOf) ?: "All", { open = "team" }, Modifier.weight(1f))
            }
            if (shown.isEmpty()) { EmptyState(BittoPose.Idle, NO_MATCHES_TITLE, NO_MATCHES_BODY); return@Column }
            Column(Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) {}) {
                Row(Modifier.heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${overall.wins}-${overall.losses}", Modifier.weight(1f), style = t.numberMid)
                    overall.rate?.let { Text(percent1(it), style = t.numberMid, color = MaterialTheme.pokiColors.value) }
                }
                PixelProgressBar(overall.rate?.toFloat() ?: 0f, Modifier.padding(vertical = 4.dp).fillMaxWidth())
                Text(headerText(overall).let { h -> listOfNotNull(h.substringBefore(" · "), tiesText(overall)).joinToString(" · ") }, style = t.caption, color = c.onSurfaceVariant)
            }
            if (team == null) Part("By team") { teams.forEach { r -> StatLine(nameOf(r.key), r) } }
            if (versionTeam != null) Part("By team version") {
                if (team == null) SelectRow("Team", nameOf(versionTeam), { open = "version" })
                val games = formatted.filter { it.teamId == versionTeam }
                if (history == null) SkeletonBlock(Modifier.padding(top = 8.dp).fillMaxWidth().height(96.dp))
                else {
                    val now = saved.firstOrNull { it.id == versionTeam }?.slots
                    val known = remember(history, now, matches) { knownVersions(history.map { it.team.slots } + listOfNotNull(now), matches) }
                    // A deleted team has no version of now: the one it last played with stands for it.
                    val current = now?.let(::versionKey) ?: games.maxByOrNull { it.at }?.let { versionOf(it, known) }.orEmpty()
                    val (this_, before) = versionSplit(games, current, known)
                    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { Text(versionLine(this_, before), style = t.cardTitle) }
                    if (this_.games > 0) StatLine("This version", StatRow("now", emptyList(), this_))
                    val versions = byVersion(games, known)
                    if (before.games > 0) {
                        StatLine("Before", StatRow("before", emptyList(), before))
                        val old = versions.filter { it.key != current }
                        if (old.size > 1) TextLink(if (allVersions) "Hide the ${old.size} versions" else "Show the ${old.size} versions", { allVersions = !allVersions }, atEnd = false)
                        if (allVersions && old.size > 1) old.forEach { r -> StatLine(versionLabel(r.key, current, history, timeText), r) }
                    }
                }
            }
            val worst = worstMatchups(preview)
            Part("Worst matchups") {
                if (worst.isEmpty()) Text("Shows once you have met a Pokémon at team preview $WORST_MIN_GAMES or more times.", style = t.body, color = c.onSurfaceVariant)
                worst.forEach { r -> StatLine(pokemon(r.key), r, data) { onOpenPokemon(r.key) } }
            }
            if (preview.isNotEmpty()) Part("Their Pokémon") {
                (if (allTheirs) preview else preview.take(THEIR_ROWS)).forEach { r -> SeenLine(data, r, seenSix) { open = r.key } }
                if (preview.size > THEIR_ROWS) TextLink(if (allTheirs) "Show fewer" else "Show all ${preview.size}", { allTheirs = !allTheirs }, atEnd = false)
            }
            byMyLeads(shown).let { l -> if (l.isNotEmpty()) Part("My leads") { l.forEach { r -> StatLine(r.ids.joinToString(" + ", transform = ::pokemon), r, data) } } }
            byTheirLeads(shown).let { l -> if (l.isNotEmpty()) Part("Their leads") { l.forEach { r -> StatLine(r.ids.joinToString(" + ", transform = ::pokemon), r, data) } } }
        }
    }
    when (open) {
        "" -> {}
        "format" -> ActionSheet("Format", (listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES, null)).map { f -> choiceAction(f?.let(::formatWord) ?: "All formats", f == format) { onFormat(f) } }) { open = "" }
        "team" -> ActionSheet("Team", listOf(choiceAction("All teams", team == null) { onTeam(null) }) + teamChipKeys(teams, team).map { k -> choiceAction(nameOf(k), k == team) { onTeam(k) } }) { open = "" }
        "version" -> ActionSheet("Team", teams.filter { it.key.isNotEmpty() }.map { r -> choiceAction(nameOf(r.key), r.key == versionTeam) { onVersionTeam(r.key) } }) { open = "" }
        else -> {
            val id = open
            PixelBottomSheet({ open = "" }, title = pokemon(id)) {
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                    preview.firstOrNull { it.key == id }?.let { StatLine("Seen", it) }
                    brought[id]?.let { StatLine("Brought", it) }
                    PixelButton("Open page", { open = ""; onOpenPokemon(id) }, Modifier.padding(top = 12.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary)
                }
            }
        }
    }
}

private fun tiesText(w: WinLoss): String? = when (w.ties) { 0 -> null; 1 -> "1 tie"; else -> "${w.ties} ties" }

@Composable
private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(top = 12.dp)) { SectionLabel(title); content() }

/** "63%": a rate in a narrow column. */
internal fun percent0(rate: Double): String = "${(rate * 100).roundToInt()}%"

/** One record: the sprites of its Pokémon ([data] given), its name, "15-9", a 64dp bar and the rate. */
@Composable
private fun StatLine(title: String, r: StatRow, data: GameData? = null, onClick: (() -> Unit)? = null) = Column {
    val t = MaterialTheme.pokiType
    val value = MaterialTheme.pokiColors.value
    val note = listOfNotNull("Small sample".takeIf { r.smallSample }, tiesText(r.wl)).joinToString(" · ").ifEmpty { null }
    val spoken = listOfNotNull(title, rateText(r.wl), note).joinToString(", ")
    Row(
        (if (onClick != null && r.ids.size == 1 && note == null && !isLargeText()) Modifier.drawnHeight(43.dp) else Modifier).fillMaxWidth().heightIn(min = if (onClick != null) 48.dp else 43.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics { contentDescription = spoken; if (onClick != null) { role = Role.Button; onClick { onClick(); true } } }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (data != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            r.ids.forEach { id -> data.speciesById[id].let { SpriteSlot(it?.spriteId, it?.types?.first() ?: "normal", 28.dp, contentDescription = null, peekable = false, tapRetries = false) } }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = if (r.ids.size > 1) t.label else t.cardTitle, maxLines = if (r.ids.size > 1) 3 else 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${r.wl.wins}-${r.wl.losses}", Modifier.widthIn(min = 36.dp), style = t.numberDense, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        PixelProgressBar(r.wl.rate?.toFloat() ?: 0f, Modifier.width(64.dp))
        Text(r.wl.rate?.let(::percent0) ?: "–", Modifier.widthIn(min = 36.dp), style = t.numberDense, color = value, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
    PixelDivider()
}

/** How often one of their Pokémon was in the six: "17 of 40" and its share. */
@Composable
private fun SeenLine(data: GameData, r: StatRow, of: Int, onClick: () -> Unit) = Column {
    val t = MaterialTheme.pokiType
    val sp = data.speciesById[r.key]
    val share = percent0(r.wl.games.toDouble() / maxOf(of, 1))
    val name = displayName(data, r.key)
    Row(
        // 40dp as drawn, with its line; the tap reaches 48.
        (if (isLargeText()) Modifier else Modifier.drawnHeight(39.dp)).fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = "$name, in ${r.wl.games} of $of battles, $share"; role = Role.Button; onClick { onClick(); true } },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 28.dp, contentDescription = null, peekable = false, tapRetries = false)
        Text(name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${r.wl.games} of $of", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        Text(share, Modifier.widthIn(min = 36.dp), style = t.numberDense, color = MaterialTheme.pokiColors.value, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
    PixelDivider()
}

private fun previewStats(): List<MatchRecord> = buildList {
    repeat(7) { add(MatchRecord("w$it", it.toLong(), BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp", "incineroar"), myLeads = listOf("pelipper", "kingdra"))) }
    repeat(5) { add(MatchRecord("l$it", 100L + it, BattleFormat.DOUBLES, MatchResult.LOSS, teamId = "t", teamName = "Rain", oppPreview = listOf("garchomp"), oppBrought = listOf("garchomp"))) }
}

@Composable private fun StatsSample() = MatchStatsContent(previewDetailData, previewStats(), BattleFormat.DOUBLES, null, "t", emptyList(), emptyList(), { "12 Dec, 14:32" }, {}, {}, {}, {})

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1400) @Composable private fun StatsLight() =
    PokiHelpTheme(darkTheme = false) { Surface { StatsSample() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430, heightDp = 1400) @Composable private fun StatsDark() =
    PokiHelpTheme(darkTheme = true) { Surface { StatsSample() } }
