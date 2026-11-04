package com.bobig04.geojournal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bobig04.geojournal.data.PlaceCategories
import com.bobig04.geojournal.ui.PlaceListScreen
import com.bobig04.geojournal.viewmodel.PlaceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val placeViewModel: PlaceViewModel = viewModel()
            val isDarkTheme by placeViewModel.isDarkTheme.collectAsState()

            // Прилагаме избраната тема (светла или тъмна)
            MaterialTheme(
                colorScheme = if (isDarkTheme) darkColorScheme() else lightColorScheme()
            ) {
                PlaceListScreen(
                    viewModel = placeViewModel,
                    onAddPlaceClick = {
                        // Временно: при натискане на + добавяме запис със случайна категория и оценка за тест на филтрите
                        val randomCategory = PlaceCategories.ALL.random()
                        val randomRating = (1..5).random()
                        placeViewModel.savePlace(
                            title = "Място в $randomCategory",
                            note = "Тестова бележка",
                            category = randomCategory,
                            rating = randomRating,
                            photoUri = "",
                            latitude = 42.8747,
                            longitude = 25.3187
                        )
                    },
                    onPlaceClick = { //place ->
                        // Тук в следващата стъпка ще отваряме екрана с Детайли
                    }
                )
            }
        }
    }
}