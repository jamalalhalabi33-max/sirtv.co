package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.SirTvNetworkClient
import com.example.ui.screens.HomeMatchesScreen
import com.example.ui.screens.LeaguesAndMoreScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.NewsDetailScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.SitePageScreen
import com.example.ui.screens.StandingsScreen
import com.example.ui.theme.SirTvTheme
import com.example.ui.viewmodel.SirTvViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

object SirTvRoutes {
    const val ROUTE_MATCHES = "matches"
    const val ROUTE_STANDINGS = "standings"
    const val ROUTE_NEWS = "news"
    const val ROUTE_LEAGUES = "leagues"
    const val ROUTE_MATCH_DETAIL = "match_detail"
    const val ROUTE_NEWS_DETAIL = "news_detail"
    const val ROUTE_SITE_PAGE = "site_page"
}

data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = SirTvRoutes.ROUTE_MATCHES,
        label = "المباريات",
        selectedIcon = Icons.Filled.SportsSoccer,
        unselectedIcon = Icons.Outlined.SportsSoccer
    ),
    TopLevelDestination(
        route = SirTvRoutes.ROUTE_STANDINGS,
        label = "الترتيب",
        selectedIcon = Icons.Filled.Leaderboard,
        unselectedIcon = Icons.Outlined.Leaderboard
    ),
    TopLevelDestination(
        route = SirTvRoutes.ROUTE_NEWS,
        label = "الأخبار",
        selectedIcon = Icons.Filled.Article,
        unselectedIcon = Icons.Outlined.Article
    ),
    TopLevelDestination(
        route = SirTvRoutes.ROUTE_LEAGUES,
        label = "البطولات",
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureCoilImageLoader()
        enableEdgeToEdge()
        setContent {
            val viewModel: SirTvViewModel = viewModel()
            val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SirTvTheme(darkTheme = isDarkTheme) {
                    SirTvApp(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun configureCoilImageLoader() {
        val loader = ImageLoader.Builder(applicationContext)
            .okHttpClient { SirTvNetworkClient.okHttpClient }
            .fetcherDispatcher(Dispatchers.IO.limitedParallelism(3))
            .decoderDispatcher(Dispatchers.Default.limitedParallelism(2))
            .bitmapFactoryMaxParallelism(2)
            .memoryCache {
                MemoryCache.Builder(applicationContext)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(48L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .allowHardware(true)
            .build()
        Coil.setImageLoader(loader)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SirTvApp(
    viewModel: SirTvViewModel,
    isDarkTheme: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SirTvRoutes.ROUTE_MATCHES

    var pendingPageTitle by remember { mutableStateOf("سير تيفي") }
    var isWideScreen by remember { mutableStateOf(false) }
    val wideThresholdPx = with(LocalDensity.current) { 600.dp.roundToPx() }

    val activeDestination = topLevelDestinations.find { it.route == currentRoute }
    val isTopLevelRoute = activeDestination != null
    val useRail = isWideScreen && isTopLevelRoute

    val navigateToTopLevel: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                val wide = size.width >= wideThresholdPx
                if (wide != isWideScreen) isWideScreen = wide
            },
        contentWindowInsets = if (isTopLevelRoute) WindowInsets.navigationBars else WindowInsets(0, 0, 0, 0),
        topBar = {
            if (activeDestination != null) {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = activeDestination.label,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    when (currentRoute) {
                                        SirTvRoutes.ROUTE_MATCHES -> viewModel.refreshCurrentMatches()
                                        SirTvRoutes.ROUTE_STANDINGS -> viewModel.refreshStandings()
                                        SirTvRoutes.ROUTE_NEWS -> viewModel.loadNews()
                                        else -> viewModel.refreshCurrentMatches()
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("topbar_refresh_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                            }
                            IconButton(
                                onClick = viewModel::toggleTheme,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("topbar_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = "تبديل المظهر"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                }
            }
        },
        bottomBar = {
            if (isTopLevelRoute && !useRail) {
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("bottom_nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    topLevelDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = SirTvRoutes.ROUTE_MATCHES,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    composable(SirTvRoutes.ROUTE_MATCHES) {
                        val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
                        val currentMatches = matchesState.matchesByDay[matchesState.selectedDayTab].orEmpty()
                        HomeMatchesScreen(
                            selectedDayTab = matchesState.selectedDayTab,
                            matches = currentMatches,
                            isLoading = matchesState.isLoadingMatches,
                            isRefreshing = matchesState.isRefreshingMatches,
                            errorMessage = matchesState.matchesError,
                            selectedLeagueFilter = matchesState.selectedLeagueFilter,
                            searchQuery = matchesState.searchQuery,
                            isSearchActive = matchesState.isSearchActive,
                            onSelectDayTab = viewModel::selectDayTab,
                            onSelectLeagueFilter = viewModel::setLeagueFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onToggleSearch = viewModel::setSearchActive,
                            onRefresh = viewModel::refreshCurrentMatches,
                            onMatchClick = { match ->
                                viewModel.openMatch(match)
                                navController.navigate(SirTvRoutes.ROUTE_MATCH_DETAIL)
                            }
                        )
                    }

                    composable(SirTvRoutes.ROUTE_STANDINGS) {
                        val standingsState by viewModel.standingsState.collectAsStateWithLifecycle()
                        StandingsScreen(
                            leagues = standingsState.standingsLeagues,
                            selectedLeagueId = standingsState.selectedLeagueId,
                            rows = standingsState.standingsRows,
                            isLoading = standingsState.isLoadingStandings,
                            errorMessage = standingsState.standingsError,
                            onSelectLeague = viewModel::loadStandings,
                            onRetry = viewModel::refreshStandings
                        )
                    }

                    composable(SirTvRoutes.ROUTE_NEWS) {
                        val newsState by viewModel.newsState.collectAsStateWithLifecycle()
                        NewsScreen(
                            articles = newsState.newsArticles,
                            isLoading = newsState.isLoadingNews,
                            errorMessage = newsState.newsError,
                            onRefresh = viewModel::loadNews,
                            onArticleClick = { article ->
                                viewModel.openArticle(article)
                                navController.navigate(SirTvRoutes.ROUTE_NEWS_DETAIL)
                            }
                        )
                    }

                    composable(SirTvRoutes.ROUTE_LEAGUES) {
                        val standingsState by viewModel.standingsState.collectAsStateWithLifecycle()
                        LeaguesAndMoreScreen(
                            leagues = standingsState.standingsLeagues,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = viewModel::toggleTheme,
                            onLeagueClick = { league ->
                                viewModel.loadStandings(league.id)
                                navigateToTopLevel(SirTvRoutes.ROUTE_STANDINGS)
                            },
                            onSiteSectionClick = { section ->
                                pendingPageTitle = section.title
                                viewModel.openSitePage(section.url)
                                navController.navigate(SirTvRoutes.ROUTE_SITE_PAGE)
                            }
                        )
                    }

                    composable(SirTvRoutes.ROUTE_MATCH_DETAIL) {
                        val matchDetailState by viewModel.matchDetailState.collectAsStateWithLifecycle()
                        MatchDetailScreen(
                            detailState = matchDetailState,
                            onSelectServer = viewModel::selectStreamServer,
                            onRefreshStream = viewModel::refreshMatchStream,
                            onBack = {
                                viewModel.closeMatchDetail()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(SirTvRoutes.ROUTE_NEWS_DETAIL) {
                        val newsState by viewModel.newsState.collectAsStateWithLifecycle()
                        val article = newsState.selectedArticle
                        if (article != null) {
                            NewsDetailScreen(
                                article = article,
                                onBack = { navController.popBackStack() }
                            )
                        } else {
                            LaunchedEffect(Unit) {
                                navController.popBackStack()
                            }
                        }
                    }

                    composable(SirTvRoutes.ROUTE_SITE_PAGE) {
                        val sitePageState by viewModel.sitePageState.collectAsStateWithLifecycle()
                        SitePageScreen(
                            fallbackTitle = pendingPageTitle,
                            page = sitePageState.sitePage,
                            isLoading = sitePageState.isLoadingSitePage,
                            errorMessage = sitePageState.sitePageError,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
