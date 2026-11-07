package com.bobig04.geojournal

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bobig04.geojournal.ui.*
import com.bobig04.geojournal.viewmodel.PlaceViewModel

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val placeViewModel: PlaceViewModel = viewModel()
            val isDarkTheme by placeViewModel.isDarkTheme.collectAsState()
            val useDynamicColor by placeViewModel.useDynamicColor.collectAsState()

            // Взима активните цветове от темата на телефона (Android 12+)
            val colorScheme = when {
                useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (isDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                isDarkTheme -> darkColorScheme()
                else -> lightColorScheme()
            }

            val bottomNavItems = listOf(
                BottomNavItem("list", "Места", Icons.Default.Place),
                BottomNavItem("map", "Карта", Icons.Default.Map),
                BottomNavItem("stats", "Статистика", Icons.Default.BarChart),
                BottomNavItem("settings", "Настройки", Icons.Default.Settings)
            )

            MaterialTheme(colorScheme = colorScheme) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val showBottomBar = bottomNavItems.any { it.route == currentRoute }

                Scaffold(
                    // Предотвратява добавянето на излишни системни отстъпи от външния Scaffold
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar {
                                bottomNavItems.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = {
                                            if (currentRoute != item.route) {
                                                navController.navigate(item.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "list",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        composable("list") {
                            PlaceListScreen(
                                viewModel = placeViewModel,
                                onAddPlaceClick = { navController.navigate("add_edit/0") },
                                onPlaceClick = { place -> navController.navigate("detail/${place.id}") }
                            )
                        }

                        composable("map") {
                            MapScreen(
                                viewModel = placeViewModel,
                                onOpenDetail = { id -> navController.navigate("detail/$id") }
                            )
                        }

                        composable("stats") {
                            StatisticsScreen(
                                viewModel = placeViewModel,
                                onOpenDetail = { id -> navController.navigate("detail/$id") }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(viewModel = placeViewModel)
                        }

                        composable(
                            route = "add_edit/{placeId}",
                            arguments = listOf(navArgument("placeId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val placeId = backStackEntry.arguments?.getInt("placeId") ?: 0
                            AddEditPlaceScreen(
                                viewModel = placeViewModel,
                                placeId = placeId,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "detail/{placeId}",
                            arguments = listOf(navArgument("placeId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val placeId = backStackEntry.arguments?.getInt("placeId") ?: 0
                            PlaceDetailScreen(
                                viewModel = placeViewModel,
                                placeId = placeId,
                                onNavigateBack = { navController.popBackStack() },
                                onEditPlace = { id -> navController.navigate("add_edit/$id") }
                            )
                        }
                    }
                }
            }
        }
    }
}