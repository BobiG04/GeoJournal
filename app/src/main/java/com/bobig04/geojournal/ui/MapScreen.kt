package com.bobig04.geojournal.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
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
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: PlaceViewModel,
    onNavigateBack: () -> Unit,
    onOpenDetail: (Int) -> Unit
) {
    val context = LocalContext.current
    val places by viewModel.allPlaces.collectAsState()

    // Пази текущо избраното място при клик върху маркер
    var selectedPlace by remember { mutableStateOf<Place?>(null) }
    // Референция към картата за бутона "Центрирай"
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    // Флаг, за да центрираме картата автоматично само при първоначално отваряне
    var isInitialCentered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = context.packageName
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карта (${places.size} места)") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (places.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val target = selectedPlace ?: places.first()
                                mapViewRef?.controller?.animateTo(GeoPoint(target.latitude, target.longitude))
                                mapViewRef?.controller?.setZoom(15.0)
                            }
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Центрирай")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(8.5)
                        controller.setCenter(GeoPoint(42.8747, 25.3187))
                        mapViewRef = this
                    }
                },
                update = { mapView ->
                    mapViewRef = mapView
                    mapView.overlays.clear()

                    places.forEach { place ->
                        val marker = Marker(mapView).apply {
                            position = GeoPoint(place.latitude, place.longitude)
                            title = "${place.title} (${place.rating}★)"
                            snippet = place.category
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { m, _ ->
                                m.showInfoWindow()
                                selectedPlace = place
                                mapView.controller.animateTo(m.position)
                                true
                            }
                        }
                        mapView.overlays.add(marker)
                    }

                    if (places.isNotEmpty() && !isInitialCentered) {
                        val first = places.first()
                        mapView.controller.setCenter(GeoPoint(first.latitude, first.longitude))
                        mapView.controller.setZoom(13.5)
                        isInitialCentered = true
                    }

                    mapView.invalidate()
                }
            )

            // Изскачаща визитка долу при докосване на маркер върху картата
            selectedPlace?.let { place ->
                val coverPhoto = place.getCoverPhoto()
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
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
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        modifier = Modifier.padding(16.dp)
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
                                    text = "${place.category} • 📷 ${place.getPhotoList().size} снимки",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    repeat(place.rating) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFB300),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { selectedPlace = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Затвори")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { onOpenDetail(place.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Виж детайли")
                        }
                    }
                }
            }
        }
    }
}