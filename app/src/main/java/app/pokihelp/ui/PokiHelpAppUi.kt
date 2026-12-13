package app.pokihelp.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.feature.home.HomeScreen
import app.pokihelp.feature.placeholder.ComingSoonScreen
import app.pokihelp.feature.regulation.RegulationScreen
import app.pokihelp.feature.settings.SettingsScreen
import app.pokihelp.feature.settings.SettingsViewModel
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.statusBarsPadding
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val DEX = "dex"
    const val CALC = "calc"
    const val TEAMS = "teams"
    const val META = "meta"
    const val SETTINGS = "settings"
    const val REGULATION = "regulation"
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

@Composable
fun PokiHelpAppUi(container: AppContainer) {
    val prefs = container.preferences
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val dynamic by prefs.dynamicColor.collectAsStateWithLifecycle(true)
    val format by prefs.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val appVm: AppViewModel = viewModel(factory = viewModelFactory { initializer { AppViewModel(container.repository) } })
    val settingsVm: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container.repository, prefs, container.updates) } },
    )
    val dataState by appVm.state.collectAsStateWithLifecycle()
    val data = (dataState as? DataState.Ready)?.data
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: Routes.HOME
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val show: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    LaunchedEffect(appVm) { appVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(container) { container.updates.check(force = false) }

    fun goTop(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalAppContainer provides container) {
        PokiHelpTheme(darkTheme = dark, dynamicColor = dynamic) {
            val tab = tabs.firstOrNull { it.route == route }
            Scaffold(
                topBar = {
                    if (tab != null) MainTopBar(
                        title = tab.title, format = format, regulation = data?.regulation?.removePrefix("Reg "),
                        onSearch = { goTop(Routes.HOME) },
                        onFormat = { f -> scope.launch { prefs.setFormat(f) } },
                        onRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                        onSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    ) else SubTopBar(if (route == Routes.SETTINGS) "Settings" else "Regulation") { nav.popBackStack() }
                },
                bottomBar = {
                    if (tab != null) NavigationBar(tonalElevation = 2.dp) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = t.route == route, onClick = { goTop(t.route) },
                                icon = { Icon(painterResource(t.icon), null) }, label = { Text(t.label) },
                            )
                        }
                    }
                },
                snackbarHost = { SnackbarHost(snackbar) },
            ) { pad ->
                if (data == null && route != Routes.SETTINGS) {
                    LoadingSkeleton(Modifier.padding(pad))
                } else NavHost(
                    nav, startDestination = Routes.HOME, modifier = Modifier.padding(pad),
                    enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
                ) {
                    composable(Routes.HOME) { HomeScreen(data!!, format) }
                    composable(Routes.DEX) { ComingSoonScreen(R.drawable.ic_catalog, "Dex arrives soon", "Browse every legal Pokémon, moves and abilities.") }
                    composable(Routes.CALC) { ComingSoonScreen(R.drawable.ic_calculate, "Damage calc arrives next", "Damage ranges and speed benchmarks for your sets.") }
                    composable(Routes.TEAMS) { ComingSoonScreen(R.drawable.ic_groups, "Teams arrive soon", "Build a team and see its weak spots.") }
                    composable(Routes.META) { ComingSoonScreen(R.drawable.ic_insights, "Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") }
                    composable(Routes.SETTINGS) { SettingsScreen(settingsVm, data, show) }
                    composable(Routes.REGULATION) { RegulationScreen(data!!) }
                }
            }
        }
    }
}

@Composable
private fun LoadingSkeleton(modifier: Modifier) {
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
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onSearch) { Icon(painterResource(R.drawable.ic_search), "Search") }
        SegmentedControl(listOf("Doubles", "Singles"), format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.width(156.dp), showCheck = false)
        if (regulation != null) Surface(
            Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp).clickable(onClick = onRegulation),
            shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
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
