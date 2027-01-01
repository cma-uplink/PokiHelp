package app.pokihelp.feature.home

import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.core.data.TeamSlot
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import app.pokihelp.feature.regulation.RegulationNews
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.BoxedRow
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.DeltaText
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.PageDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.RankMove
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.designsystem.components.ToolTileSmall
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotState
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.recordSpoken
import app.pokihelp.feature.meta.teamSpecies
import app.pokihelp.feature.meta.teamSpoken
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.ranked.headerText
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.brainui.countingGrade
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.Routes
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal fun UpdateState.shownRelease(): AppRelease? = (this as? UpdateState.Available)?.release

/**
 * A newer OneO: "What's new" opens its notes, "Update now" the update dialog, which downloads, checks and installs it inside the
 * app. Both plain: the dialog holds the gold button. [wide]: everything on one line (a tablet's pane).
 */
@Composable
fun UpdateCard(update: UpdateState, onDismiss: () -> Unit, onOpenUpdate: () -> Unit, onWhatsNew: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    val release = update.shownRelease() ?: return
    val title = "${AppIdentity.APP_NAME} ${release.versionName} is available"
    val buttons: @Composable RowScope.(Modifier) -> Unit = { m ->
        PixelButton("What’s new", onWhatsNew, m, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
        PixelButton("Update now", onOpenUpdate, m, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Update ${AppIdentity.APP_NAME} now")
    }
    val name: @Composable RowScope.() -> Unit = { Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    // The buttons' 48dp targets reach 4dp past their 40dp tiles, so the padding round them is 4 less than the design's.
    if (wide) PixelCard(modifier, contentPadding = PaddingValues(start = 12.dp, top = 3.dp, bottom = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            name(); buttons(Modifier)
            PixelIconButton(Glyphs.clear.icon, "Dismiss", onDismiss, boxed = false)
        }
    } else PixelCard(modifier, contentPadding = PaddingValues(start = 12.dp, bottom = 8.dp), contentGap = 0.dp) {
        Row(Modifier.padding(top = 4.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { name(); PixelIconButton(Glyphs.clear.icon, "Dismiss", onDismiss, Modifier.drawnHeight(40.dp), boxed = false) }
        Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
    }
}

/** A regulation that just started: what changed and whether the teams are still allowed. A tap opens the Regulation page. */
@Composable
fun RegulationCard(news: RegulationNews, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) =
    PixelCard(modifier, contentPadding = PaddingValues(start = 12.dp), contentGap = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open Regulation", onClick = onOpen).semantics(mergeDescendants = true) {}.padding(vertical = 8.dp)) {
                Text(news.title, style = MaterialTheme.pokiType.cardTitle)
                Text(news.text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixelIconButton(Glyphs.clear.icon, "Dismiss", onDismiss, boxed = false)
        }
    }

/** Under the update button in Settings. */
const val UPDATE_HOW_TO = "It downloads here, then ${AppIdentity.APP_NAME} restarts on the new version. Your teams stay."

/** The grade tile: the letter fills it (A5), the score sits beside it. */
private val GRADE_TILE = GradeSize.Large.side
private val LINE = 48.dp

/** What TalkBack reads for a team's card: "Team 2 of 4: Rain. Grade B, 68 of 100. Pelipper, ... Weak to Rock: 3 of 6." */
fun teamCardSpoken(team: HomeTeam, at: Int, of: Int, glance: TeamGlance?): String = listOfNotNull(
    if (of > 1) "Team ${at + 1} of $of: ${team.item.name}" else team.item.name,
    glance?.grade?.spoken?.takeIf { !isEmptyTeam(team) },
    team.item.members.filter { it.spriteId != null }.joinToString { it.name }.ifEmpty { NO_POKEMON_YET },
).plus(glance?.takeIf { !isEmptyTeam(team) }?.let { g -> g.attention.map { it.text }.ifEmpty { listOf(g.fine) } }.orEmpty()).joinToString(". ") + "."

/** Under the name: a full team's grade and score ("Grade A · 82 of 100"), else how much of the team is there. */
fun teamSubline(team: HomeTeam, glance: TeamGlance?): String {
    val filled = team.item.members.count { it.spriteId != null }
    return glance?.grade?.takeIf { filled == TEAM_SIZE }?.headline ?: if (filled == 0) NO_POKEMON_YET else "$filled of $TEAM_SIZE Pokémon"
}

private const val NO_POKEMON_YET = "No Pokémon yet"
internal const val BUILD_THIS_TEAM = "Build this team"
private const val OPEN_TEAM = "Open team"

/** A team with a name and nothing else. */
internal fun isEmptyTeam(team: HomeTeam): Boolean = team.item.members.all { it.spriteId == null }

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
fun TeamPager(teams: List<HomeTeam>, glances: Map<HomeTeam, TeamGlance>, data: GameData, onOpen: (String) -> Unit, pad: Dp, mascot: HomeMascot? = null) {
    val shown = teams.take(MAX_HOME_TEAMS)
    val rest = teams.drop(MAX_HOME_TEAMS)
    val count = shown.size + if (rest.isEmpty()) 0 else 1
    val pager = rememberPagerState { count }
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    fun go(page: Int) = scope.launch { if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    val fling = if (reduced) PagerDefaults.flingBehavior(pager, snapAnimationSpec = snap()) else PagerDefaults.flingBehavior(pager)
    // The pager alone is as tall as the tallest page it lays out, which left a gap under shorter cards. Each page reports its
    // own height and the pager is cut to the one shown, blending the two mid swipe.
    val heights = remember { mutableStateMapOf<Int, Int>() }
    HorizontalPager(
        pager,
        (if (reduced) Modifier else Modifier.animateContentSize(tween(PokiMotion.reducedCrossfadeMs * 2))).clipToBounds().layout { m, c ->
            val p = m.measure(c)
            val h = teamPagerHeight(heights, pager.currentPage, pager.currentPageOffsetFraction, p.height).coerceAtLeast(c.minHeight)
            layout(p.width, h) { p.placeRelative(0, 0) }
        },
        contentPadding = PaddingValues(horizontal = pad), verticalAlignment = Alignment.Top, pageSpacing = maxOf(pad, Spacing.md), flingBehavior = fling,
        key = { i -> shown.getOrNull(i)?.id ?: "all" },
    ) { i ->
        val dots: @Composable () -> Unit = { if (count > 1) PageDots(count, i, { go((i + 1) % count) }) }
        val paging = listOfNotNull(
            CustomAccessibilityAction("Next team") { go(i + 1); true }.takeIf { i + 1 < count },
            CustomAccessibilityAction("Previous team") { go(i - 1); true }.takeIf { i > 0 },
        )
        val team = shown.getOrNull(i)
        Box(Modifier.onSizeChanged { heights[i] = it.height }) {
            if (team == null) AllTeamsCard(rest, teams.size, paging, onOpen, dots)
            // The mascot docks on the first card only, so a swipe never shows two of it.
            else YourTeamCard(team, glances[team], teamCardSpoken(team, i, count, glances[team]), paging, onOpen, dots, mascot.takeIf { i == 0 }, megaTypes)
        }
    }
}

/** The widest gap between a team's sprites: past it (a tablet's pane) they stand together at the start. */
private val SPRITE_GAP_MAX = 30.dp
private val SPRITE_GAP_WIDE = 16.dp

/** One of six team sprites in a row [rowDp] wide, the last one's 4dp item badge inside it: the 40dp list size, less where the item badges would touch the next sprite. */
internal fun teamSpriteDp(rowDp: Float): Float = min(40f, floor((rowDp - 4f - 5 * 5f) / 6))

/** The gap between the six: they reach across the card, or stand 16dp apart where that would tear them apart. */
internal fun teamSpriteGapDp(rowDp: Float, sprite: Float): Float =
    ((rowDp - 4f - 6 * sprite) / 5).let { if (it > SPRITE_GAP_MAX.value) SPRITE_GAP_WIDE.value else it.coerceAtLeast(0f) }

/** Home's mascot, docked in the first team card's corner (A8): what it shows, its state, and the spot's "shown" report. */
class HomeMascot(val cue: MascotCue, val state: MascotState, val onShown: (MascotCue) -> Unit)

/** What a sprite on the team card carries: the held item, and the "!" of a member weak to the team's weak spot. */
private class SpriteMarks(val itemId: String?, val itemTypes: List<String>?, val watch: Boolean, val own: TeamSlot?)

/** Home's one raised card: the middle container fill and the ink edge, 12dp of padding. */
@Composable
private fun KeyCard(modifier: Modifier = Modifier, gap: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) =
    PixelCard(modifier, kind = CardKind.Hero, contentPadding = PaddingValues(12.dp), contentGap = gap, content = content)

/**
 * The parts of a page: the header (tile, name and [sub]) that opens the team, with [mascot] docked at its end and its bubble over
 * the sprites for a moment, the sprites, then [lines], and [button] with the page [dots] at the row's end.
 */
@Composable
private fun TeamPage(
    spoken: String, openLabel: String, paging: List<CustomAccessibilityAction>, onOpen: () -> Unit, tile: @Composable () -> Unit, name: String, sub: String,
    members: List<TeamMember>, dots: @Composable () -> Unit, lines: @Composable ColumnScope.() -> Unit, marks: (Int) -> SpriteMarks? = { null },
    mascot: HomeMascot? = null, button: @Composable RowScope.() -> Unit,
) = KeyCard {
    val t = MaterialTheme.pokiType
    // The header is the card's one TalkBack button; the sprites under it open the team too, by touch only, so it isn't read twice.
    val header: @Composable RowScope.() -> Unit = {
        Row(
            Modifier.weight(1f).heightIn(min = GRADE_TILE).pixelClickable(role = Role.Button, onClick = onOpen)
                .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick(openLabel) { onOpen(); true }; customActions = paging },
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            tile()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Only the user's own name may end early, after two lines.
                Text(breakAfterHyphen(name), style = t.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (mascot != null) MascotRow(
        mascot.cue, mascot.state, Modifier.fillMaxWidth().zIndex(1f), verticalAlignment = Alignment.Top, onSpotShown = mascot.onShown, bubbleOver = true, content = header,
    )
    else Row(Modifier.fillMaxWidth(), content = header)
    // Six empty places say nothing the line above does not.
    // A tap shortcut for sighted users only: cleared first, so TalkBack meets no unlabelled stop here ("Open team" below says it).
    if (members.any { it.spriteId != null }) BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }.pixelClickable(onClick = onOpen).padding(top = 12.dp, bottom = 4.dp)) {
        val slot = teamSpriteDp(maxWidth.value)
        Row(horizontalArrangement = Arrangement.spacedBy(teamSpriteGapDp(maxWidth.value, slot).dp)) {
            members.take(TEAM_SIZE).forEachIndexed { i, m ->
                val mark = marks(i)
                SpriteSlot(
                    m.spriteId, m.primaryType, slot.dp, shiny = m.shiny, contentDescription = null,
                    itemId = mark?.itemId, itemMegaTypes = mark?.itemTypes, watch = mark?.watch == true, ownSet = mark?.own,
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth(), content = lines)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        button()
        dots() // its own 48dp target at the end of the button row
    }
}

/** A whole-width 48dp button: the watch mark when [watch], text, chevron. A long team name may end after two lines; what the app writes is shorter. */
@Composable
private fun LinkLine(text: String, onClick: () -> Unit, watch: Boolean = false) = Row(
    Modifier.fillMaxWidth().heightIn(min = LINE).pixelClickable(role = Role.Button, onClick = onClick), verticalAlignment = Alignment.CenterVertically,
) {
    if (watch) PixelGlyph(Glyphs.watch, modifier = Modifier.padding(end = 12.dp), height = 11.dp, tint = statusInk(StatusTone.WARN))
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    PixelGlyph(Glyphs.chevronRight, modifier = Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One team's page: grade, sprites, what needs a look, and Open team, the one gold action; an empty team says so once and offers to be built. Where its threats come from is in Home's credit footer. */
@Composable
private fun YourTeamCard(
    team: HomeTeam, glance: TeamGlance?, spoken: String, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, dots: @Composable () -> Unit,
    mascot: HomeMascot?, megaTypes: Map<String, List<String>>,
) {
    val empty = isEmptyTeam(team)
    val grade = countingGrade(glance?.grade) // the score beside the tile counts up (item 12)
    TeamPage(
        spoken, OPEN_TEAM, paging, { onOpen(Routes.team(team.id)) },
        tile = { if (empty) Box(Modifier.size(GRADE_TILE), contentAlignment = Alignment.Center) { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) } else if (glance == null) SkeletonBlock(Modifier.size(GRADE_TILE)) else glance.grade?.let { GradeTile(it.square, it.tone, GradeSize.Large) } },
        name = team.item.name, sub = teamSubline(team, glance?.copy(grade = grade)), members = team.item.members, dots = dots,
        marks = { i -> SpriteMarks(team.slots.getOrNull(i)?.item, team.slots.getOrNull(i)?.item?.let(megaTypes::get), glance != null && i in glance.weakSlots, team.slots.getOrNull(i)) },
        mascot = mascot,
        lines = {
            when {
                empty -> {}
                glance == null -> repeat(MAX_ATTENTION) { i ->
                    if (i > 0) PixelDivider()
                    Box(Modifier.heightIn(min = LINE), contentAlignment = Alignment.CenterStart) { SkeletonBlock(Modifier.size(if (i == 0) 180.dp else 150.dp, 12.dp), RectangleShape) }
                }
                glance.attention.isEmpty() -> Row(Modifier.heightIn(min = LINE), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    PixelGlyph(Glyphs.check, tint = statusInk(StatusTone.GOOD))
                    Text(glance.fine, style = MaterialTheme.pokiType.body)
                }
                else -> glance.attention.forEachIndexed { i, a ->
                    if (i > 0) PixelDivider()
                    LinkLine(a.text, { onOpen(a.route) }, watch = true)
                }
            }
        },
    ) {
        PixelButton(
            if (empty) BUILD_THIS_TEAM else OPEN_TEAM, { onOpen(Routes.team(team.id)) }, Modifier.weight(1f), shorter = listOf(if (empty) "Build" else "Open"),
            spokenText = "${if (empty) "Build" else "Open"} ${team.item.name}",
        )
    }
}

/** The page after the last team shown: the first Pokémon of the next ones, two of them by name, and the whole list. */
@Composable
private fun AllTeamsCard(rest: List<HomeTeam>, total: Int, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, dots: @Composable () -> Unit) = TeamPage(
    "All teams, $total saved.", "Open all teams", paging, { onOpen(Routes.TEAMS) },
    tile = { Box(Modifier.size(GRADE_TILE), contentAlignment = Alignment.Center) { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) } },
    name = "All teams", sub = "$total saved", dots = dots,
    members = rest.mapNotNull { t -> t.item.members.firstOrNull { it.spriteId != null } },
    lines = {
        rest.take(MAX_ATTENTION).forEachIndexed { i, t ->
            if (i > 0) PixelDivider()
            LinkLine(t.item.name, { onOpen(Routes.team(t.id)) })
        }
    },
) { PixelButton("All teams", { onOpen(Routes.TEAMS) }, Modifier.weight(1f)) }

/** No team yet: what one gives you, and the three ways to get it. */
@Composable
fun FirstTeamCard(onNew: () -> Unit, onPaste: () -> Unit, onBuild: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) = KeyCard(modifier, gap = 12.dp) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        if (!LocalProMode.current) BittoImage(BittoPose.NoTeams, Dense.emptyArt)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Start with a team", Modifier.semantics { heading() }, style = t.title)
            Text("See its grade, weak spots and what to fix.", style = t.body.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    PixelButton("New team", onNew, Modifier.fillMaxWidth(), icon = appIconVector(IconMeaning.Add), enabled = enabled)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton("Paste", onPaste, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, spokenText = "Paste team")
        PixelButton("Build a team", onBuild, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.BestSix))
    }
}

/** The teams could not be read: one line in the team card's place, and the way to read them again. The rest of Home works on. */
@Composable
fun TeamsErrorCard(onRetry: () -> Unit, modifier: Modifier = Modifier) = PixelCard(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(Glyphs.problem, tint = statusInk(StatusTone.BAD))
        Text("Teams could not load", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        PixelButton("Try again", onRetry, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Try to load your teams again")
    }
}

/** The team card and the row under it while the teams are read: the same boxes and heights, so nothing jumps. */
@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) = Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Loading" }, verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
    @Composable fun bar(w: Dp, h: Dp) = SkeletonBlock(Modifier.size(w, h), RectangleShape)
    KeyCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(Modifier.size(GRADE_TILE))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { bar(128.dp, 16.dp); bar(96.dp, 12.dp) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            val slot = teamSpriteDp(maxWidth.value)
            Row(horizontalArrangement = Arrangement.spacedBy(teamSpriteGapDp(maxWidth.value, slot).dp)) { repeat(TEAM_SIZE) { SkeletonBlock(Modifier.size(slot.dp), PixelShapes.c2) } }
        }
        bar(180.dp, 12.dp)
        Spacer(Modifier.height(20.dp))
        bar(150.dp, 12.dp)
        Spacer(Modifier.height(20.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(LINE))
    }
    SkeletonBlock(Modifier.fillMaxWidth().height(LINE))
}

/**
 * Under the team: the daily quiz, and at most one line about the first team ([riser]). Each row opens its page. While [quiz] is not
 * read yet the row keeps its place without saying where the quiz is at.
 */
@Composable
fun TodayCard(quiz: QuizNow?, riser: RiserNow?, onOpen: (String) -> Unit, modifier: Modifier = Modifier) = PixelCard(modifier.fillMaxWidth(), kind = CardKind.Tappable, contentPadding = PaddingValues(0.dp), contentGap = 0.dp) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val caption = quiz?.let(::quizCaption).orEmpty()
    val action = quiz?.let(::quizAction).orEmpty()
    TodayRow("Daily quiz", caption, listOf("Daily quiz", caption, action).filter { it.isNotEmpty() }.joinToString(". "), { onOpen(Routes.drills()) }, Modifier, { AppIcon(IconMeaning.Train, null, size = AppIconSize.section) }) {
        Text(action, style = t.label, color = soft, maxLines = 1, softWrap = false)
    }
    riser?.let { r ->
        PixelDivider()
        TodayRow(r.title, r.caption, "${r.title}. ${r.caption}", { onOpen(Routes.team(r.team.id, TeamTab.THREATS)) }, Modifier.peekOnRow(r.species.spriteId), { SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.inline, contentDescription = null) }) {}
    }
}

/** One button of [TodayCard]: a picture, the words over a caption, what [end] adds and the arrow. */
@Composable
private fun TodayRow(title: String, caption: String, spoken: String, open: () -> Unit, modifier: Modifier, picture: @Composable () -> Unit, end: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = open).then(modifier)
        .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick(null) { open(); true } }.padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    Box(Modifier.width(Sprites.inline), contentAlignment = Alignment.Center) { picture() }
    Column(Modifier.weight(1f)) {
        Text(title, style = t.body, fontWeight = FontWeight.Medium)
        Text(caption, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    end()
    PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Pick up where you left off: the longest wording that fits two lines. */
@Composable
fun PickUpRow(pick: PickUp, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val body = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = with(LocalDensity.current) { (maxWidth - 72.dp).roundToPx() } // the box's padding, icon, chevron and gaps
        val text = remember(pick, body, room, measurer) {
            pick.wordings.firstOrNull { measurer.measure(it, body, constraints = Constraints(maxWidth = room.coerceAtLeast(0))).lineCount <= 2 } ?: pick.wordings.last()
        }
        BoxedRow(
            text, { onOpen(pick.route) }, Modifier.semantics { contentDescription = (if (pick.kind == PickUpKind.CALC) "Last calc: " else "") + pick.wordings.first() },
        ) {
            when (pick.kind) {
                PickUpKind.BATTLE -> AppIcon(IconMeaning.Tracker, null, size = AppIconSize.section)
                PickUpKind.CALC -> Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) { PixelIcon(PixelIcons.calc, null, size = Dense.glyph) }
                PickUpKind.POKEMON -> pick.species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, contentDescription = null) }
            }
        }
    }
}

/** One Tools tile; [label] is short and whole, [spoken] is what TalkBack reads. */
class HomeTool(val label: String, val spoken: String, val icon: IconMeaning, val route: String)

/** Home's tiles, in order, all shown. Calc is in the nav bar, and the Tools header's "All tools" opens the hub that lists everything. */
val HOME_TOOLS: List<HomeTool> = listOf(
    HomeTool("Stat tiers", "Stat tiers", IconMeaning.StatTiers, Routes.SPEED),
    HomeTool("Type chart", "Type chart", IconMeaning.TypeChart, Routes.TYPE_CHART),
    HomeTool("Counters", "Counters", IconMeaning.Counters, Routes.counters()),
    HomeTool("Tracker", "Battle tracker", IconMeaning.Tracker, Routes.tracker()),
)

/** Gap between tiles. */
internal const val TOOL_GAP_DP = 8f
/** A tile's padding on each side of its label; the 18dp icon above is narrower than every label. */
internal const val TOOL_PAD_DP = 4f

/** A tile's width for a label [labelDp] wide. */
internal fun toolTileDp(labelDp: Float): Float = labelDp + 2 * TOOL_PAD_DP

/**
 * Columns of the equal Tools grid (B2) in a row [rowDp] wide: [labelDps].size when every label fits its equal share whole on one
 * line, else half as many (two rows), else one.
 */
internal fun homeToolColumns(labelDps: List<Float>, rowDp: Float): Int {
    val widest = toolTileDp(labelDps.maxOrNull() ?: 0f)
    fun fits(cols: Int) = cols >= 1 && widest <= (rowDp - TOOL_GAP_DP * (cols - 1)) / cols
    val all = labelDps.size.coerceAtLeast(1)
    return listOf(all, (all + 1) / 2).firstOrNull(::fits) ?: 1
}

/**
 * Tools: a header whose "All tools" opens the hub, then an equal grid of tiles: one row of four with the icon over the label, or, when
 * a label would not fit a quarter of the row ([homeToolColumns]), rows of two with the icon beside it.
 */
@Composable
fun HomeTools(onOpen: (String) -> Unit, modifier: Modifier = Modifier, tools: List<HomeTool> = HOME_TOOLS) = Column(modifier.fillMaxWidth()) {
    LinkHeader("Tools", "Open all tools", { onOpen(Routes.PRO) }, Modifier.tourSpot(TourSpot.AllTools), caption = "All tools")
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.pokiType.label
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val cols = remember(tools, label, density, measurer, maxWidth) {
            homeToolColumns(tools.map { with(density) { measurer.measure(it.label, label, softWrap = false, maxLines = 1).size.width.toDp().value } }, maxWidth.value)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TOOL_GAP_DP.dp)) {
            tools.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(TOOL_GAP_DP.dp)) {
                    row.forEach { ToolTileSmall(it.icon, it.label, it.spoken, { onOpen(it.route) }, Modifier.weight(1f), beside = cols < tools.size) }
                }
            }
        }
    }
}

/** A section's heading that also opens its screen: a 24dp line in a 48dp target that reaches up into the space above it. [caption] sits before the chevron. */
@Composable
fun LinkHeader(text: String, openLabel: String, onOpen: () -> Unit, modifier: Modifier = Modifier, caption: String? = null, spoken: String? = null) = SectionLabel(
    text,
    modifier.reachUp(20.dp).pixelClickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
        .then(if (spoken != null) Modifier.semantics { stateDescription = spoken } else Modifier).padding(top = 20.dp),
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    if (caption != null) Text(caption, style = MaterialTheme.pokiType.label, color = soft, maxLines = 1, softWrap = false)
    PixelGlyph(Glyphs.chevronRight, tint = soft)
}

/** The content is [by] higher than the room it takes: its top reaches into the empty space above. */
private fun Modifier.reachUp(by: Dp): Modifier = layout { m, k ->
    val p = m.measure(k)
    val up = by.roundToPx()
    layout(p.width, (p.height - up).coerceAtLeast(0)) { p.placeRelative(0, -up) }
}

/**
 * The ladder's top three, or its three biggest movers: rank, sprite, name and types, then the share with its change (Smogon) or the
 * places moved (the live ladder, which has no shares).
 */
@Composable
fun LadderRows(meta: MetaNow, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows = meta.rows.take(3)
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, r ->
            if (i > 0) PixelDivider()
            LadderRow(r) { onOpenPokemon(r.id) }
        }
    }
}

@Composable
private fun LadderRow(r: UsageRow, open: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(role = Role.Button, onClick = open).peekOnRow(r.species.spriteId)
            .clearAndSetSemantics { contentDescription = r.spoken; role = Role.Button; onClick(null) { open(); true } }.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${r.mon.rank}", Modifier.widthIn(min = 20.dp), style = t.label, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(breakAfterHyphen(r.name), Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            r.species.types.forEach { TypeIcon(it) }
        }
        when (val v = ladderValue(r)) {
            is LadderValue.Rank -> {} // the rank leads the row
            is LadderValue.Places -> MoveCaption(v.mover, places = true)
            is LadderValue.Usage -> Column(horizontalAlignment = Alignment.End) {
                Text(v.percent, style = t.numberDense, maxLines = 1)
                v.mover?.let { MoveCaption(it, places = false) }
            }
        }
    }
}

/** What moved: "▲ +6.8" share points, or "▲ 4" places; "New" for a Pokémon that was not there before. */
@Composable
private fun MoveCaption(m: MoverRow, places: Boolean) = when {
    m.kind == Mover.NEW -> ChangeNumber("New", null)
    places -> RankMove(m.delta.roundToInt())
    else -> DeltaText(m.delta * 100)
}

/** Over the winner's team: "Champions Cup · 1st". */
internal fun winnerTitle(t: Tournament, team: TourTeam): String = "${t.name} · ${ordinal(team.placing)}"

/**
 * The newest tournament's winning team: its name and date over the six sprites; the block opens the tournament, which has the record
 * and "Copy team".
 */
@Composable
fun WinnerCard(t: Tournament, team: TourTeam, data: GameData, onOpenTournament: (String) -> Unit, modifier: Modifier = Modifier) {
    val spoken = listOf(winnerTitle(t, team), recordSpoken(team), dateText(t.date), teamSpoken(team, data)).joinToString(". ")
    Column(
        modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClick = { onOpenTournament(t.id) })
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick("Open tournament") { onOpenTournament(t.id); true } }.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(winnerTitle(t, team), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(dateText(t.date), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            teamSpecies(team, data).take(TEAM_SIZE).forEach { (s, _) -> SpriteSlot(s.spriteId, s.types.first(), Sprites.inline, contentDescription = null) }
        }
    }
}

/**
 * Home's credit footer, the last thing on the page: each source of what it shows, once ([homeCredits]). The live credit is the
 * link to their site; Smogon's line leads with the regulation warning when its usage is not [selectedRegulation]'s.
 */
@Composable
fun HomeCreditFooter(credits: List<HomeCredit>, selectedRegulation: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    credits.forEach { c ->
        when (c) {
            is HomeCredit.Live -> SourceLine(BATTLE_DATA_NAME, sourceLabel(live = true, updated = c.updated), BATTLE_DATA_SITE)
            is HomeCredit.Usage -> SourceLine(c.label, c.source, c.url, dataRegulation = c.dataRegulation, selectedRegulation = selectedRegulation)
            HomeCredit.Sample -> SampleTag(label = SAMPLE_LABEL)
            is HomeCredit.Tournaments -> SourceLine(c.label, c.source, c.url)
        }
    }
}

/** My season: the heading and what is under it are one button that opens Season goals. */
@Composable
fun SeasonSection(season: SeasonNow, onOpen: () -> Unit, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClick = onOpen)
        .clearAndSetSemantics { contentDescription = seasonSpoken(season); role = Role.Button; onClick("Open Season goals") { onOpen(); true } },
) {
    SectionLabel("My season") { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    SeasonBlock(season)
}

/** "My season. Season Dec 2026, 20 matches · 12-8 · 60.0%. Wins 12 of 30" */
internal fun seasonSpoken(s: SeasonNow): String =
    listOfNotNull("My season", "${s.name}, ${headerText(s.record)}", s.goal?.text).joinToString(". ")

/** This season so far: its name and record on one line (two when they do not fit), then the goal closest to done with its bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeasonBlock(season: SeasonNow, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(season.name, Modifier.padding(end = 8.dp), style = t.cardTitle)
            Text(headerText(season.record), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        season.goal?.let { g ->
            TextThenBar { Text(g.text, style = t.body); PixelProgressBar(g.fraction, Modifier.clearAndSetSemantics {}) }
        }
    }
}

/** A text and the bar that takes the rest of its line; the text wraps before the bar gets shorter than 80dp. */
@Composable
private fun TextThenBar(content: @Composable () -> Unit) = Layout(content, Modifier.fillMaxWidth()) { m, k ->
    val gap = 12.dp.roundToPx()
    val text = m[0].measure(Constraints(maxWidth = (k.maxWidth - gap - 80.dp.roundToPx()).coerceAtLeast(0)))
    val bar = m[1].measure(Constraints.fixedWidth((k.maxWidth - text.width - gap).coerceAtLeast(0)))
    val h = maxOf(text.height, bar.height)
    layout(k.maxWidth, h) { text.placeRelative(0, (h - text.height) / 2); bar.placeRelative(text.width + gap, (h - bar.height) / 2) }
}
