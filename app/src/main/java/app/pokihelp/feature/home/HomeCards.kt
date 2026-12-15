package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.rememberLazyListState
import app.pokihelp.core.designsystem.LabelSp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.LocalNarrowWindow

import app.pokihelp.core.designsystem.PixelShapes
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.firstFitting
import app.pokihelp.core.designsystem.components.nameWords
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Rules
import app.pokihelp.core.designsystem.components.segmentRowSizes
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.scaledBy
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.TeamCard
import androidx.compose.foundation.layout.height
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.domain.QuizQuestion

/** Cream track for the update bar: the card is gold in both themes, so a theme surface track would vanish at night. */
internal val UpdateBarTrack = Color(0xFFFFF9EC)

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
                VoxelIcon(VoxelIcons.app, null)
                Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                IconButton(onDismiss, shape = PixelShapes.c4) { PixelIcon(PixelIcons.cross, "Dismiss", size = Dense.glyphButton) }
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (release.notes.isNotBlank() && (update is UpdateState.Available || update is UpdateState.Failed)) {
                    Text(release.notes, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
                    TextButton({ expanded = !expanded }, shape = PixelShapes.c4) { Text(if (expanded) "Show less" else "What's new") }
                }
                when (update) {
                    is UpdateState.Available -> Button(onUpdate, shape = PixelShapes.c4) { Text("Update") }
                    is UpdateState.Downloading -> {
                        PixelProgressBar(update.progress, color = MaterialTheme.colorScheme.onPrimaryContainer, trackColor = UpdateBarTrack)
                        Text("${(update.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    }
                    is UpdateState.Installing -> PixelProgressBar(null, color = MaterialTheme.colorScheme.onPrimaryContainer, trackColor = UpdateBarTrack)
                    is UpdateState.AwaitingConfirmation -> Button(onConfirmInstall, shape = PixelShapes.c4) { Text("Finish installing") }
                    is UpdateState.Failed -> {
                        Text(update.message, style = MaterialTheme.typography.bodyMedium)
                        Button(onUpdate, shape = PixelShapes.c4) { Text("Retry") }
                    }
                    else -> {}
                }
            }
        }
    }
}

private fun optionLabel(m: Double) = "×" + when (m) { 0.25 -> "¼"; 0.5 -> "½"; else -> m.toInt().toString() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizCard(quiz: QuizQuestion, answer: Double?, onAnswer: (Double) -> Unit, modifier: Modifier = Modifier, onDrills: (() -> Unit)? = null) {
    PixelCard(modifier) {
            Text(
                buildAnnotatedString {
                    append("How effective is ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.attackType) }
                    append(" against ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.defender.name) }
                    append(" (${quiz.defender.types.joinToString("/")})?")
                },
                // One step smaller on narrow windows so the question stays within two lines.
                style = if (LocalNarrowWindow.current) MaterialTheme.pokiType.bodyLarge.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.titleMedium,
            )
            // Balanced equal rows: 2 + 2 on Compact, one row on wider screens.
            val cols = if (LocalWidthClass.current == WidthClass.Compact) 2 else quiz.options.size
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
              var next = 0
              segmentRowSizes(quiz.options.size, cols).forEach { n ->
                val rowOptions = quiz.options.subList(next, next + n); next += n
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rowOptions.forEach { o ->
                    val correct = answer != null && o == quiz.answer
                    val wrong = answer == o && o != quiz.answer
                    val container = when {
                        correct -> MaterialTheme.colorScheme.primaryContainer
                        wrong -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Surface(
                        onClick = { onAnswer(o) }, enabled = answer == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                            if (correct) stateDescription = "Correct answer" else if (wrong) stateDescription = "Your answer, not quite"
                        },
                        shape = PixelShapes.c4, color = container,
                        contentColor = if (correct) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (correct) 2.dp else 1.dp, if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    ) {
                        Row(Modifier.padding(horizontal = Spacing.xs), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (correct) PixelIcon(PixelIcons.check, null)
                            if (wrong) PixelIcon(PixelIcons.cross, null)
                            PixelNumber(
                                optionLabel(o), LocalContentColor.current, Modifier.padding(start = if (correct || wrong) 2.dp else 0.dp),
                                style = MaterialTheme.typography.labelLarge, contentDescription = multiplierSpoken(o),
                            )
                        }
                    }
                }
                }
              }
            }
            if (answer != null) {
                val ok = answer == quiz.answer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelIcon(if (ok) PixelIcons.check else PixelIcons.cross, null)
                    Text(if (ok) "Correct" else "Not quite", style = MaterialTheme.typography.titleMedium)
                }
                Text(quiz.explanation, style = MaterialTheme.typography.bodyMedium)
            }
            onDrills?.let { PixelButton("Pro drills", it, style = PixelButtonStyle.Secondary, icon = PixelIcons.bolt) }
    }
}

/** Summary wordings, longest first; the first that fits on one line is shown, so no word is ever orphaned. */
internal fun regulationForms(level: Int, maxSp: Int) = listOf("Champions · Level $level · $maxSp SP", "Champions · Lv $level · $maxSp SP", "Lv $level · $maxSp SP")

/** One slim row: code chip, one-line summary (shortens to fit, never orphans a word), chevron. */
@Composable
fun RegulationStrip(regulation: String, rules: Rules, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val short = regulation.removePrefix("Reg ")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val forms = remember(rules.level, rules.maxSpTotal) { regulationForms(rules.level, rules.maxSpTotal) }
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = 48.dp), shape = PixelShapes.c4,
        color = c.tertiaryContainer, contentColor = c.onTertiaryContainer, shadow = 2.dp, onClick = onClick,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val chipStyle = t.label
            val chipPx = remember(short, chipStyle, measurer) { measurer.measure(short, chipStyle, softWrap = false, maxLines = 1).size.width }
            // Room beside the voxel icon, code chip and chevron: three gaps, two paddings, the three fixed pieces.
            val roomPx = with(density) {
                constraints.maxWidth - (Spacing.md * 5).roundToPx() - Dense.voxel.roundToPx() - Dense.glyph.roundToPx() - (Spacing.sm * 2).roundToPx() - chipPx
            }
            val form = remember(forms, t.body, roomPx, measurer) {
                val widths = forms.map { measurer.measure(it, t.body, softWrap = false, maxLines = 1).size.width }
                forms[firstFitting(widths, roomPx).let { if (it >= 0) it else forms.lastIndex }]
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                VoxelIcon(VoxelIcons.regulation, null)
                Box(Modifier.background(c.tertiary, PixelShapes.c2).padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                    PixelText(short, color = c.onTertiary, spokenText = "Regulation $short")
                }
                Text(form, Modifier.weight(1f), style = t.body)
                PixelIcon(PixelIcons.chevronRight, null)
            }
        }
    }
}

/**
 * Title and second line of the last-calc card: "Attacker · Move" / "vs Defender" when the title fits one line in
 * [roomPx], else "Attacker" / "Move vs Defender", so the title never wraps when a shorter form fits.
 */
internal fun calcCardLines(attacker: String, move: String, defender: String, fullTitlePx: Int, roomPx: Int): Pair<String, String> =
    if (fullTitlePx <= roomPx) "$attacker · $move" to "vs $defender" else attacker to "$move vs $defender"

/** Saved calc: attacker, move, defender, range and KO badge (icon + word). None saved: a start card. Both open the Calc tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContinueCalcCard(state: HomeLastCalc, onOpenCalc: () -> Unit, modifier: Modifier = Modifier) {
    if (state is HomeLastCalc.Loading) { SkeletonBlock(modifier.fillMaxWidth().height(88.dp)); return }
    val calc = (state as? HomeLastCalc.Some)?.summary
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    PixelCard(modifier, onClick = onOpenCalc) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val maxW = constraints.maxWidth
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (calc == null) {
                    VoxelIcon(VoxelIcons.calc, null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        PixelText("Start a damage calc", maxLines = Int.MAX_VALUE)
                        Text("Pick an attacker and a target to see the damage.", style = t.body, color = c.onSurfaceVariant)
                    }
                } else {
                    SpriteSlot(calc.attacker.spriteId, calc.attacker.types.first(), Dense.listSprite, contentDescription = null)
                    // No header line (the card reads as the last calc by its content); title, matchup, then range + slim KO badge.
                    val roomPx = with(density) { maxW - Dense.listSprite.roundToPx() - Dense.glyph.roundToPx() - (Spacing.md * 2).roundToPx() }
                    val fullTitle = "${calc.attacker.name} · ${calc.move}"
                    val fullPx = remember(fullTitle, t.cardTitle, measurer) { measurer.measure(fullTitle, t.cardTitle, softWrap = false, maxLines = 1).size.width }
                    val (title, second) = calcCardLines(calc.attacker.name, calc.move, calc.defender.name, fullPx, roomPx)
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Last calc: $fullTitle vs ${calc.defender.name}, ${calc.range}, ${calc.badge}" }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(breakAfterHyphen(title), Modifier.clearAndSetSemantics {}, style = t.cardTitle)
                        Text(breakAfterHyphen(second), Modifier.clearAndSetSemantics {}, style = t.body, color = c.onSurfaceVariant)
                        FlowRow(
                            Modifier.clearAndSetSemantics {},
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(calc.range, style = t.table14)
                            KoVerdictBadge(calc.badge, calc.kind, compact = true)
                        }
                    }
                }
                PixelIcon(PixelIcons.chevronRight, null)
            }
        }
    }
}

class QuickTool(val label: String, val spoken: String, val icon: ImageVector, val accent: Color, val onClick: () -> Unit)

private val QUICK_PIXEL_STEPS = listOf(13, 12, 11)
private val TOOL_GAP = 6.dp
/** Tile chrome on each side of the label: 1dp border + 4dp padding, plus 1dp spare. */
private val TOOL_SIDE = 6.dp

/** Label style (first = biggest label step, last = small Inter semibold) whose widest label fits [labelRoomPx], and whether the row must scroll because none fits. */
internal fun quickToolFit(widestLabelPx: List<Int>, labelRoomPx: Int): Pair<Int, Boolean> {
    val i = firstFitting(widestLabelPx, labelRoomPx)
    return if (i >= 0) i to false else widestLabelPx.lastIndex to true
}

/** One row of equal tiles at every width (spec §7): voxel icon over a one-word label; never wraps, truncates or breaks a word. */
@Composable
fun QuickTools(tools: List<QuickTool>, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Biggest first: the label stepping 13 -> 12 -> 11, then small Inter semibold. Each label is measured as it renders.
    val styles = remember(t) {
        QUICK_PIXEL_STEPS.map { t.label.scaledBy(it / LabelSp) } + t.body.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val roomPx = with(density) {
            (constraints.maxWidth - TOOL_GAP.roundToPx() * (tools.size - 1)) / tools.size - (TOOL_SIDE * 2).roundToPx()
        }
        val labels = tools.map { it.label }
        val (styleIndex, scroll) = remember(labels, styles, roomPx, density, measurer) {
            val widest = styles.map { st -> labels.maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
            quickToolFit(widest, roomPx)
        }
        Row(
            if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TOOL_GAP),
        ) {
            tools.forEach { tool -> QuickToolTile(tool, styles[styleIndex], if (scroll) Modifier else Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun QuickToolTile(tool: QuickTool, style: TextStyle, modifier: Modifier) {
    PixelSurface(
        modifier.semantics { contentDescription = tool.spoken }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.slabFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = tool.onClick,
    ) {
        // Decorative accent band inside the top border, clear of the stepped corners; the label never sits on it.
        Box(Modifier.align(Alignment.TopCenter).padding(start = 6.dp, end = 6.dp, top = 2.dp).fillMaxWidth().height(3.dp).background(tool.accent))
        Column(
            Modifier.align(Alignment.Center).padding(start = TOOL_SIDE - 2.dp, end = TOOL_SIDE - 2.dp, top = 6.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            VoxelIcon(tool.icon, null)
            Text(tool.label, Modifier.clearAndSetSemantics {}, style = style, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
        }
    }
}

/** Card width is fixed so the next card peeks at the edge. */
private val HOME_TEAM_CARD_WIDTH = 260.dp

/** All teams in a row, ending with New team. Loading, error and empty keep the old card's states. */
@Composable
fun TeamsRow(teams: HomeTeams, onOpenTeam: (String) -> Unit, onOpenTeams: () -> Unit, pad: Dp) {
    val h = Modifier.padding(horizontal = pad)
    val newFirst = LocalNarrowWindow.current
    when (teams) {
        HomeTeams.Loading -> SkeletonBlock(h.fillMaxWidth().height(96.dp))
        HomeTeams.Error -> EmptyState(BittoPose.Error, "Couldn't load teams", "Your saved teams are kept. Open Teams or restart PokiHelp to try again.", h)
        is HomeTeams.Loaded -> if (teams.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Build a team to see it here.", h) {
                PixelButton("Create a team", onOpenTeams, icon = PixelIcons.plus)
            }
        } else LazyRow(
            contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // On narrow windows one 260dp card plus the tile cannot both show, so New leads and the card peeks as the scroll hint.
            if (newFirst) item(key = "new-team") { NewTeamTile(onOpenTeams) }
            items(teams.teams, key = { it.id }) { t ->
                TeamCard(t.name, null, t.members, Modifier.width(HOME_TEAM_CARD_WIDTH), onClick = { onOpenTeam(t.id) })
            }
            if (!newFirst) item(key = "new-team") { NewTeamTile(onOpenTeams) }
        }
    }
}

/** Scroll-item tile beside the team cards: plus over NEW, about a team card tall, so it never reads as a clipped button. */
@Composable
private fun NewTeamTile(onClick: () -> Unit) {
    PixelSurface(
        Modifier.width(80.dp).height(96.dp).semantics { contentDescription = "New team" }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.slabFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = onClick,
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            PixelIcon(PixelIcons.plus, null, size = Dense.glyphButton)
            PixelText("New", Modifier.clearAndSetSemantics {})
        }
    }
}

private val SHELF_ITEM_WIDTH = 80.dp

/**
 * (tiles per view, tile width px): as many tiles of at least [minTilePx] as fit [availPx] with [gapPx] gaps, stretched to fill it
 * exactly, so the shelf at rest never shows a tile cut at the edge. At least one tile.
 */
internal fun shelfColumns(availPx: Int, minTilePx: Int, gapPx: Int): Pair<Int, Int> {
    val n = ((availPx + gapPx) / (minTilePx + gapPx).coerceAtLeast(1)).coerceAtLeast(1)
    return n to (availPx - gapPx * (n - 1)) / n
}

/** Name style and item width for a shelf item: the biggest style whose widest word fits the base width, else the smallest style with the item widened to that word. */
internal fun shelfNameFit(widestWordPx: List<Int>, basePx: Int): Pair<Int, Int> {
    val i = firstFitting(widestWordPx, basePx)
    return if (i >= 0) i to basePx else widestWordPx.lastIndex to widestWordPx.last()
}

/** Per style, the widest word of any name in the shelf, so one style (and width) serves every item. */
internal fun shelfWidest(perNameWidestPx: List<List<Int>>): List<Int> =
    perNameWidestPx.first().indices.map { i -> perNameWidestPx.maxOf { it[i] } }

/**
 * Recent / Favourites switch, then a row of sprites with names (start-aligned, wrapping only at spaces and after hyphens, never
 * truncated). The row shows whole tiles only: equal tiles fill the width and a fling snaps to a tile.
 */
@Composable
fun PokemonShelf(recent: List<Species>, favorites: List<Species>, onOpenPokemon: (String) -> Unit, pad: Dp) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val list = if (tab == 0) recent else favorites
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first; 14sp medium body is the floor. One style for the whole list, so names look alike.
    val styles = remember(t) { listOf(t.bodyLarge.copy(fontWeight = FontWeight.Medium), t.body.copy(fontWeight = FontWeight.Medium)) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SegmentedControl(listOf("Recent", "Favourites"), tab, { tab = it }, Modifier.padding(horizontal = pad).fillMaxWidth())
        if (list.isEmpty()) {
            Text(
                if (tab == 0) "Pokémon you open show up here" else "Star a Pokémon to pin it here",
                Modifier.padding(horizontal = pad), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val (styleIndex, widthPx) = remember(list, styles, density, measurer) {
                val widest = shelfWidest(list.map { s -> styles.map { st -> nameWords(s.name).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } } })
                shelfNameFit(widest, with(density) { SHELF_ITEM_WIDTH.roundToPx() })
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Whole tiles only: the visible width splits into equal tiles, and a fling snaps to a tile edge.
            val (_, tilePx) = with(density) { shelfColumns((maxWidth - pad * 2).roundToPx(), widthPx, Spacing.sm.roundToPx()) }
            val shelf = rememberLazyListState()
            LazyRow(
                state = shelf, flingBehavior = rememberSnapFlingBehavior(shelf, SnapPosition.Start),
                contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
            items(list, key = { it.id }) { s ->
                Column(
                    Modifier.width(with(density) { tilePx.toDp() }).heightIn(min = 48.dp).clickable(role = Role.Button) { onOpenPokemon(s.id) }
                        .padding(vertical = Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    SpriteSlot(s.spriteId, s.types.first(), Dense.listSprite, contentDescription = null)
                    Text(
                        breakAfterHyphen(s.name), Modifier.realName(s.name), style = styles[styleIndex], textAlign = TextAlign.Start,
                    )
                }
            }
            }
            }
        }
    }
}


