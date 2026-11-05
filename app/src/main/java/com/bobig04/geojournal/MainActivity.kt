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
                                onAddPlaceClick = {
                                    // Подаваме 0 за нов запис
                                    navController.navigate("add_edit/0")
                                },
                                onPlaceClick = { place ->
                                    // Временно: при клик върху картата я отваряме за редакция
                                    navController.navigate("add_edit/${place.id}")
                                }
                            )
                        }

                        // Екран 2: Форма за добавяне (placeId = 0) и редактиране (placeId > 0)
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
                    }
                }
            }
        }
    }
}