package app.pokihelp.ui

import android.app.Activity
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import app.pokihelp.core.designsystem.Motion
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.lifecycle.Lifecycle
import androidx.compose.material3.ScaffoldDefaults
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavType
import androidx.navigation.navArgument
import app.pokihelp.feature.dex.DetailScreen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.pokihelp.AppContainer
import app.pokihelp.R
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ProvideReducedMotion
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.feature.calc.CalcScreen
import app.pokihelp.feature.home.HomeScreen
import app.pokihelp.feature.placeholder.ComingSoonScreen
import app.pokihelp.feature.regulation.RegulationScreen
import app.pokihelp.feature.settings.SettingsScreen
import app.pokihelp.feature.settings.SettingsViewModel
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.statusBarsPadding
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalConfiguration

object Routes {
    const val HOME = "home"
    const val DEX = "dex"
    const val CALC = "calc"
    const val TEAMS = "teams"
    const val META = "meta"
    const val SETTINGS = "settings"
    const val REGULATION = "regulation"
    const val POKEMON = "pokemon/{id}"
    fun pokemon(id: String) = "pokemon/$id"
}

/** Screens read the app wiring from here, e.g. `viewModel(factory = viewModelFactory { initializer { X(LocalAppContainer.current...) } })`. */
val LocalAppContainer = compositionLocalOf<AppContainer> { error("AppContainer not provided") }

private class Tab(val route: String, val label: String, val icon: Int, val title: String)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", R.drawable.ic_home, "PokiHelp"),
    Tab(Routes.DEX, "Dex", R.drawable.ic_catalog, "Dex"),
    Tab(Routes.CALC, "Calc", R.drawable.ic_calculate, "Calc"),
    Tab(Routes.TEAMS, "Teams", R.drawable.ic_groups, "Teams"),
    Tab(Routes.META, "Meta", R.drawable.ic_insights, "Meta"),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PokiHelpAppUi(container: AppContainer) {
    val prefs = container.preferences
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val format by prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val reducedMotionPref by prefs.reducedMotion.collectAsStateWithLifecycle(false)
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
    val appVm: AppViewModel = viewModel(factory = viewModelFactory { initializer { AppViewModel(container.repository, launchAppUpdateCheck = { container.updates.check(force = false) }) } })
    val settingsVm: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container.repository, prefs, container.updates) } },
    )
    val dataState by appVm.state.collectAsStateWithLifecycle()
    val data = (dataState as? DataState.Ready)?.data
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: Routes.HOME
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Buffered so a tap made before Home is composed still focuses its search field once.
    val searchRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    // Detail's "Open in calc" hands the species to the Calc tab, which may not be composed yet.
    val calcRequests = remember { Channel<String>(Channel.CONFLATED) }
    LaunchedEffect(appVm) { appVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(settingsVm) { settingsVm.messages.collect { snackbar.showSnackbar(it) } }

    fun goTop(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    CompositionLocalProvider(LocalAppContainer provides container) {
        PokiHelpTheme(darkTheme = dark) {
          ProvideReducedMotion(reducedMotionPref) {
            val tab = tabs.firstOrNull { it.route == route }
            Scaffold(
                topBar = {
                    if (tab != null) MainTopBar(
                        title = tab.title, format = format, regulation = data?.regulation?.removePrefix("Reg "),
                        onSearch = { searchRequests.trySend(Unit); goTop(Routes.HOME) },
                        onFormat = { f -> scope.launch { prefs.setFormat(f) } },
                        onRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                        onSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    ) else if (route != Routes.POKEMON) SubTopBar(if (route == Routes.SETTINGS) "Settings" else "Regulation") { nav.popBackStack() }
                },
                bottomBar = {
                    if (tab != null) NavigationBar {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = t.route == route, onClick = { goTop(t.route) },
                                icon = { Icon(painterResource(t.icon), null) }, label = { Text(t.label) },
                            )
                        }
                    }
                },
                snackbarHost = { SnackbarHost(snackbar, if (route == Routes.POKEMON) Modifier.navigationBarsPadding() else Modifier) },
                // The detail hero runs under the status bar and pads itself.
                contentWindowInsets = if (route == Routes.POKEMON) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            ) { pad ->
                SharedTransitionLayout(Modifier.padding(pad)) {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavHost(
                            nav, startDestination = Routes.HOME,
                            enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
                        ) {
                            composable(Routes.HOME) { entry ->
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    data?.let {
                                        HomeScreen(
                                            it, remember(searchRequests) { searchRequests.receiveAsFlow() },
                                            onOpenRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                                            onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                            onOpenPokemon = { id -> // a double tap must not push two details
                                                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.pokemon(id))
                                            },
                                        )
                                    } ?: LoadingSkeleton()
                                }
                            }
                            composable(Routes.DEX) { ComingSoonScreen(R.drawable.ic_catalog, "Dex arrives soon", "Browse every legal Pokémon, moves and abilities.") }
                            composable(Routes.CALC) {
                                data?.let {
                                    CalcScreen(
                                        it, remember(calcRequests) { calcRequests.receiveAsFlow() },
                                        onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                    )
                                } ?: LoadingSkeleton()
                            }
                            composable(Routes.TEAMS) { ComingSoonScreen(R.drawable.ic_groups, "Teams arrive soon", "Build a team and see its weak spots.") }
                            composable(Routes.META) { ComingSoonScreen(R.drawable.ic_insights, "Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") }
                            composable(Routes.SETTINGS) { SettingsScreen(settingsVm, data) }
                            composable(Routes.REGULATION) { data?.let { RegulationScreen(it.regulation, it.rules) } ?: LoadingSkeleton() }
                            composable(
                                Routes.POKEMON,
                                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                                enterTransition = { fadeIn(tween(Motion.standardMs, easing = Motion.standard)) },
                                // Navigation seeks this with the back gesture, so it is also the predictive-back preview.
                                popExitTransition = {
                                    fadeOut(tween(Motion.standardMs, easing = Motion.standard)) +
                                        scaleOut(tween(Motion.standardMs, easing = Motion.standard), targetScale = 0.9f)
                                },
                            ) { entry ->
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    val id = entry.arguments?.getString("id").orEmpty()
                                    data?.let {
                                        DetailScreen(
                                            it, id,
                                            onBack = dropUnlessResumed { nav.popBackStack() }, // a double tap must not pop Home too
                                            // Pop first so the Home tab afterwards shows Home, not this detail.
                                            onOpenInCalc = { sid -> // a second tap during the exit fade must not pop the restored Calc
                                                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { calcRequests.trySend(sid); nav.popBackStack(); goTop(Routes.CALC) }
                                            },
                                            onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                        )
                                    } ?: LoadingSkeleton()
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

@Composable
private fun LoadingSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth().height(96.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(220.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(160.dp))
    }
}

@Composable
private fun MainTopBar(
    title: String, format: BattleFormat, regulation: String?,
    onSearch: () -> Unit, onFormat: (BattleFormat) -> Unit, onRegulation: () -> Unit, onSettings: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The bottom nav already names the tab; on narrow phones the title would only ellipsize.
        if (LocalConfiguration.current.screenWidthDp >= 400) Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else Spacer(Modifier.weight(1f))
        IconButton(onSearch) { Icon(painterResource(R.drawable.ic_search), "Search") }
        SegmentedControl(listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.width(152.dp), showCheck = false)
        if (regulation != null) Surface(
            onClick = onRegulation,
            modifier = Modifier.padding(horizontal = 2.dp).widthIn(min = 48.dp).heightIn(min = 48.dp)
                .semantics { onClick(label = "Open regulation") { onRegulation(); true } },
            shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(regulation, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
        IconButton(onSettings) { Icon(painterResource(R.drawable.ic_account_circle), "Settings") }
    }
}

@Composable
private fun SubTopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
        Text(title, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge)
    }
}

@Preview(showBackground = true) @Composable private fun TopBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("PokiHelp", BattleFormat.DOUBLES, "M-D", {}, {}, {}, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun TopBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { MainTopBar("Teams", BattleFormat.SINGLES, "M-D", {}, {}, {}, {}) } }
@Preview(showBackground = true, widthDp = 360) @Composable private fun TopBarNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("PokiHelp", BattleFormat.DOUBLES, "M-D", {}, {}, {}, {}) } }
