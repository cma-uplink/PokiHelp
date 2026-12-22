package app.pokihelp.feature.home

import app.pokihelp.AppIdentity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.LocalContentColor
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.meta.copySpoken
import app.pokihelp.feature.meta.recordText
import app.pokihelp.feature.meta.teamSpecies
import app.pokihelp.feature.meta.teamSpoken
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.firstFitting
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.feature.ranked.headerText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.ui.Routes
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.AppIconSize

internal fun UpdateState.shownRelease(): AppRelease? = (this as? UpdateState.Available)?.release

/** A newer Bitto: opens its GitHub release page in the browser, where the APK is downloaded and installed by hand. */
@Composable
fun UpdateCard(update: UpdateState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val release = update.shownRelease() ?: return
    val uri = LocalUriHandler.current
    var expanded by remember { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    // A flat neutral card, not gold: gold stays with Home's one main action.
    PixelCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppIcon(IconMeaning.App, null, size = AppIconSize.header)
            Text("${AppIdentity.APP_NAME} ${release.versionName} is available", Modifier.weight(1f), style = t.cardTitle)
            PixelIconButton(PixelIcons.cross, "Dismiss", onDismiss, boxed = false)
        }
        if (release.notes.isNotBlank()) {
            Text(release.notes, style = t.body, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
            PixelButton(if (expanded) "Show less" else "What's new", { expanded = !expanded }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
        }
        PixelButton("Open download page", { runCatching { uri.openUri(release.pageUrl) } }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        Text(UPDATE_HOW_TO, style = t.body)
    }
}

/** Under the update button, on Home and in Settings. */
const val UPDATE_HOW_TO = "Download the APK there and open it to update. Your teams stay."

private val GRADE_TILE = 48.dp
private val LINE = 48.dp

/** What TalkBack reads for a team's card: "Team 2 of 4: Rain. Grade B, 68 of 100. Pelipper, ... Weak to Rock: 3 of 6." */
fun teamCardSpoken(team: HomeTeam, at: Int, of: Int, glance: TeamGlance?): String = listOfNotNull(
    if (of > 1) "Team ${at + 1} of $of: ${team.item.name}" else team.item.name,
    glance?.grade?.spoken,
    team.item.members.filter { it.spriteId != null }.joinToString { it.name }.ifEmpty { null },
).plus(glance?.let { g -> g.attention.map { it.text }.ifEmpty { listOf(g.fine) } }.orEmpty()).joinToString(". ") + "."

/** Under the name: the grade, or how much of the team is there. */
fun teamSubline(team: HomeTeam, glance: TeamGlance?): String {
    val filled = team.item.members.count { it.spriteId != null }
    return glance?.grade?.takeIf { filled == TEAM_SIZE }?.headline ?: "$filled of $TEAM_SIZE Pokémon"
}

/**
 * How tall the team pager is: the page shown ([heights] by page, in px), and mid swipe a blend of it and the page it moves
 * toward ([offset] as PagerState.currentPageOffsetFraction). A page not measured yet, or taller than the pager, uses [measured].
 */
internal fun teamPagerHeight(heights: Map<Int, Int>, page: Int, offset: Float, measured: Int): Int {
    fun of(i: Int) = heights[i]?.coerceAtMost(measured) ?: measured
    if (offset == 0f) return of(page)
    val other = if (offset > 0f) page + 1 else page - 1
    return (of(page) + (of(other) - of(page)) * abs(offset)).roundToInt()
}

/**
 * Your team: one card per page, edited last first, at most [MAX_HOME_TEAMS], then a page with the rest. A page is as
 * tall as its lines; going from one to two eases the height (at once under reduced motion).
 */
@Composable
fun TeamPager(teams: List<HomeTeam>, glances: Map<HomeTeam, TeamGlance>, onOpen: (String) -> Unit, pad: Dp) {
    val shown = teams.take(MAX_HOME_TEAMS)
    val rest = teams.drop(MAX_HOME_TEAMS)
    val count = shown.size + if (rest.isEmpty()) 0 else 1
    val pager = rememberPagerState { count }
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    fun go(page: Int) = scope.launch { if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    val fling = if (reduced) PagerDefaults.flingBehavior(pager, snapAnimationSpec = snap()) else PagerDefaults.flingBehavior(pager)
    // The pager alone is as tall as the tallest page it lays out, which left a gap under shorter cards. Each page reports its
    // own height (with the slab room below it) and the pager is cut to the one shown, blending the two mid swipe.
    val heights = remember { mutableStateMapOf<Int, Int>() }
    val slabRoom = 6.dp
    HorizontalPager(
        pager,
        (if (reduced) Modifier else Modifier.animateContentSize(tween(PokiMotion.reducedCrossfadeMs * 2))).clipToBounds().layout { m, c ->
            val p = m.measure(c)
            val h = teamPagerHeight(heights, pager.currentPage, pager.currentPageOffsetFraction, p.height).coerceAtLeast(c.minHeight)
            layout(p.width, h) { p.placeRelative(0, 0) }
        },
        // The bottom room is for the card's slab, which the easing would clip.
        contentPadding = PaddingValues(start = pad, end = pad, bottom = slabRoom), verticalAlignment = Alignment.Top, pageSpacing = pad + 6.dp, flingBehavior = fling, // clear of the next card's slab
        key = { i -> shown.getOrNull(i)?.id ?: "all" },
    ) { i ->
        val pips: @Composable () -> Unit = { if (count > 1) Pips(i, count) { go((i + 1) % count) } }
        val paging = listOfNotNull(
            CustomAccessibilityAction("Next team") { go(i + 1); true }.takeIf { i + 1 < count },
            CustomAccessibilityAction("Previous team") { go(i - 1); true }.takeIf { i > 0 },
        )
        val team = shown.getOrNull(i)
        val slabPx = with(LocalDensity.current) { slabRoom.roundToPx() }
        Box(Modifier.onSizeChanged { heights[i] = it.height + slabPx }) {
            if (team == null) AllTeamsCard(rest, teams.size, paging, onOpen, count, pips)
            else YourTeamCard(team, glances[team], teamCardSpoken(team, i, count, glances[team]), paging, onOpen, count, pips)
        }
    }
}

private val PIP = 8.dp
private val PIP_GAP = 5.dp

/** One pixel square per page, the current one filled; a 48dp button that goes to the next page, and from the last to the first. */
@Composable
private fun Pips(at: Int, count: Int, onNext: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(role = Role.Button, onClickLabel = "Show the next team", onClick = onNext)
            .semantics { contentDescription = "Page ${at + 1} of $count" }.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(PIP_GAP, Alignment.End),
    ) {
        // The current page is ink, not gold: gold is for the one main action (H7).
        repeat(count) { i -> Box(Modifier.size(PIP).then(if (i == at) Modifier.background(c.onSurface) else Modifier.border(1.dp, c.onSurfaceVariant))) }
    }
}

/** The hero card's edge: the grade's own colour from the KO scale (good survives, warn 2HKO, bad OHKO); null for no grade. */
internal fun gradeBandOf(tone: StatusTone): KoBand? = when (tone) {
    StatusTone.GOOD -> KoBand.SURVIVES
    StatusTone.WARN -> KoBand.TWO_HKO
    StatusTone.BAD -> KoBand.OHKO
    StatusTone.NEUTRAL -> null
}

/** One of six team sprites in a row [rowDp] wide with 6dp gaps: 46dp at most. */
internal fun teamSpriteDp(rowDp: Float): Float = min(46f, floor((rowDp - 5 * 6f) / 6))

/** One of the winner's six sprites in [rowDp] (the row less the copy button and its gap): 28 to 40dp, so the six stay on one row. */
internal fun winnerSpriteDp(rowDp: Float): Float = floor((rowDp - 5 * 6f) / 6).coerceIn(28f, 40f)

/** The parts of a page: one button that opens the team (tile, name and [sub], sprites) with the [pages] marks over its corner, then [lines] and [buttons]. */
@Composable
private fun TeamPage(
    spoken: String, openLabel: String, paging: List<CustomAccessibilityAction>, onOpen: () -> Unit, tile: @Composable () -> Unit, name: String, sub: String,
    pages: Int, pips: @Composable () -> Unit, members: List<TeamMember>, band: Color, lines: @Composable ColumnScope.() -> Unit, buttons: @Composable RowScope.() -> Unit,
) = PixelCard(kind = CardKind.Hero, band = band) {
    val t = MaterialTheme.pokiType
    // The marks' touch box is at least 48dp each way; the name and the line under it leave that room, so it never covers them.
    val pipsWidth = if (pages > 1) maxOf(48.dp, (PIP + PIP_GAP) * pages) else 0.dp
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen)
                .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick(openLabel) { onOpen(); true }; customActions = paging },
            verticalArrangement = Arrangement.spacedBy(Rhythm.item),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (pages > 1) LINE else GRADE_TILE), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                tile()
                Column(Modifier.weight(1f).padding(end = pipsWidth)) {
                    // Only the user's own name may end early, after two lines.
                    Text(breakAfterHyphen(name), style = t.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(sub, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                val slot = teamSpriteDp(maxWidth.value).dp
                // Six reach both edges of the card.
                Row(Modifier.fillMaxWidth().heightIn(min = slot), horizontalArrangement = if (members.size >= TEAM_SIZE) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp)) {
                    members.take(TEAM_SIZE).forEach { SpriteSlot(it.spriteId, it.primaryType, slot, shiny = it.shiny, contentDescription = null) }
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) { pips() } // after the column: its own target, not part of the card's
    }
    Column(Modifier.fillMaxWidth(), content = lines)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.item), content = buttons)
}

/** A whole-width 48dp button: glyph, text, chevron. A long team name may end after two lines; what the app writes is shorter. */
@Composable
private fun LinkLine(text: String, icon: ImageVector?, onClick: () -> Unit, tint: Color = LocalContentColor.current) = Row(
    Modifier.fillMaxWidth().heightIn(min = LINE).clickable(role = Role.Button, onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (icon != null) PixelIcon(icon, null, tint = tint)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Under the team card, outside it (H4): where the threats it checked come from. Live names its site, Smogon says so, Sample shows its tag. */
@Composable
private fun GlanceSource(g: TeamGlance) {
    when (glanceSourceKind(g)) {
        GlanceSourceKind.LIVE -> SourceLine(BATTLE_DATA_NAME, sourceLabel(live = true, updated = g.liveDate!!), BATTLE_DATA_SITE, format = glanceFormatPrefix(g.top, LocalFormatName.current))
        GlanceSourceKind.SMOGON -> SourceLine(g.usageLabel!!, g.source!!, null)
        GlanceSourceKind.SAMPLE -> SampleTag(label = SAMPLE_LABEL)
        null -> {}
    }
}

@Composable
private fun YourTeamCard(team: HomeTeam, glance: TeamGlance?, spoken: String, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, pages: Int, pips: @Composable () -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val band = glance?.grade?.let { gradeBandOf(it.tone) }?.let { MaterialTheme.scales.ko.getValue(it).band } ?: noGradeBand()
        TeamPage(
            spoken, "Open team", paging, { onOpen(Routes.team(team.id)) },
            tile = { if (glance == null) SkeletonBlock(Modifier.size(GRADE_TILE)) else glance.grade?.let { GradeTile(it) } },
            name = team.item.name, sub = teamSubline(team, glance), pages = pages, pips = pips, members = team.item.members, band = band,
            lines = {
                when {
                    glance == null -> repeat(MAX_ATTENTION) { i ->
                        Box(Modifier.heightIn(min = LINE), contentAlignment = Alignment.CenterStart) { SkeletonBlock(Modifier.fillMaxWidth(if (i == 0) 0.7f else 0.5f).height(14.dp), PixelShapes.c2) }
                    }
                    glance.attention.isEmpty() -> Row(Modifier.heightIn(min = LINE), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        PixelIcon(PixelIcons.check, null)
                        Text(glance.fine, style = MaterialTheme.pokiType.body)
                    }
                    else -> glance.attention.forEachIndexed { i, a ->
                        if (i > 0) PixelDivider()
                        LinkLine(a.text, PixelIcons.warn, { onOpen(a.route) }, MaterialTheme.pokiColors.warning)
                    }
                }
            },
        ) {
            PixelButton("Open team", { onOpen(Routes.team(team.id)) }, Modifier.weight(1f), shorter = listOf("Open"), spokenText = "Open ${team.item.name}")
            PixelButton("Best 6", { onOpen(Routes.BEST_SIX) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.BestSix))
        }
        glance?.let { GlanceSource(it) }
    }

/** The page after the last team shown: the first Pokémon of the next ones, two of them by name, and the whole list. */
@Composable
private fun AllTeamsCard(rest: List<HomeTeam>, total: Int, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, pages: Int, pips: @Composable () -> Unit) = TeamPage(
    "All teams, $total saved.", "Open all teams", paging, { onOpen(Routes.TEAMS) },
    tile = { Box(Modifier.defaultMinSize(GRADE_TILE, GRADE_TILE), contentAlignment = Alignment.Center) { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) } },
    name = "All teams", sub = "$total saved", pages = pages, pips = pips,
    members = rest.mapNotNull { t -> t.item.members.firstOrNull { it.spriteId != null } }, band = noGradeBand(),
    lines = {
        rest.take(MAX_ATTENTION).forEachIndexed { i, t ->
            if (i > 0) PixelDivider()
            LinkLine(t.item.name, null, { onOpen(Routes.team(t.id)) })
        }
    },
) { PixelButton("All teams", { onOpen(Routes.TEAMS) }, Modifier.weight(1f)) }

/** The grade letter ("4/6" while the team isn't full) in the grade's colours; the card says it in words beside it. */
@Composable
private fun GradeTile(view: GradeView) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val t = MaterialTheme.pokiType
    val (bg, ink) = when (view.tone) {
        StatusTone.GOOD -> x.successContainer to x.onSuccessContainer
        StatusTone.WARN -> x.warningContainer to x.onWarningContainer
        StatusTone.BAD -> c.errorContainer to c.onErrorContainer
        StatusTone.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
    }
    Box(Modifier.defaultMinSize(GRADE_TILE, GRADE_TILE).pixelSurface(shape = PixelShapes.c4, fill = bg, borderColor = c.outline), contentAlignment = Alignment.Center) {
        Text(view.square, style = if (view.square.length == 1) t.headline else t.label, color = ink, maxLines = 1, softWrap = false)
    }
}

/** No team yet: what one gives you, and the three ways to get it. */
@Composable
fun FirstTeamCard(onNew: () -> Unit, onPaste: () -> Unit, onBestSix: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) = PixelCard(modifier) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        if (!LocalProMode.current) BittoImage(BittoPose.NoTeams, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Start with a team", Modifier.semantics { heading() }, style = t.cardTitle)
            Text("See its grade, weak spots and what to fix.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    PixelButton("New team", onNew, Modifier.fillMaxWidth(), icon = appIconVector(IconMeaning.Add), enabled = enabled)
    Row(horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) {
        PixelButton("Paste", onPaste, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, spokenText = "Paste team")
        PixelButton("Best 6", onBestSix, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.BestSix))
    }
}

/** Pick up where you left off: icon, the longest wording that fits one line (the shortest wraps if none does), chevron. */
@Composable
fun PickUpRow(pick: PickUp, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val body = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = 52.dp), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface,
        shadow = 2.dp, onClick = { onOpen(pick.route) },
    ) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = Spacing.md, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            when (pick.kind) {
                PickUpKind.BATTLE -> AppIcon(IconMeaning.Tracker, null, size = AppIconSize.tile)
                PickUpKind.CALC -> AppIcon(IconMeaning.Calc, null, size = AppIconSize.tile)
                PickUpKind.POKEMON -> pick.species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, contentDescription = null) }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val text = remember(pick, body, constraints.maxWidth, measurer) {
                    pick.wordings.getOrElse(firstFitting(pick.wordings.map { measurer.measure(it, body, softWrap = false, maxLines = 1).size.width }, constraints.maxWidth)) { pick.wordings.last() }
                }
                Text(text, Modifier.semantics { contentDescription = (if (pick.kind == PickUpKind.CALC) "Last calc: " else "") + pick.wordings.first() }, style = body)
            }
            PixelIcon(PixelIcons.chevronRight, null, tint = c.onSurfaceVariant)
        }
    }
}

/** One Tools tile; [label] is short and whole, [spoken] is what TalkBack reads. */
class HomeTool(val label: String, val spoken: String, val icon: IconMeaning, val route: String)

/** Six tiles, in three columns where every label fits one line, else two. All tools is the hub that lists everything. */
val HOME_TOOLS: List<HomeTool> = listOf(
    HomeTool("Calc", "Damage calc", IconMeaning.Calc, Routes.CALC),
    HomeTool("Stat tiers", "Stat tiers", IconMeaning.StatTiers, Routes.SPEED),
    HomeTool("Type chart", "Type chart", IconMeaning.TypeChart, Routes.TYPE_CHART),
    HomeTool("Tracker", "Battle tracker", IconMeaning.Tracker, Routes.tracker()),
    HomeTool("Counters", "Counters", IconMeaning.Counters, Routes.counters()),
    HomeTool("All tools", "All tools", IconMeaning.AllTools, Routes.PRO),
)
/** Gap between tiles, both ways. */
internal const val TOOL_GAP_DP = 8f
/** What a tile spends besides its label: 1dp border and 8dp padding on each side, the 24dp icon, a 6dp gap. */
internal const val TOOL_CHROME_DP = 48f

/** Three columns when the widest label fits one line in a third of [rowDp], else two. */
internal fun homeToolColumns(rowDp: Float, widestLabelDp: Float): Int =
    if (widestLabelDp <= (rowDp - 2 * TOOL_GAP_DP) / 3 - TOOL_CHROME_DP) 3 else 2

/** The tiles: a whole label on one line each, rows sharing their tallest tile's height. */
@Composable
fun HomeTools(onOpen: (String) -> Unit, modifier: Modifier = Modifier, tools: List<HomeTool> = HOME_TOOLS) {
    val label = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = remember(tools, label, density, measurer, maxWidth) {
            val widest = tools.maxOf { measurer.measure(it.label, label, softWrap = false, maxLines = 1).size.width } / density.density
            homeToolColumns(maxWidth.value, widest)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TOOL_GAP_DP.dp)) {
            tools.chunked(columns).forEach { row ->
                // The row is measured to its tallest tile, so each tile can fill it; a heightIn-only row could not.
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TOOL_GAP_DP.dp)) {
                    row.forEach { tool ->
                        PixelSurface(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).semantics { contentDescription = tool.spoken }, shape = PixelShapes.c4,
                            color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = { onOpen(tool.route) },
                        ) {
                            Row(
                                Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp, vertical = Spacing.xs),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppIcon(tool.icon, null, size = AppIconSize.tile)
                                Text(tool.label, Modifier.clearAndSetSemantics {}, style = label)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A section's heading that also opens its screen; 48dp, whose air is the gap above and below. */
@Composable
fun LinkHeader(text: String, icon: IconMeaning, openLabel: String, onOpen: () -> Unit) = SectionHeader(
    text, Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen), icon,
) { PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }

/** The ladder's top three, or its three biggest movers: a flat card with a title, a note when the usage is another regulation's, and the rows. */
@Composable
fun LadderCard(meta: MetaNow, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows = meta.rows.take(3)
    if (rows.isEmpty()) return
    PixelCard(modifier) {
        // Named, so the list does not read as the most used; a warning like the Meta tab's when the usage is another regulation's.
        meta.moversTitle?.let { Box(Modifier.heightIn(min = 32.dp).semantics { heading() }, contentAlignment = Alignment.CenterStart) { Text(it, style = MaterialTheme.pokiType.cardTitle) } }
        meta.regulationNote?.let { HonestyNote(it) }
        Column {
            rows.forEachIndexed { i, r ->
                if (i > 0) PixelDivider()
                LadderRow(r) { onOpenPokemon(r.id) }
            }
        }
    }
}

@Composable
private fun LadderRow(r: UsageRow, open: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = open)
            .clearAndSetSemantics { contentDescription = r.spoken; role = Role.Button; onClick(null) { open(); true } },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), 40.dp, contentDescription = null)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(breakAfterHyphen(r.name), Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { r.species.types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
        }
        when (val v = ladderValue(r)) {
            is LadderValue.Rank -> Text("#${v.rank}", style = t.numberDense)
            is LadderValue.Places -> TrendWord(v.mover.kind, v.mover.delta, places = true)
            is LadderValue.Usage -> Column(horizontalAlignment = Alignment.End) {
                Text(v.percent, style = t.numberDense)
                v.mover?.let { TrendWord(it.kind, it.delta) }
            }
        }
    }
}

/** The newest tournament's winning team: its name (opens it), place and record, the six sprites and a copy button. */
@Composable
fun WinnerCard(
    t: Tournament, team: TourTeam, data: GameData, copying: Boolean, onOpenTournament: (String) -> Unit, onCopy: (Tournament, TourTeam) -> Unit, modifier: Modifier = Modifier,
) = PixelCard(modifier) {
    val tp = MaterialTheme.pokiType
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open tournament") { onOpenTournament(t.id) }.realName(t.name),
        contentAlignment = Alignment.CenterStart,
    ) { Text(t.name, style = tp.cardTitle) }
    Row(Modifier.heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ordinal(team.placing), style = tp.body, fontWeight = FontWeight.SemiBold)
        Text(recordText(team), style = tp.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Less the copy button's 48dp and the 8dp before it, so the six stay on one row.
        val sprite = winnerSpriteDp(maxWidth.value - 48f - 8f).dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clearAndSetSemantics { contentDescription = teamSpoken(team, data) }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                teamSpecies(team, data).take(TEAM_SIZE).forEach { (s, _) -> SpriteSlot(s.spriteId, s.types.first(), sprite, contentDescription = null) }
            }
            PixelIconButton(PixelIcons.copy, copySpoken(t, team), { onCopy(t, team) }, enabled = !copying, boxed = false)
        }
    }
}

/** This season so far; the whole card opens Season goals. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeasonCard(season: SeasonNow, onOpen: () -> Unit, modifier: Modifier = Modifier) = PixelCard(modifier, onClick = onOpen) {
    val t = MaterialTheme.pokiType
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(season.name, style = t.cardTitle)
            Text(headerText(season.record), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        season.goal?.let { g ->
            val (label, value) = seasonGoalParts(g.text)
            // One node that reads the whole goal; the value sits at the end and wraps under the label when it is long.
            Column(Modifier.clearAndSetSemantics { contentDescription = g.text }, verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = t.body)
                    if (value.isNotEmpty()) Text(value, style = t.numberDense)
                }
                PixelProgressBar(g.fraction)
            }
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
 * The Pokémon opened last, in the open search: a row of sprites with names (start-aligned, wrapping only at spaces and after
 * hyphens, never truncated). The row shows whole tiles only: equal tiles fill the width and a fling snaps to a tile.
 */
@Composable
fun RecentPokemon(list: List<Species>, onOpenPokemon: (String) -> Unit, pad: Dp) {
    if (list.isEmpty()) return
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first; 14sp medium body is the floor. One style for the whole list, so names look alike.
    val styles = remember(t) { listOf(t.bodyLarge.copy(fontWeight = FontWeight.Medium), t.body.copy(fontWeight = FontWeight.Medium)) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Recent Pokémon", Modifier.padding(horizontal = pad).semantics { heading() }, style = t.cardTitle)
        val (styleIndex, widthPx) = remember(list, styles, density, measurer) {
            val widest = shelfWidest(list.map { s -> styles.map { st -> nameWords(displayName(s)).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } } })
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
                        Text(breakAfterHyphen(displayName(s)), Modifier.realName(displayName(s)), style = styles[styleIndex], textAlign = TextAlign.Start)
                    }
                }
            }
        }
    }
}
