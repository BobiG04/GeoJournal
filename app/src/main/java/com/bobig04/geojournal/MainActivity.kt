package com.bobig04.geojournal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bobig04.geojournal.ui.AddEditPlaceScreen
import com.bobig04.geojournal.ui.MapScreen
import com.bobig04.geojournal.ui.StatisticsScreen
import com.bobig04.geojournal.ui.PlaceDetailScreen
import com.bobig04.geojournal.ui.PlaceListScreen
import com.bobig04.geojournal.viewmodel.PlaceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val placeViewModel: PlaceViewModel = viewModel()
            val isDarkTheme by placeViewModel.isDarkTheme.collectAsState()

            MaterialTheme(
                colorScheme = if (isDarkTheme) darkColorScheme() else lightColorScheme()
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val navController = rememberNavController()

                    NavHost(navController = navController, startDestination = "list") {

                        // Екран 1: Списък с местата
                        composable("list") {
                            PlaceListScreen(
                                viewModel = placeViewModel,
                                onAddPlaceClick = { navController.navigate("add_edit/0") },
                                onPlaceClick = { place -> navController.navigate("detail/${place.id}") },
                                onOpenMapClick = { navController.navigate("map") },
                                onOpenStatsClick = { navController.navigate("stats") }
                            )
                        }

                        // Екран 2: Форма за добавяне и редактиране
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

                        // Екран 3: Детайли за мястото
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

                        // Екран 4: GPS Карта с маркери за всички места
                        composable("map") {
                            MapScreen(
                                viewModel = placeViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenDetail = { id -> navController.navigate("detail/$id") }
                            )
                        }

                        // Екран 5: Статистика
                        composable("stats") {
                            StatisticsScreen(
                                viewModel = placeViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenDetail = { id -> navController.navigate("detail/$id") }
                            )
                        }
                    }
                }
            }
        }
    }
}