package com.bobig04.geojournal.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.data.PlaceCategories
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceListScreen(
    viewModel: PlaceViewModel,
    onAddPlaceClick: () -> Unit,
    onPlaceClick: (Place) -> Unit,
    onOpenMapClick: () -> Unit = {},
    onOpenStatsClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val allPlaces by viewModel.allPlaces.collectAsState()
    val places by viewModel.filteredPlaces.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedRating by viewModel.selectedRating.collectAsState()
    val isDark by viewModel.isDarkTheme.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GeoJournal") },
                actions = {
                    IconButton(onClick = onOpenMapClick) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = "Карта на местата"
                        )
                    }

                    IconButton(onClick = onOpenStatsClick) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Статистики"
                        )
                    }

                    // Бутон за Refresh (Обновяване на записите от базата)
                    IconButton(
                        onClick = {
                            viewModel.refreshPlaces(resetFilters = true)
                            Toast.makeText(
                                context,
                                "Списъкът е обновен (${allPlaces.size} записа)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Обнови записите"
                        )
                    }

                    // Бутон за смяна на темата
                    IconButton(onClick = { viewModel.toggleDarkTheme() }) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Смени темата"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddPlaceClick) {
                Icon(Icons.Default.Add, contentDescription = "Добави място")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // 1. Поле за търсене по заглавие
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                label = { Text("Търсене по заглавие...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Изчисти")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Филтър по категория
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { viewModel.updateSelectedCategory(null) },
                    label = { Text("Всички") }
                )
                PlaceCategories.ALL.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            viewModel.updateSelectedCategory(
                                if (selectedCategory == category) null else category
                            )
                        },
                        label = { Text(category) }
                    )
                }
            }

            // 3. Филтър по оценка (Всички = 0, или точна оценка от 1 до 5)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text("Оценка:", style = MaterialTheme.typography.bodyMedium)

                FilterChip(
                    selected = selectedRating == 0,
                    onClick = { viewModel.updateSelectedRating(0) },
                    label = { Text("Всички") }
                )

                (1..5).forEach { star ->
                    FilterChip(
                        selected = selectedRating == star,
                        onClick = {
                            viewModel.updateSelectedRating(if (selectedRating == star) 0 else star)
                        },
                        label = { Text("$star★") }
                    )
                }
            }

            // Информационен ред за броя записи
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Показани: ${places.size} от ${allPlaces.size} записа",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (searchQuery.isNotEmpty() || selectedCategory != null || selectedRating != 0) {
                    TextButton(
                        onClick = { viewModel.refreshPlaces(resetFilters = true) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Изчисти филтрите", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 4. Списък със записите
            if (places.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (allPlaces.isNotEmpty()) {
                            Text("Няма записи за избраните филтри (в базата има ${allPlaces.size}).")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.refreshPlaces(resetFilters = true) }) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Покажи всички (${allPlaces.size})")
                            }
                        } else {
                            Text("Няма намерени места. Натиснете + за нов запис.")
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { viewModel.refreshPlaces(resetFilters = true) }) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Провери отново (Refresh)")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(places, key = { it.id }) { place ->
                        PlaceItemCard(
                            place = place,
                            onClick = { onPlaceClick(place) },
                            onDelete = { viewModel.deletePlace(place) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaceItemCard(
    place: Place,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val photos = place.getPhotoList()
    val coverPhoto = place.getCoverPhoto()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (coverPhoto.isNotEmpty()) {
                AsyncImage(
                    model = coverPhoto,
                    contentDescription = place.title,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = null,
                        modifier = Modifier.padding(16.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${place.category} • ${formatDate(place.createdAt)} • 📷 ${photos.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row {
                    repeat(place.rating) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Изтрий",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}