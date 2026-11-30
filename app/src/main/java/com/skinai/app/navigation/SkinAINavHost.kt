package com.skinai.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import com.skinai.app.ui.components.AppGuide
import com.skinai.app.ui.components.GuideTargets
import com.skinai.app.ui.components.LocalGuideTargets
import com.skinai.app.ui.components.guideTarget
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.ui.screens.DoctorScreen
import com.skinai.app.ui.screens.FaqScreen
import com.skinai.app.ui.screens.HeatmapScreen
import com.skinai.app.ui.screens.HomeScreen
import com.skinai.app.ui.screens.IntroScreen
import com.skinai.app.ui.screens.LearnDetailScreen
import com.skinai.app.ui.screens.LearnScreen
import com.skinai.app.ui.screens.MeScreen
import com.skinai.app.ui.screens.ResultScreen
import com.skinai.app.ui.screens.ScanScreen
import com.skinai.app.ui.screens.SpotDetailScreen
import com.skinai.app.ui.screens.SpotsScreen
import com.skinai.app.ui.theme.Derm

@Composable
fun SkinAINavHost(viewModel: AppViewModel, onboardingDone: Boolean) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    // The intro opens every time the app starts (it has Skip). Kept in the back stack
    // only while showing, so Back on Home leaves the app.
    val start = Routes.INTRO

    // Guide over the whole app (Home buttons and the bottom tabs), on the first launches
    val guideTargets = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
    val showGuide by viewModel.showGuide.collectAsState()
    CompositionLocalProvider(LocalGuideTargets provides guideTargets) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = { if (route in Routes.TABS) BottomBar(nav, route) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() }
        ) {
            composable(Routes.INTRO) {
                IntroScreen(onFinished = {
                    viewModel.completeOnboarding()
                    // Reopened from Me: just go back. First launch (or after deleting data): go home.
                    if (nav.previousBackStackEntry != null) nav.popBackStack()
                    else nav.navigate(Routes.HOME) { popUpTo(Routes.INTRO) { inclusive = true } }
                })
            }

            // ---- Tabs ----
            composable(Routes.HOME) {
                val name by viewModel.userName.collectAsState()
                val spots by viewModel.spots.collectAsState()
                val scans by viewModel.scans.collectAsState()
                val uv by viewModel.uv.collectAsState()
                val routineLabel by viewModel.routineLabel.collectAsState()
                val routineDone by viewModel.routineDone.collectAsState()
                HomeScreen(
                    routineLabel = routineLabel,
                    routineDoneToday = routineDone.filter { it.startsWith(viewModel.today() + "|") }
                        .map { it.substringAfter("|") }.toSet(),
                    onToggleRoutine = { viewModel.toggleRoutineItem(it) },
                    onRemoveRoutine = { viewModel.setRoutine(null) },
                    userName = name,
                    spots = spots,
                    recentScans = scans,
                    uv = uv,
                    onScan = { startScan(nav, viewModel, it, null) },
                    onOpenSpot = { nav.navigate(Routes.spot(it)) },
                    onOpenScan = { nav.navigate(Routes.result(it)) },
                    onSeeAllSpots = { switchTab(nav, Routes.SPOTS) },
                    onOpenMe = { switchTab(nav, Routes.ME) }
                )
            }
            composable(Routes.SPOTS) {
                val spots by viewModel.spots.collectAsState()
                SpotsScreen(
                    spots = spots,
                    onOpenSpot = { nav.navigate(Routes.spot(it)) },
                    onNewScan = { startScan(nav, viewModel, ScanCategory.MOLE_CHECK, null) }
                )
            }
            composable(Routes.LEARN) {
                LearnScreen(
                    onOpen = { nav.navigate(Routes.learnDetail(it.category.name, it.label)) },
                    onOpenFaq = { nav.navigate(Routes.FAQ) }
                )
            }
            composable(Routes.ME) {
                MeScreen(
                    viewModel = viewModel,
                    onShowIntro = { nav.navigate(Routes.INTRO) },
                    onOpenFaq = { nav.navigate(Routes.FAQ) },
                    onShowGuide = {
                        viewModel.showGuideAgain()
                        switchTab(nav, Routes.HOME)
                    },
                    onFindDoctor = { nav.navigate(Routes.doctor()) },
                    onDataDeleted = {
                        nav.navigate(Routes.INTRO) { popUpTo(nav.graph.id) { inclusive = true } }
                    }
                )
            }

            // ---- Scanning ----
            composable(
                Routes.SCAN,
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType },
                    navArgument("spotId") { type = NavType.LongType; defaultValue = -1L }
                )
            ) { entry ->
                val category = runCatching { ScanCategory.valueOf(entry.arguments?.getString("category").orEmpty()) }
                    .getOrDefault(ScanCategory.MOLE_CHECK)
                val spotId = entry.arguments?.getLong("spotId")?.takeIf { it >= 0 }
                ScanScreen(
                    category = category,
                    spotId = spotId,
                    viewModel = viewModel,
                    onBack = { viewModel.resetAnalysisState(); nav.popBackStack() },
                    onResult = { scanId ->
                        viewModel.resetAnalysisState()
                        nav.navigate(Routes.result(scanId)) { popUpTo(Routes.SCAN) { inclusive = true } }
                    },
                    onFindDoctor = { viewModel.resetAnalysisState(); nav.navigate(Routes.doctor()) }
                )
            }

            composable(Routes.RESULT, arguments = listOf(navArgument("scanId") { type = NavType.LongType })) { entry ->
                val scanId = entry.arguments?.getLong("scanId") ?: -1L
                ResultScreen(
                    scanId = scanId,
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() },
                    onFindDoctor = { nav.navigate(Routes.doctor(it)) },
                    onHeatmap = { nav.navigate(Routes.heatmap(it)) },
                    onOpenSpot = { nav.navigate(Routes.spot(it)) }
                )
            }

            composable(Routes.HEATMAP, arguments = listOf(navArgument("scanId") { type = NavType.LongType })) { entry ->
                HeatmapScreen(
                    scanId = entry.arguments?.getLong("scanId") ?: -1L,
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() },
                    onRetake = { startScan(nav, viewModel, ScanCategory.MOLE_CHECK, null) }
                )
            }

            composable(
                Routes.DOCTOR,
                arguments = listOf(navArgument("scanId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                DoctorScreen(
                    scanId = entry.arguments?.getLong("scanId")?.takeIf { it >= 0 },
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() }
                )
            }

            composable(Routes.SPOT, arguments = listOf(navArgument("spotId") { type = NavType.LongType })) { entry ->
                SpotDetailScreen(
                    spotId = entry.arguments?.getLong("spotId") ?: -1L,
                    viewModel = viewModel,
                    onBack = { nav.popBackStack() },
                    onCheckAgain = { category, spotId -> startScan(nav, viewModel, category, spotId) },
                    onOpenScan = { nav.navigate(Routes.result(it)) }
                )
            }

            composable(Routes.FAQ) {
                FaqScreen(onBack = { nav.popBackStack() })
            }
            composable(
                Routes.LEARN_DETAIL,
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType },
                    navArgument("label") { type = NavType.StringType }
                )
            ) { entry ->
                val category = runCatching { ScanCategory.valueOf(entry.arguments?.getString("category").orEmpty()) }
                    .getOrDefault(ScanCategory.GENERAL_CHECK)
                val label = entry.arguments?.getString("label").orEmpty()
                LearnDetailScreen(info = OfflineContentRepository.get(category, label), onBack = { nav.popBackStack() })
            }
        }
    }
    if (showGuide && route == Routes.HOME) AppGuide(onDone = { viewModel.guideDone() })
    }
    }
}

private fun startScan(nav: NavHostController, viewModel: AppViewModel, category: ScanCategory, spotId: Long?) {
    viewModel.resetAnalysisState()
    nav.navigate(Routes.scan(category.name, spotId))
}

/** Bottom-tab switch that keeps one copy of each tab, like most Android apps. */
private fun switchTab(nav: NavHostController, route: String) {
    nav.navigate(route) {
        // Home is always the bottom of the stack (the intro removes itself when it finishes)
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BottomBar(nav: NavHostController, current: String?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        listOf(
            Triple(Routes.HOME, Icons.Rounded.Home, R.string.tab_home),
            Triple(Routes.SPOTS, Icons.Rounded.Accessibility, R.string.tab_spots),
            Triple(Routes.LEARN, Icons.Rounded.MenuBook, R.string.tab_learn),
            Triple(Routes.ME, Icons.Rounded.Person, R.string.tab_me)
        ).forEach { (route, icon, label) ->
            TabItem(nav, current, route, icon, stringResource(label))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    nav: NavHostController, current: String?, route: String, icon: ImageVector, label: String
) {
    NavigationBarItem(
        modifier = when (route) {
            Routes.SPOTS -> Modifier.guideTarget(GuideTargets.TAB_SPOTS)
            Routes.LEARN -> Modifier.guideTarget(GuideTargets.TAB_LEARN)
            Routes.ME -> Modifier.guideTarget(GuideTargets.TAB_ME)
            else -> Modifier
        },
        selected = current == route,
        onClick = { if (current != route) switchTab(nav, route) },
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(
            indicatorColor = Derm.colors.teal.container,
            selectedIconColor = Derm.colors.teal.content,
            selectedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
