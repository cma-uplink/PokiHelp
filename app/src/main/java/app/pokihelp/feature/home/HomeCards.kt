package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.AppIdentity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LocalContentColor
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.meta.copySpoken
import app.pokihelp.feature.meta.recordText
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.teamSpecies
import app.pokihelp.feature.meta.teamSpoken
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.core.designsystem.Sprites
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.data.update.whatsNew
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
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.designsystem.components.StatusGlyphs
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.feature.ranked.headerText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.countingGrade
import app.pokihelp.feature.teams.brainui.gradeScore
import app.pokihelp.core.designsystem.AppFont
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotState
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.unit.sp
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

/** The card's notes as the dialog reads them ([whatsNew]): no headings or markdown, one "• " line per item. Empty when there is nothing to show. */
internal fun updateCardNotes(notes: String): String = whatsNew(notes).joinToString("\n") { "• $it" }

/** A newer Wardeko: "Update now" opens the update dialog, which downloads, checks and installs it inside the app. */
@Composable
fun UpdateCard(update: UpdateState, onDismiss: () -> Unit, onOpenUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val release = update.shownRelease() ?: return
    var expanded by remember { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    // A flat neutral card, not gold: gold stays with Home's one main action.
    PixelCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppIcon(IconMeaning.App, null, size = AppIconSize.header)
            Text("${AppIdentity.APP_NAME} ${release.versionName} is available", Modifier.weight(1f), style = t.cardTitle)
            PixelIconButton(PixelIcons.cross, "Dismiss", onDismiss, boxed = false)
        }
        val notes = remember(release.notes) { updateCardNotes(release.notes) }
        if (notes.isNotEmpty()) {
            Text(notes, style = t.body, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
            PixelButton(if (expanded) "Show less" else "What's new", { expanded = !expanded }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
        }
        // Neutral too: the dialog it opens holds the gold button.
        PixelButton("Update now", onOpenUpdate, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Update ${AppIdentity.APP_NAME} now")
        Text(UPDATE_HOW_TO, style = t.body)
    }
}

/** Under the update button, on Home and in Settings. */
const val UPDATE_HOW_TO = "It downloads here, then ${AppIdentity.APP_NAME} restarts on the new version. Your teams stay."

/** The grade tile: the letter fills it (A5), the score sits beside it. */
private val GRADE_TILE = 64.dp
/** The letter's size inside [GRADE_TILE], in dp so a large font setting never pushes it out of the tile. */
private val GRADE_LETTER = 44.dp
private val LINE = 48.dp

/** What TalkBack reads for a team's card: "Team 2 of 4: Rain. Grade B, 68 of 100. Pelipper, ... Weak to Rock: 3 of 6." */
fun teamCardSpoken(team: HomeTeam, at: Int, of: Int, glance: TeamGlance?): String = listOfNotNull(
    if (of > 1) "Team ${at + 1} of $of: ${team.item.name}" else team.item.name,
    glance?.grade?.spoken,
    team.item.members.filter { it.spriteId != null }.joinToString { it.name }.ifEmpty { null },
).plus(glance?.let { g -> g.attention.map { it.text }.ifEmpty { listOf(g.fine) } }.orEmpty()).joinToString(". ") + "."

/** The score beside the tile ("91" then a muted "/100"): a full team's graded score; null shows [teamSubline] instead. */
fun homeScore(view: GradeView, team: HomeTeam): Int? =
    if (team.item.members.count { it.spriteId != null } == TEAM_SIZE && view.tone != StatusTone.NEUTRAL) gradeScore(view) else null

/** Under the name when there is no score to show beside the tile: the grade's words, or how much of the team is there. */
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
fun TeamPager(teams: List<HomeTeam>, glances: Map<HomeTeam, TeamGlance>, onOpen: (String) -> Unit, pad: Dp, mascot: HomeMascot? = null) {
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
            // The mascot docks on the first card only, so a swipe never shows two of it.
            else YourTeamCard(team, glances[team], teamCardSpoken(team, i, count, glances[team]), paging, onOpen, count, pips, mascot.takeIf { i == 0 })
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
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show the next team", onClick = onNext)
            .semantics { contentDescription = "Page ${at + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(PIP_GAP, Alignment.End), verticalAlignment = Alignment.CenterVertically,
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

/** Home's mascot, docked in the first team card's corner (A8): what it shows, its state, and the spot's "shown" report. */
class HomeMascot(val cue: MascotCue, val state: MascotState, val onShown: (MascotCue) -> Unit)

/**
 * The parts of a page: the header (tile, name and [sub] or the [score]) that opens the team, with [mascot] docked at its end and
 * its bubble under it, the sprites, then [lines], and [buttons] with the [pages] marks at the row's end.
 */
@Composable
private fun TeamPage(
    spoken: String, openLabel: String, paging: List<CustomAccessibilityAction>, onOpen: () -> Unit, tile: @Composable () -> Unit, name: String, sub: String,
    pages: Int, pips: @Composable () -> Unit, members: List<TeamMember>, band: Color, lines: @Composable ColumnScope.() -> Unit,
    score: Int? = null, mascot: HomeMascot? = null, buttons: @Composable RowScope.() -> Unit,
) = PixelCard(kind = CardKind.Hero, band = band) {
    val t = MaterialTheme.pokiType
    // The header is the card's one TalkBack button; the sprites under it open the team too, by touch only, so it isn't read twice.
    val header: @Composable RowScope.() -> Unit = {
        Row(
            Modifier.weight(1f).heightIn(min = GRADE_TILE).pixelClickable(role = Role.Button, onClick = onOpen)
                .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick(openLabel) { onOpen(); true }; customActions = paging },
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            tile()
            Column(Modifier.weight(1f)) {
                // Only the user's own name may end early, after two lines.
                Text(breakAfterHyphen(name), style = t.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (score != null) ScoreLine(score) else Text(sub, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (mascot != null) MascotRow(mascot.cue, mascot.state, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, onSpotShown = mascot.onShown, content = header)
    else Row(Modifier.fillMaxWidth(), content = header)
    // A tap shortcut for sighted users only: cleared first, so TalkBack meets no unlabelled stop here ("Open team" below says it).
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }.pixelClickable(onClick = onOpen)) {
        val slot = teamSpriteDp(maxWidth.value).dp
        // Six reach both edges of the card.
        Row(Modifier.fillMaxWidth().heightIn(min = slot), horizontalArrangement = if (members.size >= TEAM_SIZE) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp)) {
            members.take(TEAM_SIZE).forEach { SpriteSlot(it.spriteId, it.primaryType, slot, shiny = it.shiny, contentDescription = null) }
        }
    }
    Column(Modifier.fillMaxWidth(), content = lines)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.item), verticalAlignment = Alignment.CenterVertically) {
        buttons()
        if (pages > 1) pips() // its own 48dp target at the end of the button row
    }
}

/** "91 /100": the score in the body face at 24sp, "/100" muted beside it, on one baseline (A5). */
@Composable
private fun ScoreLine(score: Int) {
    val t = MaterialTheme.pokiType
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$score", Modifier.alignByBaseline(), style = t.body.copy(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
        Text("/100", Modifier.alignByBaseline(), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** A whole-width 48dp button: glyph, text, chevron. A long team name may end after two lines; what the app writes is shorter. */
@Composable
private fun LinkLine(text: String, icon: ImageVector?, onClick: () -> Unit, tint: Color = LocalContentColor.current) = Row(
    Modifier.fillMaxWidth().heightIn(min = LINE).pixelClickable(role = Role.Button, onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (icon != null) PixelIcon(icon, null, tint = tint)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One team's page: grade, sprites, what needs a look, and Open team, the one gold action. Where its threats come from is in Home's credit footer. */
@Composable
private fun YourTeamCard(
    team: HomeTeam, glance: TeamGlance?, spoken: String, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, pages: Int, pips: @Composable () -> Unit,
    mascot: HomeMascot?,
) {
    val band = glance?.grade?.let { gradeBandOf(it.tone) }?.let { MaterialTheme.scales.ko.getValue(it).band } ?: noGradeBand()
    val grade = countingGrade(glance?.grade) // the score beside the tile counts up (item 12)
    TeamPage(
        spoken, "Open team", paging, { onOpen(Routes.team(team.id)) },
        tile = { if (glance == null) SkeletonBlock(Modifier.size(GRADE_TILE)) else glance.grade?.let { GradeTile(it) } },
        name = team.item.name, sub = teamSubline(team, glance?.copy(grade = grade)), pages = pages, pips = pips, members = team.item.members, band = band,
        score = grade?.let { homeScore(it, team) }, mascot = mascot,
        lines = {
            when {
                glance == null -> repeat(MAX_ATTENTION) { i ->
                    Box(Modifier.heightIn(min = LINE), contentAlignment = Alignment.CenterStart) { SkeletonBlock(Modifier.fillMaxWidth(if (i == 0) 0.7f else 0.5f).height(14.dp), PixelShapes.c2) }
                }
                glance.attention.isEmpty() -> Row(Modifier.heightIn(min = LINE), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.GOOD)
                    Text(glance.fine, style = MaterialTheme.pokiType.body)
                }
                else -> glance.attention.forEachIndexed { i, a ->
                    if (i > 0) PixelDivider()
                    LinkLine(a.text, StatusGlyphs.watch, { onOpen(a.route) }, MaterialTheme.pokiColors.warning) // wave 3 item 7: amber "!", not the gold triangle
                }
            }
        },
    ) {
        PixelButton("Open team", { onOpen(Routes.team(team.id)) }, Modifier.weight(1f), shorter = listOf("Open"), spokenText = "Open ${team.item.name}")
    }
}

/** The page after the last team shown: the first Pokémon of the next ones, two of them by name, and the whole list. */
@Composable
private fun AllTeamsCard(rest: List<HomeTeam>, total: Int, paging: List<CustomAccessibilityAction>, onOpen: (String) -> Unit, pages: Int, pips: @Composable () -> Unit) = TeamPage(
    "All teams, $total saved.", "Open all teams", paging, { onOpen(Routes.TEAMS) },
    tile = { Box(Modifier.size(GRADE_TILE), contentAlignment = Alignment.Center) { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) } },
    name = "All teams", sub = "$total saved", pages = pages, pips = pips,
    members = rest.mapNotNull { t -> t.item.members.firstOrNull { it.spriteId != null } }, band = noGradeBand(),
    lines = {
        rest.take(MAX_ATTENTION).forEachIndexed { i, t ->
            if (i > 0) PixelDivider()
            LinkLine(t.item.name, null, { onOpen(Routes.team(t.id)) })
        }
    },
) { PixelButton("All teams", { onOpen(Routes.TEAMS) }, Modifier.weight(1f)) }

/** The grade letter ("4/6" while the team isn't full) in the grade's colours, the pixel letter filling the tile (A5); the score sits beside it. */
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
    val letterSp = with(LocalDensity.current) { GRADE_LETTER.toSp() }
    val letter = TextStyle(fontFamily = AppFont.Pixel, fontSize = letterSp, lineHeight = letterSp, fontSynthesis = FontSynthesis.None)
    Box(Modifier.size(GRADE_TILE).pixelSurface(shape = PixelShapes.c4, fill = bg, borderColor = c.outline), contentAlignment = Alignment.Center) {
        Text(view.square, style = if (view.square.length == 1) letter else t.label, color = ink, maxLines = 1, softWrap = false)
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
        PixelButton("Best 6", onBestSix, Modifier.weight(1f).tourSpot(TourSpot.BestSix), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.BestSix))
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

/** Home's tiles, in order, all shown. Calc is in the nav bar, and the Tools header's "All tools" opens the hub that lists everything. */
val HOME_TOOLS: List<HomeTool> = listOf(
    HomeTool("Stat tiers", "Stat tiers", IconMeaning.StatTiers, Routes.SPEED),
    HomeTool("Type chart", "Type chart", IconMeaning.TypeChart, Routes.TYPE_CHART),
    HomeTool("Counters", "Counters", IconMeaning.Counters, Routes.counters()),
    HomeTool("Tracker", "Battle tracker", IconMeaning.Tracker, Routes.tracker()),
)
/** Gap between tiles. */
internal const val TOOL_GAP_DP = 8f
/** A tile's padding on each side of its label; the 24dp icon above is narrower than every label. */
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
 * Tools: a header whose "All tools" opens the hub, then an equal grid of tiles, icon over a whole one-line label: one row of four,
 * or two rows of two when a label would not fit a quarter of the row ([homeToolColumns]). Every tile in a row shares one height.
 */
@Composable
fun HomeTools(onOpen: (String) -> Unit, modifier: Modifier = Modifier, tools: List<HomeTool> = HOME_TOOLS) = Column(modifier.fillMaxWidth()) {
    LinkHeader("Tools", IconMeaning.AllTools, "Open all tools", { onOpen(Routes.PRO) }, caption = "All tools")
    val label = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    Layout({ tools.forEach { ToolTile(it, label) { onOpen(it.route) } } }, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = TOOL_GAP_DP.dp.roundToPx()
        val avail = constraints.maxWidth
        val labels = measurables.map { (it.maxIntrinsicWidth(Constraints.Infinity) - 2 * TOOL_PAD_DP.dp.roundToPx()).toDp().value }
        val cols = homeToolColumns(labels, avail.toDp().value)
        val w = ((avail - gap * (cols - 1)) / cols).coerceAtLeast(0)
        val rows = measurables.chunked(cols).map { row ->
            val h = row.maxOf { it.maxIntrinsicHeight(w) }
            row.map { it.measure(Constraints.fixed(w, h)) }
        }
        val height = rows.sumOf { r -> r.first().height } + gap * (rows.size - 1).coerceAtLeast(0)
        layout(avail, height) {
            var y = 0
            rows.forEach { r ->
                r.forEachIndexed { i, p -> p.placeRelative(i * (w + gap), y) }
                y += r.first().height + gap
            }
        }
    }
}

@Composable
private fun ToolTile(tool: HomeTool, label: TextStyle, onClick: () -> Unit) = PixelSurface(
    Modifier.semantics { contentDescription = tool.spoken }, shape = PixelShapes.c4,
    color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = onClick,
) {
    Column(
        Modifier.align(Alignment.Center).padding(horizontal = TOOL_PAD_DP.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppIcon(tool.icon, null, size = AppIconSize.tile)
        Text(tool.label, Modifier.clearAndSetSemantics {}, style = label, maxLines = 1, softWrap = false)
    }
}

/**
 * A section's heading that also opens its screen; 48dp, whose air is the gap above and below. [caption] sits before the chevron
 * on one line, at most 60% of the row so the heading keeps its room, and ends in an ellipsis.
 */
@Composable
fun LinkHeader(text: String, icon: IconMeaning, openLabel: String, onOpen: () -> Unit, caption: String? = null) = SectionHeader(
    text, Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen), icon,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        caption?.let {
            Text(
                it, Modifier.layout { m, c -> val p = m.measure(c.copy(minWidth = 0, maxWidth = (c.maxWidth * 0.6f).toInt())); layout(p.width, p.height) { p.placeRelative(0, 0) } },
                style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The ladder's top three, or its three biggest movers: rows straight under the Meta now header with dividers between them, as
 * Meta's Usage rows. The header names movers ([moversCaption]); the footer warns when the usage is another regulation's.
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
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = open).peekOnRow(r.species.spriteId)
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

/** The winner card's one meta line (B3): "1st · 11-1 · 21 Dec" (the tournament's [isoDate] without the year; left out when unreadable). */
internal fun winnerMetaLine(team: TourTeam, isoDate: String): String {
    val date = dateText(isoDate).split(' ').takeIf { it.size == 3 }?.take(2)?.joinToString(" ")
    return listOfNotNull(ordinal(team.placing), recordText(team), date).joinToString(" · ")
}

/**
 * The newest tournament's winning team (B3): the whole card opens the tournament; its name on one line, one "1st · 11-1 · 21 Dec"
 * line, the six sprites spread across the card, and a labelled "Copy team" button.
 */
@Composable
fun WinnerCard(
    t: Tournament, team: TourTeam, data: GameData, copying: Boolean, onOpenTournament: (String) -> Unit, onCopy: (Tournament, TourTeam) -> Unit, modifier: Modifier = Modifier,
) = PixelCard(modifier, onClick = { onOpenTournament(t.id) }) {
    val tp = MaterialTheme.pokiType
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(t.name, Modifier.realName(t.name), style = tp.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(winnerMetaLine(team, t.date), style = tp.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sprite = winnerSpriteDp(maxWidth.value).dp
        // Six spread evenly from edge to edge.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = teamSpoken(team, data) }, horizontalArrangement = Arrangement.SpaceBetween) {
            teamSpecies(team, data).take(TEAM_SIZE).forEach { (s, _) -> SpriteSlot(s.spriteId, s.types.first(), sprite, contentDescription = null) }
        }
    }
    PixelButton(
        "Copy team", { onCopy(t, team) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.copy,
        enabled = !copying, spokenText = copySpoken(t, team), feedback = null, // the result bar blips
    )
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
