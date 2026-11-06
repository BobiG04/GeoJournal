package com.bobig04.geojournal.ui

import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.bobig04.geojournal.utils.AppUtils
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    viewModel: PlaceViewModel,
    placeId: Int,
    onNavigateBack: () -> Unit,
    onEditPlace: (Int) -> Unit
) {
    val context = LocalContext.current
    val place by viewModel.getPlaceById(placeId).collectAsState(initial = null)

    // Индекс на текущо избраната снимка от галерията на записа
    var selectedPhotoIndex by remember { mutableIntStateOf(0) }
    // Диалог за потвърждение преди изтриване
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = context.packageName
    }

    // Диалогов прозорец за потвърждение при изтриване
    if (showDeleteDialog && place != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Изтриване на запис") },
            text = { Text("Сигурни ли сте, че искате да изтриете „${place!!.title}“?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlace(place!!)
                        showDeleteDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Изтрий", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Отказ")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(place?.title ?: "Детайли за мястото") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    place?.let { currentPlace ->
                        // Бутон за споделяне
                        IconButton(onClick = { AppUtils.sharePlace(context, currentPlace) }) {
                            Icon(Icons.Default.Share, contentDescription = "Сподели")
                        }
                        // Бутон за редактиране
                        IconButton(onClick = { onEditPlace(currentPlace.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Редактирай")
                        }
                        // Бутон за изтриване
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Изтрий",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        place?.let { item ->
            val photos = item.getPhotoList()
            val safeIndex = selectedPhotoIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Галерия със снимките на мястото (Coil)
                if (photos.isNotEmpty()) {
                    AsyncImage(
                        model = photos[safeIndex],
                        contentDescription = item.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )

                    // Ако има повече от 1 снимка, показваме лента с миниатюри за преглед
                    if (photos.size > 1) {
                        Text(
                            text = "Снимка ${safeIndex + 1} от ${photos.size} (докоснете за смяна):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(photos) { index, photoUri ->
                                val isSelected = index == safeIndex
                                AsyncImage(
                                    model = photoUri,
                                    contentDescription = "Снимка ${index + 1}",
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isSelected) 3.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedPhotoIndex = index },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                // 2. Заглавие, Категория и Оценка
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = {},
                        label = { Text(item.category) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Category,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )

                    Row {
                        repeat(5) { index ->
                            Icon(
                                imageVector = if (index < item.rating) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Добавено на: ${formatDate(item.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                // 3. Бележка
                Text("Бележка:", fontWeight = FontWeight.SemiBold)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Text(
                        text = item.note.ifBlank { "Няма добавена бележка за това място." },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                HorizontalDivider()

                // 4. Локация и мини-карта
                Text("Местоположение:", fontWeight = FontWeight.SemiBold)
                Text(
                    text = String.format(Locale.US, "Ширина (Lat): %.5f | Дължина (Lon): %.5f", item.latitude, item.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                            }
                        },
                        update = { mapView ->
                            val point = GeoPoint(item.latitude, item.longitude)
                            mapView.overlays.clear()
                            val marker = Marker(mapView).apply {
                                position = point
                                title = item.title
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            mapView.overlays.add(marker)
                            mapView.controller.setCenter(point)
                            mapView.invalidate()
                        }
                    )
                }
            }
        }
    }
}