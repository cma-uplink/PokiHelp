package app.pokihelp.ui

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.components.LocalShowLesson
import app.pokihelp.feature.guide.metaShown
import app.pokihelp.feature.guide.shouldOfferGuide
import app.pokihelp.feature.guide.rememberGuideRunner
import app.pokihelp.feature.guide.LESSON_WAY
import app.pokihelp.feature.guide.GuideRunner
import app.pokihelp.feature.guide.GuideRoutes
import app.pokihelp.feature.guide.GuideAskDialog
import app.pokihelp.feature.guide.GuidePage
import app.pokihelp.feature.guide.GuideListPage
import app.pokihelp.feature.guide.GuideHost
import app.pokihelp.feature.guide.GuideExamplePage
import app.pokihelp.feature.guide.GUIDE_TITLE
import app.pokihelp.feature.builder.buildEndedText
import app.pokihelp.feature.builder.BUILD_TITLE
import app.pokihelp.feature.builder.BuildPage
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.components.LocalDataDate
import app.pokihelp.core.designsystem.components.LocalGoHome
import app.pokihelp.core.designsystem.components.LocalTopBarTabs
import app.pokihelp.core.designsystem.components.OneLineTopBar
import app.pokihelp.core.designsystem.components.SavedDataLine
import app.pokihelp.core.designsystem.components.TopBarHelpAction
import app.pokihelp.core.designsystem.components.TopBarTabs
import app.pokihelp.feature.dex.LocalLoadMeta
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.page.TeamSlotRequest
import app.pokihelp.feature.dex.AddedToTeam
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.feature.dex.NO_DATA
import android.app.Activity
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.widthIn
import app.pokihelp.core.designsystem.MaxContentWidth
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pokihelp.AppContainer
import app.pokihelp.BuildConfig
import app.pokihelp.StartupLook
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Release
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.changelogText
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.parseReleaseNotes
import app.pokihelp.core.data.whatsNewDot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.DialogTitle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.intoPadding
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.core.designsystem.ProvidePokiFeedback
import app.pokihelp.core.designsystem.ProvideReducedMotion
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.StandardDense
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BottomBarRoom
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LocalBottomBarRoom
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.core.designsystem.components.LocalTopBarEnd
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarMore
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.designsystem.components.NothingSelected
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.ProvideSkeletonClock
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectPill
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.TopBarEnd
import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.TopBarMore
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.isNarrowWindow
import app.pokihelp.core.designsystem.mascot.LocalMascotSetting
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelDissolve
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.audio.AudioChoices
import app.pokihelp.core.audio.MusicHost
import app.pokihelp.core.audio.rememberSoundEffects
import app.pokihelp.feature.builder.BuildDoneFeedback
import app.pokihelp.feature.settings.SoundsScreen
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.widthClassFor
import app.pokihelp.feature.battle.CompareTeamsScreen
import app.pokihelp.feature.battle.MetaCheckScreen
import app.pokihelp.feature.battle.PlannerScreen
import app.pokihelp.feature.board.BoardScreen
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.CalcScreen
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.calcAttackerFromSlot
import app.pokihelp.feature.collection.BulkAddScreen
import app.pokihelp.feature.collection.CollectionScreen
import app.pokihelp.feature.collection.OwnedBuildScreen
import app.pokihelp.feature.datastatus.DataStatusScreen
import app.pokihelp.feature.datastatus.LocalOpenDataStatus
import app.pokihelp.feature.dex.AbilityPage
import app.pokihelp.feature.dex.CompareScreen
import app.pokihelp.feature.dex.DetailScreen
import app.pokihelp.feature.dex.DexScreen
import app.pokihelp.feature.dex.ItemPage
import app.pokihelp.feature.dex.LocalRankHistory
import app.pokihelp.feature.dex.MovePage
import app.pokihelp.feature.dex.ProvidePokemonPeek
import app.pokihelp.feature.drills.DrillsScreen
import app.pokihelp.feature.export.TeamSheetScreen
import app.pokihelp.core.audio.SoundEvent
import app.pokihelp.core.audio.rememberPhoneSilent
import androidx.compose.runtime.DisposableEffect
import app.pokihelp.feature.firstrun.FirstRunFormatScreen
import app.pokihelp.feature.firstrun.FirstRunLookScreen
import app.pokihelp.feature.firstrun.FirstRunExtrasScreen
import app.pokihelp.feature.firstrun.FirstRunPickScreen
import app.pokihelp.feature.firstrun.FirstRunTeamScreen
import app.pokihelp.feature.firstrun.FirstTeamViewModel
import app.pokihelp.feature.builder.BuildEngine
import app.pokihelp.feature.teams.brainui.appUsage
import app.pokihelp.feature.settings.FirstRunAlerts
import app.pokihelp.feature.firstrun.FirstRunStep
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.filterNotNull
import app.pokihelp.feature.guide.LESSON_BASICS
import app.pokihelp.feature.firstrun.FirstRunViewScreen
import app.pokihelp.feature.firstrun.OFFLINE_PICTURES_APPROX_MB
import app.pokihelp.feature.firstrun.detailSamples
import app.pokihelp.feature.firstrun.firstRunSteps
import app.pokihelp.feature.firstrun.isUpgrade
import app.pokihelp.feature.firstrun.shouldHandleExternalNav
import app.pokihelp.feature.firstrun.stepAfter
import app.pokihelp.feature.firstrun.stepBefore
import app.pokihelp.feature.home.HomeScreen
import app.pokihelp.feature.home.WhatsNewBell
import app.pokihelp.feature.home.WhatsNewHost
import app.pokihelp.feature.meta.META_READY
import app.pokihelp.feature.meta.MetaScreen
import app.pokihelp.feature.meta.TournamentScreen
import app.pokihelp.feature.placeholder.ComingSoonScreen
import app.pokihelp.feature.prep.KoOddsScreen
import app.pokihelp.feature.prep.MassCalcScreen
import app.pokihelp.feature.pro.ProHubScreen
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.ranked.MatchEditScreen
import app.pokihelp.feature.ranked.MatchLogScreen
import app.pokihelp.feature.ranked.MatchStatsScreen
import app.pokihelp.feature.ranked.SeasonsScreen
import app.pokihelp.feature.ranked.restoredMatches
import app.pokihelp.feature.regulation.RegulationDetailScreen
import app.pokihelp.feature.regulation.RegulationScreen
import app.pokihelp.feature.regulation.regulationDates
import app.pokihelp.feature.regulation.teamsUnder
import app.pokihelp.feature.rules.RulesScreen
import app.pokihelp.feature.search.SearchScreen
import app.pokihelp.feature.settings.DontSuggest
import app.pokihelp.feature.settings.DontSuggestHost
import app.pokihelp.feature.settings.LegalPage
import app.pokihelp.feature.settings.LegalScreen
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.SettingsScreen
import app.pokihelp.feature.settings.SettingsViewModel
import app.pokihelp.feature.settings.rememberIssueOpener
import app.pokihelp.feature.speed.SpeedScreen
import app.pokihelp.feature.teams.CounterScreen
import app.pokihelp.feature.teams.CountersPage
import app.pokihelp.feature.teams.IncomingTeamHost
import app.pokihelp.feature.teams.RemovedTeam
import app.pokihelp.feature.teams.TeamEditorScreen
import app.pokihelp.feature.teams.TeamsScreen
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.history.HistoryScreen
import app.pokihelp.feature.teams.history.TeamDiffScreen
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.feature.teams.page.BuilderAsked
import app.pokihelp.feature.teams.restoredTo
import app.pokihelp.feature.teams.weakness.MatchFinderScreen
import app.pokihelp.feature.teams.weakness.WeaknessScreen
import app.pokihelp.feature.tracker.TrackerScreen
import app.pokihelp.feature.typechart.TypeChartScreen
import app.pokihelp.feature.update.UpdateDialogHost
import app.pokihelp.feature.update.rememberUpdateDialogRequests
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.RowScope
import app.pokihelp.feature.backup.BackupHost
import app.pokihelp.feature.settings.CreditsScreen
import app.pokihelp.feature.settings.DontSuggestScreen
import app.pokihelp.feature.settings.LastCrashScreen
import app.pokihelp.feature.settings.SettingsDetail

/**
 * A handoff into a tab (Open in calc, Open teams...) pushes the tab on top when it starts from a pushed sub-screen, so Back returns there.
 * From a tab root (or an unknown route) it switches tabs the standard way (goTop), and Back from a tab root goes Home.
 */
fun handoffPushes(currentRoute: String?, tabRoutes: Set<String>): Boolean = currentRoute != null && currentRoute !in tabRoutes

/**
 * How many entries on top of the back stack are pushed tab copies (a tab pushed by a handoff, not the tab's own root).
 * [stackRoutes] runs bottom to top, index 0 is the start (Home), index 1 is a tab's own root; a tab route at index 2 or higher is a copy.
 * Only the unbroken run of copies at the top counts: a copy under a normal sub-screen is left alone.
 */
fun pushedTabCopiesOnTop(stackRoutes: List<String>, tabRoutes: Set<String>): Int {
    var n = 0
    var i = stackRoutes.lastIndex
    while (i >= 1 && isPushedTabCopy(stackRoutes[i], stackRoutes[i - 1], tabRoutes)) { n++; i-- }
    return n
}

/**
 * Whether the top entry ([top]) is a pushed tab copy, judged from the entry right below it ([below]): a tab route is the tab's own
 * root only when it sits straight on the start (Home), which is only ever at the bottom (a handoff to Home re-roots, never pushes).
 * goTop asks this one pair at a time through the public current/previous entries (the whole back stack is restricted API).
 */
fun isPushedTabCopy(top: String?, below: String?, tabRoutes: Set<String>): Boolean =
    top != null && below != null && top in tabRoutes && below != Routes.HOME

/** The page of its own a settings row opens on a phone. */
internal fun settingsRoute(page: SettingsDetail): String = when (page) {
    SettingsDetail.Sounds -> Routes.SOUNDS
    SettingsDetail.DontSuggest -> Routes.DONT_SUGGEST
    SettingsDetail.DataStatus -> Routes.DATA_STATUS
    SettingsDetail.LastCrash -> Routes.LAST_CRASH
    SettingsDetail.Terms -> Routes.TERMS
    SettingsDetail.Privacy -> Routes.PRIVACY
    SettingsDetail.Credits -> Routes.CREDITS
}

object Routes {
    const val HOME = "home"
    const val DEX = "dex"
    const val CALC = "calc"
    const val TEAMS = "teams"
    const val META = "meta"
    const val SETTINGS = "settings"
    const val REGULATION = "regulation"
    const val REGULATION_DETAIL = "regulation/{id}"
    fun regulationDetail(id: String) = "regulation/$id"
    const val TERMS = "terms"
    const val PRIVACY = "privacy"
    const val DATA_STATUS = "datastatus"
    const val DONT_SUGGEST = "dontsuggest"
    const val LAST_CRASH = "lastcrash"
    const val CREDITS = "credits"
    const val SOUNDS = "sounds"
    /** The settings pages draw their own top bar. */
    val SETTINGS_PAGES = setOf(SETTINGS, TERMS, PRIVACY, DATA_STATUS, DONT_SUGGEST, LAST_CRASH, CREDITS, SOUNDS)
    const val SPEED = "speed"
    const val TYPE_CHART = "typechart"
    const val POKEMON = "pokemon/{id}"
    fun pokemon(id: String) = "pokemon/$id"
    const val TEAM = "team/{id}?tab={tab}"
    /** [tab]: the tab the page opens on; null keeps the team's own last one. */
    fun team(id: String, tab: TeamTab? = null) = query("team/$id", "tab" to tab?.name)
    const val COMPARE = "compare/{a}?b={b}" // b optional: Compare from the peek card leaves side B empty (wave 3 item 23)
    fun compare(a: String, b: String? = null) = "compare/$a" + (b?.let { "?b=$it" } ?: "")
    const val COUNTERS = "counters?threat={threat}&team={team}"
    fun counters(threat: String? = null, team: String? = null): String = buildString {
        append("counters")
        val args = listOfNotNull(threat?.let { "threat=$it" }, team?.let { "team=$it" })
        if (args.isNotEmpty()) append("?").append(args.joinToString("&"))
    }

    // Team brain (spec 3.4). Ids and type names are URL-safe (letters, digits, dashes), so they go in as they are.
    const val COLLECTION = "collection"
    fun collection() = COLLECTION
    const val COLLECTION_ADD = "collection/add"
    const val OWNED_BUILD = "collection/build/{species}?build={build}"
    fun ownedBuild(species: String, build: String? = null) = "collection/build/$species" + (build?.let { "?build=$it" } ?: "")
    const val BUILD = "build?around={around}"
    /** "Build a team" everywhere: around [around] (a species or Mega form id), else the page asks who the team is about. */
    fun build(around: String? = null) = query("build", "around" to around)
    /** The addresses of the old Best 6 and Step by step: they open the same page. */
    const val BEST_SIX = "bestsix?around={around}"
    const val GUIDED = "guided?around={around}"
    val BUILD_PAGES = setOf(BUILD, BEST_SIX, GUIDED)
    const val WEAKNESS = "team/{id}/weakness/{type}"
    fun weakness(id: String, type: String) = "team/$id/weakness/$type"
    const val MATCH_FINDER = "matchfinder?types={types}&mode={mode}&team={team}"
    fun matchFinder(types: List<String>, mode: String? = null, team: String? = null): String = query(
        "matchfinder", "types" to types.joinToString(",").ifEmpty { null }, "mode" to mode, "team" to team,
    )
    const val PLANNER = "planner?team={team}&meta={meta}&foe={foe}"
    /** [foe]: a Meta library team ([app.pokihelp.feature.meta.foeKey]) loaded as their team. */
    fun planner(team: String? = null, meta: Int? = null, foe: String? = null) = query("planner", "team" to team, "meta" to meta?.toString(), "foe" to foe)
    const val META_CHECK = "metacheck/{team}"
    fun metaCheck(team: String) = "metacheck/$team"
    /** Wave 2: two teams side by side; [b] null picks another team. */
    const val TEAM_COMPARE = "teamcompare?a={a}&b={b}"
    fun teamCompare(a: String? = null, b: String? = null) = query("teamcompare", "a" to a, "b" to b)
    const val TEAM_HISTORY = "teamhistory/{id}"
    fun teamHistory(id: String) = "teamhistory/$id"
    const val TEAM_DIFF = "teamdiff/{id}/{a}/{b}"
    /** [b] may be "now". */
    fun teamDiff(id: String, a: String, b: String) = "teamdiff/$id/$a/$b"

    // Pro tools (pro spec 4.4). Ids are URL-safe.
    const val PRO = "pro"
    const val TOURNAMENT = "tournament/{id}?team={team}"
    /** [team]: the place in the tournament's list of the team that stands open; null opens the first one. */
    fun tournament(id: String, team: Int? = null) = query("tournament/$id", "team" to team?.toString())
    const val MASS_CALC = "masscalc?team={team}&slot={slot}"
    fun massCalc(team: String? = null, slot: Int? = null) = query("masscalc", "team" to team, "slot" to slot?.toString())
    const val KO_ODDS = "koodds"
    const val RULES = "rules"
    const val BOARD = "board"
    const val TRACKER = "tracker?team={team}"
    fun tracker(team: String? = null) = query("tracker", "team" to team)
    const val MATCHES = "matches?team={team}"
    fun matches(team: String? = null) = query("matches", "team" to team)
    const val MATCH_EDIT = "match/{id}"
    /** [id] "new" adds a match. */
    fun match(id: String) = "match/$id"
    const val MATCH_STATS = "matchstats?team={team}"
    fun matchStats(team: String? = null) = query("matchstats", "team" to team)
    const val SEASONS = "seasons"
    const val DRILLS = "drills?mode={mode}"
    fun drills(mode: String? = null) = query("drills", "mode" to mode)
    const val TEAM_SHEET = "teamsheet/{team}"
    fun teamSheet(team: String) = "teamsheet/$team"

    // Release J (J5): Dex ability, item and move pages. Ids are URL-safe.
    const val ABILITY = "ability/{id}"
    fun ability(id: String) = "ability/$id"
    const val ITEM = "item/{id}"
    fun item(id: String) = "item/$id"
    const val MOVE = "move/{id}"
    fun move(id: String) = "move/$id"
    const val SEARCH = "search"
    const val GUIDE = "guide"

    /** MATCH_FINDER's comma-joined types back to a list; blanks dropped (unknown types are the screen's to drop). */
    fun typesArg(s: String?): List<String> = s.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    private fun query(path: String, vararg args: Pair<String, String?>): String =
        args.filter { it.second != null }.joinToString("&") { "${it.first}=${it.second}" }.let { if (it.isEmpty()) path else "$path?$it" }
}

/** Screens read the app wiring from here, e.g. `viewModel(factory = viewModelFactory { initializer { X(LocalAppContainer.current...) } })`. */
val LocalAppContainer = compositionLocalOf<AppContainer> { error("AppContainer not provided") }

private class Tab(val route: String, val label: String, val meaning: IconMeaning, val title: String)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", IconMeaning.Home, "Home"),
    Tab(Routes.DEX, "Dex", IconMeaning.Dex, "Dex"),
    Tab(Routes.CALC, "Calc", IconMeaning.Calc, "Calc"),
    Tab(Routes.TEAMS, "Teams", IconMeaning.Teams, "Teams"),
    Tab(Routes.META, "Meta", IconMeaning.Meta, "Meta"),
)

/** The route of every bottom-bar tab. */
internal val tabRoutes: Set<String> = tabs.mapTo(LinkedHashSet()) { it.route }

private val navItems = tabs.map { PixelNavItem(it.label, it.meaning) }

/** The two battle formats by name, in BattleFormat.entries order. */
internal val FORMAT_NAMES = listOf("Doubles", "Singles")

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PokiHelpAppUi(
    container: AppContainer, shortcuts: Flow<Shortcut> = emptyFlow(), firstInstallTime: Long = 0L, lastUpdateTime: Long = 0L,
    targets: Flow<LaunchTarget> = emptyFlow(),
    /** The saved theme and format, read before the first frame (MainActivity), so it never paints the defaults first. */
    initialLook: StartupLook = StartupLook.DEFAULT,
    /** Called once the first-run step is known: MainActivity holds the splash until then. */
    onFirstRunKnown: () -> Unit = {},
    /** The lesson that runs over the pages, if one does. */
    guide: GuideRunner = rememberGuideRunner(),
) {
    val prefs = container.preferences
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialLook.theme)
    val format by prefs.format.collectAsStateWithLifecycle(initialLook.format)
    val reducedMotionPref by prefs.reducedMotion.collectAsStateWithLifecycle(false)
    val hapticsPref by prefs.haptics.collectAsStateWithLifecycle(true)
    val soundsPref by prefs.sounds.collectAsStateWithLifecycle(false) // silent until it is read
    val audioChoices by prefs.audioChoices.collectAsStateWithLifecycle(AudioChoices())
    val proModePref by prefs.proMode.collectAsStateWithLifecycle(false)
    val mascotPref by prefs.mascot.collectAsStateWithLifecycle(MascotSetting.LIVELY)
    val proMode = PRO_MODE_READY && proModePref
    val metaSource by container.meta.metaSource.collectAsStateWithLifecycle()
    val regulationFile by container.meta.regulations.collectAsStateWithLifecycle()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    SideEffect {
        // enableEdgeToEdge follows the system theme; keep bar icons in step with the in-app ThemeMode.
        if (!view.isInEditMode) {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    // The activity's owner (outside the NavHost): Calc's view model lives here, so the Calc tab and a Calc pushed by a handoff share it.
    val appVmOwner = checkNotNull(LocalViewModelStoreOwner.current) { "PokiHelpAppUi needs a ViewModelStoreOwner" }
    val appVm: AppViewModel = viewModel(factory = viewModelFactory { initializer { AppViewModel(container.repository, launchAppUpdateCheck = { container.updates.check(force = true) } /* every launch asks update.json (one small file), so a new release shows at once */) } })
    val settingsVm: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(container.repository, prefs, container.updates, container.sprites.progress, container::downloadPictures, container::stopPictures, container::syncNotifyJobs, container::resetAlertState) }
        },
    )
    val dataState by appVm.state.collectAsStateWithLifecycle()
    val data = (dataState as? DataState.Ready)?.data
    // Null until both first-run flags have loaded once, then it follows the answers. Home is always the graph's start; the
    // first-run screens are an overlay above it, so answering never re-roots the graph.
    val step by produceState<FirstRunStep?>(null, prefs, firstInstallTime, lastUpdateTime) {
        // An update over an older install skips the first-run screens. Written before the flags are read, so the step waits for it.
        if (isUpgrade(firstInstallTime, lastUpdateTime)) prefs.markFirstRunDoneForUpgrade()
        // The 0.18 Showdown name has no setting left to clear it. Its own job: a write must not hold the splash on every launch.
        launch { prefs.dropRetiredKeys() }
        firstRunSteps(prefs).collect { value = it }
    }
    val settingsUnreadable by prefs.unreadable.collectAsStateWithLifecycle(true)
    val nav = rememberNavController()
    val currentEntry = nav.currentBackStackEntryAsState().value
    val route = GuideRoutes.standsFor(currentEntry?.destination?.route ?: Routes.HOME) // a lesson's example page has the bars of the real one
    // The tab a pushed page belongs to stays lit in the bar.
    var lastTab by rememberSaveable { mutableStateOf<String?>(null) }
    val lit = remember(currentEntry, lastTab) { GuideRoutes.tabOf(currentEntry?.destination?.route) ?: litTab(route, lastTab, tabRoutes.filter { t -> runCatching { nav.getBackStackEntry(t) }.isSuccess }) }
    // Only a page that is really there: right after the phone is turned there is none yet, and Home would take the light.
    if (currentEntry != null && route in tabRoutes && !guide.running) SideEffect { lastTab = route }
    var askingSounds by remember { mutableStateOf(false) } // the first run's sounds question is open: the music plays, so the switch is heard
    val firstRun = step != FirstRunStep.DONE // still loading counts too: no bars until the step is known
    SideEffect { if (step != null) onFirstRunKnown() }
    val externalNav = shouldHandleExternalNav(step) && !guide.running // a shortcut or a notification waits for the lesson's end
    val snackbar = remember { SnackbarHostState() }
    // What's new: the bell's dot until this version's notes are opened (seeded at app start, see PokiHelpApp).
    val whatsNewSeen by prefs.whatsNewSeen.collectAsStateWithLifecycle(null)
    var whatsNewOpen by rememberSaveable { mutableStateOf(false) }
    var newerNotes by rememberSaveable(stateSaver = ReleaseSaver) { mutableStateOf<Release?>(null) } // the update card's "What's new": the notes of the version not installed yet
    // The Scaffold body between the bars, in window px: the backdrop pins its sky and ground to it.
    val scope = rememberCoroutineScope()
    // Detail's "Open in calc" hands the species to the Calc tab, which may not be composed yet.
    val calcRequests = remember { Channel<String>(Channel.CONFLATED) }
    // Teams' "Open in calc" hands over the whole set the same way.
    val calcSets = remember { Channel<Side>(Channel.CONFLATED) }
    // Vs the meta's "Open in calc" hands a whole matchup to the Calc tab the same way.
    val calcMatchups = remember { Channel<CalcInputs>(Channel.CONFLATED) }
    // The search page's "Open in Dex" hands its query to the Dex tab the same way.
    val dexSearches = remember { Channel<String>(Channel.CONFLATED) }
    val dexCodes = remember { Channel<Unit>(Channel.CONFLATED) }
    // The update dialog (spec 3): opened by the Home card, Settings, or on its own once per launch.
    val updateRequests = rememberUpdateDialogRequests()
    val moversAsked = remember { mutableStateOf(false) }
    LaunchedEffect(appVm) { appVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(settingsVm) { settingsVm.messages.collect { snackbar.showSnackbar(it) } }
    // A team that was ready while its page was closed.
    val named by rememberUpdatedState(data)
    LaunchedEffect(container) {
        container.buildSearch.ended.collect { e ->
            val words = buildEndedText(e) { id -> named?.let { displayName(it, id) } ?: id }
            if (snackbar.showSnackbar(words, actionLabel = "Open", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) nav.openBuild(e.main)
        }
    }

    // Every re-rooting path (bar, rail, tools, shortcuts, notification targets, Home's cards) comes through here. Pushed tab copies on
    // top are dropped first, so the stack saved under a tab never ends with one (a later tap on that tab would land on the copy).
    fun goTop(r: String) {
        // Home is under every other page: going there keeps the tab above for its next visit, and never brings back a page opened from Home.
        if (r == Routes.HOME && nav.popBackStack(Routes.HOME, inclusive = false, saveState = true)) return
        while (isPushedTabCopy(nav.currentBackStackEntry?.destination?.route, nav.previousBackStackEntry?.destination?.route, tabRoutes)) {
            if (!nav.popBackStack()) break
        }
        nav.navigate(r) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // The pro switch bar (Calc, Tiers, Tracker), RESUMED-guarded: always lands on the tool itself, each with its own saved state.
    fun goTool(entry: NavBackStackEntry, r: String) {
        if (!entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val tool = if (r == Routes.tracker()) Routes.TRACKER else r // popping matches the pattern, whatever team it was opened with
        // Tiers pushed on top of Calc (Calc's own chip): go back down to Calc, keeping Tiers' state for its own next visit.
        if (nav.popBackStack(tool, inclusive = false, saveState = true)) return
        goTop(r)
        nav.popBackStack(tool, inclusive = false) // a restored stack can be [Calc, Tiers]: drop what sits above the tool
    }
    // Handoff into a tab: from a pushed sub-screen the tab goes on top (Back returns to the sub-screen), from a tab root it switches tabs.
    // RESUMED-guarded like open, and launchSingleTop, so a double tap never pushes twice.
    // The payload (a calc set, a dex query) is sent only once the guard has passed, so a blocked double tap sends nothing.
    fun handoff(entry: NavBackStackEntry, r: String, payload: () -> Unit = {}) {
        if (!entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        payload()
        if (r != Routes.HOME && handoffPushes(entry.destination.route, tabRoutes)) nav.navigate(r) { launchSingleTop = true } else goTop(r)
    }
    // Item 24: the open tab tapped again sends its screen back to the top (Dex then focuses its search); any other tab switches.
    val reselects = remember { TabReselects() }
    fun barTap(r: String) {
        val at = nav.currentBackStackEntry?.destination?.route
        // The lit tab, tapped on a page opened from it, goes back to the tab itself.
        if (at !in tabRoutes && r == lit && nav.popBackStack(r, inclusive = false)) return
        if (reselectsTab(nav.currentBackStackEntry?.destination?.route, nav.previousBackStackEntry?.destination?.route, r, tabRoutes)) reselects.tap(r) else goTop(r)
    }
    // Pushes a sub-screen; a double tap must not push it twice.
    fun open(entry: NavBackStackEntry, r: String) { if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(r) }
    // The shortcut waits for first run to finish (it stays in its conflated channel), then for the graph.
    LaunchedEffect(shortcuts, externalNav) {
        if (!externalNav) return@LaunchedEffect
        nav.currentBackStackEntryFlow.first()
        shortcuts.collect { s -> if (s == Shortcut.SEARCH) nav.navigate(Routes.SEARCH) { launchSingleTop = true } else goTop(s.route) }
    }

    // Notification taps: the same wait as shortcuts (first run over, graph up). Ids are checked here, never trusted.
    LaunchedEffect(targets, externalNav) {
        if (!externalNav) return@LaunchedEffect
        nav.currentBackStackEntryFlow.first()
        targets.collect { t ->
            when (t) {
                LaunchTarget.Meta -> { moversAsked.value = true; goTop(Routes.META) }
                LaunchTarget.Codes -> { dexCodes.trySend(Unit); goTop(Routes.DEX) }
                LaunchTarget.Regulation -> nav.navigate(Routes.REGULATION) { launchSingleTop = true }
                LaunchTarget.DataStatus -> nav.navigate(Routes.DATA_STATUS) { launchSingleTop = true }
                is LaunchTarget.Pokemon -> nav.navigate(Routes.pokemon(t.speciesId)) { launchSingleTop = true }
                is LaunchTarget.Team -> {
                    val saved = container.teams.teams.first().teams.firstOrNull { it.id == t.teamId }
                    if (saved == null) goTop(Routes.TEAMS) else nav.navigate(Routes.counters(t.threatId, saved.id)) { launchSingleTop = true }
                }
                // Opens the dialog even if it was shown this launch, on the newest release: the checker's cache first, then a plain
                // (not forced) check, then whatever it cached while offline. A skipped version stays skipped unless this tap came from
                // that version's own notification. Nothing to show: Settings, where "Check app" says why.
                is LaunchTarget.UpdateDialog -> {
                    val release = container.updates.checkRelease()
                    val skipped = prefs.updatePrompt.first().skippedCode
                    if (release != null && (release.versionCode != skipped || release.versionCode == t.versionCode)) {
                        updateRequests.release = release
                        updateRequests.show()
                    } else nav.navigate(Routes.SETTINGS) { launchSingleTop = true }
                }
            }
        }
    }

    // The Pokémon page and the team page, each as its own route and, on a wide window, beside the list that opened it (item 12).
    // "Added Garchomp to Rain Balance": Open goes to the team, on the new slot.
    val onAdded: (AddedToTeam) -> Unit = { a ->
        scope.launch {
            if (snackbar.showSnackbar(a.message, actionLabel = "Open", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                TeamSlotRequest.request(a.teamId, a.slot)
                nav.navigate(Routes.team(a.teamId)) { launchSingleTop = true }
            }
        }
    }
    val pokemonPage: @Composable (NavBackStackEntry, GameData, String, () -> Unit) -> Unit = { entry, d, id, onBack ->
        DetailScreen(
            d, id, onBack = onBack,
            // Pushes Calc on top; Back returns to this page. handoff's RESUMED guard stops a double tap.
            onOpenInCalc = { sid -> handoff(entry, Routes.CALC) { calcRequests.trySend(sid) } },
            onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
            onAdded = onAdded,
            onCompare = { a, b -> if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.compare(a, b)) },
            onOpenCounters = { sid -> if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.counters(sid)) },
            onOpenAbility = { aid -> open(entry, Routes.ability(aid)) },
            onBuildAround = { sid -> open(entry, Routes.build(around = sid)) },
            onOpenMatchup = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } },
        )
    }
    /** The builder of team [id] with [problem] filled in: back to its page when that is where the user came from, else that page. */
    fun openBuilder(entry: NavBackStackEntry, id: String, problem: BuilderProblem, matchId: String? = null) {
        if (!entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        BuilderAsked.fix(id, problem, matchId)
        val before = nav.previousBackStackEntry
        if (before?.destination?.route == Routes.TEAM && before.arguments?.getString("id") == id) nav.popBackStack() else open(entry, Routes.team(id))
    }
    fun slotToCalc(entry: NavBackStackEntry, d: GameData, slot: TeamSlot) {
        val side = calcAttackerFromSlot(d, slot)
        if (side == null) {
            val name = slot.speciesId?.let(d.speciesById::get)?.name ?: "this Pokémon"
            scope.launch { snackbar.showSnackbar("Calc can't use $name yet") }
        } else handoff(entry, Routes.CALC) { calcSets.trySend(side) }
    }
    val teamPage: @Composable (NavBackStackEntry, GameData, String, TeamTab?, () -> Unit, (RemovedTeam) -> Boolean) -> Unit = { entry, d, id, openOn, onBack, onDeleted ->
        TeamEditorScreen(
            d, id, onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
            nav = TeamPageNav(
                onBack = onBack,
                onOpenInCalc = { slot -> slotToCalc(entry, d, slot) },
                onOpenMatchup = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } },
                onOpenCounters = { threat -> open(entry, Routes.counters(threat, id)) },
                onOpenWeakness = { type -> open(entry, Routes.weakness(id, type)) },
                onOpenPlanner = { open(entry, Routes.planner(id)) },
                onOpenMetaCheck = { open(entry, Routes.metaCheck(id)) },
                onOpenHistory = { open(entry, Routes.teamHistory(id)) },
                onOpenCollection = { open(entry, Routes.COLLECTION) },
                onOpenTool = { r -> open(entry, r) },
                onOpenPokemon = { speciesId -> open(entry, Routes.pokemon(speciesId)) },
            ),
            onDeleted = onDeleted, openOn = openOn,
        )
    }
    /** A list tab whose rows open a Pokémon page: beside the list on a wide window, else pushed as before. */
    @Composable fun PokemonBeside(name: String, entry: NavBackStackEntry, d: GameData, list: @Composable (open: (String) -> Unit) -> Unit) = ListWithPageBeside(
        name,
        onOpenPage = { id -> if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.pokemon(id)) }, // a double tap must not push two
        onKeepPage = { id -> nav.navigate(Routes.pokemon(id)) { launchSingleTop = true } },
        empty = { NothingSelected("Pick a Pokémon. Its page opens here.") },
        page = { id, close -> if (d === NO_DATA) LoadingSkeleton() else pokemonPage(entry, d, id, close) },
        list = list,
    )

    // Through the back dispatcher, so a page's own BackHandler sees the arrow too.
    val pageBack = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val goBack: () -> Unit = { pageBack?.onBackPressed() ?: nav.popBackStack() }
    /** A settings page: pushed on a phone, or beside the settings list on a tablet. */
    @Composable fun settingsPage(page: SettingsDetail, onBack: () -> Unit) = when (page) {
        SettingsDetail.Sounds -> SoundsScreen(onBack)
        SettingsDetail.DontSuggest -> DontSuggestScreen(data, onBack)
        SettingsDetail.DataStatus -> DataStatusScreen(data, onBack)
        SettingsDetail.LastCrash -> { val say = { m: String -> scope.launch { snackbar.showSnackbar(m) }; Unit }; LastCrashScreen(rememberIssueOpener(say), say, onBack) }
        SettingsDetail.Terms -> LegalScreen(LegalPage.Terms, onBack)
        SettingsDetail.Privacy -> LegalScreen(LegalPage.Privacy, onBack)
        SettingsDetail.Credits -> CreditsScreen(onBack)
    }

    val topBarHelp = remember { TopBarHelp() }
    val barHidden = remember { BottomBarHidden() }
    val wholeWindow = remember { WholeWindow() }
    val dontSuggest = remember(container) { DontSuggest(container.blocks, scope) { nav.navigate(Routes.DONT_SUGGEST) { launchSingleTop = true } } }
    val blocks by container.blocks.state.collectAsStateWithLifecycle(BlocksState(emptyList()))
    val topBarMore = remember { TopBarMore() }
    val topBarTitle = remember { TopBarTitle() }
    val topBarEnd = remember { TopBarEnd() }
    val topBarTabs = remember { TopBarTabs() }
    // The day of the saved data, for the offline line of every page with live data.
    val liveDay by remember(container, format) { container.meta.shownUsage(format == BattleFormat.DOUBLES).map { it.updated }.distinctUntilChanged() }.collectAsStateWithLifecycle(null)
    val fileDay by remember(container) { container.meta.usage.map { it?.generatedAt }.distinctUntilChanged() }.collectAsStateWithLifecycle(null)
    val resultsDay by remember(container) { container.meta.tournaments.map { it?.generatedAt }.distinctUntilChanged() }.collectAsStateWithLifecycle(null)
    val loadMeta: suspend () -> Unit = remember(container, format) { { container.meta.checkForUpdate(force = true); container.meta.refreshLive(format == BattleFormat.DOUBLES) } }
    val goHome = remember(nav) { { goTop(Routes.HOME) } }
    // Wave 2: the data status page, opened from Settings and from "data is old / couldn't load" notes; the Usage tab's rank history.
    val openDataStatus = remember(nav) { { nav.navigate(Routes.DATA_STATUS) { launchSingleTop = true } } }
    val rankHistory = remember(container) { container.meta::rankSnapshots }
    // A lesson comes back to the page it was started on. Its pages go on top of that one: a tab as a fresh copy, so the user's own stays as it was.
    val startLesson: (String) -> Unit = guide::start
    fun guideGo(page: GuidePage?): Boolean {
        val at = nav.currentBackStackEntry ?: return false
        if (guide.base == null) guide.base = at.id
        val onBase = at.id == guide.base
        if (page == null && onBase || page != null && at.destination.route == page.route && (!onBase || page.route == Routes.HOME)) return false
        while (nav.currentBackStackEntry?.id != guide.base && nav.previousBackStackEntry != null) if (!nav.popBackStack()) break
        if (page != null && nav.currentBackStackEntry?.destination?.route.let { it != page.route || it != Routes.HOME }) nav.navigate(page.route)
        return true
    }
    CompositionLocalProvider(
        LocalAppContainer provides container, LocalProMode provides proMode, LocalTopBarHelp provides topBarHelp, LocalTopBarMore provides topBarMore, LocalTopBarTitle provides topBarTitle, LocalTopBarEnd provides topBarEnd, LocalGoHome provides goHome, LocalLoadMeta provides loadMeta,
        LocalDataDate provides (liveDay ?: fileDay)?.let(::dateText),
        LocalDenseTokens provides if (proMode) ProDense else StandardDense, LocalMetaSource provides metaSource,
        LocalMascotSetting provides mascotPref, LocalFormatName provides FORMAT_NAMES[format.ordinal],
        LocalOpenDataStatus provides openDataStatus, LocalRankHistory provides rankHistory,
        LocalDontSuggest provides dontSuggest, LocalShowLesson provides startLesson, LocalBottomBarRoom provides remember { BottomBarRoom() }, LocalBottomBarHidden provides barHidden, LocalWholeWindow provides wholeWindow,
    ) {
        PokiHelpTheme(darkTheme = dark) {
          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = rememberSoundEffects(container.audio, soundsPref, audioChoices)) { ProvideSkeletonClock {
          BuildDoneFeedback(container.buildSearch)
          MusicHost(container.audio, soundsPref && (!firstRun || askingSounds), audioChoices, musicZoneOf(route))
          // A long press on any sprite tile peeks at that Pokémon without leaving the screen.
          ProvidePokemonPeek(data, format == BattleFormat.DOUBLES, container.meta::shownUsage, container.meta.usage, { id -> nav.navigate(Routes.pokemon(id)) { launchSingleTop = true } }, onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } }, onAdded = onAdded,
            onCompare = { id -> nav.navigate(Routes.compare(id)) { launchSingleTop = true } },
            onOpenInCalc = { id -> nav.currentBackStackEntry?.let { handoff(it, Routes.CALC) { calcRequests.trySend(id) } } },
            onHeld = { id, doubles -> scope.launch { prefs.setHoldHintDone() }; container.meta.loadLiveSetsOf(doubles, listOf(id)) }) {
            DontSuggestHost(dontSuggest, blocks)
            if (step != null) BackupHost(container.backup) // over the first-run screens too: damaged data comes first
            val tab = if (firstRun) null else tabs.firstOrNull { it.route == route }
            val detail = route == Routes.POKEMON
            val bar = !firstRun && showsTabs(route) && barHidden.by == 0 && wholeWindow.by == 0
            BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
              val widthClass = widthClassFor(maxWidth)
              val rail = bar && widthClass != WidthClass.Compact
              val low = isLowWindow(widthClass, maxHeight)
              CompositionLocalProvider(
                  LocalWidthClass provides widthClass, LocalNarrowWindow provides isNarrowWindow(maxWidth), LocalWindowHeight provides maxHeight, LocalTopBarTabs provides topBarTabs.takeIf { low },
              ) {
              // Under a lesson's grey the page is hidden from TalkBack: the card is what is read.
              Row(Modifier.fillMaxSize().then(if (guide.running) Modifier.clearAndSetSemantics {} else Modifier)) {
                if (rail) PixelNavigationRail(navItems, tabs.indexOfFirst { it.route == lit }, { i -> barTap(tabs[i].route) })
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        // Both inset modifiers are always present and only their insets change: adding them back after Detail
                        // (which had neither) left the padding blind to the new consume, so the start cutout was padded twice.
                        // The rail already padded the start-side bars and cutout.
                        .consumeWindowInsets(if (rail) SafeBarsInsets.only(WindowInsetsSides.Start) else NoInsets)
                        // Side bars and cutouts are padded here so wide content centres inside the safe area. Detail pads its own.
                        .windowInsetsPadding(if (detail) NoInsets else SafeBarsInsets.only(WindowInsetsSides.Horizontal)),
                    contentAlignment = Alignment.TopCenter,
                ) {
            Scaffold(
                // Detail caps its own content so the hero and tab row can span the full width. A list tab off a phone may show
                // a page beside its list (item 12), and Home, My Pokémon and others their two panes, so they take the whole width.
                modifier = if (wholeWindow.by > 0 || fillsWindow(route, widthClass, LocalWindowHeight.current)) Modifier else Modifier.widthIn(max = MaxContentWidth),
                // Tabs let the backdrop show through; the bars stay opaque. Content colour is explicit because
                // contentColorFor(Transparent) would be Unspecified.
                containerColor = if (tab != null) Color.Transparent else MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = { Column {
                    // Through the back dispatcher, so a screen's BackHandler (e.g. a discard prompt) sees the arrow too.
                    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                    if (tab != null) MainTopBar(
                        title = tab.title, format = format, regulation = data?.regulation?.removePrefix("Reg "),
                        onSearch = { nav.navigate(Routes.SEARCH) { launchSingleTop = true } },
                        barTab = BarTab.entries[tabs.indexOf(tab)],
                        onFormat = { f -> scope.launch { prefs.setFormat(f) } },
                        onRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                        onSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                        whatsNewDot = whatsNewDot(BuildConfig.VERSION_NAME, whatsNewSeen),
                        onWhatsNew = { whatsNewOpen = true; scope.launch { prefs.setWhatsNewSeen(BuildConfig.VERSION_NAME) } },
                        foldTitles = tabs.map { it.title }, help = topBarHelp.current, more = topBarMore.current,
                        // A tab a handoff pushed on top (Open in calc...) shows a back arrow to the screen it came from.
                        onBack = if (!guide.running && isPushedTabCopy(route, nav.previousBackStackEntry?.destination?.route, tabRoutes)) {
                            { backDispatcher?.onBackPressed() ?: nav.popBackStack() }
                        } else null,
                        regulationDates = remember(regulationFile, data?.regulation) { regulationFile?.regulations?.firstOrNull { it.name == data?.regulation }?.let { regulationDates(it.start, it.end) } },
                        low = low, tabs = topBarTabs.current, end = topBarEnd.current,
                    ) else if (!firstRun && route != Routes.POKEMON && route != Routes.TEAM && route != Routes.SEARCH && !drawsOwnBar(route)) { // these draw their own bar
                        val subTitle = if (topBarTitle.lost) AppIdentity.APP_NAME else when (route) {
                            Routes.SPEED -> "Stat tiers"
                            Routes.COUNTERS -> "Counters"
                            Routes.TYPE_CHART -> "Type chart"
                            Routes.COMPARE -> "Compare"
                            Routes.COLLECTION -> "My Pokémon"
                            Routes.COLLECTION_ADD -> "Add Pokémon"
                            in Routes.BUILD_PAGES -> topBarTitle.current ?: BUILD_TITLE
                            Routes.WEAKNESS -> topBarTitle.current ?: "Weakness"
                            Routes.MATCH_FINDER -> "Counters"
                            Routes.PLANNER -> "Battle plan"
                            Routes.META_CHECK -> "Meta check"
                            Routes.TEAM_COMPARE -> "Compare teams"
                            Routes.TEAM_HISTORY -> "History"
                            Routes.TEAM_DIFF -> if (currentEntry?.arguments?.getString("b") == "now") "Compare with now" else "Compare versions"
                            Routes.PRO -> "All tools"
                            Routes.GUIDE -> GUIDE_TITLE
                            Routes.TOURNAMENT -> topBarTitle.current ?: "Tournament" // the event's name, once the page knows it
                            Routes.MASS_CALC -> topBarTitle.current ?: "Vs the meta"
                            Routes.KO_ODDS -> "KO odds"
                            Routes.RULES -> "Rules guide"
                            Routes.BOARD -> "Board"
                            Routes.TRACKER -> "Battle tracker"
                            Routes.MATCHES -> "Match log"
                            Routes.MATCH_EDIT -> "Match"
                            Routes.MATCH_STATS -> "Match stats"
                            Routes.SEASONS -> "Season goals"
                            Routes.DRILLS -> topBarTitle.current ?: "Train"
                            Routes.TEAM_SHEET -> "Team sheet"
                            Routes.ABILITY -> topBarTitle.current ?: "Ability"
                            Routes.ITEM -> topBarTitle.current ?: "Item"
                            Routes.MOVE -> topBarTitle.current ?: "Move"
                            Routes.REGULATION_DETAIL -> topBarTitle.current ?: "Regulation"
                            else -> "Regulation"
                        }
                        SubTopBar(subTitle, topBarHelp.current, actions = { topBarEnd.current?.invoke() }) { backDispatcher?.onBackPressed() ?: nav.popBackStack() }
                    }
                    // Search has its field in the page and no bar here, so the room under the status bar is left for it.
                    if (route == Routes.SEARCH) Spacer(Modifier.windowInsetsTopHeight(SafeBarsInsets))
                    if (!firstRun && !topBarTitle.lost && showsLiveData(route)) SavedDataLine(
                        Modifier.padding(horizontal = screenPadding()), day = if (route == Routes.TOURNAMENT || route == Routes.META_CHECK) resultsDay?.let(::dateText) else LocalDataDate.current,
                    )
                } },
                bottomBar = {
                    if (bar && !rail) PixelNavigationBar(navItems, tabs.indexOfFirst { it.route == lit }, { i -> barTap(tabs[i].route) })
                },
                snackbarHost = {
                    PixelSnackbarHost(snackbar, if (detail && (rail || !bar)) Modifier.navigationBarsPadding() else Modifier)
                },
                // The detail hero runs under the status bar and pads itself (top and sides). No IME here: screens add imePadding.
                contentWindowInsets = if (detail) WindowInsets(0, 0, 0, 0) else SafeBarsInsets,
            ) { pad ->
                // Consuming the padding lets a screen's imePadding add only the keyboard height above the bar and inset.
                SharedTransitionLayout(Modifier.padding(pad).consumeWindowInsets(pad)) {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        val reduced = rememberReducedMotion()
                        val current = step
                        if (current == null) { LoadingSkeleton(); return@CompositionLocalProvider }
                        Box {
                        NavHost(
                            nav, startDestination = Routes.HOME,
                            // Under the first-run overlay the app is hidden from TalkBack too.
                            modifier = if (firstRun) Modifier.clearAndSetSemantics {} else Modifier,
                            // Spec §4: each destination's Dissolving wrapper draws the dissolve; reduced motion swaps in a 100ms
                            // cross-fade. Anything to or from Pokémon detail keeps None here (detail sets its own transitions).
                            enterTransition = { if (reduced && dissolves()) fadeIn(tween(PokiMotion.reducedCrossfadeMs)) else EnterTransition.None },
                            exitTransition = { if (reduced && dissolves()) fadeOut(tween(PokiMotion.reducedCrossfadeMs)) else ExitTransition.None },
                        ) {
                            composable(Routes.HOME) { entry -> Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    data?.let {
                                        HomeScreen(it, snackbar, onOpen = { r -> if (tabs.any { t -> t.route == r }) goTop(r) else open(entry, r) }, onOpenUpdate = updateRequests::show, scrollToTop = remember(reselects) { reselects.of(Routes.HOME) },
                                            onWhatsNew = { release -> newerNotes = parseReleaseNotes(release.versionName, release.notes) })
                                    } ?: LoadingSkeleton()
                                }
                            } }
                            composable(Routes.SEARCH) { entry -> Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    data?.let {
                                        SearchScreen(
                                            it, onOpen = { r -> if (tabs.any { t -> t.route == r }) handoff(entry, r) else open(entry, r) },
                                            onOpenDexSearch = { q -> handoff(entry, Routes.DEX) { dexSearches.trySend(q) } },
                                            onBack = dropUnlessResumed { nav.popBackStack() },
                                        )
                                    } ?: LoadingSkeleton()
                                }
                            } }
                            composable(Routes.DEX) { entry -> Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    // One call, with and without the data: the search, the keyboard and an open sheet stay when it lands.
                                    PokemonBeside("dex", entry, data ?: NO_DATA) { openPokemon ->
                                        DexScreen(data, onOpenPokemon = openPokemon, searchRequests = remember(dexSearches) { dexSearches.receiveAsFlow() },
                                            onOpenCollection = { open(entry, Routes.COLLECTION) },
                                            onOpenMatchFinder = { open(entry, Routes.matchFinder(emptyList())) },
                                            onOpenAbility = { id -> open(entry, Routes.ability(id)) }, onOpenItem = { id -> open(entry, Routes.item(id)) },
                                            onOpenMove = { id -> open(entry, Routes.move(id)) },
                                            scrollToTop = remember(reselects) { reselects.of(Routes.DEX) },
                                            codesRequests = remember(dexCodes) { dexCodes.receiveAsFlow() }, onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } })
                                    }
                                }
                            } }
                            composable(Routes.CALC) { entry -> Dissolving {
                                data?.let {
                                    CalcScreen(
                                        it, remember(calcRequests) { calcRequests.receiveAsFlow() }, remember(calcSets) { calcSets.receiveAsFlow() }, snackbar,
                                        onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                        appScope = scope,
                                        onSpeedTiers = { nav.navigate(Routes.SPEED) { launchSingleTop = true } },
                                        onCounters = { nav.navigate(Routes.counters()) { launchSingleTop = true } },
                                        matchups = calcMatchups,
                                        onOpenTool = { r -> open(entry, r) },
                                        onProGo = { r -> goTool(entry, r) },
                                        vmOwner = appVmOwner,
                                        scrollToTop = remember(reselects) { reselects.of(Routes.CALC) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAMS) { entry -> Dissolving {
                                data?.let {
                                    ListWithPageBeside(
                                        "teams",
                                        onOpenPage = { id -> // a double tap must not push two editors
                                            if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.team(id))
                                        },
                                        onKeepPage = { id -> nav.navigate(Routes.team(id)) { launchSingleTop = true } },
                                        empty = { NothingSelected("Pick a team. Its page opens here.") },
                                        page = { id, close -> teamPage(entry, it, id, null, close) { removed -> scope.launch { offerUndoDelete(snackbar, removed) { container.teams.update { l -> restoredTo(l, removed) } } }; close(); true } },
                                    ) { openTeam ->
                                        TeamsScreen(it, snackbar, onOpenTeam = openTeam, onOpenCollection = { open(entry, Routes.COLLECTION) }, onBuild = { open(entry, Routes.build()) },
                                            scrollToTop = remember(reselects) { reselects.of(Routes.TEAMS) }, onOpenRoute = { r -> open(entry, r) })
                                    }
                                } ?: LoadingSkeleton()
                            } }
                            composable(
                                Routes.TEAM,
                                arguments = listOf(navArgument("id") { type = NavType.StringType }, navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null }),
                            ) { entry -> Dissolving {
                                data?.let {
                                    val id = entry.arguments?.getString("id").orEmpty()
                                    val openOn = entry.arguments?.getString("tab")?.let { name -> TeamTab.entries.firstOrNull { t -> t.name == name } }
                                    teamPage(entry, it, id, openOn, dropUnlessResumed { nav.popBackStack() }) { removed ->
                                        scope.launch { offerUndoDelete(snackbar, removed) { container.teams.update { l -> restoredTo(l, removed) } } }
                                        entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && nav.popBackStack()
                                    }
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.META) { entry -> Dissolving {
                                val d = data
                                if (META_READY && d != null) PokemonBeside("meta", entry, d) { openPokemon ->
                                    MetaScreen(
                                        d, onOpenPokemon = openPokemon, onOpenTournament = { id, team -> open(entry, Routes.tournament(id, team)) },
                                        onOpenTeam = { id -> open(entry, Routes.team(id)) },
                                        onFix = { team, problem -> openBuilder(entry, team, problem) },
                                        onPlanAgainst = { foe -> open(entry, Routes.planner(foe = foe)) },
                                        scrollToTop = remember(reselects) { reselects.of(Routes.META) }, moversAsked = moversAsked, show = metaShown(guide.card?.page),
                                    )
                                } else ComingSoonScreen("Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.")
                            } }
                            composable(Routes.SETTINGS) { entry -> Dissolving {
                                SettingsScreen(
                                    settingsVm, data, onBack = goBack, onOpen = { open(entry, settingsRoute(it)) },
                                    onOpenUpdate = updateRequests::show, onAppCheckAsked = { updateRequests.checkAsked = true }, onOpenGuide = { open(entry, Routes.GUIDE) },
                                    detail = { page, close -> settingsPage(page, close) },
                                )
                            } }
                            SettingsDetail.entries.forEach { page -> composable(settingsRoute(page)) { Dissolving { settingsPage(page, goBack) } } }
                            composable(Routes.SPEED) { entry -> Dissolving { data?.let { SpeedScreen(it, onOpenTeams = { handoff(entry, Routes.TEAMS) }, onProGo = { r -> goTool(entry, r) }, onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton() } }
                            val oneCounter: @Composable (NavBackStackEntry, GameData, String?, String?) -> Unit = { entry, d, threat, team ->
                                CounterScreen(d, threat, team, onOpenTeams = { handoff(entry, Routes.TEAMS) }, onOpenCalc = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } }, onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } })
                            }
                            composable(
                                Routes.COUNTERS,
                                arguments = listOf(
                                    navArgument("threat") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    navArgument("team") { type = NavType.StringType; nullable = true; defaultValue = null },
                                ),
                            ) { entry -> Dissolving {
                                data?.let {
                                    CountersPage(false, { oneCounter(entry, it, entry.arguments?.getString("threat"), entry.arguments?.getString("team")) }) {
                                        MatchFinderScreen(it, emptyList(), null, null, onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) })
                                    }
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.GUIDE) { Dissolving {
                                val finished by prefs.finishedLessons.collectAsStateWithLifecycle(emptySet())
                                GuideListPage(finished, startLesson)
                            } }
                            for (example in GuideRoutes.ALL) composable(example) { Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides null) { data?.let { GuideExamplePage(example, guide, it) } ?: LoadingSkeleton() }
                            } }
                            composable(Routes.TYPE_CHART) { Dissolving { data?.let { TypeChartScreen(it) } ?: LoadingSkeleton() } }
                            composable(Routes.REGULATION) { entry -> Dissolving { data?.let { d ->
                                val saved by container.teams.teams.collectAsStateWithLifecycle(null)
                                val under = remember(regulationFile, saved, d) {
                                    val file = regulationFile
                                    val reg = file?.regulations?.firstOrNull { it.name == d.regulation }
                                    if (reg == null) emptyList() else teamsUnder(saved?.teams.orEmpty(), reg, file) { id -> file.nameOf(id, d) }
                                }
                                RegulationScreen(d.regulation, d.rules, regulationFile, onOpen = { id -> open(entry, Routes.regulationDetail(id)) }, teams = under, onOpenTeam = { id -> open(entry, Routes.team(id)) })
                            } ?: LoadingSkeleton() } }
                            composable(Routes.REGULATION_DETAIL, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry -> Dissolving {
                                val file = regulationFile
                                if (data != null && file != null) RegulationDetailScreen(entry.arguments?.getString("id"), file, data, onOpenSpecies = { id -> open(entry, Routes.pokemon(id)) }) else LoadingSkeleton()
                            } }
                            composable(
                                Routes.POKEMON,
                                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                                // Reduced motion: the same 100ms cross-fade as every other screen, no scale (sharedPokemon drops the flight).
                                enterTransition = { if (reduced) fadeIn(tween(PokiMotion.reducedCrossfadeMs)) else fadeIn(tween(Motion.standardMs, easing = Motion.standard)) },
                                // Navigation seeks this with the back gesture, so it is also the predictive-back preview.
                                popExitTransition = {
                                    if (reduced) fadeOut(tween(PokiMotion.reducedCrossfadeMs))
                                    else fadeOut(tween(Motion.standardMs, easing = Motion.standard)) +
                                        scaleOut(tween(Motion.standardMs, easing = Motion.standard), targetScale = 0.9f)
                                },
                            ) { entry ->
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    val id = entry.arguments?.getString("id").orEmpty()
                                    // a double tap must not pop Home too
                                    data?.let { pokemonPage(entry, it, id, dropUnlessResumed { nav.popBackStack() }) } ?: LoadingSkeleton()
                                }
                            }
                            composable(
                                Routes.COMPARE,
                                arguments = listOf(navArgument("a") { type = NavType.StringType }, navArgument("b") { type = NavType.StringType; nullable = true; defaultValue = null }),
                            ) { entry -> Dissolving {
                                data?.let { CompareScreen(it, entry.arguments?.getString("a").orEmpty(), entry.arguments?.getString("b"), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.ABILITY, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry -> Dissolving {
                                data?.let { AbilityPage(it, entry.arguments?.getString("id").orEmpty(), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.ITEM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry -> Dissolving {
                                data?.let { ItemPage(it, entry.arguments?.getString("id").orEmpty(), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.MOVE, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry -> Dissolving {
                                data?.let { MovePage(it, entry.arguments?.getString("id").orEmpty(), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton()
                            } }
                            // Team brain (spec 3.3/3.4): each route calls its hook screen; entry points stay hidden behind the flags.
                            val str = { name: String -> navArgument(name) { type = NavType.StringType } }
                            val optional = { name: String -> navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null } }
                            composable(Routes.COLLECTION) { entry -> Dissolving {
                                data?.let {
                                    CollectionScreen(
                                        it, onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }, onAdd = { open(entry, Routes.COLLECTION_ADD) },
                                        onOpenBuild = { s, b -> open(entry, Routes.ownedBuild(s, b)) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.COLLECTION_ADD) { Dissolving {
                                data?.let { BulkAddScreen(it, onDone = dropUnlessResumed { nav.popBackStack() }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.OWNED_BUILD, arguments = listOf(str("species"), optional("build"))) { entry -> Dissolving {
                                data?.let { OwnedBuildScreen(it, entry.arg("species").orEmpty(), entry.arg("build"), onDone = dropUnlessResumed { nav.popBackStack() }) } ?: LoadingSkeleton()
                            } }
                            for (address in Routes.BUILD_PAGES) composable(address, arguments = listOf(optional("around"))) { entry -> Dissolving {
                                data?.let {
                                    BuildPage(
                                        it, entry.arg("around"), onOpenTeam = { id -> open(entry, Routes.team(id)) },
                                        nav = TeamPageNav(
                                            onOpenInCalc = { slot -> slotToCalc(entry, it, slot) }, onOpenCollection = { open(entry, Routes.COLLECTION) },
                                            onOpenTool = { r -> open(entry, r) }, onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) },
                                        ),
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.WEAKNESS, arguments = listOf(str("id"), str("type"))) { entry -> Dissolving {
                                data?.let {
                                    WeaknessScreen(
                                        it, entry.arg("id").orEmpty(), entry.arg("type").orEmpty(),
                                        onFix = { problem -> openBuilder(entry, entry.arg("id").orEmpty(), problem) },
                                        onOpenMatchFinder = { types, team -> open(entry, Routes.matchFinder(types, "resist", team)) },
                                        onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.MATCH_FINDER, arguments = listOf(optional("types"), optional("mode"), optional("team"))) { entry -> Dissolving {
                                data?.let {
                                    CountersPage(true, { oneCounter(entry, it, null, entry.arg("team")) }) {
                                        MatchFinderScreen(it, Routes.typesArg(entry.arg("types")), entry.arg("mode"), entry.arg("team"), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) })
                                    }
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.PLANNER, arguments = listOf(optional("team"), optional("meta"), optional("foe"))) { entry -> Dissolving {
                                data?.let { PlannerScreen(it, entry.arg("team"), entry.arg("meta")?.toIntOrNull(), entry.arg("foe")) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.META_CHECK, arguments = listOf(str("team"))) { entry -> Dissolving {
                                data?.let {
                                    MetaCheckScreen(
                                        it, entry.arg("team").orEmpty(), onPlan = { team, i -> open(entry, Routes.planner(team, i)) },
                                        onPlanFoe = { team, foe -> open(entry, Routes.planner(team, foe = foe)) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAM_COMPARE, arguments = listOf(optional("a"), optional("b"))) { entry -> Dissolving {
                                data?.let { CompareTeamsScreen(it, entry.arg("a"), entry.arg("b")) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAM_HISTORY, arguments = listOf(str("id"))) { entry -> Dissolving {
                                data?.let { d ->
                                    val id = entry.arg("id").orEmpty()
                                    HistoryScreen(d, id, onCompare = { a, b -> open(entry, Routes.teamDiff(id, a, b)) })
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAM_DIFF, arguments = listOf(str("id"), str("a"), str("b"))) { entry -> Dissolving {
                                data?.let { TeamDiffScreen(it, entry.arg("id").orEmpty(), entry.arg("a").orEmpty(), entry.arg("b").orEmpty()) } ?: LoadingSkeleton()
                            } }
                            // Pro tools (pro spec 4.3/4.4): each route calls its hook screen; entry points stay hidden behind the flags.
                            val int = { name: String -> navArgument(name) { type = NavType.IntType; defaultValue = -1 } }
                            fun NavBackStackEntry.slot() = arguments?.getInt("slot")?.takeIf { it >= 0 }
                            composable(Routes.PRO) { entry -> Dissolving {
                                data?.let { ProHubScreen(onOpen = { r -> if (tabs.any { t -> t.route == r }) handoff(entry, r) else open(entry, r) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TOURNAMENT, arguments = listOf(str("id"), optional("team"))) { entry -> Dissolving {
                                data?.let {
                                    TournamentScreen(
                                        it, entry.arg("id").orEmpty(), entry.arg("team")?.toIntOrNull(), onOpenTeam = { id -> open(entry, Routes.team(id)) },
                                        onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }, onPlanAgainst = { foe -> open(entry, Routes.planner(foe = foe)) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.MASS_CALC, arguments = listOf(optional("team"), int("slot"))) { entry -> Dissolving {
                                data?.let { MassCalcScreen(it, entry.arg("team"), entry.slot(), onOpenCalc = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.KO_ODDS) { Dissolving { data?.let { KoOddsScreen(it) { message, undo ->
                                scope.launch { if (snackbar.showResult(message, null, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo() }
                            } } ?: LoadingSkeleton() } }
                            composable(Routes.BOARD) { entry -> Dissolving { data?.let { BoardScreen(it, onOpenCalc = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } }) } ?: LoadingSkeleton() } }
                            composable(Routes.RULES) { entry -> Dissolving { data?.let { RulesScreen(it, onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton() } }
                            composable(Routes.TRACKER, arguments = listOf(optional("team"))) { entry -> Dissolving {
                                data?.let {
                                    TrackerScreen(
                                        it, entry.arg("team"), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) },
                                        onOpenMatch = { id -> open(entry, Routes.match(id)) }, onSwitchTool = { r -> goTool(entry, r) },
                                        onOpenCalc = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } }, onOpenMatchLog = { open(entry, Routes.matches()) },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            // Deleted at once, with Undo on the shell's snackbar: it shows over the match log.
                            fun matchDeleted(rec: MatchRecord, at: Int) {
                                scope.launch {
                                    val r = snackbar.showSnackbar("Match deleted", actionLabel = "Undo", duration = SnackbarDuration.Long)
                                    if (r == SnackbarResult.ActionPerformed && !container.matches.update { l -> restoredMatches(l, rec, at) }) snackbar.showSnackbar("Couldn't bring the match back.")
                                }
                            }
                            composable(Routes.MATCHES, arguments = listOf(optional("team"))) { entry -> Dissolving {
                                data?.let {
                                    val team = entry.arg("team")
                                    MatchLogScreen(
                                        it, team, onOpenMatch = { id -> open(entry, Routes.match(id)) }, onOpenStats = { t -> open(entry, Routes.matchStats(t)) },
                                        onOpenSeasons = { open(entry, Routes.SEASONS) }, onTrack = { open(entry, Routes.tracker(team)) },
                                        onOpenTeam = { id -> open(entry, Routes.team(id)) }, onFix = { match, team, problem -> openBuilder(entry, team, problem, match.id) },
                                        onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }, onDeleted = ::matchDeleted,
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.MATCH_EDIT, arguments = listOf(str("id"))) { entry -> Dissolving {
                                data?.let {
                                    MatchEditScreen(it, entry.arg("id").orEmpty(), onDone = dropUnlessResumed { nav.popBackStack() }, onDeleted = ::matchDeleted)
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.MATCH_STATS, arguments = listOf(optional("team"))) { entry -> Dissolving {
                                data?.let { MatchStatsScreen(it, entry.arg("team"), onOpenPokemon = { id -> open(entry, Routes.pokemon(id)) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.SEASONS) { entry -> Dissolving {
                                data?.let { SeasonsScreen(onOpenMatches = { open(entry, Routes.matches()) }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.DRILLS, arguments = listOf(optional("mode"))) { entry -> Dissolving {
                                data?.let { DrillsScreen(it, entry.arg("mode"), onOpenCalc = { inputs -> handoff(entry, Routes.CALC) { calcMatchups.trySend(inputs) } }) } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAM_SHEET, arguments = listOf(str("team"))) { entry -> Dissolving {
                                data?.let { TeamSheetScreen(it, entry.arg("team").orEmpty()) } ?: LoadingSkeleton()
                            } }
                        }
                        // First run: full screen above the app, which stays composed underneath. No bars show meanwhile (tab is
                        // null); system back goes one question back. The empty pointerInput
                        // keeps taps from reaching Home underneath.
                        if (firstRun) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) {}) {
                            // The team is looked for from the pick on, behind the other questions.
                            val firstTeam: FirstTeamViewModel = viewModel(key = "first-team", factory = viewModelFactory { initializer {
                                FirstTeamViewModel(container.repository.data.filterNotNull().flatMapLatest { d -> container.builderHub.builders(d).map { BuildEngine(d, it) } }, container.teams)
                            } })
                            val firstTeamUi by firstTeam.ui.collectAsStateWithLifecycle()
                            val firstPick by prefs.firstPick.collectAsStateWithLifecycle(null)
                            LaunchedEffect(firstPick, format) { firstTeam.look(firstPick?.ifEmpty { null }, format) }
                            // A step gone back to, until it is answered again; the stored flags keep the furthest one.
                            var backTo by rememberSaveable { mutableStateOf<FirstRunStep?>(null) }
                            val at = current?.let { backTo ?: it }
                            val answered = { if (at != null && current != null) backTo = stepAfter(at, current) }
                            DisposableEffect(at) { askingSounds = at == FirstRunStep.EXTRAS; onDispose { askingSounds = false } }
                            when (at) {
                                FirstRunStep.LOOK -> FirstRunLookScreen(
                                    dark, { d -> scope.launch { prefs.setThemeMode(if (d) ThemeMode.DARK else ThemeMode.LIGHT) } },
                                    { answered(); scope.launch { prefs.setLookAsked() } }, { backTo = stepBefore(at) },
                                )
                                FirstRunStep.PICK -> data?.let { d ->
                                    // Answered again from the finished team, it leads straight back there: the questions between are answered.
                                    FirstRunPickScreen(d, appUsage(d), { id -> if (current == FirstRunStep.TEAM) backTo = null else answered(); scope.launch { prefs.setFirstPick(id) } }, { backTo = stepBefore(at) })
                                } ?: LoadingSkeleton()
                                FirstRunStep.EXTRAS -> FirstRunExtrasScreen(
                                    soundsPref && audioChoices.music, soundsPref && audioChoices.sounds, rememberPhoneSilent(),
                                    { v -> scope.launch { if (v) prefs.setSounds(true); prefs.updateAudioChoices { it.copy(music = v) } } },
                                    { v -> scope.launch { if (v) prefs.setSounds(true); prefs.updateAudioChoices { it.copy(sounds = v) }; if (v) container.audio.effects.preview(SoundEvent.ToggleOn, audioChoices) } },
                                    OFFLINE_PICTURES_APPROX_MB,
                                    // Stored first, so the answer is kept even if starting the download fails.
                                    { pictures -> answered(); scope.launch { prefs.setExtrasAsked(); if (pictures) container.downloadPictures() } }, { backTo = stepBefore(at) },
                                ) { FirstRunAlerts(settingsVm) }
                                FirstRunStep.TEAM -> data?.let { d ->
                                    val pick = firstPick.orEmpty()
                                    // The guide's lesson or the team's page opens under this screen before it goes.
                                    fun keep(then: (String) -> Unit) = firstTeam.keep { id -> then(id); prefs.setFirstRunDone(tourSeen = true) }
                                    FirstRunTeamScreen(
                                        displayName(d, pick), firstTeamUi, d, onKeep = { keep { id -> nav.navigate(Routes.team(id)) { launchSingleTop = true } } },
                                        onTour = { keep { startLesson(LESSON_WAY) } }, onBasics = { keep { startLesson(LESSON_BASICS) } }, onOther = { backTo = FirstRunStep.PICK },
                                        onSkip = { firstTeam.look(null); scope.launch { prefs.setFirstRunDone(tourSeen = false) } }, onRetry = firstTeam::retry, onBack = { backTo = stepBefore(at) },
                                    )
                                } ?: LoadingSkeleton()
                                FirstRunStep.FORMAT -> FirstRunFormatScreen({ f -> answered(); scope.launch { prefs.setFormat(f); prefs.setFormatAsked() } }, format)
                                FirstRunStep.VIEW -> {
                                    val shown by remember(format) { container.meta.shownUsage(format == BattleFormat.DOUBLES) }.collectAsStateWithLifecycle(null)
                                    val moved by produceState<LiveMovers?>(null, format) { value = container.meta.liveMovers(format == BattleFormat.DOUBLES) }
                                    val samples = remember(data, shown, moved) { detailSamples(data, shown, moved) }
                                    FirstRunViewScreen(samples, { pro -> answered(); scope.launch { prefs.setViewChoice(pro) } }, { backTo = stepBefore(at) }, proModePref)
                                }
                                else -> Unit
                            }
                        }
                        }
                    }
                }
            }
                }
              }
              }
            }
            // A team shared into the app or a pokepast.es link: preview, then import and open it. Waits for first run (the share
            // stays in incoming), so the sheet never covers the first-run screens.
            if (!firstRun && !guide.running) data?.let { IncomingTeamHost(it) { id -> nav.navigate(Routes.team(id)) { launchSingleTop = true } } }
            var askGuide by rememberSaveable { mutableStateOf(false) }
            // Never over first run; it opens on its own only once the data is ready, and at most once per launch.
            // The crash pop-up comes first: the update dialog opens on its own only after it was checked and closed.
            var crashNotice by rememberSaveable { mutableStateOf(app.pokihelp.core.crash.CrashNoticeState.CHECKING) }
            if (!firstRun) UpdateDialogHost(container.updates, container.apkUpdater, container.downloadNotice, prefs, updateRequests, dataReady = dataState is DataState.Ready && !guide.running && !askGuide && app.pokihelp.core.crash.updateDialogMayOpen(crashNotice))
            // Remembered here, outside the sheets: the feedback sheet closes before its link opens.
            val openIssue = rememberIssueOpener { m -> scope.launch { snackbar.showSnackbar(m) } }
            if (!firstRun && (whatsNewOpen || newerNotes != null)) WhatsNewHost(BuildConfig.VERSION_NAME, openIssue, newerNotes) { whatsNewOpen = false; newerNotes = null }
            // Once after a crash: Report bug opens the log's page, or Not now.
            if (!firstRun) app.pokihelp.core.crash.CrashNoticeHost({ nav.navigate(Routes.LAST_CRASH) { launchSingleTop = true } }) { crashNotice = it }
            // Asked once when first run is over: the guide now, or where to find it later. Not while the settings can't be read: it looks unseen then, and closing it could not be saved.
            LaunchedEffect(prefs, step, settingsUnreadable) {
                if (step != FirstRunStep.DONE || settingsUnreadable || guide.running) return@LaunchedEffect
                if (shouldOfferGuide(true, prefs.tourSeen.first(), isUpgrade(firstInstallTime, lastUpdateTime))) { nav.currentBackStackEntryFlow.first(); askGuide = true }
            }
            if (askGuide && !firstRun && !guide.running) GuideAskDialog({ askGuide = false; startLesson(LESSON_WAY) }, { askGuide = false; scope.launch { prefs.setTourSeen(true) } })
            GuideHost(guide, ::guideGo, onFinished = { id -> scope.launch { prefs.addFinishedLesson(id) } }) { scope.launch { prefs.setTourSeen(true) } }
          } } } }
        }
    }
}

/** Pages with live data whose offline line the shell draws under the top bar. Home, Dex, Meta, a team and a Pokémon draw it themselves: tabs or a header stand in between. */
internal fun showsLiveData(route: String?): Boolean = route in setOf(
    Routes.CALC, Routes.SPEED, Routes.COUNTERS, Routes.ABILITY, Routes.ITEM, Routes.MOVE, Routes.REGULATION_DETAIL, Routes.WEAKNESS, Routes.MATCH_FINDER, Routes.PLANNER, Routes.META_CHECK,
    Routes.TOURNAMENT, Routes.MASS_CALC, Routes.RULES, Routes.BOARD, Routes.BUILD, Routes.BEST_SIX, Routes.GUIDED, Routes.DRILLS, Routes.TEAM_SHEET, Routes.COLLECTION,
)

/** Pushed pages that draw their own top bar. */
internal fun drawsOwnBar(route: String?): Boolean = route in Routes.SETTINGS_PAGES || route in setOf(Routes.TRACKER, Routes.MATCHES, Routes.MATCH_EDIT, Routes.MATCH_STATS, Routes.SEASONS, Routes.OWNED_BUILD)

/** Keeps the notes of a newer version over a rotation, as the changelog text they came from. */
private val ReleaseSaver = Saver<Release?, List<String>>(
    save = { r -> r?.let { listOf(it.version, changelogText(it)) } }, restore = { (version, text) -> parseReleaseNotes(version, text) },
)

/** Spec §4: tab switches and the listed pushes and pops dissolve; anything to or from Pokémon detail keeps detail's own flight. */
internal fun dissolveBetween(from: String?, to: String?): Boolean = from != Routes.POKEMON && to != Routes.POKEMON

private fun AnimatedContentTransitionScope<NavBackStackEntry>.dissolves(): Boolean =
    dissolveBetween(initialState.destination.route, targetState.destination.route)

/**
 * One destination inside the pixel dissolve. The routes come from the NavHost transition this destination animates in
 * (its parent transition's segment), so a navigation to or from Pokémon detail gets no mask. Min constraints pass through,
 * so the screen measures exactly as it did unwrapped.
 */
@Composable
private fun AnimatedContentScope.Dissolving(content: @Composable () -> Unit) {
    val segment = transition.parentTransition?.segment
    val on = dissolveBetween(
        (segment?.initialState as? NavBackStackEntry)?.destination?.route,
        (segment?.targetState as? NavBackStackEntry)?.destination?.route,
    )
    Box(Modifier.pixelDissolve(this, on), propagateMinConstraints = true) { content() }
}

@Composable
private fun LoadingSkeleton(modifier: Modifier = Modifier) {
    // A header card over list rows: most routes that wait here open on a summary and a list.
    Column(modifier.fillMaxSize().padding(screenPadding())) { SkeletonPage(rows = 6) }
}

/** The tab top bar's widths in dp, from the pieces it draws. [MainTopBar] picks the pill's text with these and the tests check them. */
internal object TopBarGeometry {
    const val TARGET = 48f
    /** Every action is unboxed: its 24dp glyph sits centred in the 48dp target. */
    const val BAR_INSET = 12f
    /** M3's own padding at the end of the actions row. */
    const val M3_END = 4f
    /** M3 lays the title out 16dp in (a narrow window only draws it further left). */
    const val TITLE_START = 16f
    /** Left over when the pill picks its text, for rounding. */
    fun spare(large: Boolean) = if (large) 1f else 4f
    /** Large text needs the room: the actions reach over M3's own end padding to the window's edge. */
    fun end(large: Boolean) = if (large) 0f else M3_END

    /** The format pill: its side padding (10dp, 5dp with [large] text), the label, 6dp and the 10dp chevron (dropped when even the short label is tight); at least a 48dp target. */
    fun pill(labelDp: Float, chevron: Boolean = true, large: Boolean = false) = maxOf(TARGET, 2 * (if (large) 5f else 10f) + labelDp + (if (chevron) 6f + 10f else 0f))
    /** Space after the last action so its glyph edge lines up with the content: the glyph has [BAR_INSET] of its own. */
    fun spacer(pad: Float, inset: Float = BAR_INSET) = maxOf(0f, pad - inset - M3_END)
    /** The title row's space between the title and the pill, as pillGap draws it. */
    fun pillGap(large: Boolean) = if (large) 4f else 12f
    /** The title, the pill (in the title slot, not an action) and [actions] 48dp targets: three at most (Home: search, the bell and Settings). */
    fun width(pad: Float, titleDp: Float, pillLabelDp: Float, actions: Int, chevron: Boolean = true, large: Boolean = false) =
        TITLE_START + titleDp + pillGap(large) + pill(pillLabelDp, chevron, large) + actions * TARGET + spacer(pad) + end(large)
}

/** One top-level tab's bar: its title's width and how many actions it can show (see [barActions]). */
internal class TopBarSpec(val titleDp: Float, val actions: Int)

/** The five top-level tabs, in the order of the bar. */
internal enum class BarTab { Home, Dex, Calc, Teams, Meta }

/**
 * What a tab's bar shows as actions: Home search, the what's-new bell and Settings, Teams search and More, Calc search
 * and (when its screen has help) "?", Meta nothing (its search and "?" stand in the row under its tabs); never more than two besides More and the bell. A [pushed] copy of Home (it has the back
 * arrow) leaves the bell to the Home tab itself, so it still fits a 320dp bar.
 */
internal fun barActions(tab: BarTab, help: Boolean = true, pushed: Boolean = false): List<String> = when (tab) {
    BarTab.Home -> listOfNotNull("search", "whatsNew".takeUnless { pushed }, "settings")
    BarTab.Teams -> listOf("search", "more")
    BarTab.Dex -> listOfNotNull("help".takeIf { help }) // A3: the Dex's own search field is its one search
    BarTab.Meta -> emptyList()
    BarTab.Calc -> listOfNotNull("help".takeIf { help }, "search")
}

/**
 * The bars of all top-level tabs (Home first), with the actions each can show; [MainTopBar] and its test both build the list here.
 * [backOn] is the tab drawn as a pushed copy (a handoff put it on top): its back arrow is one more 48dp target.
 */
internal fun topBarSpecs(tabTitles: List<String>, backOn: BarTab? = null, titleDp: (String) -> Float): List<TopBarSpec> =
    tabTitles.mapIndexed { i, t ->
        val pushed = BarTab.entries[i] == backOn
        TopBarSpec(titleDp(t), barActions(BarTab.entries[i], pushed = pushed).size + (if (pushed) 1 else 0))
    }

/** The pill's text and whether it keeps its chevron, chosen once from the tightest bar so every tab reads alike. */
internal fun pillFor(format: BattleFormat, regulation: String?, pad: Float, availableDp: Float, bars: List<TopBarSpec>, large: Boolean = false, labelDp: (String) -> Float): Pair<String, Boolean> {
    fun fits(text: String, chevron: Boolean) = bars.all { TopBarGeometry.width(pad, it.titleDp, labelDp(text), it.actions, chevron, large) + TopBarGeometry.spare(large) <= availableDp }
    val text = fitPillText(format, regulation) { fits(it, true) }
    return text to fits(text, true)
}

/** What TalkBack hears on the folded control. */
internal fun battleSetupSpoken(format: BattleFormat, regulation: String?): String =
    "Battle format and regulation: " + listOfNotNull(FORMAT_NAMES[format.ordinal], regulation).joinToString(", ")

private val NoInsets = WindowInsets(0, 0, 0, 0)

/** "Doubles · M-D", or only the format while the game data loads. */
internal fun formatPillText(format: BattleFormat, regulation: String?): String =
    listOfNotNull(FORMAT_NAMES[format.ordinal], regulation).joinToString(" · ")

/** The full pill text when [fits], else the format alone: the pill shortens, it is never clipped. */
internal fun fitPillText(format: BattleFormat, regulation: String?, fits: (String) -> Boolean): String =
    formatPillText(format, regulation).let { if (fits(it)) it else formatPillText(format, null) }

@Composable
internal fun MainTopBar(
    title: String, format: BattleFormat, regulation: String?,
    onSearch: () -> Unit, barTab: BarTab, onFormat: (BattleFormat) -> Unit, onRegulation: () -> Unit, onSettings: () -> Unit,
    foldTitles: List<String>, // every tab's title, Home first: the pill is chosen from the tightest bar
    whatsNewDot: Boolean = false, // Home's bell: this version's notes are not opened yet
    onWhatsNew: () -> Unit = {},
    help: HelpTopic? = null,
    more: MoreAction? = null,
    onBack: (() -> Unit)? = null, // set on a pushed tab copy: draws the back arrow, counted as one more 48dp target
    regulationDates: String? = null, // when the regulation runs, for the pill's pop-up
    low: Boolean = false, // a landscape phone: one line, with the page's [tabs] and what it puts at its [end]
    tabs: TopBarTabs.Tabs? = null,
    end: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.pokiType
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    var setupOpen by rememberSaveable { mutableStateOf(false) }
    fun textWidth(text: String, style: TextStyle) = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
    val pad = screenPadding()
    val large = isLargeText()
    val drawn = barActions(barTab, help = help != null, pushed = onBack != null) // what this bar draws: the one list the width model counts
    val pill: @Composable (String, Boolean) -> Unit = { text, chevron ->
        SelectPill(text, { setupOpen = true }, spoken = battleSetupSpoken(format, regulation), action = "Change battle format or open regulation", chevron = chevron)
    }
    val icons: @Composable () -> Unit = {
        if ("search" in drawn) PixelIconButton(PixelIcons.search, "Search", onSearch, Modifier.tourSpot(TourSpot.Search), boxed = false)
        // Home only: the bell opens this version's notes; its dot shows until they are opened.
        if ("whatsNew" in drawn) WhatsNewBell(whatsNewDot, onWhatsNew)
        // Home only: Settings (the gear glyph) opens Settings.
        if ("settings" in drawn) PixelIconButton(Glyphs.gear.icon, "Settings", onSettings, Modifier.tourSpot(TourSpot.Settings), boxed = false)
        // Teams only, once the screen has said what its menu holds.
        if ("more" in drawn && more != null) PixelIconButton(PixelIcons.more, more.spoken, more.onOpen, boxed = false)
    }
    if (low) OneLineTopBar(
        title, tabs?.labels.orEmpty(), tabs?.selected ?: 0, tabs?.onSelect ?: {}, tabsModifier = Modifier.tourSpot(TourSpot.DexTabs.takeIf { barTab == BarTab.Dex }), navigationIcon = onBack?.let { back -> { PixelIconButton(PixelIcons.back, "Back", back, boxed = false) } },
        titleEnd = { pill(formatPillText(format, regulation), true) },
    ) {
        if (help != null && "help" in drawn) TopBarHelpAction(help)
        icons()
        end?.invoke()
    } else BoxWithConstraints {
        // One answer for all tabs, from the tightest bar: the narrow window shortens the pill, then drops its chevron.
        // Measured once per titles, text size and width, not on every recomposition of the bar.
        val backTab = barTab.takeIf { onBack != null }
        val bars = remember(foldTitles, backTab, type, density, measurer) { topBarSpecs(foldTitles, backTab) { textWidth(it, type.title).value } }
        val (pillText, chevron) = remember(format, regulation, pad, maxWidth, bars, large, type, density, measurer) {
            pillFor(format, regulation, pad.value, maxWidth.value, bars, large) { textWidth(it, type.label).value }
        }
        PixelTopAppBar(
            title = title, help = help.takeIf { "help" in drawn },
            navigationIcon = onBack?.let { back ->
                { PixelIconButton(PixelIcons.back, "Back", back, Modifier.padding(start = (pad - (TopBarGeometry.BAR_INSET + TopBarGeometry.M3_END).dp).coerceAtLeast(0.dp)), boxed = false) }
            },
            titleEnd = { pill(pillText, chevron) },
            actions = { Row(Modifier.layout { m, k ->
                val p = m.measure(k)
                layout((p.width - (TopBarGeometry.M3_END - TopBarGeometry.end(large)).dp.roundToPx()).coerceAtLeast(0), p.height) { p.placeRelative(0, 0) }
            }) {
                icons()
                // The last glyph's edge lines up with the content below (M3 adds 4dp of its own).
                Spacer(Modifier.width(TopBarGeometry.spacer(pad.value).dp))
            } },
        )
    }
    if (setupOpen) BattleFormatDialog(format, regulation, regulationDates, onFormat, { setupOpen = false; onRegulation() }) { setupOpen = false }
}

/** The format pill, opened: Doubles or Singles, applied at once, and the regulation with its own page. */
@Composable
internal fun BattleFormatDialog(format: BattleFormat, regulation: String?, dates: String?, onFormat: (BattleFormat) -> Unit, onRegulation: () -> Unit, onDismiss: () -> Unit) =
    PixelDialog(onDismiss, Modifier.semantics { paneTitle = BATTLE_FORMAT }) { BattleFormatBody(format, regulation, dates, onFormat, onRegulation, onDismiss) }

private const val BATTLE_FORMAT = "Battle format"

@Composable
private fun ColumnScope.BattleFormatBody(format: BattleFormat, regulation: String?, dates: String?, onFormat: (BattleFormat) -> Unit, onRegulation: () -> Unit, onDismiss: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    DialogTitle(BATTLE_FORMAT, onDismiss)
    Column {
        SegmentedControl(FORMAT_NAMES, format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.fillMaxWidth())
        if (regulation != null) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text("Regulation $regulation", Modifier.weight(1f), style = t.cardTitle)
                if (dates != null) Text(dates, style = t.caption, color = soft)
            }
            PixelDivider()
            Row(
                Modifier.fillMaxWidth().intoPadding(bottom = 12.dp).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onRegulation),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Text("Rules and schedule", Modifier.weight(1f), style = t.body, fontWeight = FontWeight.Medium)
                PixelGlyph(Glyphs.chevronRight, tint = soft)
            }
        }
    }
}

/** After a delete on the team page: Undo puts the team back, and is offered again if that can't be saved. */
private suspend fun offerUndoDelete(snackbar: SnackbarHostState, removed: RemovedTeam, restore: suspend () -> Boolean) {
    val name = removed.team.name.ifBlank { "team" }
    var message = "Deleted $name"
    while (snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
        val ok = try { restore() } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
        if (ok) return
        message = "Couldn't restore $name"
    }
}

@Composable
internal fun SubTopBar(title: String, help: HelpTopic?, actions: @Composable RowScope.() -> Unit = {}, onBack: () -> Unit) {
    PixelTopAppBar(title, help = help, actions = actions, navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = (screenPadding() - (TopBarGeometry.BAR_INSET + TopBarGeometry.M3_END).dp).coerceAtLeast(0.dp)), boxed = false) })
}

@Preview(showBackground = true) @Composable private fun TopBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Home", BattleFormat.DOUBLES, "M-D", {}, BarTab.Home, {}, {}, {}, listOf("Home", "Dex", "Calc", "Teams", "Meta")) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TopBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { MainTopBar("Teams", BattleFormat.SINGLES, "M-D", {}, BarTab.Teams, {}, {}, {}, listOf("Home", "Dex", "Calc", "Teams", "Meta")) } }
@Preview(showBackground = true, widthDp = 360) @Composable private fun TopBarNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Home", BattleFormat.DOUBLES, "M-D", {}, BarTab.Home, {}, {}, {}, listOf("Home", "Dex", "Calc", "Teams", "Meta")) } }
@Preview(showBackground = true) @Composable private fun NavBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { PixelNavigationBar(navItems, 0, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { PixelNavigationBar(navItems, 2, {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun NavBarNarrowLargeText() =
    PokiHelpTheme(darkTheme = false) { Surface { PixelNavigationBar(navItems, 3, {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun TopBarNarrowLargeText() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Home", BattleFormat.DOUBLES, "M-D", {}, BarTab.Home, {}, {}, {}, listOf("Home", "Dex", "Calc", "Teams", "Meta")) } }
@Preview(showBackground = true, widthDp = 411) @Composable private fun TopBarRegular() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Teams", BattleFormat.DOUBLES, "M-D", {}, BarTab.Teams, {}, {}, {}, listOf("Home", "Dex", "Calc", "Teams", "Meta")) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun BattleFormatNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { PixelDialogSurface { BattleFormatBody(BattleFormat.DOUBLES, "M-D", "Since 1 Dec 2026", {}, {}, {}) } } }
@Preview(showBackground = true, heightDp = 480) @Composable private fun NavRailLight() =
    PokiHelpTheme(darkTheme = false) { Surface { Row { PixelNavigationRail(navItems, 1, {}) } } }

internal fun NavBackStackEntry.arg(name: String) = arguments?.getString(name)

/** The build around [around], from the message that its team is ready: the page on top when that is the one, else a new one, so Back still finds the other. */
internal fun NavController.openBuild(around: String?) {
    val top = currentBackStackEntry
    val there = top?.destination?.route in Routes.BUILD_PAGES && top?.arg("around") == around
    if (!there) navigate(Routes.build(around))
}
