package com.bobig04.geojournal.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.data.PlaceCategories
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Помощна функция: превръща милисекундите (createdAt) в четима дата
fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceListScreen(
    viewModel: PlaceViewModel,
    onAddPlaceClick: () -> Unit,      // Какво се случва при натискане на бутона +
    onPlaceClick: (Place) -> Unit     // Какво се случва при клик върху запис
) {
    // Наблюдаваме филтрирания списък и филтрите от ViewModel-а чрез StateFlow
    val places by viewModel.filteredPlaces.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val minRating by viewModel.minRating.collectAsState()
    val isDark by viewModel.isDarkTheme.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GeoJournal") },
                actions = {
                    // Бутон за превключване между светла и тъмна тема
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

            // 2. Хоризонтален ред с чипове за филтриране по категория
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

            // 3. Ред за филтриране по минимална оценка (1 до 5 звезди)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text("Оценка:", style = MaterialTheme.typography.bodyMedium)
                (0..5).forEach { star ->
                    FilterChip(
                        selected = minRating == star,
                        onClick = { viewModel.updateMinRating(star) },
                        label = { Text(if (star == 0) "Всички" else "$star★") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Списък със записите (LazyColumn)
            if (places.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Няма намерени места. Натиснете + за нов запис.")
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

// Компонент за една отделна карта в списъка
@Composable
fun PlaceItemCard(
    place: Place,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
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
            // Ако има снимка, я показваме с Coil; ако няма, слагаме икона
            if (place.photoUri.isNotEmpty()) {
                AsyncImage(
                    model = place.photoUri,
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

            // Заглавие, категория + дата и оценка със звезди
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${place.category} • ${formatDate(place.createdAt)}",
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

            // Бутон за изтриване на записа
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